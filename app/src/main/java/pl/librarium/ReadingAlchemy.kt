package pl.librarium

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject

/** Four RPG alchemy elixirs & scrolls purchasable with Sparks in the Alchemy Lab. */
enum class AlchemyElixir(
    val id: String,
    val namePl: String,
    val cost: Int,
    val badgeLabel: String,
    val description: String
) {
    STREAK_SHIELD("streak_shield", "Tarcza Serii", 25, "Tarcza", "Chroni passę dni przed 1 dniem przerwy"),
    XP_DOUBLE("xp_double", "Eliksir 2× XP", 30, "2×XP", "Podwaja zdobywane minuty XP przez 60 min"),
    SPARKS_BOOST("sparks_boost", "Zwój +50% Iskier", 20, "+50%✦", "Daje +50% Iskier za 3 ukończone rozdziały lub zadania"),
    BOSS_BLADE("boss_blade", "Ostrze na Bossów", 25, "2×Boss", "Podwaja obrażenia zadawane Bossom Gildii przez 24h")
}

/** Active alchemy buff with a concise badge label for HUD and Alchemy Lab rendering. */
data class ActiveBuff(
    val elixir: AlchemyElixir,
    val remainingLabel: String
)

/** Persistent device-local storage and rules for RPG alchemy elixirs and active buffs. */
object ReadingAlchemy {
    private const val PREFS = "reading_alchemy"
    private const val KEY_STREAK_SHIELDS = "streak_shields"
    private const val KEY_XP_DOUBLE_UNTIL_MS = "xp_double_until_ms"
    private const val KEY_SPARKS_BOOST_CHARGES = "sparks_boost_charges"
    private const val KEY_BOSS_BLADE_UNTIL_MS = "boss_blade_until_ms"

    private const val XP_DOUBLE_DURATION_MS = 60L * 60_000L
    private const val BOSS_BLADE_DURATION_MS = 24L * 60L * 60_000L
    private const val SPARKS_BOOST_CHARGES_PER_BREW = 3
    private const val MAX_STACK_COUNT = 99

    val elixirs: List<AlchemyElixir> get() = AlchemyElixir.entries

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun brew(context: Context, elixir: AlchemyElixir, nowMs: Long = System.currentTimeMillis()): Boolean {
        val safeNow = nowMs.coerceAtLeast(0L)
        if (!ReadingGame.spendSparks(context, elixir.cost)) return false
        val p = prefs(context)
        p.edit(commit = true) {
            when (elixir) {
                AlchemyElixir.STREAK_SHIELD -> {
                    val next = (p.getInt(KEY_STREAK_SHIELDS, 0).coerceAtLeast(0) + 1)
                        .coerceAtMost(MAX_STACK_COUNT)
                    putInt(KEY_STREAK_SHIELDS, next)
                }
                AlchemyElixir.XP_DOUBLE -> {
                    val existing = p.getLong(KEY_XP_DOUBLE_UNTIL_MS, 0L).coerceAtLeast(0L)
                    putLong(KEY_XP_DOUBLE_UNTIL_MS, maxOf(safeNow, existing) + XP_DOUBLE_DURATION_MS)
                }
                AlchemyElixir.SPARKS_BOOST -> {
                    val next = (p.getInt(KEY_SPARKS_BOOST_CHARGES, 0).coerceAtLeast(0) + SPARKS_BOOST_CHARGES_PER_BREW)
                        .coerceAtMost(MAX_STACK_COUNT)
                    putInt(KEY_SPARKS_BOOST_CHARGES, next)
                }
                AlchemyElixir.BOSS_BLADE -> {
                    val existing = p.getLong(KEY_BOSS_BLADE_UNTIL_MS, 0L).coerceAtLeast(0L)
                    putLong(KEY_BOSS_BLADE_UNTIL_MS, maxOf(safeNow, existing) + BOSS_BLADE_DURATION_MS)
                }
            }
        }
        return true
    }

    fun activeBuffs(context: Context, nowMs: Long = System.currentTimeMillis()): List<ActiveBuff> {
        val safeNow = nowMs.coerceAtLeast(0L)
        val p = prefs(context)
        return buildList {
            val shields = p.getInt(KEY_STREAK_SHIELDS, 0).coerceIn(0, MAX_STACK_COUNT)
            if (shields > 0) {
                add(ActiveBuff(AlchemyElixir.STREAK_SHIELD, "×$shields"))
            }
            val xpMinutes = xpBoostRemainingMinutes(context, safeNow)
            if (xpMinutes > 0) {
                add(ActiveBuff(AlchemyElixir.XP_DOUBLE, "${xpMinutes} min"))
            }
            val charges = p.getInt(KEY_SPARKS_BOOST_CHARGES, 0).coerceIn(0, MAX_STACK_COUNT)
            if (charges > 0) {
                add(ActiveBuff(AlchemyElixir.SPARKS_BOOST, "$charges ład."))
            }
            val bossRemainingMs = p.getLong(KEY_BOSS_BLADE_UNTIL_MS, 0L) - safeNow
            if (bossRemainingMs > 0L) {
                val label = if (bossRemainingMs >= 3_600_000L) {
                    "${((bossRemainingMs + 3_599_999L) / 3_600_000L)}h"
                } else {
                    "${((bossRemainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)} min"
                }
                add(ActiveBuff(AlchemyElixir.BOSS_BLADE, label))
            }
        }
    }

    fun streakShieldCount(context: Context): Int =
        prefs(context).getInt(KEY_STREAK_SHIELDS, 0).coerceIn(0, MAX_STACK_COUNT)

    @Synchronized
    fun consumeStreakShield(context: Context): Boolean {
        val current = streakShieldCount(context)
        if (current <= 0) return false
        prefs(context).edit(commit = true) { putInt(KEY_STREAK_SHIELDS, current - 1) }
        return true
    }

    fun xpMultiplier(context: Context, nowMs: Long = System.currentTimeMillis()): Float {
        val until = prefs(context).getLong(KEY_XP_DOUBLE_UNTIL_MS, 0L)
        return if (until > nowMs.coerceAtLeast(0L)) 2.0f else 1.0f
    }

    fun xpBoostRemainingMinutes(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val until = prefs(context).getLong(KEY_XP_DOUBLE_UNTIL_MS, 0L)
        val remainingMs = until - nowMs.coerceAtLeast(0L)
        if (remainingMs <= 0L) return 0
        return ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    }

    fun sparksBoostCharges(context: Context): Int =
        prefs(context).getInt(KEY_SPARKS_BOOST_CHARGES, 0).coerceIn(0, MAX_STACK_COUNT)

    @Synchronized
    fun consumeSparksBoostMultiplier(context: Context): Float {
        val current = sparksBoostCharges(context)
        if (current <= 0) return 1.0f
        prefs(context).edit(commit = true) { putInt(KEY_SPARKS_BOOST_CHARGES, current - 1) }
        return 1.5f
    }

    fun bossDamageMultiplier(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val until = prefs(context).getLong(KEY_BOSS_BLADE_UNTIL_MS, 0L)
        return if (until > nowMs.coerceAtLeast(0L)) 2 else 1
    }

    fun prefsSnapshotJson(context: Context): JSONObject {
        val p = prefs(context)
        return JSONObject()
            .put(KEY_STREAK_SHIELDS, p.getInt(KEY_STREAK_SHIELDS, 0).coerceIn(0, MAX_STACK_COUNT))
            .put(KEY_XP_DOUBLE_UNTIL_MS, p.getLong(KEY_XP_DOUBLE_UNTIL_MS, 0L).coerceAtLeast(0L))
            .put(KEY_SPARKS_BOOST_CHARGES, p.getInt(KEY_SPARKS_BOOST_CHARGES, 0).coerceIn(0, MAX_STACK_COUNT))
            .put(KEY_BOSS_BLADE_UNTIL_MS, p.getLong(KEY_BOSS_BLADE_UNTIL_MS, 0L).coerceAtLeast(0L))
    }

    @Synchronized
    fun mergeBackupJson(context: Context, json: JSONObject) {
        val p = prefs(context)
        val mergedShields = maxOf(
            p.getInt(KEY_STREAK_SHIELDS, 0).coerceIn(0, MAX_STACK_COUNT),
            readInt(json, KEY_STREAK_SHIELDS).coerceIn(0, MAX_STACK_COUNT)
        )
        val mergedXpUntil = maxOf(
            p.getLong(KEY_XP_DOUBLE_UNTIL_MS, 0L).coerceAtLeast(0L),
            readLong(json, KEY_XP_DOUBLE_UNTIL_MS).coerceAtLeast(0L)
        )
        val mergedCharges = maxOf(
            p.getInt(KEY_SPARKS_BOOST_CHARGES, 0).coerceIn(0, MAX_STACK_COUNT),
            readInt(json, KEY_SPARKS_BOOST_CHARGES).coerceIn(0, MAX_STACK_COUNT)
        )
        val mergedBossUntil = maxOf(
            p.getLong(KEY_BOSS_BLADE_UNTIL_MS, 0L).coerceAtLeast(0L),
            readLong(json, KEY_BOSS_BLADE_UNTIL_MS).coerceAtLeast(0L)
        )
        p.edit(commit = true) {
            putInt(KEY_STREAK_SHIELDS, mergedShields)
            putLong(KEY_XP_DOUBLE_UNTIL_MS, mergedXpUntil)
            putInt(KEY_SPARKS_BOOST_CHARGES, mergedCharges)
            putLong(KEY_BOSS_BLADE_UNTIL_MS, mergedBossUntil)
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
}
