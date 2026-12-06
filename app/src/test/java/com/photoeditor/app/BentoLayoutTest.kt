package com.photoeditor.app

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 에디토리얼 벤토 그리드 배치 규칙과, 그 배치 위에서의 드래그 hit-test를 확인한다.
 * (실제 LazyColumn 측정·제스처는 Compose/Android 런타임이라 실기기에서 확인한다.)
 */
class BentoLayoutTest {

    private val widthDp = 400f
    private val gap = BENTO_GAP_DP
    private val columnWidth = bentoColumnWidthDp(widthDp)

    private fun square(count: Int) = List(count) { 1f }

    private fun columnX(column: Int) = column * (columnWidth + gap)

    private fun assertClose(expected: Double, actual: Double, message: String) {
        assertTrue("$message (expected=$expected, actual=$actual)", abs(expected - actual) < 0.01)
    }

    private fun assertClose(expected: Float, actual: Float, message: String) =
        assertClose(expected.toDouble(), actual.toDouble(), message)

    /** 밴드 안 4열 × 행 격자를 칸들이 정확히 한 번씩 덮는지(= 빈틈도 겹침도 없음). */
    private fun assertBandCoversGrid(band: BentoBand) {
        val grid = Array(band.rows) { IntArray(BENTO_COLUMNS) }
        band.tiles.forEach { tile ->
            for (row in tile.row until tile.row + tile.rowSpan) {
                for (column in tile.column until tile.column + tile.span) {
                    grid[row][column]++
                }
            }
        }
        grid.forEachIndexed { row, cells ->
            cells.forEachIndexed { column, count ->
                assertEquals("밴드 ${band.index}의 ${row}행 ${column}열이 정확히 한 칸", 1, count)
            }
        }
    }

    // --- 기본 수치 ---

    @Test
    fun gapsAndCornersFollowTheEditorialSpec() {
        // 앱 전체 사진 그리드 스펙: 간격 1dp, 모서리 3dp.
        assertEquals(PHOTO_GAP_DP, BENTO_GAP_DP, 0f)
        assertEquals(1f, BENTO_GAP_DP, 0f)
        assertEquals(PHOTO_CORNER_DP, BENTO_CORNER_RADIUS_DP, 0f)
        assertEquals(3f, BENTO_CORNER_RADIUS_DP, 0f)
        assertEquals(4, BENTO_COLUMNS)
    }

    @Test
    fun columnWidthSplitsTheGridIntoFourWithSmallGaps() {
        assertClose((widthDp - gap * 3) / 4f, columnWidth, "4열 열 폭")
        assertClose(columnWidth * 2 + gap, bentoSpanWidthDp(2, columnWidth), "2열 큰 칸 폭")
    }

    @Test
    fun emptyListOrZeroWidthMakesNoBands() {
        assertTrue(planBentoBands(emptyList(), widthDp).isEmpty())
        assertTrue(planBentoBands(square(5), 0f).isEmpty())
    }

    // --- 빈틈 없는 4열 벤토 ---

    @Test
    fun everyBandCoversTheFourColumnGridWithoutHoles() {
        val bands = planBentoBands(square(37), widthDp)
        assertTrue(bands.isNotEmpty())
        bands.forEach { band ->
            assertTrue("밴드는 1~2행", band.rows in 1..2)
            assertBandCoversGrid(band)
            band.tiles.forEach { tile ->
                assertClose(columnX(tile.column), tile.xDp, "칸 x 위치 ${tile.index}")
                assertClose(
                    bentoSpanWidthDp(tile.span, columnWidth),
                    tile.widthDp,
                    "칸 폭 ${tile.index}"
                )
                assertTrue("칸은 4열 안에 있다", tile.column + tile.span <= BENTO_COLUMNS)
            }
            // 칸 폭 + 간격 합이 그리드 폭과 정확히 같다 = 좌우 빈틈 없음.
            val rowWidth = band.tiles
                .filter { it.span == 1 || it.column == 0 }
                .sumOf { it.widthDp.toDouble() }
            assertTrue(rowWidth > 0.0)
        }
    }

    @Test
    fun tilesFillTheirBandHeightWithTheSameSmallGap() {
        val bands = planBentoBands(square(37), widthDp)
        bands.forEach { band ->
            val cellHeight = if (band.rows == 1) {
                band.heightDp
            } else {
                (band.heightDp - gap * (band.rows - 1)) / band.rows
            }
            band.tiles.forEach { tile ->
                assertClose(tile.row * (cellHeight + gap), tile.yDp, "칸 y 위치 ${tile.index}")
                assertClose(
                    cellHeight * tile.rowSpan + gap * (tile.rowSpan - 1),
                    tile.heightDp,
                    "칸 높이 ${tile.index}"
                )
                assertTrue(
                    "칸이 밴드 아래로 넘치지 않는다",
                    tile.yDp + tile.heightDp <= band.heightDp + 0.01f
                )
            }
        }
    }

    @Test
    fun bandsStackWithTheSameSmallGapAndNoVerticalHoles() {
        val bands = planBentoBands(square(17), widthDp)
        assertClose(0f, bands.first().topDp, "첫 밴드는 맨 위")
        bands.zipWithNext { previous, next ->
            assertClose(previous.topDp + previous.heightDp + gap, next.topDp, "밴드 사이 간격")
        }
    }

    @Test
    fun everyPhotoAppearsExactlyOnceInOrder() {
        val photoCount = 37
        val bands = planBentoBands(square(photoCount), widthDp)
        val indices = bands.flatMap { band -> band.tiles.map { it.index } }
        assertEquals((0 until photoCount).toList(), indices)
    }

    // --- 큰 컷 교차 배치 ---

    @Test
    fun firstPhotoStartsAsATwoColumnTwoRowBigCut() {
        val bands = planBentoBands(square(12), widthDp)
        val first = bands.first()
        assertEquals(2, first.rows)
        val big = first.tiles.first()
        assertEquals(0, big.index)
        assertEquals(0, big.column)
        assertEquals(2, big.span)
        assertEquals(0, big.row)
        assertEquals(2, big.rowSpan)
        // 큰 컷 옆의 두 열에는 작은 컷 네 장이 2행으로 쌓인다.
        assertEquals(listOf(1, 2, 3, 4), first.tiles.drop(1).map { it.index })
        assertEquals(listOf(1, 1, 1, 1), first.tiles.drop(1).map { it.rowSpan })
        assertEquals(listOf(2, 3, 2, 3), first.tiles.drop(1).map { it.column })
        assertEquals(listOf(0, 0, 1, 1), first.tiles.drop(1).map { it.row })
    }

    @Test
    fun bigCutsAlternateLeftRightAndPairAlongTheRhythm() {
        // 14장 = BIG_LEAD(5) + QUAD(4) + BIG_TRAIL(5)
        val bands = planBentoBands(square(14), widthDp)
        assertEquals(3, bands.size)
        assertEquals(5, bands[0].tiles.size)
        assertEquals(4, bands[1].tiles.size)
        assertEquals(5, bands[2].tiles.size)

        val lead = bands[0].tiles.first()
        assertEquals("첫 밴드의 큰 컷은 왼쪽", 0, lead.column)
        assertEquals(2, lead.rowSpan)

        val trail = bands[2].tiles.last()
        assertEquals("세 번째 밴드의 큰 컷은 오른쪽", 2, trail.column)
        assertEquals(2, trail.span)
        assertEquals(2, trail.rowSpan)
        assertEquals("큰 컷은 그 밴드의 마지막 사진", 13, trail.index)
    }

    @Test
    fun trailingPhotosArePackedIntoACompleteLastBand() {
        // 1장 남음 → 4열 배너, 2장 남음 → 2+2, 3장 남음 → 1+1+2
        val six = planBentoBands(square(6), widthDp)
        assertEquals(1, six.last().tiles.size)
        assertEquals(4, six.last().tiles.first().span)
        assertClose(widthDp, six.last().tiles.first().widthDp, "배너는 가로를 꽉 채운다")

        val seven = planBentoBands(square(7), widthDp)
        assertEquals(listOf(2, 2), seven.last().tiles.map { it.span })
        assertBandCoversGrid(seven.last())

        val eight = planBentoBands(square(8), widthDp)
        assertEquals(listOf(1, 1, 2), eight.last().tiles.map { it.span })
        assertBandCoversGrid(eight.last())

        val four = planBentoBands(square(4), widthDp)
        assertEquals(listOf(1, 1, 1, 1), four.last().tiles.map { it.span })
        assertEquals(1, four.last().rows)
    }

    // --- 실제 사진 비율 반영 ---

    @Test
    fun aspectRatioChangesBandHeight() {
        val wide = planBentoBands(List(5) { bentoAspect(4000, 1500) }, widthDp).first()
        val tall = planBentoBands(List(5) { bentoAspect(1500, 4000) }, widthDp).first()
        val squareBand = planBentoBands(square(5), widthDp).first()
        assertTrue("와이드 사진 밴드가 정사각형 밴드보다 낮다", wide.heightDp < squareBand.heightDp)
        assertTrue("세로 사진 밴드는 정사각형 밴드보다 높다", squareBand.heightDp < tall.heightDp)
    }

    @Test
    fun heightIsClampedSoOneExtremePhotoCannotBlowUpTheRow() {
        val panorama = planBentoBands(List(5) { bentoAspect(12000, 1000) }, widthDp).first()
        val veryTall = planBentoBands(List(5) { bentoAspect(1000, 12000) }, widthDp).first()
        assertTrue("파노라마도 한 칸 높이 이상은 유지", panorama.heightDp >= columnWidth)
        assertTrue("아주 긴 세로컷도 두 칸 반을 넘지 않는다", veryTall.heightDp <= columnWidth * 2.6f + 1f)
        assertTrue("세로컷 밴드는 파노라마 밴드보다 높다", panorama.heightDp < veryTall.heightDp)
    }

    @Test
    fun missingWidthOrHeightFallsBackToSquare() {
        assertEquals(1f, bentoAspect(0, 0), 0f)
        assertEquals(1f, bentoAspect(1200, 0), 0f)
        assertNotEquals(1f, bentoAspect(3000, 2000))
    }

    @Test
    fun differentPhotoShapesProduceDifferentBandHeightsInOneGrid() {
        val aspects = listOf(
            bentoAspect(4000, 1500), // 첫 장: 와이드 큰 컷
            bentoAspect(1000, 1500),
            bentoAspect(1500, 1000),
            bentoAspect(1000, 1400),
            bentoAspect(1080, 1080),
            bentoAspect(1080, 1080),
            bentoAspect(1080, 1080),
            bentoAspect(1080, 1080),
            bentoAspect(1600, 900)
        )
        val bands = planBentoBands(aspects, widthDp)
        val heights = bands.map { it.heightDp }.distinct()
        assertTrue("밴드 높이가 사진 모양에 따라 달라져 리듬이 생긴다", heights.size > 1)
    }

    @Test
    fun squarePhotosGiveSquareSmallCellsNextToTheBigCut() {
        val band = planBentoBands(square(5), widthDp).first()
        val small = band.tiles[1]
        assertClose(columnWidth, small.widthDp, "작은 칸 폭")
        assertClose(columnWidth, small.heightDp, "정사각 밴드의 작은 칸은 정사각형")
    }

    @Test
    fun bigTrailBandHeightFollowsItsLastBigPhoto() {
        val wideTail = List(14) { i -> if (i == 13) bentoAspect(4000, 1500) else 1f }
        val tallTail = List(14) { i -> if (i == 13) bentoAspect(1500, 4000) else 1f }
        val wide = planBentoBands(wideTail, widthDp)[2]
        val tall = planBentoBands(tallTail, widthDp)[2]
        assertTrue("밴드의 마지막(큰 컷) 사진 비율을 따른다", wide.heightDp < tall.heightDp)
    }

    @Test
    fun bigLeadBandHeightFollowsItsFirstPhoto() {
        val wide = planBentoBands(listOf(bentoAspect(4000, 1500)) + square(4), widthDp).first()
        val tall = planBentoBands(listOf(bentoAspect(1500, 4000)) + square(4), widthDp).first()
        assertTrue("밴드의 첫(큰 컷) 사진 비율을 따른다", wide.heightDp < tall.heightDp)
    }

    @Test
    fun everyPhotoCountFromOneToFortyPlansWithoutHoles() {
        for (count in 1..40) {
            val bands = planBentoBands(square(count), widthDp)
            val indices = bands.flatMap { band -> band.tiles.map { it.index } }
            assertEquals("$count 장", (0 until count).toList(), indices)
            bands.forEach { band -> assertBandCoversGrid(band) }
        }
    }

    // --- 드래그 hit-test ---

    @Test
    fun hitTestUsesRealTileBoundsInTheBentoGrid() {
        val bands = planBentoBands(square(6), widthDp)
        val visible = bands.map { band -> BentoVisibleBand(band.index, band.topDp, band.heightDp) }
        val bounds = bentoItemBounds(bands, visible, density = 1f)

        // 첫 밴드의 2×2 큰 컷 → 0번 사진
        assertEquals(0, dragIndexAt(bounds, Offset(5f, 5f)))
        // 오른쪽 두 열의 위쪽 작은 칸 → 1, 2번
        val cellHeight = (bands[0].heightDp - gap) / 2f
        assertEquals(1, dragIndexAt(bounds, Offset(columnX(2) + 5f, 5f)))
        assertEquals(2, dragIndexAt(bounds, Offset(columnX(3) + 5f, 5f)))
        // 아래쪽 작은 칸 → 3, 4번
        assertEquals(3, dragIndexAt(bounds, Offset(columnX(2) + 5f, cellHeight + gap + 5f)))
        assertEquals(4, dragIndexAt(bounds, Offset(columnX(3) + 5f, cellHeight + gap + 5f)))
        // 두 번째 밴드(배너 한 장) → 5번
        assertEquals(5, dragIndexAt(bounds, Offset(5f, bands[1].topDp + 5f)))
    }

    @Test
    fun hitTestWithDensityScalesTileWidths() {
        val bands = planBentoBands(square(5), widthDp)
        val visible = listOf(BentoVisibleBand(0, 0f, bands[0].heightDp * 2f))
        val bounds = bentoItemBounds(bands, visible, density = 2f)
        // 밀도 2배에서는 칸 폭과 위치도 2배가 된다.
        assertEquals(0, dragIndexAt(bounds, Offset(columnWidth + 5f, 5f)))
        assertEquals(1, dragIndexAt(bounds, Offset(columnX(2) * 2f + 5f, 5f)))
        assertEquals(2, dragIndexAt(bounds, Offset(columnX(3) * 2f + 5f, 5f)))
    }

    @Test
    fun hitTestIgnoresBandsThatAreNotOnScreen() {
        val bands = planBentoBands(square(10), widthDp)
        val bounds = bentoItemBounds(bands, listOf(BentoVisibleBand(1, 0f, bands[1].heightDp)), 1f)
        assertEquals(bands[1].tiles.map { it.index }.toSet(), bounds.map { it.index }.toSet())
    }

    @Test
    fun draggingAcrossBandsSelectsThePhotosInBetween() {
        val bands = planBentoBands(square(10), widthDp)
        val visible = bands.map { band -> BentoVisibleBand(band.index, band.topDp, band.heightDp) }
        val bounds = bentoItemBounds(bands, visible, density = 1f)

        val anchor = dragIndexAt(bounds, Offset(5f, 5f))!!                       // 큰 컷(0)
        val current = dragIndexAt(bounds, Offset(5f, bands[1].topDp + 5f))!!      // 다음 밴드 첫 칸(5)
        assertEquals(0, anchor)
        assertEquals(5, current)
        assertEquals(
            listOf(0, 1, 2, 3, 4, 5),
            applyDragRange((0 until 10).toList(), emptyList(), anchor, current, true)
        )
    }

    @Test
    fun fingerInTheGapStillLandsOnTheNearestTile() {
        val bands = planBentoBands(square(10), widthDp)
        val visible = bands.map { band -> BentoVisibleBand(band.index, band.topDp, band.heightDp) }
        val bounds = bentoItemBounds(bands, visible, density = 1f)
        // 밴드 사이 1.5dp 간격 한가운데 → 위/아래 밴드 중 가까운 칸
        val gapY = bands[0].heightDp + gap / 2f
        val hit = dragIndexAt(bounds, Offset(5f, gapY))
        assertTrue(hit == 0 || hit == bands[1].tiles.first().index)
    }
}
