package com.photoeditor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 백업 화면의 순수 계산 부분(백업 이력 상태 아이콘, 백업 폴더 바로가기 대상)을 확인한다.
 * (실제 폴더 열기 Intent는 기기 파일 앱이 필요해 단위 테스트에서 제외한다.)
 */
class BackupScreenTest {

    @Test
    fun historyStatusIconTellsWhetherTheZipIsStillThere() {
        // ZIP이 남아 있으면 archive(올리브), 파일이 없어졌으면 archive-x(회색).
        assertEquals("archive", backupHistoryStatusIcon(hasFile = true))
        assertEquals("archive-x", backupHistoryStatusIcon(hasFile = false))
        assertTrue(LucideIcons.has(backupHistoryStatusIcon(hasFile = true)))
        assertTrue(LucideIcons.has(backupHistoryStatusIcon(hasFile = false)))
    }

    @Test
    fun folderShortcutPointsAtTheBackupFolder() {
        // ZIP은 Download/PhotoEditor/Backups에 쌓인다. 바로가기도 같은 폴더를 가리켜야 한다.
        assertEquals("primary:Download/PhotoEditor/Backups", BACKUP_FOLDER_DOCUMENT_ID)
        assertEquals("com.android.externalstorage.documents", BACKUP_FOLDER_AUTHORITY)
        assertEquals("vnd.android.document/directory", BACKUP_FOLDER_MIME)
        // DocumentsContract 문서 ID는 볼륨:경로 모양이고 앞에 "/"가 붙지 않는다.
        assertFalse(BACKUP_FOLDER_DOCUMENT_ID.startsWith("/"))
        assertTrue(BACKUP_FOLDER_DOCUMENT_ID.startsWith("primary:"))
        assertTrue(BACKUP_FOLDER_DOCUMENT_ID.endsWith("/Backups"))
    }
}
