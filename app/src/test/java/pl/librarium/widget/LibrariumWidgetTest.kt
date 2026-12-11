package pl.librarium.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.graphics.get
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.librarium.AppUiSkin
import pl.librarium.CompanionEvolution
import pl.librarium.MainActivity
import pl.librarium.R
import pl.librarium.ReadingGame
import pl.librarium.ReadingRewards
import pl.librarium.UiSkinStore
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook
import pl.librarium.data.ReadingStatus

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LibrariumWidgetTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        listOf("reading_rewards", "reading_goals", "settings", "companion_evolution").forEach { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit(commit = true) { clear() }
        }
        context.deleteDatabase("librarium.db")
    }

    @Test
    fun loadSnapshotReturnsEmptyPlaceholderWhenDatabaseHasNoBooks() {
        val snapshot = PixelWidgetRenderer.loadSnapshot(context)

        assertNull(snapshot.bookId)
        assertEquals("Wybierz pierwszy tom", snapshot.bookTitle)
        assertEquals(0, snapshot.progressPercent)
        assertEquals(1, snapshot.pet.unlockLevel)
        assertEquals("Kot Koko", snapshot.pet.name)
        assertEquals(1, snapshot.evolutionStage)
        assertEquals(30, snapshot.dailyGoalMinutes)
        assertEquals(0, snapshot.todayMinutes)
        assertEquals(0, snapshot.streakDays)
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, snapshot.skin)
    }

    @Test
    fun loadSnapshotReadsActiveBookProgressStreakPetStageAndSkin() {
        val db = LibraryDb(context)
        try {
            db.insert(
                LocalBook(
                    id = "book-1",
                    title = "Kroniki Skryby",
                    author = "Jan Kowalski",
                    filePath = "/tmp/kroniki.epub",
                    format = "epub",
                    chapter = 3,
                    lastReadAt = 10_000L
                )
            )
            db.insert(
                LocalBook(
                    id = "book-2",
                    title = "Starszy Tom",
                    author = "Anna Nowak",
                    filePath = "/tmp/starszy.pdf",
                    format = "pdf",
                    pdfPage = 19,
                    lastReadAt = 5_000L
                )
            )
            db.setReadingStatus("book-1", ReadingStatus.READING)
            db.logReadingSession("book-1", 1200)
        } finally {
            db.close()
        }

        UiSkinStore.save(context, AppUiSkin.COZY_PIXEL_WOOD)
        context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE).edit(commit = true) {
            putInt("daily_minutes", 45)
        }
        CompanionEvolution.awardBondXp(context, 1, 150)
        assertTrue(ReadingGame.selectAccessory(context, "cozy_scarf"))

        val snapshot = PixelWidgetRenderer.loadSnapshot(context)

        assertEquals("book-1", snapshot.bookId)
        assertEquals("Kroniki Skryby", snapshot.bookTitle)
        assertEquals(25, snapshot.progressPercent)
        assertEquals(20, snapshot.todayMinutes)
        assertEquals(45, snapshot.dailyGoalMinutes)
        assertEquals(1, snapshot.streakDays)
        assertEquals(2, snapshot.evolutionStage)
        assertEquals("cozy_scarf", snapshot.accessoryId)
        assertEquals(AppUiSkin.COZY_PIXEL_WOOD, snapshot.skin)
    }

    @Test
    fun renderCompanionBitmapAndProgressBarBitmapProduceExpectedNonEmptyDimensions() {
        val pet = ReadingRewards.petForLevel(3)

        for (skin in AppUiSkin.entries) {
            val companionBitmap = PixelWidgetRenderer.renderCompanionBitmap(
                pet = pet,
                evolutionStage = 3,
                accessoryId = "wizard_hat",
                skin = skin,
                sizePx = 192
            )
            try {
                assertEquals(192, companionBitmap.width)
                assertEquals(192, companionBitmap.height)
                assertTrue((companionBitmap[0, 0] ushr 24) == 0xFF)
                val distinctColors = mutableSetOf<Int>()
                for (y in 24 until 168 step 8) {
                    for (x in 24 until 168 step 8) {
                        distinctColors += companionBitmap[x, y]
                    }
                }
                assertTrue(
                    "Companion portrait for $skin must have multiple colors",
                    distinctColors.size > 4
                )
            } finally {
                companionBitmap.recycle()
            }

            val emptyBar = PixelWidgetRenderer.renderProgressBarBitmap(0f, skin, 360, 24)
            val fullBar = PixelWidgetRenderer.renderProgressBarBitmap(1f, skin, 360, 24)
            try {
                assertEquals(360, emptyBar.width)
                assertEquals(24, emptyBar.height)
                assertEquals(360, fullBar.width)
                assertEquals(24, fullBar.height)
                assertNotEquals(emptyBar[20, 12], fullBar[20, 12])
                assertNotEquals(emptyBar[165, 12], fullBar[165, 12])
            } finally {
                emptyBar.recycle()
                fullBar.recycle()
            }
        }
    }

    @Test
    fun buildLargeAndCompactRemoteViewsApplyCleanlyAndAttachPendingIntent() {
        val snapshot = WidgetSnapshot(
            pet = ReadingRewards.petForLevel(2),
            evolutionStage = 2,
            accessoryId = "cozy_scarf",
            bookId = "book-42",
            bookTitle = "Wyprawa po Runy",
            progressPercent = 65,
            streakDays = 7,
            todayMinutes = 25,
            dailyGoalMinutes = 30,
            skin = AppUiSkin.CLASSIC_EDITORIAL
        )

        val largeViews = LibrariumWidgets.buildLargeRemoteViews(context, snapshot)
        val largeView = largeViews.apply(context, FrameLayout(context))

        assertEquals(
            snapshot.pet.name,
            largeView.findViewById<TextView>(R.id.widget_companion_name).text.toString()
        )
        assertEquals(
            "[II]",
            largeView.findViewById<TextView>(R.id.widget_evolution_badge).text.toString()
        )
        assertEquals(
            "Wyprawa po Runy",
            largeView.findViewById<TextView>(R.id.widget_book_title).text.toString()
        )
        assertEquals(
            "65%",
            largeView.findViewById<TextView>(R.id.widget_progress_percent).text.toString()
        )
        assertEquals(
            "🔥 7 dni",
            largeView.findViewById<TextView>(R.id.widget_streak_text).text.toString()
        )
        assertEquals(
            "25/30 min",
            largeView.findViewById<TextView>(R.id.widget_daily_goal_text).text.toString()
        )
        assertNotNull(largeView.findViewById<ImageView>(R.id.widget_companion_image).drawable)
        assertNotNull(largeView.findViewById<ImageView>(R.id.widget_progress_bar).drawable)
        assertTrue(largeView.findViewById<View>(R.id.widget_root).hasOnClickListeners())

        val compactViews = LibrariumWidgets.buildCompactRemoteViews(context, snapshot)
        val compactView = compactViews.apply(context, FrameLayout(context))

        assertEquals(
            snapshot.pet.name,
            compactView.findViewById<TextView>(R.id.widget_companion_name).text.toString()
        )
        assertEquals(
            "🔥 7 dni",
            compactView.findViewById<TextView>(R.id.widget_streak_text).text.toString()
        )
        assertEquals(
            "25/30 min",
            compactView.findViewById<TextView>(R.id.widget_daily_goal_text).text.toString()
        )
        assertNotNull(compactView.findViewById<ImageView>(R.id.widget_companion_image).drawable)
        assertTrue(compactView.findViewById<View>(R.id.widget_root).hasOnClickListeners())

        val bookPi = LibrariumWidgets.buildLaunchPendingIntent(context, "book-42", 4201)
        val shadowBookPi = Shadows.shadowOf(bookPi)
        assertTrue(shadowBookPi.isActivity)
        assertEquals(MainActivity::class.java.name, shadowBookPi.savedIntent.component?.className)
        assertEquals("book-42", shadowBookPi.savedIntent.getStringExtra(EXTRA_WIDGET_BOOK_ID))
        assertTrue((shadowBookPi.flags and PendingIntent.FLAG_IMMUTABLE) != 0)
        assertTrue((shadowBookPi.flags and PendingIntent.FLAG_UPDATE_CURRENT) != 0)

        val emptyPi = LibrariumWidgets.buildLaunchPendingIntent(context, null, 4202)
        val shadowEmptyPi = Shadows.shadowOf(emptyPi)
        assertTrue(shadowEmptyPi.isActivity)
        assertFalse(shadowEmptyPi.savedIntent.hasExtra(EXTRA_WIDGET_BOOK_ID))

        val manager = AppWidgetManager.getInstance(context)
        LibrariumLargeWidgetProvider().onUpdate(context, manager, intArrayOf(1))
        LibrariumCompactWidgetProvider().onUpdate(context, manager, intArrayOf(2))
        LibrariumWidgets.refreshAll(context)
    }
}
