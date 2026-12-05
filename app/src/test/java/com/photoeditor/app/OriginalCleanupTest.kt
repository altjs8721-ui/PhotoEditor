package com.photoeditor.app

import com.photoeditor.app.data.CleanupCandidates
import com.photoeditor.app.data.CleanupEdit
import com.photoeditor.app.data.ORIGINAL_CLEANUP_EMPTY_MESSAGE
import com.photoeditor.app.data.isPhotoEditorOwnedPath
import com.photoeditor.app.data.isPhotoEditorOwnedUri
import com.photoeditor.app.data.normalizeAlbumPath
import com.photoeditor.app.data.originalCleanupAlbumLabel
import com.photoeditor.app.data.originalCleanupSuccessMessage
import com.photoeditor.app.data.planCleanupCandidates
import com.photoeditor.app.data.resolveCleanupPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "원본 정리"의 순수 로직 확인. 편집 앨범에서 ACTIVE 편집본의 원본만 모아
 * 중복 제거 → 앱 폴더(편집본) 제외 → 기기 대조 → 용량 합산까지 규칙을 고정한다.
 * (Room 조회와 시스템 휴지통 요청은 안드로이드 런타임이 필요해 단위 테스트에서 제외한다.)
 */
class OriginalCleanupTest {

    private val albumA = "Pictures/PhotoEditor/2026-12-05 부산/"
    private val albumB = "Pictures/PhotoEditor/2026-12-04 후쿠오카/"

    private fun edit(original: String, album: String = albumA, originalPath: String = "DCIM/Camera/") =
        CleanupEdit(
            editedUri = "content://media/external/images/media/${original.hashCode().toUInt()}",
            originalUri = original,
            originalRelativePath = originalPath,
            editedRelativePath = album
        )

    private fun uri(id: Long) = "content://media/external/images/media/$id"

    @Test
    fun sameOriginalWithSeveralEditsCountsOnce() {
        // 같은 원본으로 편집본을 세 장 만들었어도 원본은 한 장만 정리 대상이다.
        val edits = listOf(edit(uri(1)), edit(uri(1)), edit(uri(1)))
        val candidates = planCleanupCandidates(listOf(albumA), edits)

        assertEquals(listOf(uri(1)), candidates.originalUris)
        assertEquals(3, candidates.keptEditCount)
        assertEquals(0, candidates.skippedOwnedEdits)
    }

    @Test
    fun candidatesKeepFirstSeenOrderAndDistinctUris() {
        val edits = listOf(edit(uri(7)), edit(uri(3)), edit(uri(7)), edit(uri(5)))
        assertEquals(
            listOf(uri(7), uri(3), uri(5)),
            planCleanupCandidates(listOf(albumA), edits).originalUris
        )
    }

    @Test
    fun onlyselectedAlbumsAreCleaned() {
        val edits = listOf(
            edit(uri(1), albumA),
            edit(uri(2), albumB),
            edit(uri(3), albumB)
        )
        val candidates = planCleanupCandidates(listOf(albumA), edits)

        assertEquals(listOf(uri(1)), candidates.originalUris)
        // 유지되는 편집본 수도 선택한 앨범 것만 센다.
        assertEquals(1, candidates.keptEditCount)

        assertEquals(
            listOf(uri(1), uri(2), uri(3)),
            planCleanupCandidates(listOf(albumA, albumB), edits).originalUris
        )
    }

    @Test
    fun albumPathsAreComparedWithoutTrailingSlash() {
        // 앨범 목록은 끝 `/`가 붙은 경로를 주지만, 예전 기록이 빠져 있어도 같은 앨범으로 본다.
        val edits = listOf(edit(uri(1), album = "Pictures/PhotoEditor/2026-12-05 부산"))
        val candidates = planCleanupCandidates(listOf(albumA), edits)

        assertEquals(listOf(uri(1)), candidates.originalUris)
        assertEquals(1, candidates.keptEditCount)
    }

    @Test
    fun editedCopyInsidePhotoEditorFolderIsNeverCleaned() {
        // 편집본을 원본으로 가리키는 기록(재편집)이 있으면 그 URI는 정리 대상에서 뺀다.
        val edits = listOf(
            edit(uri(10), originalPath = "Pictures/PhotoEditor/2026-12-05 부산/"),
            edit(uri(11), originalPath = "DCIM/Camera/")
        )
        val candidates = planCleanupCandidates(listOf(albumA), edits)

        assertEquals(listOf(uri(11)), candidates.originalUris)
        assertEquals(1, candidates.skippedOwnedEdits)
        assertEquals(2, candidates.keptEditCount)
    }

    @Test
    fun photoEditorUriStringIsAlsoExcluded() {
        // RELATIVE_PATH가 비어 있어도 URI 문자열이 앱 폴더를 가리키면 제외한다.
        val edits = listOf(
            edit(
                original = "content://media/external/images/media/42?path=Pictures/PhotoEditor/2026-12-05%20부산/x.jpg",
                originalPath = ""
            ),
            edit(uri(43), originalPath = "")
        )
        val candidates = planCleanupCandidates(listOf(albumA), edits)

        assertEquals(listOf(uri(43)), candidates.originalUris)
        assertEquals(1, candidates.skippedOwnedEdits)
    }

    @Test
    fun ownedPathAndUriHelpersIgnoreBlankInput() {
        assertFalse(isPhotoEditorOwnedPath(""))
        assertFalse(isPhotoEditorOwnedPath("DCIM/Camera/"))
        assertTrue(isPhotoEditorOwnedPath("Pictures/PhotoEditor/앨범/"))
        assertTrue(isPhotoEditorOwnedPath("pictures/photoeditor/앨범/"))

        assertFalse(isPhotoEditorOwnedUri(""))
        assertFalse(isPhotoEditorOwnedUri(uri(1)))
        assertTrue(isPhotoEditorOwnedUri("file:///storage/emulated/0/Pictures/PhotoEditor/a/b.jpg"))
        assertTrue(isPhotoEditorOwnedUri("content://x?p=Pictures%2FPhotoEditor%2Fb.jpg"))
    }

    @Test
    fun normalizeAlbumPathAddsTrailingSlashAndDefaultsBlankToEditFolder() {
        assertEquals("Pictures/PhotoEditor/", normalizeAlbumPath(""))
        assertEquals("Pictures/PhotoEditor/앨범/", normalizeAlbumPath("Pictures/PhotoEditor/앨범"))
        assertEquals("Pictures/PhotoEditor/앨범/", normalizeAlbumPath(" Pictures/PhotoEditor/앨범/ "))
        assertEquals("Pictures/PhotoEditor/앨범/", normalizeAlbumPath("Pictures\\PhotoEditor\\앨범"))
    }

    @Test
    fun originalsMissingFromTheDeviceAreDropped() {
        // 이력에는 남아 있지만 이미 기기에 없는 원본은 대상에서 빼고 수만 센다.
        val edits = listOf(edit(uri(1)), edit(uri(2)), edit(uri(3)))
        val candidates = planCleanupCandidates(listOf(albumA), edits)
        val plan = resolveCleanupPlan(
            candidates = candidates,
            existingOriginalUris = setOf(uri(1), uri(3))
        )

        assertEquals(listOf(uri(1), uri(3)), plan.originalUris)
        assertEquals(2, plan.count)
        assertEquals(1, plan.missingOriginalCount)
        assertEquals(3, plan.keptEditCount)
        assertFalse(plan.isEmpty)
    }

    @Test
    fun totalBytesSumsOnlyExistingOriginals() {
        val edits = listOf(edit(uri(1)), edit(uri(2)), edit(uri(3)))
        val plan = resolveCleanupPlan(
            candidates = planCleanupCandidates(listOf(albumA), edits),
            existingOriginalUris = setOf(uri(1), uri(2), uri(3)),
            sizesByUri = mapOf(uri(1) to 1_000_000L, uri(2) to 2_500_000L)
        )
        // 크기를 모르는 파일은 0으로 더한다(임의의 수치를 만들지 않는다).
        assertEquals(3_500_000L, plan.totalBytes)
        assertEquals(0, plan.missingOriginalCount)
    }

    @Test
    fun negativeSizeIsIgnored() {
        val plan = resolveCleanupPlan(
            candidates = CleanupCandidates(listOf(uri(1)), keptEditCount = 1, skippedOwnedEdits = 0),
            existingOriginalUris = setOf(uri(1)),
            sizesByUri = mapOf(uri(1) to -5L)
        )
        assertEquals(0L, plan.totalBytes)
    }

    @Test
    fun emptyCandidatesStayEmptyAfterResolution() {
        val plan = resolveCleanupPlan(
            candidates = CleanupCandidates(emptyList(), keptEditCount = 0, skippedOwnedEdits = 0),
            existingOriginalUris = setOf(uri(1))
        )
        assertTrue(plan.isEmpty)
        assertEquals(0, plan.count)
        assertEquals(0L, plan.totalBytes)
    }

    @Test
    fun noActiveEditsMeansNothingToClean() {
        val candidates = planCleanupCandidates(listOf(albumA), emptyList())
        assertTrue(candidates.isEmpty)
        assertEquals(0, candidates.keptEditCount)
        assertEquals("정리할 수 있는 연결된 원본 사진이 없습니다.", ORIGINAL_CLEANUP_EMPTY_MESSAGE)
    }

    @Test
    fun dialogLabelsFollowTheAlbumCount() {
        assertEquals("2026-12-05 부산", originalCleanupAlbumLabel(listOf("2026-12-05 부산")))
        assertEquals("선택한 3개 앨범", originalCleanupAlbumLabel(listOf("가", "나", "다")))
        assertEquals("선택한 앨범", originalCleanupAlbumLabel(emptyList()))
    }

    @Test
    fun successMessageUsesTheMovedCount() {
        assertEquals("원본 12장을 휴지통으로 옮겼습니다.", originalCleanupSuccessMessage(12))
    }
}
