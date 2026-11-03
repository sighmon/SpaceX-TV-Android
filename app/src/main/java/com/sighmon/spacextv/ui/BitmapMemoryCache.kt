package com.sighmon.spacextv.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import com.sighmon.spacextv.data.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Shared, byte-bounded cache. Per-URL locks coalesce tile and gallery requests. */
internal object BitmapMemoryCache {
    private val images = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).coerceAtMost(64L * 1024 * 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val locks = Array(32) { Mutex() }
    private val http = HttpClient()

    fun get(url: String?): Bitmap? = if (url.isNullOrBlank()) null else images.get(url)
    fun put(url: String, bitmap: Bitmap) { images.put(url, bitmap) }

    suspend fun load(url: String): Bitmap? {
        get(url)?.let { return it }
        return locks[(url.hashCode() and Int.MAX_VALUE) % locks.size].withLock {
            get(url)?.let { return@withLock it }
            try {
                val bytes = http.getBytes(url)
                withContext(Dispatchers.Default) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported or invalid image data" }
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = imageSampleSize(bounds.outWidth, bounds.outHeight)
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.also { put(url, it) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // Keep failures visible in logcat without logging signed URL query parameters.
                Log.w("SpaceXTVImages", "Image load failed (${error.javaClass.simpleName}) for ${url.substringBefore('?')}")
                null
            }
        }
    }
}
