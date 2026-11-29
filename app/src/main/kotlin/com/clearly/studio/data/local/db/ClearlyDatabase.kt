package com.clearly.studio.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RecordingEntity::class,
        ReadingPassageEntity::class,
        VocabularyEntity::class,
        DictionaryCacheEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class ClearlyDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun readingPassageDao(): ReadingPassageDao
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun dictionaryCacheDao(): DictionaryCacheDao

    companion object {
        const val DATABASE_NAME = "clearly_studio.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recordings ADD COLUMN passage_id INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE recordings ADD COLUMN passage_title TEXT DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recordings_passage_id ON recordings(passage_id)")
            }
        }

        fun create(context: Context): ClearlyDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ClearlyDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
