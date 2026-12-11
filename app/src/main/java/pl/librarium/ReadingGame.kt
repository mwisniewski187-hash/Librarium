package pl.librarium

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.WeekFields
import kotlin.math.roundToInt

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
    val formatsCount: Int = 1,
    val secretFlags: Set<String> = emptySet()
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

internal enum class AchievementTier(val label: String, val badgeSymbol: String) {
    BRONZE("Brąz", "◆"),
    SILVER("Srebro", "★"),
    GOLD("Złoto", "✦"),
    DIAMOND("Diament", "◈")
}

internal data class GameAchievement(
    val id: String, val title: String, val description: String,
    val required: Long, val current: (GameStats) -> Long,
    val reward: Int = 10,
    val xpMinutes: Int = 10,
    val tier: AchievementTier = AchievementTier.BRONZE,
    val secret: Boolean = false,
    val family: String = id
) {
    fun progress(stats: GameStats): Long = current(stats).coerceAtLeast(0L)
    fun complete(stats: GameStats): Boolean =
        progress(stats) >= required || (secret && id in stats.secretFlags)
}

internal data class PetAccessory(
    val id: String,
    val name: String,
    val cost: Int,
    val unlockAchievementId: String? = null,
    val description: String
)

internal enum class RoomAtmosphere(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    MORNING("morning", "Dzień"),
    GOLDEN_HOUR("golden_hour", "Złota godzina"),
    NIGHT("night", "Noc"),
    RAIN("rain", "Deszcz"),
    SNOW("snow", "Śnieg");

    companion object {
        fun fromId(raw: String?): RoomAtmosphere =
            entries.firstOrNull {
                it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: AUTO

        fun resolveForHour(atmosphere: RoomAtmosphere, hourOfDay: Int): RoomAtmosphere {
            if (atmosphere != AUTO) return atmosphere
            return when (hourOfDay.coerceIn(0, 23)) {
                in 6..16 -> MORNING
                in 17..20 -> GOLDEN_HOUR
                else -> NIGHT
            }
        }
    }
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

internal data class RoomRelic(
    val id: String,
    val name: String,
    val cost: Int,
    val description: String
)

internal enum class PetAura(
    val id: String,
    val label: String,
    val cost: Int,
    val description: String
) {
    NONE("none", "Brak aury", 0, "Czysta sylwetka pupila"),
    STARDUST("stardust", "Gwiezdny pył", 15, "Lśniące gwiazdki wokół towarzysza"),
    GOLDEN_SPARKS("golden_sparks", "Złote iskry", 25, "Unoszące się złote ogniki"),
    RUNIC_CIRCLE("runic_circle", "Runiczny krąg", 35, "Lewitujące runy skryby"),
    AUTUMN_LEAVES("autumn_leaves", "Jesienne liście", 20, "Ciepłe liście unoszące się na wietrze");

    companion object {
        fun fromId(raw: String?): PetAura {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.id.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: NONE
        }
    }
}

internal data class BossQuest(
    val id: String,
    val name: String,
    val title: String,
    val targetMinutes: Int,
    val rewardSparks: Int,
    val rewardXpMinutes: Int,
    val minLevel: Int
)

internal data class BossProgress(
    val boss: BossQuest,
    val damageMinutes: Int,
    val remainingMinutes: Int,
    val damageFraction: Float,
    val hpFraction: Float,
    val defeated: Boolean,
    val readyToClaim: Boolean,
    val unlocked: Boolean
)

internal data class GuildBossState(
    val activeBoss: BossProgress?,
    val bosses: List<BossProgress>,
    val defeatedCount: Int
)

internal data class BossBestiaryInfo(
    val bossId: String,
    val lorePl: String,
    val weaknessPl: String,
    val trophyNamePl: String,
    val passiveBonusPl: String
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

/** Alias kept for callers that refer to [ReaderPet] as `CompanionPet`. */
internal typealias CompanionPet = ReaderPet

/** Result of the once-per-day familiar gift (`[!] Dar Chowańca`). */
internal data class DailyPetGiftResult(
    val claimed: Boolean,
    val sparksAwarded: Int,
    val xpMinutesAwarded: Int
)

/** One of six reader-world regions unlocked by lifetime reading minutes or completed chapters. */
internal data class WorldMapRegion(
    val id: String,
    val name: String,
    val subtitle: String,
    val requiredMinutes: Long,
    val requiredChapters: Int,
    val chestSparks: Int
)

/** Four 1..99 RPG hero attributes derived from real reading history. */
internal data class HeroAttributes(
    val wisdom: Int,
    val stamina: Int,
    val focus: Int,
    val erudition: Int,
    val sparkBonusPercent: Int
)

internal object ReadingGame {
    @Volatile
    internal var fixedHourOfDayForTests: Int? = null

    internal fun currentHourOfDay(): Int = fixedHourOfDayForTests ?: LocalTime.now().hour

    private const val PREFS = "reading_rewards"
    private const val DAILY_PET_GIFT_DATE = "daily_pet_gift_date"
    private const val CLAIMED_WORLD_CHESTS = "claimed_world_chests"
    const val DAILY_PET_GIFT_SPARKS = 10
    const val DAILY_PET_GIFT_XP_MINUTES = 10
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
    private const val OWNED_ACCESSORIES = "owned_accessories"
    private const val EQUIPPED_ACCESSORY = "equipped_accessory"
    private const val ROOM_ATMOSPHERE = "room_atmosphere"
    private const val SECRET_UNLOCKED_SET = "secret_achievements_unlocked"
    private const val FOCUS_SESSIONS_TOTAL = "focus_sessions_total"
    private const val FOCUS_MINUTES_TOTAL = "focus_minutes_total"
    private const val OWNED_RELICS = "owned_relics"
    private const val EQUIPPED_RELICS = "equipped_relics"
    private const val OWNED_AURAS = "owned_auras"
    private const val EQUIPPED_AURA = "equipped_aura"
    private const val BOSS_DAMAGE_MAP = "boss_damage_map"
    private const val DEFEATED_BOSSES = "defeated_bosses"
    private const val BOSS_DEFEAT_COUNTS = "boss_defeat_counts"
    private const val MAX_SPARKS = 1_000_000
    const val PAID_TREAT_COST = 5
    private const val MAX_DAILY_PET_XP_ACTIONS = 3

    val focusMinutesOptions: List<Int> = listOf(15, 25, 45)

    val accessories = listOf(
        PetAccessory("cozy_scarf", "Ciepły szalik", 0, null, "Miękki dzianinowy szalik na wieczorne czytanie"),
        PetAccessory("scholar_glasses", "Okulary uczonego", 12, null, "Złote oprawki dla uważnego badacza lektur"),
        PetAccessory("wizard_hat", "Kapelusz czarodzieja", 20, null, "Spiczasty kapelusz mistrza magicznych opowieści"),
        PetAccessory("floating_lantern", "Latająca latarenka", 28, "secret_night_owl", "Ciepłe światełko czuwające nad nocnym czytaniem"),
        PetAccessory("mini_grimoire", "Mini grimuar", 35, "secret_lexicon", "Lewitująca księga zaklęć i trudnych słów"),
        PetAccessory("scribe_crown", "Korona skryby", 45, "secret_format_master", "Królewska korona ze szmaragdem dla mistrza formatów")
    )

    val achievements = listOf(
        // Czas czytania (Brąz -> Srebro -> Złoto -> Diament)
        GameAchievement("first_read", "Pierwsza iskra", "Przeczytaj 15 minut", 15, { it.lifetimeMinutes }, 10, 10, AchievementTier.BRONZE, family = "reading_time"),
        GameAchievement("hour", "Zaczytany", "Spędź godzinę z książką", 60, { it.lifetimeMinutes }, 10, 15, AchievementTier.SILVER, family = "reading_time"),
        GameAchievement("marathon", "Maratończyk", "Czytaj 10 godzin", 600, { it.lifetimeMinutes }, 20, 30, AchievementTier.GOLD, family = "reading_time"),
        GameAchievement("hundred_hours", "Literacka legenda", "Czytaj 100 godzin", 6000, { it.lifetimeMinutes }, 50, 60, AchievementTier.DIAMOND, family = "reading_time"),

        // Ukończone książki (Brąz -> Srebro -> Złoto -> Diament)
        GameAchievement("first_book", "Pierwszy tom", "Oznacz pierwszą książkę jako przeczytaną", 1, { it.finishedBooks.toLong() }, 10, 15, AchievementTier.BRONZE, family = "finished_books"),
        GameAchievement("five_books", "Piątka na półce", "Ukończ pięć książek", 5, { it.finishedBooks.toLong() }, 20, 30, AchievementTier.SILVER, family = "finished_books"),
        GameAchievement("twenty_books", "Dwudziestka konesera", "Ukończ 20 książek", 20, { it.finishedBooks.toLong() }, 35, 45, AchievementTier.GOLD, family = "finished_books"),
        GameAchievement("fifty_books", "Mistrz kanonu", "Ukończ 50 książek", 50, { it.finishedBooks.toLong() }, 60, 90, AchievementTier.DIAMOND, family = "finished_books"),

        // Kolekcja / Półka (Brąz -> Srebro -> Złoto -> Diament)
        GameAchievement("shelf", "Bibliotekarz", "Dodaj 10 książek", 10, { it.totalBooks.toLong() }, 10, 15, AchievementTier.BRONZE, family = "library_size"),
        GameAchievement("shelf_25", "Kustosz regału", "Zgromadź 25 książek", 25, { it.totalBooks.toLong() }, 18, 25, AchievementTier.SILVER, family = "library_size"),
        GameAchievement("shelf_50", "Strażnik archiwum", "Zgromadź 50 książek", 50, { it.totalBooks.toLong() }, 30, 40, AchievementTier.GOLD, family = "library_size"),
        GameAchievement("shelf_100", "Wielka biblioteka", "Zgromadź 100 książek", 100, { it.totalBooks.toLong() }, 55, 75, AchievementTier.DIAMOND, family = "library_size"),

        // Notatki (Brąz -> Srebro -> Złoto -> Diament)
        GameAchievement("first_note", "Na marginesie", "Dodaj pierwszą notatkę", 1, { it.notes.toLong() }, 10, 10, AchievementTier.BRONZE, family = "notes"),
        GameAchievement("ten_notes", "Kolekcjoner myśli", "Zapisz 10 notatek", 10, { it.notes.toLong() }, 15, 20, AchievementTier.SILVER, family = "notes"),
        GameAchievement("notes_30", "Kronikarz cytatów", "Zapisz 30 notatek", 30, { it.notes.toLong() }, 25, 35, AchievementTier.GOLD, family = "notes"),
        GameAchievement("notes_100", "Wielki komentator", "Zapisz 100 notatek", 100, { it.notes.toLong() }, 50, 60, AchievementTier.DIAMOND, family = "notes"),

        // Seria dni (Brąz -> Srebro -> Złoto -> Diament)
        GameAchievement("three_days", "Dobry rytm", "Czytaj przez 3 dni z rzędu", 3, { it.streak.toLong() }, 10, 15, AchievementTier.BRONZE, family = "streak"),
        GameAchievement("week", "Siedem rozdziałów", "Czytaj przez 7 dni z rzędu", 7, { it.streak.toLong() }, 20, 30, AchievementTier.SILVER, family = "streak"),
        GameAchievement("streak_14", "Niezłomny skryba", "Czytaj przez 14 dni z rzędu", 14, { it.streak.toLong() }, 35, 45, AchievementTier.GOLD, family = "streak"),
        GameAchievement("streak_30", "Mistrz systematyczności", "Czytaj przez 30 dni z rzędu", 30, { it.streak.toLong() }, 60, 90, AchievementTier.DIAMOND, family = "streak"),

        // Rozdziały (Brąz -> Srebro -> Złoto -> Diament)
        GameAchievement("chapter_5", "Wędrowiec rozdziałów", "Ukończ 5 rozdziałów", 5, { it.chaptersCompleted.toLong() }, 12, 15, AchievementTier.BRONZE, family = "chapters"),
        GameAchievement("chapter_25", "Pożeracz rozdziałów", "Ukończ 25 rozdziałów", 25, { it.chaptersCompleted.toLong() }, 25, 30, AchievementTier.SILVER, family = "chapters"),
        GameAchievement("chapter_75", "Kartkowicz epopei", "Ukończ 75 rozdziałów", 75, { it.chaptersCompleted.toLong() }, 40, 50, AchievementTier.GOLD, family = "chapters"),
        GameAchievement("chapter_200", "Księga bez końca", "Ukończ 200 rozdziałów", 200, { it.chaptersCompleted.toLong() }, 70, 90, AchievementTier.DIAMOND, family = "chapters"),

        // Specjalizacje & Poziomy
        GameAchievement("polyglot_formats", "Mistrz formatów", "Czytaj książki w 2 różnych formatach", 2, { it.formatsCount.toLong() }, 15, 15, AchievementTier.BRONZE, family = "formats"),
        GameAchievement("scholar_dict", "Badacz słów", "Sprawdź 5 haseł w słowniku lub dodaj 5 notatek", 5, { (it.dictionaryLookups + it.notes).toLong() }, 12, 15, AchievementTier.SILVER, family = "scholar"),
        GameAchievement("collector", "Przyjaciel pupili", "Osiągnij poziom 8", 8, { it.level.toLong() }, 20, 20, AchievementTier.GOLD, family = "level"),
        GameAchievement("palette", "Kolory wyobraźni", "Osiągnij poziom 16", 16, { it.level.toLong() }, 25, 30, AchievementTier.DIAMOND, family = "level"),

        // 5 Sekretnych osiągnięć
        GameAchievement("secret_night_owl", "Nocna sowa", "Czytaj po zmroku między 23:00 a 4:00", 1, { if ("secret_night_owl" in it.secretFlags) 1L else 0L }, 25, 30, AchievementTier.GOLD, secret = true),
        GameAchievement("secret_early_scribe", "Poranny skryba", "Czytaj o świcie między 5:00 a 7:00", 1, { if ("secret_early_scribe" in it.secretFlags) 1L else 0L }, 25, 30, AchievementTier.GOLD, secret = true),
        GameAchievement("secret_format_master", "Alchemik formatów", "Przeczytaj książki w co najmniej 4 różnych formatach", 4, { it.formatsCount.toLong() }, 35, 45, AchievementTier.DIAMOND, secret = true),
        GameAchievement("secret_sprinter", "Czytelniczy sprinter", "Ukończ książkę w ciągu jednego dnia od otwarcia", 1, { if ("secret_sprinter" in it.secretFlags) 1L else 0L }, 30, 40, AchievementTier.GOLD, secret = true),
        GameAchievement("secret_lexicon", "Żywy leksykon", "Sprawdź 20 haseł w słowniku lub zbierz 20 notatek i fiszek", 20, { (it.dictionaryLookups + it.notes).toLong() }, 35, 45, AchievementTier.DIAMOND, secret = true)
    )

    val secretAchievements: List<GameAchievement> get() = achievements.filter { it.secret }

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

    val relics = listOf(
        RoomRelic("alchemist_globe", "Globus Alchemika", 24, "Mosiężny globus krążących konstelacji"),
        RoomRelic("astronomer_telescope", "Teleskop Astronoma", 30, "Luneta skierowana na gwiezdne niebo"),
        RoomRelic("bonsai_tree", "Drzewko Bonsai", 22, "Spokojne miniaturowe drzewko w ceramicznej misie"),
        RoomRelic("pendulum_clock", "Zegar Wahadłowy", 34, "Rytmiczny zegar mistrza czasu i lektury"),
        RoomRelic("scroll_rack", "Stojak ze Zwojami", 26, "Dębowy regał pełen zapieczętowanych zwojów"),
        RoomRelic("mystic_cauldron", "Kociołek Alchemika", 40, "Bulgoczący eliksir inspiracji i iskier")
    )

    val bosses = listOf(
        BossQuest(
            id = "distraction_golem",
            name = "Golem Rozproszenia",
            title = "Strażnik Powiadomień",
            targetMinutes = 60,
            rewardSparks = 25,
            rewardXpMinutes = 20,
            minLevel = 1
        ),
        BossQuest(
            id = "procrastination_dragon",
            name = "Smok Prokrastynacji",
            title = "Władca Odkładania",
            targetMinutes = 120,
            rewardSparks = 40,
            rewardXpMinutes = 35,
            minLevel = 2
        ),
        BossQuest(
            id = "oblivion_archmage",
            name = "Arcymag Zapomnienia",
            title = "Cień Nieczytanych Tomów",
            targetMinutes = 240,
            rewardSparks = 70,
            rewardXpMinutes = 60,
            minLevel = 4
        ),
        BossQuest(
            id = "insomnia_leviathan",
            name = "Lewiatan Bezsenności",
            title = "Pożeracz Niedokończonych Rozdziałów",
            targetMinutes = 480,
            rewardSparks = 120,
            rewardXpMinutes = 100,
            minLevel = 6
        )
    )

    val bossQuests: List<BossQuest> get() = bosses

    fun bestiaryCatalog(): List<BossBestiaryInfo> = listOf(
        BossBestiaryInfo(
            bossId = "distraction_golem",
            lorePl = "Sklejony z powiadomień, migających ekranów i przerwanych myśli strażnik progu skupienia.",
            weaknessPl = "Ciągła lektura i sesje Focus bez zerkania w powiadomienia",
            trophyNamePl = "Rdzeń Ciszy",
            passiveBonusPl = "+5% skupienia na starcie sesji Focus"
        ),
        BossBestiaryInfo(
            bossId = "procrastination_dragon",
            lorePl = "Skrzydlaty gad karmiący się obietnicami «przeczytam jutro» i wiecznie odkładanymi zakładkami.",
            weaknessPl = "Codzienne otwieranie książki choćby na jeden rozdział",
            trophyNamePl = "Łuska Wytrwałości",
            passiveBonusPl = "+10% do pędu codziennej serii lektury"
        ),
        BossBestiaryInfo(
            bossId = "oblivion_archmage",
            lorePl = "Władca zapomnianych wątków, który zaciera pamięć o bohaterach i dawnych rozdziałach.",
            weaknessPl = "Notatki na marginesie, fiszki i powtórki w słowniku",
            trophyNamePl = "Pieczęć Pamięci",
            passiveBonusPl = "+10% premii mądrości za notatki i słownik"
        ),
        BossBestiaryInfo(
            bossId = "insomnia_leviathan",
            lorePl = "Głębinowy olbrzym z atramentowej otchłani, pożerający niedokończone tomy o północy.",
            weaknessPl = "Długie wieczorne rozdziały i domknięte epilogi",
            trophyNamePl = "Korona Otchłani",
            passiveBonusPl = "+15% chwały za ukończenie pełnych ksiąg"
        )
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun sparks(context: Context): Int = prefs(context).getInt(SPARKS, 0).coerceIn(0, MAX_SPARKS)

    /** Awards bonus Sparks clamped to [MAX_SPARKS] and returns the updated balance. */
    @Synchronized
    fun awardBonusSparks(context: Context, amount: Int): Int {
        val safe = amount.coerceAtLeast(0)
        if (safe == 0) return sparks(context)
        val next = (sparks(context).toLong() + safe.toLong())
            .coerceAtMost(MAX_SPARKS.toLong())
            .toInt()
        prefs(context).edit(commit = true) { putInt(SPARKS, next) }
        return next
    }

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

    fun isSecretUnlocked(context: Context, id: String): Boolean {
        val p = prefs(context)
        return p.getBoolean("secret_unlocked_$id", false) ||
            claimedAchievement(context, id) ||
            id in p.getStringSet(SECRET_UNLOCKED_SET, emptySet()).orEmpty()
    }

    fun unlockedSecretIds(context: Context): Set<String> {
        val valid = secretAchievements.map { it.id }.toSet()
        val p = prefs(context)
        val out = linkedSetOf<String>()
        out += p.getStringSet(SECRET_UNLOCKED_SET, emptySet()).orEmpty().filter { it in valid }
        for (id in valid) {
            if (p.getBoolean("secret_unlocked_$id", false) || p.getBoolean("achievement_$id", false)) {
                out += id
            }
        }
        return out
    }

    fun isAchievementComplete(context: Context, achievement: GameAchievement, stats: GameStats): Boolean =
        achievement.complete(stats) || (achievement.secret && isSecretUnlocked(context, achievement.id))

    fun achievementsByTier(tier: AchievementTier): List<GameAchievement> =
        achievements.filter { it.tier == tier }

    fun highestCompletedTier(family: String, stats: GameStats): AchievementTier? =
        achievements.filter { it.family == family && it.complete(stats) }
            .maxByOrNull { it.tier.ordinal }?.tier

    fun tierProgressSummary(context: Context, stats: GameStats): Map<AchievementTier, Pair<Int, Int>> =
        AchievementTier.entries.associateWith { tier ->
            val items = achievementsByTier(tier)
            items.count { isAchievementComplete(context, it, stats) } to items.size
        }

    @Synchronized
    fun unlockSecretFlag(context: Context, id: String): Boolean {
        val target = achievements.firstOrNull { it.id == id && it.secret } ?: return false
        if (isSecretUnlocked(context, id)) return false
        val p = prefs(context)
        val nextSet = (p.getStringSet(SECRET_UNLOCKED_SET, emptySet()).orEmpty() + target.id).toSet()
        val linkedAccessories = accessories.filter { it.unlockAchievementId == target.id }.map { it.id }
        val nextOwnedAcc = if (linkedAccessories.isNotEmpty()) {
            (ownedAccessories(context) + linkedAccessories).toSet()
        } else null
        p.edit(commit = true) {
            putBoolean("secret_unlocked_${target.id}", true)
            putStringSet(SECRET_UNLOCKED_SET, nextSet)
            if (nextOwnedAcc != null) putStringSet(OWNED_ACCESSORIES, nextOwnedAcc)
        }
        return true
    }

    @Synchronized
    fun recordReadingHour(context: Context, hourOfDay: Int = currentHourOfDay()): List<String> {
        val hour = hourOfDay.coerceIn(0, 23)
        val newlyUnlocked = mutableListOf<String>()
        if ((hour == 23 || hour in 0..4) && unlockSecretFlag(context, "secret_night_owl")) {
            newlyUnlocked += "secret_night_owl"
        }
        if (hour in 5..7 && unlockSecretFlag(context, "secret_early_scribe")) {
            newlyUnlocked += "secret_early_scribe"
        }
        return newlyUnlocked
    }

    @Synchronized
    fun recordFastBookCompletion(context: Context): Boolean =
        unlockSecretFlag(context, "secret_sprinter")

    @Synchronized
    fun checkAndUnlockSecret(
        context: Context,
        stats: GameStats,
        hourOfDay: Int? = null,
        fastBookCompleted: Boolean = false
    ): List<String> {
        val unlocked = mutableListOf<String>()
        if (hourOfDay != null) unlocked += recordReadingHour(context, hourOfDay)
        if (fastBookCompleted && recordFastBookCompletion(context)) unlocked += "secret_sprinter"
        if (maxOf(stats.formatsCount, formatsReadCount(context)) >= 4 &&
            unlockSecretFlag(context, "secret_format_master")
        ) {
            unlocked += "secret_format_master"
        }
        if ((stats.dictionaryLookups + stats.notes) >= 20 &&
            unlockSecretFlag(context, "secret_lexicon")
        ) {
            unlocked += "secret_lexicon"
        }
        return unlocked.distinct()
    }

    @Synchronized
    fun claimAchievement(context: Context, id: String, stats: GameStats): Boolean {
        val a = achievements.firstOrNull { it.id == id } ?: return false
        if (!isAchievementComplete(context, a, stats) || claimedAchievement(context, id)) return false
        val next = (sparks(context).toLong() + a.reward).coerceAtMost(MAX_SPARKS.toLong()).toInt()
        val linkedAccessories = accessories.filter { it.unlockAchievementId == id }.map { it.id }
        val nextOwnedAcc = if (linkedAccessories.isNotEmpty()) {
            (ownedAccessories(context) + linkedAccessories).toSet()
        } else null
        prefs(context).edit(commit = true) {
            putBoolean("achievement_$id", true)
            if (a.secret) {
                putBoolean("secret_unlocked_$id", true)
                val set = (prefs(context).getStringSet(SECRET_UNLOCKED_SET, emptySet()).orEmpty() + id).toSet()
                putStringSet(SECRET_UNLOCKED_SET, set)
            }
            if (nextOwnedAcc != null) putStringSet(OWNED_ACCESSORIES, nextOwnedAcc)
            putInt(SPARKS, next)
        }
        ReadingRewards.addBonusXpMinutes(context, scaledXpMinutes(context, a.xpMinutes))
        return true
    }

    private fun scaledXpMinutes(context: Context, baseMinutes: Int): Int {
        if (baseMinutes <= 0) return 0
        val mult = ReadingAlchemy.xpMultiplier(context)
        return if (mult > 1.0f) (baseMinutes * mult).roundToInt().coerceAtLeast(baseMinutes) else baseMinutes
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
        val sparksMultiplier = ReadingAlchemy.consumeSparksBoostMultiplier(context)
        val sparksAwarded = if (sparksMultiplier > 1.0f) {
            (quest.sparks * sparksMultiplier).roundToInt().coerceAtLeast(quest.sparks)
        } else {
            quest.sparks
        }
        val xpAwarded = scaledXpMinutes(context, quest.xpMinutes)
        val next = (sparks(context).toLong() + sparksAwarded.toLong()).coerceAtMost(MAX_SPARKS.toLong()).toInt()
        prefs(context).edit(commit = true) {
            putString("quest_claim_${quest.id}", questPeriod(quest, date))
            putInt(SPARKS, next)
        }
        ReadingRewards.addBonusXpMinutes(context, xpAwarded)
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
        ReadingRewards.addBonusXpMinutes(context, scaledXpMinutes(context, 3))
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
        ReadingRewards.addBonusXpMinutes(context, scaledXpMinutes(context, 15))
        return true
    }

    @Synchronized
    fun claimStreakXp(context: Context, streakDays: Int, date: LocalDate = LocalDate.now()): Boolean {
        if (streakDays < 2) return false
        val p = prefs(context)
        val dateStr = date.toString()
        if (p.getString(STREAK_XP_DATE, "") == dateStr) return false
        p.edit(commit = true) { putString(STREAK_XP_DATE, dateStr) }
        ReadingRewards.addBonusXpMinutes(context, scaledXpMinutes(context, streakDays.coerceAtMost(14) * 2))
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

    fun ownedAccessories(context: Context): Set<String> {
        val valid = accessories.map { it.id }.toSet()
        val stored = prefs(context).getStringSet(OWNED_ACCESSORIES, emptySet())
            .orEmpty()
            .filterTo(linkedSetOf()) { it in valid }
        stored += "cozy_scarf"
        val secrets = unlockedSecretIds(context)
        accessories.filter { it.unlockAchievementId != null && it.unlockAchievementId in secrets }
            .forEach { stored += it.id }
        return stored
    }

    fun isAccessoryUnlocked(context: Context, accessoryId: String): Boolean =
        accessoryId in ownedAccessories(context)

    fun equippedAccessory(context: Context): String {
        val id = prefs(context).getString(EQUIPPED_ACCESSORY, "").orEmpty().trim()
        return if (id.isNotBlank() && isAccessoryUnlocked(context, id)) id else ""
    }

    @Synchronized
    fun selectAccessory(context: Context, accessoryId: String): Boolean {
        val clean = accessoryId.trim()
        if (clean.isEmpty()) {
            prefs(context).edit(commit = true) { putString(EQUIPPED_ACCESSORY, "") }
            return true
        }
        if (!isAccessoryUnlocked(context, clean)) return false
        prefs(context).edit(commit = true) { putString(EQUIPPED_ACCESSORY, clean) }
        return true
    }

    @Synchronized
    fun unlockAccessory(context: Context, accessoryId: String): Boolean {
        val item = accessories.firstOrNull { it.id == accessoryId } ?: return false
        if (isAccessoryUnlocked(context, item.id)) return false
        val p = prefs(context)
        val unlockedViaAchievement = item.unlockAchievementId != null &&
            (isSecretUnlocked(context, item.unlockAchievementId) || claimedAchievement(context, item.unlockAchievementId))
        if (!unlockedViaAchievement) {
            val currentSparks = sparks(context)
            if (currentSparks < item.cost) return false
            val nextOwned = (ownedAccessories(context) + item.id).toSet()
            p.edit(commit = true) {
                putInt(SPARKS, currentSparks - item.cost)
                putStringSet(OWNED_ACCESSORIES, nextOwned)
                putString(EQUIPPED_ACCESSORY, item.id)
            }
            return true
        }
        val nextOwned = (ownedAccessories(context) + item.id).toSet()
        p.edit(commit = true) {
            putStringSet(OWNED_ACCESSORIES, nextOwned)
            putString(EQUIPPED_ACCESSORY, item.id)
        }
        return true
    }

    fun roomAtmosphere(context: Context): RoomAtmosphere =
        RoomAtmosphere.fromId(prefs(context).getString(ROOM_ATMOSPHERE, RoomAtmosphere.AUTO.id))

    @Synchronized
    fun setRoomAtmosphere(context: Context, atmosphere: RoomAtmosphere) {
        prefs(context).edit(commit = true) { putString(ROOM_ATMOSPHERE, atmosphere.id) }
    }

    fun resolvedRoomAtmosphere(context: Context, hourOfDay: Int = currentHourOfDay()): RoomAtmosphere =
        RoomAtmosphere.resolveForHour(roomAtmosphere(context), hourOfDay)

    fun focusXpReward(minutes: Int): Int =
        if (minutes <= 0) 0 else (minutes * 1.5).roundToInt()

    fun focusSparksReward(minutes: Int): Int =
        if (minutes <= 0) 0 else (minutes / 5) * 2

    fun focusSessionsCompleted(context: Context): Int =
        prefs(context).getInt(FOCUS_SESSIONS_TOTAL, 0).coerceAtLeast(0)

    fun focusMinutesTotal(context: Context): Int =
        prefs(context).getInt(FOCUS_MINUTES_TOTAL, 0).coerceAtLeast(0)

    @Synchronized
    fun completeFocusSession(context: Context, minutes: Int): Int {
        if (minutes <= 0) return 0
        val xpMinutes = scaledXpMinutes(context, focusXpReward(minutes))
        val sparksAwarded = focusSparksReward(minutes)
        val p = prefs(context)
        val nextSparks = (sparks(context).toLong() + sparksAwarded.toLong())
            .coerceAtMost(MAX_SPARKS.toLong()).toInt()
        p.edit(commit = true) {
            putInt(SPARKS, nextSparks)
            putInt(FOCUS_SESSIONS_TOTAL, focusSessionsCompleted(context) + 1)
            putInt(FOCUS_MINUTES_TOTAL, focusMinutesTotal(context) + minutes)
        }
        ReadingRewards.addBonusXpMinutes(context, xpMinutes)
        recordBossReadingProgress(context, minutes)
        return xpMinutes
    }

    fun ownedRelics(context: Context): Set<String> {
        val valid = relics.map { it.id }.toSet()
        return prefs(context).getStringSet(OWNED_RELICS, emptySet())
            .orEmpty()
            .filterTo(linkedSetOf()) { it in valid }
    }

    fun equippedRelics(context: Context): Set<String> {
        val owned = ownedRelics(context)
        return prefs(context).getStringSet(EQUIPPED_RELICS, emptySet())
            .orEmpty()
            .filterTo(linkedSetOf()) { it in owned }
    }

    @Synchronized
    fun buyOrEquipRelic(context: Context, id: String): Boolean {
        val clean = id.trim()
        val item = relics.firstOrNull { it.id == clean } ?: return false
        val p = prefs(context)
        val owned = ownedRelics(context).toMutableSet()
        val equipped = equippedRelics(context).toMutableSet()
        if (clean in owned) {
            equipped += clean
            p.edit(commit = true) { putStringSet(EQUIPPED_RELICS, equipped) }
            return true
        }
        val currentSparks = sparks(context)
        if (currentSparks < item.cost) return false
        owned += clean
        equipped += clean
        p.edit(commit = true) {
            putInt(SPARKS, currentSparks - item.cost)
            putStringSet(OWNED_RELICS, owned)
            putStringSet(EQUIPPED_RELICS, equipped)
        }
        return true
    }

    @Synchronized
    fun toggleRelicEquipped(context: Context, id: String): Boolean {
        val clean = id.trim()
        if (relics.none { it.id == clean }) return false
        val owned = ownedRelics(context)
        if (clean !in owned) return false
        val equipped = equippedRelics(context).toMutableSet()
        if (clean in equipped) equipped.remove(clean) else equipped.add(clean)
        prefs(context).edit(commit = true) { putStringSet(EQUIPPED_RELICS, equipped) }
        return true
    }

    fun ownedAuras(context: Context): Set<String> {
        val valid = PetAura.entries.map { it.id }.toSet()
        val out = prefs(context).getStringSet(OWNED_AURAS, emptySet())
            .orEmpty()
            .filterTo(linkedSetOf()) { it in valid }
        out += PetAura.NONE.id
        return out
    }

    fun equippedAura(context: Context): PetAura {
        val raw = prefs(context).getString(EQUIPPED_AURA, PetAura.NONE.id)
        val aura = PetAura.fromId(raw)
        return if (aura.id in ownedAuras(context)) aura else PetAura.NONE
    }

    @Synchronized
    fun buyOrSelectAura(context: Context, aura: PetAura): Boolean {
        val p = prefs(context)
        val owned = ownedAuras(context).toMutableSet()
        if (aura == PetAura.NONE || aura.id in owned) {
            p.edit(commit = true) { putString(EQUIPPED_AURA, aura.id) }
            return true
        }
        val currentSparks = sparks(context)
        if (currentSparks < aura.cost) return false
        owned += aura.id
        p.edit(commit = true) {
            putInt(SPARKS, currentSparks - aura.cost)
            putStringSet(OWNED_AURAS, owned)
            putString(EQUIPPED_AURA, aura.id)
        }
        return true
    }

    fun bossDamageMinutes(context: Context): Map<String, Int> =
        parseBossIntMapJson(prefs(context).getString(BOSS_DAMAGE_MAP, "").orEmpty(), maxValue = 100_000)

    fun bossDefeatCounts(context: Context): Map<String, Int> {
        val p = prefs(context)
        val stored = parseBossIntMapJson(p.getString(BOSS_DEFEAT_COUNTS, "").orEmpty(), maxValue = 10_000)
        val defeatedSet = p.getStringSet(DEFEATED_BOSSES, emptySet()).orEmpty()
        return bosses.associate { boss ->
            val base = stored[boss.id] ?: 0
            val count = if (boss.id in defeatedSet) maxOf(base, 1) else base
            boss.id to count
        }
    }

    fun isBossDefeated(context: Context, bossId: String): Boolean {
        val valid = bosses.map { it.id }.toSet()
        if (bossId !in valid) return false
        return bossId in prefs(context).getStringSet(DEFEATED_BOSSES, emptySet()).orEmpty()
    }

    @Synchronized
    fun recordBossReadingProgress(context: Context, minutes: Int) {
        if (minutes <= 0) return
        val multiplier = ReadingAlchemy.bossDamageMultiplier(context).coerceAtLeast(1)
        val addedMinutes = minutes.toLong() * multiplier.toLong()
        val p = prefs(context)
        val defeated = p.getStringSet(DEFEATED_BOSSES, emptySet()).orEmpty()
        val updated = bossDamageMinutes(context).toMutableMap()
        val counts = parseBossIntMapJson(p.getString(BOSS_DEFEAT_COUNTS, "").orEmpty(), maxValue = 10_000).toMutableMap()
        var damageChanged = false
        var countsChanged = false
        for (boss in bosses) {
            if (boss.id in defeated) {
                if ((counts[boss.id] ?: 0) == 0) {
                    counts[boss.id] = 1
                    countsChanged = true
                }
            } else {
                val prev = updated[boss.id] ?: 0
                val next = (prev.toLong() + addedMinutes).coerceAtMost(100_000L).toInt()
                if (next != prev) {
                    updated[boss.id] = next
                    damageChanged = true
                }
            }
        }
        if (damageChanged || countsChanged) {
            p.edit(commit = true) {
                if (damageChanged) putString(BOSS_DAMAGE_MAP, encodeBossIntMapJson(updated, maxValue = 100_000))
                if (countsChanged) putString(BOSS_DEFEAT_COUNTS, encodeBossIntMapJson(counts, maxValue = 10_000))
            }
        }
    }

    @Synchronized
    fun claimBossVictory(context: Context, bossId: String, currentLifetimeMinutes: Long = 0L): Boolean {
        val boss = bosses.firstOrNull { it.id == bossId } ?: return false
        if (isBossDefeated(context, boss.id)) return false
        val damageMap = bossDamageMinutes(context).toMutableMap()
        val recorded = damageMap[boss.id] ?: 0
        val effectiveDamage = maxOf(recorded.toLong(), currentLifetimeMinutes.coerceAtLeast(0L))
        if (effectiveDamage < boss.targetMinutes.toLong()) return false

        val p = prefs(context)
        val defeated = (p.getStringSet(DEFEATED_BOSSES, emptySet()).orEmpty() + boss.id).toSet()
        damageMap[boss.id] = maxOf(recorded, boss.targetMinutes)
        val counts = parseBossIntMapJson(p.getString(BOSS_DEFEAT_COUNTS, "").orEmpty(), maxValue = 10_000).toMutableMap()
        counts[boss.id] = ((counts[boss.id] ?: 0) + 1).coerceAtMost(10_000)
        val nextSparks = (sparks(context).toLong() + boss.rewardSparks.toLong())
            .coerceAtMost(MAX_SPARKS.toLong()).toInt()
        p.edit(commit = true) {
            putStringSet(DEFEATED_BOSSES, defeated)
            putString(BOSS_DAMAGE_MAP, encodeBossIntMapJson(damageMap, maxValue = 100_000))
            putString(BOSS_DEFEAT_COUNTS, encodeBossIntMapJson(counts, maxValue = 10_000))
            putInt(SPARKS, nextSparks)
        }
        ReadingRewards.addBonusXpMinutes(context, scaledXpMinutes(context, boss.rewardXpMinutes))
        return true
    }

    fun currentBossState(context: Context, stats: GameStats): GuildBossState {
        val damageMap = bossDamageMinutes(context)
        val defeatedSet = prefs(context).getStringSet(DEFEATED_BOSSES, emptySet()).orEmpty()
        val lifeMins = stats.lifetimeMinutes.coerceIn(0L, 100_000L).toInt()
        val items = bosses.map { boss ->
            val defeated = boss.id in defeatedSet
            val damage = maxOf(damageMap[boss.id] ?: 0, lifeMins)
            val clamped = damage.coerceIn(0, boss.targetMinutes)
            val remaining = (boss.targetMinutes - clamped).coerceAtLeast(0)
            val damageFrac = (clamped.toFloat() / boss.targetMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val hpFrac = (1f - damageFrac).coerceIn(0f, 1f)
            val unlocked = stats.level >= boss.minLevel || defeated || damage >= boss.targetMinutes
            val ready = !defeated && unlocked && damage >= boss.targetMinutes
            BossProgress(
                boss = boss,
                damageMinutes = damage,
                remainingMinutes = remaining,
                damageFraction = damageFrac,
                hpFraction = hpFrac,
                defeated = defeated,
                readyToClaim = ready,
                unlocked = unlocked
            )
        }
        val active = items.firstOrNull { !it.defeated && it.unlocked }
            ?: items.firstOrNull { !it.defeated }
            ?: items.lastOrNull()
        return GuildBossState(
            activeBoss = active,
            bosses = items,
            defeatedCount = items.count { it.defeated }
        )
    }

    private fun parseBossIntMapJson(raw: String, maxValue: Int): Map<String, Int> {
        if (raw.isBlank()) return emptyMap()
        val valid = bosses.map { it.id }.toSet()
        val out = linkedMapOf<String, Int>()
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                if (id in valid) {
                    val v = obj.optInt(id, 0).coerceIn(0, maxValue)
                    if (v > 0) out[id] = v
                }
            }
        }
        return out
    }

    private fun encodeBossIntMapJson(map: Map<String, Int>, maxValue: Int): String {
        val valid = bosses.map { it.id }.toSet()
        val obj = JSONObject()
        for ((k, v) in map) {
            if (k in valid && v > 0) obj.put(k, v.coerceIn(0, maxValue))
        }
        return obj.toString()
    }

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
        val xpAwarded = if (nextPetsToday <= MAX_DAILY_PET_XP_ACTIONS) scaledXpMinutes(context, 2) else 0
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
        val xpAwarded = scaledXpMinutes(context, if (isFree) 5 else 4)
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

    // ───────────────────────── Daily familiar gift ─────────────────────────

    fun canClaimDailyPetGift(context: Context, date: LocalDate = LocalDate.now()): Boolean =
        prefs(context).getString(DAILY_PET_GIFT_DATE, "").orEmpty() != date.toString()

    /** Once per calendar day: +10 Sparks and +10 min bonus XP (no reading time is fabricated). */
    @Synchronized
    fun claimDailyPetGift(context: Context, date: LocalDate = LocalDate.now()): DailyPetGiftResult {
        if (!canClaimDailyPetGift(context, date)) return DailyPetGiftResult(false, 0, 0)
        val next = (sparks(context).toLong() + DAILY_PET_GIFT_SPARKS)
            .coerceAtMost(MAX_SPARKS.toLong()).toInt()
        val xpAwarded = scaledXpMinutes(context, DAILY_PET_GIFT_XP_MINUTES)
        prefs(context).edit(commit = true) {
            putString(DAILY_PET_GIFT_DATE, date.toString())
            putInt(SPARKS, next)
        }
        ReadingRewards.addBonusXpMinutes(context, xpAwarded)
        return DailyPetGiftResult(true, DAILY_PET_GIFT_SPARKS, xpAwarded)
    }

    // ───────────────────────── Evolution & dialogue ─────────────────────────

    fun petEvolutionStage(level: Int): Int = when {
        level >= 12 -> 3
        level >= 6 -> 2
        else -> 1
    }

    fun petEvolutionTitle(level: Int): String = when (petEvolutionStage(level)) {
        3 -> "III · Astralny Mistrz"
        2 -> "II · Strażnik Ksiąg"
        else -> "I · Młody Chowaniec"
    }

    fun petDialogueLine(
        petName: String,
        bookTitle: String,
        mood: Int,
        streak: Int,
        hourOfDay: Int = currentHourOfDay()
    ): String {
        val hour = hourOfDay.coerceIn(0, 23)
        val name = petName.trim().ifBlank { "Chowaniec" }
        val book = bookTitle.trim()
        val night = hour == 23 || hour in 0..4
        val morning = hour in 5..10
        return when {
            mood < 45 -> "$name ziewa: „Przysmak lub głaskanie dodadzą mi sił. Potem wrócimy do lektury!”"
            night && book.isNotBlank() -> "$name szepcze: „Nocna straż przy „$book”. Jeszcze rozdział?”"
            night -> "$name szepcze: „Cicho, gwiazdy czuwają. Czas na nocną lekturę.”"
            morning && book.isNotBlank() -> "$name: „Dzień dobry! Poranny rozdział „$book” czeka na Ciebie.”"
            morning -> "$name: „Dzień dobry, czytelniku! Poranek to dobry czas na książkę.”"
            streak >= 7 -> "$name: „Seria $streak dni! Jesteś legendą Librarium!”"
            streak >= 3 -> "$name: „Seria $streak dni – tak trzymać, skrybo!”"
            book.isNotBlank() -> "$name: „Wróćmy do „$book”. Strony same się nie przewrócą!”"
            else -> "$name: „Wybierz książkę, a ja zaparzę zioła do czytania.”"
        }
    }

    /** Equips the next owned accessory (owned order follows [accessories]) and returns it. */
    @Synchronized
    fun cycleEquippedAccessory(context: Context): PetAccessory {
        val owned = ownedAccessories(context)
        val cycle = accessories.filter { it.id in owned }
        val current = equippedAccessory(context)
        val index = cycle.indexOfFirst { it.id == current }
        val next = cycle[(index + 1).mod(cycle.size)]
        prefs(context).edit(commit = true) { putString(EQUIPPED_ACCESSORY, next.id) }
        return next
    }

    /** Equips the next owned aura (order follows [PetAura.entries]) and returns it. */
    @Synchronized
    fun cycleEquippedAura(context: Context): PetAura {
        val owned = ownedAuras(context)
        val cycle = PetAura.entries.filter { it.id in owned }
        val current = equippedAura(context)
        val index = cycle.indexOf(current)
        val next = cycle[(index + 1).mod(cycle.size)]
        prefs(context).edit(commit = true) { putString(EQUIPPED_AURA, next.id) }
        return next
    }

    // ───────────────────────── Reader world map ─────────────────────────

    val worldRegions = listOf(
        WorldMapRegion("novice_haven", "Przystań Nowicjusza", "Pierwsze kroki skryby", 0L, 0, 10),
        WorldMapRegion("whispering_woods", "Las Szeptów", "Szelest kartek wśród drzew", 60L, 5, 15),
        WorldMapRegion("mist_library", "Biblioteka Mgły", "Regały zagubione we mgle", 180L, 15, 20),
        WorldMapRegion("alchemist_tower", "Wieża Alchemika", "Eliksiry i zwoje na szczycie", 360L, 30, 30),
        WorldMapRegion("grimoire_citadel", "Cytadela Grimuarów", "Twierdza zaklętych ksiąg", 720L, 60, 40),
        WorldMapRegion("astral_archive", "Gwiezdne Archiwum", "Archiwum pod kopułą gwiazd", 1500L, 120, 60)
    )

    /** A region opens once lifetime reading minutes OR completed chapters reach its requirement. */
    fun isWorldRegionUnlocked(region: WorldMapRegion, stats: GameStats): Boolean =
        stats.lifetimeMinutes >= region.requiredMinutes ||
            stats.chaptersCompleted >= region.requiredChapters

    fun currentWorldRegion(stats: GameStats): WorldMapRegion =
        worldRegions.lastOrNull { isWorldRegionUnlocked(it, stats) } ?: worldRegions.first()

    fun claimedWorldChests(context: Context): Set<String> {
        val valid = worldRegions.map { it.id }.toSet()
        return prefs(context).getStringSet(CLAIMED_WORLD_CHESTS, emptySet())
            .orEmpty()
            .filterTo(linkedSetOf()) { it in valid }
    }

    /** Returns Sparks awarded, or 0 if the region is unknown, still locked or already claimed. */
    @Synchronized
    fun claimWorldMapChest(context: Context, regionId: String, stats: GameStats): Int {
        val region = worldRegions.firstOrNull { it.id == regionId } ?: return 0
        if (!isWorldRegionUnlocked(region, stats)) return 0
        val claimed = claimedWorldChests(context)
        if (region.id in claimed) return 0
        val next = (sparks(context).toLong() + region.chestSparks)
            .coerceAtMost(MAX_SPARKS.toLong()).toInt()
        prefs(context).edit(commit = true) {
            putStringSet(CLAIMED_WORLD_CHESTS, (claimed + region.id).toSet())
            putInt(SPARKS, next)
        }
        return region.chestSparks
    }

    // ───────────────────────── Hero attributes ─────────────────────────

    fun focusSessionsTotal(context: Context): Int = focusSessionsCompleted(context)

    private fun attributeLevel(points: Long): Int = (points.coerceAtLeast(0L) + 1L).coerceIn(1L, 99L).toInt()

    fun computeHeroAttributes(stats: GameStats, focusSessions: Int = 0): HeroAttributes {
        val wisdom = attributeLevel((stats.notes + stats.dictionaryLookups).toLong())
        val stamina = attributeLevel(stats.streak * 4L + stats.lifetimeMinutes / 45L)
        val focus = attributeLevel(focusSessions.coerceAtLeast(0) * 5L + stats.chaptersCompleted / 2L)
        val erudition = attributeLevel(
            stats.finishedBooks * 8L + stats.totalBooks + stats.formatsCount * 4L
        )
        val bonus = ((wisdom + stamina + focus + erudition - 4) / 16).coerceIn(0, 25)
        return HeroAttributes(wisdom, stamina, focus, erudition, bonus)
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
        val mergedSecrets = mutableMapOf<String, Boolean>()
        val mergedQuests = mutableMapOf<String, String>()
        val keys = source.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val entry = source.optJSONObject(key) ?: continue
            if (key.startsWith("achievement_") && entry.optString("kind") == "bool") {
                val merged = p.getBoolean(key, false) || entry.optBoolean("value", false)
                if (merged) mergedAchievements[key] = true
            } else if (key.startsWith("secret_unlocked_") && entry.optString("kind") == "bool") {
                val merged = p.getBoolean(key, false) || entry.optBoolean("value", false)
                if (merged) mergedSecrets[key] = true
            } else if (key.startsWith("quest_claim_") && entry.optString("kind") == "string") {
                val backupPeriod = entry.optString("value", "")
                val localPeriod = p.getString(key, "") ?: ""
                val best = if (backupPeriod > localPeriod) backupPeriod else localPeriod
                if (best.isNotEmpty()) mergedQuests[key] = best
            }
        }

        val validAccessories = accessories.map { it.id }.toSet()
        val localOwnedAcc = p.getStringSet(OWNED_ACCESSORIES, emptySet()).orEmpty()
            .filterTo(linkedSetOf()) { it in validAccessories }
        val backupOwnedAcc = readStringSet(source, OWNED_ACCESSORIES)
            .filterTo(linkedSetOf()) { it in validAccessories }
        val mergedOwnedAcc = (localOwnedAcc + backupOwnedAcc + "cozy_scarf").toSet()

        val localAcc = p.getString(EQUIPPED_ACCESSORY, "")?.takeIf { it in mergedOwnedAcc }.orEmpty()
        val backupAcc = readString(source, EQUIPPED_ACCESSORY).takeIf { it in mergedOwnedAcc }.orEmpty()
        val mergedAcc = localAcc.ifBlank { backupAcc }

        val localAtmRaw = p.getString(ROOM_ATMOSPHERE, null)
        val backupAtmRaw = readString(source, ROOM_ATMOSPHERE).takeIf { it.isNotBlank() }
        val mergedAtm = when {
            !localAtmRaw.isNullOrBlank() && RoomAtmosphere.fromId(localAtmRaw) != RoomAtmosphere.AUTO ->
                RoomAtmosphere.fromId(localAtmRaw).id
            backupAtmRaw != null -> RoomAtmosphere.fromId(backupAtmRaw).id
            !localAtmRaw.isNullOrBlank() -> RoomAtmosphere.fromId(localAtmRaw).id
            else -> RoomAtmosphere.AUTO.id
        }

        val validSecretIds = secretAchievements.map { it.id }.toSet()
        val mergedSecretSet = (
            p.getStringSet(SECRET_UNLOCKED_SET, emptySet()).orEmpty() +
                readStringSet(source, SECRET_UNLOCKED_SET) +
                mergedSecrets.keys.map { it.removePrefix("secret_unlocked_") }
            ).filterTo(linkedSetOf()) { it in validSecretIds }

        val mergedFocusSessions = maxOf(
            p.getInt(FOCUS_SESSIONS_TOTAL, 0),
            readInt(source, FOCUS_SESSIONS_TOTAL, 0)
        ).coerceAtLeast(0)
        val mergedFocusMinutes = maxOf(
            p.getInt(FOCUS_MINUTES_TOTAL, 0),
            readInt(source, FOCUS_MINUTES_TOTAL, 0)
        ).coerceAtLeast(0)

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

        val validRelics = relics.map { it.id }.toSet()
        val localOwnedRelics = p.getStringSet(OWNED_RELICS, emptySet()).orEmpty()
            .filterTo(linkedSetOf()) { it in validRelics }
        val backupOwnedRelics = readStringSet(source, OWNED_RELICS)
            .filterTo(linkedSetOf()) { it in validRelics }
        val mergedOwnedRelics = (localOwnedRelics + backupOwnedRelics).toSet()

        val localEquippedRelics = p.getStringSet(EQUIPPED_RELICS, emptySet()).orEmpty()
            .filterTo(linkedSetOf()) { it in mergedOwnedRelics }
        val backupEquippedRelics = readStringSet(source, EQUIPPED_RELICS)
            .filterTo(linkedSetOf()) { it in mergedOwnedRelics }
        val mergedEquippedRelics = (localEquippedRelics + backupEquippedRelics).toSet()

        val validAuras = PetAura.entries.map { it.id }.toSet()
        val localOwnedAuras = p.getStringSet(OWNED_AURAS, emptySet()).orEmpty()
            .filterTo(linkedSetOf()) { it in validAuras }
        val backupOwnedAuras = readStringSet(source, OWNED_AURAS)
            .filterTo(linkedSetOf()) { it in validAuras }
        val mergedOwnedAuras = (localOwnedAuras + backupOwnedAuras + PetAura.NONE.id).toSet()

        val localAura = PetAura.fromId(p.getString(EQUIPPED_AURA, PetAura.NONE.id))
            .takeIf { it.id in mergedOwnedAuras } ?: PetAura.NONE
        val backupAura = PetAura.fromId(readString(source, EQUIPPED_AURA))
            .takeIf { it.id in mergedOwnedAuras } ?: PetAura.NONE
        val mergedAura = if (localAura != PetAura.NONE) localAura.id else backupAura.id

        val validBosses = bosses.map { it.id }.toSet()
        val localDefeatedBosses = p.getStringSet(DEFEATED_BOSSES, emptySet()).orEmpty()
            .filterTo(linkedSetOf()) { it in validBosses }
        val backupDefeatedBosses = readStringSet(source, DEFEATED_BOSSES)
            .filterTo(linkedSetOf()) { it in validBosses }
        val mergedDefeatedBosses = (localDefeatedBosses + backupDefeatedBosses).toSet()

        val localDamageMap = parseBossIntMapJson(p.getString(BOSS_DAMAGE_MAP, "").orEmpty(), maxValue = 100_000)
        val backupDamageMap = parseBossIntMapJson(readString(source, BOSS_DAMAGE_MAP), maxValue = 100_000)
        val mergedDamageMap = linkedMapOf<String, Int>()
        for (boss in bosses) {
            val best = maxOf(localDamageMap[boss.id] ?: 0, backupDamageMap[boss.id] ?: 0)
            val floored = if (boss.id in mergedDefeatedBosses) maxOf(best, boss.targetMinutes) else best
            if (floored > 0) mergedDamageMap[boss.id] = floored
        }
        val mergedDamageJson = encodeBossIntMapJson(mergedDamageMap, maxValue = 100_000)

        val localDefeatCounts = parseBossIntMapJson(p.getString(BOSS_DEFEAT_COUNTS, "").orEmpty(), maxValue = 10_000)
        val backupDefeatCounts = parseBossIntMapJson(readString(source, BOSS_DEFEAT_COUNTS), maxValue = 10_000)
        val mergedDefeatCounts = linkedMapOf<String, Int>()
        for (boss in bosses) {
            val best = maxOf(localDefeatCounts[boss.id] ?: 0, backupDefeatCounts[boss.id] ?: 0)
            val floored = if (boss.id in mergedDefeatedBosses) maxOf(best, 1) else best
            if (floored > 0) mergedDefeatCounts[boss.id] = floored
        }
        val mergedDefeatCountsJson = encodeBossIntMapJson(mergedDefeatCounts, maxValue = 10_000)

        val mergedGiftDate = maxDateString(
            p.getString(DAILY_PET_GIFT_DATE, "").orEmpty(),
            readString(source, DAILY_PET_GIFT_DATE)
        )
        val validRegions = worldRegions.map { it.id }.toSet()
        val mergedWorldChests = (
            p.getStringSet(CLAIMED_WORLD_CHESTS, emptySet()).orEmpty() +
                readStringSet(source, CLAIMED_WORLD_CHESTS)
            ).filterTo(linkedSetOf()) { it in validRegions }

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
            if (mergedGiftDate.isNotEmpty()) putString(DAILY_PET_GIFT_DATE, mergedGiftDate)
            if (mergedWorldChests.isNotEmpty()) putStringSet(CLAIMED_WORLD_CHESTS, mergedWorldChests)
            putLong("lifetime_credited_seconds", floorCredited)
            putBoolean("imported_v1", true)
            putStringSet(OWNED_ACCESSORIES, mergedOwnedAcc)
            putString(EQUIPPED_ACCESSORY, mergedAcc)
            putString(ROOM_ATMOSPHERE, mergedAtm)
            if (mergedSecretSet.isNotEmpty()) putStringSet(SECRET_UNLOCKED_SET, mergedSecretSet)
            putInt(FOCUS_SESSIONS_TOTAL, mergedFocusSessions)
            putInt(FOCUS_MINUTES_TOTAL, mergedFocusMinutes)
            if (mergedOwnedRelics.isNotEmpty()) putStringSet(OWNED_RELICS, mergedOwnedRelics)
            if (mergedEquippedRelics.isNotEmpty()) putStringSet(EQUIPPED_RELICS, mergedEquippedRelics)
            putStringSet(OWNED_AURAS, mergedOwnedAuras)
            putString(EQUIPPED_AURA, mergedAura)
            if (mergedDamageJson != "{}") putString(BOSS_DAMAGE_MAP, mergedDamageJson)
            if (mergedDefeatCountsJson != "{}") putString(BOSS_DEFEAT_COUNTS, mergedDefeatCountsJson)
            if (mergedDefeatedBosses.isNotEmpty()) putStringSet(DEFEATED_BOSSES, mergedDefeatedBosses)
            for ((k, v) in mergedAchievements) putBoolean(k, v)
            for ((k, v) in mergedSecrets) putBoolean(k, v)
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
