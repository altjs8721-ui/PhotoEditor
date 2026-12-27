package com.photoeditor.app.data

import com.photoeditor.app.EditState

/**
 * 편집 앨범의 편집본 한 장을 다시 열 때, **무엇을 기준 사진으로 열고 어떤 편집 설정에서 시작할지**.
 *
 * 장미선 님과 정한 재편집 규칙(README.TXT 2026-12-04 "개별 편집본 재편집 정책" + 2026-12-05 확정 내용):
 * - 최초 원본이 기기에 남아 있으면 **원본 전체**를 기준으로 열고, 저장해 둔 편집 설정(레시피)을 적용한다.
 *   그래야 이전에 잘라 낸 영역도 다시 넓힐 수 있다.
 * - 원본이 지워졌거나(Room DB 이력이 없어 원본을 모르는 경우도 같다) 열 수 없으면 **기존 편집본 파일**을
 *   기준으로 열고, 편집 설정은 초기 상태(0°)에서 시작한다. 이미 잘린 파일에 예전 크롭을 또 적용하면
 *   이중 크롭이 되기 때문이다. 이때 화면 상단에 `image-off` 아이콘으로 원본 손실을 알린다.
 *
 * 안드로이드 클래스 없이 계산만 하는 순수 함수라 JVM 단위 테스트에서 그대로 검증한다.
 */
internal data class ReeditLoadPlan(
    /** 다시 편집할 편집본의 URI (저장할 때 이 파일을 교체한다). */
    val editedUri: String,
    /** 편집 화면이 실제로 불러올 기준 이미지 URI. 원본이 있으면 원본, 없으면 편집본 자신. */
    val sourceUri: String,
    /** 편집 화면이 처음 보여 줄 편집 상태. 원본 기준이면 저장된 레시피, 편집본 기준이면 초기 상태. */
    val initialState: EditState,
    /** 원본이 없어 편집본 기준으로 연 상태인지. 화면 상단 `image-off` 표시의 근거. */
    val isOriginalMissing: Boolean,
    /** Room DB에 이 편집본의 이력 행이 있었는지(원본 URI를 알고 있었는지). */
    val hasHistory: Boolean
)

/**
 * 편집본 [editedUri]를 다시 열 때의 분기를 정한다.
 *
 * @param recipeJson DB에 남은 편집 설정 JSON(없거나 깨졌으면 null로 읽힌다)
 * @param originalUri DB에 남은 원본 URI(이력 행이 없으면 null)
 * @param originalExists 그 원본 URI가 지금 기기에서 실제로 열리는지 확인한 결과
 */
internal fun planReeditLoad(
    editedUri: String,
    recipeJson: String?,
    originalUri: String?,
    originalExists: Boolean
): ReeditLoadPlan {
    val original = originalUri?.trim().orEmpty()
    val useOriginal = original.isNotEmpty() && originalExists
    if (useOriginal) {
        return ReeditLoadPlan(
            editedUri = editedUri,
            sourceUri = original,
            // 레시피가 없거나 깨졌으면 초기 상태에서 시작한다(원본 자체는 그대로라 손실 없음).
            initialState = EditRecipeJson.decode(recipeJson) ?: EditState(),
            isOriginalMissing = false,
            hasHistory = true
        )
    }
    return ReeditLoadPlan(
        editedUri = editedUri,
        sourceUri = editedUri,
        initialState = EditState(),
        isOriginalMissing = true,
        hasHistory = original.isNotEmpty()
    )
}

/**
 * 재편집 [저장]이 만들 편집본의 MIME 타입.
 *
 * 기존 편집본 파일의 형식을 그대로 유지하는 것이 기본이고, 원형 크롭처럼 투명 영역이 필요한데
 * 기존 파일이 JPEG이라 담을 수 없을 때만 PNG로 바꾼다(WebP는 투명을 담을 수 있어 그대로 둔다).
 * HEIC처럼 이 앱이 다시 인코딩할 수 없는 형식은 JPEG로 저장한다.
 */
internal fun reeditOutputMime(existingMime: String?, cropCircle: Boolean): String {
    val mime = existingMime?.trim()?.lowercase().orEmpty()
    if (cropCircle) return if (mime == MIME_WEBP) MIME_WEBP else MIME_PNG
    return when (mime) {
        MIME_PNG -> MIME_PNG
        MIME_WEBP -> MIME_WEBP
        else -> MIME_JPEG
    }
}

/** MIME 타입에 맞는 파일 확장자(점 없이). */
internal fun editFileExtension(mime: String): String = when (mime.trim().lowercase()) {
    MIME_PNG -> "png"
    MIME_WEBP -> "webp"
    "image/heic" -> "heic"
    "image/heif" -> "heif"
    else -> "jpg"
}

/**
 * 재편집 [새 앨범] 저장에서 앨범 이름 입력 칸의 기본값(프리필).
 *
 * `<기존 앨범명>_1` — 이미 있으면 `_2`, `_3`…을 붙인다.
 * 기존 앨범과 다른 이름이라야 용량 조절 폴더처럼 갤러리에서 합쳐 보이지 않는다.
 */
internal fun nextReeditAlbumName(albumName: String, takenNames: Set<String>): String {
    val base = albumName.trim().ifBlank { "앨범" }
    var suffix = 1
    while ("${base}_$suffix" in takenNames) suffix++
    return "${base}_$suffix"
}

internal const val MIME_JPEG = "image/jpeg"
internal const val MIME_PNG = "image/png"
internal const val MIME_WEBP = "image/webp"
