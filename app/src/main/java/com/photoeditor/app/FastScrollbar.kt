package com.photoeditor.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/**
 * 오른쪽 가장자리를 잡아 끄는 패스트 스크롤바.
 *
 * - 핸들(알약)만 그린다. 날짜 말풍선 같은 것은 띄우지 않는다.
 * - 한 화면에 항목이 다 들어와 스크롤할 것이 없으면 아예 그리지도, 터치도 받지 않는다.
 * - 평소에는 숨겨 두고, 스크롤하거나 핸들을 잡으면 바로 나타난 뒤 약 1초 뒤 부드럽게 사라진다.
 * - 핸들을 잡은 뒤에는 손가락의 세로 이동량(deltaY)만큼 진행률(fraction)만 옮긴다.
 *   터치한 자리에서 손가락 중심으로 홱 점프하지 않으므로 감도가 부드럽다.
 *
 * 화면에 넣을 때는 목록을 [FastScrollFrame]으로 감싸기만 한다. 같은 파일에서
 * `LazyColumn`(LazyListState)과 `LazyVerticalGrid`(LazyGridState)를 모두 지원한다.
 */

/** 패스트 스크롤바가 읽는 목록 상태와, 드래그로 옮길 때 부를 스크롤 함수. */
internal class FastScrollTarget(
    /** 현재 스크롤 진행률·최대 이동 거리. 구성 중에 읽어 매 프레임 새 값을 쓴다. */
    val metrics: () -> FastScrollMetrics,
    /** 손가락 이동량을 픽셀 스크롤로 즉시 반영한다(멈춤 없이 따라오게). */
    val dispatchScrollPx: (Float) -> Unit,
    /** 지금 사용자가 스크롤(끌기·플링) 중인지. 핸들 표시 여부 판단에 쓴다. */
    val isScrollInProgress: () -> Boolean
)

/** 스크롤 진행률 계산값. */
internal data class FastScrollMetrics(
    /** 목록 전체 항목 수(그리드 머리말 항목 포함). */
    val totalItems: Int,
    /** 지금 화면에 걸쳐 있는 항목 수. */
    val visibleItems: Int,
    /** 전체 스크롤 진행률(0f..1f). */
    val fraction: Float,
    /** 손가락이 트랙 끝에서 끝까지 갈 때 움직일 스크롤 거리(px). */
    val maxScrollPx: Float,
    /** 스크롤할 것이 있는지. false면 핸들을 그리지 않는다. */
    val canScroll: Boolean
) {
    companion object {
        val None = FastScrollMetrics(0, 0, 0f, 0f, false)
    }
}

/** 지금 보이는 항목들로 전체 길이를 가늠해 스크롤 진행률을 구한다. */
internal fun fastScrollMetrics(
    totalItems: Int,
    visibleItems: Int,
    firstVisibleIndex: Int,
    firstVisibleOffsetPx: Int,
    visibleItemSizesPx: List<Int>,
    viewportSizePx: Int
): FastScrollMetrics {
    if (totalItems <= 0 || viewportSizePx <= 0) {
        return FastScrollMetrics(totalItems.coerceAtLeast(0), visibleItems.coerceAtLeast(0), 0f, 0f, false)
    }
    // 항목이 한 화면에 다 들어오면 스크롤할 것이 없으니 핸들을 두지 않는다.
    if (visibleItems >= totalItems) {
        return FastScrollMetrics(totalItems, visibleItems, 0f, 0f, false)
    }
    val itemSizePx = if (visibleItemSizesPx.isEmpty()) {
        1f
    } else {
        visibleItemSizesPx.average().toFloat().coerceAtLeast(1f)
    }
    val maxScrollPx = totalItems * itemSizePx - viewportSizePx
    if (maxScrollPx <= 0f) {
        return FastScrollMetrics(totalItems, visibleItems, 0f, 0f, false)
    }
    // 첫 보이는 항목의 인덱스와 화면에서 밀린 정도(offset은 위로 밀리면 음수)로 스크롤 위치를 구한다.
    val scrolledPx = firstVisibleIndex * itemSizePx - firstVisibleOffsetPx
    val fraction = (scrolledPx / maxScrollPx).coerceIn(0f, 1f)
    return FastScrollMetrics(totalItems, visibleItems, fraction, maxScrollPx, true)
}

/** LazyColumn(리스트) 상태에서 계산값을 읽는다. */
internal fun fastScrollMetricsOf(info: LazyListLayoutInfo): FastScrollMetrics {
    val visible = info.visibleItemsInfo
    val first = visible.firstOrNull()
    return fastScrollMetrics(
        totalItems = info.totalItemsCount,
        visibleItems = visible.size,
        firstVisibleIndex = first?.index ?: 0,
        firstVisibleOffsetPx = first?.offset ?: 0,
        visibleItemSizesPx = visible.map { it.size },
        viewportSizePx = info.viewportEndOffset - info.viewportStartOffset
    )
}

/** LazyVerticalGrid(그리드) 상태에서 계산값을 읽는다. 세로 크기만 쓴다. */
internal fun fastScrollMetricsOf(info: LazyGridLayoutInfo): FastScrollMetrics {
    val visible = info.visibleItemsInfo
    val first = visible.firstOrNull()
    return fastScrollMetrics(
        totalItems = info.totalItemsCount,
        visibleItems = visible.size,
        firstVisibleIndex = first?.index ?: 0,
        firstVisibleOffsetPx = first?.offset?.y ?: 0,
        visibleItemSizesPx = visible.map { it.size.height },
        viewportSizePx = info.viewportEndOffset - info.viewportStartOffset
    )
}

/**
 * 핸들 높이(px). 화면에 보이는 비율만큼만 차지하고, 아무리 길어도 [minThumbPx]보다 작아지지 않는다.
 */
internal fun fastScrollThumbHeightPx(
    trackHeightPx: Float,
    totalItems: Int,
    visibleItems: Int,
    minThumbPx: Float
): Float {
    if (trackHeightPx <= 0f) return 0f
    val minHeight = minThumbPx.coerceIn(0f, trackHeightPx)
    if (totalItems <= 0) return minHeight
    val ratio = (visibleItems.toFloat() / totalItems).coerceIn(0f, 1f)
    return (trackHeightPx * ratio).coerceIn(minHeight, trackHeightPx)
}

/** 핸들 위쪽 위치(px). 진행률 0이면 트랙 맨 위, 1이면 맨 아래다. */
internal fun fastScrollThumbTopPx(fraction: Float, trackHeightPx: Float, thumbHeightPx: Float): Float {
    val travelPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
    return fraction.coerceIn(0f, 1f) * travelPx
}

/** 드래그로 옮긴 뒤의 진행률. 손가락이 움직인 만큼만 오르내린다(상대 이동). */
internal fun fastScrollFractionAfterDrag(startFraction: Float, deltaYPx: Float, travelPx: Float): Float {
    if (travelPx <= 0f) return startFraction.coerceIn(0f, 1f)
    return (startFraction + deltaYPx / travelPx).coerceIn(0f, 1f)
}

/**
 * 손가락 이동량(deltaY)을 실제 목록 스크롤 거리(px)로 바꾼다.
 * 핸들이 트랙 끝에서 끝까지 가면 목록도 처음에서 끝까지 간다는 비율을 쓴다.
 */
internal fun fastScrollScrollStepPx(deltaYPx: Float, travelPx: Float, maxScrollPx: Float): Float {
    if (travelPx <= 0f || maxScrollPx <= 0f) return 0f
    return deltaYPx / travelPx * maxScrollPx
}

/** LazyColumn 상태를 패스트 스크롤바 대상으로 묶는다. */
@Composable
internal fun rememberFastScrollTarget(state: LazyListState): FastScrollTarget =
    remember(state) {
        FastScrollTarget(
            metrics = { fastScrollMetricsOf(state.layoutInfo) },
            dispatchScrollPx = { step -> state.dispatchRawDelta(step) },
            isScrollInProgress = { state.isScrollInProgress }
        )
    }

/** LazyVerticalGrid 상태를 패스트 스크롤바 대상으로 묶는다. */
@Composable
internal fun rememberFastScrollTarget(state: LazyGridState): FastScrollTarget =
    remember(state) {
        FastScrollTarget(
            metrics = { fastScrollMetricsOf(state.layoutInfo) },
            dispatchScrollPx = { step -> state.dispatchRawDelta(step) },
            isScrollInProgress = { state.isScrollInProgress }
        )
    }

/**
 * 목록을 감싸 오른쪽 가장자리에 패스트 스크롤바를 붙인다.
 *
 * [content]는 그대로 화면에 그려지고, 핸들은 그 위에 겹쳐 그린다(핸들은 터치를 가로채지 않는다).
 * 오른쪽 가장자리 32dp 안에서 시작한 터치는 이 오버레이가 Initial 패스에서 먼저 판단해,
 * 그리드의 길게 눌러 범위 선택(`dragRangeSelect`)이나 사진 탭과 부딪히지 않는다.
 * 핸들을 잡지 않은 가장자리 터치는 소비하지 않으므로 평소처럼 사진이 눌린다.
 *
 * @param bottomInset 하단 선택 바가 목록 위에 떠 있을 때 그 높이만큼 핸들 트랙을 줄인다.
 */
@Composable
internal fun FastScrollFrame(
    target: FastScrollTarget,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val metrics = target.metrics()
    val scrolling = target.isScrollInProgress()

    var dragging by remember(target) { mutableStateOf(false) }
    var visible by remember(target) { mutableStateOf(false) }
    // 스크롤로 진행률이 움직일 때마다 1씩 오른다. 멈춤 뒤 사라지는 시간을 재는 기준이 된다.
    var scrollTick by remember(target) { mutableIntStateOf(0) }

    LaunchedEffect(target) {
        snapshotFlow { target.metrics().fraction }
            .drop(1) // 화면에 처음 들어올 때는 핸들을 보여 주지 않는다.
            .collect { scrollTick += 1 }
    }

    LaunchedEffect(scrollTick, scrolling, dragging) {
        if (scrollTick > 0 || scrolling || dragging) visible = true
        if (scrolling || dragging) return@LaunchedEffect
        // 스크롤·드래그가 멈춘 뒤 약 1초 동안 그대로 두었다가 사라진다.
        delay(FAST_SCROLLBAR_HIDE_DELAY_MS)
        visible = false
    }

    val shown = visible && metrics.canScroll
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (shown) FAST_SCROLLBAR_FADE_IN_MS else FAST_SCROLLBAR_FADE_OUT_MS
        ),
        label = "fastScrollbarAlpha"
    )

    // 이 pointerInput은 넘겨받은 modifier보다 바깥(체인 앞)에 두어야 Initial 패스에서
    // 그리드의 제스처보다 먼저 판단한다. 그래야 핸들을 잡은 끌기가 범위 선택과 어긋나지 않는다.
    val gestureModifier = Modifier.pointerInput(target, density, bottomInset) {
        val touchWidthPx = with(density) { FAST_SCROLL_TOUCH_WIDTH_DP.dp.toPx() }
        val marginPx = with(density) { FAST_SCROLL_TOUCH_MARGIN_DP.dp.toPx() }
        val minThumbPx = with(density) { FAST_SCROLL_MIN_THUMB_HEIGHT_DP.dp.toPx() }
        val bottomInsetPx = with(density) { bottomInset.toPx() }

        // 핸들의 위·아래 위치를 현재 목록 상태로 계산한다(그리기와 같은 식을 쓴다).
        fun thumbRange(): Pair<Float, Float>? {
            val m = target.metrics()
            if (!m.canScroll) return null
            val trackHeightPx = (size.height - bottomInsetPx).coerceAtLeast(0f)
            if (trackHeightPx <= 0f) return null
            val thumbHeightPx =
                fastScrollThumbHeightPx(trackHeightPx, m.totalItems, m.visibleItems, minThumbPx)
            val thumbTopPx = fastScrollThumbTopPx(m.fraction, trackHeightPx, thumbHeightPx)
            return thumbTopPx to thumbHeightPx
        }

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // 오른쪽 가장자리 터치 영역 밖이면 아무것도 하지 않고 그리드에 그대로 넘긴다.
            if (size.width - down.position.x > touchWidthPx) return@awaitEachGesture
            // 핸들이 보이지 않을 때는 잡지 않는다(핸들은 스크롤할 때 나타난다).
            if (!visible && alpha <= 0.05f) return@awaitEachGesture
            val (thumbTopPx, thumbHeightPx) = thumbRange() ?: return@awaitEachGesture
            val onThumb = down.position.y >= thumbTopPx - marginPx &&
                    down.position.y <= thumbTopPx + thumbHeightPx + marginPx
            // 핸들이 아닌 가장자리 터치는 소비하지 않는다(사진 탭·스크롤이 그대로 동작).
            if (!onThumb) return@awaitEachGesture

            // 핸들을 잡았다. 손가락 이동량만큼만 진행률을 옮긴다(터치 지점으로 점프하지 않는다).
            dragging = true
            down.consume()
            var lastY = down.position.y
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val released = !change.pressed
                    if (!released) {
                        val deltaY = change.position.y - lastY
                        lastY = change.position.y
                        if (deltaY != 0f) {
                            val m = target.metrics()
                            val trackHeightPx = (size.height - bottomInsetPx).coerceAtLeast(0f)
                            val thumbHeightPx = fastScrollThumbHeightPx(
                                trackHeightPx, m.totalItems, m.visibleItems, minThumbPx
                            )
                            val travelPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
                            val step = fastScrollScrollStepPx(deltaY, travelPx, m.maxScrollPx)
                            if (step != 0f) target.dispatchScrollPx(step)
                        }
                    }
                    change.consume()
                    if (released) break
                }
            } finally {
                dragging = false
            }
        }
    }

    Box(modifier = gestureModifier.then(modifier)) {
        content()
        FastScrollHandle(
            metrics = metrics,
            dragging = dragging,
            bottomInset = bottomInset,
            alphaValue = alpha
        )
    }
}

/**
 * 오른쪽 가장자리에 알약형 핸들 하나만 그린다.
 * 터치는 받지 않는다(핸들 판정은 [FastScrollFrame]의 pointerInput이 한다).
 */
@Composable
private fun BoxScope.FastScrollHandle(
    metrics: FastScrollMetrics,
    dragging: Boolean,
    bottomInset: Dp,
    alphaValue: Float
) {
    if (alphaValue <= 0.001f || !metrics.canScroll) return
    Canvas(
        Modifier
            .align(Alignment.TopEnd)
            .padding(end = FAST_SCROLL_HANDLE_END_DP.dp, bottom = bottomInset)
            .width(FAST_SCROLL_HANDLE_WIDTH_DP.dp)
            .fillMaxHeight()
            .graphicsLayer { alpha = alphaValue }
    ) {
        val minThumbPx = FAST_SCROLL_MIN_THUMB_HEIGHT_DP.dp.toPx()
        val thumbHeightPx = fastScrollThumbHeightPx(
            size.height, metrics.totalItems, metrics.visibleItems, minThumbPx
        )
        val thumbTopPx = fastScrollThumbTopPx(metrics.fraction, size.height, thumbHeightPx)
        val corner = CornerRadius(size.width / 2f, size.width / 2f)
        val fill = if (dragging) Accent else SurfaceWarm.copy(alpha = 0.92f)
        val border = if (dragging) Accent else Accent.copy(alpha = 0.38f)
        drawRoundRect(
            color = fill,
            topLeft = Offset(0f, thumbTopPx),
            size = Size(size.width, thumbHeightPx),
            cornerRadius = corner
        )
        drawRoundRect(
            color = border,
            topLeft = Offset(0f, thumbTopPx),
            size = Size(size.width, thumbHeightPx),
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
