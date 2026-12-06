package com.photoeditor.app

import com.photoeditor.app.data.albumFolderToClean
import com.photoeditor.app.data.deleteEmptyAlbumFolder
import com.photoeditor.app.data.deleteEmptyAlbumFolders
import com.photoeditor.app.data.deleteEmptyDirectory
import com.photoeditor.app.data.normalizeAlbumFolderPath
import com.photoeditor.app.data.sweepEmptyAlbumFolders
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * 병합·이름 변경 뒤 남는 빈 앨범 폴더 정리 규칙 확인.
 * 임시 폴더를 기기 저장소 루트로 삼아 실제 파일 생성·삭제로 검사한다.
 */
class EmptyAlbumCleanupTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var storageRoot: File

    private fun setUpStorage(): File = temporaryFolder.newFolder("storage").also { storageRoot = it }

    /** 기기 저장소에 앨범 폴더와 그 안의 파일들을 만든다. */
    private fun album(relativePath: String, vararg files: String): File {
        val dir = File(storageRoot, relativePath)
        assertTrue("폴더 생성 실패: $relativePath", dir.mkdirs() || dir.isDirectory)
        for (name in files) {
            if (name.endsWith("/")) {
                File(dir, name).mkdirs()
            } else {
                File(dir, name).writeText("x")
            }
        }
        return dir
    }

    // ---- 경로 판정 ----

    @Test
    fun editAlbumFolderIsCleanable() {
        assertEquals(
            "Pictures/PhotoEditor/2026-12-01 후쿠오카/",
            albumFolderToClean("Pictures/PhotoEditor/2026-12-01 후쿠오카/")
        )
        // 끝 슬래시가 없어도 같은 폴더로 본다.
        assertEquals(
            "Pictures/PhotoEditor/2026-12-01 후쿠오카/",
            albumFolderToClean("Pictures/PhotoEditor/2026-12-01 후쿠오카")
        )
    }

    @Test
    fun uploadAlbumFolderIsCleanable() {
        assertEquals(
            "Pictures/PhotoEditor/Upload/부산 압축/",
            albumFolderToClean("Pictures/PhotoEditor/Upload/부산 압축/")
        )
    }

    @Test
    fun rootFoldersAreNeverCleanable() {
        assertNull(albumFolderToClean("Pictures/PhotoEditor/"))
        assertNull(albumFolderToClean("Pictures/PhotoEditor"))
        assertNull(albumFolderToClean("Pictures/PhotoEditor/Upload/"))
        assertNull(albumFolderToClean("Pictures/PhotoEditor/Upload"))
        // 슬래시가 겹쳐도 같은 루트다.
        assertNull(albumFolderToClean("Pictures/PhotoEditor//"))
    }

    @Test
    fun foldersOutsideAppAreNotCleanable() {
        assertNull(albumFolderToClean("DCIM/Camera/"))
        assertNull(albumFolderToClean("Pictures/PhotoEditorBackup/"))
        assertNull(albumFolderToClean("Pictures/"))
        assertNull(albumFolderToClean(""))
        assertNull(albumFolderToClean("   "))
        assertNull(albumFolderToClean(null))
    }

    @Test
    fun parentTraversalIsRejected() {
        assertNull(albumFolderToClean("Pictures/PhotoEditor/../../DCIM/Camera/"))
        assertNull(normalizeAlbumFolderPath("Pictures/../Pictures/PhotoEditor/x/"))
        assertFalse(deleteEmptyAlbumFolder(setUpStorage(), "Pictures/PhotoEditor/../../DCIM/Camera/"))
    }

    @Test
    fun pathIsNormalizedWithOneTrailingSlash() {
        assertEquals("Pictures/PhotoEditor/a/", normalizeAlbumFolderPath(" Pictures\\PhotoEditor\\a "))
        assertEquals("Pictures/PhotoEditor/a/", normalizeAlbumFolderPath("Pictures/PhotoEditor/a//"))
        assertEquals("Pictures/PhotoEditor/a/", normalizeAlbumFolderPath("Pictures/./PhotoEditor/a/"))
    }

    // ---- 실제 삭제 ----

    @Test
    fun emptyAlbumFolderIsDeleted() {
        setUpStorage()
        val dir = album("Pictures/PhotoEditor/2026-12-01 후쿠오카/")

        assertTrue(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/2026-12-01 후쿠오카/"))
        assertFalse(dir.exists())
        // 루트 폴더는 그대로 남는다.
        assertTrue(File(storageRoot, "Pictures/PhotoEditor/").isDirectory)
    }

    @Test
    fun emptyUploadAlbumFolderIsDeleted() {
        setUpStorage()
        val dir = album("Pictures/PhotoEditor/Upload/부산 압축/")

        assertTrue(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/Upload/부산 압축/"))
        assertFalse(dir.exists())
        assertTrue(File(storageRoot, "Pictures/PhotoEditor/Upload/").isDirectory)
    }

    @Test
    fun folderWithHiddenTrashedFileIsKept() {
        setUpStorage()
        val dir = album("Pictures/PhotoEditor/휴지통 대기/", ".trashed-1730000000-IMG_0001.jpg")

        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/휴지통 대기/"))
        assertTrue(dir.isDirectory)
    }

    @Test
    fun folderWithPendingFileIsKept() {
        setUpStorage()
        val dir = album("Pictures/PhotoEditor/쓰는 중/", ".pending-1730000000-IMG_0002.jpg")

        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/쓰는 중/"))
        assertTrue(dir.isDirectory)
    }

    @Test
    fun folderWithAnyFileIsKept() {
        setUpStorage()
        val dir = album("Pictures/PhotoEditor/남은 사진/", "IMG_0003.jpg", ".nomedia")

        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/남은 사진/"))
        assertTrue(dir.isDirectory)
    }

    @Test
    fun folderWithSubFolderIsKept() {
        setUpStorage()
        val dir = album("Pictures/PhotoEditor/하위 있음/", "2026-12-02/")

        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/하위 있음/"))
        assertTrue(dir.isDirectory)
    }

    @Test
    fun emptyRootFoldersAreNeverDeleted() {
        setUpStorage()
        album("Pictures/PhotoEditor/")
        album("Pictures/PhotoEditor/Upload/")

        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/"))
        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/Upload/"))
        assertTrue(File(storageRoot, "Pictures/PhotoEditor/").isDirectory)
        assertTrue(File(storageRoot, "Pictures/PhotoEditor/Upload/").isDirectory)
    }

    @Test
    fun nonEmptyRootIsNeverDeletedEvenWhenItOnlyHoldsTheUploadFolder() {
        setUpStorage()
        album("Pictures/PhotoEditor/")
        album("Pictures/PhotoEditor/Upload/2026-12-01/")

        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/"))
        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/Upload/"))
    }

    @Test
    fun deletedFolderThatIsAlreadyGoneReportsFalse() {
        setUpStorage()
        album("Pictures/PhotoEditor/")

        assertFalse(deleteEmptyAlbumFolder(storageRoot, "Pictures/PhotoEditor/없는 앨범/"))
    }

    @Test
    fun regularFileIsNotDeletedAsDirectory() {
        setUpStorage()
        val dir = album("Pictures/PhotoEditor/")
        val file = File(dir, "메모.txt").apply { writeText("x") }

        assertFalse(deleteEmptyDirectory(file))
        assertTrue(file.exists())
    }

    @Test
    fun batchDeletesOnlyEmptyAlbumsAndKeepsOrder() {
        setUpStorage()
        val empty1 = album("Pictures/PhotoEditor/2026-12-01 후쿠오카/")
        val empty2 = album("Pictures/PhotoEditor/Upload/부산/")
        val kept = album("Pictures/PhotoEditor/2026-12-02 대구/", ".trashed-1-a.jpg")

        val deleted = deleteEmptyAlbumFolders(
            storageRoot,
            listOf(
                "Pictures/PhotoEditor/2026-12-02 대구/",
                "Pictures/PhotoEditor/2026-12-01 후쿠오카/",
                "Pictures/PhotoEditor/Upload/부산/",
                "Pictures/PhotoEditor/2026-12-01 후쿠오카/",
                "Pictures/PhotoEditor/"
            )
        )

        assertEquals(
            listOf(
                "Pictures/PhotoEditor/2026-12-01 후쿠오카/",
                "Pictures/PhotoEditor/Upload/부산/"
            ),
            deleted
        )
        assertFalse(empty1.exists())
        assertFalse(empty2.exists())
        assertTrue(kept.isDirectory)
        assertTrue(File(storageRoot, "Pictures/PhotoEditor/").isDirectory)
    }

    // ---- 직계 빈 폴더 정리 ----

    @Test
    fun sweepDeletesEmptyChildrenAndKeepsListedOnes() {
        setUpStorage()
        val leftover = album("Pictures/PhotoEditor/예전 병합 원본/")
        val kept = album("Pictures/PhotoEditor/지금 앨범/", "IMG_0001.jpg")
        val newlyMade = album("Pictures/PhotoEditor/방금 만든 빈 폴더/")
        val uploadLeftover = album("Pictures/PhotoEditor/Upload/예전 압축 원본/")
        val nested = album("Pictures/PhotoEditor/하위 폴더 있음/", "안쪽/")

        val deleted = sweepEmptyAlbumFolders(
            storageRoot,
            keepPaths = listOf("Pictures/PhotoEditor/방금 만든 빈 폴더/")
        )

        assertEquals(
            setOf(
                "Pictures/PhotoEditor/예전 병합 원본/",
                "Pictures/PhotoEditor/Upload/예전 압축 원본/"
            ),
            deleted.toSet()
        )
        assertEquals(2, deleted.size)
        assertFalse(leftover.exists())
        assertFalse(uploadLeftover.exists())
        assertTrue(kept.isDirectory)
        assertTrue(newlyMade.isDirectory)
        assertTrue(nested.isDirectory)
        // 루트와 Upload 루트는 남는다.
        assertTrue(File(storageRoot, "Pictures/PhotoEditor/").isDirectory)
        assertTrue(File(storageRoot, "Pictures/PhotoEditor/Upload/").isDirectory)
    }

    @Test
    fun sweepIgnoresMissingRoots() {
        setUpStorage()

        assertEquals(emptyList<String>(), sweepEmptyAlbumFolders(storageRoot, emptyList()))
    }

    @Test
    fun sweepDoesNotTouchFilesAtRoot() {
        setUpStorage()
        val root = album("Pictures/PhotoEditor/")
        val file = File(root, ".nomedia").apply { writeText("x") }

        sweepEmptyAlbumFolders(storageRoot, emptyList())

        assertTrue(file.exists())
        assertTrue(root.isDirectory)
    }

    @Test
    fun deleteEmptyAlbumFolderAcceptsFileArgumentForUnitTest() {
        setUpStorage()
        val dir = album("Pictures/PhotoEditor/빈 앨범/")

        assertTrue(deleteEmptyAlbumFolder(storageRoot, dir.absolutePath.removePrefix(storageRoot.absolutePath)))
        assertFalse(dir.exists())
    }
}
