package com.photoeditor.app

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 자르기 박스: 기준 사진 위의 정규화 좌표 사각형.
 *
 * 기준 사진(기울기를 구운 사진, 없으면 회전·반전만 적용한 사진)의 왼쪽 위가 (0, 0),
 * 오른쪽 아래가 (1, 1)이다. 화면은 이 값을 사진이 실제로 그려진 사각형에 그대로 매핑해
 * 그리므로, 화면에 보이는 박스와 저장이 잘라 내는 픽셀 창이 같은 값에서 나온다.
 *
 * 갤럭시 갤러리 자르기처럼 사진은 고정하고 박스만 손으로 끈다:
 * 박스 안쪽을 끌면 이동, 모서리/변 핸들을 끌면 크기 조절, 비율이 고정되어 있으면
 * 그 비율을 지키며 크기가 바뀐다.
 */
internal data class CropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    val isValid: Boolean
        get() = left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
                right > left && bottom > top

    companion object {
        val FULL = CropRect(0f, 0f, 1f, 1f)
    }
}

/** 자르기 박스에서 잡은 손잡이. INSIDE는 박스 안쪽(이동). */
internal enum class CropHandle {
    TOP_LEFT, TOP, TOP_RIGHT, RIGHT, BOTTOM_RIGHT, BOTTOM, BOTTOM_LEFT, LEFT, INSIDE
}

/** 박스가 사진 대비 가질 수 있는 최소 크기(10%). 48dp 하한은 화면에서 함께 적용한다. */
internal const val CROP_MIN_FRACTION = 0.1f

private fun safeRange(value: Float, lower: Float, upper: Float): Float {
    if (upper <= lower) return lower
    val v = if (value.isFinite()) value else lower
    return v.coerceIn(lower, upper)
}

/**
 * 박스를 사진 안으로 밀어 넣고 최소 크기([minWidth]×[minHeight], 사진 대비 비율)를 보장한다.
 * 최소 크기가 사진보다 클 수는 없으므로 1을 넘지 않게 자른다.
 */
internal fun clampCropRect(
    rect: CropRect,
    minWidth: Float = CROP_MIN_FRACTION,
    minHeight: Float = CROP_MIN_FRACTION
): CropRect {
    val minW = if (minWidth.isFinite()) minWidth.coerceIn(0.01f, 1f) else CROP_MIN_FRACTION
    val minH = if (minHeight.isFinite()) minHeight.coerceIn(0.01f, 1f) else CROP_MIN_FRACTION
    val w = safeRange(rect.width, minW, 1f)
    val h = safeRange(rect.height, minH, 1f)
    val left = safeRange(rect.left, 0f, 1f - w)
    val top = safeRange(rect.top, 0f, 1f - h)
    return CropRect(left, top, left + w, top + h)
}

/**
 * 사진 비율([photoAspect] = 너비/높이) 위에서, 픽셀 비율 [ratio]를 갖는 가장 큰 박스를
 * 중심 ([centerX], [centerY])에 놓는다. 비율 버튼을 처음 눌렀을 때의 기본 박스다.
 */
internal fun cropRectFittedToRatio(
    photoAspect: Float,
    ratio: Float,
    centerX: Float = 0.5f,
    centerY: Float = 0.5f
): CropRect {
    val aspect = if (photoAspect.isFinite() && photoAspect > 0f) photoAspect else 1f
    val safeRatio = if (ratio.isFinite() && ratio > 0f) ratio else 1f
    // 정규화 좌표에서의 너비/높이 비율.
    val s = safeRatio / aspect
    val cx = safeRange(centerX, 0f, 1f)
    val cy = safeRange(centerY, 0f, 1f)
    val maxW = 2f * min(cx, 1f - cx)
    val maxH = 2f * min(cy, 1f - cy)
    var w = min(maxW, maxH * s)
    var h = if (s > 0f) w / s else 0f
    if (!w.isFinite() || w <= 0f || !h.isFinite() || h <= 0f) {
        return CropRect(cx, cy, cx, cy).let { clampCropRect(it) }
    }
    // 가운데에서 시작했는데 사진이 너무 작아 최소 크기에 못 미치면 최소 크기까지 키운다.
    val minW = min(CROP_MIN_FRACTION, maxW)
    val minH = min(CROP_MIN_FRACTION, maxH)
    if (w < minW) {
        w = minW
        h = min(w / s, maxH)
        w = min(w, h * s)
    }
    if (h < minH) {
        h = minH
        w = min(h * s, maxW)
        h = min(h, if (s > 0f) w / s else h)
    }
    return CropRect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
}

/**
 * 비율 버튼을 눌렀을 때: 박스의 중심과 넓이를 유지한 채 새 비율로 모양만 바꾼다.
 * (갑자기 사진 전체 크기로 튀지 않아 사용자가 맞춰 둔 확대 수준이 유지된다.)
 */
internal fun recropRectToRatio(
    rect: CropRect,
    ratio: Float,
    photoAspect: Float,
    minWidth: Float = CROP_MIN_FRACTION,
    minHeight: Float = CROP_MIN_FRACTION
): CropRect {
    val aspect = if (photoAspect.isFinite() && photoAspect > 0f) photoAspect else 1f
    val safeRatio = if (ratio.isFinite() && ratio > 0f) ratio else 1f
    val s = safeRatio / aspect
    val cx = if (rect.centerX.isFinite()) rect.centerX.coerceIn(0f, 1f) else 0.5f
    val cy = if (rect.centerY.isFinite()) rect.centerY.coerceIn(0f, 1f) else 0.5f
    val area = rect.width * rect.height
    if (!area.isFinite() || area <= 0f || s <= 0f) return cropRectFittedToRatio(aspect, safeRatio, cx, cy)
    var h = sqrt(area / s)
    var w = h * s
    val maxW = 2f * min(cx, 1f - cx)
    val maxH = 2f * min(cy, 1f - cy)
    val fit = minOf(1f, maxW / w, maxH / h)
    w *= fit
    h *= fit
    val minW = maxOf(minWidth, minHeight * s)
    if (w < minW) {
        w = min(minW, maxW)
        h = if (s > 0f) w / s else h
        if (h > maxH) {
            h = maxH
            w = h * s
        }
    }
    if (!w.isFinite() || !h.isFinite() || w <= 0f || h <= 0f) {
        return cropRectFittedToRatio(aspect, safeRatio, cx, cy)
    }
    return CropRect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
}

/** 박스 안쪽을 끌었을 때: 크기는 그대로 두고 사진 경계 안에서만 움직인다. */
internal fun moveCropRect(rect: CropRect, dx: Float, dy: Float): CropRect {
    val w = rect.width.coerceIn(0f, 1f)
    val h = rect.height.coerceIn(0f, 1f)
    val left = safeRange(rect.left + dx, 0f, 1f - w)
    val top = safeRange(rect.top + dy, 0f, 1f - h)
    return CropRect(left, top, left + w, top + h)
}

/** 비율이 자유일 때: 잡은 모서리/변만 움직이고 반대쪽은 고정된다. */
internal fun resizeCropRectFree(
    rect: CropRect,
    handle: CropHandle,
    dx: Float,
    dy: Float,
    minWidth: Float = CROP_MIN_FRACTION,
    minHeight: Float = CROP_MIN_FRACTION
): CropRect {
    val minW = minWidth.coerceIn(0.01f, 1f)
    val minH = minHeight.coerceIn(0.01f, 1f)
    var left = rect.left
    var top = rect.top
    var right = rect.right
    var bottom = rect.bottom
    val movesLeft = handle == CropHandle.TOP_LEFT || handle == CropHandle.LEFT || handle == CropHandle.BOTTOM_LEFT
    val movesRight = handle == CropHandle.TOP_RIGHT || handle == CropHandle.RIGHT || handle == CropHandle.BOTTOM_RIGHT
    val movesTop = handle == CropHandle.TOP_LEFT || handle == CropHandle.TOP || handle == CropHandle.TOP_RIGHT
    val movesBottom = handle == CropHandle.BOTTOM_LEFT || handle == CropHandle.BOTTOM || handle == CropHandle.BOTTOM_RIGHT
    if (movesLeft) left = safeRange(left + dx, 0f, right - minW)
    if (movesRight) right = safeRange(right + dx, left + minW, 1f)
    if (movesTop) top = safeRange(top + dy, 0f, bottom - minH)
    if (movesBottom) bottom = safeRange(bottom + dy, top + minH, 1f)
    return CropRect(left, top, right, bottom)
}

/**
 * 비율이 고정된 상태에서 핸들 드래그.
 *
 * - 모서리: 반대쪽 모서리를 고정하고, 가로 이동과 세로 이동 중 더 크게 바뀌는 쪽으로
 *   박스 크기를 정한 뒤 비율에 맞춰 나머지 변을 함께 키우거나 줄인다.
 * - 변: 반대쪽 변을 고정하고, 그 변에 수직인 방향은 박스 중심을 기준으로 양쪽으로 늘린다.
 *
 * 사진 경계를 넘지 않도록 잘라 내되, 비율은 끝까지 유지한다.
 *
 * 고정하려던 반대쪽 변이 사진 끝(0 또는 1)에 먼저 닿아도, 반대쪽에 여유 공간이 남아 있으면
 * 그 변을 안쪽으로 밀어 사진이 허락하는 최대 크기까지 키운다. 예를 들어 오른쪽 아래에 붙은
 * 1:1 박스의 오른쪽 아래 모서리를 끌면, 오른쪽·아래 변은 사진 끝에 머문 채 왼쪽·위 변이
 * 따라 밀려나 박스가 커진다. 줄이는 방향에서는 밀 일이 없으므로 반대쪽 기준점이 그대로 남는다.
 */
internal fun resizeCropRectLocked(
    rect: CropRect,
    handle: CropHandle,
    dx: Float,
    dy: Float,
    ratio: Float,
    photoAspect: Float,
    minWidth: Float = CROP_MIN_FRACTION,
    minHeight: Float = CROP_MIN_FRACTION
): CropRect {
    val aspect = if (photoAspect.isFinite() && photoAspect > 0f) photoAspect else 1f
    val safeRatio = if (ratio.isFinite() && ratio > 0f) ratio else 1f
    val minW = minWidth.coerceIn(0.01f, 1f)
    val minH = minHeight.coerceIn(0.01f, 1f)
    // 정규화 좌표에서 너비 = 높이 * s.
    val s = safeRatio / aspect
    if (s <= 0f || !s.isFinite()) {
        return resizeCropRectFree(rect, handle, dx, dy, minW, minH)
    }
    val minBoxW = maxOf(minW, minH * s)
    // 사진이 허락하는 최대 크기(정규화 좌표). 높이가 h = w/s 이므로 w ≤ 1 이면서 w ≤ s 여야 한다.
    val maxBoxW = min(1f, s)
    // 높이가 w/s 로 정해지므로 소수 오차로 1을 살짝 넘지 않게 한 번 더 자른다.
    fun boxW(value: Float): Float = safeRange(value, min(minBoxW, maxBoxW), maxBoxW)
    // 기준 변을 놓을 자리. 사진 끝을 넘으면 반대쪽 여유 공간까지 밀어 넣는다.
    fun placeLeft(fromRightEdge: Boolean, anchorX: Float, w: Float): Float =
        (if (fromRightEdge) anchorX else anchorX - w).coerceIn(0f, maxOf(0f, 1f - w))
    fun placeTop(fromBottomEdge: Boolean, anchorY: Float, h: Float): Float =
        (if (fromBottomEdge) anchorY else anchorY - h).coerceIn(0f, maxOf(0f, 1f - h))
    when (handle) {
        CropHandle.TOP_LEFT, CropHandle.TOP_RIGHT, CropHandle.BOTTOM_LEFT, CropHandle.BOTTOM_RIGHT -> {
            val movesRight = handle == CropHandle.TOP_RIGHT || handle == CropHandle.BOTTOM_RIGHT
            val movesBottom = handle == CropHandle.BOTTOM_LEFT || handle == CropHandle.BOTTOM_RIGHT
            val anchorX = if (movesRight) rect.left else rect.right
            val anchorY = if (movesBottom) rect.top else rect.bottom
            val dirX = if (movesRight) 1f else -1f
            val dirY = if (movesBottom) 1f else -1f
            val wByX = rect.width + dx * dirX
            val wByY = (rect.height + dy * dirY) * s
            val useX = abs(wByX - rect.width) >= abs(wByY - rect.width)
            val w = boxW(if (useX) wByX else wByY)
            var h = w / s
            if (!h.isFinite() || h <= 0f) h = CROP_MIN_FRACTION
            val left = placeLeft(movesRight, anchorX, min(w, 1f))
            val top = placeTop(movesBottom, anchorY, min(h, 1f))
            return CropRect(left, top, left + w, top + h)
        }
        CropHandle.LEFT, CropHandle.RIGHT -> {
            val movesRight = handle == CropHandle.RIGHT
            val anchorX = if (movesRight) rect.left else rect.right
            val dirX = if (movesRight) 1f else -1f
            val cy = if (rect.centerY.isFinite()) rect.centerY.coerceIn(0f, 1f) else 0.5f
            val w = boxW(rect.width + dx * dirX)
            var h = w / s
            if (!h.isFinite() || h <= 0f) h = CROP_MIN_FRACTION
            val left = placeLeft(movesRight, anchorX, min(w, 1f))
            // 변 핸들은 그 변에 수직인 방향(높이)을 중심 기준으로 늘리므로, 사진 높이를 넘으면
            // 중심도 반대쪽으로 함께 밀린다.
            val top = placeTop(false, cy + h / 2f, min(h, 1f))
            return CropRect(left, top, left + w, top + h)
        }
        CropHandle.TOP, CropHandle.BOTTOM -> {
            val movesBottom = handle == CropHandle.BOTTOM
            val anchorY = if (movesBottom) rect.top else rect.bottom
            val dirY = if (movesBottom) 1f else -1f
            val cx = if (rect.centerX.isFinite()) rect.centerX.coerceIn(0f, 1f) else 0.5f
            val hByDrag = rect.height + dy * dirY
            val w = boxW(hByDrag * s)
            var h = w / s
            if (!h.isFinite() || h <= 0f) h = CROP_MIN_FRACTION
            val top = placeTop(movesBottom, anchorY, min(h, 1f))
            // 변 핸들은 너비를 중심 기준으로 늘리므로, 사진 너비를 넘으면 중심도 함께 밀린다.
            val left = placeLeft(false, cx + w / 2f, min(w, 1f))
            return CropRect(left, top, left + w, top + h)
        }
        CropHandle.INSIDE -> return moveCropRect(rect, dx, dy)
    }
}

/** 핸들에 맞춰 자유/고정 비율 리사이즈를 고른다. [ratio]가 null이면 자유. */
internal fun resizeCropRect(
    rect: CropRect,
    handle: CropHandle,
    dx: Float,
    dy: Float,
    ratio: Float?,
    photoAspect: Float,
    minWidth: Float = CROP_MIN_FRACTION,
    minHeight: Float = CROP_MIN_FRACTION
): CropRect {
    if (handle == CropHandle.INSIDE) return moveCropRect(rect, dx, dy)
    val safeRatio = ratio?.takeIf { it.isFinite() && it > 0f }
        ?: return resizeCropRectFree(rect, handle, dx, dy, minWidth, minHeight)
    return resizeCropRectLocked(rect, handle, dx, dy, safeRatio, photoAspect, minWidth, minHeight)
}

/**
 * 손가락이 닿은 곳이 어느 핸들인지 찾는다.
 *
 * 사진 왼쪽 위([photoLeft], [photoTop])와 크기([photoWidth], [photoHeight])는 화면 픽셀,
 * [touchRadiusPx]는 손가락 판정 반경(28dp 이상)이다. 모서리 → 변 → 안쪽 순으로 본다.
 */
internal fun cropHandleAt(
    x: Float,
    y: Float,
    photoLeft: Float,
    photoTop: Float,
    photoWidth: Float,
    photoHeight: Float,
    rect: CropRect,
    touchRadiusPx: Float
): CropHandle? {
    if (photoWidth <= 0f || photoHeight <= 0f) return null
    val l = photoLeft + rect.left * photoWidth
    val t = photoTop + rect.top * photoHeight
    val r = photoLeft + rect.right * photoWidth
    val b = photoTop + rect.bottom * photoHeight
    val radius = touchRadiusPx.coerceAtLeast(1f)
    val corners = listOf(
        CropHandle.TOP_LEFT to (l to t),
        CropHandle.TOP_RIGHT to (r to t),
        CropHandle.BOTTOM_LEFT to (l to b),
        CropHandle.BOTTOM_RIGHT to (r to b)
    )
    var best: CropHandle? = null
    var bestDistance = Float.MAX_VALUE
    for ((handle, point) in corners) {
        val distance = kotlin.math.hypot(x - point.first, y - point.second)
        if (distance <= radius && distance < bestDistance) {
            best = handle
            bestDistance = distance
        }
    }
    if (best != null) return best
    val withinY = y >= t - radius && y <= b + radius
    val withinX = x >= l - radius && x <= r + radius
    if (withinY) {
        if (abs(x - l) <= radius) return CropHandle.LEFT
        if (abs(x - r) <= radius) return CropHandle.RIGHT
    }
    if (withinX) {
        if (abs(y - t) <= radius) return CropHandle.TOP
        if (abs(y - b) <= radius) return CropHandle.BOTTOM
    }
    return if (x >= l && x <= r && y >= t && y <= b) CropHandle.INSIDE else null
}

/** 저장이 잘라 낼 픽셀 창. 화면의 박스를 같은 정규화 좌표에서 픽셀로 옮긴 값이다. */
internal fun cropWindowForRect(rect: CropRect, imageWidth: Int, imageHeight: Int): CropPixelWindow {
    val w = imageWidth.coerceAtLeast(1)
    val h = imageHeight.coerceAtLeast(1)
    val safe = clampCropRect(rect, 1f / w, 1f / h)
    val left = (safe.left * w).roundToInt().coerceIn(0, w - 1)
    val top = (safe.top * h).roundToInt().coerceIn(0, h - 1)
    val right = (safe.right * w).roundToInt().coerceIn(left + 1, w)
    val bottom = (safe.bottom * h).roundToInt().coerceIn(top + 1, h)
    return CropPixelWindow(left, top, right - left, bottom - top)
}

/**
 * 예전(중앙 고정 프레임 + 사진 이동/확대) 상태를 같은 자리의 박스로 옮긴다.
 *
 * 예전 저장 창은 기준 사진에 먼저 확대(cropContentScale)를 굽고 그 위에서 프레임을 잡았는데,
 * 확대는 전체에 균일하게 곱해지므로 기준 사진 대비 비율은 확대와 무관하다.
 * 그래서 박스는 비율·배율·이동만으로 계산한다.
 */
internal fun cropRectFromLegacyState(state: EditState, ratio: Float, photoAspect: Float): CropRect {
    val aspect = if (photoAspect.isFinite() && photoAspect > 0f) photoAspect else 1f
    val safeRatio = if (ratio.isFinite() && ratio > 0f) ratio else 1f
    val scale = state.cropScale.coerceIn(0.15f, 1f)
    val w = min(1f, safeRatio / aspect) * scale
    val h = min(1f, aspect / safeRatio) * scale
    val cx = 0.5f + state.cropX
    val cy = 0.5f + state.cropY
    val left = safeRange(cx - w / 2f, 0f, 1f - w)
    val top = safeRange(cy - h / 2f, 0f, 1f - h)
    return CropRect(left, top, left + w, top + h)
}

/**
 * 기울기 슬라이더를 움직였을 때의 상태.
 *
 * 기울기는 각도만 바꾸고 자르기 비율/박스를 새로 만들지 않는다. 예전에는 슬라이더가 자르기
 * 메뉴의 기본 비율(selectedCropRatio)을 state에 박아, 세로 사진을 열고 -1.5°만 움직여도
 * 4:3 같은 가로 프레임으로 납작해져 보였다.
 */
internal fun stateAfterTiltChange(state: EditState, degrees: Float): EditState =
    state.copy(tiltDegrees = degrees)

/**
 * 자르기 메뉴의 초기 방향과 비율. 사진의 방향과 가장 가까운 비율을 고른다.
 * 사진이 바뀌면 이 값도 새로 계산해야 이전 사진의 가로 비율이 남지 않는다.
 */
internal fun defaultCropPreset(width: Int, height: Int): Pair<String, String> {
    val orientation = if (width >= height) "가로" else "세로"
    val candidates = if (orientation == "가로") {
        listOf("1:1" to 1f, "4:3" to 4f / 3f, "5:4" to 5f / 4f, "3:2" to 3f / 2f, "5:3" to 5f / 3f, "16:9" to 16f / 9f)
    } else {
        listOf("1:1" to 1f, "3:4" to 3f / 4f, "4:5" to 4f / 5f, "2:3" to 2f / 3f, "3:5" to 3f / 5f, "9:16" to 9f / 16f)
    }
    val actual = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else 1f
    val ratio = candidates.minByOrNull { kotlin.math.abs(kotlin.math.ln(actual / it.second)) }?.first
        ?: (if (orientation == "가로") "4:3" else "3:4")
    return orientation to ratio
}

/**
 * 미리보기의 흰 프레임 비율.
 *
 * - 자르기 박스가 있으면 미리보기 비트맵이 이미 그 박스로 잘려 있으므로 사진 자체의 비율이
 *   결과 비율이다(자유 비율 포함).
 * - 비율이 없거나 자유면 사진 비율 그대로다. 기울기만 만졌을 때는 원본 사진 비율의
 *   기울기 내접 사각형이 곧 편집 영역이다.
 * - 고정 비율이면 그 비율.
 */
internal fun editorPreviewAspect(state: EditState, bitmapAspect: Float): Float {
    if (state.cropRect != null) return bitmapAspect
    return state.cropRatio?.let { cropRatioOrNull(it) } ?: bitmapAspect
}

/**
 * 비율 칩을 눌렀을 때의 편집 상태.
 *
 * - [CROP_RATIO_ORIGINAL]("원본"): 사진 원래 비율 그대로, 박스는 사진 전체.
 * - 자유("자유")이거나 비율이 없으면: 박스는 사진 전체(또는 기존 박스)를 그대로 쓴다.
 * - 고정 비율이면: 기존 박스가 있으면 중심·넓이를 유지한 채 모양만 바꾸고, 없으면 사진에
 *   꽉 차는 기본 박스를 만든다.
 * - 원형이면 1:1 박스를 원형 마스크로 쓴다.
 */
internal fun cropStateForRatio(
    state: EditState,
    ratioLabel: String?,
    cropCircle: Boolean,
    photoAspect: Float
): EditState {
    val label = if (cropCircle) ratioLabel ?: "1:1" else ratioLabel
    val ratio = cropLockRatio(label, photoAspect)
    val current = state.cropRect?.takeIf { it.isValid }?.let { clampCropRect(it) }
    val rect = when {
        label == null || label == CROP_RATIO_ORIGINAL -> CropRect.FULL
        ratio == null -> current ?: CropRect.FULL
        current == null -> cropRectFittedToRatio(photoAspect, ratio)
        else -> recropRectToRatio(current, ratio, photoAspect)
    }
    return state.copy(
        cropRatio = label,
        cropCircle = cropCircle,
        cropRect = clampCropRect(rect),
        cropX = 0f,
        cropY = 0f,
        cropScale = 1f,
        cropContentScale = 1f
    ).withPhotoView(clampPhotoView(clampCropRect(rect), state.photoView))
}

// ---------------------------------------------------------------------------------------------
// 통합 편집 캔버스: 크롭 박스 + 사진 확대(핀치 줌)·이동(두 손가락 드래그)
//
// 사진 좌표계는 기준 사진(기울기를 구운 사진, 없으면 회전·반전만 적용한 사진)의 정규화 좌표다.
// [CropRect]는 이 좌표계의 창이고, 사진 확대·이동은 그 창 아래에서 사진만 움직인다.
// 화면은 이 값들을 그대로 그리므로, 화면에 밝게 보이는 창과 [applyTransforms]가 저장하는
// 픽셀 창이 같은 식에서 나온다.
// ---------------------------------------------------------------------------------------------

/** 사진 확대 최대 배율. */
internal const val PHOTO_MAX_SCALE = 8f

/** 사진 원래 비율을 쓰는 비율 라벨. */
internal const val CROP_RATIO_ORIGINAL = "원본"

/** 자유롭게 조절하는 비율 라벨. */
internal const val CROP_RATIO_FREE = "자유"

/**
 * 비율 라벨에 걸린 고정 비율(픽셀 너비/높이). null이면 자유.
 * "원본"은 사진마다 다르므로 [photoAspect]를 쓴다.
 */
internal fun cropLockRatio(label: String?, photoAspect: Float): Float? = when (label) {
    null, CROP_RATIO_FREE, "자유형" -> null
    CROP_RATIO_ORIGINAL -> if (photoAspect.isFinite() && photoAspect > 0f) photoAspect else 1f
    else -> cropRatioOrNull(label)
}

/** 사진 확대·이동. 값은 기준 사진 좌표계의 정규화 값이다. */
internal data class PhotoView(val scale: Float = 1f, val panX: Float = 0f, val panY: Float = 0f)

internal val EditState.photoView: PhotoView get() = PhotoView(photoScale, photoX, photoY)

internal fun EditState.withPhotoView(view: PhotoView): EditState =
    copy(photoScale = view.scale, photoX = view.panX, photoY = view.panY)

/**
 * 화면에 그릴 크롭 박스. 저장된 박스가 없으면 비율에 맞는 기본 박스(비율도 없으면 사진 전체)를 쓴다.
 * 예전 기록처럼 박스 없이 비율만 있는 상태도 화면에서는 그 비율의 박스로 보여야 한다.
 */
internal fun effectiveCropRect(state: EditState, photoAspect: Float): CropRect {
    state.cropRect?.let { if (it.isValid) return clampCropRect(it) }
    val ratio = cropLockRatio(state.cropRatio, photoAspect) ?: return CropRect.FULL
    return cropFittedOrFull(photoAspect, ratio)
}

private fun cropFittedOrFull(photoAspect: Float, ratio: Float): CropRect {
    val fitted = cropRectFittedToRatio(photoAspect, ratio)
    return if (fitted.isValid) fitted else CropRect.FULL
}

/**
 * 사진 확대·이동을 사진과 박스 안으로 가둔다.
 *
 * 사진은 항상 박스를 빈틈없이 채워야 하므로(빈 여백 금지) 확대 배율은 1 이상이고,
 * 이동은 박스가 사진 밖을 보지 않는 범위에서만 허용한다.
 * 박스 왼쪽 가장자리에 사진의 u가 오려면 pan = left - 0.5 + 0.5*scale 이하여야 하고,
 * 오른쪽 가장자리에는 pan = right - 0.5 - 0.5*scale 이상이어야 한다.
 */
internal fun clampPhotoView(rect: CropRect, view: PhotoView): PhotoView {
    val scale = if (view.scale.isFinite()) view.scale.coerceIn(1f, PHOTO_MAX_SCALE) else 1f
    val safe = clampCropRect(rect)
    val minX = safe.right - 0.5f - 0.5f * scale
    val maxX = safe.left - 0.5f + 0.5f * scale
    val minY = safe.bottom - 0.5f - 0.5f * scale
    val maxY = safe.top - 0.5f + 0.5f * scale
    val panX = if (view.panX.isFinite()) view.panX else 0f
    val panY = if (view.panY.isFinite()) view.panY else 0f
    return PhotoView(scale, safeRange(panX, minX, maxX), safeRange(panY, minY, maxY))
}

/** 두 손가락 드래그: 박스는 그대로 두고 사진을 민다. */
internal fun panPhotoView(rect: CropRect, view: PhotoView, dx: Float, dy: Float): PhotoView =
    clampPhotoView(rect, view.copy(panX = view.panX + dx, panY = view.panY + dy))

/**
 * 핀치 줌: [focalX],[focalY](기준 사진 정규화 좌표) 아래의 사진 지점이 손가락 아래에 그대로 남도록
 * 확대한다. 그래야 확대할 때 사진이 손가락에서 미끄러지지 않는다.
 */
internal fun zoomPhotoView(
    rect: CropRect,
    view: PhotoView,
    targetScale: Float,
    focalX: Float,
    focalY: Float
): PhotoView {
    val current = clampPhotoView(rect, view)
    val from = current.scale
    val to = if (targetScale.isFinite()) targetScale.coerceIn(1f, PHOTO_MAX_SCALE) else from
    if (abs(to - from) < 0.0005f) return current
    val fx = if (focalX.isFinite()) focalX else 0.5f
    val fy = if (focalY.isFinite()) focalY else 0.5f
    val ratio = to / from
    val panX = current.panX + (fx - 0.5f - current.panX) * (1f - ratio)
    val panY = current.panY + (fy - 0.5f - current.panY) * (1f - ratio)
    return clampPhotoView(rect, PhotoView(to, panX, panY))
}

/** 화면(확대 전) 좌표 [d]가 확대·이동한 사진에서 가리키는 기준 사진 좌표. */
internal fun basePointForScreenPoint(d: Float, pan: Float, scale: Float): Float {
    val s = if (scale.isFinite() && scale > 0f) scale else 1f
    return 0.5f + (d - 0.5f - pan) / s
}

/**
 * 사진 확대·이동까지 반영한 뒤, 크롭 박스가 저장에서 남기는 기준 사진 픽셀 창.
 *
 * 화면에 밝게 보이는 박스 안쪽과 [applyTransforms]가 잘라 내는 영역이 같은 값에서 나온다.
 */
internal fun cropWindowForPhotoRect(
    rect: CropRect,
    imageWidth: Int,
    imageHeight: Int,
    view: PhotoView
): CropPixelWindow {
    val w = imageWidth.coerceAtLeast(1)
    val h = imageHeight.coerceAtLeast(1)
    val scale = if (view.scale.isFinite()) view.scale.coerceIn(1f, PHOTO_MAX_SCALE) else 1f
    val safe = clampCropRect(rect)
    val left = basePointForScreenPoint(safe.left, view.panX, scale).coerceIn(0f, 1f)
    val top = basePointForScreenPoint(safe.top, view.panY, scale).coerceIn(0f, 1f)
    val right = basePointForScreenPoint(safe.right, view.panX, scale).coerceIn(0f, 1f)
    val bottom = basePointForScreenPoint(safe.bottom, view.panY, scale).coerceIn(0f, 1f)
    val leftPx = (left * w).roundToInt().coerceIn(0, w - 1)
    val topPx = (top * h).roundToInt().coerceIn(0, h - 1)
    val rightPx = (right * w).roundToInt().coerceIn(leftPx + 1, w)
    val bottomPx = (bottom * h).roundToInt().coerceIn(topPx + 1, h)
    return CropPixelWindow(leftPx, topPx, rightPx - leftPx, bottomPx - topPx)
}

/** 사진을 반시계 90° 돌렸을 때 박스도 함께 돈다(정규화 좌표 x' = y, y' = 1 - x). */
internal fun rotateCropRectCounterClockwise(rect: CropRect): CropRect =
    CropRect(rect.top, 1f - rect.right, rect.bottom, 1f - rect.left)

/** 사진을 좌우 반전했을 때 박스도 함께 뒤집힌다. */
internal fun flipCropRectHorizontally(rect: CropRect): CropRect =
    CropRect(1f - rect.right, rect.top, 1f - rect.left, rect.bottom)

internal fun rotatePhotoViewCounterClockwise(view: PhotoView): PhotoView =
    PhotoView(view.scale, view.panY, -view.panX)

internal fun flipPhotoViewHorizontally(view: PhotoView): PhotoView =
    PhotoView(view.scale, -view.panX, view.panY)

/**
 * 회전 버튼: 사진을 반시계 90° 돌리고 박스·확대·이동도 함께 돌린다.
 * 고정 비율이 걸려 있으면 회전 뒤 사진 비율에서 같은 비율의 모양을 유지한다.
 */
internal fun stateAfterRotate(state: EditState, photoAspect: Float): EditState {
    val aspect = if (photoAspect.isFinite() && photoAspect > 0f) photoAspect else 1f
    val nextAspect = 1f / aspect
    val view = rotatePhotoViewCounterClockwise(
        clampPhotoView(effectiveCropRect(state, aspect), state.photoView)
    )
    val rect = state.cropRect?.takeIf { it.isValid }?.let {
        val rotated = rotateCropRectCounterClockwise(clampCropRect(it))
        val lock = cropLockRatio(state.cropRatio, nextAspect)
        clampCropRect(if (lock != null) recropRectToRatio(rotated, lock, nextAspect) else rotated)
    }
    return state.copy(
        rotation = (state.rotation - 90 + 360) % 360,
        cropRect = rect
    ).withPhotoView(view)
}

/** 반전 버튼: 사진을 좌우 반전하고 박스·이동도 함께 뒤집는다. */
internal fun stateAfterFlip(state: EditState, photoAspect: Float): EditState {
    val aspect = if (photoAspect.isFinite() && photoAspect > 0f) photoAspect else 1f
    val view = flipPhotoViewHorizontally(
        clampPhotoView(effectiveCropRect(state, aspect), state.photoView)
    )
    val rect = state.cropRect?.takeIf { it.isValid }?.let { clampCropRect(flipCropRectHorizontally(it)) }
    return state.copy(flipX = !state.flipX, cropRect = rect).withPhotoView(view)
}

/** 비율을 골랐을 때의 박스 모양이 그 비율을 지키는지(픽셀 비율). 테스트·검증용. */
internal fun cropRectPixelRatio(rect: CropRect, photoAspect: Float): Float {
    val aspect = if (photoAspect.isFinite() && photoAspect > 0f) photoAspect else 1f
    return if (rect.height <= 0f) 0f else (rect.width * aspect) / rect.height
}
