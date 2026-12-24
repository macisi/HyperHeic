package io.github.macisi.hyperheic.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.macisi.hyperheic.model.BatchConversionSummary
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.CumulativeStats
import io.github.macisi.hyperheic.model.EncoderMode
import io.github.macisi.hyperheic.model.OriginalHandling
import io.github.macisi.hyperheic.model.OutputFormat
import io.github.macisi.hyperheic.model.ResolutionPreset
import io.github.macisi.hyperheic.model.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<ConversionSettings> = _settings.asStateFlow()

    private val _stats = MutableStateFlow(loadStats())
    val stats: StateFlow<CumulativeStats> = _stats.asStateFlow()

    fun updateSettings(newSettings: ConversionSettings) {
        _settings.value = newSettings
        prefs.edit {
            putString(KEY_RESOLUTION_PRESET, newSettings.resolutionPreset.name)
            putInt(KEY_CUSTOM_LONG_EDGE, newSettings.customLongEdge)
            putInt(KEY_QUALITY, newSettings.quality)
            putString(KEY_ORIGINAL_HANDLING, newSettings.originalHandling.name)
            putBoolean(KEY_PRESERVE_EXIF, newSettings.preserveExif)
            putBoolean(KEY_PRESERVE_FOLDER, newSettings.preserveOriginalFolder)
            putBoolean(KEY_PRESERVE_ULTRA_HDR, newSettings.preserveUltraHdr)
            putBoolean(KEY_PRESERVE_COLOR_PROFILE, newSettings.preserveColorProfile)
            putBoolean(KEY_SKIP_MOTION_PHOTOS, newSettings.skipMotionPhotos)
            putString(KEY_SORT_ORDER, newSettings.sortOrder.name)
            putString(KEY_OUTPUT_FORMAT, newSettings.outputFormat.name)
            putString(KEY_ENCODER_MODE, newSettings.encoderMode.name)
            putBoolean(KEY_SHOW_ADVANCED_SETTINGS, newSettings.showAdvancedSettings)
        }
    }

    @Synchronized
    fun recordBatchResult(summary: BatchConversionSummary) {
        val succeededCount = summary.succeededCount
        if (succeededCount <= 0) return

        val current = _stats.value
        val updated = CumulativeStats(
            totalConvertedCount = current.totalConvertedCount + succeededCount,
            totalOriginalBytes = current.totalOriginalBytes + summary.originalBytes,
            totalOutputBytes = current.totalOutputBytes + summary.outputBytes
        )
        _stats.value = updated
        prefs.edit {
            putInt(KEY_TOTAL_COUNT, updated.totalConvertedCount)
            putLong(KEY_TOTAL_ORIGINAL_BYTES, updated.totalOriginalBytes)
            putLong(KEY_TOTAL_OUTPUT_BYTES, updated.totalOutputBytes)
        }
    }

    private fun loadSettings(): ConversionSettings {
        val presetName = prefs.getString(KEY_RESOLUTION_PRESET, ResolutionPreset.TARGET_4K.name)
        val preset = ResolutionPreset.entries.firstOrNull { it.name == presetName }
            ?: ResolutionPreset.TARGET_4K

        val handlingName = prefs.getString(KEY_ORIGINAL_HANDLING, OriginalHandling.TRASH_AFTER_CONVERT.name)
        val handling = OriginalHandling.entries.firstOrNull { it.name == handlingName }
            ?: OriginalHandling.TRASH_AFTER_CONVERT

        val sortName = prefs.getString(KEY_SORT_ORDER, SortOrder.DATE_DESC.name)
        val sortOrder = SortOrder.entries.firstOrNull { it.name == sortName }
            ?: SortOrder.DATE_DESC

        val formatName = prefs.getString(KEY_OUTPUT_FORMAT, OutputFormat.HEIC.name)
        val outputFormat = OutputFormat.entries.firstOrNull { it.name == formatName }
            ?: OutputFormat.HEIC

        val encoderName = prefs.getString(KEY_ENCODER_MODE, EncoderMode.HARDWARE_FAST.name)
        val encoderMode = EncoderMode.entries.firstOrNull { it.name == encoderName }
            ?: EncoderMode.HARDWARE_FAST

        return ConversionSettings(
            resolutionPreset = preset,
            customLongEdge = prefs.getInt(KEY_CUSTOM_LONG_EDGE, 4096).coerceIn(512, 16384),
            quality = prefs.getInt(KEY_QUALITY, 90).coerceIn(60, 98),
            originalHandling = handling,
            preserveExif = prefs.getBoolean(KEY_PRESERVE_EXIF, true),
            preserveOriginalFolder = prefs.getBoolean(KEY_PRESERVE_FOLDER, true),
            preserveUltraHdr = prefs.getBoolean(KEY_PRESERVE_ULTRA_HDR, true),
            preserveColorProfile = prefs.getBoolean(KEY_PRESERVE_COLOR_PROFILE, true),
            skipMotionPhotos = prefs.getBoolean(KEY_SKIP_MOTION_PHOTOS, true),
            sortOrder = sortOrder,
            outputFormat = outputFormat,
            encoderMode = encoderMode,
            showAdvancedSettings = prefs.getBoolean(KEY_SHOW_ADVANCED_SETTINGS, false)
        )
    }

    private fun loadStats(): CumulativeStats {
        return CumulativeStats(
            totalConvertedCount = prefs.getInt(KEY_TOTAL_COUNT, 0),
            totalOriginalBytes = prefs.getLong(KEY_TOTAL_ORIGINAL_BYTES, 0L),
            totalOutputBytes = prefs.getLong(KEY_TOTAL_OUTPUT_BYTES, 0L)
        )
    }

    companion object {
        private const val PREFS_NAME = "hyperheic_prefs"
        private const val KEY_RESOLUTION_PRESET = "resolution_preset"
        private const val KEY_CUSTOM_LONG_EDGE = "custom_long_edge"
        private const val KEY_QUALITY = "quality"
        private const val KEY_ORIGINAL_HANDLING = "original_handling"
        private const val KEY_PRESERVE_EXIF = "preserve_exif"
        private const val KEY_PRESERVE_FOLDER = "preserve_folder"
        private const val KEY_PRESERVE_ULTRA_HDR = "preserve_ultra_hdr"
        private const val KEY_PRESERVE_COLOR_PROFILE = "preserve_color_profile"
        private const val KEY_SKIP_MOTION_PHOTOS = "skip_motion_photos"
        private const val KEY_SORT_ORDER = "sort_order"
        private const val KEY_OUTPUT_FORMAT = "output_format"
        private const val KEY_ENCODER_MODE = "encoder_mode"
        private const val KEY_SHOW_ADVANCED_SETTINGS = "show_advanced_settings"
        private const val KEY_TOTAL_COUNT = "total_converted_count"
        private const val KEY_TOTAL_ORIGINAL_BYTES = "total_original_bytes"
        private const val KEY_TOTAL_OUTPUT_BYTES = "total_output_bytes"
    }
}
