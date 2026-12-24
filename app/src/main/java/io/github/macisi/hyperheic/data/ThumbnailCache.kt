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

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun getCached(uri: Uri): Bitmap? = cache.get(uri.toString())

    suspend fun loadThumbnail(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val key = uri.toString()
        cache.get(key)?.let { if (!it.isRecycled) return@withContext it }

        val loaded = runCatching {
            context.contentResolver.loadThumbnail(uri, Size(THUMB_SIZE, THUMB_SIZE), null)
        }.getOrNull() ?: runCatching {
            loadFallbackThumbnail(uri)
        }.getOrNull()

        if (loaded != null && !loaded.isRecycled) {
            cache.put(key, loaded)
        }
        loaded
    }

    private fun loadFallbackThumbnail(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= THUMB_SIZE && bounds.outHeight / (sample * 2) >= THUMB_SIZE) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    companion object {
        private const val MAX_CACHE_BYTES = 16 * 1024 * 1024
        private const val THUMB_SIZE = 320
    }
}
