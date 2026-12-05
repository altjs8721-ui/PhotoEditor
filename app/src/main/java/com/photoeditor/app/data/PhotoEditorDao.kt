package com.photoeditor.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PhotoEditorDao {

    // ---- 편집본 기록 ----

    /**
     * 편집본 한 건을 기록한다. `editedUri`가 이미 있으면 그 행을 대체한다.
     * @return 새 행의 id (대체된 경우 기존 id 대신 새 id)
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEditedPhoto(entity: EditedPhotoEntity): Long

    @Query("SELECT * FROM edited_photos WHERE editedUri = :uri LIMIT 1")
    suspend fun findByEditedUri(uri: String): EditedPhotoEntity?

    /** 원본 URI로 그 원본에서 만든, 아직 살아 있는(ACTIVE) 편집본을 최신순으로 찾는다. */
    @Query(
        "SELECT * FROM edited_photos WHERE originalUri = :uri AND status = :status " +
            "ORDER BY createdAt DESC"
    )
    suspend fun findActiveByOriginalUri(uri: String, status: String = PhotoStatus.ACTIVE): List<EditedPhotoEntity>

    @Query("SELECT * FROM edited_photos WHERE status = :status ORDER BY createdAt DESC")
    suspend fun getAllActiveEditedPhotos(status: String = PhotoStatus.ACTIVE): List<EditedPhotoEntity>

    /**
     * 선택한 편집 앨범 경로들에 속한, 아직 살아 있는(ACTIVE) 편집본.
     * "원본 정리"가 이 목록에서 `originalUri`를 모아 정리 대상을 계산한다.
     */
    @Query(
        "SELECT * FROM edited_photos WHERE status = :status " +
            "AND editedRelativePath IN (:albumPaths) ORDER BY createdAt DESC"
    )
    suspend fun getActiveEditedPhotosByAlbumPaths(
        albumPaths: List<String>,
        status: String = PhotoStatus.ACTIVE
    ): List<EditedPhotoEntity>

    /**
     * 앨범 이름 변경처럼 폴더 하나가 통째로 새 경로로 옮겨졌을 때,
     * 그 폴더에 있던 편집본들의 `editedRelativePath`를 한 번에 바꾼다.
     */
    @Query(
        "UPDATE edited_photos SET editedRelativePath = :newRelativePath, updatedAt = :updatedAt " +
            "WHERE editedRelativePath = :oldRelativePath"
    )
    suspend fun updateEditedPhotoPath(
        oldRelativePath: String,
        newRelativePath: String,
        updatedAt: Long
    ): Int

    /** URI 하나의 편집본 경로만 바꾼다(단건 갱신). */
    @Query(
        "UPDATE edited_photos SET editedRelativePath = :newRelativePath, updatedAt = :updatedAt " +
            "WHERE editedUri = :editedUri"
    )
    suspend fun updateEditedPhotoPathByUri(
        editedUri: String,
        newRelativePath: String,
        updatedAt: Long
    ): Int

    /**
     * 앨범 병합처럼 여러 폴더의 사진이 새 폴더로 모였을 때,
     * 실제로 옮겨진 편집본 URI들의 경로만 새 병합 앨범 경로로 바꾼다.
     */
    @Query(
        "UPDATE edited_photos SET editedRelativePath = :newRelativePath, updatedAt = :updatedAt " +
            "WHERE editedUri IN (:editedUris)"
    )
    suspend fun updateEditedPhotoPathByUris(
        editedUris: List<String>,
        newRelativePath: String,
        updatedAt: Long
    ): Int

    /** 휴지통 이동/복원/영구 삭제 시 상태를 한 번에 바꾼다. */
    @Query(
        "UPDATE edited_photos SET status = :status, updatedAt = :updatedAt " +
            "WHERE editedUri IN (:editedUris)"
    )
    suspend fun updateStatusByEditedUris(
        editedUris: List<String>,
        status: String,
        updatedAt: Long
    ): Int

    /**
     * 재편집 [저장] 후 편집 설정만 갱신한다.
     * 파일을 같은 자리(같은 URI)에서 교체했을 때 쓴다.
     */
    @Query(
        "UPDATE edited_photos SET editRecipeJson = :editRecipeJson, updatedAt = :updatedAt " +
            "WHERE editedUri = :editedUri"
    )
    suspend fun updateEditRecipe(
        editedUri: String,
        editRecipeJson: String,
        updatedAt: Long
    ): Int

    /**
     * 재편집 [저장] 후 편집본 행을 새 파일로 옮긴다.
     * 같은 앨범에 새 편집본 파일을 만들어 기존 파일을 교체했을 때(URI·이름이 바뀐 경우) 쓴다.
     */
    @Query(
        "UPDATE edited_photos SET editedUri = :newEditedUri, editedDisplayName = :newDisplayName, " +
            "editedRelativePath = :newEditedRelativePath, editRecipeJson = :editRecipeJson, " +
            "updatedAt = :updatedAt WHERE editedUri = :oldEditedUri"
    )
    suspend fun replaceEditedCopy(
        oldEditedUri: String,
        newEditedUri: String,
        newDisplayName: String,
        newEditedRelativePath: String,
        editRecipeJson: String,
        updatedAt: Long
    ): Int

    /** 이력 행 자체를 지운다(편집본 파일이 사라져 추적할 이유가 없을 때). */
    @Query("DELETE FROM edited_photos WHERE editedUri IN (:editedUris)")
    suspend fun deleteByEditedUris(editedUris: List<String>): Int

    // ---- ZIP 백업 이력 ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupHistory(entity: BackupHistoryEntity): Long

    /** 앨범 하나의 가장 최근 백업 이력. 없으면 null. */
    @Query(
        "SELECT * FROM backup_history WHERE albumRelativePath = :albumRelativePath " +
            "ORDER BY backedUpAt DESC, id DESC LIMIT 1"
    )
    suspend fun getLatestBackupForAlbum(albumRelativePath: String): BackupHistoryEntity?

    /** 앨범 이름 변경 시 이력의 앨범 경로·이름도 새 값으로 맞춘다. */
    @Query(
        "UPDATE backup_history SET albumRelativePath = :newRelativePath, albumName = :newAlbumName " +
            "WHERE albumRelativePath = :oldRelativePath"
    )
    suspend fun updateBackupAlbumPath(
        oldRelativePath: String,
        newRelativePath: String,
        newAlbumName: String
    ): Int

    @Query("SELECT * FROM backup_history ORDER BY backedUpAt DESC, id DESC")
    suspend fun getAllBackupHistory(): List<BackupHistoryEntity>
}
