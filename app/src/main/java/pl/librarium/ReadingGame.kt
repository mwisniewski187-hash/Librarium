package pl.librarium

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.WeekFields

/** Game rules use actual reading history, not manually adjusted achievement counters. */
internal data class GameStats(
    val lifetimeMinutes: Long,
    val dailySeconds: List<Long>,
    val totalBooks: Int,
    val finishedBooks: Int,
    val notes: Int,
    val level: Int,
    val calendarDate: LocalDate = LocalDate.now()
) {
    val todayMinutes: Long get() = (dailySeconds.lastOrNull() ?: 0L) / 60L
    // ISO week, Monday through today; never count the previous week's reading.
    val weekMinutes: Long get() = dailySeconds.takeLast(calendarDate.dayOfWeek.value)
        .sumOf { it.coerceAtLeast(0L) } / 60L
    val streak: Int get() {
        val days = dailySeconds.asReversed()
        // The current calendar day may not have started yet; only completed days form a streak.
        val starting = if (days.firstOrNull() == 0L) 1 else 0
        return days.drop(starting).takeWhile { it >= 60L }.size
    }
}

internal data class GameAchievement(
    val id: String, val title: String, val description: String,
    val required: Long, val current: (GameStats) -> Long,
    val reward: Int = 10
) {
    fun progress(stats: GameStats): Long = current(stats).coerceAtLeast(0L)
    fun complete(stats: GameStats): Boolean = progress(stats) >= required
}

internal data class ReadingQuest(
    val id: String, val title: String, val target: Long,
    val weekly: Boolean, val sparks: Int
) {
    fun progress(stats: GameStats): Long =
        if (weekly) stats.weekMinutes else stats.todayMinutes
}

internal data class RoomDecoration(
    val id: String, val name: String, val cost: Int, val unlockLevel: Int,
    val description: String
)

internal object ReadingGame {
    private const val PREFS = "reading_rewards"
    private const val SPARKS = "spark_balance"
    private const val DECOR = "room_owned"
    private const val EQUIPPED = "room_equipped"
    private const val MAX_SPARKS = 1_000_000

    val achievements = listOf(
        GameAchievement("first_read", "Pierwsza iskra", "Przeczytaj 15 minut", 15, { it.lifetimeMinutes }),
        GameAchievement("hour", "Zaczytany", "Spędź godzinę z książką", 60, { it.lifetimeMinutes }),
        GameAchievement("marathon", "Maratończyk", "Czytaj 10 godzin", 600, { it.lifetimeMinutes }, 20),
        GameAchievement("hundred_hours", "Literacka legenda", "Czytaj 100 godzin", 6000, { it.lifetimeMinutes }, 50),
        GameAchievement("first_book", "Pierwszy tom", "Oznacz pierwszą książkę jako przeczytaną", 1, { it.finishedBooks.toLong() }),
        GameAchievement("five_books", "Piątka na półce", "Ukończ pięć książek", 5, { it.finishedBooks.toLong() }),
        GameAchievement("shelf", "Bibliotekarz", "Dodaj 10 książek", 10, { it.totalBooks.toLong() }),
        GameAchievement("first_note", "Na marginesie", "Dodaj pierwszą notatkę", 1, { it.notes.toLong() }),
        GameAchievement("ten_notes", "Kolekcjoner myśli", "Zapisz 10 notatek", 10, { it.notes.toLong() }),
        GameAchievement("three_days", "Dobry rytm", "Czytaj przez 3 dni z rzędu", 3, { it.streak.toLong() }),
        GameAchievement("week", "Siedem rozdziałów", "Czytaj przez 7 dni z rzędu", 7, { it.streak.toLong() }, 20),
        GameAchievement("collector", "Przyjaciel pupili", "Osiągnij poziom 8", 8, { it.level.toLong() }, 20),
        GameAchievement("palette", "Kolory wyobraźni", "Osiągnij poziom 16", 16, { it.level.toLong() }, 25)
    )

    val quests = listOf(
        ReadingQuest("daily_10", "Rozgrzewka", 10L, false, 4),
        ReadingQuest("daily_25", "Dobra passa", 25L, false, 8),
        ReadingQuest("daily_45", "Jeszcze rozdział", 45L, false, 12),
        ReadingQuest("weekly_150", "Tydzień z książką", 150L, true, 20)
    )

    val decorations = listOf(
        RoomDecoration("bookshelf", "Domowa biblioteczka", 0, 1, "Przytulna półka dla pupila"),
        RoomDecoration("lamp", "Złota lampka", 8, 2, "Ciepłe światło wieczorem"),
        RoomDecoration("plant", "Leśna roślina", 16, 3, "Trochę zieleni w pokoiku"),
        RoomDecoration("window", "Nocne okno", 28, 5, "Gwiaździste niebo za oknem"),
        RoomDecoration("crystals", "Kryształowa grota", 45, 8, "Świetliste kryształy"),
        RoomDecoration("cosmos", "Kosmiczna biblioteka", 70, 12, "Gwiazdy pomiędzy półkami")
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun sparks(context: Context): Int = prefs(context).getInt(SPARKS, 0).coerceIn(0, MAX_SPARKS)

    @Synchronized
    fun earnForReading(context: Context, beforeSeconds: Long, afterSeconds: Long) {
        val before = beforeSeconds.coerceAtLeast(0L) / 300L
        val after = afterSeconds.coerceAtLeast(0L) / 300L
        val earned = (after - before).coerceIn(0L, 90L).toInt()
        if (earned > 0) {
            val p = prefs(context)
            p.edit { putInt(SPARKS, (sparks(context).toLong() + earned).coerceAtMost(MAX_SPARKS.toLong()).toInt()) }
        }
    }

    fun claimedAchievement(context: Context, id: String): Boolean =
        prefs(context).getBoolean("achievement_$id", false)

    @Synchronized
    fun claimAchievement(context: Context, id: String, stats: GameStats): Boolean {
        val a = achievements.firstOrNull { it.id == id } ?: return false
        if (!a.complete(stats) || claimedAchievement(context, id)) return false
        val next = (sparks(context).toLong() + a.reward).coerceAtMost(MAX_SPARKS.toLong()).toInt()
        prefs(context).edit(commit = true) {
            putBoolean("achievement_$id", true)
            putInt(SPARKS, next)
        }
        return true
    }

    fun questPeriod(quest: ReadingQuest, date: LocalDate): String =
        if (quest.weekly) {
            val wf = WeekFields.ISO
            "${date.get(wf.weekBasedYear())}-W${date.get(wf.weekOfWeekBasedYear())}"
        } else date.toString()

    fun claimedQuest(context: Context, quest: ReadingQuest, date: LocalDate): Boolean =
        prefs(context).getString("quest_claim_${quest.id}", "") == questPeriod(quest, date)

    @Synchronized
    fun claimQuest(context: Context, id: String, date: LocalDate, stats: GameStats): Boolean {
        val quest = quests.firstOrNull { it.id == id } ?: return false
        if (quest.progress(stats) < quest.target || claimedQuest(context, quest, date)) return false
        val next = (sparks(context).toLong() + quest.sparks).coerceAtMost(MAX_SPARKS.toLong()).toInt()
        prefs(context).edit(commit = true) {
            putString("quest_claim_${quest.id}", questPeriod(quest, date))
            putInt(SPARKS, next)
        }
        return true
    }

    fun owned(context: Context, decorationId: String): Boolean =
        decorationId == "bookshelf" || prefs(context).getStringSet(DECOR, emptySet())?.contains(decorationId) == true

    fun equipped(context: Context): String {
        val id = prefs(context).getString(EQUIPPED, "bookshelf") ?: "bookshelf"
        return if (owned(context, id)) id else "bookshelf"
    }

    @Synchronized
    fun acquireOrEquip(context: Context, decorationId: String, level: Int): Boolean {
        val item = decorations.firstOrNull { it.id == decorationId } ?: return false
        if (level < item.unlockLevel) return false
        val p = prefs(context)
        if (owned(context, decorationId)) {
            p.edit(commit = true) { putString(EQUIPPED, decorationId) }
            return true
        }
        if (sparks(context) < item.cost) return false
        val newOwned = (p.getStringSet(DECOR, emptySet()).orEmpty() + decorationId).toSet()
        p.edit(commit = true) {
            putStringSet(DECOR, newOwned)
            putInt(SPARKS, sparks(context) - item.cost)
            putString(EQUIPPED, decorationId)
        }
        return true
    }

    /**
     * Merges backed-up ReadingGame state stored under `reading_rewards` preferences.
     * Each backed-up entry uses `LibraryBackup`'s `{"kind": ..., "value": ...}` envelope.
     */
    @Synchronized
    fun mergeBackupPreferences(
        context: Context,
        source: JSONObject,
        postMergeTotalSeconds: Long
    ) {
        val p = prefs(context)
        val validDecor = decorations.map { it.id }.toSet()
        val localSparks = sparks(context)
        val backupSparks = source.optJSONObject(SPARKS)
            ?.takeIf { it.optString("kind") == "int" }
            ?.optInt("value", 0)
            ?.coerceIn(0, MAX_SPARKS) ?: 0
        // Prevent old-backup replay from inflating Sparks while staying idempotent.
        val mergedSparks = maxOf(localSparks, backupSparks).coerceIn(0, MAX_SPARKS)

        val localOwned = p.getStringSet(DECOR, emptySet()).orEmpty().filterTo(mutableSetOf()) { it in validDecor }
        val backupOwnedArr = source.optJSONObject(DECOR)
            ?.takeIf { it.optString("kind") == "set" }
            ?.optJSONArray("value")
        val backupOwned = mutableSetOf<String>()
        if (backupOwnedArr != null) {
            for (i in 0 until backupOwnedArr.length()) {
                val id = backupOwnedArr.optString(i)
                if (id in validDecor) backupOwned += id
            }
        }
        val mergedOwned = (localOwned + backupOwned + "bookshelf").toSet()

        val localEquipped = p.getString(EQUIPPED, null)?.takeIf { it in mergedOwned }
        val backupEquipped = source.optJSONObject(EQUIPPED)
            ?.takeIf { it.optString("kind") == "string" }
            ?.optString("value")
            ?.takeIf { it in mergedOwned }
        val mergedEquipped = when {
            localEquipped != null && localEquipped != "bookshelf" -> localEquipped
            backupEquipped != null -> backupEquipped
            localEquipped != null -> localEquipped
            else -> "bookshelf"
        }

        val mergedAchievements = mutableMapOf<String, Boolean>()
        val mergedQuests = mutableMapOf<String, String>()
        val keys = source.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val entry = source.optJSONObject(key) ?: continue
            if (key.startsWith("achievement_") && entry.optString("kind") == "bool") {
                val merged = p.getBoolean(key, false) || entry.optBoolean("value", false)
                if (merged) mergedAchievements[key] = true
            } else if (key.startsWith("quest_claim_") && entry.optString("kind") == "string") {
                val backupPeriod = entry.optString("value", "")
                val localPeriod = p.getString(key, "") ?: ""
                val best = if (backupPeriod > localPeriod) backupPeriod else localPeriod
                if (best.isNotEmpty()) mergedQuests[key] = best
            }
        }

        // Ensure lifetime_credited_seconds already covers postMergeTotalSeconds so re-reading cannot replay milestones.
        val currentCredited = p.getLong("lifetime_credited_seconds", 0L).coerceAtLeast(0L)
        val floorCredited = maxOf(currentCredited, postMergeTotalSeconds.coerceAtLeast(0L))

        p.edit(commit = true) {
            putInt(SPARKS, mergedSparks)
            putStringSet(DECOR, mergedOwned)
            putString(EQUIPPED, mergedEquipped)
            putLong("lifetime_credited_seconds", floorCredited)
            putBoolean("imported_v1", true)
            for ((k, v) in mergedAchievements) putBoolean(k, v)
            for ((k, v) in mergedQuests) putString(k, v)
        }
    }
}
