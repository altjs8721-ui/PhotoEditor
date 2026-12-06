package com.photoeditor.app

/**
 * 편집 앨범(editAlbums) 상단 `⋮` 더보기 메뉴의 항목과 활성 규칙.
 *
 * 하단 선택 바를 걷어내고 상단 메뉴로 옮기면서, 항목 순서와 "몇 개를 골랐을 때 켜지는지"를
 * 화면 코드에서 떼어 두었다. 나중에 용량 조절을 하단으로 다시 내보내더라도 이 규칙만 옮기면 된다.
 *
 * - 재편집 / 용량 조절 / 원본 정리 / 앨범 삭제: 1개 이상 선택
 * - 이름 변경: 1개만 선택
 * - 병합: 2개 이상 선택
 *
 * 백업·백업 이력은 홈 화면 맨 아래 [백업] 메뉴로 옮겼다. 백업 화면 안에 [백업 만들기]·[백업 이력]
 * 탭이 있어 앨범 목록의 ⋮ 메뉴에서는 항목을 걷어냈다(선택 앨범을 미리 체크해 열던 길은 없다).
 *
 * 구분선([albumOverflowDividerAbove])을 기준으로 위쪽은 앨범 관리(재편집·용량 조절·이름 변경·병합),
 * 아래쪽은 사진 파일·앨범을 없애는 동작(원본 정리·앨범 삭제)이다. 둘을 섞어 두면
 * "원본 정리"와 "앨범 삭제"를 헷갈리기 쉬워 라벨도 `원본 정리` / `앨범 삭제`로 나눠 적었다.
 *
 * `재편집`은 고른 앨범에 들어 있는 편집본들을 차례로 편집 화면에 올린다. 새 앨범을 만들지 않고
 * 각 편집본을 제자리에서 고치는 모드라, 사진을 다시 보다가 바로 고칠 때 쓴다.
 *
 * `용량 조절`은 고른 편집 앨범의 사진을 `용량 조절`(Pictures/PhotoEditor/Upload) 앨범으로 복사한다.
 * 여러 앨범을 고르면 앨범마다 각각 복사하므로 1개 이상 선택에서 켠다(원본 편집본은 그대로 둔다).
 */
internal enum class AlbumOverflowAction(val icon: String, val label: String) {
    REEDIT("pencil-line", "재편집"),
    RESIZE("scaling", "용량 조절"),
    RENAME("pencil-line", "이름 변경"),
    MERGE("merge", "병합"),
    CLEANUP_ORIGINALS("shredder", "원본 정리"),
    DELETE("trash", "앨범 삭제")
}

/** 메뉴에 보이는 순서(위에서 아래). */
internal val ALBUM_OVERFLOW_ORDER: List<AlbumOverflowAction> = listOf(
    AlbumOverflowAction.REEDIT,
    AlbumOverflowAction.RESIZE,
    AlbumOverflowAction.RENAME,
    AlbumOverflowAction.MERGE,
    AlbumOverflowAction.CLEANUP_ORIGINALS,
    AlbumOverflowAction.DELETE
)

/** 이 항목 바로 위에 구분선을 긋는다(앨범 관리와 파일·앨범 삭제를 가르는 자리). */
internal fun albumOverflowDividerAbove(action: AlbumOverflowAction): Boolean =
    action == AlbumOverflowAction.CLEANUP_ORIGINALS

/** 선택한 앨범 수에 따라 메뉴 항목을 켤지 정한다. */
internal fun isAlbumOverflowActionEnabled(action: AlbumOverflowAction, selectedCount: Int): Boolean =
    when (action) {
        AlbumOverflowAction.REEDIT,
        AlbumOverflowAction.RESIZE,
        AlbumOverflowAction.CLEANUP_ORIGINALS,
        AlbumOverflowAction.DELETE -> selectedCount > 0
        AlbumOverflowAction.RENAME -> selectedCount == 1
        AlbumOverflowAction.MERGE -> selectedCount >= 2
    }
