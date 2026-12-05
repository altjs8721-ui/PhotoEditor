package com.photoeditor.app

/**
 * 휴지통 이동(사진 → 시스템 휴지통)의 경로 선택과 결과 분류 규칙.
 *
 * 앱이 `모든 파일 접근(MANAGE_EXTERNAL_STORAGE)` 권한을 이미 받았다면 MediaStore 행을
 * 직접 고쳐(`IS_TRASHED = 1`) 확인 팝업 없이 바로 휴지통으로 보낼 수 있다.
 * 권한이 없거나 OS 정책상 직접 수정이 막히면 지금까지처럼 시스템 확인 팝업
 * (`MediaStore.createTrashRequest`)을 띄워 사용자 동의를 받고 옮긴다.
 *
 * 화면 코드에서 분기만 떼어 두어, 기기 없이도 규칙을 단위 테스트로 확인한다.
 */

/** Android 11(API 30)에서 시스템 휴지통이 생겼다. */
internal const val ANDROID_11_SDK = 30

/** createTrashRequest 한 번에 담을 수 있는 항목 수(플랫폼 권장 상한). */
internal const val TRASH_REQUEST_BATCH_LIMIT = 2000

/** 휴지통 이동을 어떤 방식으로 처리할지. */
internal enum class TrashRoute {
    /** 모든 파일 접근 권한이 있다. 확인 팝업 없이 MediaStore를 직접 고친다. */
    DIRECT,

    /** 권한이 없다. 시스템 확인 팝업(createTrashRequest)으로 사용자 동의를 받는다. */
    SYSTEM_REQUEST,

    /** Android 11 미만이라 시스템 휴지통 자체가 없다. */
    UNSUPPORTED
}

/**
 * 기기 버전과 모든 파일 접근 권한 여부로 이동 경로를 고른다.
 * 권한이 있더라도 개별 항목이 실패하면 그 항목만 [TrashRoute.SYSTEM_REQUEST]로 넘긴다.
 */
internal fun trashRouteFor(sdkInt: Int, hasAllFilesAccess: Boolean): TrashRoute = when {
    sdkInt < ANDROID_11_SDK -> TrashRoute.UNSUPPORTED
    hasAllFilesAccess -> TrashRoute.DIRECT
    else -> TrashRoute.SYSTEM_REQUEST
}

/** 휴지통 이동을 한 번에 요청할 때 쓰는 묶음(중복 URI는 하나로 합친다). */
internal fun <T> trashRequestBatches(items: List<T>, limit: Int = TRASH_REQUEST_BATCH_LIMIT): List<List<T>> {
    if (items.isEmpty()) return emptyList()
    return items.distinct().chunked(limit)
}

/**
 * 직접 이동 한 건의 결과.
 *
 * MediaStore는 수정된 행 수를 돌려주므로, 예외가 없더라도 `updatedRows <= 0`이면
 * 실제로 휴지통에 들어가지 않았다고 본다(이미 지워졌거나 정책상 반영되지 않은 경우).
 */
internal data class DirectTrashAttempt<T>(
    val item: T,
    val updatedRows: Int,
    val error: Throwable? = null
) {
    val isSuccess: Boolean get() = error == null && updatedRows > 0
}

/** 직접 이동 시도 결과를 "휴지통으로 간 항목"과 "시스템 팝업으로 넘길 항목"으로 나눈 것. */
internal data class DirectTrashOutcome<T>(
    val succeeded: List<T>,
    val fallback: List<T>
) {
    val isEmpty: Boolean get() = succeeded.isEmpty() && fallback.isEmpty()
}

/**
 * 직접 이동 시도들을 성공/대체(fallback)로 나눈다. 순서는 들어온 순서를 그대로 지킨다.
 * fallback이 비어 있으면 추가 팝업 없이 끝난 것이고, 남아 있으면 그 항목만
 * createTrashRequest로 넘긴다.
 */
internal fun <T> classifyDirectTrash(attempts: List<DirectTrashAttempt<T>>): DirectTrashOutcome<T> {
    val succeeded = ArrayList<T>(attempts.size)
    val fallback = ArrayList<T>()
    attempts.forEach { attempt ->
        if (attempt.isSuccess) succeeded.add(attempt.item) else fallback.add(attempt.item)
    }
    return DirectTrashOutcome(succeeded = succeeded, fallback = fallback)
}

/**
 * 직접 이동이 실패한 이유를 사용자 안내 문구로 바꾼다.
 * 한 건이라도 권한 문제(SecurityException)로 막혔는지에 따라 문구가 달라진다.
 */
internal fun directTrashFailureMessage(errors: List<Throwable?>): String {
    val blocked = errors.any { it is SecurityException }
    return if (blocked) {
        "일부 사진은 시스템 확인 없이 옮길 수 없어 확인창으로 안내했습니다."
    } else {
        "일부 사진을 바로 옮기지 못해 확인창으로 안내했습니다."
    }
}
