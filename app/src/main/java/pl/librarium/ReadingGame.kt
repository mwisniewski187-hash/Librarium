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
    val calendarDate: LocalDate = LocalDate.now(),
    val chaptersCompleted: Int = 0,
    val todayChapters: Int = 0,
    val dictionaryLookups: Int = 0,
    val formatsCount: Int = 1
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
    val reward: Int = 10,
    val xpMinutes: Int = 10
) {
    fun progress(stats: GameStats): Long = current(stats).coerceAtLeast(0L)
    fun complete(stats: GameStats): Boolean = progress(stats) >= required
}

internal data class ReadingQuest(
    val id: String, val title: String, val target: Long,
    val weekly: Boolean, val sparks: Int,
    val xpMinutes: Int = 6,
    val unitLabel: String = "min"
) {
    fun progress(stats: GameStats): Long = when (id) {
        "daily_chapter" -> stats.todayChapters.toLong()
        "weekly_streak" -> stats.streak.toLong()
        "weekly_formats" -> stats.formatsCount.toLong()
        else -> if (weekly) stats.weekMinutes else stats.todayMinutes
    }
}

internal data class RoomDecoration(
    val id: String, val name: String, val cost: Int, val unlockLevel: Int,
    val description: String
)

internal data class PetCareState(
    val mood: Int,
    val moodLabel: String,
    val freeTreatAvailable: Boolean,
    val petsToday: Int,
    val feedsToday: Int,
    val totalCareActions: Int
)

internal data class PetCareResult(
    val success: Boolean,
    val usedFreeTreat: Boolean,
    val xpMinutesAwarded: Int,
    val state: PetCareState
)

internal object ReadingGame {
    private const val PREFS = "reading_rewards"
    private const val SPARKS = "spark_balance"
    private const val DECOR = "room_owned"
    private const val EQUIPPED = "room_equipped"
    private const val EQUIPPED_SET = "room_equipped_set"
    private const val PET_CARE_MOOD = "pet_care_mood"
    private const val PET_CARE_LAST_FREE_FEED = "pet_care_last_free_feed_date"
    private const val PET_CARE_PETS_DATE = "pet_care_pets_date"
    private const val PET_CARE_PETS_TODAY = "pet_care_pets_today"
    private const val PET_CARE_FEEDS_DATE = "pet_care_feeds_date"
    private const val PET_CARE_FEEDS_TODAY = "pet_care_feeds_today"
    private const val PET_CARE_TOTAL = "pet_care_total_actions"
    private const val CHAPTERS_TOTAL = "chapters_completed_total"
    private const val CHAPTERS_CLAIMED_SET = "chapters_xp_claimed"
    private const val FINISHED_CLAIMED_SET = "finished_xp_claimed"
    private const val DAILY_CHAPTERS_DATE = "daily_chapters_date"
    private const val DAILY_CHAPTERS_COUNT = "daily_chapters_count"
    private const val DICT_LOOKUPS = "dictionary_lookups_total"
    private const val FORMATS_READ_SET = "formats_read_set"
    private const val STREAK_XP_DATE = "streak_xp_last_date"
    private const val MAX_SPARKS = 1_000_000
    const val PAID_TREAT_COST = 5
    private const val MAX_DAILY_PET_XP_ACTIONS = 3

    val achievements = listOf(
        GameAchievement("first_read", "Pierwsza iskra", "Przeczytaj 15 minut", 15, { it.lifetimeMinutes }, 10, 10),
        GameAchievement("hour", "Zaczytany", "Spędź godzinę z książką", 60, { it.lifetimeMinutes }, 10, 15),
        GameAchievement("marathon", "Maratończyk", "Czytaj 10 godzin", 600, { it.lifetimeMinutes }, 20, 30),
        GameAchievement("hundred_hours", "Literacka legenda", "Czytaj 100 godzin", 6000, { it.lifetimeMinutes }, 50, 60),
        GameAchievement("first_book", "Pierwszy tom", "Oznacz pierwszą książkę jako przeczytaną", 1, { it.finishedBooks.toLong() }, 10, 15),
        GameAchievement("five_books", "Piątka na półce", "Ukończ pięć książek", 5, { it.finishedBooks.toLong() }, 20, 30),
        GameAchievement("shelf", "Bibliotekarz", "Dodaj 10 książek", 10, { it.totalBooks.toLong() }, 10, 15),
        GameAchievement("first_note", "Na marginesie", "Dodaj pierwszą notatkę", 1, { it.notes.toLong() }, 10, 10),
        GameAchievement("ten_notes", "Kolekcjoner myśli", "Zapisz 10 notatek", 10, { it.notes.toLong() }, 15, 20),
        GameAchievement("three_days", "Dobry rytm", "Czytaj przez 3 dni z rzędu", 3, { it.streak.toLong() }, 10, 15),
        GameAchievement("week", "Siedem rozdziałów", "Czytaj przez 7 dni z rzędu", 7, { it.streak.toLong() }, 20, 30),
        GameAchievement("streak_14", "Niezłomny skryba", "Czytaj przez 14 dni z rzędu", 14, { it.streak.toLong() }, 35, 45),
        GameAchievement("chapter_5", "Wędrowiec rozdziałów", "Ukończ 5 rozdziałów", 5, { it.chaptersCompleted.toLong() }, 12, 15),
        GameAchievement("chapter_25", "Pożeracz rozdziałów", "Ukończ 25 rozdziałów", 25, { it.chaptersCompleted.toLong() }, 25, 30),
        GameAchievement("polyglot_formats", "Mistrz formatów", "Czytaj książki w 2 różnych formatach", 2, { it.formatsCount.toLong() }, 15, 15),
        GameAchievement("scholar_dict", "Badacz słów", "Sprawdź 5 haseł w słowniku lub dodaj 5 notatek", 5, { (it.dictionaryLookups + it.notes).toLong() }, 12, 15),
        GameAchievement("collector", "Przyjaciel pupili", "Osiągnij poziom 8", 8, { it.level.toLong() }, 20, 20),
        GameAchievement("palette", "Kolory wyobraźni", "Osiągnij poziom 16", 16, { it.level.toLong() }, 25, 30)
    )

    val quests = listOf(
        ReadingQuest("daily_10", "Rozgrzewka", 10L, false, 4, xpMinutes = 5),
        ReadingQuest("daily_25", "Dobra passa", 25L, false, 8, xpMinutes = 10),
        ReadingQuest("daily_45", "Jeszcze rozdział", 45L, false, 12, xpMinutes = 15),
        ReadingQuest("daily_chapter", "Ukończony rozdział", 1L, false, 6, xpMinutes = 10, unitLabel = "rozdz."),
        ReadingQuest("weekly_150", "Tydzień z książką", 150L, true, 20, xpMinutes = 25),
        ReadingQuest("weekly_streak", "Rytm 3 dni", 3L, true, 15, xpMinutes = 20, unitLabel = "dni"),
        ReadingQuest("weekly_formats", "Odkrywca formatów", 2L, true, 12, xpMinutes = 15, unitLabel = "form.")
    )

    val decorations = listOf(
        RoomDecoration("bookshelf", "Domowa biblioteczka", 0, 1, "Przytulna dębowa półka dla pupila"),
        RoomDecoration("lamp", "Złota lampka", 8, 2, "Ciepłe światło wieczorem"),
        RoomDecoration("plant", "Leśna roślina", 16, 3, "Trochę zieleni w pokoiku"),
        RoomDecoration("window", "Nocne okno", 28, 5, "Gwiaździste niebo i księżyc za szybą"),
        RoomDecoration("fireplace", "Kominek z paleniskiem", 35, 6, "Trzaskający ogień i ciepło przy lekturze"),
        RoomDecoration("crystals", "Kryształowa grota", 45, 8, "Świetliste kryształy magiczne"),
        RoomDecoration("alchemy_desk", "Stół alchemika", 55, 10, "Eliksiry, zwoje i magiczna świeca"),
        RoomDecoration("cosmos", "Kosmiczna biblioteka", 70, 12, "Gwiazdy i mgławice pomiędzy półkami")
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun sparks(context: Context): Int = prefs(context).getInt(SPARKS, 0).coerceIn(0, MAX_SPARKS)

    @Synchronized
    fun spendSparks(context: Context, cost: Int): Boolean {
        if (cost <= 0) return true
        val current = sparks(context)
        if (current < cost) return false
        prefs(context).edit(commit = true) { putInt(SPARKS, current - cost) }
        return true
    }

    @Synchronized
    fun earnForReading(context: Context, beforeSeconds: Long, afterSeconds: Long) {
        val before = beforeSeconds.coerceAtLeast(0L) / 300L
        val after = afterSeconds.coerceAtLeast(0L) / 300L
        val earned = (after - before).coerceIn(0L, 90L).toInt()
        if (earned > 0) {
            val p = prefs(context)
            p.edit(commit = true) {
                putInt(SPARKS, (sparks(context).toLong() + earned).coerceAtMost(MAX_SPARKS.toLong()).toInt())
            }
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
        ReadingRewards.addBonusXpMinutes(context, a.xpMinutes)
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
        ReadingRewards.addBonusXpMinutes(context, quest.xpMinutes)
        return true
    }

    @Synchronized
    fun recordChapterCompleted(
        context: Context,
        bookId: String,
        chapterIndex: Int,
        date: LocalDate = LocalDate.now()
    ): Boolean {
        if (bookId.isBlank() || chapterIndex < 0) return false
        val p = prefs(context)
        val key = "${bookId}_$chapterIndex"
        val claimed = p.getStringSet(CHAPTERS_CLAIMED_SET, emptySet()).orEmpty()
        if (key in claimed) return false
        val nextSet = if (claimed.size >= 4000) (claimed.drop(100) + key).toSet() else (claimed + key).toSet()
        val total = p.getInt(CHAPTERS_TOTAL, 0) + 1
        val dateStr = date.toString()
        val todayCount = if (p.getString(DAILY_CHAPTERS_DATE, "") == dateStr) {
            p.getInt(DAILY_CHAPTERS_COUNT, 0) + 1
        } else 1
        p.edit(commit = true) {
            putStringSet(CHAPTERS_CLAIMED_SET, nextSet)
            putInt(CHAPTERS_TOTAL, total)
            putString(DAILY_CHAPTERS_DATE, dateStr)
            putInt(DAILY_CHAPTERS_COUNT, todayCount)
        }
        ReadingRewards.addBonusXpMinutes(context, 3)
        return true
    }

    @Synchronized
    fun recordBookFinished(context: Context, bookId: String): Boolean {
        if (bookId.isBlank()) return false
        val p = prefs(context)
        val claimed = p.getStringSet(FINISHED_CLAIMED_SET, emptySet()).orEmpty()
        if (bookId in claimed) return false
        val nextSparks = (sparks(context).toLong() + 5L).coerceAtMost(MAX_SPARKS.toLong()).toInt()
        p.edit(commit = true) {
            putStringSet(FINISHED_CLAIMED_SET, (claimed + bookId).toSet())
            putInt(SPARKS, nextSparks)
        }
        ReadingRewards.addBonusXpMinutes(context, 15)
        return true
    }

    @Synchronized
    fun claimStreakXp(context: Context, streakDays: Int, date: LocalDate = LocalDate.now()): Boolean {
        if (streakDays < 2) return false
        val p = prefs(context)
        val dateStr = date.toString()
        if (p.getString(STREAK_XP_DATE, "") == dateStr) return false
        p.edit(commit = true) { putString(STREAK_XP_DATE, dateStr) }
        ReadingRewards.addBonusXpMinutes(context, streakDays.coerceAtMost(14) * 2)
        return true
    }

    @Synchronized
    fun recordFormatRead(context: Context, format: String) {
        val clean = format.trim().lowercase()
        if (clean.isBlank()) return
        val p = prefs(context)
        val current = p.getStringSet(FORMATS_READ_SET, emptySet()).orEmpty()
        if (clean !in current) {
            p.edit(commit = true) { putStringSet(FORMATS_READ_SET, (current + clean).toSet()) }
        }
    }

    @Synchronized
    fun recordDictionaryLookup(context: Context) {
        val p = prefs(context)
        val next = p.getInt(DICT_LOOKUPS, 0) + 1
        p.edit(commit = true) { putInt(DICT_LOOKUPS, next) }
    }

    fun chaptersCompletedTotal(context: Context): Int =
        prefs(context).getInt(CHAPTERS_TOTAL, 0).coerceAtLeast(0)

    fun todayChaptersCount(context: Context, date: LocalDate = LocalDate.now()): Int {
        val p = prefs(context)
        return if (p.getString(DAILY_CHAPTERS_DATE, "") == date.toString()) {
            p.getInt(DAILY_CHAPTERS_COUNT, 0).coerceAtLeast(0)
        } else 0
    }

    fun formatsReadCount(context: Context): Int =
        prefs(context).getStringSet(FORMATS_READ_SET, emptySet()).orEmpty().size.coerceAtLeast(1)

    fun dictionaryLookupsTotal(context: Context): Int =
        prefs(context).getInt(DICT_LOOKUPS, 0).coerceAtLeast(0)

    fun owned(context: Context, decorationId: String): Boolean =
        decorationId == "bookshelf" || prefs(context).getStringSet(DECOR, emptySet())?.contains(decorationId) == true

    fun equipped(context: Context): String {
        val id = prefs(context).getString(EQUIPPED, "bookshelf") ?: "bookshelf"
        return if (owned(context, id)) id else "bookshelf"
    }

    fun equippedSet(context: Context): Set<String> {
        val p = prefs(context)
        val valid = decorations.map { it.id }.toSet()
        if (!p.contains(EQUIPPED_SET)) {
            return setOf(equipped(context))
        }
        return p.getStringSet(EQUIPPED_SET, emptySet())
            .orEmpty()
            .filterTo(linkedSetOf()) { it in valid && owned(context, it) }
    }

    @Synchronized
    fun acquireOrEquip(context: Context, decorationId: String, level: Int): Boolean {
        val item = decorations.firstOrNull { it.id == decorationId } ?: return false
        if (level < item.unlockLevel) return false
        val p = prefs(context)
        val currentSet = equippedSet(context).toMutableSet()
        currentSet += decorationId
        if (owned(context, decorationId)) {
            p.edit(commit = true) {
                putString(EQUIPPED, decorationId)
                putStringSet(EQUIPPED_SET, currentSet)
            }
            return true
        }
        if (sparks(context) < item.cost) return false
        val newOwned = (p.getStringSet(DECOR, emptySet()).orEmpty() + decorationId).toSet()
        p.edit(commit = true) {
            putStringSet(DECOR, newOwned)
            putInt(SPARKS, sparks(context) - item.cost)
            putString(EQUIPPED, decorationId)
            putStringSet(EQUIPPED_SET, currentSet)
        }
        return true
    }

    @Synchronized
    fun toggleDecoration(context: Context, decorationId: String, level: Int): Boolean {
        val item = decorations.firstOrNull { it.id == decorationId } ?: return false
        if (level < item.unlockLevel) return false
        val p = prefs(context)
        val currentSet = equippedSet(context).toMutableSet()
        if (!owned(context, decorationId)) {
            if (sparks(context) < item.cost) return false
            val newOwned = (p.getStringSet(DECOR, emptySet()).orEmpty() + decorationId).toSet()
            currentSet += decorationId
            p.edit(commit = true) {
                putStringSet(DECOR, newOwned)
                putInt(SPARKS, sparks(context) - item.cost)
                putString(EQUIPPED, decorationId)
                putStringSet(EQUIPPED_SET, currentSet)
            }
            return true
        }
        val nextPrimary: String
        if (decorationId in currentSet) {
            currentSet.remove(decorationId)
            nextPrimary = if (equipped(context) == decorationId) {
                currentSet.lastOrNull() ?: "bookshelf"
            } else equipped(context)
        } else {
            currentSet.add(decorationId)
            nextPrimary = decorationId
        }
        p.edit(commit = true) {
            putStringSet(EQUIPPED_SET, currentSet)
            putString(EQUIPPED, nextPrimary)
        }
        return true
    }

    private fun moodLabelFor(mood: Int): String = when {
        mood >= 90 -> "Rozpromieniony"
        mood >= 70 -> "Zadowolony"
        mood >= 45 -> "Ciekawski"
        else -> "Zaspany"
    }

    fun petCareState(context: Context, date: LocalDate = LocalDate.now()): PetCareState {
        val p = prefs(context)
        val dateStr = date.toString()
        val mood = p.getInt(PET_CARE_MOOD, 72).coerceIn(20, 100)
        val freeAvailable = p.getString(PET_CARE_LAST_FREE_FEED, "") != dateStr
        val petsToday = if (p.getString(PET_CARE_PETS_DATE, "") == dateStr) {
            p.getInt(PET_CARE_PETS_TODAY, 0).coerceAtLeast(0)
        } else 0
        val feedsToday = if (p.getString(PET_CARE_FEEDS_DATE, "") == dateStr) {
            p.getInt(PET_CARE_FEEDS_TODAY, 0).coerceAtLeast(0)
        } else 0
        val total = p.getInt(PET_CARE_TOTAL, 0).coerceAtLeast(0)
        return PetCareState(
            mood = mood,
            moodLabel = moodLabelFor(mood),
            freeTreatAvailable = freeAvailable,
            petsToday = petsToday,
            feedsToday = feedsToday,
            totalCareActions = total
        )
    }

    @Synchronized
    fun petPet(context: Context, date: LocalDate = LocalDate.now()): PetCareResult {
        val p = prefs(context)
        val dateStr = date.toString()
        val before = petCareState(context, date)
        val nextMood = (before.mood + 5).coerceIn(20, 100)
        val nextPetsToday = before.petsToday + 1
        val xpAwarded = if (nextPetsToday <= MAX_DAILY_PET_XP_ACTIONS) 2 else 0
        p.edit(commit = true) {
            putInt(PET_CARE_MOOD, nextMood)
            putString(PET_CARE_PETS_DATE, dateStr)
            putInt(PET_CARE_PETS_TODAY, nextPetsToday)
            putInt(PET_CARE_TOTAL, before.totalCareActions + 1)
        }
        if (xpAwarded > 0) ReadingRewards.addBonusXpMinutes(context, xpAwarded)
        return PetCareResult(
            success = true,
            usedFreeTreat = false,
            xpMinutesAwarded = xpAwarded,
            state = petCareState(context, date)
        )
    }

    @Synchronized
    fun feedPet(context: Context, date: LocalDate = LocalDate.now()): PetCareResult {
        val p = prefs(context)
        val dateStr = date.toString()
        val before = petCareState(context, date)
        val isFree = before.freeTreatAvailable
        if (!isFree && sparks(context) < PAID_TREAT_COST) {
            return PetCareResult(
                success = false,
                usedFreeTreat = false,
                xpMinutesAwarded = 0,
                state = before
            )
        }
        val nextMood = (before.mood + if (isFree) 18 else 20).coerceIn(20, 100)
        val nextFeedsToday = before.feedsToday + 1
        val xpAwarded = if (isFree) 5 else 4
        val nextSparks = if (isFree) sparks(context) else sparks(context) - PAID_TREAT_COST
        p.edit(commit = true) {
            putInt(PET_CARE_MOOD, nextMood)
            if (isFree) putString(PET_CARE_LAST_FREE_FEED, dateStr)
            else putInt(SPARKS, nextSparks)
            putString(PET_CARE_FEEDS_DATE, dateStr)
            putInt(PET_CARE_FEEDS_TODAY, nextFeedsToday)
            putInt(PET_CARE_TOTAL, before.totalCareActions + 1)
        }
        ReadingRewards.addBonusXpMinutes(context, xpAwarded)
        return PetCareResult(
            success = true,
            usedFreeTreat = isFree,
            xpMinutesAwarded = xpAwarded,
            state = petCareState(context, date)
        )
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
        val backupOwned = readStringSet(source, DECOR).filterTo(mutableSetOf()) { it in validDecor }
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

        val hasLocalSet = p.contains(EQUIPPED_SET)
        val localSet = if (hasLocalSet) {
            p.getStringSet(EQUIPPED_SET, emptySet()).orEmpty().filterTo(linkedSetOf()) { it in mergedOwned }
        } else emptySet()
        val backupSet = readStringSet(source, EQUIPPED_SET).filterTo(linkedSetOf()) { it in mergedOwned }
        val hasBackupSet = source.optJSONObject(EQUIPPED_SET)?.optString("kind") == "set"
        val mergedEquippedSet = when {
            hasLocalSet || hasBackupSet -> (localSet + backupSet).ifEmpty { setOf(mergedEquipped) }
            else -> setOf(mergedEquipped)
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

        val mergedMood = maxOf(
            p.getInt(PET_CARE_MOOD, 72),
            readInt(source, PET_CARE_MOOD, 72)
        ).coerceIn(20, 100)
        val mergedCareTotal = maxOf(
            p.getInt(PET_CARE_TOTAL, 0),
            readInt(source, PET_CARE_TOTAL, 0)
        ).coerceAtLeast(0)
        val mergedFreeFeedDate = maxDateString(
            p.getString(PET_CARE_LAST_FREE_FEED, "").orEmpty(),
            readString(source, PET_CARE_LAST_FREE_FEED)
        )
        val localPetsDate = p.getString(PET_CARE_PETS_DATE, "").orEmpty()
        val backupPetsDate = readString(source, PET_CARE_PETS_DATE)
        val mergedPetsDate = maxDateString(localPetsDate, backupPetsDate)
        val mergedPetsToday = when {
            mergedPetsDate.isEmpty() -> 0
            localPetsDate == mergedPetsDate && backupPetsDate == mergedPetsDate ->
                maxOf(p.getInt(PET_CARE_PETS_TODAY, 0), readInt(source, PET_CARE_PETS_TODAY, 0))
            localPetsDate == mergedPetsDate -> p.getInt(PET_CARE_PETS_TODAY, 0)
            else -> readInt(source, PET_CARE_PETS_TODAY, 0)
        }.coerceAtLeast(0)

        val localFeedsDate = p.getString(PET_CARE_FEEDS_DATE, "").orEmpty()
        val backupFeedsDate = readString(source, PET_CARE_FEEDS_DATE)
        val mergedFeedsDate = maxDateString(localFeedsDate, backupFeedsDate)
        val mergedFeedsToday = when {
            mergedFeedsDate.isEmpty() -> 0
            localFeedsDate == mergedFeedsDate && backupFeedsDate == mergedFeedsDate ->
                maxOf(p.getInt(PET_CARE_FEEDS_TODAY, 0), readInt(source, PET_CARE_FEEDS_TODAY, 0))
            localFeedsDate == mergedFeedsDate -> p.getInt(PET_CARE_FEEDS_TODAY, 0)
            else -> readInt(source, PET_CARE_FEEDS_TODAY, 0)
        }.coerceAtLeast(0)

        val mergedChaptersSet = (
            p.getStringSet(CHAPTERS_CLAIMED_SET, emptySet()).orEmpty() +
                readStringSet(source, CHAPTERS_CLAIMED_SET)
            ).toSet()
        val mergedFinishedSet = (
            p.getStringSet(FINISHED_CLAIMED_SET, emptySet()).orEmpty() +
                readStringSet(source, FINISHED_CLAIMED_SET)
            ).toSet()
        val mergedFormatsSet = (
            p.getStringSet(FORMATS_READ_SET, emptySet()).orEmpty() +
                readStringSet(source, FORMATS_READ_SET)
            ).toSet()
        val mergedChaptersTotal = maxOf(
            p.getInt(CHAPTERS_TOTAL, 0),
            readInt(source, CHAPTERS_TOTAL, 0),
            mergedChaptersSet.size
        )
        val mergedDictLookups = maxOf(
            p.getInt(DICT_LOOKUPS, 0),
            readInt(source, DICT_LOOKUPS, 0)
        )
        val mergedStreakDate = maxDateString(
            p.getString(STREAK_XP_DATE, "").orEmpty(),
            readString(source, STREAK_XP_DATE)
        )

        // Ensure lifetime_credited_seconds already covers postMergeTotalSeconds so re-reading cannot replay milestones.
        val currentCredited = p.getLong("lifetime_credited_seconds", 0L).coerceAtLeast(0L)
        val floorCredited = maxOf(currentCredited, postMergeTotalSeconds.coerceAtLeast(0L))

        p.edit(commit = true) {
            putInt(SPARKS, mergedSparks)
            putStringSet(DECOR, mergedOwned)
            putString(EQUIPPED, mergedEquipped)
            putStringSet(EQUIPPED_SET, mergedEquippedSet)
            putInt(PET_CARE_MOOD, mergedMood)
            putInt(PET_CARE_TOTAL, mergedCareTotal)
            if (mergedFreeFeedDate.isNotEmpty()) putString(PET_CARE_LAST_FREE_FEED, mergedFreeFeedDate)
            if (mergedPetsDate.isNotEmpty()) {
                putString(PET_CARE_PETS_DATE, mergedPetsDate)
                putInt(PET_CARE_PETS_TODAY, mergedPetsToday)
            }
            if (mergedFeedsDate.isNotEmpty()) {
                putString(PET_CARE_FEEDS_DATE, mergedFeedsDate)
                putInt(PET_CARE_FEEDS_TODAY, mergedFeedsToday)
            }
            if (mergedChaptersSet.isNotEmpty()) putStringSet(CHAPTERS_CLAIMED_SET, mergedChaptersSet)
            if (mergedFinishedSet.isNotEmpty()) putStringSet(FINISHED_CLAIMED_SET, mergedFinishedSet)
            if (mergedFormatsSet.isNotEmpty()) putStringSet(FORMATS_READ_SET, mergedFormatsSet)
            putInt(CHAPTERS_TOTAL, mergedChaptersTotal)
            putInt(DICT_LOOKUPS, mergedDictLookups)
            if (mergedStreakDate.isNotEmpty()) putString(STREAK_XP_DATE, mergedStreakDate)
            putLong("lifetime_credited_seconds", floorCredited)
            putBoolean("imported_v1", true)
            for ((k, v) in mergedAchievements) putBoolean(k, v)
            for ((k, v) in mergedQuests) putString(k, v)
        }

        val restoredPet = source.optJSONObject("selected_pet_level")
            ?.takeIf { it.optString("kind") == "int" }
            ?.optInt("value")
        ReadingRewards.mergeExtraBackupRewards(context, source, restoredPet)
    }

    private fun readStringSet(source: JSONObject, key: String): Set<String> {
        val arr = source.optJSONObject(key)
            ?.takeIf { it.optString("kind") == "set" }
            ?.optJSONArray("value") ?: return emptySet()
        val out = linkedSetOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) out += s
        }
        return out
    }

    private fun readInt(source: JSONObject, key: String, fallback: Int): Int =
        source.optJSONObject(key)
            ?.takeIf { it.optString("kind") == "int" }
            ?.optInt("value", fallback) ?: fallback

    private fun readString(source: JSONObject, key: String): String =
        source.optJSONObject(key)
            ?.takeIf { it.optString("kind") == "string" }
            ?.optString("value", "") ?: ""

    private fun maxDateString(a: String, b: String): String = when {
        a.isBlank() -> b
        b.isBlank() -> a
        else -> maxOf(a, b)
    }
}
