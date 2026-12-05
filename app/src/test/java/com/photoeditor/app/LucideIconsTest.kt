package com.photoeditor.app

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.PathNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LucideIcons.kt에 옮긴 공식 SVG path 원문이 Compose PathParser로 전부 해석되고
 * ImageVector가 비지 않게 만들어지는지 확인한다.
 * (실기기 렌더링 확인은 별도. 여기서는 파싱/빌드 단계의 오류를 잡는다.)
 */
class LucideIconsTest {

    @Test
    fun everyIconBuildsANonEmptyImageVector() {
        for (name in LucideIcons.names) {
            val vector: ImageVector? = LucideIcons.get(name)
            assertNotNull("$name ImageVector is null", vector)
            assertTrue("$name has no paths", vector!!.root.size > 0)
        }
    }

    @Test
    fun everyPathParsesIntoPathNodes() {
        for ((name, paths) in LUCIDE_SVG_PATHS) {
            assertTrue("$name has no path data", paths.isNotEmpty())
            for (data in paths) {
                val nodes: List<PathNode> = try {
                    PathParser().parsePathString(data).toNodes()
                } catch (t: Throwable) {
                    throw AssertionError("$name: PathParser failed on \"$data\": ${t.message}", t)
                }
                assertTrue("$name: empty nodes for \"$data\"", nodes.isNotEmpty())
            }
        }
    }

    @Test
    fun calendarDotsAreTinyHorizontalSegments() {
        // Lucide 원문의 점은 `<path d="M8 13h.01"/>`처럼 0.01 길이 수평선 + round cap으로 찍는다.
        val dots = LUCIDE_SVG_PATHS.getValue("calendar-days").filter { it.endsWith("h.01") }
        assertEquals("calendar-days must keep 6 dots", 6, dots.size)
        for (data in dots) {
            val nodes = PathParser().parsePathString(data).toNodes()
            assertEquals(2, nodes.size)
            assertTrue(nodes[0] is PathNode.MoveTo)
            val horizontal = nodes[1] as PathNode.RelativeHorizontalTo
            assertEquals(0.01f, horizontal.dx, 0.0001f)
        }
    }

    @Test
    fun restoreIsTheOfficialRotateCcwClock() {
        // 상단 원본 복원 버튼: 공식 Lucide rotate-ccw-clock (되돌리기 화살표 + 시계바늘)
        assertEquals(
            listOf(
                "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
                "M3 3v5h5",
                "M12 7v5l4 2"
            ),
            LUCIDE_SVG_PATHS.getValue("restore")
        )
        assertTrue(LucideIcons.get("restore")!!.root.size == 3)
    }

    @Test
    fun circleAndRectIconsKeepTheirSubPaths() {
        assertEquals(3, LUCIDE_SVG_PATHS.getValue("map-pinned").size)
        assertEquals(2, LUCIDE_SVG_PATHS.getValue("settings").size)
        assertEquals(2, LUCIDE_SVG_PATHS.getValue("camera").size)
        assertEquals(10, LUCIDE_SVG_PATHS.getValue("calendar-days").size)
        assertEquals(8, LUCIDE_SVG_PATHS.getValue("expand").size)
    }
}
