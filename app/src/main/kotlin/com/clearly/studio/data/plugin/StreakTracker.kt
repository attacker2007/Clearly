package com.clearly.studio.data.plugin

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

@Serializable
private data class StreakStoreData(
    val practicedDates: Set<String> = emptySet()
)

data class StreakSnapshot(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val practicedToday: Boolean = false,
    val totalPracticeDays: Int = 0,
    val last7Days: List<Boolean> = List(7) { false }
)

/**
 * Local-first daily practice streak tracker for the optional `clearly.plugin.streak-tracker` plugin.
 */
class StreakTracker(
    context: Context,
    private val json: Json
) {
    private val storeFile = File(File(context.filesDir, "plugins").apply { mkdirs() }, "streak_data.json")
    private var dates: MutableSet<String> = loadDates().toMutableSet()

    private val _state = MutableStateFlow(computeSnapshot(dates, LocalDate.now()))
    val state: StateFlow<StreakSnapshot> = _state.asStateFlow()

    fun recordPracticeToday(today: LocalDate = LocalDate.now()) {
        val key = today.toString()
        if (dates.add(key)) {
            persist()
        }
        _state.value = computeSnapshot(dates, today)
    }

    fun refresh(today: LocalDate = LocalDate.now()) {
        _state.value = computeSnapshot(dates, today)
    }

    private fun loadDates(): Set<String> {
        if (!storeFile.exists()) return emptySet()
        return runCatching {
            json.decodeFromString<StreakStoreData>(storeFile.readText()).practicedDates
        }.getOrDefault(emptySet())
    }

    private fun persist() {
        runCatching {
            storeFile.writeText(json.encodeToString(StreakStoreData(dates.toSet())))
        }
    }

    companion object {
        fun computeSnapshot(dateStrings: Set<String>, today: LocalDate): StreakSnapshot {
            val parsed = dateStrings.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
            val practicedToday = today in parsed

            // Current streak: count backwards from today (or yesterday if not yet practiced today)
            var current = 0
            var cursor = if (practicedToday) today else today.minusDays(1)
            while (cursor in parsed) {
                current++
                cursor = cursor.minusDays(1)
            }

            // Longest streak across all recorded dates
            val sorted = parsed.sorted()
            var longest = 0
            var run = 0
            var prev: LocalDate? = null
            for (d in sorted) {
                run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
                if (run > longest) longest = run
                prev = d
            }

            val last7 = (6 downTo 0).map { offset -> today.minusDays(offset.toLong()) in parsed }
            return StreakSnapshot(
                currentStreakDays = current,
                longestStreakDays = longest,
                practicedToday = practicedToday,
                totalPracticeDays = parsed.size,
                last7Days = last7
            )
        }
    }
}
