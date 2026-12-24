package io.github.macisi.hyperheic.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.core.HeicConverter
import io.github.macisi.hyperheic.data.MediaStoreScanner
import io.github.macisi.hyperheic.data.SettingsRepository
import io.github.macisi.hyperheic.data.ThumbnailCache
import io.github.macisi.hyperheic.model.BatchConversionSummary
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.CumulativeStats
import io.github.macisi.hyperheic.model.ItemConversionResult
import io.github.macisi.hyperheic.model.PhotoItem
import io.github.macisi.hyperheic.model.ScanFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ToastTone {
    SUCCESS,
    INFO,
    ERROR
}

data class HyperToastData(
    val id: Long = System.nanoTime(),
    val title: String,
    val subtitle: String? = null,
    val tone: ToastTone = ToastTone.INFO,
    val durationMs: Long = 3200L
)

data class ConversionProgress(
    val currentIndex: Int,
    val totalCount: Int,
    val currentFileName: String,
    val liveSavedBytes: Long
)

data class MainUiState(
    val hasImagePermission: Boolean = false,
    val isPartialPermission: Boolean = false,
    val cameraOnly: Boolean = true,
    val scanFilter: ScanFilter = ScanFilter.OVER_4K,
    val scannedPhotos: List<PhotoItem> = emptyList(),
    val manualPhotos: List<PhotoItem> = emptyList(),
    val selectedUris: Set<String> = emptySet(),
    val isScanning: Boolean = false,
    val settings: ConversionSettings = ConversionSettings(),
    val cumulativeStats: CumulativeStats = CumulativeStats(),
    val conversionProgress: ConversionProgress? = null,
    val batchSummary: BatchConversionSummary? = null,
    val summaryTrashed: Boolean = false,
    val pendingTrashUris: List<Uri> = emptyList(),
    val toast: HyperToastData? = null
) {
    val displayPhotos: List<PhotoItem>
        get() {
            val seen = mutableSetOf<String>()
            val merged = mutableListOf<PhotoItem>()
            for (item in manualPhotos) {
                if (seen.add(item.uri.toString())) merged.add(item)
            }
            for (item in scannedPhotos) {
                if (seen.add(item.uri.toString())) merged.add(item)
            }
            return merged
        }

    val selectedPhotos: List<PhotoItem>
        get() = displayPhotos.filter { selectedUris.contains(it.uri.toString()) }

    val selectedTotalBytes: Long
        get() = selectedPhotos.sumOf { it.sizeBytes }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val scanner = MediaStoreScanner(application)
    private val converter = HeicConverter(application)
    private val settingsRepo = SettingsRepository(application)
    val thumbnailCache = ThumbnailCache(application)

    private val _uiState = MutableStateFlow(
        MainUiState(
            settings = settingsRepo.settings.value,
            cumulativeStats = settingsRepo.stats.value
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var conversionJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { newSettings ->
                _uiState.update { it.copy(settings = newSettings) }
            }
        }
        viewModelScope.launch {
            settingsRepo.stats.collect { newStats ->
                _uiState.update { it.copy(cumulativeStats = newStats) }
            }
        }
    }

    fun updatePermissionState(hasFullAccess: Boolean, hasPartialAccess: Boolean) {
        val hadAccess = _uiState.value.hasImagePermission || _uiState.value.isPartialPermission
        val nowHasAccess = hasFullAccess || hasPartialAccess
        _uiState.update {
            it.copy(
                hasImagePermission = hasFullAccess,
                isPartialPermission = !hasFullAccess && hasPartialAccess
            )
        }
        if (nowHasAccess && (!hadAccess || _uiState.value.scannedPhotos.isEmpty())) {
            refreshScan()
        }
    }

    fun refreshScan() {
        val state = _uiState.value
        if (!state.hasImagePermission && !state.isPartialPermission) return

        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val result = runCatching {
                scanner.scanJpegs(
                    cameraOnly = state.cameraOnly,
                    filter = state.scanFilter
                )
            }
            result.onSuccess { photos ->
                _uiState.update { current ->
                    val validKeys = (photos.map { it.uri.toString() } +
                        current.manualPhotos.map { it.uri.toString() }).toSet()
                    current.copy(
                        scannedPhotos = photos,
                        selectedUris = current.selectedUris.intersect(validKeys),
                        isScanning = false
                    )
                }
            }.onFailure { err ->
                val reason = err.message ?: app.getString(R.string.msg_unknown_error)
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        toast = HyperToastData(
                            title = app.getString(R.string.msg_scan_failed, reason),
                            tone = ToastTone.ERROR
                        )
                    )
                }
            }
        }
    }

    fun setCameraOnly(cameraOnly: Boolean) {
        if (_uiState.value.cameraOnly == cameraOnly) return
        _uiState.update { it.copy(cameraOnly = cameraOnly) }
        refreshScan()
    }

    fun setScanFilter(filter: ScanFilter) {
        if (_uiState.value.scanFilter == filter) return
        _uiState.update { it.copy(scanFilter = filter) }
        refreshScan()
    }

    fun toggleSelection(photo: PhotoItem) {
        val key = photo.uri.toString()
        _uiState.update { current ->
            val updated = current.selectedUris.toMutableSet()
            if (!updated.add(key)) {
                updated.remove(key)
            }
            current.copy(selectedUris = updated)
        }
    }

    fun selectAll() {
        _uiState.update { current ->
            current.copy(selectedUris = current.displayPhotos.map { it.uri.toString() }.toSet())
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedUris = emptySet()) }
    }

    fun addManualPicks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = scanner.resolvePickedUris(uris)
            if (resolved.isEmpty()) return@launch
            _uiState.update { current ->
                val existingMap = LinkedHashMap<String, PhotoItem>()
                for (item in resolved) {
                    existingMap[item.uri.toString()] = item
                }
                for (item in current.manualPhotos) {
                    existingMap.putIfAbsent(item.uri.toString(), item)
                }
                val newSelected = current.selectedUris + resolved.map { it.uri.toString() }
                current.copy(
                    manualPhotos = existingMap.values.toList(),
                    selectedUris = newSelected,
                    toast = HyperToastData(
                        title = app.getString(R.string.msg_added_manual, resolved.size),
                        tone = ToastTone.SUCCESS
                    )
                )
            }
        }
    }

    fun updateSettings(newSettings: ConversionSettings) {
        settingsRepo.updateSettings(newSettings)
    }

    fun startConversion() {
        if (conversionJob?.isActive == true) return
        val targets = _uiState.value.selectedPhotos
        if (targets.isEmpty()) {
            _uiState.update {
                it.copy(
                    toast = HyperToastData(
                        title = app.getString(R.string.msg_select_first),
                        tone = ToastTone.INFO
                    )
                )
            }
            return
        }
        val settings = _uiState.value.settings

        conversionJob = viewModelScope.launch {
            val results = mutableListOf<ItemConversionResult>()
            var liveSaved = 0L
            var cancelled = false

            try {
                for ((index, photo) in targets.withIndex()) {
                    _uiState.update {
                        it.copy(
                            conversionProgress = ConversionProgress(
                                currentIndex = index + 1,
                                totalCount = targets.size,
                                currentFileName = photo.displayName,
                                liveSavedBytes = liveSaved
                            )
                        )
                    }

                    val itemResult = converter.convert(photo, settings)
                    results.add(itemResult)
                    if (itemResult.success) {
                        liveSaved += itemResult.savedBytes
                    }
                }
            } catch (_: CancellationException) {
                cancelled = true
            } finally {
                val summary = BatchConversionSummary(results = results, cancelled = cancelled)
                if (summary.succeededCount > 0) {
                    settingsRepo.recordBatchResult(summary)
                }
                _uiState.update { current ->
                    current.copy(
                        conversionProgress = null,
                        batchSummary = summary,
                        summaryTrashed = false,
                        pendingTrashUris = emptyList()
                    )
                }
                conversionJob = null
            }
        }
    }

    fun cancelConversion() {
        conversionJob?.cancel()
    }

    fun requestTrashForSummary() {
        val uris = _uiState.value.batchSummary?.succeededSourceUris ?: emptyList()
        if (uris.isNotEmpty()) {
            _uiState.update { it.copy(pendingTrashUris = uris) }
        }
    }

    fun clearPendingTrashRequest() {
        _uiState.update { it.copy(pendingTrashUris = emptyList()) }
    }

    fun onTrashCompleted(success: Boolean, count: Int) {
        val summary = _uiState.value.batchSummary
        val summaryUris = summary?.succeededSourceUris?.map { it.toString() }?.toSet() ?: emptySet()
        _uiState.update { current ->
            val feedback = if (success) {
                val subtitle = if (summary != null && summary.succeededCount > 0) {
                    app.getString(
                        R.string.toast_trashed_subtitle,
                        FormatUtils.formatSize(summary.savedBytes),
                        summary.savedPercent
                    )
                } else {
                    null
                }
                HyperToastData(
                    title = app.getString(R.string.toast_trashed_title, count),
                    subtitle = subtitle,
                    tone = ToastTone.SUCCESS,
                    durationMs = 3600L
                )
            } else {
                HyperToastData(
                    title = app.getString(R.string.toast_trash_cancelled_title),
                    subtitle = app.getString(R.string.toast_trash_cancelled_subtitle),
                    tone = ToastTone.INFO
                )
            }
            current.copy(
                pendingTrashUris = emptyList(),
                batchSummary = if (success) null else current.batchSummary,
                summaryTrashed = success,
                manualPhotos = if (success) {
                    current.manualPhotos.filterNot { summaryUris.contains(it.uri.toString()) }
                } else {
                    current.manualPhotos
                },
                selectedUris = if (success) {
                    current.selectedUris - summaryUris
                } else {
                    current.selectedUris
                },
                toast = feedback
            )
        }
        if (success) {
            refreshScan()
        }
    }

    fun dismissSummary() {
        val summary = _uiState.value.batchSummary
        val alreadyTrashed = _uiState.value.summaryTrashed
        _uiState.update { current ->
            val savedToast = if (!alreadyTrashed && summary != null && summary.succeededCount > 0) {
                HyperToastData(
                    title = app.getString(R.string.toast_saved_title, summary.succeededCount),
                    subtitle = app.getString(
                        R.string.toast_saved_subtitle,
                        FormatUtils.formatSize(summary.savedBytes),
                        summary.savedPercent
                    ),
                    tone = ToastTone.SUCCESS,
                    durationMs = 3400L
                )
            } else {
                current.toast
            }
            current.copy(
                batchSummary = null,
                summaryTrashed = false,
                pendingTrashUris = emptyList(),
                toast = savedToast
            )
        }
        refreshScan()
    }

    fun dismissToast() {
        _uiState.update { it.copy(toast = null) }
    }
}
