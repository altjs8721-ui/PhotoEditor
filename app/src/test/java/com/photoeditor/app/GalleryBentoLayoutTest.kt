package com.photoeditor.app

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * 갤러리 날짜별 벤토 그룹 배치를 확인한다.
 * (실제 LazyColumn 측정·제스처는 Compose/Android 런타임이라 실기기에서 확인한다.)
 */
class GalleryBentoLayoutTest {

    private val widthDp = 400f
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    /** 같은 날짜 안에서만 시간을 조금씩 달리한 시각(ms). */
    private fun day(year: Int, month: Int, dayOfMonth: Int, hour: Int = 12): Long =
        LocalDate.of(year, month, dayOfMonth)
            .atTime(hour, 0)
            .atZone(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    private fun square(count: Int) = List(count) { 1f }

    private fun assertClose(expected: Float, actual: Float, message: String) {
        assertTrue("$message (expected=$expected, actual=$actual)", kotlin.math.abs(expected - actual) < 0.01f)
    }

    private fun plan(dates: List<Long>): GalleryBentoPlan =
        planGalleryBento(dates, square(dates.size), widthDp, timeZone = utc)

    // --- 날짜 그룹 나누기 ---

    @Test
    fun consecutivePhotosOfTheSameDayBecomeOneSection() {
        val dates = listOf(
            day(2026, 11, 28, 20), day(2026, 11, 28, 9), day(2026, 11, 28, 1),
            day(2026, 11, 27, 22), day(2026, 11, 27, 8),
            day(2026, 11, 25, 13)
        )
        val sections = galleryDateSections(dates, utc)
        assertEquals(3, sections.size)
        assertEquals(listOf(0, 3, 5), sections.map { it.startIndex })
        assertEquals(listOf(3, 2, 1), sections.map { it.count })
        assertEquals(listOf("2026.11.28", "2026.11.27", "2026.11.25"), sections.map { it.label })
    }

    @Test
    fun theSameDayAppearingAgainStartsANewSectionInListOrder() {
        // 정렬이 흐트러져 같은 날짜가 다시 나와도 사진 순서는 그대로 두고 별도 그룹으로 둔다.
        val dates = listOf(day(2026, 11, 28), day(2026, 11, 27), day(2026, 11, 28))
        val sections = galleryDateSections(dates, utc)
        assertEquals(listOf(1, 1, 1), sections.map { it.count })
        assertEquals(listOf(0, 1, 2), sections.map { it.startIndex })
    }

    @Test
    fun photosWithoutADateShareOneGroupLabeledNoDate() {
        val sections = galleryDateSections(listOf(0L, 0L, day(2026, 11, 28)), utc)
        assertEquals(2, sections.size)
        assertEquals("날짜 없음", sections.first().label)
        assertEquals(2, sections.first().count)
    }

    @Test
    fun emptyListMakesNoSectionsOrRows() {
        val empty = planGalleryBento(emptyList(), emptyList(), widthDp, timeZone = utc)
        assertTrue(empty.sections.isEmpty())
        assertTrue(empty.rows.isEmpty())
        assertTrue(empty.bands.isEmpty())
        assertTrue(planGalleryBento(listOf(day(2026, 11, 28)), square(1), 0f, timeZone = utc).rows.isEmpty())
    }

    // --- 배치 ---

    @Test
    fun everySectionStartsWithItsOwnDateLabel() {
        val dates = List(5) { day(2026, 11, 28) } + List(4) { day(2026, 11, 27) } + List(2) { day(2026, 11, 25) }
        val plan = plan(dates)

        // 줄 순서: 라벨 → 그 날짜의 밴드들 → 다음 라벨 …
        val headers = plan.rows.filterIsInstance<GalleryDateHeaderRow>()
        assertEquals(3, headers.size)
        assertEquals(listOf("2026.11.28", "2026.11.27", "2026.11.25"), headers.map { it.label })
        plan.sections.forEachIndexed { sectionIndex, section ->
            val firstRow = plan.rows.first { it.sectionIndex == sectionIndex }
            assertTrue("그룹마다 첫 줄은 날짜 라벨", firstRow is GalleryDateHeaderRow)
            assertEquals(section.label, (firstRow as GalleryDateHeaderRow).label)
        }
        // 첫 그룹 위에도 라벨이 있고, 구분선 같은 다른 줄은 없다.
        assertTrue(plan.rows.first() is GalleryDateHeaderRow)
        assertTrue(plan.rows.all { it is GalleryDateHeaderRow || it is GalleryBandRow })
        assertEquals(headers.first().isFirst, true)
        assertEquals(headers.drop(1).all { !it.isFirst }, true)
    }

    @Test
    fun aBandNeverMixesPhotosFromDifferentDates() {
        val dates = List(7) { day(2026, 11, 28) } + List(6) { day(2026, 11, 27) } + List(1) { day(2026, 11, 20) }
        val plan = plan(dates)
        plan.rows.filterIsInstance<GalleryBandRow>().forEach { row ->
            val section = plan.sections[row.sectionIndex]
            row.band.tiles.forEach { tile ->
                assertTrue(
                    "밴드 ${row.itemIndex}의 ${tile.index}번 사진이 그 날짜(${section.label}) 안에 있다",
                    tile.index in section.startIndex until section.endIndexExclusive
                )
            }
            assertEquals(
                "밴드의 사진 수만큼만 그 날짜 사진을 쓴다",
                row.band.tiles.size,
                row.band.tiles.map { it.index }.distinct().size
            )
        }
    }

    @Test
    fun tileIndicesStayContinuousAcrossDateGroups() {
        val dates = List(6) { day(2026, 11, 28) } + List(5) { day(2026, 11, 27) } + List(3) { day(2026, 11, 20) }
        val plan = plan(dates)
        val indices = plan.bands.flatMap { band -> band.tiles.map { it.index } }
        assertEquals((0 until dates.size).toList(), indices)
        // 그룹별 사진 수 합이 전체와 같다.
        assertEquals(dates.size, plan.sections.sumOf { it.count })
        // 각 그룹은 자기 날짜의 첫 사진을 큰 컷으로 시작한다.
        plan.sections.forEach { section ->
            val firstBand = plan.rows.filterIsInstance<GalleryBandRow>()
                .first { it.sectionIndex == plan.sections.indexOf(section) }
            val lead = firstBand.band.tiles.first()
            assertEquals(section.startIndex, lead.index)
            if (section.count >= 5) {
                assertEquals(2, lead.span)
                assertEquals(2, lead.rowSpan)
            }
        }
    }

    @Test
    fun eachSectionIsPackedWithoutHolesOnItsOwn() {
        val dates = List(9) { day(2026, 11, 28) } + List(4) { day(2026, 11, 27) }
        val plan = plan(dates)
        plan.sections.forEachIndexed { sectionIndex, section ->
            val buckets = plan.rows.filterIsInstance<GalleryBandRow>()
                .filter { it.sectionIndex == sectionIndex }
                .flatMap { row -> row.band.tiles.map { it.index } }
            // 그 날짜 사진이 빠짐없이 정확히 한 번씩 들어간다.
            assertEquals(
                (section.startIndex until section.endIndexExclusive).toList(),
                buckets.sorted()
            )
            // 그룹 안에서 밴드가 세로로 겹치거나 비지 않는다.
            val bands = plan.rows.filterIsInstance<GalleryBandRow>()
                .filter { it.sectionIndex == sectionIndex }
                .map { it.band }
            assertClose(0f, bands.first().topDp, "그룹의 첫 밴드는 맨 위")
            bands.zipWithNext { previous, next ->
                assertClose(previous.topDp + previous.heightDp + BENTO_GAP_DP, next.topDp, "밴드 사이 간격")
            }
        }
    }

    // --- 드래그 hit-test ---

    /** LazyColumn이 모든 줄을 화면에 그린 상황을 흉내 낸다(라벨 줄 높이는 hit-test에 쓰이지 않는다). */
    private fun visibleItems(plan: GalleryBentoPlan): List<BentoVisibleBand> {
        var top = 0f
        return plan.rows.map { row ->
            val height = when (row) {
                is GalleryDateHeaderRow -> 20f
                is GalleryBandRow -> row.band.heightDp
            }
            BentoVisibleBand(row.itemIndex, top, height).also { top += height + BENTO_GAP_DP }
        }
    }

    @Test
    fun hitTestMapsBandsThroughTheDateLabelRows() {
        val dates = List(5) { day(2026, 11, 28) } + List(5) { day(2026, 11, 27) }
        val plan = plan(dates)
        val visible = visibleItems(plan)
        val bounds = galleryBentoItemBounds(plan, visible, density = 1f)

        // 라벨 줄은 칸이 아니다: 날짜 라벨 위치에서는 어떤 사진도 잡히지 않는다.
        val header = visible.first { plan.rows[it.index] is GalleryDateHeaderRow }
        assertTrue(
            "날짜 라벨 위에서는 칸이 잡히지 않는다",
            bounds.none { it.top == header.topPx }
        )

        // 밴드의 칸 사각형 top은 LazyColumn 항목 위치 + 밴드 안 칸 offset과 정확히 같다.
        plan.rows.filterIsInstance<GalleryBandRow>().forEach { row ->
            val item = visible.first { it.index == row.itemIndex }
            row.band.tiles.forEach { tile ->
                val bound = bounds.first { it.index == tile.index }
                assertClose(tile.xDp, bound.left, "칸 왼쪽 ${tile.index}")
                assertClose(item.topPx + tile.yDp, bound.top, "칸 위쪽 ${tile.index}")
                assertClose(tile.widthDp, bound.width, "칸 폭 ${tile.index}")
                assertClose(tile.heightDp, bound.height, "칸 높이 ${tile.index}")
            }
        }
        // 모든 사진이 정확히 한 번씩 hit-test 경계를 가진다.
        assertEquals((0 until dates.size).toList(), bounds.map { it.index }.sorted())
    }

    @Test
    fun draggingAcrossADateBoundarySelectsEveryPhotoInBetween() {
        val dates = List(5) { day(2026, 11, 28) } + List(5) { day(2026, 11, 27) }
        val plan = plan(dates)
        val visible = visibleItems(plan)
        val bounds = galleryBentoItemBounds(plan, visible, density = 1f)

        /** 사진 한 장의 화면 위 실제 좌표(항목 위치 + 칸 안 offset). */
        fun pointOf(index: Int): Offset {
            val row = plan.rows.filterIsInstance<GalleryBandRow>()
                .first { row -> row.band.tiles.any { it.index == index } }
            val item = visible.first { it.index == row.itemIndex }
            val tile = row.band.tiles.first { it.index == index }
            return Offset(tile.xDp + 4f, item.topPx + tile.yDp + 4f)
        }

        // 첫 날짜의 큰 컷(0번)에서 다음 날짜의 첫 칸(5번)까지 끌면 0~5가 모두 선택된다.
        val anchor = dragIndexAt(bounds, pointOf(0))
        val current = dragIndexAt(bounds, pointOf(5))
        assertEquals(0, anchor)
        assertEquals(5, current)
        assertEquals(
            listOf(0, 1, 2, 3, 4, 5),
            applyDragRange((0 until 10).toList(), emptyList(), anchor!!, current!!, true)
        )
    }

    @Test
    fun hitTestIgnoresAColumnOfOnlyDateLabels() {
        val plan = plan(listOf(day(2026, 11, 28), day(2026, 11, 27)))
        val headersOnly = plan.rows
            .filterIsInstance<GalleryDateHeaderRow>()
            .map { BentoVisibleBand(it.itemIndex, it.itemIndex * 100f, 20f) }
        assertTrue(galleryBentoItemBounds(plan, headersOnly, density = 1f).isEmpty())
        assertFalse(plan.rows.isEmpty())
    }
}
