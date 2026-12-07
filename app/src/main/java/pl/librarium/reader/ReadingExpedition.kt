package pl.librarium.reader

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Focus expedition presets that turn reader sessions into dungeon marches with
 * Sparks, companion Bond XP, and boss damage rewards.
 */
internal enum class ExpeditionPreset(
    val id: String,
    val labelPl: String,
    val durationMinutes: Int,
    val baseSparks: Int,
    val baseBondXp: Int,
    val baseBossDamage: Int
) {
    QUICK_15("quick_15", "15 min · Zwiad", 15, 10, 20, 15),
    STANDARD_25("standard_25", "25 min · Wyprawa", 25, 18, 35, 30),
    DEEP_45("deep_45", "45 min · Głęboki Loch", 45, 35, 65, 55),
    UNTIL_CHAPTER("until_chapter", "Do końca rozdziału", 0, 15, 30, 25);

    companion object {
        fun fromId(raw: String?): ExpeditionPreset {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.id.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: STANDARD_25
        }
    }
}

/** Snapshot of an in-progress reader focus expedition. */
internal data class ActiveExpedition(
    val preset: ExpeditionPreset,
    val startedAtMs: Long,
    val elapsedSeconds: Int,
    val collapsed: Boolean = false
) {
    val targetSeconds: Int
        get() = (preset.durationMinutes * 60).coerceAtLeast(0)

    val fraction: Float
        get() = if (targetSeconds <= 0) {
            0f
        } else {
            (elapsedSeconds.coerceAtLeast(0).toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
        }

    val remainingSeconds: Int
        get() = if (targetSeconds <= 0) {
            0
        } else {
            (targetSeconds - elapsedSeconds.coerceAtLeast(0)).coerceAtLeast(0)
        }

    fun isReadyToClaim(chapterCompleted: Boolean): Boolean =
        if (preset == ExpeditionPreset.UNTIL_CHAPTER) {
            chapterCompleted
        } else {
            elapsedSeconds >= targetSeconds
        }
}

/** Calculated rewards yielded by a completed expedition chest. */
internal data class ExpeditionLoot(
    val preset: ExpeditionPreset,
    val sparks: Int,
    val bondXp: Int,
    val bossDamage: Int,
    val completedCount: Int
)

/** Formats non-negative seconds as zero-padded `MM:SS` for HUD timers. */
internal fun formatExpeditionTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

/** Persistent store for completed reading expeditions, total focus minutes, and backup merge. */
internal object ReadingExpeditionStore {
    private const val PREFS_NAME = "reading_expeditions"
    private const val KEY_COMPLETED_COUNT = "completed_count"
    private const val KEY_TOTAL_FOCUS_MINUTES = "total_focus_minutes"
    private const val KEY_LAST_PRESET = "last_preset"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun completedCount(context: Context): Int =
        prefs(context).getInt(KEY_COMPLETED_COUNT, 0).coerceAtLeast(0)

    fun totalFocusMinutes(context: Context): Long =
        prefs(context).getLong(KEY_TOTAL_FOCUS_MINUTES, 0L).coerceAtLeast(0L)

    fun lastPreset(context: Context): ExpeditionPreset =
        ExpeditionPreset.fromId(prefs(context).getString(KEY_LAST_PRESET, ExpeditionPreset.STANDARD_25.id))

    @Synchronized
    fun saveLastPreset(context: Context, preset: ExpeditionPreset) {
        prefs(context).edit(commit = true) {
            putString(KEY_LAST_PRESET, preset.id)
        }
    }

    fun calculateLoot(preset: ExpeditionPreset, stageBonusPercent: Int = 0): ExpeditionLoot {
        val safeBonus = stageBonusPercent.coerceAtLeast(0)
        fun scale(base: Int): Int =
            ((base * (100 + safeBonus)) / 100f).roundToInt().coerceAtLeast(base)
        return ExpeditionLoot(
            preset = preset,
            sparks = scale(preset.baseSparks),
            bondXp = scale(preset.baseBondXp),
            bossDamage = scale(preset.baseBossDamage),
            completedCount = 0
        )
    }

    @Synchronized
    fun recordCompletion(
        context: Context,
        preset: ExpeditionPreset,
        elapsedSeconds: Int,
        stageBonusPercent: Int = 0
    ): ExpeditionLoot {
        val addedMinutes = elapsedSeconds.coerceAtLeast(0).toLong() / 60L
        val nextCount = completedCount(context) + 1
        val nextMinutes = totalFocusMinutes(context) + addedMinutes
        prefs(context).edit(commit = true) {
            putInt(KEY_COMPLETED_COUNT, nextCount)
            putLong(KEY_TOTAL_FOCUS_MINUTES, nextMinutes)
            putString(KEY_LAST_PRESET, preset.id)
        }
        return calculateLoot(preset, stageBonusPercent).copy(completedCount = nextCount)
    }

    fun prefsSnapshotJson(context: Context): JSONObject =
        JSONObject()
            .put(KEY_COMPLETED_COUNT, completedCount(context))
            .put(KEY_TOTAL_FOCUS_MINUTES, totalFocusMinutes(context))
            .put(KEY_LAST_PRESET, lastPreset(context).id)

    @Synchronized
    fun restoreFromBackup(context: Context, json: JSONObject) {
        val p = prefs(context)
        val mergedCount = maxOf(
            completedCount(context),
            readInt(json, KEY_COMPLETED_COUNT).coerceAtLeast(0)
        )
        val mergedMinutes = maxOf(
            totalFocusMinutes(context),
            readLong(json, KEY_TOTAL_FOCUS_MINUTES).coerceAtLeast(0L)
        )
        val localPresetRaw = p.getString(KEY_LAST_PRESET, null)
        val backupPresetRaw = readString(json, KEY_LAST_PRESET).takeIf { it.isNotBlank() }
        val mergedPreset = when {
            !localPresetRaw.isNullOrBlank() -> ExpeditionPreset.fromId(localPresetRaw)
            backupPresetRaw != null -> ExpeditionPreset.fromId(backupPresetRaw)
            else -> ExpeditionPreset.STANDARD_25
        }
        p.edit(commit = true) {
            putInt(KEY_COMPLETED_COUNT, mergedCount)
            putLong(KEY_TOTAL_FOCUS_MINUTES, mergedMinutes)
            putString(KEY_LAST_PRESET, mergedPreset.id)
        }
    }

    private fun readInt(json: JSONObject, key: String): Int {
        val wrapped = json.optJSONObject(key)
        if (wrapped != null && wrapped.has("value")) return wrapped.optInt("value", 0)
        return json.optInt(key, 0)
    }

    private fun readLong(json: JSONObject, key: String): Long {
        val wrapped = json.optJSONObject(key)
        if (wrapped != null && wrapped.has("value")) return wrapped.optLong("value", 0L)
        return json.optLong(key, 0L)
    }

    private fun readString(json: JSONObject, key: String): String {
        val wrapped = json.optJSONObject(key)
        if (wrapped != null && wrapped.has("value")) return wrapped.optString("value", "")
        return json.optString(key, "")
    }
}
