package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 갤러리 전체선택(check-check) 아이콘의 선택 규칙을 확인한다.
 * (화면 배치·색은 Compose라 실기기에서 확인한다.)
 */
class GallerySelectAllTest {

    private val visible = listOf("a", "b", "c")

    @Test
    fun emptyVisibleListIsNeverAllSelected() {
        assertFalse(allVisibleSelected(emptyList<String>(), emptyList()))
        assertFalse(allVisibleSelected(listOf("a"), emptyList()))
    }

    @Test
    fun allSelectedOnlyWhenEveryVisibleItemIsIn() {
        assertTrue(allVisibleSelected(listOf("a", "b", "c"), visible))
        assertTrue(allVisibleSelected(listOf("c", "a"), listOf("a", "c")))
        assertFalse(allVisibleSelected(listOf("a", "b"), visible))
    }

    @Test
    fun toggleFromEmptySelectsEveryVisibleItemInOrder() {
        assertEquals(listOf("a", "b", "c"), toggleVisibleSelection(emptyList(), visible))
    }

    @Test
    fun toggleKeepsEarlierSelectionOrderAndAppendsTheRest() {
        // 화면 밖에서 먼저 고른 c는 맨 앞을 지키고, 빠져 있던 a, b가 보이는 순서대로 뒤에 붙는다.
        assertEquals(
            listOf("c", "a", "b"),
            toggleVisibleSelection(listOf("c"), visible)
        )
    }

    @Test
    fun toggleSelectsAllWhenOnlySomeVisibleItemsAreSelected() {
        assertEquals(listOf("a", "b", "c"), toggleVisibleSelection(listOf("a"), visible))
    }

    @Test
    fun toggleDeselectsOnlyWhenEveryVisibleItemIsSelected() {
        assertEquals(emptyList<String>(), toggleVisibleSelection(visible, visible))
    }

    @Test
    fun toggleOffLeavesSelectionsOutsideTheVisibleList() {
        // 날짜 필터 밖에서 고른 z는 전체 해제에서도 남는다.
        assertEquals(listOf("z"), toggleVisibleSelection(listOf("z", "a", "b", "c"), visible))
    }

    @Test
    fun toggleWithNothingVisibleChangesNothing() {
        assertEquals(listOf("a"), toggleVisibleSelection(listOf("a"), emptyList()))
    }

    @Test
    fun toggleDoesNotDuplicateVisibleItems() {
        assertEquals(listOf("c", "a", "b"), toggleVisibleSelection(listOf("c"), listOf("a", "b", "a")))
    }
}
