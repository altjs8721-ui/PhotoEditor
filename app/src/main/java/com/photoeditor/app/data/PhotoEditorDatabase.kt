package com.photoeditor.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * 앱의 Room DB. 지금은 편집본 연결 기록과 ZIP 백업 이력 두 표만 가진다.
 *
 * 버전 1에서 스키마를 확정했고, 이후 스키마가 바뀌면 버전을 올리며 마이그레이션을 추가한다.
 * 아직 배포 전 단계라 우선 파괴적 마이그레이션으로 두어, 개발 중 스키마가 바뀌어도
 * 앱이 죽지 않고 새로 만들게 한다(사진 파일은 MediaStore에 있어 이 DB와 무관하다).
 */
@Database(
    entities = [EditedPhotoEntity::class, BackupHistoryEntity::class],
    version = PhotoEditorDatabase.VERSION,
    exportSchema = false
)
abstract class PhotoEditorDatabase : RoomDatabase() {

    abstract fun photoEditorDao(): PhotoEditorDao

    companion object {
        const val VERSION = 1
        private const val DATABASE_NAME = "photo_editor.db"

        @Volatile
        private var instance: PhotoEditorDatabase? = null

        fun getInstance(context: Context): PhotoEditorDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PhotoEditorDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
