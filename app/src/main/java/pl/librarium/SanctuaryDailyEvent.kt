package pl.librarium

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.time.LocalDate

/** Three deterministic RPG Sanctuary encounter archetypes rotated by `epochDay % 3`. */
internal enum class SanctuaryEventArchetype(
    val id: String,
    val titlePl: String,
    val narrativePl: String
) {
    WANDERING_MERCHANT(
        id = "WANDERING_MERCHANT",
        titlePl = "Wędrowny Kupiec Zwojów",
        narrativePl = "U bram Sanktuarium zatrzymał się zakapturzony handlarz z pękiem lśniących zwojów i runicznych talizmanów."
    ),
    RUNE_CHEST(
        id = "RUNE_CHEST",
        titlePl = "Tajemnicza Skrzynia Run",
        narrativePl = "Pomiędzy regałami pojawiła się okuta dębowa skrzynia z trzema jarzącymi się pieczęciami."
    ),
    SAGE_RIDDLE(
        id = "SAGE_RIDDLE",
        titlePl = "Zagadka Mędrca",
        narrativePl = "Stary kronikarz pyta: «Co rośnie tym bardziej, im więcej z niego czerpiesz dla umysłu?»"
    )
}

internal data class DailyEventChoice(
    val id: String,
    val labelPl: String,
    val descriptionPl: String,
    val sparksReward: Int,
    val bondXpReward: Int,
    val bossDamageReward: Int
)

internal data class DailySanctuaryEncounter(
    val epochDay: Long,
    val archetypeId: String,
    val titlePl: String,
    val narrativePl: String,
    val resolvedChoiceId: String?,
    val choices: List<DailyEventChoice>
)

internal data class DailyEventResolution(
    val choice: DailyEventChoice,
    val sparksAwarded: Int,
    val bondXpAwarded: Int,
    val bossDamageAwarded: Int
)

/**
 * Daily 16-bit RPG Sanctuary encounter system: one deterministic encounter per calendar day
 * (`epochDay % 3`), persisted locally in `"sanctuary_events"` and exportable via JSON backup.
 */
internal object SanctuaryDailyEvent {
    private const val PREFS = "sanctuary_events"
    private const val KEY_LAST_RESOLVED_DAY = "last_resolved_epoch_day"
    private const val KEY_LAST_RESOLVED_CHOICE = "last_resolved_choice_id"
    private const val KEY_RESOLVED_HISTORY = "resolved_history_json"
    private const val MAX_HISTORY_ENTRIES = 60

    private val archetypeChoices: Map<SanctuaryEventArchetype, List<DailyEventChoice>> = mapOf(
        SanctuaryEventArchetype.WANDERING_MERCHANT to listOf(
            DailyEventChoice(
                id = "merchant_sparks",
                labelPl = "Wymień zapiski na Iskry",
                descriptionPl = "Kupiec płaci garścią Iskier za Twoje ostatnie notatki z lektury.",
                sparksReward = 12,
                bondXpReward = 2,
                bossDamageReward = 0
            ),
            DailyEventChoice(
                id = "merchant_bond",
                labelPl = "Kup przysmak chowańca",
                descriptionPl = "Aromatyczne zioła wzmacniają więź i dodają doświadczenia towarzyszowi.",
                sparksReward = 4,
                bondXpReward = 10,
                bossDamageReward = 0
            ),
            DailyEventChoice(
                id = "merchant_blade",
                labelPl = "Naostrz runiczne ostrze",
                descriptionPl = "Kupiec namaszcza klingę wymierzoną w aktywnego Bossa Gildii.",
                sparksReward = 4,
                bondXpReward = 0,
                bossDamageReward = 15
            )
        ),
        SanctuaryEventArchetype.RUNE_CHEST to listOf(
            DailyEventChoice(
                id = "chest_gold",
                labelPl = "Otwórz złotą pieczęć",
                descriptionPl = "Ze skrzyni wysypuje się deszcz czystych Iskier skryby.",
                sparksReward = 15,
                bondXpReward = 0,
                bossDamageReward = 0
            ),
            DailyEventChoice(
                id = "chest_emerald",
                labelPl = "Otwórz szmaragdową pieczęć",
                descriptionPl = "Ciepła energia krzepi chowańca i podnosi jego poziom więzi.",
                sparksReward = 5,
                bondXpReward = 12,
                bossDamageReward = 0
            ),
            DailyEventChoice(
                id = "chest_crimson",
                labelPl = "Otwórz karmazynową pieczęć",
                descriptionPl = "Runiczny grom uderza prosto w aktywnego Bossa Gildii.",
                sparksReward = 5,
                bondXpReward = 2,
                bossDamageReward = 18
            )
        ),
        SanctuaryEventArchetype.SAGE_RIDDLE to listOf(
            DailyEventChoice(
                id = "riddle_wisdom",
                labelPl = "Odpowiedz: «Wiedza z ksiąg»",
                descriptionPl = "Mędrzec uśmiecha się i obdarza Cię Iskrami, nauką oraz ciosem w bossa.",
                sparksReward = 10,
                bondXpReward = 8,
                bossDamageReward = 5
            ),
            DailyEventChoice(
                id = "riddle_companion",
                labelPl = "Wskaż na chowańca",
                descriptionPl = "Mędrzec chwali wspólną drogę czytelnika i towarzysza lektury.",
                sparksReward = 6,
                bondXpReward = 14,
                bossDamageReward = 0
            ),
            DailyEventChoice(
                id = "riddle_sword",
                labelPl = "Wyrecytuj przysięgę skryby",
                descriptionPl = "Słowa przysięgi osłabiają mrocznych strażników Gildii.",
                sparksReward = 6,
                bondXpReward = 4,
                bossDamageReward = 20
            )
        )
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun currentEpochDay(): Long = LocalDate.now().toEpochDay()

    fun archetypeForDay(epochDay: Long): SanctuaryEventArchetype {
        val index = Math.floorMod(epochDay, SanctuaryEventArchetype.entries.size)
        return SanctuaryEventArchetype.entries[index]
    }

    fun todayEncounter(
        context: Context,
        epochDay: Long = currentEpochDay()
    ): DailySanctuaryEncounter {
        val archetype = archetypeForDay(epochDay)
        val p = prefs(context)
        val resolvedId = resolvedChoiceIdForDay(p, epochDay)
        return DailySanctuaryEncounter(
            epochDay = epochDay,
            archetypeId = archetype.id,
            titlePl = archetype.titlePl,
            narrativePl = archetype.narrativePl,
            resolvedChoiceId = resolvedId,
            choices = archetypeChoices.getValue(archetype)
        )
    }

    /**
     * Resolves today's Sanctuary encounter at most once per calendar [epochDay].
     * Returns `null` if today's event was already resolved or [choiceId] is unknown.
     */
    @Synchronized
    fun resolveChoice(
        context: Context,
        choiceId: String,
        epochDay: Long = currentEpochDay()
    ): DailyEventResolution? {
        val cleanId = choiceId.trim()
        if (cleanId.isEmpty()) return null
        val p = prefs(context)
        if (resolvedChoiceIdForDay(p, epochDay) != null) return null

        val encounter = todayEncounter(context, epochDay)
        val choice = encounter.choices.firstOrNull { it.id == cleanId } ?: return null

        val history = parseHistory(p.getString(KEY_RESOLVED_HISTORY, "").orEmpty()).toMutableMap()
        history[epochDay] = choice.id
        val trimmedHistory = trimHistory(history)

        val prevLastDay = p.getLong(KEY_LAST_RESOLVED_DAY, Long.MIN_VALUE)
        val nextLastDay = maxOf(prevLastDay, epochDay)
        val nextLastChoice = if (epochDay >= prevLastDay) {
            choice.id
        } else {
            p.getString(KEY_LAST_RESOLVED_CHOICE, "").orEmpty().ifBlank { choice.id }
        }

        p.edit(commit = true) {
            putLong(KEY_LAST_RESOLVED_DAY, nextLastDay)
            putString(KEY_LAST_RESOLVED_CHOICE, nextLastChoice)
            putString(KEY_RESOLVED_HISTORY, encodeHistory(trimmedHistory))
        }

        val sparksAwarded = choice.sparksReward.coerceAtLeast(0)
        val bondXpAwarded = choice.bondXpReward.coerceAtLeast(0)
        val rawBossDamage = choice.bossDamageReward.coerceAtLeast(0)
        if (sparksAwarded > 0) {
            ReadingGame.awardBonusSparks(context, sparksAwarded)
        }
        if (bondXpAwarded > 0) {
            ReadingRewards.addBonusXpMinutes(context, bondXpAwarded)
        }
        val bossDamageAwarded = if (rawBossDamage > 0) {
            val multiplier = ReadingAlchemy.bossDamageMultiplier(context).coerceAtLeast(1)
            ReadingGame.recordBossReadingProgress(context, rawBossDamage)
            rawBossDamage * multiplier
        } else {
            0
        }

        return DailyEventResolution(
            choice = choice,
            sparksAwarded = sparksAwarded,
            bondXpAwarded = bondXpAwarded,
            bossDamageAwarded = bossDamageAwarded
        )
    }

    fun prefsSnapshotJson(context: Context): JSONObject {
        val p = prefs(context)
        val history = parseHistory(p.getString(KEY_RESOLVED_HISTORY, "").orEmpty()).toMutableMap()
        val lastDay = p.getLong(KEY_LAST_RESOLVED_DAY, -1L)
        val lastChoice = p.getString(KEY_LAST_RESOLVED_CHOICE, "").orEmpty()
        if (lastDay >= 0L && lastChoice.isNotBlank() && lastDay !in history) {
            history[lastDay] = lastChoice
        }
        val trimmed = trimHistory(history)
        return JSONObject()
            .put(KEY_LAST_RESOLVED_DAY, lastDay)
            .put(KEY_LAST_RESOLVED_CHOICE, lastChoice)
            .put(KEY_RESOLVED_HISTORY, encodeHistory(trimmed))
    }

    @Synchronized
    fun restoreFromBackup(context: Context, json: JSONObject) {
        val p = prefs(context)
        val localHistory = parseHistory(p.getString(KEY_RESOLVED_HISTORY, "").orEmpty()).toMutableMap()
        val localLastDay = p.getLong(KEY_LAST_RESOLVED_DAY, -1L)
        val localLastChoice = p.getString(KEY_LAST_RESOLVED_CHOICE, "").orEmpty()
        if (localLastDay >= 0L && localLastChoice.isNotBlank() && localLastDay !in localHistory) {
            localHistory[localLastDay] = localLastChoice
        }

        val backupHistory = parseHistory(readString(json, KEY_RESOLVED_HISTORY)).toMutableMap()
        val backupLastDay = readLong(json, KEY_LAST_RESOLVED_DAY, -1L)
        val backupLastChoice = readString(json, KEY_LAST_RESOLVED_CHOICE)
        if (backupLastDay >= 0L && backupLastChoice.isNotBlank() && backupLastDay !in backupHistory) {
            backupHistory[backupLastDay] = backupLastChoice
        }

        val merged = LinkedHashMap<Long, String>()
        merged.putAll(backupHistory)
        // Local resolutions take precedence if the same calendar day was resolved locally.
        merged.putAll(localHistory)

        val trimmed = trimHistory(merged)
        val latestEntry = trimmed.maxByOrNull { it.key }
        val mergedLastDay = latestEntry?.key ?: maxOf(localLastDay, backupLastDay)
        val mergedLastChoice = latestEntry?.value ?: localLastChoice.ifBlank { backupLastChoice }

        p.edit(commit = true) {
            if (mergedLastDay >= 0L) {
                putLong(KEY_LAST_RESOLVED_DAY, mergedLastDay)
            }
            if (mergedLastChoice.isNotBlank()) {
                putString(KEY_LAST_RESOLVED_CHOICE, mergedLastChoice)
            }
            putString(KEY_RESOLVED_HISTORY, encodeHistory(trimmed))
        }
    }

    private fun resolvedChoiceIdForDay(
        p: android.content.SharedPreferences,
        epochDay: Long
    ): String? {
        val history = parseHistory(p.getString(KEY_RESOLVED_HISTORY, "").orEmpty())
        history[epochDay]?.takeIf { it.isNotBlank() }?.let { return it }
        if (p.getLong(KEY_LAST_RESOLVED_DAY, Long.MIN_VALUE) == epochDay) {
            return p.getString(KEY_LAST_RESOLVED_CHOICE, null)?.takeIf { it.isNotBlank() }
        }
        return null
    }

    private fun parseHistory(raw: String): Map<Long, String> {
        if (raw.isBlank()) return emptyMap()
        val out = linkedMapOf<Long, String>()
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val day = k.toLongOrNull() ?: continue
                val choiceId = obj.optString(k, "").trim()
                if (choiceId.isNotEmpty()) out[day] = choiceId
            }
        }
        return out
    }

    private fun trimHistory(history: Map<Long, String>): Map<Long, String> {
        if (history.size <= MAX_HISTORY_ENTRIES) return history.toSortedMap()
        val recent = history.entries.sortedByDescending { it.key }.take(MAX_HISTORY_ENTRIES)
        return recent.associate { it.key to it.value }.toSortedMap()
    }

    private fun encodeHistory(history: Map<Long, String>): String {
        val obj = JSONObject()
        for ((day, choiceId) in history) {
            if (choiceId.isNotBlank()) obj.put(day.toString(), choiceId)
        }
        return obj.toString()
    }

    private fun readLong(json: JSONObject, key: String, fallback: Long): Long {
        val wrapped = json.optJSONObject(key)
        if (wrapped != null && wrapped.has("value")) return wrapped.optLong("value", fallback)
        return if (json.has(key)) json.optLong(key, fallback) else fallback
    }

    private fun readString(json: JSONObject, key: String): String {
        val wrapped = json.optJSONObject(key)
        if (wrapped != null && wrapped.has("value")) return wrapped.optString("value", "")
        return json.optString(key, "")
    }
}
