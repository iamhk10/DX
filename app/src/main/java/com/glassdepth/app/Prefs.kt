package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Color
import android.widget.SeekBar

/** Look of one glass widget. All values are plain ints so they are easy to store. */
data class GlassStyle(
    val blur: Int = 60,     // 0..100
    val tint: Int = 18,     // 0..60 (% frost)
    val corner: Int = 26,   // dp
    val posX: Int = 50,     // 0..100
    val posY: Int = 30      // 0..100
)

enum class DepthClockStyle(val label: String) {
    TALL_CONDENSED("Tall Fade"),
    STACKED_SPLIT("Stacked Split"),
    BOLD_POSTER("Bold Poster"),
    RETRO_OUTLINE("Outline"),
    GLASS_CARD("Glass Card");

    companion object {
        fun fromIndex(idx: Int): DepthClockStyle =
            entries.getOrElse(idx) { TALL_CONDENSED }
    }
}

enum class DepthDateFormat(val label: String, val pattern: String) {
    CLEAN_DMY("31 Jan 2026", "dd MMM yyyy"),
    SLASH_DMY("31/01/2026", "dd/MM/yyyy"),
    FULL_UPPER("FRIDAY, JAN 31", "EEEE, MMM dd"),
    HIDDEN("Hidden", "");

    companion object {
        fun fromIndex(idx: Int): DepthDateFormat =
            entries.getOrElse(idx) { CLEAN_DMY }
    }
}

object Prefs {
    private const val FILE = "glassdepth_v2"

    val ACCENT_PALETTE = intArrayOf(
        Color.parseColor("#7C5CFF"), // Purple
        Color.parseColor("#FACC15"), // Yellow
        Color.parseColor("#38BDF8"), // Cyan
        Color.parseColor("#EC4899"), // Pink
        Color.parseColor("#22C55E"), // Green
        Color.parseColor("#F97316"), // Orange
        Color.parseColor("#FFFFFF")  // Pure White
    )

    val DEPTH_CLOCK_COLORS = intArrayOf(
        Color.parseColor("#FFFFFF"), // White
        Color.parseColor("#FFE4E6"), // Soft Crimson White
        Color.parseColor("#FACC15"), // Gold
        Color.parseColor("#A78BFA"), // Neon Purple
        Color.parseColor("#38BDF8"), // Sky Cyan
        Color.parseColor("#A3E635"), // Lime
        Color.parseColor("#111115")  // Stealth Black
    )

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ---- global widget & theme settings ----

    fun realtimeUpdates(c: Context): Boolean = sp(c).getBoolean("g_realtime", true)
    fun setRealtimeUpdates(c: Context, v: Boolean) = sp(c).edit().putBoolean("g_realtime", v).apply()

    fun transparentColor(c: Context): Boolean = sp(c).getBoolean("g_transparent", false)
    fun setTransparentColor(c: Context, v: Boolean) = sp(c).edit().putBoolean("g_transparent", v).apply()

    fun accentColor(c: Context): Int = sp(c).getInt("g_accent", ACCENT_PALETTE[0])
    fun setAccentColor(c: Context, color: Int) = sp(c).edit().putInt("g_accent", color).apply()

    fun globalBlur(c: Context): Int = sp(c).getInt("g_blur", 60)
    fun setGlobalBlur(c: Context, v: Int) = sp(c).edit().putInt("g_blur", v).apply()

    fun globalFrost(c: Context): Int = sp(c).getInt("g_frost", 18)
    fun setGlobalFrost(c: Context, v: Int) = sp(c).edit().putInt("g_frost", v).apply()

    fun globalCorner(c: Context): Int = sp(c).getInt("g_corner", 26)
    fun setGlobalCorner(c: Context, v: Int) = sp(c).edit().putInt("g_corner", v).apply()

    fun resetGlobalSettings(c: Context) {
        sp(c).edit()
            .putBoolean("g_realtime", true)
            .putBoolean("g_transparent", false)
            .putInt("g_accent", ACCENT_PALETTE[0])
            .putInt("g_blur", 60)
            .putInt("g_frost", 18)
            .putInt("g_corner", 26)
            .apply()
    }

    // ---- per-widget settings ----

    private fun defaultPosY(c: Context, id: Int): Int {
        val name = AppWidgetManager.getInstance(c).getAppWidgetInfo(id)?.provider?.className ?: ""
        return when {
            name.endsWith("ClockWidget") -> 22
            name.endsWith("DateWidget") -> 38
            name.endsWith("BatteryWidget") -> 52
            else -> 36
        }
    }

    fun widgetStyle(c: Context, id: Int): GlassStyle {
        val p = sp(c)
        return GlassStyle(
            blur = p.getInt("w${id}_blur", globalBlur(c)),
            tint = p.getInt("w${id}_tint", globalFrost(c)),
            corner = p.getInt("w${id}_corner", globalCorner(c)),
            posX = p.getInt("w${id}_x", 50),
            posY = p.getInt("w${id}_y", defaultPosY(c, id))
        )
    }

    fun saveWidgetStyle(c: Context, id: Int, s: GlassStyle) {
        sp(c).edit()
            .putInt("w${id}_blur", s.blur)
            .putInt("w${id}_tint", s.tint)
            .putInt("w${id}_corner", s.corner)
            .putInt("w${id}_x", s.posX)
            .putInt("w${id}_y", s.posY)
            .apply()
    }

    fun clearWidget(c: Context, id: Int) {
        sp(c).edit()
            .remove("w${id}_blur")
            .remove("w${id}_tint")
            .remove("w${id}_corner")
            .remove("w${id}_x")
            .remove("w${id}_y")
            .apply()
    }

    // ---- quote & note widget content ----

    fun quoteIndex(c: Context): Int = sp(c).getInt("w_quote_idx", 0)
    fun setQuoteIndex(c: Context, idx: Int) = sp(c).edit().putInt("w_quote_idx", idx).apply()

    fun noteText(c: Context): String =
        sp(c).getString("w_note_text", null) ?: c.getString(R.string.default_note_text)

    fun setNoteText(c: Context, text: String) =
        sp(c).edit().putString("w_note_text", text).apply()

    // ---- depth live wallpaper settings ----

    fun clockOn(c: Context): Boolean = sp(c).getBoolean("wp_clock_on", true)
    fun setClockOn(c: Context, v: Boolean) = sp(c).edit().putBoolean("wp_clock_on", v).apply()

    fun depthEnabled(c: Context): Boolean = sp(c).getBoolean("wp_depth_on", true)
    fun setDepthEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean("wp_depth_on", v).apply()

    fun clockStyle(c: Context): DepthClockStyle =
        DepthClockStyle.fromIndex(sp(c).getInt("wp_clock_style", 0))

    fun setClockStyle(c: Context, style: DepthClockStyle) =
        sp(c).edit().putInt("wp_clock_style", style.ordinal).apply()

    fun clockColor(c: Context): Int = sp(c).getInt("wp_clock_color", DEPTH_CLOCK_COLORS[0])
    fun setClockColor(c: Context, color: Int) = sp(c).edit().putInt("wp_clock_color", color).apply()

    fun dateFormat(c: Context): DepthDateFormat =
        DepthDateFormat.fromIndex(sp(c).getInt("wp_date_fmt", 0))

    fun setDateFormat(c: Context, fmt: DepthDateFormat) =
        sp(c).edit().putInt("wp_date_fmt", fmt.ordinal).apply()

    fun clockY(c: Context): Int = sp(c).getInt("wp_clock_y", 38)
    fun setClockY(c: Context, v: Int) = sp(c).edit().putInt("wp_clock_y", v).apply()

    fun clockScale(c: Context): Int = sp(c).getInt("wp_clock_scale", 62)
    fun setClockScale(c: Context, v: Int) = sp(c).edit().putInt("wp_clock_scale", v).apply()

    fun parallax(c: Context): Int = sp(c).getInt("wp_parallax", 65)
    fun setParallax(c: Context, v: Int) = sp(c).edit().putInt("wp_parallax", v).apply()
}

/** Small helper so seek bar code stays readable. */
fun SeekBar.onProgress(block: (Int) -> Unit) {
    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            block(progress)
        }

        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    })
}
