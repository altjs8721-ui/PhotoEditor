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

/** 썸네일 사이 간격(dp). 벤토 그리드와 같은 1.5dp로 맞춘다. */
internal const val HOME_GALLERY_GAP_DP = 1.5f

/** 홈 카드 안쪽 사진 썸네일 모서리 곡률(dp). 앨범 미리보기 콜라주도 같은 값을 쓴다. */
internal const val HOME_GALLERY_CORNER_RADIUS_DP = 3f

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
