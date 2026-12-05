package com.photoeditor.app

/**
 * 편집 앨범(editAlbums) 상단 `⋮` 더보기 메뉴의 항목과 활성 규칙.
 *
 * 하단 선택 바를 걷어내고 상단 메뉴로 옮기면서, 항목 순서와 "몇 개를 골랐을 때 켜지는지"를
 * 화면 코드에서 떼어 두었다. 나중에 용량 조절을 하단으로 다시 내보내더라도 이 규칙만 옮기면 된다.
 *
 * - 백업 / 삭제: 1개 이상 선택
 * - 용량 조절 / 이름 변경: 1개만 선택
 * - 병합: 2개 이상 선택
 */
internal enum class AlbumOverflowAction(val icon: String, val label: String) {
    BACKUP("archive", "백업"),
    RESIZE("scaling", "용량 조절"),
    RENAME("pencil-line", "이름 변경"),
    MERGE("merge", "병합"),
    DELETE("trash", "삭제")
}

/** 메뉴에 보이는 순서(위에서 아래). */
internal val ALBUM_OVERFLOW_ORDER: List<AlbumOverflowAction> = listOf(
    AlbumOverflowAction.BACKUP,
    AlbumOverflowAction.RESIZE,
    AlbumOverflowAction.RENAME,
    AlbumOverflowAction.MERGE,
    AlbumOverflowAction.DELETE
)

/** 선택한 앨범 수에 따라 메뉴 항목을 켤지 정한다. */
internal fun isAlbumOverflowActionEnabled(action: AlbumOverflowAction, selectedCount: Int): Boolean =
    when (action) {
        AlbumOverflowAction.BACKUP, AlbumOverflowAction.DELETE -> selectedCount > 0
        AlbumOverflowAction.RESIZE, AlbumOverflowAction.RENAME -> selectedCount == 1
        AlbumOverflowAction.MERGE -> selectedCount >= 2
    }

/** 앨범을 고르는 중이면 상단 `⋮` 버튼을 보여 준다(선택이 아직 0개인 드래그 시작 순간 포함). */
internal fun showsAlbumOverflowButton(albumManagementMode: Boolean, selectedCount: Int): Boolean =
    albumManagementMode || selectedCount > 0
