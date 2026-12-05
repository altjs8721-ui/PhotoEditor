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
            listOf("백업", "용량 조절", "이름 변경", "병합", "삭제"),
            ALBUM_OVERFLOW_ORDER.map { it.label }
        )
    }

    @Test
    fun everyMenuItemsUsesItsLucideIcon() {
        assertEquals(
            listOf("archive", "scaling", "pencil-line", "merge", "trash"),
            ALBUM_OVERFLOW_ORDER.map { it.icon }
        )
    }

    @Test
    fun backupAndDeleteNeedAtLeastOneAlbum() {
        for (count in 0..3) {
            assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.BACKUP, count) == (count > 0))
            assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.DELETE, count) == (count > 0))
        }
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.BACKUP, 0))
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.DELETE, 0))
    }

    @Test
    fun resizeAndRenameNeedExactlyOneAlbum() {
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.RESIZE, 0))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.RESIZE, 1))
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.RESIZE, 2))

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

    @Test
    fun overflowButtonAppearsWhileSelectingAlbums() {
        assertFalse(showsAlbumOverflowButton(albumManagementMode = false, selectedCount = 0))
        assertTrue(showsAlbumOverflowButton(albumManagementMode = false, selectedCount = 1))
        assertTrue(showsAlbumOverflowButton(albumManagementMode = false, selectedCount = 4))
        // 길게 눌러 선택 모드에 들어간 직후(선택 0개)에도 버튼은 보인다.
        assertTrue(showsAlbumOverflowButton(albumManagementMode = true, selectedCount = 0))
    }
}
