package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 휴지통 이동의 분기·결과 분류 규칙을 확인한다.
 * (ContentResolver.update/시스템 확인창은 기기 호출이라 단위 테스트에서 제외한다.)
 */
class TrashDirectMoveTest {

    @Test
    fun android10HasNoSystemTrash() {
        assertEquals(TrashRoute.UNSUPPORTED, trashRouteFor(sdkInt = 29, hasAllFilesAccess = true))
    }

    @Test
    fun allFilesAccessMovesDirectlyWithoutPopup() {
        assertEquals(TrashRoute.DIRECT, trashRouteFor(sdkInt = 30, hasAllFilesAccess = true))
        assertEquals(TrashRoute.DIRECT, trashRouteFor(sdkInt = 37, hasAllFilesAccess = true))
    }

    @Test
    fun withoutAllFilesAccessSystemPopupIsUsed() {
        assertEquals(TrashRoute.SYSTEM_REQUEST, trashRouteFor(sdkInt = 30, hasAllFilesAccess = false))
        assertEquals(TrashRoute.SYSTEM_REQUEST, trashRouteFor(sdkInt = 37, hasAllFilesAccess = false))
    }

    @Test
    fun attemptCountsOnlyUpdatedRowsAsSuccess() {
        assertTrue(DirectTrashAttempt("a", updatedRows = 1).isSuccess)
        // 예외가 없어도 반영된 행이 없으면 실패로 본다.
        assertFalse(DirectTrashAttempt("a", updatedRows = 0).isSuccess)
        // 예외가 있으면 행 수와 무관하게 실패다.
        assertFalse(DirectTrashAttempt("a", updatedRows = 1, error = SecurityException("blocked")).isSuccess)
    }

    @Test
    fun mixedAttemptsAreSplitKeepingOrder() {
        val outcome = classifyDirectTrash(
            listOf(
                DirectTrashAttempt("a", updatedRows = 1),
                DirectTrashAttempt("b", updatedRows = 0, error = SecurityException("blocked")),
                DirectTrashAttempt("c", updatedRows = 1),
                DirectTrashAttempt("d", updatedRows = 0)
            )
        )
        assertEquals(listOf("a", "c"), outcome.succeeded)
        assertEquals(listOf("b", "d"), outcome.fallback)
        assertFalse(outcome.isEmpty)
    }

    @Test
    fun allSucceededNeedsNoFallbackPopup() {
        val outcome = classifyDirectTrash(
            listOf(DirectTrashAttempt("a", updatedRows = 1), DirectTrashAttempt("b", updatedRows = 1))
        )
        assertEquals(listOf("a", "b"), outcome.succeeded)
        assertTrue(outcome.fallback.isEmpty())
    }

    @Test
    fun allFailedKeepsEveryItemForSystemPopup() {
        val outcome = classifyDirectTrash(
            listOf(
                DirectTrashAttempt("a", updatedRows = 0, error = SecurityException("blocked")),
                DirectTrashAttempt("b", updatedRows = 0, error = IllegalStateException("nope"))
            )
        )
        assertTrue(outcome.succeeded.isEmpty())
        assertEquals(listOf("a", "b"), outcome.fallback)
    }

    @Test
    fun emptyAttemptsGiveEmptyOutcome() {
        assertTrue(classifyDirectTrash(emptyList<DirectTrashAttempt<String>>()).isEmpty)
    }

    @Test
    fun batchesDropDuplicatesAndKeepOrder() {
        val batches = trashRequestBatches(listOf("a", "b", "a", "c"))
        assertEquals(listOf(listOf("a", "b", "c")), batches)
    }

    @Test
    fun batchesSplitAtLimit() {
        val items = (1..5).map { "u$it" }
        assertEquals(
            listOf(listOf("u1", "u2"), listOf("u3", "u4"), listOf("u5")),
            trashRequestBatches(items, limit = 2)
        )
        assertTrue(trashRequestBatches(emptyList<String>()).isEmpty())
    }

    @Test
    fun permissionBlockIsExplainedToUser() {
        assertTrue(directTrashFailureMessage(listOf(SecurityException("no"))).contains("확인창"))
        assertEquals(
            "일부 사진은 시스템 확인 없이 옮길 수 없어 확인창으로 안내했습니다.",
            directTrashFailureMessage(listOf(null, SecurityException("no")))
        )
        assertEquals(
            "일부 사진을 바로 옮기지 못해 확인창으로 안내했습니다.",
            directTrashFailureMessage(listOf(IllegalStateException("nope")))
        )
    }
}
