package io.github.macisi.hyperheic.model

import android.net.Uri

enum class HdrStatus {
    NOT_HDR,
    PRESERVED_ISO_21496,
    FALLBACK_TO_SDR,
    DISABLED_OR_UNSUPPORTED
}

data class ItemConversionResult(
    val source: PhotoItem,
    val success: Boolean,
    val outputUri: Uri? = null,
    val outputDisplayName: String? = null,
    val outputWidth: Int = 0,
    val outputHeight: Int = 0,
    val outputSizeBytes: Long = 0L,
    val exifPreserved: Boolean = false,
    val hdrStatus: HdrStatus = HdrStatus.NOT_HDR,
    val colorProfilePreserved: Boolean = false,
    val skippedMotionPhoto: Boolean = false,
    val skippedLargerOutput: Boolean = false,
    val outputFormat: OutputFormat = OutputFormat.HEIC,
    val encoderMode: EncoderMode = EncoderMode.HARDWARE_FAST,
    val highBitDepth10: Boolean = false,
    val outputMimeType: String = "image/heic",
    val errorMessage: String? = null
) {
    val savedBytes: Long
        get() = if (success) (source.sizeBytes - outputSizeBytes).coerceAtLeast(0L) else 0L

    val savedPercent: Int
        get() = if (success && source.sizeBytes > 0L) {
            (((source.sizeBytes - outputSizeBytes) * 100.0) / source.sizeBytes).toInt()
        } else {
            0
        }
}

data class BatchConversionSummary(
    val results: List<ItemConversionResult>,
    val cancelled: Boolean
) {
    val succeededItems: List<ItemConversionResult>
        get() = results.filter { it.success }

    val succeededCount: Int
        get() = succeededItems.size

    val skippedMotionCount: Int
        get() = results.count { it.skippedMotionPhoto }

    val skippedLargerCount: Int
        get() = results.count { it.skippedLargerOutput }

    val failedCount: Int
        get() = results.count { !it.success && !it.skippedMotionPhoto && !it.skippedLargerOutput }

    val originalBytes: Long
        get() = succeededItems.sumOf { it.source.sizeBytes }

    val outputBytes: Long
        get() = succeededItems.sumOf { it.outputSizeBytes }

    val savedBytes: Long
        get() = (originalBytes - outputBytes).coerceAtLeast(0L)

    val savedPercent: Int
        get() = if (originalBytes > 0L) {
            ((savedBytes * 100.0) / originalBytes).toInt()
        } else {
            0
        }

    val succeededSourceUris: List<Uri>
        get() = succeededItems.map { it.source.uri }
}
