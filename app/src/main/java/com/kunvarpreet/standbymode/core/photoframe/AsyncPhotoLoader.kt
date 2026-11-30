package com.kunvarpreet.standbymode.core.photoframe

import android.content.ContentResolver
import android.graphics.ImageDecoder
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Asynchronous, lifecycle-safe image loader for local content URIs.
 * Uses Android's native ImageDecoder with downsampling and bounded in-memory caching.
 */
object AsyncPhotoLoader {
    private const val TAG = "AsyncPhotoLoader"
    private const val MAX_DECODE_DIMENSION = 1200

    private val cacheBytes = minOf(Runtime.getRuntime().maxMemory() / 8, 32L * 1024 * 1024).toInt()
    private val memoryCache = object : LruCache<PhotoCacheKey, DecodedPhoto>(cacheBytes) {
        override fun sizeOf(key: PhotoCacheKey, value: DecodedPhoto) = value.bitmap.allocationByteCount
    }
    // Crossfades and adjacent panes can request large bitmaps at the same time.
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val defaultSize = IntSize(MAX_DECODE_DIMENSION, MAX_DECODE_DIMENSION)

    fun getCachedPhoto(uriString: String, target: IntSize = defaultSize): DecodedPhoto? =
        memoryCache.get(PhotoCacheKey(uriString, target))

    fun getCachedBitmap(uriString: String): ImageBitmap? {
        return getCachedPhoto(uriString)?.imageBitmap
    }

    fun clearCache() {
        memoryCache.evictAll()
        FaceCropAnalyzer.clearCache()
    }

    /**
     * Decodes and downsamples a photo from a content URI off the main thread,
     * returning both native Bitmap (for ML Kit) and Compose ImageBitmap.
     */
    suspend fun loadPhoto(
        contentResolver: ContentResolver,
        uriString: String,
        targetWidth: Int = MAX_DECODE_DIMENSION,
        targetHeight: Int = MAX_DECODE_DIMENSION
    ): Result<DecodedPhoto> = withContext(decodeDispatcher) {
        val target = if (targetWidth > 0 && targetHeight > 0) IntSize(targetWidth, targetHeight) else defaultSize
        val key = PhotoCacheKey(uriString, target)
        val cached = memoryCache.get(key)
        if (cached != null) {
            return@withContext Result.success(cached)
        }

        val result = runCatching {
            val uri = uriString.toUri()
            val source = ImageDecoder.createSource(contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val size = PhotoFrameLogic.decodeSize(info.size.width, info.size.height, target)
                decoder.setTargetSize(size.width, size.height)
            }
            DecodedPhoto(imageBitmap = bitmap.asImageBitmap(), bitmap = bitmap)
        }
        ensureActive()
        result.onSuccess { photo ->
            if (photo.bitmap.allocationByteCount <= cacheBytes) memoryCache.put(key, photo)
        }.onFailure { e ->
            Log.w(TAG, "Failed to decode photo from URI: $uriString", e)
        }
    }

    /**
     * Legacy convenience wrapper returning ImageBitmap for callers that do not require raw Bitmap.
     */
    suspend fun loadPhotoBitmap(
        contentResolver: ContentResolver,
        uriString: String,
        targetWidth: Int = MAX_DECODE_DIMENSION,
        targetHeight: Int = MAX_DECODE_DIMENSION
    ): Result<ImageBitmap> {
        return loadPhoto(contentResolver, uriString, targetWidth, targetHeight).map { it.imageBitmap }
    }
}
