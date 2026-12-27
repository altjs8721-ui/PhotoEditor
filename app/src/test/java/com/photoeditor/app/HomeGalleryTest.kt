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
        // 갤럭시 세로 화면(360dp) 기준 카드 안쪽 폭 336dp(카드 여백 12dp×2), 높이는 넉넉한 경우.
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
        // 사진 간격(1dp × 3)보다 좁은 공간에서는 음수가 아니라 0을 준다.
        assertEquals(0f, homeGalleryCellDp(availableWidthDp = 2f, availableHeightDp = 2f), 0.001f)
        assertEquals(0f, homeGalleryCellDp(availableWidthDp = 292f, availableHeightDp = 300f, columns = 0), 0.001f)
    }

    // --- 홈 화면 세로 배분 ---

    private fun cardHeader() = HOME_CARD_PADDING_DP * 2 + HOME_CARD_TITLE_DP + HOME_CARD_TITLE_GAP_DP

    @Test
    fun galleryCardIsExactlyAsTallAsItsGrid() {
        // 갤럭시 세로 화면(폭 360dp, 홈 영역 높이 690dp) 기준.
        // 카드 높이 = 카드 안쪽 여백(12dp×2) + 제목 줄(13sp) + 4줄 그리드. 그리드 아래 자투리 여백이 없어야 한다.
        val layout = homeLayoutDp(availableWidthDp = 360f, availableHeightDp = 690f, rows = 4)
        val innerWidth = 360f - HOME_CARD_PADDING_DP * 2
        val expectedCell = (innerWidth - HOME_GALLERY_GAP_DP * 3) / 4
        assertEquals(expectedCell, layout.cellDp, 0.001f)
        assertEquals(
            cardHeader() + gridHeight(layout.cellDp, HOME_GALLERY_ROWS),
            layout.galleryCardHeightDp,
            0.001f
        )
        // 예전 weight(1.7f)처럼 화면 높이의 절반을 넘게 먹지 않는다.
        assertTrue(layout.galleryCardHeightDp < 400f)
    }

    @Test
    fun lowerCardsStayModerateAndLeaveTheMenuAtTheBottom() {
        val layout = homeLayoutDp(availableWidthDp = 360f, availableHeightDp = 690f, rows = 4)
        assertTrue(
            "편집한 사진·용량 조절 카드가 과도하게 커졌다: ${layout.albumCardHeightDp}",
            layout.albumCardHeightDp <= HOME_ALBUM_CARD_MAX_DP
        )
        assertTrue("카드가 사라졌다: ${layout.albumCardHeightDp}", layout.albumCardHeightDp >= 140f)
        assertEquals(HOME_MENU_HEIGHT_DP, layout.menuHeightDp, 0.001f)
        // 카드·카드 줄·여백·메뉴가 홈 영역 높이를 넘지 않는다.
        val total = layout.galleryCardHeightDp + layout.albumCardHeightDp +
            layout.menuHeightDp + layout.slackDp + HOME_CARD_SPACING_DP * 3
        assertTrue("홈 영역을 넘었다: $total", total <= 690f + 0.001f)
    }

    @Test
    fun tallerScreensKeepTheLowerCardsCapped() {
        // 화면이 커져도 아래 두 카드는 최대 높이를 넘지 않고, 남는 높이는 메뉴 위 여백이 된다.
        val layout = homeLayoutDp(availableWidthDp = 412f, availableHeightDp = 880f, rows = 4)
        assertEquals(HOME_ALBUM_CARD_MAX_DP, layout.albumCardHeightDp, 0.001f)
        assertTrue("남는 높이가 여백으로 가지 않았다", layout.slackDp > 0f)
    }

    @Test
    fun shortScreensShrinkTheGridInsteadOfOverflowing() {
        // 높이가 모자라면 칸을 줄여 4줄을 그대로 보여 주고, 메뉴는 화면 안에 남는다.
        val layout = homeLayoutDp(availableWidthDp = 320f, availableHeightDp = 470f, rows = 4)
        assertTrue("칸 크기는 0보다 커야 한다", layout.cellDp > 0f)
        assertTrue(
            "4줄이 카드를 넘지 않는다",
            gridHeight(layout.cellDp, HOME_GALLERY_ROWS) <= layout.galleryCardHeightDp + 0.001f
        )
        assertEquals(0f, layout.slackDp, 0.001f)
        val total = layout.galleryCardHeightDp + layout.albumCardHeightDp +
            layout.menuHeightDp + HOME_CARD_SPACING_DP * 3
        assertTrue("홈 영역을 넘었다: $total", total <= 470f + 0.001f)
    }

    @Test
    fun fewerPhotosShrinkTheGalleryCardToTheRowsTheyUse() {
        val full = homeLayoutDp(availableWidthDp = 360f, availableHeightDp = 690f, rows = 4)
        val twoRows = homeLayoutDp(availableWidthDp = 360f, availableHeightDp = 690f, rows = 2)
        assertEquals(
            full.galleryCardHeightDp - (gridHeight(full.cellDp, 4) - gridHeight(twoRows.cellDp, 2)),
            twoRows.galleryCardHeightDp,
            0.001f
        )
        assertTrue(twoRows.galleryCardHeightDp < full.galleryCardHeightDp)
        // 사진이 없을 때는 4줄짜리 카드와 같은 모양을 유지한다(빈 카드가 흘러내리지 않게).
        val empty = homeLayoutDp(availableWidthDp = 360f, availableHeightDp = 690f, rows = 0)
        assertEquals(full.galleryCardHeightDp, empty.galleryCardHeightDp, 0.001f)
    }

    // --- 홈 앨범 미리보기(빈 회색 칸 제거) ---

    @Test
    fun albumPreviewFillsOneTileForOneAlbum() {
        assertEquals(HomeAlbumPreviewLayout.SINGLE, homeAlbumPreviewLayout(1))
    }

    @Test
    fun albumPreviewSplitsTwoTilesForTwoAlbums() {
        assertEquals(HomeAlbumPreviewLayout.PAIR, homeAlbumPreviewLayout(2))
    }

    @Test
    fun albumPreviewUsesCollageForThreeOrMoreAlbums() {
        assertEquals(HomeAlbumPreviewLayout.COLLAGE, homeAlbumPreviewLayout(3))
        assertEquals(HomeAlbumPreviewLayout.COLLAGE, homeAlbumPreviewLayout(7))
    }

    @Test
    fun albumPreviewShowsNoneWhenThereAreNoAlbums() {
        assertEquals(HomeAlbumPreviewLayout.NONE, homeAlbumPreviewLayout(0))
    }
}
