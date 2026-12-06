package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 패스트 스크롤바의 계산식을 고정한다.
 *
 * 화면을 실제로 그려 보는 일은 실기기에서 확인하고, 여기서는 진행률·핸들 높이·드래그 감도가
 * 숫자로 정해진 값 그대로인지 본다.
 */
class FastScrollbarTest {

    @Test
    fun emptyListHasNothingToScroll() {
        val metrics = fastScrollMetrics(
            totalItems = 0,
            visibleItems = 0,
            firstVisibleIndex = 0,
            firstVisibleOffsetPx = 0,
            visibleItemSizesPx = emptyList(),
            viewportSizePx = 2000
        )
        assertFalse(metrics.canScroll)
        assertEquals(0f, metrics.fraction, 0f)
        assertEquals(0f, metrics.maxScrollPx, 0f)
    }

    @Test
    fun fewItemsThatFitOnOneScreenHideTheHandle() {
        // 3장이 한 화면에 다 들어오면(보이는 항목 3 = 전체 3) 스크롤할 것이 없다.
        val metrics = fastScrollMetrics(
            totalItems = 3,
            visibleItems = 3,
            firstVisibleIndex = 0,
            firstVisibleOffsetPx = 0,
            visibleItemSizesPx = listOf(400, 400, 400),
            viewportSizePx = 2000
        )
        assertFalse(metrics.canScroll)
    }

    @Test
    fun longListStartsAtZeroAndCanScroll() {
        val metrics = fastScrollMetrics(
            totalItems = 100,
            visibleItems = 10,
            firstVisibleIndex = 0,
            firstVisibleOffsetPx = 0,
            visibleItemSizesPx = List(10) { 100 },
            viewportSizePx = 1000
        )
        assertTrue(metrics.canScroll)
        assertEquals(0f, metrics.fraction, 0f)
        // 100개 × 100px = 10,000px, 화면 1,000px → 최대 9,000px 이동.
        assertEquals(9000f, metrics.maxScrollPx, 0.01f)
    }

    @Test
    fun middleOfTheListIsHalfWay() {
        val metrics = fastScrollMetrics(
            totalItems = 100,
            visibleItems = 10,
            firstVisibleIndex = 45,
            firstVisibleOffsetPx = 0,
            visibleItemSizesPx = List(10) { 100 },
            viewportSizePx = 1000
        )
        assertEquals(0.5f, metrics.fraction, 0.001f)
    }

    @Test
    fun scrolledOffsetIsCountedInTheProgress() {
        // 첫 보이는 항목이 화면 위로 50px 밀렸으면 그만큼 더 내려온 것이다.
        val metrics = fastScrollMetrics(
            totalItems = 100,
            visibleItems = 10,
            firstVisibleIndex = 45,
            firstVisibleOffsetPx = -50,
            visibleItemSizesPx = List(10) { 100 },
            viewportSizePx = 1000
        )
        assertEquals((4500f + 50f) / 9000f, metrics.fraction, 0.001f)
    }

    @Test
    fun progressNeverLeavesZeroToOne() {
        val over = fastScrollMetrics(
            totalItems = 100,
            visibleItems = 10,
            firstVisibleIndex = 99,
            firstVisibleOffsetPx = -1000,
            visibleItemSizesPx = List(10) { 100 },
            viewportSizePx = 1000
        )
        assertEquals(1f, over.fraction, 0f)
    }

    @Test
    fun thumbHeightFollowsVisibleRatioWithAMinimum() {
        // 100개 중 10개가 보이면 트랙의 10%.
        assertEquals(100f, fastScrollThumbHeightPx(1000f, 100, 10, 40f), 0.01f)
        // 아주 긴 목록이라도 최소 높이(40dp 상당)보다 작아지지 않는다.
        assertEquals(40f, fastScrollThumbHeightPx(1000f, 10000, 10, 40f), 0.01f)
        // 트랙이 최소 높이보다 짧으면 트랙에 맞춘다.
        assertEquals(30f, fastScrollThumbHeightPx(30f, 10000, 10, 40f), 0.01f)
    }

    @Test
    fun thumbTopUsesTheTravelInsideTheTrack() {
        // 트랙 1000, 핸들 100 → 이동 가능 거리 900. 절반이면 450.
        assertEquals(450f, fastScrollThumbTopPx(0.5f, 1000f, 100f), 0.01f)
        assertEquals(0f, fastScrollThumbTopPx(0f, 1000f, 100f), 0.01f)
        assertEquals(900f, fastScrollThumbTopPx(1f, 1000f, 100f), 0.01f)
    }

    @Test
    fun dragMovesTheProgressByTheFingerDeltaOnly() {
        // 손가락이 90px 내려가면 이동 거리 900px의 10%만큼만 오른다(터치 지점으로 점프하지 않는다).
        assertEquals(0.6f, fastScrollFractionAfterDrag(0.5f, 90f, 900f), 0.001f)
        assertEquals(0.4f, fastScrollFractionAfterDrag(0.5f, -90f, 900f), 0.001f)
        // 끝을 넘어가도 0..1을 벗어나지 않는다.
        assertEquals(1f, fastScrollFractionAfterDrag(0.9f, 500f, 900f), 0f)
        assertEquals(0f, fastScrollFractionAfterDrag(0.1f, -500f, 900f), 0f)
    }

    @Test
    fun scrollStepKeepsThumbAndContentInStep() {
        // 트랙 끝까지 끌면 목록도 끝까지 간다: 90px / 900px × 9,000px = 900px.
        assertEquals(900f, fastScrollScrollStepPx(90f, 900f, 9000f), 0.01f)
        // 움직일 곳이 없으면 0.
        assertEquals(0f, fastScrollScrollStepPx(90f, 0f, 9000f), 0f)
        assertEquals(0f, fastScrollScrollStepPx(90f, 900f, 0f), 0f)
    }

    @Test
    fun designSpecKeepsTheAgreedScrollbarNumbers() {
        assertEquals(32f, FAST_SCROLL_TOUCH_WIDTH_DP, 0f)
        // 핸들 최소 높이는 36~44dp 사이를 지킨다.
        assertTrue(FAST_SCROLL_MIN_THUMB_HEIGHT_DP in 36f..44f)
        // 멈춘 뒤 0.9~1.1초 사이에 사라진다.
        assertTrue(FAST_SCROLLBAR_HIDE_DELAY_MS in 900L..1100L)
    }
}
