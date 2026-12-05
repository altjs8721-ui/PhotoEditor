package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 홈 화면 갤러리 카드의 4열 × 4줄 배치 계산을 확인한다.
 * (실제 배치는 Compose 런타임이라 실기기 화면에서 확인한다.)
 */
class HomeGalleryTest {

    private fun gridHeight(cell: Float, rows: Int, gap: Float = HOME_GALLERY_GAP_DP) =
        cell * rows + gap * (rows - 1)

    private fun gridWidth(cell: Float, columns: Int, gap: Float = HOME_GALLERY_GAP_DP) =
        cell * columns + gap * (columns - 1)

    // --- 사진 자르기 ---

    @Test
    fun takesAtMostSixteenPhotos() {
        val photos = (1..20).toList()
        val rows = homeGalleryRows(photos)
        assertEquals(4, rows.size)
        rows.forEach { row -> assertEquals(4, row.size) }
        // 앞에서부터 16장만 쓰고 나머지는 버린다.
        assertEquals((1..16).toList(), rows.flatten())
    }

    @Test
    fun lastRowKeepsOnlyTheRemainingPhotos() {
        assertEquals(listOf(listOf(1, 2, 3, 4), listOf(5, 6)), homeGalleryRows((1..6).toList()))
        assertEquals(listOf(listOf(1)), homeGalleryRows(listOf(1)))
        assertEquals(emptyList<List<Int>>(), homeGalleryRows(emptyList<Int>()))
    }

    // --- 한 칸 크기 ---

    @Test
    fun widthFillsTheCardWhenThereIsEnoughHeight() {
        // 갤럭시 세로 화면(360dp) 기준 카드 안쪽 폭 292dp, 높이는 넉넉한 경우.
        val cell = homeGalleryCellDp(availableWidthDp = 292f, availableHeightDp = 400f)
        assertEquals((292f - HOME_GALLERY_GAP_DP * 3) / 4, cell, 0.001f)
        assertEquals(292f, gridWidth(cell, HOME_GALLERY_COLUMNS), 0.001f)
    }

    @Test
    fun heightWinsWhenTheCardIsShortSoAllFourRowsFit() {
        val cell = homeGalleryCellDp(availableWidthDp = 292f, availableHeightDp = 271f)
        assertEquals((271f - HOME_GALLERY_GAP_DP * 3) / 4, cell, 0.001f)
        assertEquals(271f, gridHeight(cell, HOME_GALLERY_ROWS), 0.001f)
        assertTrue("4줄이 카드 높이를 넘지 않는다", gridHeight(cell, HOME_GALLERY_ROWS) <= 271f)
    }

    @Test
    fun fourRowsNeverOverflowOnTypicalPhoneSizes() {
        // (카드 안쪽 폭, 카드 안쪽 높이) — 작은 화면부터 큰 화면까지.
        val sizes = listOf(
            240f to 300f,
            292f to 210f,
            292f to 300f,
            292f to 400f,
            292f to 470f,
            344f to 360f,
            344f to 470f,
            420f to 620f
        )
        sizes.forEach { (width, height) ->
            val cell = homeGalleryCellDp(width, height)
            assertTrue("칸 크기는 0보다 커야 한다 ($width x $height)", cell > 0f)
            assertTrue(
                "폭을 넘지 않는다 ($width x $height)",
                gridWidth(cell, HOME_GALLERY_COLUMNS) <= width + 0.001f
            )
            assertTrue(
                "4줄이 높이를 넘지 않는다 ($width x $height)",
                gridHeight(cell, HOME_GALLERY_ROWS) <= height + 0.001f
            )
        }
    }

    @Test
    fun fallsBackToWidthWhenHeightIsUnbounded() {
        val cell = homeGalleryCellDp(availableWidthDp = 292f, availableHeightDp = Float.POSITIVE_INFINITY)
        assertEquals((292f - HOME_GALLERY_GAP_DP * 3) / 4, cell, 0.001f)
    }

    @Test
    fun tinyOrEmptySpaceGivesZeroInsteadOfNegativeSize() {
        assertEquals(0f, homeGalleryCellDp(availableWidthDp = 0f, availableHeightDp = 0f), 0.001f)
        assertEquals(0f, homeGalleryCellDp(availableWidthDp = 4f, availableHeightDp = 4f), 0.001f)
        assertEquals(0f, homeGalleryCellDp(availableWidthDp = 292f, availableHeightDp = 300f, columns = 0), 0.001f)
    }
}
