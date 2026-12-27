package com.photoeditor.app

/**
 * 편집한 앨범 목록(editAlbums)에서 앨범을 다루는 두 자리, 상단 `⋮` 더보기 메뉴와 하단 선택 바의
 * 항목·순서·활성 규칙.
 *
 * 상단 `⋮`([AlbumOverflowAction])에는 앨범 자체를 다루는 두 항목만 둔다.
 * - 이름 변경: 1개만 선택
 * - 앨범 삭제: 1개 이상 선택
 *
 * 앨범 안의 사진을 다루는 동작(원본 정리·재편집·용량 조절·앨범 합치기)은 앨범을 길게 눌러
 * 선택했을 때([albumManagementMode]) 하단 선택 바([AlbumAction])로 내린다. 상단 메뉴에 두면
 * 사진을 다루는 동작과 앨범을 없애는 동작이 한 목록에 섞여, 되돌리기 어려운 `앨범 삭제`가
 * `원본 정리` 옆에 붙어 있게 된다. 두 자리로 나눠 두면 하단은 "이 앨범들로 무엇을 할지",
 * 상단은 "이 앨범 자체를 어떻게 할지"로 읽힌다.
 *
 * 하단 선택 바는 화면 폭을 네 칸으로 나눠 같은 크기로 놓고(아이콘 위·제목 아래, [AlbumAction]),
 * 순서는 [ALBUM_ACTION_BAR_ORDER] 그대로다. 손이 닿기 쉬운 오른쪽 끝에는 두 앨범을 골라야
 * 켜지는 `앨범 합치기`를 두고, 되돌리기 어려운 `원본 정리`는 왼쪽 끝에 두어 실수로 누를 자리를 줄였다.
 * (`앨범 삭제`는 상단 ⋮ 메뉴에만 있어 이 줄에 없다.)
 *
 * `재편집`은 고른 앨범에 들어 있는 편집본들을 차례로 편집 화면에 올린다. 새 앨범을 만들지 않고
 * 각 편집본을 제자리에서 고치는 모드라, 사진을 다시 보다가 바로 고칠 때 쓴다.
 *
 * `용량 조절`은 고른 편집 앨범의 사진을 `용량 조절`(Pictures/PhotoEditor/Upload) 앨범으로 복사한다.
 * 여러 앨범을 고르면 앨범마다 각각 복사하므로 1개 이상 선택에서 켠다(원본 편집본은 그대로 둔다).
 *
 * `앨범 합치기`는 고른 앨범 두 개 이상을 새 이름의 앨범 하나로 모은다(예전 이름 `병합`).
 */
internal enum class AlbumOverflowAction(val icon: String, val label: String) {
    RENAME("tag-cog", "이름 변경"),
    DELETE("trash", "앨범 삭제")
}

/** 상단 `⋮` 메뉴에 보이는 순서(위에서 아래). 앨범 관리 → 앨범 삭제. */
internal val ALBUM_OVERFLOW_ORDER: List<AlbumOverflowAction> = listOf(
    AlbumOverflowAction.RENAME,
    AlbumOverflowAction.DELETE
)

/** 선택한 앨범 수에 따라 `⋮` 메뉴 항목을 켤지 정한다. */
internal fun isAlbumOverflowActionEnabled(action: AlbumOverflowAction, selectedCount: Int): Boolean =
    when (action) {
        AlbumOverflowAction.RENAME -> selectedCount == 1
        AlbumOverflowAction.DELETE -> selectedCount > 0
    }

/** 편집한 앨범 목록의 하단 선택 바 버튼. */
internal enum class AlbumAction(val icon: String, val label: String) {
    CLEANUP_ORIGINALS("shredder", "원본 정리"),
    REEDIT("crop", "재편집"),
    RESIZE("expand", "용량 조절"),
    MERGE("merge", "앨범 합치기")
}

/** 하단 선택 바에 보이는 순서(왼쪽→오른쪽). */
internal val ALBUM_ACTION_BAR_ORDER: List<AlbumAction> = listOf(
    AlbumAction.CLEANUP_ORIGINALS,
    AlbumAction.REEDIT,
    AlbumAction.RESIZE,
    AlbumAction.MERGE
)

/** 선택한 앨범 수에 따라 하단 버튼을 켤지 정한다. 앨범 합치기만 2개 이상이 필요하다. */
internal fun isAlbumActionEnabled(action: AlbumAction, selectedCount: Int): Boolean =
    when (action) {
        AlbumAction.MERGE -> selectedCount >= 2
        AlbumAction.CLEANUP_ORIGINALS,
        AlbumAction.REEDIT,
        AlbumAction.RESIZE -> selectedCount > 0
    }

/**
 * 앨범 사진 목록(albumPhotos)을 다중 선택했을 때 하단 선택 바의 버튼.
 * 편집 앨범 사진 목록은 [EDIT_ALBUM_PHOTO_ACTIONS], 용량 조절 사진 목록은 [UPLOAD_ALBUM_PHOTO_ACTIONS] 순서다.
 */
internal enum class AlbumPhotoAction(val icon: String, val label: String) {
    REEDIT("crop", "재편집"),
    RESIZE("expand", "용량 조절"),
    FAVORITE("heart", "즐겨찾기"),
    SHARE("share-2", "공유")
}

/** 편집한 사진(사진 목록) 선택 바 순서: [재편집 | 용량 조절 | 즐겨찾기 | 공유]. */
internal val EDIT_ALBUM_PHOTO_ACTIONS: List<AlbumPhotoAction> = listOf(
    AlbumPhotoAction.REEDIT,
    AlbumPhotoAction.RESIZE,
    AlbumPhotoAction.FAVORITE,
    AlbumPhotoAction.SHARE
)

/** 용량 조절(사진 목록) 선택 바 순서: [재편집 | 공유]. */
internal val UPLOAD_ALBUM_PHOTO_ACTIONS: List<AlbumPhotoAction> = listOf(
    AlbumPhotoAction.REEDIT,
    AlbumPhotoAction.SHARE
)

/** 용량 조절 앨범 목록(uploadAlbums) 하단 선택 바의 버튼. */
internal enum class UploadAlbumAction(val icon: String, val label: String) {
    MERGE("merge", "앨범 합치기"),
    RESIZE("expand", "용량 조절")
}

/** 용량 조절 앨범 목록 선택 바 순서: [앨범 합치기 | 용량 조절]. */
internal val UPLOAD_ALBUM_ACTION_BAR_ORDER: List<UploadAlbumAction> = listOf(
    UploadAlbumAction.MERGE,
    UploadAlbumAction.RESIZE
)

/** 용량 조절 앨범 목록에서 버튼을 켤지 정한다. 앨범 합치기만 2개 이상이 필요하다. */
internal fun isUploadAlbumActionEnabled(action: UploadAlbumAction, selectedCount: Int): Boolean =
    when (action) {
        UploadAlbumAction.MERGE -> selectedCount >= 2
        UploadAlbumAction.RESIZE -> selectedCount > 0
    }
