package com.glassdepth.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.RemoteViews

/**
 * Base for all standalone Glass Widgets (no KWGT or external app required).
 */
abstract class GlassWidgetProvider : AppWidgetProvider() {

    abstract fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) update(context, appWidgetManager, id)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        update(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) Prefs.clearWidget(context, id)
    }

    protected fun update(context: Context, mgr: AppWidgetManager, id: Int) {
        val size = GlassRenderer.sizeFor(context, id)
        val style = Prefs.widgetStyle(context, id)
        mgr.updateAppWidget(id, buildViews(context, id, size, style))
    }

    protected fun open(ctx: Context, intent: Intent, reqCode: Int = 0): PendingIntent =
        PendingIntent.getActivity(
            ctx, reqCode,
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}

/** Digital Clock: Wide bold glass clock (4x2) or Stacked two-tone split clock (2x2). */
class ClockWidget : GlassWidgetProvider() {
    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews {
        val large = size.wDp >= 180
        val card = GlassRenderer.glassCard(ctx, size, style)
        val rv = RemoteViews(
            ctx.packageName,
            if (large) R.layout.widget_clock_large else R.layout.widget_clock_small
        )
        rv.setImageViewBitmap(R.id.glass_bg, card)
        if (!large) {
            rv.setTextColor(R.id.time_hour, Prefs.accentColor(ctx))
        }
        rv.setOnClickPendingIntent(R.id.root, open(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS), 101))
        return rv
    }
}

/** Dark Glass Analog Clock with crisp dial ticks & native ticking hands. */
class AnalogClockWidget : GlassWidgetProvider() {
    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews {
        val card = GlassRenderer.analogDialCard(ctx, size, style)
        val rv = RemoteViews(ctx.packageName, R.layout.widget_analog_clock)
        rv.setImageViewBitmap(R.id.glass_bg, card)
        rv.setOnClickPendingIntent(R.id.root, open(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS), 102))
        return rv
    }
}

/** Glass Date & Day calendar tile. */
class DateWidget : GlassWidgetProvider() {
    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews {
        val card = GlassRenderer.glassCard(ctx, size, style)
        val rv = RemoteViews(ctx.packageName, R.layout.widget_date)
        rv.setImageViewBitmap(R.id.glass_bg, card)
        rv.setOnClickPendingIntent(
            R.id.root,
            open(ctx, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR), 103)
        )
        return rv
    }
}

/** Segmented Capsule Battery widget ("Standard Level" + 5 pills + live %). */
class BatteryWidget : GlassWidgetProvider() {

    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews {
        val sticky = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else 75
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val card = GlassRenderer.batteryCard(ctx, size, style, pct, charging)
        val rv = RemoteViews(ctx.packageName, R.layout.widget_battery)
        rv.setImageViewBitmap(R.id.glass_bg, card)
        rv.setOnClickPendingIntent(R.id.root, open(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY), 104))
        return rv
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY -> {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, BatteryWidget::class.java))
                for (id in ids) update(context, mgr, id)
            }
        }
    }
}

/** Dark Glass Search & Lens quick-launch pill. */
class SearchWidget : GlassWidgetProvider() {
    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews {
        val card = GlassRenderer.searchPillCard(ctx, size, style)
        val rv = RemoteViews(ctx.packageName, R.layout.widget_search)
        rv.setImageViewBitmap(R.id.glass_bg, card)
        val webSearch = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
        val lensCamera = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        rv.setOnClickPendingIntent(R.id.search_hit, open(ctx, webSearch, 105))
        rv.setOnClickPendingIntent(R.id.lens_hit, open(ctx, lensCamera, 106))
        return rv
    }
}

/** Custom Apps Glass Dock with 5 vibrant circular quick-launch buttons. */
class AppDockWidget : GlassWidgetProvider() {
    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews {
        val card = GlassRenderer.appDockCard(ctx, size, style)
        val rv = RemoteViews(ctx.packageName, R.layout.widget_app_dock)
        rv.setImageViewBitmap(R.id.glass_bg, card)

        rv.setOnClickPendingIntent(R.id.dock_slot_1, open(ctx, Intent(Intent.ACTION_DIAL), 201))
        rv.setOnClickPendingIntent(
            R.id.dock_slot_2,
            open(ctx, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING), 202)
        )
        rv.setOnClickPendingIntent(
            R.id.dock_slot_3,
            open(ctx, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER), 203)
        )
        rv.setOnClickPendingIntent(
            R.id.dock_slot_4,
            open(ctx, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), 204)
        )
        rv.setOnClickPendingIntent(R.id.dock_slot_5, open(ctx, Intent(Settings.ACTION_SETTINGS), 205))
        return rv
    }
}

/** Bold Motivational Quote widget — tap on home screen to cycle quotes. */
class QuoteWidget : GlassWidgetProvider() {
    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews {
        val card = GlassRenderer.quoteCard(ctx, size, style, Prefs.quoteIndex(ctx))
        val rv = RemoteViews(ctx.packageName, R.layout.widget_quote)
        rv.setImageViewBitmap(R.id.glass_bg, card)

        val nextIntent = Intent(ctx, QuoteWidget::class.java).apply { action = ACTION_NEXT_QUOTE }
        val pi = PendingIntent.getBroadcast(
            ctx, 301, nextIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        rv.setOnClickPendingIntent(R.id.root, pi)
        return rv
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_NEXT_QUOTE) {
            Prefs.setQuoteIndex(context, Prefs.quoteIndex(context) + 1)
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, QuoteWidget::class.java))
            for (id in ids) update(context, mgr, id)
        }
    }

    companion object {
        const val ACTION_NEXT_QUOTE = "com.glassdepth.app.ACTION_NEXT_QUOTE"
    }
}

/** Lined Dark Glass Quick Note widget — tap to open GlassDepth and edit notes. */
class NoteWidget : GlassWidgetProvider() {
    override fun buildViews(ctx: Context, id: Int, size: WidgetSize, style: GlassStyle): RemoteViews {
        val card = GlassRenderer.noteCard(ctx, size, style, Prefs.noteText(ctx))
        val rv = RemoteViews(ctx.packageName, R.layout.widget_note)
        rv.setImageViewBitmap(R.id.glass_bg, card)

        val openApp = Intent(ctx, MainActivity::class.java).apply {
            putExtra("open_note_editor", true)
        }
        rv.setOnClickPendingIntent(R.id.root, open(ctx, openApp, 302))
        return rv
    }
}

/** Refreshes every active GlassDepth widget whenever settings, notes, or wallpapers change. */
object WidgetUpdater {
    private val providers = listOf(
        ClockWidget::class.java,
        AnalogClockWidget::class.java,
        DateWidget::class.java,
        BatteryWidget::class.java,
        SearchWidget::class.java,
        AppDockWidget::class.java,
        QuoteWidget::class.java,
        NoteWidget::class.java
    )

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        for (cls in providers) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isEmpty()) continue
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setClass(ctx, cls)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            ctx.sendBroadcast(intent)
        }
    }
}
