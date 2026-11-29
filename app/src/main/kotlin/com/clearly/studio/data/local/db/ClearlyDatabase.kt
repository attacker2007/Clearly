package com.clearly.studio.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RecordingEntity::class,
        ReadingPassageEntity::class,
        VocabularyEntity::class,
        DictionaryCacheEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class ClearlyDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun readingPassageDao(): ReadingPassageDao
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun dictionaryCacheDao(): DictionaryCacheDao

    companion object {
        const val DATABASE_NAME = "clearly_studio.db"

        fun create(context: Context): ClearlyDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ClearlyDatabase::class.java,
                DATABASE_NAME
            )
                .build()
    }
}
