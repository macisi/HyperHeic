package io.github.macisi.hyperheic.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Gainmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import androidx.heifwriter.HeifWriter
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.model.ConversionSettings
import io.github.macisi.hyperheic.model.HdrStatus
import io.github.macisi.hyperheic.model.ItemConversionResult
import io.github.macisi.hyperheic.model.PhotoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.max

class HeicConverter(private val context: Context) {

    fun hasEnoughFreeSpace(estimatedOutputBytes: Long): Boolean {
        return runCatching {
            val stat = StatFs(Environment.getExternalStorageDirectory().path)
            val minRequired = max(64L * 1024L * 1024L, estimatedOutputBytes * 2L)
            stat.availableBytes >= minRequired
        }.getOrDefault(true)
    }

    suspend fun convert(source: PhotoItem, settings: ConversionSettings): ItemConversionResult =
        withContext(Dispatchers.IO) {
            val runId = UUID.randomUUID().toString().take(8)
            val tempBaseFile = File(context.cacheDir, "heic_base_$runId.heic")
            val tempColorFile = File(context.cacheDir, "heic_colr_$runId.heic")
            val tempGainmapFile = File(context.cacheDir, "heic_gm_$runId.heic")
            val tempHdrFile = File(context.cacheDir, "heic_hdr_$runId.heic")

            var decodedBitmap: Bitmap? = null
            var argbBitmap: Bitmap? = null
            var gainmapArgbBitmap: Bitmap? = null

            try {
                val readUri = resolveReadUri(source.uri)

                val headerInfo = runCatching {
                    context.contentResolver.openInputStream(readUri)?.use { stream ->
                        JpegMetadataInspector.inspectHeader(
                            inputStream = stream,
                            displayName = source.displayName
                        )
                    }
                }.getOrNull() ?: JpegHeaderInfo(
                    isMotionPhoto = JpegMetadataInspector.isMotionPhotoFileName(source.displayName)
                )

                // Motion Photo protection: avoid silently stripping the appended MP4 video
                if ((source.isMotionPhoto || headerInfo.isMotionPhoto) && settings.skipMotionPhotos) {
                    return@withContext ItemConversionResult(
                        source = source,
                        success = false,
                        skippedMotionPhoto = true,
                        errorMessage = context.getString(R.string.error_skipped_motion_photo)
                    )
                }

                val rawExifBytes = if (settings.preserveExif) headerInfo.rawExifBytes else null
                val iccProfileBytes = if (settings.preserveColorProfile) headerInfo.iccProfileBytes else null

                val resolvedDateTakenMs = if (source.dateTakenMs > 0L) {
                    source.dateTakenMs
                } else if (settings.preserveExif) {
                    readDateTakenFromExif(readUri)
                } else {
                    0L
                }

                var targetW = 0
                var targetH = 0
                val imageSource = ImageDecoder.createSource(context.contentResolver, readUri)
                decodedBitmap = ImageDecoder.decodeBitmap(imageSource) { decoder, info, _ ->
                    val (w, h) = ResolutionCalculator.calculateTargetSize(
                        srcWidth = info.size.width,
                        srcHeight = info.size.height,
                        preset = settings.resolutionPreset,
                        customLongEdge = settings.customLongEdge
                    )
                    targetW = w
                    targetH = h
                    decoder.setTargetSize(w, h)
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                }

                if (targetW <= 0 || targetH <= 0) {
                    val (w, h) = ResolutionCalculator.calculateTargetSize(
                        srcWidth = decodedBitmap.width,
                        srcHeight = decodedBitmap.height,
                        preset = settings.resolutionPreset,
                        customLongEdge = settings.customLongEdge
                    )
                    targetW = w
                    targetH = h
                }

                val sourceGainmap: Gainmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    if (decodedBitmap.hasGainmap()) decodedBitmap.gainmap else null
                } else {
                    null
                }

                argbBitmap = normalizeBitmapForHeif(decodedBitmap, targetW, targetH)
                if (argbBitmap !== decodedBitmap) {
                    decodedBitmap.recycle()
                    decodedBitmap = null
                }

                val patchedExif = if (rawExifBytes != null) {
                    JpegExifPatcher.patchExifDimensionsAndOrientation(rawExifBytes, targetW, targetH)
                } else {
                    null
                }

                encodeHeicFile(
                    bitmap = argbBitmap,
                    outputFile = tempBaseFile,
                    quality = settings.quality.coerceIn(60, 98),
                    exifBytes = patchedExif
                )

                // Release full-size primary bitmap immediately to minimize peak RAM (Fair Memory)
                if (argbBitmap === decodedBitmap) {
                    decodedBitmap = null
                }
                if (!argbBitmap.isRecycled) {
                    argbBitmap.recycle()
                }
                argbBitmap = null

                var finalFile = tempBaseFile
                var colorProfilePreserved = false
                var hdrStatus = when {
                    sourceGainmap == null -> HdrStatus.NOT_HDR
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> HdrStatus.DISABLED_OR_UNSUPPORTED
                    !settings.preserveUltraHdr -> HdrStatus.DISABLED_OR_UNSUPPORTED
                    else -> HdrStatus.FALLBACK_TO_SDR
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    settings.preserveUltraHdr &&
                    sourceGainmap != null
                ) {
                    val gmSuccess = runCatching {
                        val gmContents = sourceGainmap.gainmapContents
                        val gmW = (gmContents.width and 1.inv()).coerceAtLeast(2)
                        val gmH = (gmContents.height and 1.inv()).coerceAtLeast(2)
                        val gmNormalized = normalizeBitmapForHeif(gmContents, gmW, gmH)
                        gainmapArgbBitmap = gmNormalized

                        encodeHeicFile(
                            bitmap = gmNormalized,
                            outputFile = tempGainmapFile,
                            quality = 85,
                            exifBytes = null
                        )

                        // Free gainmap bitmap before reading HEIC containers into memory
                        if (!gmNormalized.isRecycled) {
                            gmNormalized.recycle()
                        }
                        gainmapArgbBitmap = null

                        val ratioMin = sourceGainmap.ratioMin
                        val ratioMax = sourceGainmap.ratioMax
                        val gamma = sourceGainmap.gamma
                        val epsSdr = sourceGainmap.epsilonSdr
                        val epsHdr = sourceGainmap.epsilonHdr
                        val params = Iso21496MetadataEncoder.GainmapParams(
                            ratioMin = ratioMin,
                            ratioMax = ratioMax,
                            gamma = gamma,
                            epsilonSdr = epsSdr,
                            epsilonHdr = epsHdr,
                            minDisplayRatioForHdrTransition = sourceGainmap.minDisplayRatioForHdrTransition,
                            displayRatioForFullHdr = sourceGainmap.displayRatioForFullHdr,
                            isMultichannel = Iso21496MetadataEncoder.isMultichannel(
                                ratioMin, ratioMax, gamma, epsSdr, epsHdr
                            )
                        )
                        val tmapPayload = Iso21496MetadataEncoder.encodeTmapPayload(params)

                        val baseBytes = tempBaseFile.readBytes()
                        val gainBytes = tempGainmapFile.readBytes()

                        val merged = HeicGainmapMuxer.mergeBaseAndGainmap(
                            baseHeic = baseBytes,
                            gainmapHeic = gainBytes,
                            tmapPayload = tmapPayload,
                            primaryWidth = targetW,
                            primaryHeight = targetH,
                            iccProfile = iccProfileBytes
                        ) ?: return@runCatching false

                        tempHdrFile.writeBytes(merged)
                        if (validateHeicWithGainmap(tempHdrFile, targetW, targetH)) {
                            colorProfilePreserved = iccProfileBytes != null
                            true
                        } else if (iccProfileBytes != null) {
                            // Retry HDR muxing without ICC colr in case vendor decoder dislikes colr+tmap
                            val mergedNoIcc = HeicGainmapMuxer.mergeBaseAndGainmap(
                                baseHeic = baseBytes,
                                gainmapHeic = gainBytes,
                                tmapPayload = tmapPayload,
                                primaryWidth = targetW,
                                primaryHeight = targetH,
                                iccProfile = null
                            ) ?: return@runCatching false
                            tempHdrFile.writeBytes(mergedNoIcc)
                            colorProfilePreserved = false
                            validateHeicWithGainmap(tempHdrFile, targetW, targetH)
                        } else {
                            false
                        }
                    }.getOrDefault(false)

                    if (gmSuccess) {
                        finalFile = tempHdrFile
                        hdrStatus = HdrStatus.PRESERVED_ISO_21496
                    } else {
                        finalFile = tempBaseFile
                        hdrStatus = HdrStatus.FALLBACK_TO_SDR
                    }
                }

                // Inject Display P3 / ICC color profile into SDR output (or HDR fallback)
                if (!colorProfilePreserved && iccProfileBytes != null && finalFile === tempBaseFile) {
                    val colrOk = runCatching {
                        val withIcc = HeicGainmapMuxer.injectIccProfile(
                            baseHeic = tempBaseFile.readBytes(),
                            iccProfile = iccProfileBytes
                        ) ?: return@runCatching false
                        tempColorFile.writeBytes(withIcc)
                        validateHeicFile(tempColorFile, targetW, targetH)
                    }.getOrDefault(false)
                    if (colrOk) {
                        finalFile = tempColorFile
                        colorProfilePreserved = true
                    }
                }

                if (!validateHeicFile(finalFile, targetW, targetH)) {
                    throw IllegalStateException(context.getString(R.string.error_verify_failed))
                }

                val outputDisplayName = buildOutputName(source.displayName)
                val targetRelativePath = resolveOutputFolder(source.relativePath, settings.preserveOriginalFolder)
                val outputSizeBytes = finalFile.length()

                val outputUri = commitToMediaStore(
                    file = finalFile,
                    displayName = outputDisplayName,
                    relativePath = targetRelativePath,
                    dateTakenMs = resolvedDateTakenMs
                )

                ItemConversionResult(
                    source = source,
                    success = true,
                    outputUri = outputUri,
                    outputDisplayName = outputDisplayName,
                    outputWidth = targetW,
                    outputHeight = targetH,
                    outputSizeBytes = outputSizeBytes,
                    exifPreserved = patchedExif != null,
                    hdrStatus = hdrStatus,
                    colorProfilePreserved = colorProfilePreserved && headerInfo.isDisplayP3
                )
            } catch (e: Throwable) {
                ItemConversionResult(
                    source = source,
                    success = false,
                    errorMessage = e.message ?: e.javaClass.simpleName
                )
            } finally {
                gainmapArgbBitmap?.let { if (!it.isRecycled) it.recycle() }
                argbBitmap?.let { if (!it.isRecycled) it.recycle() }
                decodedBitmap?.let { if (!it.isRecycled) it.recycle() }
                tempBaseFile.delete()
                tempColorFile.delete()
                tempGainmapFile.delete()
                tempHdrFile.delete()
            }
        }

    private fun resolveReadUri(uri: Uri): Uri {
        return try {
            MediaStore.setRequireOriginal(uri)
        } catch (_: SecurityException) {
            uri
        } catch (_: UnsupportedOperationException) {
            uri
        }
    }

    private fun readDateTakenFromExif(uri: Uri): Long {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val dateStr = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                    ?: return@use 0L
                val fmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getDefault()
                }
                fmt.parse(dateStr)?.time ?: 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private fun normalizeBitmapForHeif(bitmap: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val needsResize = bitmap.width != targetW || bitmap.height != targetH
        val needsConfig = bitmap.config != Bitmap.Config.ARGB_8888
        if (!needsResize && !needsConfig) return bitmap

        val scaled = if (needsResize) bitmap.scale(targetW, targetH) else bitmap
        if (scaled.config == Bitmap.Config.ARGB_8888) {
            return scaled
        }

        val argb = scaled.copy(Bitmap.Config.ARGB_8888, false)
        if (scaled !== bitmap) {
            scaled.recycle()
        }
        return argb
    }

    private fun encodeHeicFile(
        bitmap: Bitmap,
        outputFile: File,
        quality: Int,
        exifBytes: ByteArray?
    ) {
        val width = bitmap.width
        val height = bitmap.height
        val gridEnabled = width > 512 || height > 512

        val writer = HeifWriter.Builder(
            outputFile.absolutePath,
            width,
            height,
            HeifWriter.INPUT_MODE_BITMAP
        )
            .setQuality(quality)
            .setGridEnabled(gridEnabled)
            .setMaxImages(1)
            .setPrimaryIndex(0)
            .build()

        try {
            writer.start()
            writer.addBitmap(bitmap)
            if (exifBytes != null && exifBytes.size > 6) {
                writer.addExifData(0, exifBytes, 0, exifBytes.size)
            }
            writer.stop(15_000)
        } finally {
            (writer as AutoCloseable).close()
        }
    }

    private fun validateHeicFile(file: File, expectedW: Int, expectedH: Int): Boolean {
        if (!file.exists() || file.length() <= 0L) return false
        return runCatching {
            var decodedW = 0
            var decodedH = 0
            val source = ImageDecoder.createSource(file)
            val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decodedW = info.size.width
                decodedH = info.size.height
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(8)
            }
            bmp.recycle()
            decodedW == expectedW && decodedH == expectedH
        }.getOrDefault(false)
    }

    /**
     * Checks decoded dimensions & Gainmap presence with downsampled decoding first
     * to avoid holding a second full-resolution 8K bitmap in RAM.
     */
    private fun validateHeicWithGainmap(file: File, expectedW: Int, expectedH: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        if (!file.exists() || file.length() <= 0L) return false
        for (sampleSize in intArrayOf(8, 4, 1)) {
            val result = runCatching {
                var decodedW = 0
                var decodedH = 0
                val source = ImageDecoder.createSource(file)
                val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decodedW = info.size.width
                    decodedH = info.size.height
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    if (sampleSize > 1) {
                        decoder.setTargetSampleSize(sampleSize)
                    }
                }
                val hasGm = bmp.hasGainmap()
                bmp.recycle()
                if (decodedW != expectedW || decodedH != expectedH) {
                    return@runCatching false
                }
                hasGm
            }.getOrNull()
            if (result == true) return true
            if (result == null) return false
        }
        return false
    }

    private fun commitToMediaStore(
        file: File,
        displayName: String,
        relativePath: String,
        dateTakenMs: Long
    ): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/heic")
            put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Images.Media.IS_PENDING, 1)
            if (dateTakenMs > 0L) {
                put(MediaStore.Images.Media.DATE_TAKEN, dateTakenMs)
            }
        }

        val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException(context.getString(R.string.error_create_output))

        try {
            resolver.openOutputStream(itemUri, "w")?.use { output ->
                FileInputStream(file).use { input ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException(context.getString(R.string.error_write_output))

            val publishValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
                if (dateTakenMs > 0L) {
                    put(MediaStore.Images.Media.DATE_TAKEN, dateTakenMs)
                }
            }
            resolver.update(itemUri, publishValues, null, null)

            if (dateTakenMs > 0L) {
                try {
                    val timeValues = ContentValues().apply {
                        put(MediaStore.Images.Media.DATE_MODIFIED, dateTakenMs / 1000L)
                    }
                    resolver.update(itemUri, timeValues, null, null)
                } catch (_: Throwable) {
                }
            }

            return itemUri
        } catch (e: Throwable) {
            try {
                resolver.delete(itemUri, null, null)
            } catch (_: Throwable) {
            }
            throw e
        }
    }

    private fun buildOutputName(originalName: String): String {
        val dotIndex = originalName.lastIndexOf('.')
        val baseName = if (dotIndex > 0) originalName.substring(0, dotIndex) else originalName
        return "$baseName.heic"
    }

    private fun resolveOutputFolder(originalRelativePath: String, preserveOriginal: Boolean): String {
        val normalized = originalRelativePath.trim()
        return if (
            preserveOriginal &&
            (normalized.startsWith("DCIM/", ignoreCase = true) ||
                normalized.startsWith("Pictures/", ignoreCase = true))
        ) {
            if (normalized.endsWith("/")) normalized else "$normalized/"
        } else {
            "Pictures/HyperHeic/"
        }
    }
}
