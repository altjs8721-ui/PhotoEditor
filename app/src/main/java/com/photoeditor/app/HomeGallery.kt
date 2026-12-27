package com.photoeditor.app

/**
 * 홈 화면 "갤러리 사진 보기" 카드의 4열 × 4줄 썸네일 배치 규칙.
 *
 * 카드 높이는 화면 높이를 벤토 그리드(갤러리 / 편집한 사진·업로드용 사진)에 나눠 쓰므로
 * 고정되어 있지 않고, 카드 폭도 기기 폭에 따라 달라진다. 정사각형 썸네일을 4열로 늘어놓으면
 * 필요한 높이가 폭에 따라 정해지므로, 카드 안 남은 높이와 폭을 함께 보고 한 칸 크기를 정한다.
 *
 * - 폭이 넉넉하면: 4열이 카드 폭을 꽉 채우는 크기(폭 기준)
 * - 높이가 모자라면: 4줄이 남은 높이에 정확히 들어가는 크기(높이 기준)
 *
 * 어느 쪽이든 4줄 전체가 잘리지 않고 보이며, 썸네일은 정사각형을 유지한다.
 */
internal const val HOME_GALLERY_COLUMNS = 4

/** 홈 카드에 보여줄 최대 줄 수. */
internal const val HOME_GALLERY_ROWS = 4

/** 홈 카드에 보여줄 최대 사진 수(4열 × 4줄). */
internal const val HOME_GALLERY_ITEM_COUNT = HOME_GALLERY_COLUMNS * HOME_GALLERY_ROWS

/** 썸네일 사이 간격(dp). 앱 전체 사진 간격([PHOTO_GAP_DP] 1dp)과 같게 쓴다. */
internal const val HOME_GALLERY_GAP_DP = PHOTO_GAP_DP

/** 홈 카드 안쪽 사진 썸네일 모서리 곡률(dp). 앨범 미리보기 콜라주도 같은 값을 쓴다. */
internal const val HOME_GALLERY_CORNER_RADIUS_DP = PHOTO_CORNER_DP

/**
 * 홈 갤러리 카드에서 사진 한 칸의 정사각형 크기(dp).
 *
 * @param availableWidthDp 카드 안에서 그리드가 쓸 수 있는 폭
 * @param availableHeightDp 카드 안에서 그리드가 쓸 수 있는 높이(무제한이면 폭 기준을 쓴다)
 * @param gapDp 칸 사이 간격
 * @param columns 한 줄 칸 수
 * @param rows 줄 수
 */
internal fun homeGalleryCellDp(
    availableWidthDp: Float,
    availableHeightDp: Float,
    gapDp: Float = HOME_GALLERY_GAP_DP,
    columns: Int = HOME_GALLERY_COLUMNS,
    rows: Int = HOME_GALLERY_ROWS
): Float {
    if (columns <= 0 || rows <= 0) return 0f
    val gap = gapDp.coerceAtLeast(0f)
    val byWidth = (availableWidthDp - gap * (columns - 1)) / columns
    val byHeight = if (availableHeightDp.isFinite()) {
        (availableHeightDp - gap * (rows - 1)) / rows
    } else {
        byWidth
    }
    return minOf(byWidth, byHeight).coerceAtLeast(0f)
}

/**
 * 홈 갤러리 카드에 넣을 사진을 줄 단위로 자른다.
 * 최대 16장까지만 쓰고, 마지막 줄은 남은 장수만큼만 만든다.
 */
internal fun <T> homeGalleryRows(
    photos: List<T>,
    columns: Int = HOME_GALLERY_COLUMNS,
    maxItems: Int = HOME_GALLERY_ITEM_COUNT
): List<List<T>> {
    if (photos.isEmpty() || columns <= 0 || maxItems <= 0) return emptyList()
    return photos.take(maxItems).chunked(columns)
}

/**
 * 홈 화면 `편집한 사진`·`용량 조절` 카드의 앨범 미리보기 배치.
 *
 * - 앨범 1개: 1칸을 꽉 채운다(빈 회색 칸을 남기지 않는다).
 * - 앨범 2개: 두 칸으로 나눈다.
 * - 앨범 3개 이상: 큰 칸 하나 + 오른쪽 두 칸 콜라주.
 */
internal enum class HomeAlbumPreviewLayout {
    NONE,
    SINGLE,
    PAIR,
    COLLAGE
}

internal fun homeAlbumPreviewLayout(albumCount: Int): HomeAlbumPreviewLayout = when {
    albumCount <= 0 -> HomeAlbumPreviewLayout.NONE
    albumCount == 1 -> HomeAlbumPreviewLayout.SINGLE
    albumCount == 2 -> HomeAlbumPreviewLayout.PAIR
    else -> HomeAlbumPreviewLayout.COLLAGE
}

/** 홈 카드에 보여줄 최대 앨범 미리보기 수. */
internal const val HOME_ALBUM_PREVIEW_MAX = 3

// --- 홈 화면 전체 세로 배분 ---

/** 홈 카드 안쪽 여백(dp) — 앱 전체 카드 여백([CARD_PADDING_DP] 12dp)과 같다. */
internal const val HOME_CARD_PADDING_DP = CARD_PADDING_DP

/** 홈 카드 제목 줄 높이(dp) — 나눔바른고딕 13sp SemiBold 한 줄(줄 높이 여유 포함). */
internal const val HOME_CARD_TITLE_DP = 18f

/** 홈 카드 제목과 내용 사이 기준 간격(dp). 갤러리 카드 높이 계산에 쓴다. */
internal const val HOME_CARD_TITLE_GAP_DP = 10f

/** 홈 카드 사이(갤러리·편집한 사진 줄·맨 아래 메뉴) 간격(dp). 앱 전체 카드 간격([CARD_GAP_DP])과 같다. */
internal const val HOME_CARD_SPACING_DP = CARD_GAP_DP

/**
 * 편집한 사진·용량 조절 카드의 최대 높이(dp).
 * 남는 높이를 이 카드 둘이 다 나눠 먹지 않고, 화면 맨 아래 메뉴 위 여백으로 남긴다.
 */
internal const val HOME_ALBUM_CARD_MAX_DP = 192f

/** 편집한 사진·용량 조절 카드의 최소 높이(dp). 짧은 화면에서도 카드 썸네일이 보이는 높이. */
internal const val HOME_ALBUM_CARD_MIN_DP = 132f

/** 화면 맨 아래 [휴지통]·[백업] 메뉴 높이(dp). */
internal const val HOME_MENU_HEIGHT_DP = 56f

/**
 * 홈 화면 한 화면 배분 결과(dp).
 *
 * @param cellDp 갤러리 썸네일 한 칸의 정사각형 크기
 * @param galleryCardHeightDp 갤러리 카드 높이(4×4 그리드에 딱 맞춘 높이 — 아래 자투리 여백 없음)
 * @param albumCardHeightDp 편집한 사진·용량 조절 카드 높이(최대 [HOME_ALBUM_CARD_MAX_DP])
 * @param menuHeightDp 맨 아래 [휴지통]·[백업] 메뉴 높이
 * @param slackDp 카드와 메뉴 사이에 남는 높이(메뉴를 화면 맨 아래에 붙이는 여백)
 */
internal data class HomeLayout(
    val cellDp: Float,
    val galleryCardHeightDp: Float,
    val albumCardHeightDp: Float,
    val menuHeightDp: Float,
    val slackDp: Float
)

/**
 * 홈 화면 한 화면의 세로 배분을 계산한다.
 *
 * 예전에는 갤러리 카드가 `weight(1.7f)`로 화면 높이의 63%를 통째로 받아, 4×4 그리드 아래에
 * 흰 여백이 남았다. 지금은 그리드에 필요한 높이(제목 줄 + 4줄)만 카드가 쓰고, 남는 높이는
 * 편집한 사진·용량 조절 카드(최대 [HOME_ALBUM_CARD_MAX_DP])와 맨 아래 메뉴 위 여백으로 나뉜다.
 *
 * 높이가 모자란 화면에서는 그리드 예산이 줄어 칸이 작아지고(4줄은 그대로 보인다),
 * 편집한 사진·용량 조절 카드는 [HOME_ALBUM_CARD_MAX_DP]까지만 커진다.
 *
 * @param availableWidthDp 홈 카드가 쓸 수 있는 폭(카드 바깥 기준)
 * @param availableHeightDp 홈 화면에 쓸 수 있는 높이(카드·카드 줄·메뉴 전체)
 * @param rows 갤러리에 실제로 넣을 줄 수(사진이 없으면 0)
 */
internal fun homeLayoutDp(
    availableWidthDp: Float,
    availableHeightDp: Float,
    rows: Int
): HomeLayout {
    val innerWidth = (availableWidthDp - HOME_CARD_PADDING_DP * 2).coerceAtLeast(0f)
    // 사진이 없으면 빈 카드가 4줄짜리 카드와 같은 모양이 되도록 4줄 기준으로 잡는다.
    val layoutRows = if (rows <= 0) HOME_GALLERY_ROWS else rows.coerceIn(1, HOME_GALLERY_ROWS)
    val headerDp = HOME_CARD_PADDING_DP * 2 + HOME_CARD_TITLE_DP + HOME_CARD_TITLE_GAP_DP
    // 갤러리 카드·카드 줄·빈 여백·메뉴 사이 간격 3곳 + 메뉴 + 카드 줄의 최소 높이를 먼저 떼어 둔다.
    val fixedDp = HOME_CARD_SPACING_DP * 3 + HOME_MENU_HEIGHT_DP + HOME_ALBUM_CARD_MIN_DP
    val budgetHeight = if (availableHeightDp.isFinite()) availableHeightDp else Float.MAX_VALUE
    val gridBudget = (budgetHeight - fixedDp - headerDp).coerceAtLeast(0f)
    val cell = homeGalleryCellDp(
        availableWidthDp = innerWidth,
        availableHeightDp = gridBudget,
        columns = HOME_GALLERY_COLUMNS,
        rows = layoutRows
    )
    val gridHeight = cell * layoutRows + HOME_GALLERY_GAP_DP * (layoutRows - 1)
    val cardHeight = headerDp + gridHeight
    val albumRoom = (budgetHeight - HOME_CARD_SPACING_DP * 3 - HOME_MENU_HEIGHT_DP - cardHeight)
        .coerceAtLeast(0f)
    val albumHeight = albumRoom.coerceAtMost(HOME_ALBUM_CARD_MAX_DP).coerceAtLeast(HOME_ALBUM_CARD_MIN_DP)
    return HomeLayout(
        cellDp = cell,
        galleryCardHeightDp = cardHeight,
        albumCardHeightDp = albumHeight,
        menuHeightDp = HOME_MENU_HEIGHT_DP,
        slackDp = (albumRoom - albumHeight).coerceAtLeast(0f)
    )
}
