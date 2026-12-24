package io.github.macisi.hyperheic.service

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.core.HeicConverter
import io.github.macisi.hyperheic.data.SettingsRepository
import io.github.macisi.hyperheic.model.BatchConversionSummary
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.ItemConversionResult
import io.github.macisi.hyperheic.model.PhotoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ConversionProgress(
    val currentIndex: Int,
    val totalCount: Int,
    val currentFileName: String,
    val liveSavedBytes: Long
)

class ConversionCoordinator(
    private val app: Application,
    private val settingsRepo: SettingsRepository
) {
    private val converter = HeicConverter(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _progress = MutableStateFlow<ConversionProgress?>(null)
    val progress: StateFlow<ConversionProgress?> = _progress.asStateFlow()

    private val _summary = MutableStateFlow<BatchConversionSummary?>(null)
    val summary: StateFlow<BatchConversionSummary?> = _summary.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    @Volatile
    var isAppInForeground: Boolean = true
        private set

    private var activeJob: Job? = null

    fun setAppInForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
    }

    fun startConversion(
        targets: List<PhotoItem>,
        settings: ConversionSettings
    ): Boolean {
        if (activeJob?.isActive == true || targets.isEmpty()) return false

        val estimatedOut = FormatUtils.estimateBatchOutputBytes(targets, settings)
        if (!converter.hasEnoughFreeSpace(estimatedOut)) {
            _errorMessage.value = app.getString(R.string.msg_low_storage)
            return false
        }

        _summary.value = null
        val initialProgress = ConversionProgress(
            currentIndex = 1,
            totalCount = targets.size,
            currentFileName = targets.first().displayName,
            liveSavedBytes = 0L
        )
        _progress.value = initialProgress

        try {
            val intent = Intent(app, ConversionForegroundService::class.java)
            ContextCompat.startForegroundService(app, intent)
        } catch (_: Throwable) {
        }

        activeJob = scope.launch {
            val results = mutableListOf<ItemConversionResult>()
            var liveSaved = 0L
            var cancelled = false

            try {
                for ((index, photo) in targets.withIndex()) {
                    _progress.value = ConversionProgress(
                        currentIndex = index + 1,
                        totalCount = targets.size,
                        currentFileName = photo.displayName,
                        liveSavedBytes = liveSaved
                    )

                    val itemResult = converter.convert(photo, settings)
                    results.add(itemResult)
                    if (itemResult.success) {
                        liveSaved += itemResult.savedBytes
                    }
                }
            } catch (_: CancellationException) {
                cancelled = true
            } finally {
                val batchSummary = BatchConversionSummary(results = results, cancelled = cancelled)
                if (batchSummary.succeededCount > 0) {
                    settingsRepo.recordBatchResult(batchSummary)
                }
                _summary.value = batchSummary
                _progress.value = null
                activeJob = null
            }
        }
        return true
    }

    fun cancelConversion() {
        activeJob?.cancel()
    }

    fun clearSummary() {
        _summary.value = null
    }

    fun consumeErrorMessage() {
        _errorMessage.value = null
    }
}
