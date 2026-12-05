package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 편집 화면 시스템 뒤로가기 동작(editorExitAction)을 확인한다.
 * - 변경 사항이 없으면 확인 팝업 없이 바로 종료
 * - 변경 사항이 있으면 "저장 없이 종료" 확인 팝업
 * - 저장 중에는 편집본이 깨지지 않도록 종료를 잠시 막는다
 */
class EditorExitTest {

    @Test
    fun unchangedPhotoExitsWithoutConfirmation() {
        assertEquals(EditorExitAction.EXIT, editorExitAction(dirty = false, saving = false))
    }

    @Test
    fun changedPhotoAsksBeforeDiscardingEdits() {
        assertEquals(EditorExitAction.CONFIRM, editorExitAction(dirty = true, saving = false))
    }

    @Test
    fun savingBlocksExitEvenWhenUnchanged() {
        assertEquals(EditorExitAction.BLOCK_WHILE_SAVING, editorExitAction(dirty = false, saving = true))
    }

    @Test
    fun savingBlocksExitWhileChanged() {
        assertEquals(EditorExitAction.BLOCK_WHILE_SAVING, editorExitAction(dirty = true, saving = true))
    }

    /**
     * '변경 사항 없음'의 기준은 EditState.changed다. 처음 상태는 그대로이고,
     * 어떤 편집이든 적용되면 true가 되어야 한다.
     */
    @Test
    fun dirtyFlagFollowsEditStateChanged() {
        assertFalse(EditState().changed)
        assertTrue(EditState(rotation = 90).changed)
        assertTrue(EditState(flipX = true).changed)
        assertTrue(EditState(tiltDegrees = 2.5f).changed)
        assertTrue(EditState(cropRatio = "3:4").changed)
        assertTrue(EditState(cropCircle = true).changed)
        // 미세한 부동소수 오차는 편집으로 보지 않는다.
        assertFalse(EditState(tiltDegrees = 0.005f).changed)
        assertEquals(EditorExitAction.EXIT, editorExitAction(EditState().changed, saving = false))
        assertEquals(EditorExitAction.CONFIRM, editorExitAction(EditState(rotation = 180).changed, saving = false))
    }
}
