package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 사진 공유 시트에 넘기는 값의 규칙 확인.
 * (실제 Intent·공유 시트 동작은 안드로이드 런타임이라 기기에서 확인한다.)
 */
class PhotoShareTest {

    private val uri1 = "content://media/external/images/media/11"
    private val uri2 = "content://media/external/images/media/22"
    private val uri3 = "content://media/external/images/media/33"

    @Test
    fun singlePhotoUsesActionSend() {
        assertEquals(SHARE_ACTION_SINGLE, shareActionFor(1))
        assertEquals("android.intent.action.SEND", shareActionFor(1))
    }

    @Test
    fun twoOrMorePhotosUseActionSendMultiple() {
        assertEquals(SHARE_ACTION_MULTIPLE, shareActionFor(2))
        assertEquals("android.intent.action.SEND_MULTIPLE", shareActionFor(3))
        assertEquals("android.intent.action.SEND_MULTIPLE", shareActionFor(10))
    }

    @Test
    fun shareUrisKeepTheSelectedNumberOrder() {
        // 화면 번호(1 → 2 → … → N)와 같은 선택 순서 그대로 넘긴다. 사진 목록 순서로 다시 정렬하지 않는다.
        val available = listOf(uri3, uri1, uri2)
        val selectedInOrder = listOf(uri2, uri3, uri1)
        assertEquals(listOf(uri2, uri3, uri1), orderedShareUris(selectedInOrder, available))
    }

    @Test
    fun shareUrisDropUnknownAndDuplicateEntries() {
        val available = listOf(uri1, uri2)
        assertEquals(listOf(uri2, uri1), orderedShareUris(listOf(uri2, "content://x/9", uri1, uri2), available))
        assertEquals(emptyList<String>(), orderedShareUris(listOf("content://x/9"), available))
    }
}
