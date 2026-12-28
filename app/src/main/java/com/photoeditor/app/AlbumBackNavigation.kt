package com.photoeditor.app

/**
 * 앨범 목록·앨범 사진 목록·크게 보기 화면에서 시스템(3버튼) 뒤로가기 한 번이 할 일.
 *
 * 예전에는 개별 사진 크게 보기([AlbumPhotoViewer])가 자기 `BackHandler`를 따로 등록하고,
 * 바깥 화면도 `!showAlbumPhotoViewer`일 때를 빼고 `BackHandler`를 켜 두었다. 콜백은 화면 전환이나
 * 상태 변화 때마다 새로 등록·해제되면서 우선순위가 바뀌어, 뒤로가기 한 번이 확대 해제나 아무 일 없이
 * 먹히고 두 번째에야 화면이 닫히는 일이 생겼다.
 *
 * 그래서 뒤로가기를 받는 자리는 두 곳뿐이다.
 * - 크게 보기(뷰어)가 떠 있으면 그 뷰어([AlbumPhotoViewer])의 `SystemBackHandler`가 자기만 닫는다.
 *   이때 화면 핸들러는 꺼져 있으므로 같은 입력이 두 번 도착해도 두 단계가 튀지 않는다.
 * - 그 밖의 화면은 바깥의 `SystemBackHandler` 한 곳이 이 함수로 "한 번에 한 단계"를 정한다.
 *
 * 크게 보기가 떠 있으면 사진 선택이 남아 있든, 확대 중이든, 상단 바가 보이든 상관없이
 * 뷰어만 닫고 앨범 사진 목록에 그대로 머문다.
 */
internal enum class AlbumBackStep {
    /** 크게 보기(뷰어)만 닫고 앨범 사진 목록에 머문다. */
    CLOSE_VIEWER,

    /** 화면을 나가기 전에 선택만 푼다(휴지통·앨범·사진·갤러리). */
    CLEAR_SELECTION,

    /** 한 단계 위 화면으로 나간다. */
    LEAVE_SCREEN
}

/** 뒤로가기 한 번이 할 일. 뷰어가 떠 있으면 언제나 뷰어를 닫는 것이 먼저다. */
internal fun albumBackStep(showingViewer: Boolean, hasSelection: Boolean): AlbumBackStep = when {
    showingViewer -> AlbumBackStep.CLOSE_VIEWER
    hasSelection -> AlbumBackStep.CLEAR_SELECTION
    else -> AlbumBackStep.LEAVE_SCREEN
}

/**
 * [AlbumBackStep.LEAVE_SCREEN]일 때 돌아갈 화면.
 *
 * - 앨범 사진 목록 → 그 앨범이 속한 앨범 목록(편집 앨범 ↔ 업로드 앨범)
 * - 휴지통 앨범 → 휴지통 목록, 설정·보이기 폴더 → 홈/설정
 * - 복원 미리보기 → 원래 휴지통 목록(그 앨범이 아직 휴지통에 남아 있으면 앨범 상세)
 * - 그 밖의 화면(홈 포함) → 홈
 */
internal fun screenAfterBack(
    screen: String,
    activeAlbumPath: String?,
    restoredOriginScreen: String?,
    hasActiveTrashAlbum: Boolean
): String = when (screen) {
    "visibleFolders" -> "settings"
    "settings" -> "home"
    "albumPhotos" ->
        if (activeAlbumPath?.startsWith("Pictures/PhotoEditor/Upload/") == true) "uploadAlbums" else "editAlbums"
    "backup" -> "editAlbums"
    "trashAlbumPhotos" -> "trash"
    "restoredPreview" ->
        if (restoredOriginScreen == "trashAlbumPhotos" && hasActiveTrashAlbum) "trashAlbumPhotos" else "trash"
    else -> "home"
}
