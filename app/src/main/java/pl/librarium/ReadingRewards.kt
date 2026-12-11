package pl.librarium

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject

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
    private const val BONUS_XP_SECONDS = "bonus_xp_seconds"
    private const val SELECTED_PET = "selected_pet_level"
    private const val UNLOCKED_THEMES_SPARKS = "unlocked_themes_sparks"
    private const val UNLOCKED_PETS_SPARKS = "unlocked_pets_sparks"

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

    fun themeSparkCost(themeId: Int): Int = when (themeId) {
        0, 1, 2 -> 0
        3 -> 15
        4 -> 25
        5 -> 40
        6 -> 55
        7 -> 70
        8 -> 90
        9 -> 120
        10 -> 150
        11 -> 200
        else -> 0
    }

    fun petSparkCost(unlockLevel: Int): Int =
        if (unlockLevel <= 1) 0 else (unlockLevel * 6).coerceIn(10, 250)

    fun unlockedThemesWithSparks(context: Context): Set<Int> {
        val valid = themes.map { it.id }.toSet()
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(UNLOCKED_THEMES_SPARKS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .filterTo(mutableSetOf()) { it in valid }
    }

    fun unlockedPetsWithSparks(context: Context): Set<Int> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(UNLOCKED_PETS_SPARKS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .filterTo(mutableSetOf()) { it >= 1 }

    fun isThemeUnlocked(context: Context, themeId: Int, level: Int): Boolean =
        isThemeUnlocked(themeId, level) || themeId in unlockedThemesWithSparks(context)

    @Synchronized
    fun unlockThemeWithSparks(context: Context, themeId: Int, currentLevel: Int): Boolean {
        if (themes.none { it.id == themeId }) return false
        if (isThemeUnlocked(context, themeId, currentLevel)) return false
        val cost = themeSparkCost(themeId)
        if (cost <= 0 || !ReadingGame.spendSparks(context, cost)) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(UNLOCKED_THEMES_SPARKS, emptySet()).orEmpty() +
            themeId.toString()).toSet()
        prefs.edit(commit = true) { putStringSet(UNLOCKED_THEMES_SPARKS, next) }
        return true
    }

    fun isPetUnlocked(context: Context, petLevel: Int, readerLevel: Int): Boolean =
        petLevel in 1..readerLevel.coerceAtLeast(1) || petLevel in unlockedPetsWithSparks(context)

    @Synchronized
    fun unlockPetWithSparks(context: Context, petLevel: Int, readerLevel: Int): Boolean {
        if (petLevel < 1) return false
        if (isPetUnlocked(context, petLevel, readerLevel)) return false
        val cost = petSparkCost(petLevel)
        if (cost <= 0 || !ReadingGame.spendSparks(context, cost)) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(UNLOCKED_PETS_SPARKS, emptySet()).orEmpty() +
            petLevel.toString()).toSet()
        prefs.edit(commit = true) { putStringSet(UNLOCKED_PETS_SPARKS, next) }
        return true
    }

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

    fun bonusXpSeconds(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(BONUS_XP_SECONDS, 0L)
            .coerceAtLeast(0L)

    @Synchronized
    fun addBonusXpSeconds(context: Context, seconds: Long): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getLong(BONUS_XP_SECONDS, 0L).coerceAtLeast(0L)
        val addition = seconds.coerceAtLeast(0L)
        if (addition == 0L) return current
        val next = if (Long.MAX_VALUE - current < addition) Long.MAX_VALUE else current + addition
        prefs.edit(commit = true) { putLong(BONUS_XP_SECONDS, next) }
        return next
    }

    @Synchronized
    fun addBonusXpMinutes(context: Context, minutes: Int): Long =
        addBonusXpSeconds(context, minutes.coerceAtLeast(0).toLong() * 60L)

    fun totalEffectiveSeconds(context: Context, readingSeconds: Long): Long {
        val base = readingSeconds.coerceAtLeast(0L)
        val bonus = bonusXpSeconds(context)
        return if (Long.MAX_VALUE - base < bonus) Long.MAX_VALUE else base + bonus
    }

    fun totalEffectiveSeconds(context: Context, existingReadingSeconds: () -> Long): Long =
        totalEffectiveSeconds(context, totalSeconds(context, existingReadingSeconds))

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
        val level = progress(totalEffectiveSeconds(context, mergedSeconds)).level.coerceAtLeast(1)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existingPet = if (prefs.contains(SELECTED_PET)) prefs.getInt(SELECTED_PET, 1) else null
        val candidatePet = existingPet ?: restoredSelectedPet ?: 1
        val mergedPet = if (isPetUnlocked(context, candidatePet, level)) candidatePet
            else candidatePet.coerceIn(1, level)
        prefs.edit(commit = true) {
            putLong(TOTAL_SECONDS, mergedSeconds)
            putBoolean(INITIALIZED, true)
            putInt(SELECTED_PET, mergedPet)
        }
        return mergedSeconds
    }

    @Synchronized
    fun mergeExtraBackupRewards(context: Context, source: JSONObject, restoredSelectedPet: Int?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val localBonus = bonusXpSeconds(context)
        val backupBonus = source.optJSONObject(BONUS_XP_SECONDS)
            ?.takeIf { it.optString("kind") == "long" || it.optString("kind") == "int" }
            ?.optLong("value", 0L)
            ?.coerceAtLeast(0L) ?: 0L
        val mergedBonus = maxOf(localBonus, backupBonus)

        val validThemes = themes.map { it.id }.toSet()
        val localThemes = unlockedThemesWithSparks(context)
        val backupThemes = mutableSetOf<Int>()
        source.optJSONObject(UNLOCKED_THEMES_SPARKS)
            ?.takeIf { it.optString("kind") == "set" }
            ?.optJSONArray("value")
            ?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).toIntOrNull()?.takeIf { it in validThemes }?.let { backupThemes += it }
                }
            }
        val mergedThemes = (localThemes + backupThemes).map { it.toString() }.toSet()

        val localPets = unlockedPetsWithSparks(context)
        val backupPets = mutableSetOf<Int>()
        source.optJSONObject(UNLOCKED_PETS_SPARKS)
            ?.takeIf { it.optString("kind") == "set" }
            ?.optJSONArray("value")
            ?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).toIntOrNull()?.takeIf { it >= 1 }?.let { backupPets += it }
                }
            }
        val mergedPets = (localPets + backupPets).map { it.toString() }.toSet()

        val reading = prefs.getLong(TOTAL_SECONDS, 0L).coerceAtLeast(0L)
        val effective = if (Long.MAX_VALUE - reading < mergedBonus) Long.MAX_VALUE else reading + mergedBonus
        val level = progress(effective).level.coerceAtLeast(1)
        val candidatePet = if (prefs.contains(SELECTED_PET)) prefs.getInt(SELECTED_PET, 1)
            else (restoredSelectedPet ?: 1)
        val mergedPet = if (candidatePet in 1..level || candidatePet in (localPets + backupPets)) {
            candidatePet
        } else {
            candidatePet.coerceIn(1, level)
        }

        prefs.edit(commit = true) {
            putLong(BONUS_XP_SECONDS, mergedBonus)
            putStringSet(UNLOCKED_THEMES_SPARKS, mergedThemes)
            putStringSet(UNLOCKED_PETS_SPARKS, mergedPets)
            putInt(SELECTED_PET, mergedPet)
        }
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
        return if (isPetUnlocked(context, requested, level)) requested
        else requested.coerceIn(1, level.coerceAtLeast(1))
    }

    fun choosePet(context: Context, unlockLevel: Int, currentLevel: Int): Boolean {
        if (!isPetUnlocked(context, unlockLevel, currentLevel)) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit(commit = true) { putInt(SELECTED_PET, unlockLevel) }
        return true
    }
}
