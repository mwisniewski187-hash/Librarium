package pl.librarium

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONObject

/** Three per-companion evolutionary stages unlocked by accumulated bond XP. */
internal enum class EvolutionStage(
    val stage: Int,
    val titlePl: String,
    val requiredBondXp: Int,
    val passiveHintPl: String
) {
    STAGE_1(1, "Młody Uczeń", 0, "Początek wspólnej drogi"),
    STAGE_2(2, "Strażnik Pergaminu", 120, "+10% więzi za ukończone wyprawy"),
    STAGE_3(3, "Arcymistrz Biblioteki", 360, "Mistrzowska korona i aura runiczna");

    val numeral: String
        get() = when (this) {
            STAGE_1 -> "I"
            STAGE_2 -> "II"
            STAGE_3 -> "III"
        }

    fun next(): EvolutionStage? = when (this) {
        STAGE_1 -> STAGE_2
        STAGE_2 -> STAGE_3
        STAGE_3 -> null
    }

    companion object {
        fun fromStage(stage: Int): EvolutionStage = when {
            stage >= 3 -> STAGE_3
            stage == 2 -> STAGE_2
            else -> STAGE_1
        }

        fun forBondXp(bondXp: Int): EvolutionStage {
            val safeXp = bondXp.coerceAtLeast(0)
            return when {
                safeXp >= STAGE_3.requiredBondXp -> STAGE_3
                safeXp >= STAGE_2.requiredBondXp -> STAGE_2
                else -> STAGE_1
            }
        }
    }
}

internal data class CompanionEvolutionState(
    val petUnlockLevel: Int,
    val bondXp: Int,
    val unlockedStage: EvolutionStage,
    val displayStage: EvolutionStage,
    val nextStage: EvolutionStage?,
    val progressToNext: Float
)

/** Device-local persistence and backup merge for per-companion evolution progress. */
internal object CompanionEvolution {
    private const val PREFS_NAME = "companion_evolution"
    private const val KEY_BOND_PREFIX = "bond_"
    private const val KEY_DISPLAY_PREFIX = "display_"
    private const val JSON_BOND_XP = "bond_xp"
    private const val JSON_DISPLAY_STAGES = "display_stages"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun bondKey(petUnlockLevel: Int): String = KEY_BOND_PREFIX + petUnlockLevel.coerceAtLeast(1)

    private fun displayKey(petUnlockLevel: Int): String = KEY_DISPLAY_PREFIX + petUnlockLevel.coerceAtLeast(1)

    fun stateFor(context: Context, petUnlockLevel: Int): CompanionEvolutionState {
        val safePet = petUnlockLevel.coerceAtLeast(1)
        val p = prefs(context)
        val bondXp = p.getInt(bondKey(safePet), 0).coerceAtLeast(0)
        val unlockedStage = EvolutionStage.forBondXp(bondXp)
        val displayKey = displayKey(safePet)
        val rawDisplay = if (p.contains(displayKey)) p.getInt(displayKey, unlockedStage.stage) else null
        val displayStage = if (rawDisplay != null && rawDisplay in 1..unlockedStage.stage) {
            EvolutionStage.fromStage(rawDisplay)
        } else {
            unlockedStage
        }
        val nextStage = unlockedStage.next()
        val progressToNext = if (nextStage == null) {
            1f
        } else {
            val span = (nextStage.requiredBondXp - unlockedStage.requiredBondXp).coerceAtLeast(1)
            ((bondXp - unlockedStage.requiredBondXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
        return CompanionEvolutionState(
            petUnlockLevel = safePet,
            bondXp = bondXp,
            unlockedStage = unlockedStage,
            displayStage = displayStage,
            nextStage = nextStage,
            progressToNext = progressToNext
        )
    }

    @Synchronized
    fun awardBondXp(context: Context, petUnlockLevel: Int, amount: Int): CompanionEvolutionState {
        val safePet = petUnlockLevel.coerceAtLeast(1)
        if (amount <= 0) return stateFor(context, safePet)
        val p = prefs(context)
        val current = p.getInt(bondKey(safePet), 0).coerceAtLeast(0)
        val nextXp = (current.toLong() + amount.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        p.edit(commit = true) {
            putInt(bondKey(safePet), nextXp)
        }
        return stateFor(context, safePet)
    }

    @Synchronized
    fun setDisplayStage(context: Context, petUnlockLevel: Int, stage: Int): Boolean {
        val safePet = petUnlockLevel.coerceAtLeast(1)
        val state = stateFor(context, safePet)
        if (stage !in 1..state.unlockedStage.stage) return false
        prefs(context).edit(commit = true) {
            putInt(displayKey(safePet), stage)
        }
        return true
    }

    fun activeDisplayStage(context: Context, petUnlockLevel: Int): Int =
        stateFor(context, petUnlockLevel).displayStage.stage

    fun stageDialogue(petName: String, stage: EvolutionStage): String {
        val name = petName.trim().ifBlank { "Chowaniec" }
        return when (stage) {
            EvolutionStage.STAGE_1 ->
                "$name uważnie śledzi pierwsze strony i uczy się u Twojego boku."
            EvolutionStage.STAGE_2 ->
                "$name strzeże Twoich pergaminów i wzmacnia więź po każdej wyprawie."
            EvolutionStage.STAGE_3 ->
                "$name nosi koronę Arcymistrza Biblioteki, a runy rozświetlają lekturę!"
        }
    }

    fun prefsSnapshotJson(context: Context): JSONObject {
        val p = prefs(context)
        val bondMap = JSONObject()
        val displayMap = JSONObject()
        for ((key, value) in p.all) {
            when {
                key.startsWith(KEY_BOND_PREFIX) -> {
                    val petId = key.removePrefix(KEY_BOND_PREFIX).toIntOrNull()?.takeIf { it >= 1 } ?: continue
                    val xp = (value as? Number)?.toInt()?.coerceAtLeast(0) ?: continue
                    if (xp > 0) bondMap.put(petId.toString(), xp)
                }
                key.startsWith(KEY_DISPLAY_PREFIX) -> {
                    val petId = key.removePrefix(KEY_DISPLAY_PREFIX).toIntOrNull()?.takeIf { it >= 1 } ?: continue
                    val stage = (value as? Number)?.toInt()?.takeIf { it in 1..3 } ?: continue
                    displayMap.put(petId.toString(), stage)
                }
            }
        }
        return JSONObject()
            .put("version", 1)
            .put(JSON_BOND_XP, bondMap)
            .put(JSON_DISPLAY_STAGES, displayMap)
    }

    @Synchronized
    fun restoreFromBackup(context: Context, json: JSONObject) {
        val p = prefs(context)
        val localXp = linkedMapOf<Int, Int>()
        val localDisplay = linkedMapOf<Int, Int>()
        for ((key, value) in p.all) {
            when {
                key.startsWith(KEY_BOND_PREFIX) -> {
                    val petId = key.removePrefix(KEY_BOND_PREFIX).toIntOrNull()?.takeIf { it >= 1 } ?: continue
                    val xp = (value as? Number)?.toInt()?.coerceAtLeast(0) ?: continue
                    localXp[petId] = xp
                }
                key.startsWith(KEY_DISPLAY_PREFIX) -> {
                    val petId = key.removePrefix(KEY_DISPLAY_PREFIX).toIntOrNull()?.takeIf { it >= 1 } ?: continue
                    val stage = (value as? Number)?.toInt()?.takeIf { it in 1..3 } ?: continue
                    localDisplay[petId] = stage
                }
            }
        }

        val backupXp = linkedMapOf<Int, Int>()
        json.optJSONObject(JSON_BOND_XP)?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val petId = rawKey.toIntOrNull()?.takeIf { it >= 1 } ?: continue
                val xp = obj.optInt(rawKey, 0).coerceAtLeast(0)
                if (xp > 0) backupXp[petId] = xp
            }
        }

        val backupDisplay = linkedMapOf<Int, Int>()
        json.optJSONObject(JSON_DISPLAY_STAGES)?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val petId = rawKey.toIntOrNull()?.takeIf { it >= 1 } ?: continue
                val stage = obj.optInt(rawKey, 0).takeIf { it in 1..3 } ?: continue
                backupDisplay[petId] = stage
            }
        }

        // Also accept flat key maps if provided directly.
        val flatKeys = json.keys()
        while (flatKeys.hasNext()) {
            val rawKey = flatKeys.next()
            when {
                rawKey.startsWith(KEY_BOND_PREFIX) -> {
                    val petId = rawKey.removePrefix(KEY_BOND_PREFIX).toIntOrNull()?.takeIf { it >= 1 } ?: continue
                    val xp = readWrappedInt(json, rawKey)?.coerceAtLeast(0) ?: continue
                    if (xp > 0) backupXp[petId] = maxOf(backupXp[petId] ?: 0, xp)
                }
                rawKey.startsWith(KEY_DISPLAY_PREFIX) -> {
                    val petId = rawKey.removePrefix(KEY_DISPLAY_PREFIX).toIntOrNull()?.takeIf { it >= 1 } ?: continue
                    val stage = readWrappedInt(json, rawKey)?.takeIf { it in 1..3 } ?: continue
                    backupDisplay[petId] = stage
                }
            }
        }

        val allPets = (localXp.keys + backupXp.keys + localDisplay.keys + backupDisplay.keys).toSortedSet()
        if (allPets.isEmpty()) return

        p.edit(commit = true) {
            for (petId in allPets) {
                val mergedXp = maxOf(localXp[petId] ?: 0, backupXp[petId] ?: 0)
                val unlocked = EvolutionStage.forBondXp(mergedXp)
                if (mergedXp > 0 || p.contains(bondKey(petId))) {
                    putInt(bondKey(petId), mergedXp)
                }
                val validLocal = localDisplay[petId]?.takeIf { it in 1..unlocked.stage }
                val validBackup = backupDisplay[petId]?.takeIf { it in 1..unlocked.stage }
                val chosenDisplay = validLocal ?: validBackup
                if (chosenDisplay != null) {
                    putInt(displayKey(petId), chosenDisplay)
                } else {
                    remove(displayKey(petId))
                }
            }
        }
    }

    private fun readWrappedInt(json: JSONObject, key: String): Int? {
        val wrapped = json.optJSONObject(key)
        if (wrapped != null && wrapped.has("value")) return wrapped.optInt("value")
        return if (json.has(key)) json.optInt(key) else null
    }
}
