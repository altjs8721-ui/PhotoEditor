package com.photoeditor.app

import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 세로 사진에서 기울기를 살짝 줄였을 때 편집 영역이 납작하게 찌그러지던 버그의 회귀 방지.
 *
 * 실기기 영상(2026-12-05, 9:16 세로 사진): 0.0°에서는 세로로 길던 흰 프레임이 -1.5°로
 * 움직이는 순간 4:3 가로 프레임으로 바뀌어 사진 위아래가 크게 잘려 보였다.
 * 원인은 (1) 기울기 슬라이더가 자르기 메뉴의 기본 비율을 state에 새로 박은 것,
 * (2) 그 기본 비율이 사진이 바뀌어도 이전 사진(가로)의 선택으로 남아 있던 것이다.
 */
class TiltPortraitPreviewTest {

    private val portraitWidth = 3000
    private val portraitHeight = 4000
    private val portraitAspect = portraitWidth.toFloat() / portraitHeight.toFloat()

    // ---------- 1. 기울기는 자르기 비율을 만들지 않는다 ----------

    @Test
    fun draggingTiltNeverInventsACropRatio() {
        val fresh = stateAfterTiltChange(EditState(), -1.5f)
        assertEquals(-1.5f, fresh.tiltDegrees, 0.0001f)
        assertNull(fresh.cropRatio)
        assertNull(fresh.cropRect)
    }

    @Test
    fun draggingTiltKeepsAnAlreadyChosenCrop() {
        val cropped = EditState(cropRatio = "1:1", cropRect = CropRect(0.1f, 0.1f, 0.6f, 0.6f))
        val tilted = stateAfterTiltChange(cropped, 2f)
        assertEquals("1:1", tilted.cropRatio)
        assertEquals(CropRect(0.1f, 0.1f, 0.6f, 0.6f), tilted.cropRect)
    }

    // ---------- 2. 미리보기 프레임 비율 ----------

    @Test
    fun previewFrameKeepsThePhotoAspectUntilACropIsChosen() {
        // 자르기를 고르지 않았으면 기울기만 만져도 원본(세로) 비율 그대로여야 한다.
        assertEquals(portraitAspect, editorPreviewAspect(EditState(), portraitAspect), 0.0001f)
        assertEquals(
            portraitAspect,
            editorPreviewAspect(EditState(tiltDegrees = -1.5f), portraitAspect),
            0.0001f
        )
        // 자유 비율도 박스 모양이 곧 결과 비율이다(1:1로 납작해지지 않는다).
        assertEquals(
            portraitAspect,
            editorPreviewAspect(EditState(cropRatio = "자유"), portraitAspect),
            0.0001f
        )
        // 고정 비율을 골랐을 때만 그 비율.
        assertEquals(4f / 3f, editorPreviewAspect(EditState(cropRatio = "4:3"), portraitAspect), 0.0001f)
        // 자르기 박스가 있으면 이미 잘린 미리보기 사진의 비율.
        assertEquals(
            1.2f,
            editorPreviewAspect(
                EditState(cropRatio = "자유", cropRect = CropRect(0f, 0f, 1f, 1f)),
                1.2f
            ),
            0.0001f
        )
    }

    @Test
    fun portraitFrameAtOneAndAHalfDegreesIsStillTall() {
        // 1080x1600 편집 영역에서 세로 사진(0.75)을 -1.5° 기울인 상태.
        val viewport = Size(1080f, 1600f)
        val frame = editRectFor(viewport, portraitAspect)
        assertEquals(portraitAspect, frame.width / frame.height, 0.001f)
        assertTrue(frame.height > frame.width)   // 세로 프레임이 유지된다.
        // 흔한 실수(가로/세로 뒤바뀜)로 4:3 가로 프레임이 되면 여기서 걸린다.
        assertTrue(frame.height / frame.width > 1.2f)
    }

    // ---------- 3. 기울기 내접 사각형은 살짝만 줄어든다 ----------

    @Test
    fun portraitTiltBaseShrinksOnlySlightlyAtOneAndAHalfDegrees() {
        val degrees = -1.5f
        val (transformedWidth, transformedHeight) = rotatedBitmapBounds(
            portraitWidth, portraitHeight, degrees
        )
        val base = tiltedBaseWindow(
            transformedWidth, transformedHeight,
            portraitWidth, portraitHeight, 0, degrees
        )
        // 원본 비율 그대로.
        assertEquals(portraitAspect, base.width.toFloat() / base.height.toFloat(), 0.01f)
        // 1.5°는 아주 작은 각도다. 세로 사진은 가로 폭이 병목이라 높이가 3% 안팎만 줄어야
        // 정상이고, 절반 가까이 날아가면 안 된다.
        val heightFraction = base.height.toFloat() / portraitHeight
        assertTrue("heightFraction=$heightFraction", heightFraction > 0.95f)
        assertTrue("heightFraction=$heightFraction", heightFraction <= 1f)
        // 기준 사진은 회전된 사진 안에 들어간다.
        assertTrue(base.left >= 0 && base.top >= 0)
        assertTrue(base.left + base.width <= transformedWidth)
        assertTrue(base.top + base.height <= transformedHeight)
    }

    @Test
    fun portraitTiltPreviewCoverScaleIsBarelyAboveOne() {
        for (degrees in listOf(-1.5f, 1.5f, -3f, 3f)) {
            val cover = tiltCoverScale(portraitAspect, degrees)
            assertTrue("$degrees° cover=$cover", cover > 1f)
            assertTrue("$degrees° cover=$cover", cover < 1.08f)
        }
        // 같은 각도에서 가로 사진(4:3)과 세로 사진(3:4)은 서로 대칭이어야 한다.
        assertEquals(
            tiltCoverScale(4f / 3f, -2f),
            tiltCoverScale(3f / 4f, -2f),
            0.0001f
        )
    }

    @Test
    fun previewZoomMatchesTheSavedInscribedAreaForAPortrait() {
        // 기울기 미리보기의 확대 배율이 저장이 남기는 내접 사각형과 같은 기하인지.
        for (degrees in listOf(-1.5f, -6f, 12f)) {
            val baseHeight = tiltBaseHeightNormalized(portraitAspect, degrees)
            val previewHeight = 1.0 / tiltPreviewCoverScale(portraitAspect, portraitAspect, degrees)
            assertEquals("$degrees°", baseHeight, previewHeight, 0.002)
        }
    }

    // ---------- 4. 사진마다 자르기 기본값이 새로 정해진다 ----------

    @Test
    fun cropPresetFollowsEachPhoto() {
        // 세로 사진 → 세로 목록에서 가장 가까운 비율.
        assertEquals("세로" to "3:4", defaultCropPreset(3000, 4000))
        assertEquals("세로" to "9:16", defaultCropPreset(1080, 1920))
        assertEquals("세로" to "4:5", defaultCropPreset(1080, 1350))
        // 가로 사진 → 가로 목록.
        assertEquals("가로" to "4:3", defaultCropPreset(4000, 3000))
        assertEquals("가로" to "16:9", defaultCropPreset(1920, 1080))
        // 정사각형은 1:1.
        assertEquals("가로" to "1:1", defaultCropPreset(2000, 2000))
        // 비어 있는 입력도 뒤집히지 않고 1:1로 떨어진다.
        assertEquals("가로" to "1:1", defaultCropPreset(0, 0))
    }

    // ---------- 도우미 ----------

    private fun rotatedBitmapBounds(width: Int, height: Int, degrees: Float): Pair<Int, Int> {
        val radians = Math.toRadians(degrees.toDouble())
        val cosA = abs(cos(radians))
        val sinA = abs(sin(radians))
        return ceil(width * cosA + height * sinA).toInt() to ceil(width * sinA + height * cosA).toInt()
    }
}
