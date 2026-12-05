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
 * 기울기 보정 후 [자르기]로 넘어갔을 때, 화면에 보이는 사진·프레임과 저장 결과가 같은 영역을
 * 가리키는지 확인한다.
 *
 * - 기울기를 0으로 지우고 자르기 기준 사진을 만들면 사진이 0°로 돌아가 보이던 버그의 회귀 방지
 * - 자르기 화면의 프레임 식과 저장 창 식이 같은 영역을 가리키는지
 * - 기울어진 사진에서 저장 크롭(최대 중심 사각형)이 비어 있는 모서리를 남기지 않는지
 *
 * 실제 비트맵 회전·렌더링은 기기에서 확인하고, 여기서는 순수 계산만 검증한다.
 */
class TiltCropConsistencyTest {

    // ---------- 1. 자르기 기준 사진이 기울기를 잃지 않는다 (신고된 버그) ----------

    @Test
    fun cropBaseKeepsTheTiltSoThePhotoDoesNotSnapBackToZero() {
        val state = EditState(
            rotation = 270,
            flipX = true,
            tiltDegrees = -7.5f,
            cropRatio = "3:4",
            cropX = 0.2f,
            cropY = -0.1f,
            cropScale = 0.6f,
            cropContentScale = 1.8f
        )
        val base = cropBaseStateForCrop(state)
        // 이 값이 0으로 덮어써지면 [자르기]로 바꾸는 순간 사진이 원래 각도로 돌아가 보인다.
        assertEquals(-7.5f, base.tiltDegrees, 0.001f)
        assertEquals(270, base.rotation)
        assertTrue(base.flipX)
        // 자르기 비율은 기준 사진에 넣지 않는다. 넣으면 비율을 고를 때마다 사진이 그 비율로 다시 잘린다.
        assertNull(base.cropRatio)
        // 자르기 프레임·이동·확대는 CropEditor가 직접 그리므로 기준 사진에는 넣지 않는다.
        assertFalse(base.cropCircle)
        assertEquals(0f, base.cropX, 0.0001f)
        assertEquals(0f, base.cropY, 0.0001f)
        assertEquals(1f, base.cropScale, 0.0001f)
        assertEquals(1f, base.cropContentScale, 0.0001f)
        assertTrue(base.changed)
    }

    @Test
    fun cropBaseOnlyClearsTheCropFrameParameters() {
        val state = EditState(
            rotation = 90,
            flipY = true,
            tiltDegrees = 6f,
            cropRatio = "16:9",
            cropCircle = true,
            cropX = 0.1f,
            cropY = 0.2f,
            cropScale = 0.7f,
            cropContentScale = 1.3f
        )
        assertEquals(
            state.copy(cropRatio = null, cropCircle = false, cropX = 0f, cropY = 0f, cropScale = 1f, cropContentScale = 1f),
            cropBaseStateForCrop(state)
        )
    }

    @Test
    fun cropBaseWithoutTiltKeepsTheWholePhotoSoItCanStillBePanned() {
        // 기울기가 없으면 저장은 자르기 전 사진 전체에서 프레임만큼 잘라낸다.
        // 기준 사진을 비율로 미리 잘라 버리면 프레임 밖으로 이동해 다른 부분을 고를 수 없다.
        val state = EditState(cropRatio = "1:1", cropX = 0.3f, cropY = 0.1f, cropScale = 0.5f, cropContentScale = 2f)
        val base = cropBaseStateForCrop(state)
        assertNull(base.cropRatio)
        assertEquals(0f, base.cropX, 0.0001f)
        assertEquals(0f, base.cropY, 0.0001f)
        assertEquals(1f, base.cropScale, 0.0001f)
        assertEquals(1f, base.cropContentScale, 0.0001f)
        // 기울기가 없으면 미리 구울 변환이 없어 원본 비트맵을 그대로 쓴다(불필요한 복사 없음).
        assertFalse(base.changed)
    }

    // ---------- 1-1. 비율을 바꿔도 기준 사진은 그대로 (이번 버그의 회귀 방지) ----------

    @Test
    fun changingTheCropRatioKeepsTheBasePhotoFixed() {
        // 기울기 6°를 준 4:3 사진을 90° 돌린 상태에서, 자르기 화면의 비율을 4:3 → 1:1 → 16:9 → 3:4로 바꾼다.
        val sourceWidth = 4000
        val sourceHeight = 3000
        val rotation = 90
        val degrees = 6f
        val (transformedWidth, transformedHeight) = rotatedBitmapBounds(sourceWidth, sourceHeight, rotation + degrees)
        val baseStates = mutableListOf<EditState>()
        val baseWindows = mutableListOf<CropPixelWindow>()
        for (label in listOf("4:3", "1:1", "16:9", "3:4")) {
            // 비율 칩을 누르면 이동·확대는 초기화된다.
            val state = EditState(
                rotation = rotation, tiltDegrees = degrees, cropRatio = label,
                cropCircle = label == "1:1", cropX = 0f, cropY = 0f, cropScale = 1f, cropContentScale = 1f
            )
            val baseState = cropBaseStateForCrop(state)
            // 기준 사진 상태에 자르기 비율이 남으면 applyTransforms가 비율마다 다른 사진을 만든다.
            assertNull(baseState.cropRatio)
            baseStates += baseState
            baseWindows += tiltedBaseWindow(
                transformedWidth, transformedHeight, sourceWidth, sourceHeight,
                baseState.rotation, baseState.tiltDegrees, baseState.cropContentScale
            )
        }
        // 1) 상태가 완전히 같다 → 저장이 만드는 기준 사진도 같다(크기·가로세로 불변).
        baseStates.forEach { assertEquals(baseStates[0], it) }
        // 2) 기준 사진 창도 같다.
        baseWindows.forEach { assertEquals(baseWindows[0], it) }
        // 3) 기준 사진은 원본 비율(90° 회전 반영)을 유지한다. 4:3 사진을 90° 돌렸으니 3:4.
        val base = baseWindows[0]
        assertEquals(3f / 4f, base.width.toFloat() / base.height.toFloat(), 0.01f)
        // 4) 기울기 내접 사각형이므로 투명 모서리 없이 회전된 사진 안에 들어간다.
        assertTrue(base.left >= 0 && base.top >= 0)
        assertTrue(base.left + base.width <= transformedWidth && base.top + base.height <= transformedHeight)
    }

    @Test
    fun tiltedBaseWindowIsTheLargestInscribedRectangleOfTheOriginalAspect() {
        for ((width, height) in listOf(4000 to 3000, 3000 to 4000, 4000 to 4000)) {
            for (rotation in listOf(0, 90, 180, 270)) {
                for (degrees in listOf(2.5f, -6f, 11f, 25f)) {
                    val (tw, th) = rotatedBitmapBounds(width, height, rotation + degrees)
                    val window = tiltedBaseWindow(tw, th, width, height, rotation, degrees)
                    val aspect = baseAspectOf(width, height, rotation)
                    val where = "${width}x$height rot=$rotation $degrees°"
                    // 원본 비율(회전 반영)을 유지한다.
                    assertEquals(where, aspect, window.width.toFloat() / window.height.toFloat(), 0.01f)
                    // 가운데 정렬.
                    assertTrue(where, abs((window.left + window.width / 2f) - tw / 2f) <= 1.5f)
                    assertTrue(where, abs((window.top + window.height / 2f) - th / 2f) <= 1.5f)
                    // 사진 안에 들어가고, 2% 키우면 더는 들어가지 않는다(최대).
                    val contentWidth = if (rotation % 180 == 0) width.toFloat() else height.toFloat()
                    val contentHeight = if (rotation % 180 == 0) height.toFloat() else width.toFloat()
                    assertTrue(
                        where,
                        rectFitsInside(window.width * 0.99, window.height * 0.99, degrees, contentWidth, contentHeight)
                    )
                    assertFalse(
                        where,
                        rectFitsInside(window.width * 1.02, window.height * 1.02, degrees, contentWidth, contentHeight)
                    )
                }
            }
        }
    }

    @Test
    fun everyRatioCropsTheFixedBaseTheSameWayTheScreenShowsIt() {
        // 기울기가 있는 사진의 기준 사진을 고정해 두고, 비율만 바꿔도 CropEditor 화면 프레임과 저장 영역이 일치하는지.
        val sourceWidth = 4000
        val sourceHeight = 3000
        val degrees = 6f
        val (tw, th) = rotatedBitmapBounds(sourceWidth, sourceHeight, degrees)
        val base = tiltedBaseWindow(tw, th, sourceWidth, sourceHeight, 0, degrees)
        val viewportWidth = 1080
        val viewportHeight = 1600
        for (label in listOf("1:1", "4:3", "3:4", "16:9", "9:16")) {
            val ratio = cropRatioValue(label)
            for (scale in listOf(1f, 0.6f, 0.3f)) {
                for (contentScale in listOf(1f, 2.2f)) {
                    val (cropX, cropY) = clampCropPan(
                        base.width, base.height, viewportWidth, viewportHeight,
                        ratio, scale, contentScale, 0.4f, -0.3f
                    )
                    val state = EditState(
                        cropRatio = label, cropX = cropX, cropY = cropY,
                        cropScale = scale, cropContentScale = contentScale
                    )
                    val screen = screenCropWindow(state, ratio, base.width, base.height, viewportWidth, viewportHeight)
                    val saved = savedCropWindow(state, ratio, base.width, base.height)
                    val where = "$label scale=$scale content=$contentScale"
                    assertEquals(where, screen[0], saved[0], 0.004f)
                    assertEquals(where, screen[1], saved[1], 0.004f)
                    assertEquals(where, screen[2], saved[2], 0.004f)
                    assertEquals(where, screen[3], saved[3], 0.004f)
                }
            }
        }
    }

    // ---------- 2. 화면 프레임 == 저장 창 ----------

    @Test
    fun cropFrameTheUserSeesCoincidesWithTheSavedWindow() {
        val viewportWidth = 1080
        val viewportHeight = 1600
        for (label in listOf("1:1", "3:4", "4:3", "16:9", "9:16")) {
            val ratio = cropRatioValue(label)
            // 기준 사진은 비율과 무관하게 고정된다(기울기를 구운 사진에서 원본 비율의 최대 내접 사각형).
            val baseWidth = 4000
            val baseHeight = 3000
            for (scale in listOf(1f, 0.7f, 0.35f)) {
                for (contentScale in listOf(1f, 1.8f, 3.2f)) {
                    for ((proposedX, proposedY) in listOf(0f to 0f, 0.25f to -0.2f, -0.9f to 0.9f)) {
                        val (cropX, cropY) = clampCropPan(
                            baseWidth, baseHeight, viewportWidth, viewportHeight,
                            ratio, scale, contentScale, proposedX, proposedY
                        )
                        val state = EditState(
                            cropRatio = label, cropX = cropX, cropY = cropY,
                            cropScale = scale, cropContentScale = contentScale
                        )
                        val screen = screenCropWindow(state, ratio, baseWidth, baseHeight, viewportWidth, viewportHeight)
                        val saved = savedCropWindow(state, ratio, baseWidth, baseHeight)
                        val where = "$label scale=$scale content=$contentScale pan=($cropX,$cropY)"
                        assertEquals(where, screen[0], saved[0], 0.004f)
                        assertEquals(where, screen[1], saved[1], 0.004f)
                        assertEquals(where, screen[2], saved[2], 0.004f)
                        assertEquals(where, screen[3], saved[3], 0.004f)
                    }
                }
            }
        }
    }

    @Test
    fun cropWindowNeverReachesOutsideTheBaseImage() {
        val viewportWidth = 1080
        val viewportHeight = 1600
        for (label in listOf("1:1", "3:4", "16:9")) {
            val ratio = cropRatioValue(label)
            val baseWidth = 3000
            val baseHeight = 2250
            for (scale in listOf(1f, 0.6f, 0.25f)) {
                // 사용자가 프레임을 사진 밖으로 마구 끌어도 저장 창은 사진 안에 머물러야 한다.
                val (cropX, cropY) = clampCropPan(
                    baseWidth, baseHeight, viewportWidth, viewportHeight,
                    ratio, scale, 1.4f, 99f, -99f
                )
                val state = EditState(
                    cropRatio = label, cropX = cropX, cropY = cropY,
                    cropScale = scale, cropContentScale = 1.4f
                )
                val window = cropWindowInPixels(baseWidth, baseHeight, ratio, state)
                assertTrue("$label scale=$scale", window.left >= 0 && window.top >= 0)
                assertTrue(
                    "$label scale=$scale",
                    window.left + window.width <= baseWidth && window.top + window.height <= baseHeight
                )
                assertTrue("$label scale=$scale", window.width > 0 && window.height > 0)
                val (frameWidth, frameHeight) = cropFrameSize(baseWidth.toFloat(), baseHeight.toFloat(), ratio, scale)
                assertTrue("$label scale=$scale", window.width <= frameWidth + 1f && window.height <= frameHeight + 1f)
            }
        }
    }

    @Test
    fun tiltCorrectedCropAtFullFrameSavesTheWholeBaseImage() {
        // 기울기를 맞춘 뒤 자르기 배율 1(프레임이 사진을 꽉 채움)이면, 화면에 보이는 것이 그대로 저장된다.
        for (label in listOf("1:1", "3:4", "16:9")) {
            val ratio = cropRatioValue(label)
            val baseWidth = 3600
            val baseHeight = (baseWidth / ratio).toInt()
            val window = cropWindowInPixels(baseWidth, baseHeight, ratio, EditState(cropRatio = label))
            assertEquals(baseWidth, window.left + window.width)
            assertEquals(baseHeight, window.top + window.height)
            assertEquals(0, window.left)
            assertEquals(0, window.top)
        }
    }

    // ---------- 3. 기울기 저장 크롭(최대 중심 사각형)의 기하 ----------

    @Test
    fun inscribedCropIsTheLargestRectangleWithoutEmptyCorners() {
        val cases = listOf(
            Triple("1:1", 4000f, 3000f),
            Triple("3:4", 4000f, 3000f),
            Triple("16:9", 3000f, 4000f),
            Triple("9:16", 4000f, 3000f),
            Triple("1:1", 3000f, 3000f)
        )
        for ((label, width, height) in cases) {
            val ratio = cropRatioValue(label)
            for (degrees in listOf(0f, 2.5f, -6f, 11f, 25f, -38f)) {
                val maxHeight = minOf(height.toDouble(), width.toDouble() / ratio)
                val inscribed = inscribedTiltCropHeight(ratio, degrees, width.toDouble(), height.toDouble(), maxHeight)
                val where = "$label ${width}x$height ${degrees}°"
                // 비율은 유지된다.
                assertTrue(where, inscribed > 0.0)
                // 회전시킨 뒤에도 사진 사각형 안에 들어간다(투명 모서리 없음).
                assertTrue(where, rectFitsInside(inscribed * ratio, inscribed, degrees, width, height))
                // 최대 사각형이다: 2% 키우면 더는 들어가지 않는다.
                assertFalse(where, rectFitsInside(inscribed * ratio * 1.02, inscribed * 1.02, degrees, width, height))
                // 배율만큼(자르기 확대) 사진이 커지면 크롭도 같은 배율로 커져 저장 배율이 화면과 같아진다.
                val zoomed = inscribedTiltCropHeight(
                    ratio, degrees, width * 2.0, height * 2.0, maxHeight * 2.0
                )
                assertEquals(where, inscribed * 2.0, zoomed, 1.0)
            }
        }
    }

    @Test
    fun inscribedCropMatchesTheCoverScaleThePreviewUses() {
        // 사진 비율 == 자르기 비율이면, 저장 크롭 크기는 미리보기 확대 배율(tiltCoverScale)의 역수다.
        for (label in listOf("1:1", "3:4", "4:3", "16:9", "9:16")) {
            val ratio = cropRatioValue(label)
            val width = 4000.0
            val height = width / ratio
            for (degrees in listOf(4f, -9f, 17f, -31f)) {
                val inscribed = inscribedTiltCropHeight(ratio, degrees, width, height, height)
                assertEquals(
                    "$label $degrees°",
                    tiltCoverScale(ratio, degrees).toDouble(),
                    height / inscribed,
                    0.002
                )
            }
        }
    }

    @Test
    fun inscribedCropAtZeroDegreesIsJustTheRatioCrop() {
        assertEquals(3000.0, inscribedTiltCropHeight(1f, 0f, 4000.0, 3000.0, 3000.0), 1.0)
        assertEquals(3000.0, inscribedTiltCropHeight(4f / 3f, 0f, 4000.0, 3000.0, 3000.0), 1.0)
        assertEquals(2250.0, inscribedTiltCropHeight(16f / 9f, 0f, 4000.0, 3000.0, 2250.0), 1.0)
    }

    @Test
    fun tiltPreviewZoomShowsTheSameAreaTheSaveKeeps() {
        // 기울기 도구 화면과 저장이 같은 구도를 보여줘야 [자르기]로 넘어갈 때 사진이 튀지 않는다.
        // 저장은 (1) 원본 비율의 기울기 내접 사각형(기준 사진) → (2) 그 위의 비율 프레임 순서로 남긴다.
        val cases = listOf(
            4f / 3f to "3:4",
            4f / 3f to "1:1",
            3f / 2f to "16:9",
            3f / 4f to "4:3",
            1f to "9:16"
        )
        for ((sourceAspect, label) in cases) {
            val frameAspect = cropRatioValue(label)
            for (degrees in listOf(5f, -12f, 22f)) {
                // 사진 높이를 1로 둔 정규화 좌표.
                // 저장이 먼저 남기는 기준 사진(원본 비율의 내접 사각형)의 높이와,
                // 그 기준 사진 위에서 비율 프레임이 차지하는 높이.
                val baseHeight = tiltBaseHeightNormalized(sourceAspect, degrees)
                val savedHeight = minOf(baseHeight, baseHeight * sourceAspect.toDouble() / frameAspect.toDouble())
                // 미리보기 사진(비율 크롭)의 높이를 배율로 나눈 값 = 화면이 프레임 안에 보여주는 높이
                val ratioCropHeight = minOf(1.0, sourceAspect.toDouble() / frameAspect.toDouble())
                val previewHeight = ratioCropHeight / tiltPreviewCoverScale(sourceAspect, frameAspect, degrees)
                assertEquals("$label $degrees°", savedHeight, previewHeight, 0.005)
            }
        }
    }

    @Test
    fun tiltPreviewZoomNeverZoomsOutComparedToTheSave() {
        // 저장은 기준 사진보다 큰 영역을 담지 않는다. 화면 배율이 1 미만이면 사진이 저장보다 더 넓게 보인다.
        for (sourceAspect in listOf(1f, 4f / 3f, 3f / 4f, 16f / 9f, 9f / 16f)) {
            for (label in listOf("1:1", "4:3", "3:4", "16:9", "9:16")) {
                for (degrees in listOf(0.5f, 6f, -18f, 31f)) {
                    assertTrue(
                        "$sourceAspect $label $degrees°",
                        tiltPreviewCoverScale(sourceAspect, cropRatioValue(label), degrees) >= 1f
                    )
                }
            }
        }
    }

    @Test
    fun tiltPreviewZoomFallsBackToTheSimpleCoverScaleWhenAspectsAgree() {
        for (aspect in listOf(1f, 4f / 3f, 3f / 4f, 16f / 9f)) {
            for (degrees in listOf(3f, -9f, 20f)) {
                assertEquals(
                    "aspect=$aspect $degrees°",
                    tiltCoverScale(aspect, degrees),
                    tiltPreviewCoverScale(aspect, aspect, degrees),
                    0.0001f
                )
            }
        }
        // 기울기 0도는 확대하지 않는다.
        assertEquals(1f, tiltPreviewCoverScale(4f / 3f, 1f, 0f), 0.0001f)
    }

    // ---------- 4. 도구를 오가도 기울기·자르기 값이 서로를 지우지 않는다 ----------

    @Test
    fun tiltSurvivesCropTiltCropRoundTrip() {
        var state = EditState()
        // [기울기]에서 각도 조정 (슬라이더는 비율이 비어 있으면 기본 비율을 채운다)
        state = state.copy(tiltDegrees = 12f, cropRatio = "3:4")
        assertEquals(12f, cropBaseStateForCrop(state).tiltDegrees, 0.001f)
        // [자르기]에서 배율·이동 조정
        state = state.copy(cropScale = 0.6f, cropX = 0.15f, cropY = -0.05f)
        assertEquals(12f, cropBaseStateForCrop(state).tiltDegrees, 0.001f)
        // [기울기]로 돌아가 각도만 바꾼 뒤 다시 [자르기]
        state = state.copy(tiltDegrees = -3.5f)
        val base = cropBaseStateForCrop(state)
        assertEquals(-3.5f, base.tiltDegrees, 0.001f)
        assertNull(base.cropRatio)
        assertEquals(1f, base.cropScale, 0.0001f)
        assertEquals(0f, base.cropX, 0.0001f)
        // 기울기 초기화 버튼을 눌렀을 때만 0°가 되고, 그때는 사진 전체가 자르기 기준이 된다.
        val reset = state.copy(tiltDegrees = 0f)
        assertNull(cropBaseStateForCrop(reset).cropRatio)
    }

    // ---------- 도우미: 화면과 저장의 자르기 창을 정규화 좌표로 계산 ----------

    /** CropEditor가 그리는 창: [너비 비율, 높이 비율, 중심 x, 중심 y] (기준 사진 대비). */
    private fun screenCropWindow(
        state: EditState,
        ratio: Float,
        baseWidth: Int,
        baseHeight: Int,
        viewportWidth: Int,
        viewportHeight: Int
    ): FloatArray {
        val fit = minOf(
            viewportWidth.toFloat() / baseWidth,
            viewportHeight.toFloat() / baseHeight
        )
        val displayedWidth = baseWidth * fit * state.cropContentScale
        val displayedHeight = baseHeight * fit * state.cropContentScale
        val (frameWidth, frameHeight) = cropFrameSize(displayedWidth, displayedHeight, ratio, state.cropScale)
        return floatArrayOf(
            frameWidth / displayedWidth,
            frameHeight / displayedHeight,
            0.5f + state.cropX,
            0.5f + state.cropY
        )
    }

    /** applyTransforms가 잘라 내는 창: [너비 비율, 높이 비율, 중심 x, 중심 y] (기준 사진 대비). */
    private fun savedCropWindow(
        state: EditState,
        ratio: Float,
        baseWidth: Int,
        baseHeight: Int
    ): FloatArray {
        // applyTransforms는 자르기 확대를 매트릭스로 사진에 먼저 굽고 그 위에서 창을 잡는다.
        val bakedWidth = (baseWidth * state.cropContentScale).toInt()
        val bakedHeight = (baseHeight * state.cropContentScale).toInt()
        val window = cropWindowInPixels(bakedWidth, bakedHeight, ratio, state)
        return floatArrayOf(
            window.width / bakedWidth.toFloat(),
            window.height / bakedHeight.toFloat(),
            (window.left + window.width / 2f) / bakedWidth,
            (window.top + window.height / 2f) / bakedHeight
        )
    }

    /** 매트릭스로 회전([degrees])한 비트맵의 크기(안드로이드 createBitmap과 같이 올림). */
    private fun rotatedBitmapBounds(width: Int, height: Int, degrees: Float): Pair<Int, Int> {
        val radians = Math.toRadians(degrees.toDouble())
        val cosA = abs(cos(radians))
        val sinA = abs(sin(radians))
        return ceil(width * cosA + height * sinA).toInt() to ceil(width * sinA + height * cosA).toInt()
    }

    /** 너비×높이 사각형을 degrees만큼 돌렸을 때 사진 사각형 안에 완전히 들어가는가. */
    private fun rectFitsInside(width: Double, height: Double, degrees: Float, sourceWidth: Float, sourceHeight: Float): Boolean {
        val radians = Math.toRadians(degrees.toDouble())
        val cosA = cos(radians)
        val sinA = sin(radians)
        val halfWidth = width / 2.0
        val halfHeight = height / 2.0
        val corners = listOf(
            -halfWidth to -halfHeight,
            halfWidth to -halfHeight,
            -halfWidth to halfHeight,
            halfWidth to halfHeight
        )
        return corners.all { (x, y) ->
            val originalX = cosA * x + sinA * y
            val originalY = -sinA * x + cosA * y
            abs(originalX) <= sourceWidth / 2.0 && abs(originalY) <= sourceHeight / 2.0
        }
    }
}
