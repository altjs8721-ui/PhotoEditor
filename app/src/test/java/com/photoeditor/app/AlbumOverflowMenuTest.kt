package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 편집한 앨범 목록의 두 자리(상단 `⋮` 메뉴, 하단 선택 바)의 항목·순서·활성 규칙을 확인한다.
 * (실제 팝업·바 렌더링은 Compose 화면이라 단위 테스트에서 제외한다.)
 */
class AlbumOverflowMenuTest {

    @Test
    fun overflowMenuKeepsOnlyRenameAndDelete() {
        // 사진을 다루는 동작(원본 정리·재편집·용량 조절·앨범 합치기)은 하단 선택 바로 내려갔다.
        assertEquals(
            listOf("이름 변경", "앨범 삭제"),
            ALBUM_OVERFLOW_ORDER.map { it.label }
        )
        assertEquals(
            listOf("tag-cog", "trash"),
            ALBUM_OVERFLOW_ORDER.map { it.icon }
        )
        // 메뉴에 쓰는 아이콘은 모두 등록되어 있어야 한다(없으면 아이콘 없이 글자만 나온다).
        ALBUM_OVERFLOW_ORDER.forEach { action ->
            assertTrue("${action.label} 아이콘(${action.icon})이 없습니다", LucideIcons.has(action.icon))
        }
    }

    @Test
    fun overflowMenuNoLongerHoldsTheAlbumPhotoActions() {
        // 예전 ⋮ 메뉴에 있던 네 동작은 이름만 보고 다시 상단으로 올라오지 않게 못 박아 둔다.
        val labels = ALBUM_OVERFLOW_ORDER.map { it.label }
        assertFalse(labels.contains("원본 정리"))
        assertFalse(labels.contains("재편집"))
        assertFalse(labels.contains("용량 조절"))
        assertFalse(labels.contains("앨범 합치기"))
        assertFalse(labels.contains("병합"))
        assertEquals(2, AlbumOverflowAction.entries.size)
    }

    @Test
    fun backupIsNoLongerInTheAlbumOverflowMenu() {
        // 백업·백업 이력은 홈 화면 맨 아래 [백업] 메뉴로 옮겼다.
        assertFalse(ALBUM_OVERFLOW_ORDER.any { it.label.contains("백업") })
        assertFalse(AlbumOverflowAction.entries.any { it.label.contains("백업") })
    }

    @Test
    fun renameNeedsExactlyOneAlbum() {
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.RENAME, 0))
        assertTrue(isAlbumOverflowActionEnabled(AlbumOverflowAction.RENAME, 1))
        assertFalse(isAlbumOverflowActionEnabled(AlbumOverflowAction.RENAME, 2))
    }

    @Test
    fun albumDeleteNeedsAtLeastOneAlbum() {
        for (count in 0..3) {
            assertEquals(
                "선택 ${count}개",
                count > 0,
                isAlbumOverflowActionEnabled(AlbumOverflowAction.DELETE, count)
            )
        }
    }

    @Test
    fun bottomBarKeepsTheAgreedLeftToRightOrder() {
        // 썸 존을 고려한 확정 순서: 원본 정리 → 재편집 → 용량 조절 → 앨범 합치기.
        assertEquals(
            listOf("원본 정리", "재편집", "용량 조절", "앨범 합치기"),
            ALBUM_ACTION_BAR_ORDER.map { it.label }
        )
    }

    @Test
    fun bottomBarUsesTheCheckedLucideIcons() {
        assertEquals(
            listOf("shredder", "crop", "expand", "merge"),
            ALBUM_ACTION_BAR_ORDER.map { it.icon }
        )
        ALBUM_ACTION_BAR_ORDER.forEach { action ->
            assertTrue("${action.label} 아이콘(${action.icon})이 없습니다", LucideIcons.has(action.icon))
        }
        // 네 버튼이 모두 한 줄에 들어가야 하므로 한 항목도 빠지거나 겹치지 않는다.
        assertEquals(4, ALBUM_ACTION_BAR_ORDER.size)
        assertEquals(ALBUM_ACTION_BAR_ORDER.size, AlbumAction.entries.size)
    }

    @Test
    fun mergeIsCalledAlbumMergeAndNeedsTwoAlbums() {
        // '병합'은 '앨범 합치기'로 이름을 바꿨고, 두 앨범을 골라야 켜진다.
        val merge = ALBUM_ACTION_BAR_ORDER.single { it.icon == "merge" }
        assertEquals("앨범 합치기", merge.label)
        assertFalse(isAlbumActionEnabled(AlbumAction.MERGE, 0))
        assertFalse(isAlbumActionEnabled(AlbumAction.MERGE, 1))
        assertTrue(isAlbumActionEnabled(AlbumAction.MERGE, 2))
        assertTrue(isAlbumActionEnabled(AlbumAction.MERGE, 5))
    }

    @Test
    fun renameUsesTheTagCogIcon() {
        // 이름 변경 메뉴 아이콘은 사용자가 준 Lucide tag-cog 원문이다.
        assertEquals("tag-cog", AlbumOverflowAction.RENAME.icon)
        assertTrue(LucideIcons.has("tag-cog"))
        assertFalse(ALBUM_OVERFLOW_ORDER.any { it.icon == "pencil-line" })
        assertEquals(11, LUCIDE_SVG_PATHS.getValue("tag-cog").size)
    }

    @Test
    fun theOtherThreeActionsNeedOneAlbum() {
        for (count in 0..3) {
            for (action in listOf(
                AlbumAction.CLEANUP_ORIGINALS,
                AlbumAction.REEDIT,
                AlbumAction.RESIZE
            )) {
                assertEquals(
                    "${action.label} 선택 ${count}개",
                    count > 0,
                    isAlbumActionEnabled(action, count)
                )
            }
        }
    }

    // ---- 사진 목록 선택 바(편집 앨범 · 용량 조절) ----

    @Test
    fun editAlbumPhotoBarOrderIsReeditResizeFavoriteShare() {
        assertEquals(
            listOf("재편집", "용량 조절", "즐겨찾기", "공유"),
            EDIT_ALBUM_PHOTO_ACTIONS.map { it.label }
        )
        assertEquals(
            listOf("crop", "expand", "heart", "share-2"),
            EDIT_ALBUM_PHOTO_ACTIONS.map { it.icon }
        )
        EDIT_ALBUM_PHOTO_ACTIONS.forEach { action ->
            assertTrue("${action.label} 아이콘(${action.icon})이 없습니다", LucideIcons.has(action.icon))
        }
    }

    @Test
    fun uploadAlbumPhotoBarHasOnlyReeditAndShare() {
        assertEquals(
            listOf("재편집", "공유"),
            UPLOAD_ALBUM_PHOTO_ACTIONS.map { it.label }
        )
        assertEquals(
            listOf("crop", "share-2"),
            UPLOAD_ALBUM_PHOTO_ACTIONS.map { it.icon }
        )
    }

    // ---- 용량 조절 앨범 목록 ----

    @Test
    fun uploadAlbumBarKeepsOnlyMergeAndResize() {
        // 용량 조절 앨범 목록 하단 바는 [앨범 합치기 | 용량 조절]만 둔다(분리된 삭제 버튼 없음).
        assertEquals(
            listOf("앨범 합치기", "용량 조절"),
            UPLOAD_ALBUM_ACTION_BAR_ORDER.map { it.label }
        )
        assertEquals(
            listOf("merge", "expand"),
            UPLOAD_ALBUM_ACTION_BAR_ORDER.map { it.icon }
        )
        UPLOAD_ALBUM_ACTION_BAR_ORDER.forEach { action ->
            assertTrue("${action.label} 아이콘(${action.icon})이 없습니다", LucideIcons.has(action.icon))
        }
    }

    @Test
    fun uploadAlbumMergeNeedsTwoAlbumsAndResizeNeedsOne() {
        assertFalse(isUploadAlbumActionEnabled(UploadAlbumAction.MERGE, 1))
        assertTrue(isUploadAlbumActionEnabled(UploadAlbumAction.MERGE, 2))
        assertTrue(isUploadAlbumActionEnabled(UploadAlbumAction.RESIZE, 1))
        assertFalse(isUploadAlbumActionEnabled(UploadAlbumAction.RESIZE, 0))
    }

    @Test
    fun resizeIconIsAlwaysExpandAcrossEveryBar() {
        // 용량 조절은 어느 화면에서나 expand(네 방향 화살표) 하나만 쓴다.
        assertEquals("expand", AlbumAction.RESIZE.icon)
        assertEquals("expand", AlbumPhotoAction.RESIZE.icon)
        assertEquals("expand", UploadAlbumAction.RESIZE.icon)
        assertTrue(LucideIcons.has("expand"))
    }
}
