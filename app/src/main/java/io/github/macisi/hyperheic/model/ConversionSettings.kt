package io.github.macisi.hyperheic.model

enum class ResolutionPreset {
    TARGET_4K,
    HALF_SCALE,
    ORIGINAL,
    CUSTOM
}

enum class OriginalHandling {
    TRASH_AFTER_CONVERT,
    KEEP_ORIGINAL
}

enum class ScanFilter {
    OVER_4K,
    OVER_5MB,
    ALL_JPEG
}

enum class SortOrder {
    DATE_DESC,
    SIZE_DESC
}

enum class OutputFormat(val extension: String, val mimeType: String) {
    HEIC(extension = "heic", mimeType = "image/heic"),
    AVIF_10BIT(extension = "avif", mimeType = "image/avif")
}

enum class EncoderMode {
    HARDWARE_FAST,
    SOFTWARE_HQ
}

enum class QualityScenario {
    QUALITY_FIRST,
    BALANCED,
    COMPACT
}

data class ConversionSettings(
    val resolutionPreset: ResolutionPreset = ResolutionPreset.TARGET_4K,
    val customLongEdge: Int = 4096,
    val quality: Int = 90,
    val originalHandling: OriginalHandling = OriginalHandling.TRASH_AFTER_CONVERT,
    val preserveExif: Boolean = true,
    val preserveOriginalFolder: Boolean = true,
    val preserveUltraHdr: Boolean = true,
    val preserveColorProfile: Boolean = true,
    val skipMotionPhotos: Boolean = true,
    val sortOrder: SortOrder = SortOrder.DATE_DESC,
    val outputFormat: OutputFormat = OutputFormat.HEIC,
    val encoderMode: EncoderMode = EncoderMode.HARDWARE_FAST,
    val showAdvancedSettings: Boolean = false
) {
    fun detectScenario(): QualityScenario? = when {
        outputFormat == OutputFormat.HEIC &&
            resolutionPreset == ResolutionPreset.ORIGINAL &&
            quality == 92 &&
            encoderMode == EncoderMode.HARDWARE_FAST -> QualityScenario.QUALITY_FIRST
        outputFormat == OutputFormat.HEIC &&
            resolutionPreset == ResolutionPreset.TARGET_4K &&
            quality == 90 &&
            encoderMode == EncoderMode.HARDWARE_FAST -> QualityScenario.BALANCED
        outputFormat == OutputFormat.HEIC &&
            resolutionPreset == ResolutionPreset.TARGET_4K &&
            quality == 82 &&
            encoderMode == EncoderMode.HARDWARE_FAST -> QualityScenario.COMPACT
        else -> null
    }

    fun applyScenario(scenario: QualityScenario): ConversionSettings = when (scenario) {
        QualityScenario.QUALITY_FIRST -> copy(
            outputFormat = OutputFormat.HEIC,
            resolutionPreset = ResolutionPreset.ORIGINAL,
            quality = 92,
            encoderMode = EncoderMode.HARDWARE_FAST
        )
        QualityScenario.BALANCED -> copy(
            outputFormat = OutputFormat.HEIC,
            resolutionPreset = ResolutionPreset.TARGET_4K,
            quality = 90,
            encoderMode = EncoderMode.HARDWARE_FAST
        )
        QualityScenario.COMPACT -> copy(
            outputFormat = OutputFormat.HEIC,
            resolutionPreset = ResolutionPreset.TARGET_4K,
            quality = 82,
            encoderMode = EncoderMode.HARDWARE_FAST
        )
    }
}

data class CumulativeStats(
    val totalConvertedCount: Int = 0,
    val totalOriginalBytes: Long = 0L,
    val totalOutputBytes: Long = 0L
) {
    val totalSavedBytes: Long
        get() = (totalOriginalBytes - totalOutputBytes).coerceAtLeast(0L)

    val savedPercent: Int
        get() = if (totalOriginalBytes > 0L) {
            ((totalSavedBytes * 100.0) / totalOriginalBytes).toInt().coerceIn(0, 100)
        } else {
            0
        }
}
