package com.photoeditor.app.data

import android.content.Context
import android.util.Log

/**
 * 앱 화면(MainActivity)이 Room DB에 편집 이력을 남길 때 쓰는 얇은 통로.
 *
 * 이 통로의 규칙:
 * - 무슨 일이 있어도 예외를 밖으로 던지지 않는다. DB 기록은 보조 작업이라
 *   사진 저장·이동·삭제 같은 실제 파일 작업을 절대 막지 않아야 한다.
 * - 호출은 Dispatchers.IO에서 한다(각 함수는 suspend이고, 부르는 쪽이 IO로 넘긴다).
 * - SQLite의 `IN (?, ?, ...)` 변수 개수 제한(999)을 넘지 않도록 URI 목록을 나눠 실행한다.
 *
 */
object EditHistoryStore {

    private const val TAG = "PhotoEditorDb"

    /** SQLite 변수 상한(999)보다 넉넉히 작게 잡는다. */
    internal const val MAX_URIS_PER_STATEMENT = 800

    private fun dao(context: Context): PhotoEditorDao =
        PhotoEditorDatabase.getInstance(context).photoEditorDao()

    /** [MAX_URIS_PER_STATEMENT] 개씩 잘라 준다. 빈 목록이면 아무것도 돌려주지 않는다. */
    internal fun <T> chunkedBatches(items: Collection<T>): List<List<T>> =
        if (items.isEmpty()) emptyList() else items.chunked(MAX_URIS_PER_STATEMENT)

    /** 편집본 한 건 기록. 같은 `editedUri`가 이미 있으면 대체된다. */
    suspend fun recordEditedPhoto(context: Context, entity: EditedPhotoEntity): Boolean =
        runCatching { dao(context).insertEditedPhoto(entity) }
            .onFailure { Log.w(TAG, "편집 이력 기록에 실패했습니다(사진 저장은 정상).", it) }
            .isSuccess

    /**
     * 편집본 URI로 그 편집본의 이력 행을 읽는다(재편집이 원본·레시피를 찾을 때).
     * 이력이 없거나 DB 오류면 null.
     */
    suspend fun findEditedPhoto(context: Context, editedUri: String): EditedPhotoEntity? {
        if (editedUri.isBlank()) return null
        return runCatching { dao(context).findByEditedUri(editedUri) }
            .onFailure { Log.w(TAG, "편집 이력을 읽지 못했습니다.", it) }
            .getOrNull()
    }

    /**
     * 재편집 [저장] 뒤 편집 설정(레시피)을 최신 상태로 바꾼다.
     * 편집본 파일을 같은 자리에서 교체했을 때 쓴다(URI·이름은 그대로).
     *
     * @return 실제로 바뀐 행이 있으면 true
     */
    suspend fun updateEditRecipe(
        context: Context,
        editedUri: String,
        editRecipeJson: String,
        updatedAt: Long = System.currentTimeMillis()
    ): Boolean = runCatching {
        dao(context).updateEditRecipe(editedUri, editRecipeJson, updatedAt) > 0
    }.onFailure {
        Log.w(TAG, "편집 설정 갱신에 실패했습니다(사진 저장은 정상).", it)
    }.getOrDefault(false)

    /**
     * 재편집 [저장]에서 편집본 파일이 새 URI로 바뀌었을 때, 이력 행을 새 파일로 옮긴다.
     *
     * @return 실제로 바뀐 행이 있으면 true
     */
    suspend fun replaceEditedCopy(
        context: Context,
        oldEditedUri: String,
        newEditedUri: String,
        newDisplayName: String,
        newRelativePath: String,
        editRecipeJson: String,
        updatedAt: Long = System.currentTimeMillis()
    ): Boolean = runCatching {
        dao(context).replaceEditedCopy(
            oldEditedUri = oldEditedUri,
            newEditedUri = newEditedUri,
            newDisplayName = newDisplayName,
            newEditedRelativePath = newRelativePath,
            editRecipeJson = editRecipeJson,
            updatedAt = updatedAt
        ) > 0
    }.onFailure {
        Log.w(TAG, "재편집 이력 경로 갱신에 실패했습니다(사진 저장은 정상).", it)
    }.getOrDefault(false)

    /** 휴지통 이동·복원·영구 삭제 때 편집본 상태를 바꾼다. 바뀐 행 수를 돌려준다. */
    suspend fun updateStatus(
        context: Context,
        editedUris: Collection<String>,
        status: String,
        updatedAt: Long = System.currentTimeMillis()
    ): Int {
        val uris = editedUris.filter { it.isNotBlank() }.distinct()
        var updated = 0
        for (batch in chunkedBatches(uris)) {
            val changed = runCatching {
                dao(context).updateStatusByEditedUris(batch, status, updatedAt)
            }
                .onFailure { Log.w(TAG, "편집 이력 상태($status) 갱신에 실패했습니다(파일 작업은 정상).", it) }
                .getOrDefault(0)
            updated += changed
        }
        return updated
    }

    /** 편집본 기록 행을 지운다. */
    suspend fun deleteRecords(context: Context, editedUris: Collection<String>): Int {
        val uris = editedUris.filter { it.isNotBlank() }.distinct()
        var deleted = 0
        for (batch in chunkedBatches(uris)) {
            val changed = runCatching { dao(context).deleteByEditedUris(batch) }
                .onFailure { Log.w(TAG, "편집 이력 삭제에 실패했습니다.", it) }
                .getOrDefault(0)
            deleted += changed
        }
        return deleted
    }

    /**
     * 앨범 이름을 바꾼 뒤: 그 폴더에 있던 편집본 경로와 ZIP 백업 이력의 앨범 경로·이름을 함께 바꾼다.
     */
    suspend fun renameAlbum(
        context: Context,
        oldRelativePath: String,
        newRelativePath: String,
        newAlbumName: String,
        updatedAt: Long = System.currentTimeMillis()
    ): Boolean = runCatching {
        val dao = dao(context)
        dao.updateEditedPhotoPath(oldRelativePath, newRelativePath, updatedAt)
        dao.updateBackupAlbumPath(oldRelativePath, newRelativePath, newAlbumName)
        true
    }.onFailure {
        Log.w(TAG, "앨범 이름 변경에 따른 이력 경로 갱신에 실패했습니다(이름 변경 자체는 정상).", it)
    }.getOrDefault(false)

    /**
     * 앨범을 병합한 뒤: 실제로 옮겨진 편집본들의 경로와, 병합된 앨범들의 ZIP 백업 이력을 새 앨범으로 맞춘다.
     *
     * @param movedUris 병합으로 새 앨범에 들어간 사진들의 MediaStore URI (편집본 URI와 같은 문자열 비교)
     * @param sourceAlbumPaths 병합되어 없어진 앨범 폴더들
     */
    suspend fun mergeAlbums(
        context: Context,
        movedUris: Collection<String>,
        sourceAlbumPaths: Collection<String>,
        newRelativePath: String,
        newAlbumName: String,
        updatedAt: Long = System.currentTimeMillis()
    ): Boolean = runCatching {
        val dao = dao(context)
        val uris = movedUris.filter { it.isNotBlank() }.distinct()
        for (batch in chunkedBatches(uris)) {
            dao.updateEditedPhotoPathByUris(batch, newRelativePath, updatedAt)
        }
        sourceAlbumPaths
            .filter { it.isNotBlank() && it != newRelativePath }
            .distinct()
            .forEach { oldPath ->
                dao.updateBackupAlbumPath(oldPath, newRelativePath, newAlbumName)
            }
        true
    }.onFailure {
        Log.w(TAG, "앨범 병합에 따른 이력 경로 갱신에 실패했습니다(병합 자체는 정상).", it)
    }.getOrDefault(false)

    /**
     * 선택한 편집 앨범(경로)들에 속한 ACTIVE 편집본을 "원본 정리" 계산용으로 읽는다.
     *
     * 읽기 전용이며, DB 오류는 빈 목록으로 삼킨다(화면은 "정리할 원본 없음"으로 안내한다).
     * 끝 `/`가 빠진 예전 기록까지 놓치지 않도록 부르는 쪽에서 두 표기를 모두 넘긴다.
     */
    internal suspend fun activeEditsForAlbums(
        context: Context,
        albumRelativePaths: Collection<String>
    ): List<CleanupEdit> {
        val paths = albumRelativePaths.filter { it.isNotBlank() }.distinct()
        if (paths.isEmpty()) return emptyList()
        val result = mutableListOf<CleanupEdit>()
        for (batch in chunkedBatches(paths)) {
            val rows = runCatching { dao(context).getActiveEditedPhotosByAlbumPaths(batch) }
                .onFailure { Log.w(TAG, "원본 정리 대상 편집본을 읽지 못했습니다.", it) }
                .getOrDefault(emptyList())
            rows.mapTo(result) { entity ->
                CleanupEdit(
                    editedUri = entity.editedUri,
                    originalUri = entity.originalUri,
                    originalRelativePath = entity.originalRelativePath,
                    editedRelativePath = entity.editedRelativePath
                )
            }
        }
        return result
    }

    /** 완료한 ZIP 백업 이력 한 건. */
    suspend fun recordBackup(context: Context, entity: BackupHistoryEntity): Boolean =
        runCatching { dao(context).insertBackupHistory(entity) }
            .onFailure { Log.w(TAG, "백업 이력 기록에 실패했습니다.", it) }
            .isSuccess

    /** 앨범의 가장 최근 ZIP 백업 이력(없으면 null). */
    suspend fun latestBackupForAlbum(context: Context, albumRelativePath: String): BackupHistoryEntity? =
        runCatching { dao(context).getLatestBackupForAlbum(albumRelativePath) }
            .onFailure { Log.w(TAG, "백업 이력을 읽지 못했습니다.", it) }
            .getOrNull()

    suspend fun readBackupHistory(context: Context): List<BackupHistoryEntity> =
        dao(context).getAllBackupHistory()
}
