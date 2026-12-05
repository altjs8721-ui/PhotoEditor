package com.photoeditor.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 앨범 하나를 ZIP으로 백업한 이력.
 *
 * 이번 1단계에서는 스키마만 미리 만들어 두고 실제 백업 기능은 붙이지 않는다.
 * `contentSignature`는 사진 목록과 수정 시각으로 만든 서명으로,
 * 다음 백업 때 "이 앨범이 마지막 백업 이후 바뀌었는지"를 판단하는 데 쓴다.
 */
@Entity(
    tableName = "backup_history",
    indices = [Index(value = ["albumRelativePath"])]
)
data class BackupHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 백업한 앨범의 RELATIVE_PATH (앨범 이름을 바꾸면 함께 갱신한다) */
    val albumRelativePath: String,
    /** 백업 시점의 앨범 이름 */
    val albumName: String,
    /** 만들어진 ZIP 파일 이름 */
    val zipFileName: String,
    /** ZIP에 담긴 사진 수 */
    val photoCount: Int,
    /** ZIP 파일 크기(바이트) */
    val totalSizeBytes: Long,
    /** 사진 목록·수정 시각 기반 서명. 백업 후 변경 감지용 */
    val contentSignature: String,
    /** 백업을 마친 시각 */
    val backedUpAt: Long
)
