package io.github.macisi.hyperheic.data

import android.content.ContentUris
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import io.github.macisi.hyperheic.core.JpegMetadataInspector
import io.github.macisi.hyperheic.model.PhotoItem
import io.github.macisi.hyperheic.model.ScanFilter
import io.github.macisi.hyperheic.model.SortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

class MediaStoreScanner(private val context: Context) {

    suspend fun scanJpegs(
        cameraOnly: Boolean,
        filter: ScanFilter,
        sortOrder: SortOrder = SortOrder.DATE_DESC
    ): List<PhotoItem> = withContext(Dispatchers.IO) {
        val existingHeicKeys = queryExistingHeicKeys(cameraOnly)
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.MIME_TYPE
        )

        val selectionParts = mutableListOf<String>()
        val selectionArgs = mutableListOf<String>()

        selectionParts.add("${MediaStore.Images.Media.MIME_TYPE} = ?")
        selectionArgs.add("image/jpeg")

        if (cameraOnly) {
            selectionParts.add("${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?")
            selectionArgs.add("DCIM/Camera%")
        }

        val selection = selectionParts.joinToString(" AND ")
        val orderSql = when (sortOrder) {
            SortOrder.DATE_DESC -> "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_MODIFIED} DESC"
            SortOrder.SIZE_DESC -> "${MediaStore.Images.Media.SIZE} DESC, ${MediaStore.Images.Media.DATE_TAKEN} DESC"
        }

        val results = mutableListOf<PhotoItem>()
        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs.toTypedArray(),
            orderSql
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val relCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
            val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val dateTakenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val size = cursor.getLong(sizeCol)
                if (size <= 0L) continue

                val width = cursor.getInt(widthCol)
                val height = cursor.getInt(heightCol)

                val passesFilter = when (filter) {
                    ScanFilter.OVER_4K -> max(width, height) > 4096
                    ScanFilter.OVER_5MB -> size >= FIVE_MB_BYTES
                    ScanFilter.ALL_JPEG -> true
                }
                if (!passesFilter) continue

                val uri = ContentUris.withAppendedId(collection, id)
                val name = cursor.getString(nameCol) ?: "IMG_$id.jpg"
                val relPath = cursor.getString(relCol) ?: "DCIM/Camera/"
                val dateTaken = cursor.getLong(dateTakenCol)
                val dateMod = cursor.getLong(dateModCol)
                val mime = cursor.getString(mimeCol) ?: "image/jpeg"

                val isMotion = detectMotionPhoto(uri, name)
                val baseItem = PhotoItem(
                    id = id,
                    uri = uri,
                    displayName = name,
                    relativePath = relPath,
                    width = width,
                    height = height,
                    sizeBytes = size,
                    dateTakenMs = dateTaken,
                    dateModifiedSec = dateMod,
                    mimeType = mime,
                    isManualPick = false,
                    isMotionPhoto = isMotion
                )
                val alreadyConverted = existingHeicKeys.contains(baseItem.dedupKey) ||
                    existingHeicKeys.contains("pictures/hyperheic/${baseItem.baseFileName.lowercase()}")

                results.add(baseItem.copy(alreadyConverted = alreadyConverted))
            }
        }
        results
    }

    suspend fun resolvePickedUris(uris: List<Uri>): List<PhotoItem> = withContext(Dispatchers.IO) {
        val existingHeicKeys = runCatching { queryExistingHeicKeys(cameraOnly = false) }.getOrDefault(emptySet())
        uris.map { uri -> resolveSingleUri(uri, existingHeicKeys) }
    }

    private fun queryExistingHeicKeys(cameraOnly: Boolean): Set<String> {
        val keys = mutableSetOf<String>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH
        )
        val selection = if (cameraOnly) {
            "(${MediaStore.Images.Media.MIME_TYPE} = ? OR ${MediaStore.Images.Media.MIME_TYPE} = ? OR ${MediaStore.Images.Media.MIME_TYPE} = ?) " +
                "AND (${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? OR ${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?)"
        } else {
            "${MediaStore.Images.Media.MIME_TYPE} = ? OR ${MediaStore.Images.Media.MIME_TYPE} = ? OR ${MediaStore.Images.Media.MIME_TYPE} = ?"
        }
        val args = if (cameraOnly) {
            arrayOf("image/heic", "image/heif", "image/avif", "DCIM/Camera%", "Pictures/HyperHeic%")
        } else {
            arrayOf("image/heic", "image/heif", "image/avif")
        }

        try {
            context.contentResolver.query(collection, projection, selection, args, null)?.use { cursor ->
                val nameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val relCol = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val name = if (nameCol >= 0 && !cursor.isNull(nameCol)) cursor.getString(nameCol) else continue
                    val rel = if (relCol >= 0 && !cursor.isNull(relCol)) cursor.getString(relCol) else ""
                    val baseName = name.substringBeforeLast('.', missingDelimiterValue = name).lowercase()
                    val normRel = rel.trim().trimEnd('/').lowercase()
                    keys.add("$normRel/$baseName")
                }
            }
        } catch (_: Throwable) {
        }
        return keys
    }

    private fun detectMotionPhoto(uri: Uri, displayName: String): Boolean {
        if (JpegMetadataInspector.isMotionPhotoFileName(displayName)) return true
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                JpegMetadataInspector.isMotionPhotoQuick(stream, displayName)
            } ?: false
        }.getOrDefault(false)
    }

    private fun resolveSingleUri(uri: Uri, existingHeicKeys: Set<String>): PhotoItem {
        val resolver = context.contentResolver
        var id = uri.toString().hashCode().toLong()
        var displayName = "selected.jpg"
        var relativePath = "Pictures/HyperHeic/"
        var width = 0
        var height = 0
        var sizeBytes = 0L
        var dateTakenMs = 0L
        var dateModSec = 0L
        var mimeType = resolver.getType(uri) ?: "image/jpeg"

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            OpenableColumns.DISPLAY_NAME,
            OpenableColumns.SIZE,
            MediaStore.Images.Media.RELATIVE_PATH,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.MIME_TYPE
        )

        try {
            resolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getColumnIndex(MediaStore.Images.Media._ID)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { id = cursor.getLong(it) }
                    cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { displayName = cursor.getString(it) }
                    cursor.getColumnIndex(OpenableColumns.SIZE)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { sizeBytes = cursor.getLong(it) }
                    cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { relativePath = cursor.getString(it) }
                    cursor.getColumnIndex(MediaStore.Images.Media.WIDTH)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { width = cursor.getInt(it) }
                    cursor.getColumnIndex(MediaStore.Images.Media.HEIGHT)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { height = cursor.getInt(it) }
                    cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { dateTakenMs = cursor.getLong(it) }
                    cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { dateModSec = cursor.getLong(it) }
                    cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let { mimeType = cursor.getString(it) }
                }
            }
        } catch (_: Throwable) {
        }

        if (sizeBytes <= 0L) {
            try {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nIdx >= 0 && !c.isNull(nIdx)) displayName = c.getString(nIdx)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (sIdx >= 0 && !c.isNull(sIdx)) sizeBytes = c.getLong(sIdx)
                    }
                }
            } catch (_: Throwable) {
            }
        }

        if (width <= 0 || height <= 0) {
            try {
                resolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        width = opts.outWidth
                        height = opts.outHeight
                    }
                }
            } catch (_: Throwable) {
            }
        }

        if (sizeBytes <= 0L) {
            try {
                resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) sizeBytes = afd.length
                }
            } catch (_: Throwable) {
            }
        }

        val isMotion = detectMotionPhoto(uri, displayName)
        val item = PhotoItem(
            id = if (id > 0L) id else uri.toString().hashCode().toLong(),
            uri = uri,
            displayName = displayName,
            relativePath = relativePath,
            width = width,
            height = height,
            sizeBytes = sizeBytes,
            dateTakenMs = dateTakenMs,
            dateModifiedSec = dateModSec,
            mimeType = mimeType,
            isManualPick = true,
            isMotionPhoto = isMotion
        )
        val alreadyConverted = existingHeicKeys.contains(item.dedupKey) ||
            existingHeicKeys.contains("pictures/hyperheic/${item.baseFileName.lowercase()}")
        return item.copy(alreadyConverted = alreadyConverted)
    }

    companion object {
        const val FIVE_MB_BYTES = 5L * 1024L * 1024L
    }
}
