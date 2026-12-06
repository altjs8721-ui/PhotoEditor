package com.photoeditor.app

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 삼성 갤러리 스타일 통합 편집 화면의 기하를 고정한다.
 *
 * 통합 화면은 크롭 박스가 항상 켜져 있고, 사진 자체는 두 손가락 핀치로 확대·이동한다.
 * 여기서는 화면에 밝게 보이는 박스 안쪽(전경)과 [applyTransforms]가 저장하는 픽셀 창이
 * 기울기·확대·이동·핸들 크롭을 모두 포함해 같은 영역을 가리키는지,
 * 그리고 기울기를 돌려도 박스 안에 빈 모서리가 들어오지 않는지를 순수 계산으로 검증한다.
 */
class UnifiedCanvasGeometryTest {

    private val landscapeWidth = 4000
    private val landscapeHeight = 3000
    private val landscapeAspect = landscapeWidth.toFloat() / landscapeHeight

    // ---------- 1. 화면 박스 ↔ 저장 픽셀 창 ----------

    @Test
    fun savedWindowIsThePreimageOfTheVisibleBox() {
        val width = 3000
        val height = 4000
        val rects = listOf(
            CropRect.FULL,
            CropRect(0.1f, 0.15f, 0.75f, 0.9f),
            CropRect(0.42f, 0.05f, 0.58f, 0.35f)
        )
        val views = listOf(
            PhotoView(),
            PhotoView(scale = 2.5f, panX = 0.1f, panY = -0.2f),
            PhotoView(scale = 5f, panX = -0.3f, panY = 0.25f)
        )
        for (rect in rects) {
            for (view in views) {
                // 화면에 그리는 값: 박스 정규화 좌표에 사진 확대·이동을 적용한 결과가
                // 다시 박스 자리로 돌아와야 한다(렌더러가 하는 정방향 변환).
                val safe = clampCropRect(rect)
                val clampedView = clampPhotoView(safe, view)
                val window = cropWindowForPhotoRect(safe, width, height, clampedView)
                val where = "$rect $clampedView"
                assertWindowEdgesMatchTheBox(window, safe, width, height, clampedView, where)
            }
        }
    }

    @Test
    fun zoomingInShrinksTheSavedWindowByTheSameFactor() {
        val rect = CropRect(0.2f, 0.2f, 0.8f, 0.8f)
        val base = cropWindowForPhotoRect(rect, 2000, 2000, PhotoView())
        val zoomed = cropWindowForPhotoRect(rect, 2000, 2000, PhotoView(scale = 2f))
        // 확대 배율이 2배면 같은 박스가 사진의 절반 폭을 담는다(정밀 크롭).
        assertEquals(base.width.toFloat() / 2f, zoomed.width.toFloat(), 1.5f)
        assertEquals(base.height.toFloat() / 2f, zoomed.height.toFloat(), 1.5f)
        // 박스는 가운데에 있으므로 창도 가운데에 남는다.
        assertEquals(1000f, zoomed.left + zoomed.width / 2f, 2f)
    }

    @Test
    fun panningMovesTheSavedWindowTheOtherWay() {
        val rect = CropRect(0.25f, 0.25f, 0.75f, 0.75f)
        val centered = cropWindowForPhotoRect(rect, 2000, 2000, PhotoView(scale = 2f))
        // 사진을 오른쪽으로 5% 밀면 사진이 보여 주는 부분은 왼쪽으로 2.5%(÷배율) 이동한다.
        val panned = cropWindowForPhotoRect(rect, 2000, 2000, PhotoView(scale = 2f, panX = 0.05f))
        assertEquals(centered.left - 0.025f * 2000f, panned.left.toFloat(), 1.5f)
    }

    @Test
    fun fullBoxAtRestSavesTheWholePhoto() {
        val window = cropWindowForPhotoRect(CropRect.FULL, 1234, 567, PhotoView())
        assertEquals(0, window.left)
        assertEquals(0, window.top)
        assertEquals(1234, window.width)
        assertEquals(567, window.height)
    }

    @Test
    fun savedWindowStaysInsideThePhotoForEveryView() {
        val width = 3000
        val height = 4000
        for (rect in listOf(CropRect.FULL, CropRect(0.1f, 0.1f, 0.4f, 0.6f), CropRect(0.6f, 0.5f, 0.99f, 0.99f))) {
            for (scale in listOf(1f, 1.4f, 3f, PHOTO_MAX_SCALE)) {
                for (panX in listOf(-1f, -0.2f, 0f, 0.2f, 1f)) {
                    for (panY in listOf(-1f, 0f, 0.7f)) {
                        val view = clampPhotoView(rect, PhotoView(scale, panX, panY))
                        val window = cropWindowForPhotoRect(rect, width, height, view)
                        val where = "$rect $view"
                        assertTrue(where, window.left >= 0 && window.top >= 0)
                        assertTrue(where, window.left + window.width <= width)
                        assertTrue(where, window.top + window.height <= height)
                        assertTrue(where, window.width >= 1 && window.height >= 1)
                    }
                }
            }
        }
    }

    // ---------- 2. 핀치 줌·이동 클램핑 ----------

    @Test
    fun photoNeverShrinksBelowTheCropBox() {
        val rect = CropRect(0.1f, 0.2f, 0.6f, 0.8f)
        val view = clampPhotoView(rect, PhotoView(scale = 0.2f))
        assertEquals(1f, view.scale, 0.0001f)
    }

    @Test
    fun clampedPanKeepsTheBoxCoveredByThePhoto() {
        val rect = CropRect(0.2f, 0.1f, 0.5f, 0.4f)
        for (scale in listOf(1f, 1.5f, 4f)) {
            for (proposed in listOf(PhotoView(scale, 9f, 9f), PhotoView(scale, -9f, -9f), PhotoView(scale, 0.4f, -0.7f))) {
                val view = clampPhotoView(rect, proposed)
                val where = "$rect $scale $proposed"
                // 박스 네 모서리가 가리키는 사진 좌표가 모두 0..1 안이다.
                for (d in listOf(rect.left, rect.right)) {
                    val u = basePointForScreenPoint(d, view.panX, view.scale)
                    assertTrue(where, u >= -0.0001f && u <= 1.0001f)
                }
                for (d in listOf(rect.top, rect.bottom)) {
                    val v = basePointForScreenPoint(d, view.panY, view.scale)
                    assertTrue(where, v >= -0.0001f && v <= 1.0001f)
                }
            }
        }
    }

    @Test
    fun pinchZoomKeepsThePointUnderTheFinger() {
        val rect = CropRect(0.1f, 0.1f, 0.9f, 0.9f)
        val focalX = 0.35f
        val focalY = 0.62f
        var view = PhotoView()
        val before = basePointForScreenPoint(focalX, view.panX, view.scale)
        val beforeY = basePointForScreenPoint(focalY, view.panY, view.scale)
        view = zoomPhotoView(rect, view, 2f, focalX, focalY)
        assertEquals(2f, view.scale, 0.0001f)
        // 확대 초점 아래의 사진 지점은 그대로 손가락 밑에 남는다(사진이 미끄러지지 않는다).
        assertEquals(before, basePointForScreenPoint(focalX, view.panX, view.scale), 0.0005f)
        assertEquals(beforeY, basePointForScreenPoint(focalY, view.panY, view.scale), 0.0005f)
    }

    @Test
    fun pinchZoomIsCappedAndPanAccumulates() {
        val rect = CropRect(0.2f, 0.2f, 0.8f, 0.8f)
        val zoomedOut = zoomPhotoView(rect, PhotoView(scale = 3f), 1f, 0.5f, 0.5f)
        assertEquals(1f, zoomedOut.scale, 0.0001f)
        val zoomedIn = zoomPhotoView(rect, PhotoView(), 100f, 0.5f, 0.5f)
        assertEquals(PHOTO_MAX_SCALE, zoomedIn.scale, 0.0001f)
        val panned = panPhotoView(rect, PhotoView(scale = 2f), 0.05f, 0.02f)
        assertEquals(0.05f, panned.panX, 0.0001f)
        assertEquals(0.02f, panned.panY, 0.0001f)
    }

    // ---------- 3. 비율 카드 ----------

    @Test
    fun originalRatioRestoresTheWholePhotoFrame() {
        val state = EditState(cropRect = CropRect(0.2f, 0.2f, 0.6f, 0.6f), cropRatio = "1:1")
        val next = cropStateForRatio(state, CROP_RATIO_ORIGINAL, false, landscapeAspect)
        assertEquals(CROP_RATIO_ORIGINAL, next.cropRatio)
        assertEquals(CropRect.FULL, next.cropRect)
        // "원본"은 사진 자체의 비율로 잠긴다.
        assertEquals(landscapeAspect, cropLockRatio(CROP_RATIO_ORIGINAL, landscapeAspect)!!, 0.0001f)
        assertNull(cropLockRatio(CROP_RATIO_FREE, landscapeAspect))
    }

    @Test
    fun originalRatioBoxKeepsThePhotoShapeWhenResized() {
        val rect = CropRect(0.2f, 0.2f, 0.7f, 0.7f)
        val lock = cropLockRatio(CROP_RATIO_ORIGINAL, landscapeAspect)!!
        val resized = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, 0.1f, 0.05f, lock, landscapeAspect)
        assertEquals(landscapeAspect, cropRectPixelRatio(resized, landscapeAspect), 0.002f)
        assertTrue(resized.right <= 1.0001f && resized.bottom <= 1.0001f)
    }

    @Test
    fun pushedLockedResizeStillMatchesTheVisibleBoxToTheSavedWindow() {
        // 한쪽에 치우친 박스를 사진 끝까지 끌어 반대쪽 여유를 쓰는 경우에도
        // 화면에 밝게 보이는 박스와 저장이 잘라 내는 픽셀 창은 같은 영역이다.
        val width = 4000
        val height = 3000
        val rects = listOf(
            CropRect(0f, 0f, 0.3f, 0.4f),
            CropRect(0.6f, 0.6f, 1f, 1f),
            CropRect(0.7f, 0.4f, 1f, 0.8f)
        )
        for (start in rects) {
            val grown = clampCropRect(
                resizeCropRect(start, CropHandle.BOTTOM_RIGHT, 0.4f, 0.4f, 1f, landscapeAspect)
            )
            val safe = clampCropRect(grown)
            val view = clampPhotoView(safe, PhotoView(scale = 1.6f, panX = 0.05f, panY = -0.03f))
            val window = cropWindowForPhotoRect(safe, width, height, view)
            assertWindowEdgesMatchTheBox(window, safe, width, height, view, "$start → $grown")
            assertTrue(window.left >= 0 && window.top >= 0)
            assertTrue(window.left + window.width <= width)
            assertTrue(window.top + window.height <= height)
        }
    }

    @Test
    fun pushedLockedResizeReachesTheWholePhotoAndNoFurther() {
        // 오른쪽 아래로 한참 끌면 사진이 허락하는 최대 1:1 박스(너비 0.75, 높이 1)가 되고,
        // 더 끌어도 사진 밖으로 나가지 않는다.
        var rect = CropRect(0.6f, 0.3f, 0.8f, 0.45f)
        for (dx in listOf(0.1f, 0.2f, 0.5f, 3f)) {
            rect = resizeCropRect(rect, CropHandle.BOTTOM_RIGHT, dx, dx, 1f, landscapeAspect)
            assertEquals(1f, cropRectPixelRatio(rect, landscapeAspect), 0.002f)
            assertTrue(rect.left >= -0.0001f && rect.top >= -0.0001f)
            assertTrue(rect.right <= 1.0001f && rect.bottom <= 1.0001f)
        }
        assertEquals(0.75f, rect.width, 0.0001f)
        assertEquals(1f, rect.height, 0.0001f)
        assertEquals(1f, rect.right, 0.0001f)
        assertEquals(1f, rect.bottom, 0.0001f)
        // 저장 창도 사진 전체 높이와 같은 1:1 정사각형이 된다.
        val window = cropWindowForRect(rect, landscapeWidth, landscapeHeight)
        assertEquals(window.width.toFloat(), window.height.toFloat(), 1f)
        assertEquals(0, window.top)
        assertEquals(landscapeHeight, window.height)
    }

    @Test
    fun circleRatioUsesASquareBoxAndTheCircleMask() {
        val state = EditState(cropRect = CropRect(0.1f, 0.1f, 0.9f, 0.5f))
        val next = cropStateForRatio(state, "1:1", true, landscapeAspect)
        assertTrue(next.cropCircle)
        assertEquals(1f, cropRectPixelRatio(next.cropRect!!, landscapeAspect), 0.002f)
        // 원형은 박스 중심·넓이를 유지한 채 정사각형으로 바뀐다.
        assertEquals(0.5f, next.cropRect!!.centerX, 0.0001f)
        assertEquals(0.3f, next.cropRect!!.centerY, 0.0001f)
    }

    @Test
    fun ratioChipsForEachOrientationStartWithOriginalAndFree() {
        for (orientation in listOf("세로", "가로")) {
            val labels = ratioLabelsFor(orientation)
            assertEquals(CROP_RATIO_ORIGINAL, labels[0])
            assertEquals(RATIO_FREE_LABEL, labels[1])
            assertTrue("$orientation $labels", labels.contains("1:1"))
        }
        // 세로는 세로 비율, 가로는 가로 비율을 담는다.
        assertTrue(ratioLabelsFor("세로").contains("3:4"))
        assertTrue(ratioLabelsFor("세로").contains("9:16"))
        assertFalse(ratioLabelsFor("세로").contains("16:9"))
        assertTrue(ratioLabelsFor("가로").contains("4:3"))
        assertTrue(ratioLabelsFor("가로").contains("16:9"))
        assertFalse(ratioLabelsFor("가로").contains("3:4"))
    }

    @Test
    fun choosingARatioIsExactlyOneUndoStep() {
        val start = EditState()
        var history = listOf(start)
        var index = 0
        val afterRatio = cropStateForRatio(start, "1:1", false, landscapeAspect)
        val step = historyAfterEdit(history, index, afterRatio)!!
        history = step.first
        index = step.second
        assertEquals(2, history.size)
        assertEquals(afterRatio, history[index])
        // 바로 Undo하면 비율을 고르기 전 상태로 돌아간다.
        assertEquals(start, history[index - 1])
    }

    // ---------- 4. 회전·반전과 박스 ----------

    @Test
    fun rotatingThePhotoTakesTheCropBoxWithIt() {
        val state = EditState(cropRect = CropRect(0.1f, 0.2f, 0.5f, 0.8f))
        val rotated = stateAfterRotate(state, landscapeAspect)
        assertEquals(270, rotated.rotation)
        // 반시계 90°: x' = y, y' = 1 - x
        assertEquals(0.2f, rotated.cropRect!!.left, 0.0001f)
        assertEquals(0.5f, rotated.cropRect!!.top, 0.0001f)
        assertEquals(0.8f, rotated.cropRect!!.right, 0.0001f)
        assertEquals(0.9f, rotated.cropRect!!.bottom, 0.0001f)
    }

    @Test
    fun rotatingKeepsALockedRatioAtTheSamePixelShape() {
        val state = EditState(cropRatio = "1:1", cropRect = CropRect(0.2f, 0.2f, 0.6f, 0.8f))
        val rotated = stateAfterRotate(state, landscapeAspect)
        // 90° 돌면 사진 비율도 뒤집히므로, "1:1"은 새 비율에서도 1:1이다.
        assertEquals(1f, cropRectPixelRatio(rotated.cropRect!!, 1f / landscapeAspect), 0.01f)
        assertEquals("1:1", rotated.cropRatio)
    }

    @Test
    fun flippingMirrorsTheBoxAndThePan() {
        val state = EditState(cropRect = CropRect(0.1f, 0.2f, 0.5f, 0.8f), photoScale = 2f, photoX = 0.1f)
        val flipped = stateAfterFlip(state, landscapeAspect)
        assertTrue(flipped.flipX)
        assertEquals(0.5f, flipped.cropRect!!.left, 0.0001f)
        assertEquals(0.9f, flipped.cropRect!!.right, 0.0001f)
        assertEquals(-0.1f, flipped.photoX, 0.0001f)
        assertEquals(2f, flipped.photoScale, 0.0001f)
    }

    // ---------- 5. 기울기: 박스 안에 빈 모서리가 생기지 않는다 ----------

    @Test
    fun tiltKeepsTheCropBoxFullyInsideTheInscribedBase() {
        val sourceWidth = 3000
        val sourceHeight = 4000     // 세로 사진
        val baseAspect = sourceWidth.toFloat() / sourceHeight
        for (degrees in listOf(-1.5f, 2f, -6f, 11f, 25f)) {
            val (tw, th) = rotatedBitmapBounds(sourceWidth, sourceHeight, degrees)
            val base = tiltedBaseWindow(tw, th, sourceWidth, sourceHeight, 0, degrees)
            for (rect in listOf(CropRect.FULL, CropRect(0.1f, 0.2f, 0.7f, 0.9f))) {
                for (scale in listOf(1f, 2.5f)) {
                    val safe = clampCropRect(rect)
                    val view = clampPhotoView(safe, PhotoView(scale))
                    val window = cropWindowForPhotoRect(safe, base.width, base.height, view)
                    val where = "$degrees° $safe x$scale"
                    // 박스 창은 기준 사진(기울기 내접 사각형) 비트맵 안에 그대로 머문다.
                    assertTrue(where, window.left >= 0)
                    assertTrue(where, window.top >= 0)
                    assertTrue(where, window.left + window.width <= base.width)
                    assertTrue(where, window.top + window.height <= base.height)
                    // 기준 사진 자체도 돌린 사진 안에 들어간다.
                    assertTrue(where, base.left >= 0 && base.top >= 0)
                    assertTrue(where, base.left + base.width <= tw && base.top + base.height <= th)
                    // 그 내접 사각형은 돌린 사진 안에 빈 모서리 없이 들어가므로,
                    // 결과적으로 박스 안쪽에는 투명/검은 삼각형이 생기지 않는다.
                    assertTrue(
                        where,
                        rectFitsInside(
                            base.width.toDouble(), base.height.toDouble(), degrees,
                            sourceWidth.toDouble(), sourceHeight.toDouble()
                        )
                    )
                    // 화면이 쓰는 커버 배율과 저장이 남기는 기준 사진이 같은 기하다.
                    assertEquals(
                        where,
                        1f / tiltCoverScale(baseAspect, degrees),
                        base.height.toFloat() / sourceHeight,
                        0.005f
                    )
                }
            }
        }
    }

    @Test
    fun croppingTheTiltedBaseNeverLooksOutsideTheRotatedContent() {
        // 저장 경로를 그대로 따라간다: 회전 → 기준 사진(내접) → 박스 창.
        val sourceWidth = 4000
        val sourceHeight = 3000
        val degrees = 7.5f
        val (tw, th) = rotatedBitmapBounds(sourceWidth, sourceHeight, degrees)
        val base = tiltedBaseWindow(tw, th, sourceWidth, sourceHeight, 0, degrees)
        val rect = CropRect(0.05f, 0.1f, 0.95f, 0.9f)
        val window = cropWindowForPhotoRect(rect, base.width, base.height, clampPhotoView(rect, PhotoView()))
        // 창의 네 모서리를 회전된 사진 좌표로 되돌려도 모두 사진 안이다(빈 곳을 담지 않는다).
        val result = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        for ((index, point) in listOf(
            window.left to window.top,
            window.left + window.width to window.top,
            window.left to window.top + window.height,
            window.left + window.width to window.top + window.height
        ).withIndex()) {
            val x = base.left + point.first
            val y = base.top + point.second
            val cx = x - tw / 2.0
            val cy = y - th / 2.0
            val radians = Math.toRadians(degrees.toDouble())
            val originalX = cos(radians) * cx + sin(radians) * cy + sourceWidth / 2.0
            val originalY = -sin(radians) * cx + cos(radians) * cy + sourceHeight / 2.0
            assertTrue("corner $index", originalX >= -1.0 && originalX <= sourceWidth + 1.0)
            assertTrue("corner $index", originalY >= -1.0 && originalY <= sourceHeight + 1.0)
            result[index] = originalX
        }
        assertTrue(result.isNotEmpty())
    }

    // ---------- 6. 재편집 기록 호환 ----------

    @Test
    fun recipeJsonKeepsThePhotoViewAndCropBox() {
        val state = EditState(
            rotation = 90,
            flipX = true,
            tiltDegrees = -4.5f,
            cropRatio = "3:4",
            cropRect = CropRect(0.12f, 0.2f, 0.88f, 0.7f),
            photoScale = 2.25f,
            photoX = -0.15f,
            photoY = 0.08f
        )
        val decoded = com.photoeditor.app.data.EditRecipeJson.decode(
            com.photoeditor.app.data.EditRecipeJson.encode(state)
        )
        assertEquals(state, decoded)
    }

    @Test
    fun legacyRecipeWithoutPhotoViewStillLoads() {
        // 예전 기록(photoScale/photoX/photoY 없음)은 배율 1·이동 0으로 읽힌다.
        val legacy = """{"rotation":0,"flipX":false,"flipY":false,"tiltDegrees":3.5,"cropRatio":"1:1","cropCircle":false,"cropX":0.0,"cropY":0.0,"cropScale":1.0,"cropContentScale":1.0,"cropRectLeft":0.1,"cropRectTop":0.1,"cropRectRight":0.9,"cropRectBottom":0.9}"""
        val decoded = com.photoeditor.app.data.EditRecipeJson.decode(legacy)!!
        assertEquals(1f, decoded.photoScale, 0.0001f)
        assertEquals(0f, decoded.photoX, 0.0001f)
        assertEquals(0f, decoded.photoY, 0.0001f)
        assertEquals(CropRect(0.1f, 0.1f, 0.9f, 0.9f), decoded.cropRect)
        assertEquals(3.5f, decoded.tiltDegrees, 0.0001f)
    }

    @Test
    fun stateWithOnlyAZoomIsStillAnEdit() {
        assertTrue(EditState(photoScale = 1.5f).changed)
        assertTrue(EditState(photoX = 0.1f).changed)
        assertFalse(EditState().changed)
    }

    // ---------- 도우미 ----------

    /** 렌더러가 하는 정방향 변환: 사진 좌표 → 확대·이동을 거친 화면(박스) 좌표. */
    private fun forwardToBox(u: Float, pan: Float, scale: Float): Float =
        0.5f + (u - 0.5f) * scale + pan

    private fun assertWindowEdgesMatchTheBox(
        window: CropPixelWindow,
        rect: CropRect,
        width: Int,
        height: Int,
        view: PhotoView,
        where: String
    ) {
        val toleranceX = 1f / width + 0.0001f
        val toleranceY = 1f / height + 0.0001f
        assertEquals(where, rect.left, forwardToBox(window.left.toFloat() / width, view.panX, view.scale), toleranceX)
        assertEquals(where, rect.top, forwardToBox(window.top.toFloat() / height, view.panY, view.scale), toleranceY)
        assertEquals(
            where, rect.right,
            forwardToBox((window.left + window.width).toFloat() / width, view.panX, view.scale),
            toleranceX
        )
        assertEquals(
            where, rect.bottom,
            forwardToBox((window.top + window.height).toFloat() / height, view.panY, view.scale),
            toleranceY
        )
    }

    private fun rotatedBitmapBounds(width: Int, height: Int, degrees: Float): Pair<Int, Int> {
        val radians = Math.toRadians(degrees.toDouble())
        val cosA = abs(cos(radians))
        val sinA = abs(sin(radians))
        return ceil(width * cosA + height * sinA).toInt() to ceil(width * sinA + height * cosA).toInt()
    }

    private fun rectFitsInside(
        width: Double,
        height: Double,
        degrees: Float,
        sourceWidth: Double,
        sourceHeight: Double
    ): Boolean {
        val radians = Math.toRadians(degrees.toDouble())
        val cosA = cos(radians)
        val sinA = sin(radians)
        val halfWidth = width / 2.0
        val halfHeight = height / 2.0
        return listOf(
            -halfWidth to -halfHeight,
            halfWidth to -halfHeight,
            -halfWidth to halfHeight,
            halfWidth to halfHeight
        ).all { (x, y) ->
            val originalX = cosA * x + sinA * y
            val originalY = -sinA * x + cosA * y
            abs(originalX) <= sourceWidth / 2.0 + 0.5 && abs(originalY) <= sourceHeight / 2.0 + 0.5
        }
    }
}
