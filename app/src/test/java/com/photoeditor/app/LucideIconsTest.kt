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
    fun rotateUsesTheOfficialRotateCcw() {
        // 편집도구의 회전은 공식 rotate-ccw 원문을 그대로 쓴다(별칭 등록).
        val vector = LucideIcons.get("rotate")
        assertNotNull("rotate ImageVector is null", vector)
        assertEquals(LucideIcons.get("rotate-ccw")!!.root.size, vector!!.root.size)
        assertTrue(LucideIcons.has("rotate"))
        assertEquals(
            listOf(
                "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
                "M3 3v5h5"
            ),
            LUCIDE_SVG_PATHS.getValue("rotate-ccw")
        )
    }

    @Test
    fun flipIsTheOfficialCaretsToAxisDashedVertical() {
        // 반전 도구: 공식 carets-to-axis-dashed-vertical (가운데 점선 축 + 좌우 삼각형)
        assertEquals(
            listOf(
                "M12 14v2",
                "M12 20v2",
                "M12 2v2",
                "M12 8v2",
                "M20.288 16.703A1 1 0 0 0 22 16V8a1 1 0 0 0-1.712-.703l-3.99 3.991a1 1 0 0 0-.001 1.424z",
                "M3.712 16.703A1 1 0 0 1 2 16V8a1 1 0 0 1 1.712-.703l3.99 3.991a1 1 0 0 1 .001 1.424z"
            ),
            LUCIDE_SVG_PATHS.getValue("flip")
        )
        assertEquals(6, LucideIcons.get("flip")!!.root.size)
    }

    @Test
    fun cropKeepsTheOfficialStaticForm() {
        // 자르기 도구의 정지 형태(Canvas가 cropConverge 0에서 그리는 모서리와 같은 원문)
        assertEquals(
            listOf(
                "M6 2v14a2 2 0 0 0 2 2h14",
                "M18 22V8a2 2 0 0 0-2-2H2"
            ),
            LUCIDE_SVG_PATHS.getValue("crop")
        )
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
    fun mergeIsTheOfficialLucideMerge() {
        // 앨범 병합 버튼: 공식 Lucide merge (위아래에서 합쳐지는 세 갈래 화살표) 3개 path
        assertEquals(
            listOf(
                "m8 6 4-4 4 4",
                "M12 2v10.3a4 4 0 0 1-1.172 2.872L4 22",
                "m20 22-5-5"
            ),
            LUCIDE_SVG_PATHS.getValue("merge")
        )
        assertEquals(3, LucideIcons.get("merge")!!.root.size)
    }

    @Test
    fun ellipsisVerticalKeepsTheOfficialThreeDots() {
        // 편집 앨범 상단 더보기(⋮): 공식 ellipsis-vertical의 원 세 개(cx=12, cy=5/12/19, r=1)
        assertEquals(3, LUCIDE_SVG_PATHS.getValue("ellipsis-vertical").size)
        assertEquals(3, LucideIcons.get("ellipsis-vertical")!!.root.size)
        assertEquals(
            listOf(
                "M12 11a1 1 0 1 0 0 2a1 1 0 1 0 0-2Z",
                "M12 4a1 1 0 1 0 0 2a1 1 0 1 0 0-2Z",
                "M12 18a1 1 0 1 0 0 2a1 1 0 1 0 0-2Z"
            ),
            LUCIDE_SVG_PATHS.getValue("ellipsis-vertical")
        )
    }

    @Test
    fun archiveKeepsTheOfficialLidBodyAndLine() {
        // 백업 메뉴: 공식 archive의 뚜껑(rect rx=1) + 몸통 + 손잡이 선
        assertEquals(3, LUCIDE_SVG_PATHS.getValue("archive").size)
        assertEquals(3, LucideIcons.get("archive")!!.root.size)
        assertEquals(
            "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8",
            LUCIDE_SVG_PATHS.getValue("archive")[1]
        )
        assertEquals("M10 12h4", LUCIDE_SVG_PATHS.getValue("archive")[2])
    }

    @Test
    fun imageOffKeepsTheOfficialLucideForm() {
        // 원본이 사라진 재편집을 알리는 아이콘: 장미선 님이 준 공식 Lucide image-off 원문
        // (대각선 + 점선 사각형 + 산 모양 두 획) 6개 path
        assertEquals(
            listOf(
                "M2 2L22 22",
                "M10.41 10.41a2 2 0 1 1-2.83-2.83",
                "M13.5 13.5L6 21",
                "M18 12L21 15",
                "M3.59 3.59A2 2 0 0 0 3 5v14a2 2 0 0 0 2 2h14c.55 0 1.052-.22 1.41-.59",
                "M21 15V5a2 2 0 0 0-2-2H9"
            ),
            LUCIDE_SVG_PATHS.getValue("image-off")
        )
        assertEquals(6, LucideIcons.get("image-off")!!.root.size)
    }

    @Test
    fun calendarXKeepsTheOfficialLucideForm() {
        // 날짜 필터 해제 아이콘: 장미선 님이 준 공식 Lucide calendar-x 원문
        // (달력 테 + 오른쪽 아래 X) 6개 path
        assertEquals(
            listOf(
                "M8 2v3",
                "M16 2v3",
                "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
                "M3 9h18",
                "m14 13-4 4",
                "m10 13 4 4"
            ),
            LUCIDE_SVG_PATHS.getValue("calendar-x")
        )
        assertEquals(6, LucideIcons.get("calendar-x")!!.root.size)
    }

    @Test
    fun checkCheckKeepsTheOfficialLucideForm() {
        // 갤러리 전체선택 아이콘: 공식 Lucide check-check (큰 체크 + 짧은 체크) 2개 path
        assertEquals(
            listOf(
                "M18 6 7 17l-5-5",
                "m22 10-7.5 7.5L13 16"
            ),
            LUCIDE_SVG_PATHS.getValue("check-check")
        )
        assertEquals(2, LucideIcons.get("check-check")!!.root.size)
    }

    @Test
    fun folderSymlinkKeepsTheOfficialLucideForm() {
        // 백업 폴더 바로가기 아이콘: 장미선 님이 준 공식 Lucide folder-symlink 원문 2개 path
        assertEquals(
            listOf(
                "M2 9.35V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h7",
                "m8 16 3-3-3-3"
            ),
            LUCIDE_SVG_PATHS.getValue("folder-symlink")
        )
        assertEquals(2, LucideIcons.get("folder-symlink")!!.root.size)
    }

    @Test
    fun folderArchiveKeepsTheOfficialLucideForm() {
        // 백업 만들기 탭 .zip 부제 아이콘: 폴더 + 오른쪽 아래 지퍼 원. circle은 path로 옮겼다.
        val paths = LUCIDE_SVG_PATHS.getValue("folder-archive")
        assertEquals(4, paths.size)
        assertEquals("M15 17a2 2 0 1 0 0 4a2 2 0 1 0 0-4Z", paths[0])
        assertEquals(
            "M20.9 19.8A2 2 0 0 0 22 18V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h5.1",
            paths[1]
        )
        assertEquals(listOf("M15 11v-1", "M15 17v-2"), paths.drop(2))
        assertEquals(4, LucideIcons.get("folder-archive")!!.root.size)
    }

    @Test
    fun archiveXKeepsTheOfficialLucideForm() {
        // 백업 이력에서 ZIP 파일이 없어진 항목: archive 몸통 + X 두 획
        val paths = LUCIDE_SVG_PATHS.getValue("archive-x")
        assertEquals(4, paths.size)
        assertEquals(LUCIDE_SVG_PATHS.getValue("archive")[0], paths[0])
        assertEquals(LUCIDE_SVG_PATHS.getValue("archive")[1], paths[1])
        assertEquals(listOf("m9.5 17 5-5", "m9.5 12 5 5"), paths.drop(2))
        assertEquals(4, LucideIcons.get("archive-x")!!.root.size)
    }

    @Test
    fun backupHistoryStatusIconsAreRegistered() {
        // 백업 이력 왼쪽 상태 아이콘 두 가지가 모두 LucideIcons에 있어야 한다.
        assertTrue(LucideIcons.has(backupHistoryStatusIcon(hasFile = true)))
        assertTrue(LucideIcons.has(backupHistoryStatusIcon(hasFile = false)))
        assertEquals("archive", backupHistoryStatusIcon(hasFile = true))
        assertEquals("archive-x", backupHistoryStatusIcon(hasFile = false))
    }

    @Test
    fun circleAndRectIconsKeepTheirSubPaths() {
        assertEquals(3, LUCIDE_SVG_PATHS.getValue("map-pinned").size)
        assertEquals(2, LUCIDE_SVG_PATHS.getValue("settings").size)
        assertEquals(2, LUCIDE_SVG_PATHS.getValue("camera").size)
        assertEquals(10, LUCIDE_SVG_PATHS.getValue("calendar-days").size)
        assertEquals(8, LUCIDE_SVG_PATHS.getValue("expand").size)
    }

    @Test
    fun selectionBarShareHeartAndTagCogIconsAreRegistered() {
        // 공유(share-2), 즐겨찾기 하트(heart·heart-filled), 이름 변경(tag-cog)
        assertTrue(LucideIcons.has("share-2"))
        assertTrue(LucideIcons.has("heart"))
        assertTrue(LucideIcons.has("heart-filled"))
        assertTrue(LucideIcons.has("tag-cog"))
        assertEquals(5, LUCIDE_SVG_PATHS.getValue("share-2").size)
        assertEquals(1, LUCIDE_SVG_PATHS.getValue("heart").size)
        assertEquals(LUCIDE_SVG_PATHS.getValue("heart"), LUCIDE_SVG_PATHS.getValue("heart-filled"))
    }

    @Test
    fun favoriteBadgeHeartUsesTheGivenLucidePathAndLeavesSelectionBarHeartUnchanged() {
        // 썸네일 오른쪽 아래 즐겨찾기 배지: 장미선 님이 준 Lucide heart path 원문 그대로 채운다.
        assertTrue(LucideIcons.has("heart-badge"))
        assertEquals(
            listOf(
                "M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5"
            ),
            LUCIDE_SVG_PATHS.getValue("heart-badge")
        )
        val badgeVector = LucideIcons.get("heart-badge")!!
        assertEquals(1, badgeVector.root.size)
        // 하단 선택 바의 빈 하트(heart)와 크게 보기 토글(heart-filled)은 모양을 바꾸지 않는다.
        assertEquals(
            "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z",
            LUCIDE_SVG_PATHS.getValue("heart")[0]
        )
        assertEquals(LUCIDE_SVG_PATHS.getValue("heart"), LUCIDE_SVG_PATHS.getValue("heart-filled"))
    }

    @Test
    fun tagCogKeepsTheGivenSvgPathsVerbatim() {
        // 사용자가 준 Lucide tag-cog SVG의 path 원문 그대로(원 두 개는 circle → path 규칙으로 옮김)
        assertEquals(
            listOf(
                "m15.226 11.848-.923-.383",
                "m15.226 14.144-.923.383",
                "m15.5 5.5-2.914-2.914A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l.79-.79",
                "m16.468 9.301.382.923",
                "m16.85 15.768-.383.924",
                "m19.146 10.224.383-.923",
                "m19.528 16.692-.382-.924",
                "m20.771 11.848.924-.383",
                "m20.771 14.144.924.383",
                "M17.998 9.996a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
                "M7.5 7a.5 .5 0 1 0 0 1a.5 .5 0 1 0 0-1Z"
            ),
            LUCIDE_SVG_PATHS.getValue("tag-cog")
        )
        assertEquals(11, LucideIcons.get("tag-cog")!!.root.size)
    }
}
