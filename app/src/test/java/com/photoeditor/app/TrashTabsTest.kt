package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 휴지통 1·2차 탭 구성이 인수인계 규격대로인지 확인한다.
 *
 * 화면 배치는 Compose 런타임이라 실기기에서 보고, 여기서는 탭 목록·라벨·아이콘과
 * "어느 1차 탭에서도 헤더 높이가 같다"는 성질만 고정한다.
 */
class TrashTabsTest {

    @Test
    fun headerHeightIsTheSameForEveryPrimaryTab() {
        // 1차 36dp + 간격 2dp + 2차 32dp = 70dp. 탭을 바꿔도 목록 시작 Y가 같다는 근거.
        assertEquals(36f, TRASH_PRIMARY_TAB_HEIGHT_DP, 0f)
        assertEquals(2f, TRASH_TAB_GAP_DP, 0f)
        assertEquals(32f, TRASH_SECONDARY_BAR_HEIGHT_DP, 0f)
        assertEquals(70f, trashHeaderHeightDp(), 0f)
    }

    @Test
    fun allTabHasNoFilterButtonsAndShowsHint() {
        assertTrue(trashSubTabs(TRASH_TAB_ALL).isEmpty())
        assertEquals("모든 항목", TRASH_ALL_HINT)
    }

    @Test
    fun albumsTabHasAllEditedCompressed() {
        val tabs = trashSubTabs(TRASH_TAB_ALBUMS)
        assertEquals(listOf("전체", "편집", "용량"), tabs.map { it.label })
        assertEquals(listOf(TRASH_FILTER_ALL, TRASH_FILTER_EDITED, TRASH_FILTER_COMPRESSED), tabs.map { it.key })
        assertEquals(listOf(null, "crop", "expand"), tabs.map { it.icon })
    }

    @Test
    fun photosTabHasAllOriginalEditedCompressed() {
        val tabs = trashSubTabs(TRASH_TAB_PHOTOS)
        assertEquals(listOf("전체", "원본", "편집", "용량"), tabs.map { it.label })
        assertEquals(
            listOf(TRASH_FILTER_ALL, TRASH_FILTER_ORIGINAL, TRASH_FILTER_EDITED, TRASH_FILTER_COMPRESSED),
            tabs.map { it.key }
        )
        assertEquals(listOf(null, "camera", "crop", "expand"), tabs.map { it.icon })
    }

    @Test
    fun subTabsKeepTheOrderTheyAreDrawnIn() {
        // 좌측부터 전체 → 원본 → 편집 → 용량 순서로 20dp 간격으로 놓인다.
        assertEquals("전체", trashSubTabs(TRASH_TAB_PHOTOS).first().label)
        assertEquals("용량", trashSubTabs(TRASH_TAB_PHOTOS).last().label)
    }

    @Test
    fun everySubTabKeyIsOneOfTheFilterKeys() {
        val known = setOf(TRASH_FILTER_ALL, TRASH_FILTER_ORIGINAL, TRASH_FILTER_EDITED, TRASH_FILTER_COMPRESSED)
        (trashSubTabs(TRASH_TAB_ALBUMS) + trashSubTabs(TRASH_TAB_PHOTOS)).forEach { tab ->
            assertTrue(tab.key, tab.key in known)
        }
    }
}
