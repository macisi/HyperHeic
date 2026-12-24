package io.github.macisi.hyperheic.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ThumbnailCache(private val context: Context) {

    private val maxCacheBytes: Int = (Runtime.getRuntime().maxMemory() / 16L)
        .coerceIn(MIN_CACHE_BYTES, MAX_CACHE_BYTES)
        .toInt()

    private val cache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun getCached(uri: Uri): Bitmap? = cache.get(uri.toString())

    fun evictAll() {
        cache.evictAll()
    }

    fun trimToHalf() {
        cache.trimToSize(maxCacheBytes / 2)
    }

    suspend fun loadThumbnail(uri: Uri, targetSizePx: Int = THUMB_SIZE): Bitmap? = withContext(Dispatchers.IO) {
        val key = "${uri}_$targetSizePx"
        cache.get(key)?.let { if (!it.isRecycled) return@withContext it }
        if (targetSizePx == THUMB_SIZE) {
            cache.get(uri.toString())?.let { if (!it.isRecycled) return@withContext it }
        }

        val loaded = runCatching {
            context.contentResolver.loadThumbnail(uri, Size(targetSizePx, targetSizePx), null)
        }.getOrNull() ?: runCatching {
            loadFallbackThumbnail(uri, targetSizePx)
        }.getOrNull()

        if (loaded != null && !loaded.isRecycled) {
            cache.put(if (targetSizePx == THUMB_SIZE) uri.toString() else key, loaded)
        }
        loaded
    }

    private fun loadFallbackThumbnail(uri: Uri, targetSizePx: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetSizePx && bounds.outHeight / (sample * 2) >= targetSizePx) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    companion object {
        private const val MIN_CACHE_BYTES = 8L * 1024L * 1024L
        private const val MAX_CACHE_BYTES = 24L * 1024L * 1024L
        const val THUMB_SIZE = 320
        const val DETAIL_SIZE = 1080
    }
}
