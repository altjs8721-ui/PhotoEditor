package com.photoeditor.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 그리드 썸네일 로딩 파이프라인.
 *
 * 1,000장이 넘는 갤러리를 열면 칸마다 원본을 다시 디코딩하면서 빈 칸이 오래 남았다.
 * 여기서는 세 가지를 함께 한다.
 *
 * - **MediaStore 썸네일 우선**: `ContentResolver.loadThumbnail`은 시스템이 미리 만들어 둔
 *   축소본을 주므로 원본 디코딩보다 훨씬 빠르다. 실패하면 ImageDecoder/BitmapFactory로 넘어간다.
 * - **썸네일 크기 버킷**: 화면 칸 크기를 128~1024px 버킷으로 올림해, 같은 크기 칸끼리 캐시를 공유한다.
 * - **메모리 LRU 캐시 + 동시 디코딩 제한**: 스크롤로 지나간 칸은 다시 그릴 때 캐시에서 바로 나오고,
 *   한꺼번에 수십 장을 디코딩해 IO를 막히게 하지 않도록 동시에 4장까지만 읽는다.
 *
 * 재편집 [저장]은 같은 URI(또는 같은 앨범의 같은 파일명)의 내용만 바꾸므로, 저장이 끝난 뒤
 * [invalidate]로 그 URI의 캐시를 걷어내야 앨범·갤러리 칸이 예전 그림으로 남지 않는다.
 */
internal object ThumbnailLoader {

    /** 캐시 키·디코딩 크기에 쓰는 썸네일 크기 버킷(px). 규칙은 [ThumbnailCacheKeys]에 있다. */
    private val SIZE_BUCKETS get() = ThumbnailCacheKeys.SIZE_BUCKETS

    /** 한 번에 읽는 썸네일 수. 많을수록 빨라 보이지만 디코딩·IO가 서로를 밀어낸다. */
    private const val MAX_PARALLEL_DECODES = 4

    private val semaphore = Semaphore(MAX_PARALLEL_DECODES)

    private val cache = object : LruCache<String, Bitmap>(cacheSizeBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun cacheSizeBytes(): Int {
        // 앱 메모리의 1/8, 최대 64MB. 화면 여러 장을 들고 있어도 OOM이 나지 않는 선.
        val eighth = (Runtime.getRuntime().maxMemory() / 8).coerceAtLeast(16L * 1024 * 1024)
        return eighth.coerceAtMost(64L * 1024 * 1024).toInt()
    }

    /** 요청 픽셀 크기를 캐시·디코딩 버킷으로 올림한다. */
    fun bucketSize(requestedPx: Int): Int = ThumbnailCacheKeys.bucketFor(requestedPx)

    private fun key(uri: Uri, bucket: Int): String = ThumbnailCacheKeys.key(uri.toString(), bucket)

    /**
     * 이 URI로 캐시해 둔 썸네일을 모두 버린다.
     * 재편집 [저장]이 같은 파일을 덮어썼을 때(URI가 그대로일 때) 부른다.
     */
    fun invalidate(uri: Uri?) {
        if (uri == null) return
        val target = uri.toString()
        synchronized(cache) {
            cache.snapshot().keys
                .filter { cacheKey -> ThumbnailCacheKeys.matches(cacheKey, target) }
                .forEach { cacheKey -> cache.remove(cacheKey) }
        }
    }

    /** 캐시에 이미 있는 썸네일. 없으면 null(로딩 표시를 유지한다). */
    fun cached(uri: Uri?, bucket: Int): Bitmap? {
        if (uri == null) return null
        return cache.get(key(uri, bucket))
    }

    /**
     * 썸네일을 읽는다. 캐시에 있으면 바로 돌려주고, 없으면 동시 디코딩 수 제한 안에서 읽는다.
     * 화면에서 사라진 칸의 요청은 호출한 쪽 코루틴이 취소되며 [withPermit]에서 빠진다.
     */
    suspend fun load(context: Context, uri: Uri?, bucket: Int): Bitmap? {
        if (uri == null) return null
        val safeBucket = bucket.coerceIn(SIZE_BUCKETS.first(), SIZE_BUCKETS.last())
        val cacheKey = key(uri, safeBucket)
        cache.get(cacheKey)?.let { return it }
        return semaphore.withPermit {
            // 기다리는 동안 다른 칸이 같은 썸네일을 채웠을 수 있다.
            cache.get(cacheKey)?.let { return@withPermit it }
            val bitmap = withContext(Dispatchers.IO) { decode(context, uri, safeBucket) } ?: return@withPermit null
            cache.put(cacheKey, bitmap)
            bitmap
        }
    }

    private fun decode(context: Context, uri: Uri, bucket: Int): Bitmap? {
        // 1) 시스템이 만들어 둔 MediaStore 썸네일(가장 빠르다).
        runCatching {
            context.contentResolver.loadThumbnail(uri, android.util.Size(bucket, bucket), null)
        }.getOrNull()?.let { return it }
        // 2) ImageDecoder(HEIC 포함 대부분 포맷)로 목표 크기에 맞춰 디코딩.
        decodeWithImageDecoder(context, uri, bucket)?.let { return it }
        // 3) ImageDecoder가 열지 못하는 포맷은 샘플링 디코딩.
        return decodeSampled(context, uri, bucket)
    }

    private fun decodeWithImageDecoder(context: Context, uri: Uri, bucket: Int): Bitmap? = runCatching {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val width = info.size.width
            val height = info.size.height
            if (width > 0 && height > 0) {
                val scale = minOf(1f, bucket.toFloat() / maxOf(width, height).toFloat())
                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1)
                )
            }
        }
    }.getOrNull()

    private fun decodeSampled(context: Context, uri: Uri, bucket: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        var sampleSize = 1
        while (bucket > 0 && maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > bucket) sampleSize *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    }.getOrNull()
}
