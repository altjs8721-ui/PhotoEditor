package com.photoeditor.app

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.isActive

/**
 * 화면 끝 자동 스크롤을 시작하는 가장자리 폭(dp).
 * 손가락이 위/아래 이 폭 안에 머물면 그리드가 스스로 스크롤된다.
 */
internal const val DRAG_AUTO_SCROLL_EDGE_DP = 72f

/** 자동 스크롤 한 프레임당 최대 이동량(dp). */
internal const val DRAG_AUTO_SCROLL_MAX_STEP_DP = 20f

/** 자동 스크롤이 가장 느릴 때(가장자리에 막 들어왔을 때)의 비율. */
private const val DRAG_AUTO_SCROLL_MIN_RATIO = 0.25f

/** 그리드/리스트 한 칸의 화면 위치(컨테이너 좌표). index는 화면이 정하는 선택 단위 번호다. */
internal data class DragItemBounds(
    val index: Int,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

/**
 * 길게 누른 칸(anchor)과 현재 손가락이 있는 칸(current) 사이의 범위.
 * 드래그 방향이 어느 쪽이어도 시작·끝을 포함하고, 순서는 손가락이 지나간 방향을 따른다.
 * (위→아래는 anchor..current, 아래→위는 anchor downTo current)
 */
internal fun dragRangeIndices(anchor: Int, current: Int): IntProgression =
    if (anchor <= current) anchor..current else anchor downTo current

/**
 * 드래그 시작 전 선택 상태(baseSelected)에 드래그 범위를 목표 상태(select)로 적용한 결과를 만든다.
 *
 * - 범위 안: select가 true면 모두 선택, false면 모두 해제
 * - 범위 밖: 드래그 시작 전 상태 그대로 (방향을 되돌려 범위에서 빠진 칸은 원래대로 돌아온다)
 *
 * 결과의 순서는 선택 순서다. 드래그 전에 골라 둔 항목이 앞에 그대로 남고,
 * 새로 지나간 항목이 드래그 방향 순서로 뒤에 붙는다. 선택 번호 배지가 그 순서대로 1, 2, 3...이 된다.
 */
internal fun <T> applyDragRange(
    items: List<T>,
    baseSelected: List<T>,
    anchor: Int,
    current: Int,
    select: Boolean
): List<T> {
    if (items.isEmpty() || anchor !in items.indices) return baseSelected
    val rangeItems = dragRangeIndices(anchor, current)
        .mapNotNull { items.getOrNull(it) }
        .distinct()
    if (rangeItems.isEmpty()) return baseSelected
    if (select) {
        // 이미 선택돼 있던 항목은 번호를 그대로 두고, 새로 지나간 항목만 드래그 방향 순서로 뒤에 붙인다.
        val already = baseSelected.toSet()
        return baseSelected + rangeItems.filter { it !in already }
    }
    val removed = rangeItems.toSet()
    return baseSelected.filter { it !in removed }
}

/**
 * 손가락 좌표에 해당하는 칸의 index. 정확히 칸 안에 있으면 그 칸,
 * 아니면(간격/자동 스크롤 중 가장자리) 가장 가까운 칸을 돌려준다.
 */
internal fun dragIndexAt(bounds: List<DragItemBounds>, position: Offset): Int? {
    if (bounds.isEmpty()) return null
    bounds.forEach { item ->
        if (position.x >= item.left && position.x < item.right &&
            position.y >= item.top && position.y < item.bottom
        ) {
            return item.index
        }
    }
    var bestIndex: Int? = null
    var bestDistance = Float.MAX_VALUE
    bounds.forEach { item ->
        val dx = when {
            position.x < item.left -> item.left - position.x
            position.x > item.right -> position.x - item.right
            else -> 0f
        }
        val dy = when {
            position.y < item.top -> item.top - position.y
            position.y > item.bottom -> position.y - item.bottom
            else -> 0f
        }
        val distance = dx * dx + dy * dy
        if (distance < bestDistance) {
            bestDistance = distance
            bestIndex = item.index
        }
    }
    return bestIndex
}

/**
 * 자동 스크롤 한 프레임 이동량(px). 음수는 위로, 양수는 아래로 스크롤한다.
 *
 * @param pointerY 컨테이너 위쪽 기준 손가락 Y
 * @param viewportHeight 스크롤 영역 높이
 * @param bottomInset 하단 슬림 선택 바처럼 스크롤 영역을 가리는 높이
 * @param edge 가장자리 판정 폭
 * @param maxStep 가장 빠를 때의 이동량
 */
internal fun dragAutoScrollStep(
    pointerY: Float,
    viewportHeight: Float,
    bottomInset: Float,
    edge: Float,
    maxStep: Float
): Float {
    if (viewportHeight <= 0f || edge <= 0f || maxStep <= 0f) return 0f
    val usableBottom = (viewportHeight - bottomInset).coerceAtLeast(0f)
    if (usableBottom <= 0f) return 0f
    // 위·아래 가장자리가 겹치지 않도록 판정 폭을 절반으로 제한한다.
    val effectiveEdge = edge.coerceAtMost(usableBottom / 2f)
    if (effectiveEdge <= 0f) return 0f
    if (pointerY < effectiveEdge) {
        val depth = ((effectiveEdge - pointerY) / effectiveEdge).coerceIn(0f, 1f)
        return -maxStep * (DRAG_AUTO_SCROLL_MIN_RATIO + (1f - DRAG_AUTO_SCROLL_MIN_RATIO) * depth)
    }
    val bottomEdgeStart = usableBottom - effectiveEdge
    if (pointerY > bottomEdgeStart) {
        val depth = ((pointerY - bottomEdgeStart) / effectiveEdge).coerceIn(0f, 1f)
        return maxStep * (DRAG_AUTO_SCROLL_MIN_RATIO + (1f - DRAG_AUTO_SCROLL_MIN_RATIO) * depth)
    }
    return 0f
}

/**
 * 한 번의 드래그 선택 세션 상태.
 *
 * 길게 누른 칸이 이미 선택돼 있으면 해제 모드, 아니면 선택 모드로 시작하고,
 * 드래그 범위가 바뀔 때마다 시작 전 상태(baseline)에 범위를 적용해 돌려준다.
 */
internal class DragRangeSelection<T> {
    var active by mutableStateOf(false)
        private set

    var anchorIndex by mutableIntStateOf(-1)
        private set

    private var baseline: List<T> = emptyList()
    private var selecting = true

    /** @return 적용할 새 선택 목록. 드래그를 시작할 수 없으면 null. */
    fun begin(items: List<T>, selected: List<T>, index: Int): List<T>? {
        if (index !in items.indices) {
            end()
            return null
        }
        baseline = selected
        anchorIndex = index
        selecting = items[index] !in selected
        active = true
        return applyDragRange(items, baseline, index, index, selecting)
    }

    /** @return 적용할 새 선택 목록. 범위가 그대로면 null이 아니라 같은 목록을 돌려준다. */
    fun extend(items: List<T>, index: Int): List<T>? {
        if (!active || index !in items.indices) return null
        return applyDragRange(items, baseline, anchorIndex, index, selecting)
    }

    fun end() {
        active = false
        anchorIndex = -1
        baseline = emptyList()
        selecting = true
    }
}

/**
 * 화면 하나의 드래그 선택 연결고리.
 *
 * 화면은 매 리컴포지션마다 items/selected/apply/indexAt을 최신 상태로 채워 두고,
 * Modifier.dragRangeSelect()와 DragRangeAutoScroll()에 넘긴다.
 */
internal class DragRangeGesture<T> {
    /** 현재 화면에 보이는 순서대로의 선택 단위 목록. */
    var items: () -> List<T> = { emptyList() }

    /** 드래그 시작 전 선택 목록(순서 유지). */
    var selected: () -> List<T> = { emptyList() }

    /** 새 선택 목록을 화면 상태에 반영한다. */
    var apply: (List<T>) -> Unit = {}

    /** 손가락 좌표에 해당하는 선택 단위 번호(칸이 없으면 null). */
    var indexAt: (Offset) -> Int? = { null }

    /** 드래그가 시작될 때(선택 모드 진입 등). */
    var onStart: () -> Unit = {}

    /** 드래그가 끝났을 때(선택이 비면 선택 모드 해제 등). */
    var onFinish: () -> Unit = {}

    val selection = DragRangeSelection<T>()

    /** 마지막 손가락 위치(컨테이너 좌표). 자동 스크롤 재판정에 쓴다. */
    val pointer = mutableStateOf(Offset.Zero)

    /** 스크롤 영역 높이(px). onSizeChanged로 채운다. */
    var viewportHeight by mutableFloatStateOf(0f)

    fun beginAt(position: Offset) {
        pointer.value = position
        val list = items()
        val index = indexAt(position) ?: -1
        val next = selection.begin(list, selected(), index) ?: return
        apply(next)
        onStart()
    }

    fun extendTo(position: Offset) {
        pointer.value = position
        if (!selection.active) return
        val index = indexAt(position) ?: return
        selection.extend(items(), index)?.let(apply)
    }

    fun finish() {
        selection.end()
        onFinish()
    }
}

/**
 * 길게 누른 뒤 끌면 범위 선택/해제하는 제스처.
 *
 * 롱프레스가 확인되기 전에는 아무것도 소비하지 않으므로 일반 스크롤·짧은 탭은 그대로 동작한다.
 * 확인된 뒤에는 Initial 패스에서 모든 변화(이동·손 뗌)를 소비해, 그리드/리스트의 자체 스크롤과
 * 자식 카드의 탭이 끼어들지 않게 한다(손을 뗀 뒤 엉뚱한 탭이 실행되는 것도 막는다).
 */
internal fun <T> Modifier.dragRangeSelect(gesture: DragRangeGesture<T>): Modifier =
    this
        .onSizeChanged { gesture.viewportHeight = it.height.toFloat() }
        .pointerInput(gesture) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val longPress = awaitLongPressInInitialPass(down) ?: return@awaitEachGesture
                gesture.beginAt(longPress.position)
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val released = !change.pressed
                    if (!released) gesture.extendTo(change.position)
                    change.consume()
                    if (released) break
                }
                gesture.finish()
            }
        }

/**
 * Initial 패스에서 롱프레스가 완성될 때까지 기다린다.
 * 손가락이 터치 슬롭을 넘게 움직이거나(스크롤) 다른 제스처가 이벤트를 소비하면 null.
 * 손가락이 그대로 멈춰 있어 이벤트가 오지 않아도 롱프레스 시간이 지나면 그 시점의 변화를 돌려준다.
 */
private suspend fun AwaitPointerEventScope.awaitLongPressInInitialPass(
    down: PointerInputChange
): PointerInputChange? {
    var current = down
    try {
        withTimeout(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.all { it.changedToUpIgnoreConsumed() }) return@withTimeout
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeout
                if (change.isConsumed) return@withTimeout
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    return@withTimeout
                }
                current = change
            }
        }
    } catch (_: PointerEventTimeoutCancellationException) {
        return current
    }
    return null
}

/**
 * 드래그 중 손가락이 위/아래 가장자리에 머무는 동안 부드럽게 계속 스크롤한다.
 * 스크롤이 적용된 뒤 같은 손가락 좌표로 다시 히트 테스트해 새로 들어온 칸까지 이어서 선택한다.
 */
@Composable
internal fun <T> DragRangeAutoScroll(
    gesture: DragRangeGesture<T>,
    edgePx: Float,
    maxStepPx: Float,
    bottomInsetPx: () -> Float,
    scrollBy: suspend (Float) -> Unit
) {
    val active = gesture.selection.active
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (isActive) {
            val step = dragAutoScrollStep(
                pointerY = gesture.pointer.value.y,
                viewportHeight = gesture.viewportHeight,
                bottomInset = bottomInsetPx(),
                edge = edgePx,
                maxStep = maxStepPx
            )
            if (step == 0f) {
                withFrameNanos { }
                continue
            }
            scrollBy(step)
            // 스크롤이 실제로 반영된 뒤의 배치로 다시 판정한다.
            withFrameNanos { }
            gesture.extendTo(gesture.pointer.value)
        }
    }
}

/** 그리드에 보이는 칸들의 화면 위치. index는 그리드 항목 번호 그대로다. */
internal fun LazyGridState.visibleItemBounds(): List<DragItemBounds> =
    layoutInfo.visibleItemsInfo.map { item ->
        DragItemBounds(
            index = item.index,
            left = item.offset.x.toFloat(),
            top = item.offset.y.toFloat(),
            width = item.size.width.toFloat(),
            height = item.size.height.toFloat()
        )
    }

/** 그리드 항목 번호 = 선택 단위 번호인 화면에서 손가락 좌표를 항목 번호로 바꾼다. */
internal fun LazyGridState.dragIndexOf(position: Offset): Int? =
    dragIndexAt(visibleItemBounds(), position)
