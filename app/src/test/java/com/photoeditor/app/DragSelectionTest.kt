package com.photoeditor.app

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 전 화면 드래그 연속 선택의 순수 계산 규칙을 확인한다.
 * (제스처 인식·LazyGrid 배치는 Compose/Android 런타임이라 실기기에서 확인한다.)
 */
class DragSelectionTest {

    private val items = listOf("a", "b", "c", "d", "e", "f")

    // --- 범위 계산 ---

    @Test
    fun rangeIsInclusiveInBothDirections() {
        assertEquals(listOf(2, 3, 4, 5), dragRangeIndices(2, 5).toList())
        // 아래에서 위로 끌면 시작점이 앞에 온다(오래된 순 → 최신 순).
        assertEquals(listOf(5, 4, 3, 2), dragRangeIndices(5, 2).toList())
        assertEquals(listOf(3), dragRangeIndices(3, 3).toList())
    }

    // --- 선택 모드 ---

    @Test
    fun selectFillsEveryItemInsideTheRange() {
        assertEquals(
            listOf("b", "c", "d"),
            applyDragRange(items, emptyList(), anchor = 1, current = 3, select = true)
        )
    }

    @Test
    fun selectKeepsAlreadySelectedItemsOutsideTheRange() {
        assertEquals(
            listOf("a", "b", "c", "d"),
            applyDragRange(items, listOf("a"), anchor = 1, current = 3, select = true)
        )
    }

    @Test
    fun selectNumbersItemsInDragDirectionFromTopToBottom() {
        // 위에서 아래로 끌면 시작점(위)부터 1, 2, 3...
        assertEquals(
            listOf("b", "c", "d"),
            applyDragRange(items, emptyList(), anchor = 1, current = 3, select = true)
        )
    }

    @Test
    fun selectNumbersItemsInDragDirectionFromBottomToTop() {
        // 아래에서 위로 끌면 시작점(아래)부터 1, 2, 3...: d가 1번, c가 2번, b가 3번, a가 4번.
        assertEquals(
            listOf("d", "c", "b", "a"),
            applyDragRange(items, emptyList(), anchor = 3, current = 0, select = true)
        )
    }

    @Test
    fun selectKeepsEarlierSelectedItemsAheadOfTheDraggedOnes() {
        // 드래그 전에 고른 a는 1번 그대로, 새로 지나간 d, c, b가 그 뒤에 드래그 순서대로 붙는다.
        assertEquals(
            listOf("a", "d", "c", "b"),
            applyDragRange(items, listOf("a"), anchor = 3, current = 1, select = true)
        )
    }

    @Test
    fun selectDoesNotRenumberAnAlreadySelectedItemInsideTheRange() {
        // 범위 안에 이미 선택된 b가 있으면 b는 원래 번호(1번)를 지키고, 새로 지나간 d, c만 뒤에 붙는다.
        assertEquals(
            listOf("b", "d", "c"),
            applyDragRange(items, listOf("b"), anchor = 3, current = 1, select = true)
        )
    }

    @Test
    fun reversingTheDragRestoresItemsThatLeftTheRange() {
        // 1→3으로 끌면 b,c,d가 선택되고, 1로 되돌리면 범위에서 빠진 c,d는 시작 전 상태(없음)로 돌아온다.
        val dragged = applyDragRange(items, listOf("a"), anchor = 1, current = 3, select = true)
        assertEquals(listOf("a", "b", "c", "d"), dragged)
        val reversed = applyDragRange(items, listOf("a"), anchor = 1, current = 1, select = true)
        assertEquals(listOf("a", "b"), reversed)
    }

    // --- 해제 모드 ---

    @Test
    fun deselectRemovesEveryItemInsideTheRange() {
        assertEquals(
            listOf("a", "f"),
            applyDragRange(items, listOf("a", "b", "c", "d", "f"), anchor = 1, current = 3, select = false)
        )
    }

    @Test
    fun reversingADeselectRestoresItemsThatLeftTheRange() {
        val base = listOf("a", "b", "c", "d")
        assertEquals(
            listOf("a"),
            applyDragRange(items, base, anchor = 1, current = 3, select = false)
        )
        // b로 되돌리면 c,d는 다시 선택된 상태로 복원된다.
        assertEquals(
            listOf("a", "c", "d"),
            applyDragRange(items, base, anchor = 1, current = 1, select = false)
        )
    }

    @Test
    fun deselectingEverythingLeavesAnEmptySelection() {
        assertTrue(
            applyDragRange(items, listOf("a", "b"), anchor = 0, current = 1, select = false).isEmpty()
        )
    }

    // --- 경계 ---

    @Test
    fun outOfRangeAnchorLeavesSelectionUntouched() {
        assertEquals(listOf("a"), applyDragRange(items, listOf("a"), anchor = 9, current = 2, select = true))
        assertEquals(listOf("a"), applyDragRange(emptyList(), listOf("a"), anchor = 0, current = 0, select = true))
    }

    @Test
    fun currentIndexPastTheEndClampsToTheLastItem() {
        assertEquals(
            listOf("e", "f"),
            applyDragRange(items, emptyList(), anchor = 4, current = 99, select = true)
        )
    }

    // --- 히트 테스트 ---

    private val bounds = listOf(
        DragItemBounds(index = 0, left = 0f, top = 0f, width = 100f, height = 100f),
        DragItemBounds(index = 1, left = 110f, top = 0f, width = 100f, height = 100f),
        DragItemBounds(index = 2, left = 0f, top = 110f, width = 100f, height = 100f)
    )

    @Test
    fun hitTestFindsTheItemUnderTheFinger() {
        assertEquals(1, dragIndexAt(bounds, Offset(150f, 50f)))
        assertEquals(2, dragIndexAt(bounds, Offset(10f, 200f)))
    }

    @Test
    fun hitTestInTheGapFallsBackToTheNearestItem() {
        // 두 칸 사이 간격(105px)에 손가락이 있으면 가로로 가장 가까운 칸을 고른다.
        assertEquals(1, dragIndexAt(bounds, Offset(108f, 10f)))
        // 칸 아래 빈 곳(자동 스크롤로 가장자리에 머문 경우)은 세로로 가장 가까운 칸.
        assertEquals(2, dragIndexAt(bounds, Offset(50f, 260f)))
    }

    @Test
    fun hitTestWithNoItemsReturnsNull() {
        assertNull(dragIndexAt(emptyList(), Offset(1f, 1f)))
    }

    // --- 화면 끝 자동 스크롤 ---

    @Test
    fun middleOfTheViewportDoesNotScroll() {
        assertEquals(0f, dragAutoScrollStep(700f, 1400f, 0f, 100f, 20f), 0.001f)
    }

    @Test
    fun topEdgeScrollsUpAndBottomEdgeScrollsDown() {
        assertTrue(dragAutoScrollStep(10f, 1400f, 0f, 100f, 20f) < 0f)
        assertTrue(dragAutoScrollStep(1390f, 1400f, 0f, 100f, 20f) > 0f)
    }

    @Test
    fun deeperInTheEdgeZoneScrollsFaster() {
        val shallow = dragAutoScrollStep(95f, 1400f, 0f, 100f, 20f)
        val deep = dragAutoScrollStep(5f, 1400f, 0f, 100f, 20f)
        assertTrue(kotlin.math.abs(deep) > kotlin.math.abs(shallow))
    }

    @Test
    fun bottomInsetPushesTheScrollZoneAboveTheSelectionBar() {
        // 하단 슬림 바(높이 300px)가 가리면, 뷰포트 맨 아래(1390px)는 여전히 스크롤 구역이고
        // 바 바로 위(1100px)도 스크롤 구역이어야 한다.
        assertTrue(dragAutoScrollStep(1100f, 1400f, 300f, 100f, 20f) > 0f)
        assertTrue(dragAutoScrollStep(900f, 1400f, 300f, 100f, 20f) == 0f)
    }

    @Test
    fun emptyViewportDoesNotScroll() {
        assertEquals(0f, dragAutoScrollStep(10f, 0f, 0f, 100f, 20f), 0.001f)
    }

    // --- 드래그 세션 상태 ---

    @Test
    fun longPressOnUnselectedStartsSelectingAndTogglesThatItem() {
        val selection = DragRangeSelection<String>()
        assertEquals(listOf("b"), selection.begin(items, emptyList(), index = 1))
        assertTrue(selection.active)

        assertEquals(listOf("b", "c", "d"), selection.extend(items, 3))
        selection.end()
        assertFalse(selection.active)
        assertNull(selection.extend(items, 4))
    }

    @Test
    fun longPressOnSelectedStartsDeselecting() {
        val selection = DragRangeSelection<String>()
        val base = listOf("b", "c")
        assertEquals(listOf("c"), selection.begin(items, base, index = 1))
        assertEquals(emptyList<String>(), selection.extend(items, 2))
    }

    @Test
    fun invalidIndexDoesNotStartADrag() {
        val selection = DragRangeSelection<String>()
        assertNull(selection.begin(items, listOf("a"), index = -1))
        assertFalse(selection.active)
    }

    @Test
    fun gestureAppliesRangesThroughTheHostCallbacks() {
        var current: List<Int> = emptyList()
        val gesture = DragRangeGesture<Int>()
        gesture.items = { listOf(0, 1, 2, 3, 4) }
        gesture.selected = { current }
        gesture.apply = { next -> current = next }
        gesture.indexAt = { offset -> (offset.y / 100f).toInt().takeIf { it in 0..4 } }

        var started = false
        var finished = false
        gesture.onStart = { started = true }
        gesture.onFinish = { finished = true }

        gesture.beginAt(Offset(0f, 50f))
        assertTrue(started)
        assertEquals(listOf(0), current)

        gesture.extendTo(Offset(0f, 350f))
        assertEquals(listOf(0, 1, 2, 3), current)

        gesture.extendTo(Offset(0f, 150f))
        assertEquals(listOf(0, 1), current)

        gesture.finish()
        assertTrue(finished)
        assertFalse(gesture.selection.active)
    }
}
