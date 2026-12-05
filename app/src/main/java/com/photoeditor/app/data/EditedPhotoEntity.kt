package com.photoeditor.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 원본 사진과 그 사진으로 만든 편집본의 연결 기록.
 *
 * 1단계에서는 편집본을 저장할 때마다 이 표에 한 줄씩 조용히 쌓고,
 * 앨범 이름 변경·병합·휴지통 이동·복원·영구 삭제 때 경로와 상태만 맞춰 준다.
 * 재편집 화면이나 ZIP 백업 화면은 이 표를 나중에 읽어 쓴다(이번 단계에서는 만들지 않는다).
 *
 * `editedUri`는 편집본 파일의 MediaStore URI라 unique 인덱스를 건다.
 * 같은 파일을 다시 기록하더라도 중복 행이 생기지 않는다(REPLACE).
 */
@Entity(
    tableName = "edited_photos",
    indices = [
        Index(value = ["editedUri"], unique = true),
        Index(value = ["originalUri"]),
        Index(value = ["editedRelativePath"]),
        Index(value = ["status"])
    ]
)
data class EditedPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 원본 사진의 MediaStore URI */
    val originalUri: String,
    /** 원본 사진의 RELATIVE_PATH (예: DCIM/Camera/) */
    val originalRelativePath: String,
    /** 원본 사진의 DISPLAY_NAME */
    val originalDisplayName: String,
    /** 원본 촬영 시각. URI가 재색인으로 바뀌어도 원본을 다시 찾기 위한 보조 키 */
    val originalDateTaken: Long,
    /** 원본 파일 크기(바이트). 위와 함께 쓰는 보조 식별 키 */
    val originalSizeBytes: Long,
    /** 저장된 편집본의 MediaStore URI (unique) */
    val editedUri: String,
    /** 편집본의 RELATIVE_PATH (예: Pictures/PhotoEditor/2026-12-05 부산/) */
    val editedRelativePath: String,
    /** 편집본의 DISPLAY_NAME */
    val editedDisplayName: String,
    /** EditState 직렬화 JSON (회전·반전·기울기·자르기) */
    val editRecipeJson: String,
    /** [PhotoStatus] 값 */
    val status: String = PhotoStatus.ACTIVE,
    val createdAt: Long,
    val updatedAt: Long
)

/** 편집본 레코드의 상태 값. 문자열 그대로 DB에 저장한다. */
object PhotoStatus {
    /** 편집본 파일이 기기에 있고 앨범에서 보이는 상태 */
    const val ACTIVE = "ACTIVE"

    /** 시스템 휴지통으로 옮겨진 상태 */
    const val TRASHED = "TRASHED"

    /** 휴지통에서 영구 삭제된 상태. 행은 남겨 두어 이력 추적에 쓴다. */
    const val DELETED = "DELETED"
}
