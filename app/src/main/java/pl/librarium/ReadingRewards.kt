package pl.librarium

import android.content.Context
import androidx.core.content.edit

/** Persistent, device-local reading rewards independent of library deletion/backup restore. */
internal data class ReaderLevel(
    val level: Int,
    val totalMinutes: Long,
    val currentMinutes: Long,
    val minutesToNextLevel: Long
) {
    val fraction: Float get() =
        (currentMinutes.toFloat() / minutesToNextLevel.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val remainingMinutes: Long get() = (minutesToNextLevel - currentMinutes).coerceAtLeast(0L)
}

internal data class RewardTheme(
    val id: Int, val name: String, val requiredLevel: Int,
    val swatchStart: Long, val swatchEnd: Long
)

internal data class ReaderPet(
    val unlockLevel: Int, val name: String, val species: Int, val evolution: Int
)

internal object ReadingRewards {
    private const val PREFS = "reading_rewards"
    private const val INITIALIZED = "imported_v1"
    private const val TOTAL_SECONDS = "lifetime_credited_seconds"
    private const val SELECTED_PET = "selected_pet_level"

    /** The first three themes remain free for users upgrading from earlier releases. */
    val themes = listOf(
        RewardTheme(0, "Błękit", 1, 0xFF425F91, 0xFFBFD1EF),
        RewardTheme(1, "Śliwka", 1, 0xFF745887, 0xFFDBC7E5),
        RewardTheme(2, "Piaskowy", 1, 0xFF77624D, 0xFFDBC8AD),
        RewardTheme(3, "Szmaragd", 3, 0xFF286B62, 0xFFACD9CB),
        RewardTheme(4, "Zachód", 5, 0xFFAA5E56, 0xFFF2B79C),
        RewardTheme(5, "Atrament", 8, 0xFF395687, 0xFFA4A8D9),
        RewardTheme(6, "Bursztyn", 12, 0xFF98702D, 0xFFE5C77C),
        RewardTheme(7, "Mięta", 16, 0xFF477563, 0xFFB6DECD),
        RewardTheme(8, "Liliowy sen", 22, 0xFF7666A2, 0xFFE4D9FC),
        RewardTheme(9, "Ocean", 30, 0xFF176F82, 0xFF9EDFE8),
        RewardTheme(10, "Różany zmierzch", 40, 0xFF9F526D, 0xFFF6BED4),
        RewardTheme(11, "Północny las", 50, 0xFF44654F, 0xFFA2C7AB)
    )

    private val petNames = listOf("Kot Koko", "Lis Figa", "Sowa Luna", "Królik Puszek",
        "Miś Bruno", "Smok Iskra", "Panda Momo", "Aksolotl Bąbel")
    private val evolutionNames = listOf("Złoty", "Nocny", "Gwiezdny", "Leśny",
        "Kryształowy", "Polarny", "Tęczowy")

    /** Cumulative whole reading minutes required to enter the given level. */
    fun minutesForLevel(level: Int): Long {
        val steps = (level.coerceAtLeast(1) - 1).toLong()
        return steps * 15L + steps * (steps - 1L) * 5L / 2L
    }

    fun progress(totalSeconds: Long): ReaderLevel {
        val minutes = totalSeconds.coerceAtLeast(0L) / 60L
        var level = 1
        while (level < 10_000 && minutes >= minutesForLevel(level + 1)) level++
        val start = minutesForLevel(level)
        val size = (minutesForLevel(level + 1) - start).coerceAtLeast(1L)
        return ReaderLevel(level, minutes, (minutes - start).coerceIn(0L, size), size)
    }

    /** Milestone medals are permanent, deterministic unlocks from the lifetime level. */
    val milestones = listOf(
        2 to "Pierwsze rozdziały",
        5 to "Wieczorny czytelnik",
        10 to "Strażnik opowieści",
        20 to "Odkrywca światów",
        35 to "Mistrz biblioteki",
        50 to "Legenda Librarium",
        100 to "Wieczny czytelnik"
    )

    fun nextMilestone(level: Int): Pair<Int, String>? =
        milestones.firstOrNull { it.first > level }

    fun unlockedMilestones(level: Int): List<Pair<Int, String>> =
        milestones.filter { it.first <= level }

    fun isThemeUnlocked(themeId: Int, level: Int): Boolean =
        themes.firstOrNull { it.id == themeId }?.requiredLevel?.let { level >= it } ?: false

    /** Every level awards one distinct collectible pet, including new evolutions after level 8. */
    fun petForLevel(level: Int): ReaderPet {
        val safe = level.coerceAtLeast(1)
        val species = (safe - 1) % petNames.size
        val evolution = (safe - 1) / petNames.size
        val prefix = if (evolution == 0) "" else
            (evolutionNames[(evolution - 1) % evolutionNames.size] + " ")
        val variant = if (evolution > evolutionNames.size) " " + (evolution + 1) else ""
        return ReaderPet(safe, prefix + petNames[species] + variant, species, evolution)
    }

    /**
     * One-time migration from existing SQLite reading sessions. Later rewards have their own
     * lifetime counter, so deleting a book cannot revoke already earned unlocks.
     */
    @Synchronized
    fun totalSeconds(context: Context, existingReadingSeconds: () -> Long): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(INITIALIZED, false)) {
            prefs.edit {
                putLong(TOTAL_SECONDS, existingReadingSeconds().coerceAtLeast(0L))
                putBoolean(INITIALIZED, true)
            }
        }
        return prefs.getLong(TOTAL_SECONDS, 0L).coerceAtLeast(0L)
    }

    /**
     * Merges restored backup reading progress without losing local progress or allowing old
     * backups to replay already-credited milestones.
     */
    @Synchronized
    fun mergeBackupRewards(
        context: Context,
        maxExistingReadingSeconds: () -> Long,
        restoredSeconds: Long?,
        restoredSelectedPet: Int?
    ): Long {
        val currentTotal = totalSeconds(context, maxExistingReadingSeconds)
        val mergedSeconds = maxOf(
            currentTotal,
            (restoredSeconds ?: 0L).coerceAtLeast(0L),
            maxExistingReadingSeconds().coerceAtLeast(0L)
        )
        val level = progress(mergedSeconds).level.coerceAtLeast(1)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existingPet = if (prefs.contains(SELECTED_PET)) prefs.getInt(SELECTED_PET, 1) else null
        val mergedPet = (existingPet ?: restoredSelectedPet ?: 1).coerceIn(1, level)
        prefs.edit(commit = true) {
            putLong(TOTAL_SECONDS, mergedSeconds)
            putBoolean(INITIALIZED, true)
            putInt(SELECTED_PET, mergedPet)
        }
        return mergedSeconds
    }

    /**
     * Only substantive completed foreground sessions earn rewards. 90-minute per-session
     * ceiling avoids accidental overnight XP accrual; this is not an attention detector.
     */
    @Synchronized
    fun credit(context: Context, sessionSeconds: Int): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prior = prefs.getLong(TOTAL_SECONDS, 0L).coerceAtLeast(0L)
        if (sessionSeconds < 60 || !prefs.getBoolean(INITIALIZED, false)) return prior
        val addition = sessionSeconds.coerceAtMost(90 * 60).toLong()
        val next = if (Long.MAX_VALUE - prior < addition) Long.MAX_VALUE else prior + addition
        prefs.edit { putLong(TOTAL_SECONDS, next) }
        ReadingGame.earnForReading(context, prior, next)
        return next
    }

    fun selectedPet(context: Context, level: Int): Int {
        val requested = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(SELECTED_PET, 1)
        return requested.coerceIn(1, level.coerceAtLeast(1))
    }

    fun choosePet(context: Context, unlockLevel: Int, currentLevel: Int): Boolean {
        if (unlockLevel !in 1..currentLevel) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putInt(SELECTED_PET, unlockLevel) }
        return true
    }
}
