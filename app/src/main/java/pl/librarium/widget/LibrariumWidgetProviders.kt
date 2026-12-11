package pl.librarium.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import pl.librarium.EvolutionStage
import pl.librarium.MainActivity
import pl.librarium.R

internal const val EXTRA_WIDGET_BOOK_ID = "pl.librarium.extra.WIDGET_BOOK_ID"

/** 4x2 home-screen widget ("Towarzysz i Tom") showing the companion portrait, active book progress, and daily streak. */
class LibrariumLargeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = PixelWidgetRenderer.loadSnapshot(context)
        val views = LibrariumWidgets.buildLargeRemoteViews(context, snapshot)
        for (appWidgetId in appWidgetIds) {
            runCatching {
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}

/** 2x2 home-screen widget ("Zwierzak + Seria Dni") showing the companion portrait, reading streak, and daily goal. */
class LibrariumCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = PixelWidgetRenderer.loadSnapshot(context)
        val views = LibrariumWidgets.buildCompactRemoteViews(context, snapshot)
        for (appWidgetId in appWidgetIds) {
            runCatching {
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}

/** Coordinates RemoteViews construction, live widget refreshes, and Android O+ pin requests. */
object LibrariumWidgets {

    private const val REQUEST_CODE_LARGE = 4201
    private const val REQUEST_CODE_COMPACT = 4202

    internal fun buildLargeRemoteViews(
        context: Context,
        snapshot: WidgetSnapshot = PixelWidgetRenderer.loadSnapshot(context)
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_librarium_large)
        val companionBitmap = PixelWidgetRenderer.renderCompanionBitmap(
            pet = snapshot.pet,
            evolutionStage = snapshot.evolutionStage,
            accessoryId = snapshot.accessoryId,
            skin = snapshot.skin,
            sizePx = 192
        )
        val progressBitmap = PixelWidgetRenderer.renderProgressBarBitmap(
            fraction = (snapshot.progressPercent / 100f).coerceIn(0f, 1f),
            skin = snapshot.skin,
            widthPx = 360,
            heightPx = 24
        )
        val stage = EvolutionStage.fromStage(snapshot.evolutionStage)

        views.setImageViewBitmap(R.id.widget_companion_image, companionBitmap)
        views.setImageViewBitmap(R.id.widget_progress_bar, progressBitmap)
        views.setTextViewText(R.id.widget_companion_name, snapshot.pet.name)
        views.setTextViewText(R.id.widget_evolution_badge, "[${stage.numeral}]")
        views.setTextViewText(R.id.widget_book_title, snapshot.bookTitle)
        views.setTextViewText(R.id.widget_progress_percent, "${snapshot.progressPercent}%")
        views.setTextViewText(R.id.widget_streak_text, "🔥 ${snapshot.streakDays} dni")
        views.setTextViewText(
            R.id.widget_daily_goal_text,
            "${snapshot.todayMinutes}/${snapshot.dailyGoalMinutes} min"
        )
        views.setContentDescription(
            R.id.widget_companion_image,
            "${snapshot.pet.name}, stadium ${stage.numeral}"
        )

        val pendingIntent = buildLaunchPendingIntent(
            context = context,
            bookId = snapshot.bookId,
            requestCode = REQUEST_CODE_LARGE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
        return views
    }

    internal fun buildCompactRemoteViews(
        context: Context,
        snapshot: WidgetSnapshot = PixelWidgetRenderer.loadSnapshot(context)
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_librarium_compact)
        val companionBitmap = PixelWidgetRenderer.renderCompanionBitmap(
            pet = snapshot.pet,
            evolutionStage = snapshot.evolutionStage,
            accessoryId = snapshot.accessoryId,
            skin = snapshot.skin,
            sizePx = 192
        )
        val stage = EvolutionStage.fromStage(snapshot.evolutionStage)

        views.setImageViewBitmap(R.id.widget_companion_image, companionBitmap)
        views.setTextViewText(R.id.widget_companion_name, snapshot.pet.name)
        views.setTextViewText(R.id.widget_streak_text, "🔥 ${snapshot.streakDays} dni")
        views.setTextViewText(
            R.id.widget_daily_goal_text,
            "${snapshot.todayMinutes}/${snapshot.dailyGoalMinutes} min"
        )
        views.setContentDescription(
            R.id.widget_companion_image,
            "${snapshot.pet.name}, stadium ${stage.numeral}"
        )

        val pendingIntent = buildLaunchPendingIntent(
            context = context,
            bookId = snapshot.bookId,
            requestCode = REQUEST_CODE_COMPACT
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
        return views
    }

    fun refreshAll(context: Context) {
        runCatching {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val largeIds = manager.getAppWidgetIds(
                ComponentName(context, LibrariumLargeWidgetProvider::class.java)
            )
            val compactIds = manager.getAppWidgetIds(
                ComponentName(context, LibrariumCompactWidgetProvider::class.java)
            )
            if (largeIds.isEmpty() && compactIds.isEmpty()) return

            val snapshot = PixelWidgetRenderer.loadSnapshot(context)
            if (largeIds.isNotEmpty()) {
                val largeViews = buildLargeRemoteViews(context, snapshot)
                for (id in largeIds) {
                    runCatching { manager.updateAppWidget(id, largeViews) }
                }
            }
            if (compactIds.isNotEmpty()) {
                val compactViews = buildCompactRemoteViews(context, snapshot)
                for (id in compactIds) {
                    runCatching { manager.updateAppWidget(id, compactViews) }
                }
            }
        }
    }

    fun requestPinWidget(context: Context, compact: Boolean): Boolean {
        return runCatching {
            val manager = AppWidgetManager.getInstance(context) ?: return false
            if (!manager.isRequestPinAppWidgetSupported) return false
            val providerClass = if (compact) {
                LibrariumCompactWidgetProvider::class.java
            } else {
                LibrariumLargeWidgetProvider::class.java
            }
            val provider = ComponentName(context, providerClass)
            val previewViews = if (compact) {
                buildCompactRemoteViews(context)
            } else {
                buildLargeRemoteViews(context)
            }
            val extras = Bundle().apply {
                putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews)
            }
            manager.requestPinAppWidget(provider, extras, null)
        }.getOrDefault(false)
    }

    internal fun buildLaunchIntent(context: Context, bookId: String?): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!bookId.isNullOrBlank()) {
                putExtra(EXTRA_WIDGET_BOOK_ID, bookId)
            }
        }
    }

    internal fun buildLaunchPendingIntent(
        context: Context,
        bookId: String?,
        requestCode: Int
    ): PendingIntent {
        val intent = buildLaunchIntent(context, bookId)
        val effectiveCode = if (bookId.isNullOrBlank()) requestCode + 1000 else requestCode
        return PendingIntent.getActivity(
            context,
            effectiveCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
