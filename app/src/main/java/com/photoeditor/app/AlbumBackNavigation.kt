package com.photoeditor.app

/**
 * 앨범 목록·앨범 사진 목록·크게 보기 화면에서 시스템(3버튼) 뒤로가기 한 번이 할 일.
 *
 * 예전에는 개별 사진 크게 보기([AlbumPhotoViewer])가 자기 `BackHandler`를 따로 등록하고,
 * 바깥 화면도 `!showAlbumPhotoViewer`일 때를 빼고 `BackHandler`를 켜 두었다. 콜백은 화면 전환이나
 * 상태 변화 때마다 새로 등록·해제되면서 우선순위가 바뀌어, 뒤로가기 한 번이 확대 해제나 아무 일 없이
 * 먹히고 두 번째에야 화면이 닫히는 일이 생겼다.
 *
 * 그래서 뒤로가기를 받는 자리는 바깥 화면의 `BackHandler` 한 곳뿐이고, 이 함수가 "한 번에 한 단계"를
 * 정한다. 크게 보기가 떠 있으면 사진 선택이 남아 있든, 확대 중이든, 상단 바가 보이든 상관없이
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
