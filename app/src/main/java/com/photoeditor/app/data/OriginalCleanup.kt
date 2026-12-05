package com.photoeditor.app.data

/**
 * 편집이 끝난 앨범에서 "연결된 원본 사진만" 골라 시스템 휴지통으로 보낼 대상을 고르는 순수 로직.
 *
 * 화면(MainActivity)과 MediaStore·Room에서 떼어 두어 JVM 단위 테스트로 규칙을 고정한다.
 * 규칙은 세 단계다.
 *
 * 1) [planCleanupCandidates] — 선택한 앨범들의 ACTIVE 편집본에서 `originalUri`만 뽑는다.
 *    - 같은 원본으로 편집본을 여러 장 만들었어도 원본은 한 장이므로 `distinct`.
 *    - 편집본 자체를 원본으로 가리키는 기록(앱 폴더 `Pictures/PhotoEditor/` 내부 경로)은
 *      정리 대상에서 뺀다. 편집본을 지워 버리는 사고를 막는 안전장치다.
 * 2) [resolveCleanupPlan] — 지금 기기에 실제로 남아 있는 사진 목록과 대조한다.
 *    이력에는 있는데 기기에서 찾지 못한 원본(이미 지운 사진, 접근 불가)은 대상에서 빼고
 *    [OriginalCleanupPlan.missingOriginalCount]로만 세어 둔다.
 * 3) 용량은 기기에서 읽은 실제 파일 크기를 더한다(모르는 값은 0).
 */

/** 앱이 만든 편집본·용량조절본이 사는 폴더. 이 안의 파일은 "원본"으로 쓰지 않는다. */
internal const val PHOTO_EDITOR_RELATIVE_ROOT = "Pictures/PhotoEditor/"

/** 정리할 원본이 하나도 없을 때 화면에 띄우는 안내. */
internal const val ORIGINAL_CLEANUP_EMPTY_MESSAGE = "정리할 수 있는 연결된 원본 사진이 없습니다."

/** 정리 실행이 끝난 뒤 띄우는 안내. */
internal fun originalCleanupSuccessMessage(count: Int): String = "원본 ${count}장을 휴지통으로 옮겼습니다."

/** 확인 팝업 첫 줄에 쓰는 앨범 표기. 1개면 앨범명, 여러 개면 "선택한 N개 앨범". */
internal fun originalCleanupAlbumLabel(albumNames: List<String>): String = when (albumNames.size) {
    0 -> "선택한 앨범"
    1 -> albumNames.first()
    else -> "선택한 ${albumNames.size}개 앨범"
}

/** 편집 이력 한 건 중 원본 정리에 필요한 값만 담는다. */
internal data class CleanupEdit(
    val editedUri: String,
    val originalUri: String,
    /** 원본의 RELATIVE_PATH (예: DCIM/Camera/). 비어 있을 수 있다. */
    val originalRelativePath: String = "",
    /** 편집본의 RELATIVE_PATH (예: Pictures/PhotoEditor/2026-12-05 부산/) */
    val editedRelativePath: String = ""
)

/** 기기 조회 전 후보 목록. */
internal data class CleanupCandidates(
    /** 중복 제거·앱 폴더 제외까지 끝난 원본 URI (처음 나온 순서 유지) */
    val originalUris: List<String>,
    /** 선택한 앨범의 ACTIVE 편집본 수 = 정리 후에도 그대로 남는 편집본 수 */
    val keptEditCount: Int,
    /** 편집본 자체를 원본으로 가리켜 제외한 기록 수(안전장치가 걸린 수) */
    val skippedOwnedEdits: Int
) {
    val isEmpty: Boolean get() = originalUris.isEmpty()
}

/** 기기 대조까지 끝난 최종 정리 계획. */
internal data class OriginalCleanupPlan(
    /** 실제로 존재하고 휴지통으로 옮길 수 있는 원본 URI */
    val originalUris: List<String>,
    /** 정리로 확보되는 용량(바이트). 크기를 읽지 못한 파일은 0으로 더한다. */
    val totalBytes: Long,
    val keptEditCount: Int,
    val skippedOwnedEdits: Int,
    /** 이력에는 있는데 기기에서 찾지 못한 원본 수 */
    val missingOriginalCount: Int
) {
    val count: Int get() = originalUris.size
    val isEmpty: Boolean get() = originalUris.isEmpty()
}

/** 앨범 경로 표기를 하나로 맞춘다. 빈 값은 기본 편집 폴더, 끝에는 항상 `/`. */
internal fun normalizeAlbumPath(path: String): String {
    val trimmed = path.trim().replace('\\', '/')
    if (trimmed.isEmpty()) return PHOTO_EDITOR_RELATIVE_ROOT
    return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
}

/** RELATIVE_PATH가 앱 폴더(`Pictures/PhotoEditor/`) 안을 가리키는지. */
internal fun isPhotoEditorOwnedPath(relativePath: String): Boolean {
    val normalized = relativePath.trim().replace('\\', '/').lowercase()
    if (normalized.isEmpty()) return false
    return normalized.startsWith(PHOTO_EDITOR_RELATIVE_ROOT.lowercase())
}

/** URI 문자열이 앱 폴더 안의 파일을 가리키는지(경로가 그대로 들어 있는 경우의 보조 검사). */
internal fun isPhotoEditorOwnedUri(uri: String): Boolean {
    val raw = uri.trim().lowercase()
    if (raw.isEmpty()) return false
    val needle = PHOTO_EDITOR_RELATIVE_ROOT.lowercase()
    return raw.contains(needle) || raw.contains(needle.replace("/", "%2f"))
}

/**
 * 선택한 앨범들의 편집 이력에서 정리 대상 원본 후보를 고른다.
 *
 * @param albumPaths 선택한 편집 앨범 경로들(끝 `/` 유무는 상관없다)
 * @param edits 그 앨범들의 ACTIVE 편집본(이미 `status = ACTIVE`로 조회한 값)
 */
internal fun planCleanupCandidates(
    albumPaths: Collection<String>,
    edits: List<CleanupEdit>
): CleanupCandidates {
    val selected = albumPaths.map { normalizeAlbumPath(it) }.toSet()
    val inSelectedAlbums = edits.filter { normalizeAlbumPath(it.editedRelativePath) in selected }
    val originals = LinkedHashSet<String>()
    var skippedOwned = 0
    for (edit in inSelectedAlbums) {
        val uri = edit.originalUri.trim()
        if (uri.isEmpty()) continue
        if (isPhotoEditorOwnedUri(uri) || isPhotoEditorOwnedPath(edit.originalRelativePath)) {
            // 편집본 자체를 원본으로 가리키는 기록은 지우면 편집본이 사라진다.
            skippedOwned++
            continue
        }
        originals.add(uri)
    }
    return CleanupCandidates(
        originalUris = originals.toList(),
        keptEditCount = inSelectedAlbums.size,
        skippedOwnedEdits = skippedOwned
    )
}

/**
 * 기기에 실제로 남아 있는 사진 목록으로 후보를 걸러 최종 계획을 만든다.
 *
 * @param existingOriginalUris 지금 기기에서 접근 가능하고 휴지통에 없는 사진들의 URI
 * @param sizesByUri 원본 URI → 파일 크기(바이트)
 */
internal fun resolveCleanupPlan(
    candidates: CleanupCandidates,
    existingOriginalUris: Set<String>,
    sizesByUri: Map<String, Long> = emptyMap()
): OriginalCleanupPlan {
    val present = candidates.originalUris.filter { it in existingOriginalUris }
    val totalBytes = present.sumOf { uri -> (sizesByUri[uri] ?: 0L).coerceAtLeast(0L) }
    return OriginalCleanupPlan(
        originalUris = present,
        totalBytes = totalBytes,
        keptEditCount = candidates.keptEditCount,
        skippedOwnedEdits = candidates.skippedOwnedEdits,
        missingOriginalCount = candidates.originalUris.size - present.size
    )
}
