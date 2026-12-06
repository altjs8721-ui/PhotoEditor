package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 편집 앨범 상단 `⋮` 더보기 메뉴의 항목 순서와 활성 규칙을 확인한다.
 * (실제 팝업 렌더링은 Compose 화면이라 단위 테스트에서 제외한다.)
 */
class AlbumOverflowMenuTest {

    @Test
    fun menuKeepsTheAgreedOrder() {
        assertEquals(
            listOf("재편집", "용량 조절", "이름 변경", "병합", "원본 정리", "앨범 삭제"),
            ALBUM_OVERFLOW_ORDER.map { it.label }
        )
    }

    @Test
    fun everyMenuItemsUsesItsLucideIcon() {
        assertEquals(
            listOf("pencil-line", "scaling", "pencil-line", "merge", "shredder", "trash"),
            ALBUM_OVERFLOW_ORDER.map { it.icon }
        )
        // 메뉴에 쓰는 아이콘은 모두 등록되어 있어야 한다(없으면 아이콘이 없이 글자만 나온다).
        ALBUM_OVERFLOW_ORDER.forEach { action ->
            assertTrue("${action.label} 아이콘(${action.icon})이 없습니다", LucideIcons.has(action.icon))
        }
    }

    @Test
    fun backupIsNoLongerInTheAlbumOverflowMenu() {
        // 백업·백업 이력은 ⋮ 메뉴에서 걷어내고 홈 화면 맨 아래 [백업] 메뉴로 옮겼다.
        assertFalse(ALBUM_OVERFLOW_ORDER.any { it.label == "백업" })
        assertFalse(ALBUM_OVERFLOW_ORDER.any { it.label == "백업 이력" })
        assertFalse(AlbumOverflowAction.entries.any { it.label.contains("백업") })
    }

    @Test
    fun dividerSitsBetweenAlbumManagementAndDeletion() {
        // 구분선은 "원본 정리" 바로 위 한 곳뿐이다. 위는 앨범 관리, 아래는 파일·앨범 삭제.
        assertEquals(
            listOf(AlbumOverflowAction.CLEANUP_ORIGINALS),
            ALBUM_OVERFLOW_ORDER.filter { albumOverflowDividerAbove(it) }
        )
        assertEquals(
            listOf(
                AlbumOverflowAction.REEDIT,
                AlbumOverflowAction.RESIZE,
                AlbumOverflowAction.RENAME,
                AlbumOverflowAction.MERGE
            ),
            ALBUM_OVERFLOW_ORDER.takeWhile { !albumOverflowDividerAbove(it) }
        )
    }

    @Test
    fun reeditNeedsAtLeastOneAlbum() {
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.REEDIT, 0))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.REEDIT, 1))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.REEDIT, 3))
    }

    @Test
    fun cleanupOriginalsNeedsAtLeastOneAlbum() {
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.CLEANUP_ORIGINALS, 0))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.CLEANUP_ORIGINALS, 1))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.CLEANUP_ORIGINALS, 4))
    }

    @Test
    fun deleteNeedsAtLeastOneAlbum() {
        for (count in 0..3) {
            assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.DELETE, count) == (count > 0))
        }
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.DELETE, 0))
    }

    @Test
    fun resizeNeedsAtLeastOneAlbum() {
        // 용량 조절은 고른 앨범마다 각각 복사하므로 여러 앨범을 골라도 켠다.
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.RESIZE, 0))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.RESIZE, 1))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.RESIZE, 2))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.RESIZE, 5))
    }

    @Test
    fun renameNeedsExactlyOneAlbum() {
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.RENAME, 0))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.RENAME, 1))
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.RENAME, 2))
    }

    @Test
    fun mergeNeedsTwoAlbums() {
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.MERGE, 0))
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.MERGE, 1))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.MERGE, 2))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.MERGE, 5))
    }
}
