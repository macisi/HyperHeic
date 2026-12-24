package io.github.macisi.hyperheic.core

import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.OutputFormat
import io.github.macisi.hyperheic.model.PhotoItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object FormatUtils {
    private const val MIN_ESTIMATED_BYTES = 128L * 1024L

    fun formatSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatPercent(percent: Int): String = "$percent%"

    fun formatPsnr(psnrDb: Double): String = String.format(Locale.US, "%.1f dB", psnrDb)

    fun formatSsim(ssim: Double): String = String.format(Locale.US, "%.3f", ssim)

    fun formatMegapixels(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return "--"
        val mp = (width.toLong() * height.toLong()) / 1_000_000.0
        return String.format(Locale.US, "%.1f MP", mp)
    }

    fun formatDateShort(epochMs: Long): String {
        if (epochMs <= 0L) return "--"
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return fmt.format(Date(epochMs))
    }

    /**
     * Heuristic HEIC output size estimator based on pixel-area scaling and quality level.
     */
    fun estimateHeicOutputBytes(photo: PhotoItem, settings: ConversionSettings): Long =
        estimateHeicOutputBytes(
            sizeBytes = photo.sizeBytes,
            width = photo.width,
            height = photo.height,
            settings = settings
        )

    fun estimateHeicOutputBytes(
        sizeBytes: Long,
        width: Int,
        height: Int,
        settings: ConversionSettings
    ): Long {
        if (sizeBytes <= 0L) return 0L
        val q = settings.quality.coerceIn(60, 98)
        val qualityFactor = 0.18 + ((q - 60) / 38.0) * 0.40

        val pixelRatio = if (width > 0 && height > 0) {
            val (tw, th) = ResolutionCalculator.calculateTargetSize(
                srcWidth = width,
                srcHeight = height,
                preset = settings.resolutionPreset,
                customLongEdge = settings.customLongEdge
            )
            val srcPixels = width.toDouble() * height.toDouble()
            val outPixels = tw.toDouble() * th.toDouble()
            (outPixels / max(1.0, srcPixels)).coerceIn(0.05, 1.0)
        } else {
            0.5
        }

        val formatFactor = if (settings.outputFormat == OutputFormat.AVIF_10BIT) 0.88 else 1.0
        val rawEstimate = (sizeBytes.toDouble() * pixelRatio * qualityFactor * formatFactor).toLong()
        val maxEstimate = (sizeBytes * 0.85).toLong().coerceAtLeast(1L)
        return rawEstimate.coerceIn(minOf(MIN_ESTIMATED_BYTES, maxEstimate), maxEstimate)
    }

    fun estimateBatchOutputBytes(photos: List<PhotoItem>, settings: ConversionSettings): Long {
        return photos.sumOf { estimateHeicOutputBytes(it, settings) }
    }
}
