package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 사진 즐겨찾기(하트)의 저장·토글 규칙 확인.
 * SharedPreferences는 안드로이드 런타임이라 가짜 저장소로 대신한다.
 */
class FavoritePhotoStoreTest {

    private class FakeFavoriteStorage : FavoriteStorage {
        val map = mutableMapOf<String, Set<String>>()
        override fun getStrings(key: String): Set<String> = map[key].orEmpty()
        override fun putStrings(key: String, values: Set<String>) {
            map[key] = values.toSet()
        }
    }

    private val a = "content://media/external/images/media/1"
    private val b = "content://media/external/images/media/2"
    private val c = "content://media/external/images/media/3"

    @Test
    fun favoritesSurviveANewStoreInstance() {
        // 앱을 껐다 켜도(새 Store 인스턴스) 같은 저장소에서 그대로 읽힌다.
        val storage = FakeFavoriteStorage()
        FavoritePhotoStore(storage).save(setOf(a, b))
        assertEquals(setOf(a, b), FavoritePhotoStore(storage).uris())
    }

    @Test
    fun blankUrisAreIgnored() {
        val storage = FakeFavoriteStorage()
        val store = FavoritePhotoStore(storage)
        store.save(setOf(a, "", "   "))
        assertEquals(setOf(a), store.uris())
    }

    @Test
    fun toggleFavoritesAddsAllWhenAnyIsNotFavorite() {
        // 하나라도 즐겨찾기가 아니면 선택한 전부를 등록한다.
        assertEquals(setOf(a, b), toggleFavorites(emptySet(), listOf(a, b)))
        assertEquals(setOf(a, b, c), toggleFavorites(setOf(a), listOf(b, c)))
        assertEquals(setOf(a, b), toggleFavorites(setOf(a), listOf(a, b)))
    }

    @Test
    fun toggleFavoritesRemovesAllWhenAllAreFavorite() {
        // 전부 즐겨찾기면 선택한 전부를 해제한다(선택 밖의 사진은 그대로).
        assertEquals(setOf(c), toggleFavorites(setOf(a, b, c), listOf(a, b)))
        assertEquals(emptySet<String>(), toggleFavorites(setOf(a, b, c), listOf(a, b, c)))
    }

    @Test
    fun toggleFavoritesWithEmptySelectionChangesNothing() {
        assertEquals(setOf(a), toggleFavorites(setOf(a), emptyList()))
    }

    @Test
    fun remapMovesTheHeartToTheNewUri() {
        assertEquals(setOf(b), remapFavoriteUri(setOf(a), a, b))
        // 즐겨찾기가 아닌 URI가 바뀌면 아무 영향이 없다.
        assertEquals(setOf(a), remapFavoriteUri(setOf(a), b, c))
        assertEquals(setOf(a), remapFavoriteUri(setOf(a), a, a))
    }

    @Test
    fun retainDropsKeysOfPermanentlyDeletedPhotos() {
        assertEquals(setOf(a, c), retainFavorites(setOf(a, b, c), setOf(a, c)))
        assertTrue(retainFavorites(setOf(a), setOf(a)).contains(a))
        assertFalse(retainFavorites(setOf(a), emptySet()).contains(a))
    }
}
