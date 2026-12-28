package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 뒤로가기(시스템 3버튼) 한 번이 어디까지 가는지 확인한다.
 *
 * 한때 개별 사진 크게 보기에서 뒤로가기를 한 번 눌러도 앨범 사진 목록으로 돌아오지 않고
 * 두 번째에야 빠져나가는 일이 있었다. 뒤로가기를 받는 자리를 한 곳으로 모으고 이 규칙으로
 * "한 번에 한 단계"를 고정한다.
 */
class AlbumBackNavigationTest {

    @Test
    fun openViewerClosesWithASingleBackPress() {
        // 크게 보기가 떠 있으면 뒤로가기 한 번은 뷰어만 닫는다(앨범 사진 목록에 머문다).
        assertEquals(
            AlbumBackStep.CLOSE_VIEWER,
            albumBackStep(showingViewer = true, hasSelection = false)
        )
    }

    @Test
    fun viewerClosesFirstEvenWhenPhotosAreStillSelected() {
        // 선택이 남아 있어도 뷰어를 먼저 닫는다. 선택 해제가 먼저면 화면이 그대로인 채
        // 한 번이 먹히지 않은 것처럼 보인다.
        assertEquals(
            AlbumBackStep.CLOSE_VIEWER,
            albumBackStep(showingViewer = true, hasSelection = true)
        )
    }

    @Test
    fun selectionClearsBeforeLeavingTheScreen() {
        assertEquals(
            AlbumBackStep.CLEAR_SELECTION,
            albumBackStep(showingViewer = false, hasSelection = true)
        )
    }

    @Test
    fun leavingTheScreenIsTheLastStep() {
        assertEquals(
            AlbumBackStep.LEAVE_SCREEN,
            albumBackStep(showingViewer = false, hasSelection = false)
        )
    }

    @Test
    fun albumPhotosGoesBackToItsOwnAlbumList() {
        // 편집 앨범의 사진 목록 → 편집 앨범 목록, 업로드 앨범 → 업로드 앨범 목록.
        assertEquals(
            "editAlbums",
            screenAfterBack(
                screen = "albumPhotos",
                activeAlbumPath = "Pictures/PhotoEditor/20261227",
                restoredOriginScreen = null,
                hasActiveTrashAlbum = false
            )
        )
        assertEquals(
            "uploadAlbums",
            screenAfterBack(
                screen = "albumPhotos",
                activeAlbumPath = "Pictures/PhotoEditor/Upload/20261227_",
                restoredOriginScreen = null,
                hasActiveTrashAlbum = false
            )
        )
    }

    @Test
    fun trashAndSettingsScreensGoOneStepUp() {
        assertEquals("trash", screenAfterBack("trashAlbumPhotos", null, null, false))
        assertEquals("home", screenAfterBack("settings", null, null, false))
        assertEquals("settings", screenAfterBack("visibleFolders", null, null, false))
        assertEquals("editAlbums", screenAfterBack("backup", null, null, false))
    }

    @Test
    fun restoredPreviewReturnsToTheTrashListItCameFrom() {
        assertEquals(
            "trashAlbumPhotos",
            screenAfterBack(
                screen = "restoredPreview",
                activeAlbumPath = null,
                restoredOriginScreen = "trashAlbumPhotos",
                hasActiveTrashAlbum = true
            )
        )
        // 그 앨범이 휴지통에서 사라졌으면 앨범 상세 대신 휴지통 목록으로.
        assertEquals(
            "trash",
            screenAfterBack(
                screen = "restoredPreview",
                activeAlbumPath = null,
                restoredOriginScreen = "trashAlbumPhotos",
                hasActiveTrashAlbum = false
            )
        )
        assertEquals("trash", screenAfterBack("restoredPreview", null, "trash", true))
    }

    @Test
    fun homeAndUnknownScreensStayOnHome() {
        assertEquals("home", screenAfterBack("home", null, null, false))
        assertEquals("home", screenAfterBack("gallery", null, null, false))
    }
}
