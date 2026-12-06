package com.photoeditor.app

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 갤럭시 갤러리식 자르기 박스(핸들 리사이즈·이동·비율 유지·경계 클램핑·저장 좌표 일치)의
 * 순수 계산을 고정한다.
 *
 * 실제 터치·렌더링은 기기에서 확인하고, 여기서는 화면이 그리는 정규화 박스와
 * [applyTransforms]가 잘라 내는 픽셀 창이 같은 값을 가리키는지까지 계산으로 검증한다.
 */
class CropBoxTest {

    private val photoAspect = 4f / 3f

    // ---------- 1. 자유 비율 리사이즈 ----------

    @Test
    fun freeCornerDragMovesOnlyThatCorner() {
        val rect = CropRect(0.2f, 0.2f, 0.6f, 0.6f)
        val grown = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, 0.15f, 0.1f, null, photoAspect)
        assertEquals(0.2f, grown.left, 0.0001f)
        assertEquals(0.2f, grown.top, 0.0001f)
        assertEquals(0.75f, grown.right, 0.0001f)
        assertEquals(0.7f, grown.bottom, 0.0001f)

        val moved = resizeCropRect(rect, CropHandle.TOP_LEFT, 0.05f, -0.05f, null, photoAspect)
        assertEquals(0.25f, moved.left, 0.0001f)
        assertEquals(0.15f, moved.top, 0.0001f)
        assertEquals(0.6f, moved.right, 0.0001f)
        assertEquals(0.6f, moved.bottom, 0.0001f)

        // 남은 두 모서리도 같은 규칙.
        val topRight = resizeCropRect(rect, CropHandle.TOP_RIGHT, 0.1f, -0.1f, null, photoAspect)
        assertEquals(0.2f, topRight.left, 0.0001f)
        assertEquals(0.1f, topRight.top, 0.0001f)
        assertEquals(0.7f, topRight.right, 0.0001f)
        assertEquals(0.6f, topRight.bottom, 0.0001f)
        val bottomLeft = resizeCropRect(rect, CropHandle.BOTTOM_LEFT, -0.1f, 0.1f, null, photoAspect)
        assertEquals(0.1f, bottomLeft.left, 0.0001f)
        assertEquals(0.7f, bottomLeft.bottom, 0.0001f)
    }

    @Test
    fun freeEdgeDragChangesOneAxisOnly() {
        val rect = CropRect(0.2f, 0.2f, 0.6f, 0.6f)
        val right = resizeCropRect(rect, CropHandle.RIGHT, 0.1f, 0.3f, null, photoAspect)
        assertEquals(0.2f, right.top, 0.0001f)
        assertEquals(0.7f, right.right, 0.0001f)
        val top = resizeCropRect(rect, CropHandle.TOP, 0.3f, -0.1f, null, photoAspect)
        assertEquals(0.2f, top.left, 0.0001f)
        assertEquals(0.1f, top.top, 0.0001f)
    }

    @Test
    fun freeResizeIsClampedToThePhoto() {
        val rect = CropRect(0.2f, 0.2f, 0.6f, 0.6f)
        // 사진 밖으로 마구 끌어도 0..1을 넘지 않는다.
        val dragged = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, 9f, 9f, null, photoAspect)
        assertEquals(1f, dragged.right, 0.0001f)
        assertEquals(1f, dragged.bottom, 0.0001f)
        val draggedOut = resizeCropRect(rect, CropHandle.TOP_LEFT, -9f, -9f, null, photoAspect)
        assertEquals(0f, draggedOut.left, 0.0001f)
        assertEquals(0f, draggedOut.top, 0.0001f)
    }

    @Test
    fun resizeNeverShrinksBelowTheMinimumSize() {
        val rect = CropRect(0.2f, 0.2f, 0.8f, 0.8f)
        val minW = 0.1f
        val minH = 0.1f
        // 안쪽으로 아주 크게 끌어도 최소 크기 아래로 줄지 않는다.
        val collapsed = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, -5f, -5f, null, photoAspect, minW, minH)
        assertTrue(collapsed.isValid)
        assertTrue(collapsed.width >= minW - 0.0001f)
        assertTrue(collapsed.height >= minH - 0.0001f)
        // 화면에서 48dp에 해당하는 더 큰 최소 크기도 지킨다.
        val bigMin = resizeCropRect(rect, CropHandle.TOP_LEFT, 5f, 5f, null, photoAspect, 0.3f, 0.2f)
        assertTrue(bigMin.width >= 0.3f - 0.0001f)
        assertTrue(bigMin.height >= 0.2f - 0.0001f)
    }

    // ---------- 2. 고정 비율 리사이즈 ----------

    @Test
    fun lockedCornerResizeKeepsThePixelRatio() {
        val rect = CropRect(0.2f, 0.2f, 0.6f, 0.6f)
        for ((ratio, label) in listOf(1f to "1:1", 4f / 3f to "4:3", 16f / 9f to "16:9", 9f / 16f to "9:16")) {
            for ((dx, dy) in listOf(0.1f to 0.1f, -0.1f to 0.02f, 0.03f to -0.12f, 0.4f to 0.4f)) {
                val resized = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, dx, dy, ratio, photoAspect)
                val where = "$label dx=$dx dy=$dy"
                assertTrue(where, resized.isValid)
                // 정규화 박스 * 사진 비율 = 픽셀 비율.
                assertEquals(where, ratio, (resized.width * photoAspect) / resized.height, 0.001f)
                // 사진 안에 머문다.
                assertTrue(where, resized.left >= -0.0001f && resized.top >= -0.0001f)
                assertTrue(where, resized.right <= 1.0001f && resized.bottom <= 1.0001f)
            }
        }
    }

    @Test
    fun lockedCornerResizeKeepsTheOppositeCornerUntilItReachesThePhotoEdge() {
        // 반대쪽 모서리가 사진 끝에 닿기 전까지는 예전처럼 그 자리에 고정된다(줄일 때도 그대로).
        val rect = CropRect(0.2f, 0.2f, 0.6f, 0.6f)
        for (ratio in listOf(1f, 4f / 3f, 16f / 9f)) {
            for ((dx, dy) in listOf(0.1f to 0.1f, -0.1f to 0.02f, 0.03f to -0.12f)) {
                val resized = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, dx, dy, ratio, photoAspect)
                val where = "ratio=$ratio dx=$dx dy=$dy"
                assertEquals(where, rect.left, resized.left, 0.0001f)
                assertEquals(where, rect.top, resized.top, 0.0001f)
            }
        }
    }

    @Test
    fun lockedCornerResizePushesTheAnchorToReachTheWholePhoto() {
        // 왼쪽 위에 붙은 1:1 박스(사진 4:3). 왼쪽 위 모서리를 더 끌면 예전에는 위·왼쪽 변이 사진 끝이라
        // 더 커지지 못했지만, 지금은 오른쪽·아래 여유를 써서 사진 최대 크기(너비 0.75, 높이 1)까지 커진다.
        val rect = CropRect(0f, 0f, 0.3f, 0.4f)
        assertEquals(1f, (rect.width * photoAspect) / rect.height, 0.001f)
        val grown = resizeCropRect(rect, CropHandle.TOP_LEFT, -0.5f, 0f, 1f, photoAspect)
        assertEquals(1f, (grown.width * photoAspect) / grown.height, 0.001f)
        assertEquals(0f, grown.left, 0.0001f)
        assertEquals(0f, grown.top, 0.0001f)
        // 왼쪽·위 변은 사진 끝에 머문 채, 오른쪽·아래 변이 밀려나 최대 크기가 된다.
        assertEquals(0.75f, grown.width, 0.0001f)
        assertEquals(0.75f, grown.right, 0.0001f)
        assertEquals(1f, grown.bottom, 0.0001f)
    }

    @Test
    fun lockedCornerResizeStopsAtThePhotoSizeWhenDraggedPastIt() {
        // 사진 범위를 한참 넘게 끌어도 사진 최대 크기에서 멈춘다.
        val rect = CropRect(0.6f, 0.6f, 1f, 1f)
        val grown = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, 5f, 5f, 1f, photoAspect)
        assertEquals(CropRect(0.25f, 0f, 1f, 1f), grown)
        assertTrue(grown.left >= -0.0001f && grown.top >= -0.0001f)
        assertTrue(grown.right <= 1.0001f && grown.bottom <= 1.0001f)
    }

    @Test
    fun lockedEdgeResizeUsesTheSpaceOnTheOppositeSide() {
        // 오른쪽 변에 붙은 1:1 박스의 오른쪽 변을 끌면 왼쪽 여유를 써서 그만큼 커진다.
        val rect = CropRect(0.7f, 0.4f, 1f, 0.8f)
        assertEquals(1f, (rect.width * photoAspect) / rect.height, 0.001f)
        val grown = resizeCropRect(rect, CropHandle.RIGHT, 0.2f, 0f, 1f, photoAspect)
        assertEquals(1f, (grown.width * photoAspect) / grown.height, 0.001f)
        assertEquals(0.5f, grown.width, 0.0001f)   // 예전에는 0.3에서 멈쳤다.
        assertEquals(0.5f, grown.left, 0.0001f)
        assertEquals(1f, grown.right, 0.0001f)
        // 높이는 중심 기준으로 늘어나므로 세로 중심은 그대로다.
        assertEquals(0.6f, grown.centerY, 0.0001f)
    }

    @Test
    fun shrinkingKeepsTheOppositeEdgeFixed() {
        // 사진을 꽉 채운 박스를 줄일 때는 반대쪽 변이 그대로 남는다(밀리지 않는다).
        val rect = CropRect(0.25f, 0f, 1f, 1f)
        val narrower = resizeCropRect(rect, CropHandle.RIGHT, -0.1f, 0f, 1f, photoAspect)
        assertEquals(0.25f, narrower.left, 0.0001f)
        assertEquals(0.9f, narrower.right, 0.0001f)
        assertEquals(1f, (narrower.width * photoAspect) / narrower.height, 0.001f)
        val smaller = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, -0.1f, -0.1f, 1f, photoAspect)
        assertEquals(0.25f, smaller.left, 0.0001f)
        assertEquals(0f, smaller.top, 0.0001f)
        assertEquals(0.65f, smaller.width, 0.0001f)
        assertEquals(1f, (smaller.width * photoAspect) / smaller.height, 0.001f)
    }

    @Test
    fun lockedResizeFromEveryCornerStaysInsideThePhoto() {
        val rect = CropRect(0.3f, 0.3f, 0.7f, 0.7f)
        val handles = listOf(
            CropHandle.TOP_LEFT, CropHandle.TOP_RIGHT, CropHandle.BOTTOM_LEFT, CropHandle.BOTTOM_RIGHT
        )
        for (handle in handles) {
            for (ratio in listOf(1f, 3f / 4f, 4f / 3f, 16f / 9f, 9f / 16f)) {
                val resized = resizeCropRect(rect, handle, 0.9f, -0.9f, ratio, photoAspect)
                val where = "$handle $ratio"
                assertEquals(where, ratio, (resized.width * photoAspect) / resized.height, 0.001f)
                assertTrue(where, resized.left >= -0.0001f && resized.top >= -0.0001f)
                assertTrue(where, resized.right <= 1.0001f && resized.bottom <= 1.0001f)
            }
        }
    }

    @Test
    fun lockedEdgeResizeKeepsTheRatioAndTheOppositeEdge() {
        val rect = CropRect(0.2f, 0.3f, 0.6f, 0.7f)
        // 1:1 (사진 4:3) — 정규화 너비 = 높이 * 0.75
        val right = resizeCropRect(rect, CropHandle.RIGHT, 0.15f, 0.4f, 1f, photoAspect)
        assertEquals(0.2f, right.left, 0.0001f)
        assertEquals(1f, (right.width * photoAspect) / right.height, 0.001f)
        assertTrue(right.right <= 1.0001f)

        val left = resizeCropRect(rect, CropHandle.LEFT, -0.1f, 0f, 1f, photoAspect)
        assertEquals(0.6f, left.right, 0.0001f)
        assertEquals(1f, (left.width * photoAspect) / left.height, 0.001f)

        val bottom = resizeCropRect(rect, CropHandle.BOTTOM, 0f, 0.1f, 16f / 9f, photoAspect)
        assertEquals(0.3f, bottom.top, 0.0001f)
        assertEquals(16f / 9f, (bottom.width * photoAspect) / bottom.height, 0.001f)
        assertTrue(bottom.bottom <= 1.0001f)
    }

    @Test
    fun lockedResizeHonoursTheMinimumSize() {
        val rect = CropRect(0.2f, 0.2f, 0.8f, 0.8f)
        val resized = resizeCropRect(
            rect, CropHandle.BOTTOM_RIGHT, -5f, -5f, 1f, photoAspect, 0.2f, 0.2f
        )
        assertTrue(resized.width >= 0.2f - 0.0001f)
        assertTrue(resized.height >= 0.2f - 0.0001f)
        assertEquals(1f, (resized.width * photoAspect) / resized.height, 0.001f)
    }

    // ---------- 3. 박스 이동 ----------

    @Test
    fun movingTheBoxStopsAtThePhotoEdges() {
        val rect = CropRect(0.2f, 0.3f, 0.7f, 0.6f)
        val moved = moveCropRect(rect, 0.1f, -0.05f)
        assertEquals(0.3f, moved.left, 0.0001f)
        assertEquals(0.25f, moved.top, 0.0001f)
        assertEquals(rect.width, moved.width, 0.0001f)
        assertEquals(rect.height, moved.height, 0.0001f)
        val pinnedRight = moveCropRect(rect, 5f, 5f)
        assertEquals(1f, pinnedRight.right, 0.0001f)
        assertEquals(1f, pinnedRight.bottom, 0.0001f)
        val pinnedLeft = moveCropRect(rect, -5f, -5f)
        assertEquals(0f, pinnedLeft.left, 0.0001f)
        assertEquals(0f, pinnedLeft.top, 0.0001f)
    }

    // ---------- 4. 비율 버튼 ----------

    @Test
    fun changingTheRatioKeepsTheBoxCentreAndArea() {
        val rect = CropRect(0.25f, 0.3f, 0.65f, 0.7f)
        for (ratio in listOf(1f, 4f / 3f, 16f / 9f, 9f / 16f, 3f / 4f)) {
            val resized = recropRectToRatio(rect, ratio, photoAspect)
            val where = "ratio=$ratio"
            assertEquals(where, ratio, (resized.width * photoAspect) / resized.height, 0.001f)
            assertEquals(where, rect.centerX, resized.centerX, 0.0005f)
            assertEquals(where, rect.centerY, resized.centerY, 0.0005f)
            assertTrue(where, resized.left >= -0.0001f && resized.top >= -0.0001f)
            assertTrue(where, resized.right <= 1.0001f && resized.bottom <= 1.0001f)
        }
    }

    @Test
    fun changingTheRatioNearTheEdgeStaysInsideThePhoto() {
        // 오른쪽 아래에 붙어 있는 박스를 가로로 긴 비율로 바꿔도 사진 밖으로 나가지 않는다.
        val rect = CropRect(0.6f, 0.6f, 1f, 1f)
        val wide = recropRectToRatio(rect, 16f / 9f, photoAspect)
        assertTrue(wide.right <= 1.0001f)
        assertTrue(wide.bottom <= 1.0001f)
        assertEquals(16f / 9f, (wide.width * photoAspect) / wide.height, 0.001f)
    }

    @Test
    fun ratioChipStateBuildsABoxAndResetsTheLegacyFrameFields() {
        val state = EditState(cropX = 0.4f, cropY = -0.3f, cropScale = 0.4f, cropContentScale = 2f)
        val next = cropStateForRatio(state, "3:4", false, photoAspect)
        assertEquals("3:4", next.cropRatio)
        assertNotNull(next.cropRect)
        assertEquals(3f / 4f, (next.cropRect!!.width * photoAspect) / next.cropRect!!.height, 0.001f)
        assertEquals(0f, next.cropX, 0f)
        assertEquals(0f, next.cropY, 0f)
        assertEquals(1f, next.cropScale, 0f)
        assertEquals(1f, next.cropContentScale, 0f)
        // 처음 고른 비율은 사진에 꽉 차게 놓인다(중심 0.5).
        assertEquals(0.5f, next.cropRect!!.centerX, 0.0001f)
        assertEquals(0.5f, next.cropRect!!.centerY, 0.0001f)
    }

    @Test
    fun freeRatioKeepsTheExistingBoxAndHasNoLockedAspect() {
        val rect = CropRect(0.1f, 0.2f, 0.7f, 0.5f)
        val state = EditState(cropRatio = "4:3", cropRect = rect)
        val next = cropStateForRatio(state, "자유", false, photoAspect)
        assertEquals("자유", next.cropRatio)
        assertEquals(rect, next.cropRect)
        assertNull(cropRatioOrNull("자유"))
        // 자유 비율에서도 박스 모양은 저장에 그대로 쓰인다.
        assertEquals(false, next.cropCircle)
    }

    // ---------- 5. 화면 박스 == 저장 픽셀 창 ----------

    @Test
    fun savedWindowMatchesTheBoxWithinOnePixel() {
        val baseWidth = 4000
        val baseHeight = 3000
        val rects = listOf(
            CropRect.FULL,
            CropRect(0.1f, 0.2f, 0.7f, 0.55f),
            CropRect(0.333f, 0.111f, 0.999f, 0.888f),
            CropRect(0.5f, 0.5f, 0.5001f + 0.4f, 0.9f)
        )
        for (rect in rects) {
            if (!rect.isValid) continue
            val window = cropWindowForRect(rect, baseWidth, baseHeight)
            val where = rect.toString()
            assertTrue(where, window.left >= 0 && window.top >= 0)
            assertTrue(where, window.left + window.width <= baseWidth)
            assertTrue(where, window.top + window.height <= baseHeight)
            // 정규화 좌표로 되돌렸을 때 1픽셀 이내.
            assertEquals(where, rect.left, window.left.toFloat() / baseWidth, 1f / baseWidth + 0.0001f)
            assertEquals(where, rect.top, window.top.toFloat() / baseHeight, 1f / baseHeight + 0.0001f)
            assertEquals(
                where, rect.right,
                (window.left + window.width).toFloat() / baseWidth, 1f / baseWidth + 0.0001f
            )
            assertEquals(
                where, rect.bottom,
                (window.top + window.height).toFloat() / baseHeight, 1f / baseHeight + 0.0001f
            )
        }
    }

    @Test
    fun savedWindowNeverEscapesTheImage() {
        val window = cropWindowForRect(CropRect(-3f, -3f, 7f, 7f), 640, 480)
        assertEquals(0, window.left)
        assertEquals(0, window.top)
        assertEquals(640, window.width)
        assertEquals(480, window.height)
        // 아주 작은 박스도 최소 1픽셀은 남는다.
        val tiny = cropWindowForRect(CropRect(0.5f, 0.5f, 0.5000001f, 0.5000001f), 640, 480)
        assertTrue(tiny.width >= 1 && tiny.height >= 1)
    }

    @Test
    fun screenBoxAndSavedWindowAgreeForEveryHandleResize() {
        // 손잡이를 끈 결과를 화면 좌표(정규화 박스)와 저장 픽셀 창 양쪽에서 비교한다.
        val baseWidth = 3000
        val baseHeight = 2250
        var rect = CropRect(0.2f, 0.2f, 0.8f, 0.8f)
        val steps = listOf(
            Triple(CropHandle.BOTTOM_RIGHT, 0.1f to 0.1f, null),
            Triple(CropHandle.TOP_LEFT, -0.05f to 0.02f, null),
            Triple(CropHandle.RIGHT, 0.05f to 0f, 1f),
            Triple(CropHandle.BOTTOM, 0.03f to 0f, 16f / 9f),
            Triple(CropHandle.INSIDE, 0.1f to -0.1f, null)
        )
        for ((handle, delta, ratio) in steps) {
            rect = clampCropRect(
                resizeCropRect(rect, handle, delta.first, delta.second, ratio, photoAspect)
            )
            val window = cropWindowForRect(rect, baseWidth, baseHeight)
            assertEquals(rect.left, window.left.toFloat() / baseWidth, 1f / baseWidth + 0.0001f)
            assertEquals(rect.top, window.top.toFloat() / baseHeight, 1f / baseHeight + 0.0001f)
            assertEquals(
                rect.right,
                (window.left + window.width).toFloat() / baseWidth, 1f / baseWidth + 0.0001f
            )
            assertEquals(
                rect.bottom,
                (window.top + window.height).toFloat() / baseHeight, 1f / baseHeight + 0.0001f
            )
        }
    }

    // ---------- 6. 예전 기록과의 호환 ----------

    @Test
    fun legacyFrameStateConvertsToTheSameBox() {
        val baseWidth = 3000
        val baseHeight = 2250
        for (label in listOf("1:1", "3:4", "4:3", "16:9")) {
            val ratio = cropRatioOrNull(label)!!
            for (contentScale in listOf(1f, 1.7f, 3f)) {
                val legacy = EditState(
                    cropRatio = label, cropX = 0.2f, cropY = -0.3f,
                    cropScale = 0.6f, cropContentScale = contentScale
                )
                val rect = cropRectFromLegacyState(legacy, ratio, baseWidth.toFloat() / baseHeight)
                val newWindow = cropWindowForRect(rect, baseWidth, baseHeight)
                // 예전 저장식은 확대를 구운 사진 크기에서 창을 잡는다.
                val bakedWidth = (baseWidth * contentScale).toInt()
                val bakedHeight = (baseHeight * contentScale).toInt()
                val oldWindow = cropWindowInPixels(bakedWidth, bakedHeight, ratio, legacy)
                val oldLeft = oldWindow.left.toFloat() / bakedWidth
                val oldTop = oldWindow.top.toFloat() / bakedHeight
                val oldRight = (oldWindow.left + oldWindow.width).toFloat() / bakedWidth
                val oldBottom = (oldWindow.top + oldWindow.height).toFloat() / bakedHeight
                val where = "$label content=$contentScale"
                assertEquals(where, oldLeft, newWindow.left.toFloat() / baseWidth, 2f / baseWidth)
                assertEquals(where, oldTop, newWindow.top.toFloat() / baseHeight, 2f / baseHeight)
                assertEquals(
                    where, oldRight,
                    (newWindow.left + newWindow.width).toFloat() / baseWidth, 2f / baseWidth
                )
                assertEquals(
                    where, oldBottom,
                    (newWindow.top + newWindow.height).toFloat() / baseHeight, 2f / baseHeight
                )
            }
        }
    }

    // ---------- 7. 기울기 보정 기준 사진 위의 자르기 ----------

    @Test
    fun cropBoxStaysInsideTheTiltCorrectedBase() {
        val sourceWidth = 4000
        val sourceHeight = 3000
        val degrees = 7.5f
        val (transformedWidth, transformedHeight) = rotatedBitmapBounds(
            sourceWidth, sourceHeight, degrees
        )
        val base = tiltedBaseWindow(
            transformedWidth, transformedHeight, sourceWidth, sourceHeight, 0, degrees
        )
        // 기준 사진 위에서 고른 박스는 기준 사진 픽셀 창 안에 들어간다.
        val rect = recropRectToRatio(
            CropRect(0.2f, 0.1f, 0.9f, 0.95f), 1f, base.width.toFloat() / base.height
        )
        val window = cropWindowForRect(rect, base.width, base.height)
        assertTrue(window.left >= 0 && window.top >= 0)
        assertTrue(window.left + window.width <= base.width)
        assertTrue(window.top + window.height <= base.height)
        // 1:1이므로 픽셀 창도 정사각형이다.
        assertEquals(window.width.toFloat(), window.height.toFloat(), 1f)
        // 화면의 정규화 박스 * 사진 비율도 1:1이다.
        assertEquals(
            1f,
            (rect.width * (base.width.toFloat() / base.height)) / rect.height, 0.01f
        )
    }

    // ---------- 8. 손가락 판정 ----------

    @Test
    fun handleHitTestPrefersCornersThenEdgesThenInside() {
        val rect = CropRect(0.25f, 0.25f, 0.75f, 0.75f)
        // 사진이 (100,100)에서 800x600으로 그려진 화면.
        val left = 100f
        val top = 100f
        val width = 800f
        val height = 600f
        val radius = 60f
        fun hit(x: Float, y: Float) = cropHandleAt(x, y, left, top, width, height, rect, radius)
        // 모서리 (300,250), (700,250), (300,550), (700,550)
        assertEquals(CropHandle.TOP_LEFT, hit(305f, 255f))
        assertEquals(CropHandle.TOP_RIGHT, hit(695f, 255f))
        assertEquals(CropHandle.BOTTOM_LEFT, hit(305f, 545f))
        assertEquals(CropHandle.BOTTOM_RIGHT, hit(695f, 545f))
        // 변 중앙
        assertEquals(CropHandle.TOP, hit(500f, 250f))
        assertEquals(CropHandle.BOTTOM, hit(500f, 550f))
        assertEquals(CropHandle.LEFT, hit(300f, 400f))
        assertEquals(CropHandle.RIGHT, hit(700f, 400f))
        // 박스 안쪽
        assertEquals(CropHandle.INSIDE, hit(500f, 400f))
        // 박스도 핸들도 아닌 곳
        assertNull(hit(50f, 50f))
    }

    // ---------- 도우미 ----------

    private fun rotatedBitmapBounds(width: Int, height: Int, degrees: Float): Pair<Int, Int> {
        val radians = Math.toRadians(degrees.toDouble())
        val cosA = abs(cos(radians))
        val sinA = abs(sin(radians))
        return ceil(width * cosA + height * sinA).toInt() to ceil(width * sinA + height * cosA).toInt()
    }
}
