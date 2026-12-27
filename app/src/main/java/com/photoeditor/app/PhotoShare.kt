package com.photoeditor.app

/**
 * 사진 공유 시트에 넘길 값의 순수 규칙.
 *
 * - 1장이면 `ACTION_SEND`, 2장 이상이면 `ACTION_SEND_MULTIPLE`
 * - URI 목록은 화면에 번호가 붙은 선택 순서(1 → 2 → … → N) 그대로
 */
internal const val SHARE_MIME_IMAGE = "image/*"

internal const val SHARE_ACTION_SINGLE = "android.intent.action.SEND"
internal const val SHARE_ACTION_MULTIPLE = "android.intent.action.SEND_MULTIPLE"

/** 공유할 사진 장수에 따른 인텐트 액션. */
internal fun shareActionFor(count: Int): String =
    if (count >= 2) SHARE_ACTION_MULTIPLE else SHARE_ACTION_SINGLE

/**
 * 선택한 순서([selectedInOrder]) 그대로 공유할 URI 목록을 만든다.
 * 지금 사진 목록([available])에 없는 URI는 빼고, 같은 URI가 두 번 들어가지 않게 한다.
 */
internal fun orderedShareUris(selectedInOrder: List<String>, available: Collection<String>): List<String> {
    val availableSet = available.toSet()
    return selectedInOrder.filter { it in availableSet }.distinct()
}
