package com.photoeditor.app

import android.content.SharedPreferences

/**
 * 사진 즐겨찾기(하트)를 기기에 저장하는 최소한의 키-값 저장소.
 *
 * Room 스키마를 건드리지 않고 앱을 껐다 켜도 남아야 하므로 `SharedPreferences`를 쓰지만,
 * 단위 테스트가 저장소를 가짜로 바꿔 끼울 수 있게 인터페이스를 사이에 둔다.
 */
internal interface FavoriteStorage {
    fun getStrings(key: String): Set<String>
    fun putStrings(key: String, values: Set<String>)
}

/** [SharedPreferences]를 쓰는 실제 저장소. */
internal class SharedPrefsFavoriteStorage(
    private val prefs: SharedPreferences
) : FavoriteStorage {
    override fun getStrings(key: String): Set<String> =
        prefs.getStringSet(key, emptySet()).orEmpty().toSet()

    override fun putStrings(key: String, values: Set<String>) {
        prefs.edit().putStringSet(key, values.toSet()).apply()
    }
}

internal const val FAVORITES_PREFS_NAME = "favorite_photos"
private const val FAVORITE_URIS_KEY = "favorite_uris"

/**
 * 즐겨찾기한 사진의 MediaStore URI 문자열 집합을 기기에 남긴다.
 *
 * 앨범 이름 변경·병합은 MediaStore URI를 그대로 두므로 키를 바꿀 필요가 없고,
 * 편집본을 새 파일로 교체했을 때만 [remapFavoriteUri]로 키를 옮긴다.
 */
internal class FavoritePhotoStore(
    private val storage: FavoriteStorage
) {
    fun uris(): Set<String> = storage.getStrings(FAVORITE_URIS_KEY).filter { it.isNotBlank() }.toSet()

    fun save(uris: Set<String>) {
        storage.putStrings(FAVORITE_URIS_KEY, uris.filter { it.isNotBlank() }.toSet())
    }
}

/**
 * 선택한 사진들이 모두 즐겨찾기면 전부 해제하고, 하나라도 아니면 전부 등록한다.
 * (다중 선택 바의 [즐겨찾기] 버튼 규칙)
 */
internal fun toggleFavorites(current: Set<String>, uris: Collection<String>): Set<String> {
    val targets = uris.filter { it.isNotBlank() }.toSet()
    if (targets.isEmpty()) return current
    return if (targets.all { it in current }) current - targets else current + targets
}

/** 편집본이 새 URI로 바뀌었을 때(재편집 교체 저장) 즐겨찾기 키를 새 URI로 옮긴다. */
internal fun remapFavoriteUri(current: Set<String>, oldUri: String, newUri: String): Set<String> {
    if (oldUri.isBlank() || newUri.isBlank() || oldUri == newUri || oldUri !in current) return current
    return (current - oldUri) + newUri
}

/** 지금 기기에 남아 있는 URI만 즐겨찾기에 유지한다(영구 삭제된 사진 키 정리). */
internal fun retainFavorites(current: Set<String>, existing: Set<String>): Set<String> =
    current.filterTo(mutableSetOf()) { it in existing }
