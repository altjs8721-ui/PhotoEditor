package com.photoeditor.app

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 기울기 도구의 Undo 히스토리 기록과, 기울기 미리보기의 사각형 편집 영역·커버 배율 계산을 확인한다.
 * (실제 터치 이벤트/렌더링은 기기에서 확인하고, 여기서는 순수 계산만 검증한다.)
 */
class TiltEditorTest {

    // ---------- 수정 2: 한 번의 터치/드래그 = Undo 한 단계 ----------

    @Test
    fun oneTouchGestureRecordsExactlyOneUndoStep() {
        val start = EditState()
        // 터치가 같은 프레임에서 값을 바꿔 history[0]을 덮어쓴 상태
        val finish = start.copy(tiltDegrees = 3.5f, cropRatio = "3:4")
        val committed = historyAfterGesture(listOf(finish), 0, start, finish)!!
        val history = committed.first
        val index = committed.second

        assertEquals(2, history.size)
        assertEquals(1, index)
        // Undo 한 번 = 제스처 직전 상태(이전 상태가 살아 있어야 한다)
        assertEquals(start, history[index - 1])
        // Redo 한 번 = 마지막 값
        assertEquals(finish, history[index])
    }

    @Test
    fun dragWithManyIntermediateValuesIsStillOneUndoStep() {
        val start = EditState()
        var history = listOf(start)
        var index = 0
        // 드래그 중에는 인덱스를 늘리지 않고 현재 항목만 덮어쓴다.
        for (degrees in listOf(1f, 2.5f, 4f, 6.2f)) {
            history = history.toMutableList().also { it[index] = start.copy(tiltDegrees = degrees, cropRatio = "3:4") }
        }
        val finish = history[index]
        val committed = historyAfterGesture(history, index, start, finish)!!
        history = committed.first
        index = committed.second

        assertEquals(2, history.size)
        assertEquals(0f, history[index - 1].tiltDegrees, 0.001f)
        assertEquals(6.2f, history[index].tiltDegrees, 0.001f)
    }

    @Test
    fun touchThatDoesNotMoveTheValueRecordsNothing() {
        val start = EditState(tiltDegrees = 2f, cropRatio = "3:4")
        assertNull(historyAfterGesture(listOf(start), 0, start, start))
    }

    @Test
    fun earlierUndoStepsSurviveANewGesture() {
        val a = EditState()
        val start = EditState(tiltDegrees = 5f, cropRatio = "3:4")
        val finish = start.copy(tiltDegrees = 9f)
        val committed = historyAfterGesture(listOf(a, start), 1, start, finish)!!
        assertEquals(listOf(a, start, finish), committed.first)
        assertEquals(2, committed.second)
    }

    @Test
    fun resetToZeroIsOneUndoStep() {
        val before = EditState(tiltDegrees = 7.5f, cropRatio = "3:4")
        val committed = historyAfterEdit(listOf(EditState(), before), 1, before.copy(tiltDegrees = 0f))!!
        assertEquals(3, committed.first.size)
        assertEquals(0f, committed.first.last().tiltDegrees, 0.001f)
        // Undo 한 번이면 초기화 직전(7.5°)으로 돌아온다.
        assertEquals(before, committed.first[committed.second - 1])
        // 이미 0°면 스텝을 만들지 않는다.
        assertNull(historyAfterEdit(committed.first, committed.second, committed.first.last()))
    }

    @Test
    fun twoGesturesGiveTwoUndoSteps() {
        val zero = EditState()
        val first = historyAfterGesture(listOf(zero.copy(tiltDegrees = 4f)), 0, zero, zero.copy(tiltDegrees = 4f))!!
        val secondStart = first.first[first.second]
        val second = historyAfterGesture(
            first.first.toMutableList().also { it[first.second] = secondStart.copy(tiltDegrees = 8f) },
            first.second,
            secondStart,
            secondStart.copy(tiltDegrees = 8f)
        )!!
        assertEquals(3, second.first.size)
        assertEquals(4f, second.first[second.second - 1].tiltDegrees, 0.001f)
        assertEquals(8f, second.first[second.second].tiltDegrees, 0.001f)
    }

    // ---------- 수정 3: 사각형 편집 영역 ----------

    @Test
    fun squareEditRectIsCenteredInTheViewport() {
        val rect = editRectFor(Size(1000f, 800f), 1f)
        assertEquals(100f, rect.left, 0.01f)
        assertEquals(0f, rect.top, 0.01f)
        assertEquals(800f, rect.width, 0.01f)
        assertEquals(800f, rect.height, 0.01f)
    }

    @Test
    fun landscapeEditRectFillsTheWidth() {
        val rect = editRectFor(Size(1000f, 800f), 16f / 9f)
        assertEquals(1000f, rect.width, 0.01f)
        assertEquals(562.5f, rect.height, 0.01f)
        assertEquals((800f - 562.5f) / 2f, rect.top, 0.01f)
    }

    @Test
    fun portraitEditRectFillsTheHeightAndKeepsTheRatio() {
        val rect = editRectFor(Size(1000f, 800f), 3f / 4f)
        assertEquals(800f, rect.height, 0.01f)
        assertEquals(600f, rect.width, 0.01f)
        assertEquals(200f, rect.left, 0.01f)
        assertEquals(3f / 4f, rect.width / rect.height, 0.0001f)
    }

    @Test
    fun insetKeepsTheRatioAndStaysInsideTheViewport() {
        val inset = 8f
        val rect = editRectFor(Size(1000f, 800f), 4f / 3f, inset)
        assertEquals(4f / 3f, rect.width / rect.height, 0.0001f)
        assertTrue(rect.left >= inset - 0.01f && rect.top >= inset - 0.01f)
        assertTrue(rect.right <= 1000f - inset + 0.01f && rect.bottom <= 800f - inset + 0.01f)
    }

    // ---------- 수정 3: 기울기 커버 배율 = 저장 크롭과 같은 기하 ----------

    @Test
    fun noTiltMeansNoZoom() {
        assertEquals(1f, tiltCoverScale(1f, 0f), 0.0001f)
        assertEquals(1f, tiltCoverScale(4f / 3f, 0.004f), 0.0001f)
    }

    @Test
    fun coverScaleGrowsWithTiltAndIsDirectionAgnostic() {
        val aspects = listOf(1f, 3f / 4f, 4f / 3f, 16f / 9f)
        for (aspect in aspects) {
            val small = tiltCoverScale(aspect, 5f)
            val large = tiltCoverScale(aspect, 25f)
            assertTrue("aspect=$aspect: $small !< $large", small < large)
            assertEquals(tiltCoverScale(aspect, 12f), tiltCoverScale(aspect, -12f), 0.0001f)
        }
    }

    @Test
    fun coverScaleMatchesTheSavedCropGeometry() {
        // 화면 표시는 (editRect / tiltCoverScale) 만큼 확대된 사진을 돌린 것과 같고,
        // applyTransforms는 그 회전 사각형 안에 들어가는 가장 큰 중심 사각형을 저장한다.
        // 두 값이 같아야 "보이는 프레임 = 저장 결과 프레임"이 된다.
        val cases = listOf(
            4f / 3f to 10f,
            4f / 3f to -10f,
            3f / 4f to 15f,
            1f to 30f,
            16f / 9f to 6.5f,
            9f / 16f to 40f
        )
        for ((aspect, degrees) in cases) {
            val baseWidth = 4000f
            val baseHeight = baseWidth / aspect
            val savedHeight = inscribedCropHeight(aspect, degrees, baseWidth, baseHeight)
            // 저장된 크롭 높이는 원본 높이의 1/배율이다.
            assertEquals(
                "aspect=$aspect degrees=$degrees",
                tiltCoverScale(aspect, degrees).toDouble(),
                baseHeight / savedHeight,
                0.002
            )
        }
    }

    /** applyTransforms()의 이진 탐색과 같은 식(회전 후 모서리가 원본 사각형 안에 들어가는 최대 높이). */
    private fun inscribedCropHeight(aspect: Float, degrees: Float, baseWidth: Float, baseHeight: Float): Double {
        val radians = Math.toRadians(degrees.toDouble())
        val cos = kotlin.math.cos(radians)
        val sin = kotlin.math.sin(radians)
        var low = 1.0
        var high = minOf(baseHeight.toDouble(), baseWidth.toDouble() / aspect.toDouble())
        repeat(48) {
            val candidateHeight = (low + high) / 2.0
            val candidateWidth = candidateHeight * aspect
            val corners = listOf(
                -candidateWidth / 2 to -candidateHeight / 2,
                candidateWidth / 2 to -candidateHeight / 2,
                -candidateWidth / 2 to candidateHeight / 2,
                candidateWidth / 2 to candidateHeight / 2
            )
            val fits = corners.all { (x, y) ->
                val originalX = cos * x + sin * y
                val originalY = -sin * x + cos * y
                abs(originalX) <= baseWidth / 2.0 && abs(originalY) <= baseHeight / 2.0
            }
            if (fits) low = candidateHeight else high = candidateHeight
        }
        return low
    }

    // ---------- 수정 4: 반전 아이콘 좌우 도형 반전 ----------

    @Test
    fun flipMirrorStartsAtRestCrossesAndReturns() {
        assertEquals(1f, flipMirrorScale(0f), 0.0001f)
        assertEquals(0f, flipMirrorScale(0.25f), 0.0001f)
        assertEquals(-1f, flipMirrorScale(0.5f), 0.0001f)
        assertEquals(0f, flipMirrorScale(0.75f), 0.0001f)
        assertEquals(1f, flipMirrorScale(1f), 0.0001f)
    }

    @Test
    fun flipMirrorIsSymmetricAndClamped() {
        for (progress in listOf(0.1f, 0.3f, 0.45f)) {
            assertEquals(flipMirrorScale(1f - progress), flipMirrorScale(progress), 0.0001f)
        }
        assertEquals(1f, flipMirrorScale(-2f), 0.0001f)
        assertEquals(1f, flipMirrorScale(3f), 0.0001f)
    }

    @Test
    fun flipIconKeepsTheFourBaselineDashesFixed() {
        // 기준선(세로 점선)은 움직이지 않고, 좌우 꺾쇠 2개만 반전시킨다.
        val paths = LUCIDE_SVG_PATHS.getValue("flip")
        assertEquals(4, paths.count { it.startsWith("M12 ") })
        assertEquals(2, paths.count { !it.startsWith("M12 ") })
    }
}
