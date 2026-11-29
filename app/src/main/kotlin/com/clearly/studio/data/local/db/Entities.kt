package com.clearly.studio.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recordings",
    indices = [
        Index(value = ["created_at_ms"]),
        Index(value = ["type"]),
        Index(value = ["passage_id"])
    ]
)
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val type: String,
    @ColumnInfo(name = "content_uri")
    val contentUri: String,
    @ColumnInfo(name = "file_path")
    val filePath: String?,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "passage_id")
    val passageId: Long? = null,
    @ColumnInfo(name = "passage_title")
    val passageTitle: String? = null,
    @ColumnInfo(name = "sync_state")
    val syncState: String = "LOCAL_ONLY",
    @ColumnInfo(name = "remote_id")
    val remoteId: String? = null
)

@Entity(
    tableName = "reading_passages",
    indices = [
        Index(value = ["created_at_ms"]),
        Index(value = ["is_bookmarked"]),
        Index(value = ["language_code"])
    ]
)
data class ReadingPassageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val content: String,
    @ColumnInfo(name = "language_code")
    val languageCode: String,
    @ColumnInfo(name = "proficiency_level_id")
    val proficiencyLevelId: String,
    val source: String,
    val topic: String?,
    @ColumnInfo(name = "is_bookmarked")
    val isBookmarked: Boolean,
    @ColumnInfo(name = "scroll_position")
    val scrollPosition: Int,
    @ColumnInfo(name = "last_opened_at_ms")
    val lastOpenedAtMs: Long?,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long,
    @ColumnInfo(name = "sync_state")
    val syncState: String = "LOCAL_ONLY",
    @ColumnInfo(name = "remote_id")
    val remoteId: String? = null
)

@Entity(
    tableName = "vocabulary_entries",
    foreignKeys = [
        ForeignKey(
            entity = ReadingPassageEntity::class,
            parentColumns = ["id"],
            childColumns = ["passage_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["word", "language_code"], unique = true),
        Index(value = ["passage_id"]),
        Index(value = ["saved_at_ms"])
    ]
)
data class VocabularyEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val word: String,
    val reading: String?,
    val meaning: String,
    @ColumnInfo(name = "part_of_speech")
    val partOfSpeech: String?,
    @ColumnInfo(name = "language_code")
    val languageCode: String,
    @ColumnInfo(name = "passage_id")
    val passageId: Long?,
    @ColumnInfo(name = "passage_title")
    val passageTitle: String?,
    @ColumnInfo(name = "saved_at_ms")
    val savedAtMs: Long,
    @ColumnInfo(name = "sync_state")
    val syncState: String = "LOCAL_ONLY",
    @ColumnInfo(name = "remote_id")
    val remoteId: String? = null
)

@Entity(
    tableName = "dictionary_cache",
    indices = [
        Index(value = ["normalized_query", "language_code"], unique = true),
        Index(value = ["looked_up_at_ms"])
    ]
)
data class DictionaryCacheEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "normalized_query")
    val normalizedQuery: String,
    val headword: String,
    @ColumnInfo(name = "language_code")
    val languageCode: String,
    val phonetic: String?,
    @ColumnInfo(name = "reading_kana")
    val readingKana: String?,
    @ColumnInfo(name = "kanji_info")
    val kanjiInfo: String?,
    @ColumnInfo(name = "senses_json")
    val sensesJson: String,
    val source: String,
    @ColumnInfo(name = "looked_up_at_ms")
    val lookedUpAtMs: Long
)
