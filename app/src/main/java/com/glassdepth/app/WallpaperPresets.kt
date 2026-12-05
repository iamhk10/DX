package com.glassdepth.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class WallpaperCategory(val label: String) {
    DEPTH("Depth"),
    ABSTRACT("Abstract"),
    STOCK("Stock"),
    GLASS("Glass")
}

data class WallpaperPreset(
    val id: String,
    val title: String,
    val category: WallpaperCategory,
    val defaultClockStyle: DepthClockStyle,
    val defaultClockColor: Int,
    val defaultClockY: Int,
    val hasDepthSubject: Boolean
)

/**
 * Generates rich on-device wallpapers across Depth, Abstract, Stock, and Glass categories
 * inspired by the GlassDepth & DepthX design language.
 * Depth presets also generate a clean foreground cutout bitmap so the clock genuinely
 * sits behind the subject immediately, even before picking a custom gallery photo.
 */
object WallpaperPresets {

    val ALL: List<WallpaperPreset> = listOf(
        WallpaperPreset(
            id = "depth_crimson_gt",
            title = "Crimson GT",
            category = WallpaperCategory.DEPTH,
            defaultClockStyle = DepthClockStyle.TALL_CONDENSED,
            defaultClockColor = Color.parseColor("#FFE4E6"),
            defaultClockY = 40,
            hasDepthSubject = true
        ),
        WallpaperPreset(
            id = "depth_aurora_wolf",
            title = "Aurora Pines",
            category = WallpaperCategory.DEPTH,
            defaultClockStyle = DepthClockStyle.TALL_CONDENSED,
            defaultClockColor = Color.parseColor("#D9F99D"),
            defaultClockY = 34,
            hasDepthSubject = true
        ),
        WallpaperPreset(
            id = "depth_sunset_drift",
            title = "Sunset Horizon",
            category = WallpaperCategory.DEPTH,
            defaultClockStyle = DepthClockStyle.STACKED_SPLIT,
            defaultClockColor = Color.parseColor("#FFFFFF"),
            defaultClockY = 38,
            hasDepthSubject = true
        ),
        WallpaperPreset(
            id = "depth_solar_rider",
            title = "Solar Peak",
            category = WallpaperCategory.DEPTH,
            defaultClockStyle = DepthClockStyle.TALL_CONDENSED,
            defaultClockColor = Color.parseColor("#111115"),
            defaultClockY = 34,
            hasDepthSubject = true
        ),
        WallpaperPreset(
            id = "depth_stealth_jet",
            title = "Storm Altitude",
            category = WallpaperCategory.DEPTH,
            defaultClockStyle = DepthClockStyle.STACKED_SPLIT,
            defaultClockColor = Color.parseColor("#FFFFFF"),
            defaultClockY = 42,
            hasDepthSubject = true
        ),
        WallpaperPreset(
            id = "depth_neon_panther",
            title = "Violet Pulse",
            category = WallpaperCategory.DEPTH,
            defaultClockStyle = DepthClockStyle.BOLD_POSTER,
            defaultClockColor = Color.parseColor("#C084FC"),
            defaultClockY = 32,
            hasDepthSubject = true
        ),
        WallpaperPreset(
            id = "glass_amber_ribs",
            title = "Amber Fluted",
            category = WallpaperCategory.GLASS,
            defaultClockStyle = DepthClockStyle.GLASS_CARD,
            defaultClockColor = Color.WHITE,
            defaultClockY = 34,
            hasDepthSubject = false
        ),
        WallpaperPreset(
            id = "glass_crimson_ribs",
            title = "Crimson Fluted",
            category = WallpaperCategory.GLASS,
            defaultClockStyle = DepthClockStyle.GLASS_CARD,
            defaultClockColor = Color.WHITE,
            defaultClockY = 34,
            hasDepthSubject = false
        ),
        WallpaperPreset(
            id = "abstract_magenta_prism",
            title = "Magenta Prism",
            category = WallpaperCategory.ABSTRACT,
            defaultClockStyle = DepthClockStyle.RETRO_OUTLINE,
            defaultClockColor = Color.WHITE,
            defaultClockY = 34,
            hasDepthSubject = false
        ),
        WallpaperPreset(
            id = "abstract_solar_spectrum",
            title = "Solar Spectrum",
            category = WallpaperCategory.ABSTRACT,
            defaultClockStyle = DepthClockStyle.BOLD_POSTER,
            defaultClockColor = Color.WHITE,
            defaultClockY = 34,
            hasDepthSubject = false
        ),
        WallpaperPreset(
            id = "stock_velvet_violet",
            title = "Obsidian Violet",
            category = WallpaperCategory.STOCK,
            defaultClockStyle = DepthClockStyle.GLASS_CARD,
            defaultClockColor = Color.WHITE,
            defaultClockY = 34,
            hasDepthSubject = false
        ),
        WallpaperPreset(
            id = "stock_arctic_arc",
            title = "Arctic Silk",
            category = WallpaperCategory.STOCK,
            defaultClockStyle = DepthClockStyle.RETRO_OUTLINE,
            defaultClockColor = Color.parseColor("#E0F2FE"),
            defaultClockY = 34,
            hasDepthSubject = false
        )
    )

    fun byId(id: String): WallpaperPreset? = ALL.find { it.id == id }

    fun byCategory(cat: WallpaperCategory): List<WallpaperPreset> =
        ALL.filter { it.category == cat }

    /** Renders both background and optional foreground cutout for a preset. */
    fun renderPreset(preset: WallpaperPreset, w: Int, h: Int): Pair<Bitmap, Bitmap?> {
        val bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bg)
        var fg: Bitmap? = null

        when (preset.id) {
            "depth_crimson_gt" -> {
                drawCrimsonBackdrop(c, w, h)
                fg = drawMuscleCarForeground(w, h)
            }
            "depth_aurora_wolf" -> {
                drawAuroraBackdrop(c, w, h)
                fg = drawPineCliffForeground(w, h)
            }
            "depth_sunset_drift" -> {
                drawSunsetOceanBackdrop(c, w, h)
                fg = drawHorizonBoatForeground(w, h)
            }
            "depth_solar_rider" -> {
                drawSolarSunBackdrop(c, w, h)
                fg = drawDesertArchForeground(w, h)
            }
            "depth_stealth_jet" -> {
                drawStormSkyBackdrop(c, w, h)
                fg = drawStealthJetForeground(w, h)
            }
            "depth_neon_panther" -> {
                drawVioletPulseBackdrop(c, w, h)
                fg = drawMonolithMaskForeground(w, h)
            }
            "glass_amber_ribs" -> drawFlutedGlass(c, w, h, "#0D0B09", "#F59E0B", "#EA580C")
            "glass_crimson_ribs" -> drawFlutedGlass(c, w, h, "#0C0708", "#EF4444", "#991B1B")
            "abstract_magenta_prism" -> drawMeshGradient(c, w, h, "#1E1B4B", "#D946EF", "#38BDF8")
            "abstract_solar_spectrum" -> drawMeshGradient(c, w, h, "#16A34A", "#FACC15", "#EC4899")
            "stock_velvet_violet" -> drawStockSilk(c, w, h, "#090710", "#4C1D95", "#7C3AED")
            "stock_arctic_arc" -> drawStockSilk(c, w, h, "#07131E", "#0369A1", "#38BDF8")
            else -> drawCrimsonBackdrop(c, w, h)
        }
        return bg to fg
    }

    /** Renders a small preview thumbnail (including preview clock for Depth presets). */
    fun renderThumbnail(preset: WallpaperPreset, w: Int, h: Int): Bitmap {
        val (bg, fg) = renderPreset(preset, w, h)
        if (!preset.hasDepthSubject) return bg
        val out = bg.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        DepthClockRenderer.drawClock(
            canvas = c,
            w = w.toFloat(),
            h = h.toFloat(),
            style = preset.defaultClockStyle,
            color = preset.defaultClockColor,
            dateFormat = DepthDateFormat.CLEAN_DMY,
            clockYPct = preset.defaultClockY,
            clockScalePct = 66,
            blurredBg = null,
            timeText = "02:30",
            dateText = "31 Jan 2026"
        )
        fg?.let {
            c.drawBitmap(it, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            it.recycle()
        }
        bg.recycle()
        return out
    }

    // ---------- Backdrops ----------

    private fun drawCrimsonBackdrop(c: Canvas, w: Int, h: Int) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, 0f, hf,
            intArrayOf(
                Color.parseColor("#1A0404"),
                Color.parseColor("#7F0A0A"),
                Color.parseColor("#DC2626"),
                Color.parseColor("#450A0A"),
                Color.parseColor("#120202")
            ),
            floatArrayOf(0f, 0.34f, 0.50f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, p)

        // Atmospheric crimson glow behind car
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = RadialGradient(
            wf * 0.5f, hf * 0.48f, wf * 0.8f,
            intArrayOf(Color.argb(180, 255, 68, 56), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, glow)
    }

    private fun drawAuroraBackdrop(c: Canvas, w: Int, h: Int) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, 0f, hf,
            intArrayOf(
                Color.parseColor("#021414"),
                Color.parseColor("#064E3B"),
                Color.parseColor("#10B981"),
                Color.parseColor("#042F2E")
            ),
            floatArrayOf(0f, 0.35f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, p)

        val beam = Paint(Paint.ANTI_ALIAS_FLAG)
        beam.shader = RadialGradient(
            wf * 0.5f, hf * 0.42f, wf * 0.65f,
            intArrayOf(Color.argb(165, 167, 243, 208), Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, beam)
    }

    private fun drawSunsetOceanBackdrop(c: Canvas, w: Int, h: Int) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, 0f, hf,
            intArrayOf(
                Color.parseColor("#0F2942"),
                Color.parseColor("#2563EB"),
                Color.parseColor("#F59E0B"),
                Color.parseColor("#0C4A6E"),
                Color.parseColor("#041526")
            ),
            floatArrayOf(0f, 0.28f, 0.50f, 0.54f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, p)

        // Moon glow below horizon
        val moon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf * 0.58f, hf * 0.72f, wf * 0.14f,
                intArrayOf(Color.parseColor("#E0F2FE"), Color.argb(60, 186, 230, 253), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(wf * 0.58f, hf * 0.72f, wf * 0.14f, moon)
    }

    private fun drawSolarSunBackdrop(c: Canvas, w: Int, h: Int) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, 0f, hf,
            intArrayOf(
                Color.parseColor("#E11D48"),
                Color.parseColor("#F43F5E"),
                Color.parseColor("#F59E0B"),
                Color.parseColor("#7C2D12")
            ),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, p)

        // Giant yellow sun disc
        val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf * 0.5f, hf * 0.52f, wf * 0.42f,
                intArrayOf(Color.parseColor("#FEF08A"), Color.parseColor("#FACC15"), Color.argb(0, 250, 204, 21)),
                floatArrayOf(0f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(wf * 0.5f, hf * 0.52f, wf * 0.42f, sun)
    }

    private fun drawStormSkyBackdrop(c: Canvas, w: Int, h: Int) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, wf, hf,
            intArrayOf(
                Color.parseColor("#1E293B"),
                Color.parseColor("#475569"),
                Color.parseColor("#0F172A")
            ),
            null,
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, p)

        val streak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 226, 232, 240)
            strokeWidth = wf * 0.018f
        }
        c.drawLine(0f, hf * 0.08f, wf * 0.85f, hf * 0.65f, streak)
        c.drawLine(wf * 0.12f, 0f, wf, hf * 0.55f, streak)
    }

    private fun drawVioletPulseBackdrop(c: Canvas, w: Int, h: Int) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, wf, hf,
            intArrayOf(
                Color.parseColor("#07040F"),
                Color.parseColor("#1E0A3C"),
                Color.parseColor("#090412")
            ),
            null,
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, p)

        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf * 0.5f, hf * 0.56f, wf * 0.65f,
                intArrayOf(Color.argb(190, 147, 51, 234), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, wf, hf, glow)
    }

    private fun drawFlutedGlass(c: Canvas, w: Int, h: Int, darkHex: String, midHex: String, hotHex: String) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        bg.shader = LinearGradient(
            0f, 0f, wf, hf,
            intArrayOf(Color.parseColor(darkHex), Color.parseColor(hotHex), Color.parseColor(midHex), Color.parseColor(darkHex)),
            floatArrayOf(0f, 0.35f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, bg)

        // Vertical fluted glass ribs
        val ribCount = 26
        val ribW = wf / ribCount
        val ribPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until ribCount) {
            val left = i * ribW
            ribPaint.shader = LinearGradient(
                left, 0f, left + ribW, 0f,
                intArrayOf(Color.argb(95, 0, 0, 0), Color.argb(42, 255, 255, 255), Color.argb(115, 0, 0, 0)),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(left, 0f, left + ribW, hf, ribPaint)
        }
    }

    private fun drawMeshGradient(c: Canvas, w: Int, h: Int, c1: String, c2: String, c3: String) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val base = Paint(Paint.ANTI_ALIAS_FLAG)
        base.shader = LinearGradient(
            0f, 0f, wf, hf,
            intArrayOf(Color.parseColor(c1), Color.parseColor(c2), Color.parseColor(c3)),
            null,
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, base)

        val orb1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf * 0.25f, hf * 0.32f, wf * 0.7f,
                intArrayOf(Color.argb(140, 255, 255, 255), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, wf, hf, orb1)
    }

    private fun drawStockSilk(c: Canvas, w: Int, h: Int, c1: String, c2: String, c3: String) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        c.drawColor(Color.parseColor(c1))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0..4) {
            val y = hf * (0.2f + i * 0.16f)
            val path = Path().apply {
                moveTo(0f, y)
                cubicTo(wf * 0.35f, y - hf * 0.14f, wf * 0.65f, y + hf * 0.14f, wf, y - hf * 0.04f)
                lineTo(wf, hf)
                lineTo(0f, hf)
                close()
            }
            p.shader = LinearGradient(
                0f, y - hf * 0.1f, wf, hf,
                Color.parseColor(if (i % 2 == 0) c2 else c3),
                Color.parseColor(c1),
                Shader.TileMode.CLAMP
            )
            p.alpha = 150
            c.drawPath(path, p)
        }
    }

    // ---------- Depth Foreground Cutouts ----------

    private fun drawMuscleCarForeground(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()

        // Dark sleek muscle car silhouette centered around y = 0.48..0.58
        val body = Path().apply {
            moveTo(wf * 0.16f, hf * 0.545f)
            lineTo(wf * 0.18f, hf * 0.500f)
            lineTo(wf * 0.30f, hf * 0.488f)
            lineTo(wf * 0.41f, hf * 0.458f) // windshield
            lineTo(wf * 0.64f, hf * 0.456f) // roof
            lineTo(wf * 0.77f, hf * 0.488f) // fastback
            lineTo(wf * 0.84f, hf * 0.502f)
            lineTo(wf * 0.83f, hf * 0.548f)
            close()
        }
        val carPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, hf * 0.45f, 0f, hf * 0.56f,
                Color.parseColor("#1D0A0A"), Color.parseColor("#050202"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(body, carPaint)

        // Subtle roof highlight
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wf * 0.005f
            color = Color.argb(120, 255, 130, 120)
        }
        c.drawPath(body, rim)

        // Dual iconic glowing halo headlights
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wf * 0.007f
            color = Color.parseColor("#FFEDD5")
        }
        val hy = hf * 0.517f
        val r = wf * 0.014f
        c.drawCircle(wf * 0.215f, hy, r, halo)
        c.drawCircle(wf * 0.252f, hy, r, halo)
        c.drawCircle(wf * 0.415f, hy, r, halo)
        c.drawCircle(wf * 0.452f, hy, r, halo)

        // Subtle ground mist below car
        val mist = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf * 0.62f, hf * 0.545f, wf * 0.28f,
                intArrayOf(Color.argb(140, 220, 38, 38), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(wf * 0.62f, hf * 0.545f, wf * 0.28f, mist)
        return bmp
    }

    private fun drawPineCliffForeground(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#031211") }

        // Rocky cliff bottom
        val cliff = Path().apply {
            moveTo(0f, hf * 0.80f)
            lineTo(wf * 0.25f, hf * 0.70f)
            lineTo(wf * 0.56f, hf * 0.72f)
            lineTo(wf * 0.82f, hf * 0.78f)
            lineTo(wf, hf * 0.73f)
            lineTo(wf, hf)
            lineTo(0f, hf)
            close()
        }
        c.drawPath(cliff, dark)

        // Tall pine silhouettes framing sides (allowing center clock to peek through!)
        val treeX = floatArrayOf(0.08f, 0.20f, 0.80f, 0.92f)
        val treeTop = floatArrayOf(0.28f, 0.42f, 0.40f, 0.26f)
        for (i in treeX.indices) {
            val tx = wf * treeX[i]
            val ty = hf * treeTop[i]
            val tree = Path().apply {
                moveTo(tx, ty)
                lineTo(tx - wf * 0.14f, hf * 0.86f)
                lineTo(tx + wf * 0.14f, hf * 0.86f)
                close()
            }
            c.drawPath(tree, dark)
        }

        // Center peak silhouette overlapping lower clock digits
        val peak = Path().apply {
            moveTo(wf * 0.36f, hf * 0.72f)
            lineTo(wf * 0.48f, hf * 0.53f)
            lineTo(wf * 0.62f, hf * 0.72f)
            close()
        }
        c.drawPath(peak, dark)
        return bmp
    }

    private fun drawHorizonBoatForeground(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#071220") }

        // Water horizon band covering lower part of clock
        val sea = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, hf * 0.51f, 0f, hf * 0.64f,
                Color.argb(235, 10, 32, 56), Color.argb(0, 10, 32, 56),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, hf * 0.51f, wf, hf * 0.64f, sea)

        // Boat hull + mast silhouette sitting right across the clock baseline
        val boat = Path().apply {
            moveTo(wf * 0.33f, hf * 0.50f)
            lineTo(wf * 0.67f, hf * 0.50f)
            lineTo(wf * 0.60f, hf * 0.545f)
            lineTo(wf * 0.40f, hf * 0.545f)
            close()
        }
        c.drawPath(boat, dark)
        // Mast / figure
        c.drawRect(wf * 0.485f, hf * 0.43f, wf * 0.515f, hf * 0.50f, dark)
        return bmp
    }

    private fun drawDesertArchForeground(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#180A06") }

        // Central sculpted mountain / rider silhouette
        val peak = Path().apply {
            moveTo(wf * 0.14f, hf)
            lineTo(wf * 0.32f, hf * 0.58f)
            lineTo(wf * 0.50f, hf * 0.44f)
            lineTo(wf * 0.68f, hf * 0.58f)
            lineTo(wf * 0.86f, hf)
            close()
        }
        c.drawPath(peak, dark)
        return bmp
    }

    private fun drawStealthJetForeground(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()

        // Geometric fighter jet silhouette cutting diagonally across the stacked clock
        val jet = Path().apply {
            moveTo(wf * 0.78f, hf * 0.60f) // nose
            lineTo(wf * 0.54f, hf * 0.45f)
            lineTo(wf * 0.62f, hf * 0.37f) // right wingtip
            lineTo(wf * 0.46f, hf * 0.42f)
            lineTo(wf * 0.22f, hf * 0.35f) // tail
            lineTo(wf * 0.38f, hf * 0.49f)
            lineTo(wf * 0.24f, hf * 0.57f) // left wingtip
            lineTo(wf * 0.48f, hf * 0.54f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                wf * 0.2f, hf * 0.35f, wf * 0.8f, hf * 0.6f,
                Color.parseColor("#CBD5E1"), Color.parseColor("#0F172A"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(jet, paint)
        return bmp
    }

    private fun drawMonolithMaskForeground(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()

        // Bold dark faceted geometric hero bust rising over the lower clock
        val bust = Path().apply {
            moveTo(wf * 0.16f, hf)
            lineTo(wf * 0.24f, hf * 0.64f)
            lineTo(wf * 0.39f, hf * 0.54f)
            lineTo(wf * 0.43f, hf * 0.41f)
            lineTo(wf * 0.50f, hf * 0.38f)
            lineTo(wf * 0.57f, hf * 0.41f)
            lineTo(wf * 0.61f, hf * 0.54f)
            lineTo(wf * 0.76f, hf * 0.64f)
            lineTo(wf * 0.84f, hf)
            close()
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, hf * 0.38f, 0f, hf,
                Color.parseColor("#180C2E"), Color.parseColor("#05020A"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawPath(bust, fill)

        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = wf * 0.006f
            color = Color.parseColor("#A855F7")
        }
        c.drawPath(bust, edge)

        // Glowing neon eyes
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E9D5FF") }
        c.drawOval(wf * 0.44f, hf * 0.455f, wf * 0.485f, hf * 0.472f, eye)
        c.drawOval(wf * 0.515f, hf * 0.455f, wf * 0.56f, hf * 0.472f, eye)
        return bmp
    }
}
