package com.photoeditor.app

/**
 * [ThumbnailLoader] 메모리 캐시의 키 규칙.
 *
 * 썸네일은 "요청 픽셀 크기를 버킷으로 올림"한 값과 URI를 `bucket|uri` 꼴로 묶어 캐시한다.
 * 재편집 [저장]처럼 **같은 URI의 파일 내용이 바뀌는** 경우, URI가 그대로라 캐시가 그대로면
 * 예전 그림이 계속 보인다. 그래서 "이 URI의 캐시 키가 무엇인지"를 화면 코드와 분리해 두고,
 * [ThumbnailLoader.invalidate]와 단위 테스트가 같은 규칙을 함께 쓴다.
 *
 * 안드로이드 클래스에 기대지 않는 순수 Kotlin이라 JVM 단위 테스트에서 그대로 검증한다.
 */
internal object ThumbnailCacheKeys {

    /** 화면 칸 크기를 올림해 맞추는 썸네일 크기 버킷(px). */
    val SIZE_BUCKETS = intArrayOf(128, 192, 256, 384, 512, 768, 1024)

    /** 요청 크기가 없을 때 쓰는 기본 버킷(px). */
    const val DEFAULT_BUCKET = 256

    /** 요청 픽셀 크기를 캐시·디코딩 버킷으로 올림한다. */
    fun bucketFor(requestedPx: Int): Int {
        if (requestedPx <= 0) return DEFAULT_BUCKET
        return SIZE_BUCKETS.firstOrNull { it >= requestedPx } ?: SIZE_BUCKETS.last()
    }

    /** 한 URI의 캐시 키. 버킷과 URI를 `|`로 잇는다. */
    fun key(uri: String, bucket: Int): String = "$bucket|$uri"

    /** 이 URI가 캐시에 가질 수 있는 모든 키(버킷마다 하나). */
    fun keysFor(uri: String): List<String> = SIZE_BUCKETS.map { key(uri, it) }

    /**
     * 캐시 키가 이 URI의 것인지.
     * URI 문자열이 다른 항목을 잘못 지우지 않도록 버킷 목록까지 맞춰 본다.
     */
    fun matches(cacheKey: String, uri: String): Boolean =
        uri.isNotEmpty() && SIZE_BUCKETS.any { bucket -> cacheKey == key(uri, bucket) }
}
