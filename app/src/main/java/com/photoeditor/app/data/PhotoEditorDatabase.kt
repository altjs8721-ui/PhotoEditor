package com.photoeditor.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 편집본 연결 기록과 ZIP 백업 이력을 저장한다.
 */
@Database(
    entities = [EditedPhotoEntity::class, BackupHistoryEntity::class],
    version = PhotoEditorDatabase.VERSION,
    exportSchema = false
)
abstract class PhotoEditorDatabase : RoomDatabase() {

    abstract fun photoEditorDao(): PhotoEditorDao

    companion object {
        const val VERSION = 2
        private const val DATABASE_NAME = "photo_editor.db"

        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE backup_history ADD COLUMN zipUri TEXT")
            }
        }

        @Volatile
        private var instance: PhotoEditorDatabase? = null

        fun getInstance(context: Context): PhotoEditorDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PhotoEditorDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(migration1To2)
                    .build()
                    .also { instance = it }
            }
    }
}
