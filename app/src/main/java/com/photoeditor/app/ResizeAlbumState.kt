package com.photoeditor.app

import android.content.SharedPreferences

/**
 * `용량 조절` 앨범 하나의 압축 상태.
 *
 * @property beforeBytes 압축 전 앨범 총 용량. 아직 압축하지 않았거나 크기를 몰랐으면 0.
 * @property compressed 이 앨범에 `용량 조절` 압축을 한 번이라도 끝냈는지.
 */
internal data class ResizeAlbumState(
    val beforeBytes: Long = 0L,
    val compressed: Boolean = false
) {
    val hasBefore: Boolean get() = beforeBytes > 0L
}

/**
 * 압축 상태를 기기에 남기는 최소한의 키-값 저장소.
 *
 * Room 스키마를 건드리지 않고 앱을 껐다 켜도 남아야 하므로 `SharedPreferences`를 쓰지만,
 * 단위 테스트가 저장소를 가짜로 바꿔 끼울 수 있게 이 인터페이스를 사이에 둔다.
 */
internal interface ResizeAlbumStateStorage {
    fun getLong(key: String, defaultValue: Long): Long
    fun putLong(key: String, value: Long)
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun remove(key: String)

    /** 지금 저장된 키들. 남은 앨범 기록을 찾을 때 쓴다. */
    fun keys(): Set<String>
}

/** [SharedPreferences]를 쓰는 실제 저장소. */
internal class SharedPrefsResizeAlbumStateStorage(
    private val prefs: SharedPreferences
) : ResizeAlbumStateStorage {
    override fun getLong(key: String, defaultValue: Long): Long = prefs.getLong(key, defaultValue)

    override fun putLong(key: String, value: Long) {
        prefs.edit().putLong(key, value).apply()
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    override fun keys(): Set<String> = prefs.all.keys.toSet()
}

internal const val RESIZE_STATE_PREFS_NAME = "resize_album_state"

/** 용량 조절 앨범 경로 하나를 저장 키 조각으로 바꾼다. 끝의 `/`는 붙여도 되고 빼도 같게 본다. */
internal fun resizeStatePathKey(relativePath: String): String? {
    val normalized = relativePath.trim().trimEnd('/')
    return normalized.ifBlank { null }
}

/**
 * `용량 조절` 앨범 경로별 압축 전 용량·완료 여부를 기기에 저장하고 읽는다.
 *
 * 앨범이 병합되거나 폴더가 새로 만들어지면 [clear]로 지운다. 지우지 않은 오래된 기록은
 * 지금 보이는 앨범이 없으면 화면에 쓰이지 않으므로 그대로 두어도 무해하다.
 */
internal class ResizeAlbumStateStore(
    private val storage: ResizeAlbumStateStorage
) {
    fun stateOf(relativePath: String): ResizeAlbumState {
        val path = resizeStatePathKey(relativePath) ?: return ResizeAlbumState()
        val before = storage.getLong(beforeKey(path), 0L).coerceAtLeast(0L)
        val done = storage.getBoolean(doneKey(path), false)
        return ResizeAlbumState(beforeBytes = before, compressed = done)
    }

    /**
     * 압축이 끝난 앨범을 기록한다.
     *
     * 압축 전 용량은 **처음 압축할 때의 값**을 남긴다. 같은 앨범을 더 압축해도 칩에는
     * "처음 크기 → 지금 크기"가 보여야 원래 얼마였는지 알 수 있기 때문이다.
     */
    fun markCompleted(relativePath: String, runBeforeBytes: Long) {
        val path = resizeStatePathKey(relativePath) ?: return
        val existing = storage.getLong(beforeKey(path), 0L)
        val before = resizeBeforeBytesToKeep(existing, runBeforeBytes)
        if (before > 0L) {
            storage.putLong(beforeKey(path), before)
        } else {
            storage.remove(beforeKey(path))
        }
        storage.putBoolean(doneKey(path), true)
    }

    /** 앨범이 병합되거나 사라졌을 때 그 경로의 기록을 지운다. */
    fun clear(relativePath: String) {
        val path = resizeStatePathKey(relativePath) ?: return
        storage.remove(beforeKey(path))
        storage.remove(doneKey(path))
    }

    /** 여러 앨범 기록을 한 번에 지운다(앨범 병합). */
    fun clearAll(relativePaths: Collection<String>) {
        relativePaths.forEach { clear(it) }
    }

    /**
     * 지금 화면에 없는 앨범의 기록을 정리한다.
     *
     * [presentPaths]는 이번에 확인한 `용량 조절` 앨범 경로들이며, 확인이 온전히 끝났을 때만 부른다.
     */
    fun pruneMissing(presentPaths: Collection<String>) {
        val keep = presentPaths.mapNotNull { resizeStatePathKey(it) }.toSet()
        val stored = storage.keys()
            .filter { it.startsWith(BEFORE_KEY_PREFIX) || it.startsWith(DONE_KEY_PREFIX) }
        val storedPaths = stored
            .map { key ->
                when {
                    key.startsWith(BEFORE_KEY_PREFIX) -> key.removePrefix(BEFORE_KEY_PREFIX)
                    else -> key.removePrefix(DONE_KEY_PREFIX)
                }
            }
            .filter { it.isNotBlank() }
            .toSet()
        (storedPaths - keep).forEach { clear(it) }
    }

    private fun beforeKey(path: String): String = "$BEFORE_KEY_PREFIX$path"

    private fun doneKey(path: String): String = "$DONE_KEY_PREFIX$path"

    private companion object {
        const val BEFORE_KEY_PREFIX = "before:"
        const val DONE_KEY_PREFIX = "done:"
    }
}

// ---------------------------------------------------------------------------
// 순수 계산 — 저장 값과 표시 문구
// ---------------------------------------------------------------------------

/**
 * 압축 전 용량으로 남길 값. 이미 기록된 값이 있으면 그대로 두고(처음 크기), 없을 때만 이번 값을 쓴다.
 */
internal fun resizeBeforeBytesToKeep(existingBeforeBytes: Long, runBeforeBytes: Long): Long =
    if (existingBeforeBytes > 0L) existingBeforeBytes else runBeforeBytes.coerceAtLeast(0L)

/**
 * 이번 압축을 "완료"로 기록할지.
 *
 * 한 장이라도 실제로 줄였으면 완료다. 아무것도 줄이지 않았어도 실패가 없었다면
 * 이미 목표 이하이던 앨범이므로 압축을 끝낸 것으로 본다.
 */
internal fun shouldMarkResizeCompleted(replacedCount: Int, failedCount: Int): Boolean =
    replacedCount > 0 || failedCount <= 0

/**
 * 카드에 띄울 용량 칩 문구.
 *
 * - 압축 전: 지금 총 용량 하나 (`42.3 MB`)
 * - 압축 완료: 압축 전 → 지금 (`42.3 MB → 18.7 MB`)
 * - 압축 뒤 사진이 늘어 지금이 압축 전보다 크면 화살표 없이 지금 용량만 보여 준다.
 * - 총 용량을 알 수 없으면(0) 칩을 띄우지 않는다(null).
 */
internal fun resizeAlbumSizeChipLabel(state: ResizeAlbumState, currentBytes: Long): String? {
    val current = currentBytes.coerceAtLeast(0L)
    if (current <= 0L) return null
    if (state.compressed && state.beforeBytes > current) {
        return "${formatBytes(state.beforeBytes)} → ${formatBytes(current)}"
    }
    return formatBytes(current)
}
