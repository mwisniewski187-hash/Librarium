package pl.librarium.data

import android.content.Context
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.librarium.AlchemyElixir
import pl.librarium.CompanionEvolution
import pl.librarium.EvolutionStage
import pl.librarium.PetAura
import pl.librarium.ReadingAlchemy
import pl.librarium.ReadingGame
import pl.librarium.SanctuaryDailyEvent
import pl.librarium.reader.AmbientSoundPreset
import pl.librarium.reader.AmbientSoundscapePlayer
import pl.librarium.reader.ExpeditionPreset
import pl.librarium.reader.PixelSfxEngine
import pl.librarium.reader.ReadingExpeditionStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryBackupTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun clearData() {
        context.deleteDatabase("librarium.db")
        listOf(
            "reader_settings",
            "reading_goals",
            "settings",
            "library_shelf",
            "reading_rewards",
            "library_view",
            "reading_alchemy",
            "companion_evolution",
            "reading_expeditions",
            "sanctuary_events",
            "hero_profile"
        ).forEach {
            context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private fun sample(): Pair<LibraryDb, LocalBook> {
        clearData()
        val db = LibraryDb(context)
        val file = File(context.filesDir, "books/backup-test-" + UUID.randomUUID() + ".pdf")
        file.parentFile!!.mkdirs()
        file.writeText("%PDF-1.7\nSample PDF content for Librarium test")
        val sha = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
        val book = LocalBook(
            id = UUID.randomUUID().toString(), title = "Przywrócona książka",
            author = "Autor", filePath = file.absolutePath, format = "pdf", checksum = sha
        )
        db.insert(book)
        db.updateBookExtras(book.id, "Historia Polski", 2.0, listOf("Historia", "Ulubione"))
        db.addBookmark(book.id, 0, 35, "Moja zakładka", .34f)
        db.addReaderNote(book.id, 0, .34f, "Cytat do zachowania", "Ważna uwaga")
        db.logReadingSession(book.id, 30)
        val shelf = db.createCollection("Do sprawdzenia")
        db.setBookInCollection(book.id, shelf, true)
        db.setReadingStatus(book.id, ReadingStatus.FINISHED)
        context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE)
            .edit().putInt("daily_minutes", 45).commit()
        context.getSharedPreferences("library_shelf", Context.MODE_PRIVATE)
            .edit().putStringSet("favorites", setOf(book.id)).commit()
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
            .edit().putInt(book.id + ".font", 145).commit()
        return db to book
    }

    @Test fun roundTripBooksNotesCollectionsAndPreferencesAndRepeatIsIdempotent() {
        val (db, book) = sample()
        val sourceFile = File(book.filePath)
        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        assertTrue(backup.size() > sourceFile.length())
        db.close()
        assertTrue(context.deleteDatabase("librarium.db"))
        context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("library_shelf", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE).edit().clear().commit()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            val result = manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(1, result.booksAdded)
            assertEquals(0, result.booksReused)
            assertEquals(1, result.notesAdded)
            assertEquals(1, restored.allBooks().size)
            val after = restored.allBooks().single()
            assertEquals(book.title, after.title)
            assertEquals("Historia Polski", after.series)
            assertEquals(2.0, after.seriesIndex, .001)
            assertEquals(setOf("Historia", "Ulubione"), restored.bookTags()[after.id]!!.toSet())
            assertTrue(File(after.filePath).isFile)
            assertEquals(1, restored.readerNotes(after.id).size)
            assertEquals(1, restored.bookmarks(after.id).size)
            assertEquals(ReadingStatus.FINISHED, restored.readingStatuses()[after.id])
            assertEquals(1, restored.collections().single().bookCount)
            assertEquals(30L, restored.readingTimeSeconds())
            assertEquals(45, context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE)
                .getInt("daily_minutes", 0))
            assertEquals(145, context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
                .getInt(after.id + ".font", 0))
            assertTrue(context.getSharedPreferences("library_shelf", Context.MODE_PRIVATE)
                .getStringSet("favorites", emptySet())!!.contains(after.id))

            val repeated = manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(0, repeated.booksAdded)
            assertEquals(1, repeated.booksReused)
            assertEquals(0, repeated.notesAdded)
            assertEquals(1, restored.readerNotes(after.id).size)
            assertEquals(1, restored.bookmarks(after.id).size)
            assertEquals(30L, restored.readingTimeSeconds())
        }
        sourceFile.delete()
        clearData()
    }

    @Test fun corruptPayloadFailsBeforeAnyDatabaseMutation() {
        val (db, book) = sample()
        val output = ByteArrayOutputStream()
        LibraryBackup(context, db).exportTo(output)
        val forged = ByteArrayOutputStream()
        ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { source ->
            ZipOutputStream(forged).use { sink ->
                while (true) {
                    val entry = source.nextEntry ?: break
                    val original = source.readBytes()
                    sink.putNextEntry(ZipEntry(entry.name))
                    if (entry.name.endsWith(".pdf")) sink.write(original.reversedArray())
                    else sink.write(original)
                    sink.closeEntry()
                }
            }
        }
        val booksBefore = db.allBooks().size
        val failure = runCatching { LibraryBackup(context, db).restoreFrom(
            ByteArrayInputStream(forged.toByteArray())) }
        assertTrue(failure.isFailure)
        assertEquals(booksBefore, db.allBooks().size)
        assertEquals(1, db.readerNotes(book.id).size)
        db.close()
        clearData()
        File(book.filePath).delete()
    }

    @Test fun rewardsGameAndPaletteRoundTripIdempotentlyWithoutSparkInflation() {
        val (db, book) = sample()
        // Reach level 3+ (at least 60 minutes = 3600s) so palette 3 (Szmaragd) and pet level 3 unlock.
        context.getSharedPreferences("reading_rewards", Context.MODE_PRIVATE).edit()
            .putBoolean("imported_v1", true)
            .putLong("lifetime_credited_seconds", 3600L)
            .putLong("bonus_xp_seconds", 900L)
            .putInt("selected_pet_level", 3)
            .putInt("spark_balance", 42)
            .putStringSet("room_owned", setOf("bookshelf", "lamp", "fireplace"))
            .putString("room_equipped", "lamp")
            .putStringSet("room_equipped_set", setOf("bookshelf", "lamp", "fireplace"))
            .putStringSet("unlocked_themes_sparks", setOf("7"))
            .putStringSet("unlocked_pets_sparks", setOf("10"))
            .putInt("pet_care_mood", 94)
            .putString("pet_care_last_free_feed_date", "2026-11-13")
            .putInt("pet_care_total_actions", 6)
            .putBoolean("achievement_first_steps", true)
            .putString("quest_claim_daily_10", "2026-11-13")
            .commit()
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            .putBoolean("darkUi", true)
            .putInt("uiPalette", 7)
            .commit()

        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        db.close()
        clearData()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))

            val rewardPrefs = context.getSharedPreferences("reading_rewards", Context.MODE_PRIVATE)
            assertEquals(3600L, rewardPrefs.getLong("lifetime_credited_seconds", 0L))
            assertEquals(900L, rewardPrefs.getLong("bonus_xp_seconds", 0L))
            assertEquals(3, rewardPrefs.getInt("selected_pet_level", 0))
            assertEquals(42, rewardPrefs.getInt("spark_balance", 0))
            assertEquals("lamp", rewardPrefs.getString("room_equipped", ""))
            assertTrue(rewardPrefs.getStringSet("room_owned", emptySet())!!.containsAll(listOf("bookshelf", "lamp", "fireplace")))
            assertEquals(setOf("bookshelf", "lamp", "fireplace"), pl.librarium.ReadingGame.equippedSet(context))
            assertTrue(pl.librarium.ReadingRewards.isThemeUnlocked(context, 7, 1))
            assertTrue(pl.librarium.ReadingRewards.isPetUnlocked(context, 10, 1))
            assertEquals(94, rewardPrefs.getInt("pet_care_mood", 0))
            assertEquals("2026-11-13", rewardPrefs.getString("pet_care_last_free_feed_date", ""))
            assertEquals(6, rewardPrefs.getInt("pet_care_total_actions", 0))
            assertTrue(rewardPrefs.getBoolean("achievement_first_steps", false))
            assertEquals("2026-11-13", rewardPrefs.getString("quest_claim_daily_10", ""))

            val settingsPrefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            assertTrue(settingsPrefs.getBoolean("darkUi", false))
            assertEquals(7, settingsPrefs.getInt("uiPalette", -1))

            // Second restore of same backup must not duplicate Sparks or bonus XP.
            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(42, rewardPrefs.getInt("spark_balance", 0))
            assertEquals(900L, rewardPrefs.getLong("bonus_xp_seconds", 0L))

            // Higher local progress cannot be downgraded or re-credited by an older backup.
            rewardPrefs.edit()
                .putLong("lifetime_credited_seconds", 7200L)
                .putLong("bonus_xp_seconds", 1800L)
                .putInt("spark_balance", 99)
                .commit()
            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(7200L, rewardPrefs.getLong("lifetime_credited_seconds", 0L))
            assertEquals(1800L, rewardPrefs.getLong("bonus_xp_seconds", 0L))
            assertEquals(99, rewardPrefs.getInt("spark_balance", 0))
            val creditedAfter = pl.librarium.ReadingRewards.credit(context, 300)
            assertEquals(7500L, creditedAfter)
            assertEquals(100, rewardPrefs.getInt("spark_balance", 0))
        }
        File(book.filePath).delete()
        clearData()
    }

    @Test fun v5Rpg2AccessoriesAtmosphereSecretsGoalsAndAmberTintRoundTripSafely() {
        val (db, book) = sample()
        pl.librarium.ReadingGame.earnForReading(context, 0L, 200L * 60L)
        assertTrue(pl.librarium.ReadingGame.unlockAccessory(context, "wizard_hat"))
        assertTrue(pl.librarium.ReadingGame.selectAccessory(context, "wizard_hat"))
        pl.librarium.ReadingGame.setRoomAtmosphere(context, pl.librarium.RoomAtmosphere.GOLDEN_HOUR)
        assertEquals(listOf("secret_night_owl"), pl.librarium.ReadingGame.recordReadingHour(context, 23))
        assertEquals(38, pl.librarium.ReadingGame.completeFocusSession(context, 25))

        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE).edit()
            .putFloat("amber_tint", 0.35f)
            .commit()
        context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE).edit()
            .putInt("annual_goal", 36)
            .commit()

        val hasFlashcards = db.readableDatabase.rawQuery(
            "SELECT 1 FROM sqlite_master WHERE type='table' AND name='vocab_flashcards' LIMIT 1",
            null
        ).use { it.moveToFirst() }
        if (hasFlashcards) {
            db.writableDatabase.execSQL(
                "INSERT INTO vocab_flashcards (term, definition, book_title, mastery, next_review_at, created_at) " +
                    "VALUES ('epopeja', 'Rozbudowany utwór epicki', 'Pan Tadeusz', 2, 1700000000000, 1699000000000)"
            )
        }

        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        db.close()
        clearData()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))

            assertEquals("wizard_hat", pl.librarium.ReadingGame.equippedAccessory(context))
            assertTrue(pl.librarium.ReadingGame.isAccessoryUnlocked(context, "wizard_hat"))
            assertTrue(pl.librarium.ReadingGame.isAccessoryUnlocked(context, "floating_lantern"))
            assertEquals(pl.librarium.RoomAtmosphere.GOLDEN_HOUR, pl.librarium.ReadingGame.roomAtmosphere(context))
            assertTrue(pl.librarium.ReadingGame.isSecretUnlocked(context, "secret_night_owl"))
            assertEquals(1, pl.librarium.ReadingGame.focusSessionsCompleted(context))
            assertEquals(25, pl.librarium.ReadingGame.focusMinutesTotal(context))
            assertEquals(
                0.35f,
                context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE).getFloat("amber_tint", 0f),
                0.001f
            )
            assertEquals(
                36,
                context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE).getInt("annual_goal", 0)
            )
            if (hasFlashcards) {
                val count = restored.readableDatabase.rawQuery(
                    "SELECT COUNT(*) FROM vocab_flashcards WHERE term='epopeja'",
                    null
                ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
                assertEquals(1, count)
            }
        }
        File(book.filePath).delete()
        clearData()
    }

    @Test fun v6RpgBazaarRelicsAurasBossesAndAmbientRoundTripSafely() {
        val (db, book) = sample()
        // earnForReading caps single-call awards at 90 Sparks; use two sessions for 150 Sparks total.
        ReadingGame.earnForReading(context, 0L, 450L * 60L)
        ReadingGame.earnForReading(context, 0L, 300L * 60L)
        assertEquals(150, ReadingGame.sparks(context))
        assertTrue(ReadingGame.buyOrEquipRelic(context, "bonsai_tree"))
        assertTrue(ReadingGame.buyOrEquipRelic(context, "pendulum_clock"))
        assertTrue(ReadingGame.toggleRelicEquipped(context, "bonsai_tree"))
        assertTrue(ReadingGame.buyOrSelectAura(context, PetAura.RUNIC_CIRCLE))
        ReadingGame.recordBossReadingProgress(context, 90)
        assertTrue(ReadingGame.claimBossVictory(context, "distraction_golem", 90L))

        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            .putString("uiSkin", "cozy_pixel_wood")
            .commit()
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE).edit()
            .putString("ambient_preset", AmbientSoundPreset.RAIN.id)
            .putFloat("ambient_volume", 0.65f)
            .commit()

        val expectedSparks = ReadingGame.sparks(context)
        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        db.close()

        var manifestVersion = -1
        ZipInputStream(ByteArrayInputStream(backup.toByteArray())).use { zip ->
            val entry = zip.nextEntry
            assertNotNull(entry)
            assertEquals("manifest.json", entry!!.name)
            val manifest = JSONObject(String(zip.readBytes(), Charsets.UTF_8))
            manifestVersion = manifest.getInt("version")
            val rewards = manifest.getJSONObject("preferences").getJSONObject("reading_rewards")
            assertTrue(rewards.has("owned_relics"))
            assertTrue(rewards.has("equipped_relics"))
            assertTrue(rewards.has("owned_auras"))
            assertTrue(rewards.has("equipped_aura"))
            assertTrue(rewards.has("boss_damage_map"))
            assertTrue(rewards.has("defeated_bosses"))
        }
        assertEquals(10, manifestVersion)

        clearData()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))

            assertEquals(expectedSparks, ReadingGame.sparks(context))
            assertEquals(setOf("bonsai_tree", "pendulum_clock"), ReadingGame.ownedRelics(context))
            assertEquals(setOf("pendulum_clock"), ReadingGame.equippedRelics(context))
            assertEquals(setOf("none", "runic_circle"), ReadingGame.ownedAuras(context))
            assertEquals(PetAura.RUNIC_CIRCLE, ReadingGame.equippedAura(context))
            assertTrue(ReadingGame.isBossDefeated(context, "distraction_golem"))
            assertFalse(ReadingGame.isBossDefeated(context, "procrastination_dragon"))
            assertEquals(90, ReadingGame.bossDamageMinutes(context)["procrastination_dragon"])
            assertEquals(
                "cozy_pixel_wood",
                context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("uiSkin", "")
            )
            assertEquals(AmbientSoundPreset.RAIN, AmbientSoundscapePlayer.currentPreset(context))
            assertEquals(0.65f, AmbientSoundscapePlayer.currentVolume(context), 0.001f)

            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(expectedSparks, ReadingGame.sparks(context))
            assertFalse(ReadingGame.claimBossVictory(context, "distraction_golem", 500L))
        }
        File(book.filePath).delete()
        clearData()
    }

    @Test fun v5BackupArchiveRestoresCleanlyUnderV6Importer() {
        val (db, book) = sample()
        ReadingGame.earnForReading(context, 0L, 100L * 60L)
        assertTrue(ReadingGame.unlockAccessory(context, "scholar_glasses"))

        val v6Bytes = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(v6Bytes))
        db.close()

        val v5Bytes = ByteArrayOutputStream()
        ZipInputStream(ByteArrayInputStream(v6Bytes.toByteArray())).use { src ->
            ZipOutputStream(v5Bytes).use { dst ->
                while (true) {
                    val entry = src.nextEntry ?: break
                    val data = src.readBytes()
                    dst.putNextEntry(ZipEntry(entry.name))
                    if (entry.name == "manifest.json") {
                        val manifest = JSONObject(String(data, Charsets.UTF_8))
                        manifest.put("version", 5)
                        val rewards = manifest.getJSONObject("preferences").optJSONObject("reading_rewards")
                        listOf(
                            "owned_relics",
                            "equipped_relics",
                            "owned_auras",
                            "equipped_aura",
                            "boss_damage_map",
                            "defeated_bosses"
                        ).forEach { rewards?.remove(it) }
                        dst.write(manifest.toString().toByteArray(Charsets.UTF_8))
                    } else {
                        dst.write(data)
                    }
                    dst.closeEntry()
                }
            }
        }

        clearData()
        LibraryDb(context).use { restored ->
            val res = LibraryBackup(context, restored).restoreFrom(ByteArrayInputStream(v5Bytes.toByteArray()))
            assertEquals(1, res.booksAdded)
            assertEquals(8, ReadingGame.sparks(context))
            assertTrue(ReadingGame.isAccessoryUnlocked(context, "scholar_glasses"))
            assertTrue(ReadingGame.ownedRelics(context).isEmpty())
            assertEquals(PetAura.NONE, ReadingGame.equippedAura(context))
            assertFalse(ReadingGame.isBossDefeated(context, "distraction_golem"))
        }
        File(book.filePath).delete()
        clearData()
    }

    @Test fun v7AlchemyBookReviewsWishlistAndPixelSfxRoundTripIdempotently() {
        val (db, book) = sample()
        ReadingGame.earnForReading(context, 0L, 450L * 60L) // 90 Sparks
        ReadingGame.earnForReading(context, 0L, 150L * 60L) // +30 Sparks = 120 Sparks
        val now = System.currentTimeMillis()
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.STREAK_SHIELD, now))
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.SPARKS_BOOST, now))
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.XP_DOUBLE, now))
        assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.BOSS_BLADE, now))

        db.saveBookReview(book.id, 5, "Arcydzieło lektury!", 1_700_000_000_000L)
        db.addToWishlist("Lalka", "Bolesław Prus", "epub", "Wolne Lektury")
        db.addToWishlist("Solaris", "Stanisław Lem", "epub", "Anna's Archive")
        PixelSfxEngine.setEnabled(context, false)

        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        db.close()

        ZipInputStream(ByteArrayInputStream(backup.toByteArray())).use { zip ->
            val entry = zip.nextEntry
            assertNotNull(entry)
            val manifest = JSONObject(String(zip.readBytes(), Charsets.UTF_8))
            assertEquals(10, manifest.getInt("version"))
            assertTrue(manifest.getJSONObject("tables").has("book_reviews"))
            assertTrue(manifest.getJSONObject("tables").has("catalog_wishlist"))
            assertTrue(manifest.getJSONObject("preferences").has("reading_alchemy"))
        }

        clearData()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            val result = manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(1, result.booksAdded)

            val restoredBook = restored.allBooks().single()
            val review = restored.bookReview(restoredBook.id)
            assertNotNull(review)
            assertEquals(5, review!!.rating)
            assertEquals("Arcydzieło lektury!", review.review)
            assertEquals(1_700_000_000_000L, review.finishedAt)

            val wishlist = restored.wishlistItems()
            assertEquals(2, wishlist.size)
            assertEquals(setOf("Lalka", "Solaris"), wishlist.map { it.title }.toSet())

            assertEquals(1, ReadingAlchemy.streakShieldCount(context))
            assertEquals(3, ReadingAlchemy.sparksBoostCharges(context))
            assertEquals(2.0f, ReadingAlchemy.xpMultiplier(context, now), 0.0001f)
            assertEquals(2, ReadingAlchemy.bossDamageMultiplier(context, now))
            assertFalse(PixelSfxEngine.isEnabled(context))

            // Repeat restore must stay idempotent and never overwrite newer local reviews or higher shields.
            restored.saveBookReview(restoredBook.id, 3, "Zmieniona lokalnie", 1_700_100_000_000L)
            ReadingGame.earnForReading(context, 0L, 125L * 60L) // 25 Sparks
            assertTrue(ReadingAlchemy.brew(context, AlchemyElixir.STREAK_SHIELD, now))
            assertEquals(2, ReadingAlchemy.streakShieldCount(context))

            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            val keptReview = restored.bookReview(restoredBook.id)!!
            assertEquals(3, keptReview.rating)
            assertEquals("Zmieniona lokalnie", keptReview.review)
            assertEquals(2, restored.wishlistItems().size)
            assertEquals(2, ReadingAlchemy.streakShieldCount(context))
        }
        File(book.filePath).delete()
        clearData()
    }

    @Test fun v6BackupArchiveRestoresCleanlyUnderV7Importer() {
        val (db, book) = sample()
        ReadingGame.earnForReading(context, 0L, 225L * 60L) // 45 Sparks
        assertTrue(ReadingGame.buyOrEquipRelic(context, "bonsai_tree"))
        assertTrue(ReadingGame.buyOrSelectAura(context, PetAura.STARDUST))

        val v7Bytes = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(v7Bytes))
        db.close()

        val v6Bytes = ByteArrayOutputStream()
        ZipInputStream(ByteArrayInputStream(v7Bytes.toByteArray())).use { src ->
            ZipOutputStream(v6Bytes).use { dst ->
                while (true) {
                    val entry = src.nextEntry ?: break
                    val data = src.readBytes()
                    dst.putNextEntry(ZipEntry(entry.name))
                    if (entry.name == "manifest.json") {
                        val manifest = JSONObject(String(data, Charsets.UTF_8))
                        manifest.put("version", 6)
                        manifest.getJSONObject("tables").remove("book_reviews")
                        manifest.getJSONObject("tables").remove("catalog_wishlist")
                        manifest.getJSONObject("preferences").remove("reading_alchemy")
                        dst.write(manifest.toString().toByteArray(Charsets.UTF_8))
                    } else {
                        dst.write(data)
                    }
                    dst.closeEntry()
                }
            }
        }

        clearData()
        LibraryDb(context).use { restored ->
            val res = LibraryBackup(context, restored).restoreFrom(ByteArrayInputStream(v6Bytes.toByteArray()))
            assertEquals(1, res.booksAdded)
            assertEquals(1, res.notesAdded)
            assertTrue(restored.allBookReviews().isEmpty())
            assertTrue(restored.wishlistItems().isEmpty())
            assertEquals(setOf("bonsai_tree"), ReadingGame.ownedRelics(context))
            assertEquals(PetAura.STARDUST, ReadingGame.equippedAura(context))
            assertEquals(0, ReadingAlchemy.streakShieldCount(context))
            assertEquals(0, ReadingAlchemy.sparksBoostCharges(context))
        }
        File(book.filePath).delete()
        clearData()
    }

    @Test fun v8EvolutionExpeditionSanctuaryAndPixelCoversRoundTripIdempotently() {
        val (db, book) = sample()
        CompanionEvolution.awardBondXp(context, petUnlockLevel = 1, amount = 150)
        CompanionEvolution.setDisplayStage(context, petUnlockLevel = 1, stage = 2)
        CompanionEvolution.awardBondXp(context, petUnlockLevel = 3, amount = 400)
        ReadingExpeditionStore.recordCompletion(context, ExpeditionPreset.STANDARD_25, elapsedSeconds = 1500, stageBonusPercent = 10)
        val epochDay = 20_500L
        val encounter = SanctuaryDailyEvent.todayEncounter(context, epochDay)
        val picked = encounter.choices.first()
        assertNotNull(SanctuaryDailyEvent.resolveChoice(context, picked.id, epochDay))
        LocalCoverThumbnails.setPixelCoversEnabled(context, false)

        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        db.close()

        ZipInputStream(ByteArrayInputStream(backup.toByteArray())).use { zip ->
            val entry = zip.nextEntry
            assertNotNull(entry)
            val manifest = JSONObject(String(zip.readBytes(), Charsets.UTF_8))
            assertEquals(10, manifest.getInt("version"))
            val prefs = manifest.getJSONObject("preferences")
            assertTrue(prefs.has("companion_evolution"))
            assertTrue(prefs.has("reading_expeditions"))
            assertTrue(prefs.has("sanctuary_events"))
            assertTrue(prefs.has("library_view"))
        }

        clearData()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            val result = manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(1, result.booksAdded)

            val pet1 = CompanionEvolution.stateFor(context, 1)
            assertEquals(150, pet1.bondXp)
            assertEquals(EvolutionStage.STAGE_2, pet1.unlockedStage)
            assertEquals(EvolutionStage.STAGE_2, pet1.displayStage)
            val pet3 = CompanionEvolution.stateFor(context, 3)
            assertEquals(400, pet3.bondXp)
            assertEquals(EvolutionStage.STAGE_3, pet3.unlockedStage)

            assertEquals(1, ReadingExpeditionStore.completedCount(context))
            assertEquals(25, ReadingExpeditionStore.totalFocusMinutes(context))
            assertEquals(ExpeditionPreset.STANDARD_25, ReadingExpeditionStore.lastPreset(context))

            val restoredEncounter = SanctuaryDailyEvent.todayEncounter(context, epochDay)
            assertEquals(picked.id, restoredEncounter.resolvedChoiceId)
            assertNull(SanctuaryDailyEvent.resolveChoice(context, picked.id, epochDay))
            assertFalse(LocalCoverThumbnails.isPixelCoversEnabled(context))

            // Higher local bond XP and expedition counts are preserved on repeat/older backup restore.
            CompanionEvolution.awardBondXp(context, petUnlockLevel = 1, amount = 250) // 400 total
            ReadingExpeditionStore.recordCompletion(context, ExpeditionPreset.DEEP_45, elapsedSeconds = 2700)
            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))

            assertEquals(400, CompanionEvolution.stateFor(context, 1).bondXp)
            assertEquals(2, ReadingExpeditionStore.completedCount(context))
            assertEquals(70, ReadingExpeditionStore.totalFocusMinutes(context))
        }
        File(book.filePath).delete()
        clearData()
    }

    @Test fun v9DramatisCharactersAndHeroProfileRoundTripIdempotently() {
        val (db, book) = sample()
        db.upsertCharacter(
            bookId = book.id,
            name = "Stanisław Wokulski",
            category = "character",
            description = "Kupiec warszawski zakochany w Izabeli",
            emblemColor = 3,
            firstChapter = 0
        )
        db.upsertCharacter(
            bookId = book.id,
            name = "Sklep na Krakowskim Przedmieściu",
            category = "location",
            description = "Główny punkt akcji powieści",
            emblemColor = 1,
            firstChapter = 2
        )
        HeroProfilePrefs.setNickname(context, "Kronikarz Prus")

        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        db.close()

        ZipInputStream(ByteArrayInputStream(backup.toByteArray())).use { zip ->
            val entry = zip.nextEntry
            assertNotNull(entry)
            val manifest = JSONObject(String(zip.readBytes(), Charsets.UTF_8))
            assertEquals(10, manifest.getInt("version"))
            assertTrue(manifest.getJSONObject("tables").has("book_characters"))
            assertTrue(manifest.getJSONObject("preferences").has("hero_profile"))
        }

        clearData()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            val result = manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(1, result.booksAdded)

            val restoredBook = restored.allBooks().single()
            val characters = restored.charactersForBook(restoredBook.id)
            assertEquals(2, characters.size)
            assertEquals("Stanisław Wokulski", characters[0].name)
            assertEquals("character", characters[0].category)
            assertEquals(3, characters[0].emblemColor)
            assertEquals("Sklep na Krakowskim Przedmieściu", characters[1].name)
            assertEquals("location", characters[1].category)
            assertEquals(2, characters[1].firstChapter)
            assertEquals("Kronikarz Prus", HeroProfilePrefs.nickname(context))

            // Repeat restore must deduplicate characters and preserve non-blank local nickname.
            HeroProfilePrefs.setNickname(context, "Mistrz Lektury")
            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(2, restored.charactersForBook(restoredBook.id).size)
            assertEquals("Mistrz Lektury", HeroProfilePrefs.nickname(context))
        }
        File(book.filePath).delete()
        clearData()
    }

    @Test fun v10FlashcardsRoundTripAndMergePreservesMastery() {
        val (db, book) = sample()
        val idEpopeja = db.saveFlashcard("Epopeja", "Rozbudowany utwór epicki pisany wierszem", "Pan Tadeusz")
        val idSonet = db.saveFlashcard("Sonet", "Utwór poetycki złożony z 14 wersów", "Sonety krymskie")
        assertTrue(idEpopeja > 0L && idSonet > 0L)
        assertTrue(db.reviewFlashcardGraded(idEpopeja, FlashcardReviewGrade.GOOD, nowMillis = 1_000_000L))
        assertTrue(db.reviewFlashcardGraded(idEpopeja, FlashcardReviewGrade.EASY, nowMillis = 2_000_000L))
        assertTrue(db.reviewFlashcardGraded(idSonet, FlashcardReviewGrade.GOOD, nowMillis = 3_000_000L))

        val exportedEpopeja = db.allFlashcardsSnapshot().first { it.term.equals("Epopeja", ignoreCase = true) }
        val exportedSonet = db.allFlashcardsSnapshot().first { it.term.equals("Sonet", ignoreCase = true) }
        assertEquals(3, exportedEpopeja.mastery)
        assertEquals(1, exportedSonet.mastery)

        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        db.close()

        ZipInputStream(ByteArrayInputStream(backup.toByteArray())).use { zip ->
            val entry = zip.nextEntry
            assertNotNull(entry)
            val manifest = JSONObject(String(zip.readBytes(), Charsets.UTF_8))
            assertEquals(10, manifest.getInt("version"))
            assertTrue(manifest.getJSONObject("tables").has("vocab_flashcards"))
            assertEquals(2, manifest.getJSONObject("tables").getJSONArray("vocab_flashcards").length())
        }

        clearData()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            val result = manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(1, result.booksAdded)

            val restoredCards = restored.allFlashcardsSnapshot()
            assertEquals(2, restoredCards.size)
            val restoredEpopeja = restoredCards.first { it.term.equals("Epopeja", ignoreCase = true) }
            val restoredSonet = restoredCards.first { it.term.equals("Sonet", ignoreCase = true) }
            assertEquals(exportedEpopeja.definition, restoredEpopeja.definition)
            assertEquals(exportedEpopeja.bookTitle, restoredEpopeja.bookTitle)
            assertEquals(3, restoredEpopeja.mastery)
            assertEquals(exportedEpopeja.nextReviewAt, restoredEpopeja.nextReviewAt)
            assertEquals(1, restoredSonet.mastery)

            // Repeat restore stays idempotent without duplicating cards.
            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(2, restored.flashcardCount())

            // Case-insensitive merge:
            // 1) Local "epopeja" downgraded to mastery=0 and earlier nextReviewAt -> backup upgrades to mastery=3 & higher nextReviewAt.
            assertTrue(restored.reviewFlashcardGraded(restoredEpopeja.id, FlashcardReviewGrade.AGAIN, nowMillis = 500L))
            // 2) Local "SONET" upgraded to mastery=5 and higher nextReviewAt + custom definition -> backup preserves local higher state.
            val sonetIdAfterUpgrade = restored.saveFlashcard("SONET", "Lokalna rozszerzona definicja sonetu", "Sonety krymskie")
            assertEquals(restoredSonet.id, sonetIdAfterUpgrade)
            restored.writableDatabase.execSQL(
                "UPDATE vocab_flashcards SET mastery = 5, next_review_at = 9999999999999 WHERE id = ?",
                arrayOf(restoredSonet.id.toString())
            )

            manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            val mergedCards = restored.allFlashcardsSnapshot()
            assertEquals(2, mergedCards.size)

            val mergedEpopeja = mergedCards.first { it.term.equals("epopeja", ignoreCase = true) }
            assertEquals(3, mergedEpopeja.mastery)
            assertEquals(exportedEpopeja.nextReviewAt, mergedEpopeja.nextReviewAt)

            val mergedSonet = mergedCards.first { it.term.equals("sonet", ignoreCase = true) }
            assertEquals(5, mergedSonet.mastery)
            assertEquals(9999999999999L, mergedSonet.nextReviewAt)
            assertEquals("Lokalna rozszerzona definicja sonetu", mergedSonet.definition)
        }
        File(book.filePath).delete()
        clearData()
    }
}
