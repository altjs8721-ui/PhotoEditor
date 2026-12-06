package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `용량 조절` 앨범의 압축 전/후 상태 저장과 카드 칩 문구를 확인한다.
 * 실제 `SharedPreferences` 대신 메모리 저장소를 끼워, 앱을 껐다 켠 뒤의 읽기까지 같은 방식으로 검증한다.
 */
class ResizeAlbumStateTest {

    private class FakeStorage : ResizeAlbumStateStorage {
        val longs = mutableMapOf<String, Long>()
        val booleans = mutableMapOf<String, Boolean>()
        override fun getLong(key: String, defaultValue: Long): Long = longs[key] ?: defaultValue
        override fun putLong(key: String, value: Long) { longs[key] = value }
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue
        override fun putBoolean(key: String, value: Boolean) { booleans[key] = value }
        override fun remove(key: String) { longs.remove(key); booleans.remove(key) }
        override fun keys(): Set<String> = longs.keys + booleans.keys
    }

    private val mb = 1024L * 1024L
    private val path = "Pictures/PhotoEditor/Upload/후쿠오카/"

    @Test
    fun unknownAlbumIsUncompressedWithoutBefore() {
        val store = ResizeAlbumStateStore(FakeStorage())
        assertEquals(ResizeAlbumState(0L, false), store.stateOf(path))
    }

    @Test
    fun markCompletedKeepsBeforeAndDone() {
        val store = ResizeAlbumStateStore(FakeStorage())
        store.markCompleted(path, 42 * mb)
        val state = store.stateOf(path)
        assertTrue(state.compressed)
        assertEquals(42 * mb, state.beforeBytes)
        assertTrue(state.hasBefore)
    }

    @Test
    fun secondCompressionKeepsTheFirstBefore() {
        // 처음 42MB → 18MB로 줄인 앨범을 다시 10MB로 줄여도 "처음 크기"는 42MB로 남는다.
        val store = ResizeAlbumStateStore(FakeStorage())
        store.markCompleted(path, 42 * mb)
        store.markCompleted(path, 18 * mb)
        assertEquals(42 * mb, store.stateOf(path).beforeBytes)
    }

    @Test
    fun markCompletedWithoutKnownSizeStillMarksDone() {
        val storage = FakeStorage()
        val store = ResizeAlbumStateStore(storage)
        store.markCompleted(path, 0L)
        val state = store.stateOf(path)
        assertTrue(state.compressed)
        assertEquals(0L, state.beforeBytes)
        assertFalse(state.hasBefore)
        // 크기를 모르면 before 키를 남기지 않는다(남은 0 값이 다음 압축의 "처음 크기"로 굳지 않게).
        assertTrue(storage.longs.isEmpty())
    }

    @Test
    fun pathWithOrWithoutTrailingSlashIsTheSameAlbum() {
        val store = ResizeAlbumStateStore(FakeStorage())
        store.markCompleted("Pictures/PhotoEditor/Upload/후쿠오카/", 42 * mb)
        val state = store.stateOf("Pictures/PhotoEditor/Upload/후쿠오카")
        assertTrue(state.compressed)
        assertEquals(42 * mb, state.beforeBytes)
    }

    @Test
    fun blankPathIsIgnored() {
        val storage = FakeStorage()
        val store = ResizeAlbumStateStore(storage)
        store.markCompleted("   ", 42 * mb)
        assertTrue(storage.keys().isEmpty())
        assertEquals(ResizeAlbumState(), store.stateOf("/"))
    }

    @Test
    fun clearRemovesThatAlbumOnly() {
        val store = ResizeAlbumStateStore(FakeStorage())
        val other = "Pictures/PhotoEditor/Upload/오사카/"
        store.markCompleted(path, 42 * mb)
        store.markCompleted(other, 10 * mb)
        store.clear(path)
        assertEquals(ResizeAlbumState(), store.stateOf(path))
        assertTrue(store.stateOf(other).compressed)
    }

    @Test
    fun clearAllRemovesMergedAlbums() {
        val store = ResizeAlbumStateStore(FakeStorage())
        val a = "Pictures/PhotoEditor/Upload/A/"
        val b = "Pictures/PhotoEditor/Upload/B/"
        val merged = "Pictures/PhotoEditor/Upload/합친앨범/"
        store.markCompleted(a, 20 * mb)
        store.markCompleted(b, 20 * mb)
        store.clearAll(listOf(a, b, merged))
        assertEquals(ResizeAlbumState(), store.stateOf(a))
        assertEquals(ResizeAlbumState(), store.stateOf(b))
        assertEquals(ResizeAlbumState(), store.stateOf(merged))
    }

    @Test
    fun pruneMissingKeepsOnlyAlbumsStillPresent() {
        val store = ResizeAlbumStateStore(FakeStorage())
        val kept = "Pictures/PhotoEditor/Upload/남은앨범/"
        val gone = "Pictures/PhotoEditor/Upload/지운앨범/"
        store.markCompleted(kept, 30 * mb)
        store.markCompleted(gone, 30 * mb)
        store.pruneMissing(listOf(kept))
        assertTrue(store.stateOf(kept).compressed)
        assertEquals(ResizeAlbumState(), store.stateOf(gone))
    }

    // ---- 완료 판정 ----

    @Test
    fun compressionCountsAsCompletedOnlyWhenSomethingChangedOrNothingFailed() {
        assertTrue(shouldMarkResizeCompleted(replacedCount = 3, failedCount = 0))
        assertTrue(shouldMarkResizeCompleted(replacedCount = 1, failedCount = 2))
        // 아무것도 줄이지 않았어도 실패가 없으면 이미 목표 이하이던 앨범이다.
        assertTrue(shouldMarkResizeCompleted(replacedCount = 0, failedCount = 0))
        // 전부 실패했으면 완료로 남기지 않는다.
        assertFalse(shouldMarkResizeCompleted(replacedCount = 0, failedCount = 4))
    }

    @Test
    fun keptBeforePrefersExistingPositiveValue() {
        assertEquals(42 * mb, resizeBeforeBytesToKeep(42 * mb, 18 * mb))
        assertEquals(18 * mb, resizeBeforeBytesToKeep(0L, 18 * mb))
        assertEquals(0L, resizeBeforeBytesToKeep(0L, -5L))
    }

    // ---- 카드 칩 문구 ----

    @Test
    fun chipShowsOnlyCurrentSizeBeforeCompression() {
        val label = resizeAlbumSizeChipLabel(ResizeAlbumState(0L, false), 42 * mb + 300 * 1024L)
        assertEquals(formatBytes(42 * mb + 300 * 1024L), label)
    }

    @Test
    fun chipShowsBeforeAndAfterWhenCompressed() {
        val label = resizeAlbumSizeChipLabel(ResizeAlbumState(42 * mb, true), 18 * mb + 700 * 1024L)
        assertEquals(
            "${formatBytes(42 * mb)} → ${formatBytes(18 * mb + 700 * 1024L)}",
            label
        )
        assertTrue(label!!.contains("→"))
    }

    @Test
    fun chipFallsBackToCurrentWhenAlbumGrewAfterCompression() {
        // 압축 뒤 사진을 더 넣어 지금이 압축 전보다 크면 화살표 없이 지금 용량만 보여 준다.
        val label = resizeAlbumSizeChipLabel(ResizeAlbumState(18 * mb, true), 42 * mb)
        assertEquals(formatBytes(42 * mb), label)
    }

    @Test
    fun chipIsHiddenWhenSizeIsUnknown() {
        assertNull(resizeAlbumSizeChipLabel(ResizeAlbumState(42 * mb, true), 0L))
        assertNull(resizeAlbumSizeChipLabel(ResizeAlbumState(), 0L))
    }
}
