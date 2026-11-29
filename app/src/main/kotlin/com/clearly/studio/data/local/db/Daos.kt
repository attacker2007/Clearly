package com.clearly.studio.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY created_at_ms DESC")
    fun observeAllByDateDesc(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings ORDER BY created_at_ms ASC")
    fun observeAllByDateAsc(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings ORDER BY name COLLATE NOCASE ASC")
    fun observeAllByNameAsc(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE passage_id = :passageId ORDER BY created_at_ms DESC")
    fun observeByPassageId(passageId: Long): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getById(id: Long): RecordingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecordingEntity): Long

    @Query("UPDATE recordings SET name = :name, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateName(id: Long, name: String, updatedAtMs: Long)

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM recordings WHERE type = :type")
    suspend fun countByType(type: String): Int

    @Query("SELECT COALESCE(SUM(size_bytes), 0) FROM recordings")
    suspend fun totalMediaBytes(): Long
}

@Dao
interface ReadingPassageDao {
    @Query("SELECT * FROM reading_passages ORDER BY COALESCE(last_opened_at_ms, created_at_ms) DESC")
    fun observeAll(): Flow<List<ReadingPassageEntity>>

    @Query("SELECT * FROM reading_passages WHERE is_bookmarked = 1 ORDER BY COALESCE(last_opened_at_ms, created_at_ms) DESC")
    fun observeBookmarked(): Flow<List<ReadingPassageEntity>>

    @Query("SELECT * FROM reading_passages WHERE id = :id")
    fun observeById(id: Long): Flow<ReadingPassageEntity?>

    @Query("SELECT * FROM reading_passages WHERE id = :id")
    suspend fun getById(id: Long): ReadingPassageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ReadingPassageEntity): Long

    @Query("UPDATE reading_passages SET title = :title, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String, updatedAtMs: Long)

    @Query("UPDATE reading_passages SET is_bookmarked = :isBookmarked, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateBookmarked(id: Long, isBookmarked: Boolean, updatedAtMs: Long)

    @Query("UPDATE reading_passages SET scroll_position = :scrollPosition, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateScrollPosition(id: Long, scrollPosition: Int, updatedAtMs: Long)

    @Query("UPDATE reading_passages SET last_opened_at_ms = :openedAtMs WHERE id = :id")
    suspend fun updateLastOpened(id: Long, openedAtMs: Long)

    @Query("DELETE FROM reading_passages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM reading_passages")
    suspend fun count(): Int
}

@Dao
interface VocabularyDao {
    @Query("SELECT * FROM vocabulary_entries ORDER BY saved_at_ms DESC")
    fun observeAll(): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary_entries WHERE language_code = :languageCode ORDER BY saved_at_ms DESC")
    fun observeByLanguage(languageCode: String): Flow<List<VocabularyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VocabularyEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM vocabulary_entries WHERE word = :word AND language_code = :languageCode)")
    suspend fun exists(word: String, languageCode: String): Boolean

    @Query("DELETE FROM vocabulary_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM vocabulary_entries")
    suspend fun count(): Int
}

@Dao
interface DictionaryCacheDao {
    @Query("SELECT * FROM dictionary_cache WHERE normalized_query = :normalizedQuery AND language_code = :languageCode LIMIT 1")
    suspend fun find(normalizedQuery: String, languageCode: String): DictionaryCacheEntity?

    @Query("SELECT * FROM dictionary_cache ORDER BY looked_up_at_ms DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DictionaryCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DictionaryCacheEntity): Long

    @Query("DELETE FROM dictionary_cache")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM dictionary_cache")
    suspend fun count(): Int
}
