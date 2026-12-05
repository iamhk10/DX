package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Real size of a widget on screen (span*) and the size of the bitmap we draw for it (out*).
 * The bitmap is capped so RemoteViews stays within the system's memory limit.
 */
data class WidgetSize(
    val spanW: Int,
    val spanH: Int,
    val outW: Int,
    val outH: Int,
    val wDp: Int,
    val hDp: Int
)

object GlassRenderer {

    private const val MAX_WIDGET_BITMAP_PX = 720f

    fun sizeFor(ctx: Context, id: Int): WidgetSize {
        val mgr = AppWidgetManager.getInstance(ctx)
        val o = mgr.getAppWidgetOptions(id)
        val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220).coerceAtLeast(40)
        val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110).coerceAtLeast(40)
        return sizeFromDp(ctx, wDp, hDp)
    }

    fun sizeFromDp(ctx: Context, wDp: Int, hDp: Int): WidgetSize {
        val d = ctx.resources.displayMetrics.density
        val spanW = (wDp * d).roundToInt().coerceAtLeast(40)
        val spanH = (hDp * d).roundToInt().coerceAtLeast(40)
        val k = min(1f, MAX_WIDGET_BITMAP_PX / max(spanW, spanH).toFloat())
        return WidgetSize(
            spanW, spanH,
            max(2, (spanW * k).roundToInt()),
            max(2, (spanH * k).roundToInt()),
            wDp, hDp
        )
    }

    /**
     * Renders the base Glass Widget card:
     * - If Transparent Color is ON: blurred wallpaper crop at posX/posY + frost + sheen + rim.
     * - If Transparent Color is OFF (default AMOLED Dark Glass): deep smoked obsidian glass + sheen + specular rim.
     */
    fun glassCard(ctx: Context, size: WidgetSize, gs: GlassStyle): Bitmap {
        val w = size.outW
        val h = size.outH
        val density = ctx.resources.displayMetrics.density
        val k = w.toFloat() / size.spanW.toFloat()
        val radius = min(min(w, h) / 2f, gs.corner * density * k)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val transparentMode = Prefs.transparentColor(ctx)

        val content = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cc = Canvas(content)

        if (transparentMode) {
            cc.drawBitmap(backdrop(ctx, size, gs), null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
            val frost = Paint().apply {
                color = Color.argb((gs.tint * 255 / 100).coerceIn(0, 200), 255, 255, 255)
            }
            cc.drawRect(rect, frost)
        } else {
            // Signature smoked dark glass surface matching the uploaded Glass Widgets aesthetic
            val darkGlass = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(
                        Color.parseColor("#2A2A32"),
                        Color.parseColor("#18181E"),
                        Color.parseColor("#101014")
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            cc.drawRect(rect, darkGlass)
        }

        // Specular diagonal glass sheen
        val sheen = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    Color.argb(if (transparentMode) 90 else 44, 255, 255, 255),
                    Color.argb(0, 255, 255, 255),
                    Color.argb(if (transparentMode) 28 else 16, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        cc.drawRect(rect, sheen)

        // Mask rounded corners cleanly
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val oc = Canvas(out)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        oc.drawRoundRect(rect, radius, radius, maskPaint)
        maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        oc.drawBitmap(content, 0f, 0f, maskPaint)
        content.recycle()

        // Crisp 1.2dp metallic glass rim
        val stroke = max(1.2f, 1.3f * density * k)
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    Color.argb(if (transparentMode) 195 else 115, 255, 255, 255),
                    Color.argb(24, 255, 255, 255),
                    Color.argb(if (transparentMode) 115 else 65, 255, 255, 255)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        val inset = stroke / 2f
        oc.drawRoundRect(
            RectF(inset, inset, w - inset, h - inset),
            max(0f, radius - inset), max(0f, radius - inset), rim
        )
        return out
    }

    // ---------- Specialized Glass Widget Art Renderers ----------

    /** Segmented Capsule Battery widget ("Standard Level" + 5 rounded vertical pills + "75%"). */
    fun batteryCard(ctx: Context, size: WidgetSize, gs: GlassStyle, pct: Int, charging: Boolean): Bitmap {
        val out = glassCard(ctx, size, gs)
        val c = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val accent = Prefs.accentColor(ctx)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = min(w, h) * 0.095f
        }
        val label = if (charging) ctx.getString(R.string.charging) else ctx.getString(R.string.standard_level)
        c.drawText(label, w / 2f, h * 0.24f, titlePaint)

        // Outer capsule housing
        val capW = w * 0.68f
        val capH = min(h * 0.28f, capW * 0.42f)
        val capRect = RectF((w - capW) / 2f, h * 0.50f - capH / 2f, (w + capW) / 2f, h * 0.50f + capH / 2f)
        val capBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }
        val capStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, capH * 0.05f)
            color = Color.argb(120, 255, 255, 255)
        }
        c.drawRoundRect(capRect, capH / 2f, capH / 2f, capBg)
        c.drawRoundRect(capRect, capH / 2f, capH / 2f, capStroke)

        // 5 segmented inner vertical pills
        val segs = 5
        val padX = capW * 0.08f
        val padY = capH * 0.16f
        val gap = capW * 0.032f
        val segW = (capW - padX * 2f - gap * (segs - 1)) / segs
        val segH = capH - padY * 2f
        val filled = (pct / 100f) * segs

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 255, 255) }

        for (i in 0 until segs) {
            val left = capRect.left + padX + i * (segW + gap)
            val top = capRect.top + padY
            val segRect = RectF(left, top, left + segW, top + segH)
            c.drawRoundRect(segRect, segW / 2f, segW / 2f, emptyPaint)

            val amount = (filled - i).coerceIn(0f, 1f)
            if (amount > 0.05f) {
                fillPaint.color = if (charging) accent else Color.WHITE
                val fillTop = top + segH * (1f - amount)
                val fillRect = RectF(left, fillTop, left + segW, top + segH)
                c.drawRoundRect(fillRect, segW / 2f, segW / 2f, fillPaint)
            }
        }

        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = min(w, h) * 0.165f
        }
        c.drawText("$pct%", w / 2f, h * 0.84f, pctPaint)
        return out
    }

    /** Dark Glass Analog Clock dial card with ticks and 12 / 3 / 6 / 9 numerals. */
    fun analogDialCard(ctx: Context, size: WidgetSize, gs: GlassStyle): Bitmap {
        val out = glassCard(ctx, size, gs)
        val c = Canvas(out)
        val cx = out.width / 2f
        val cy = out.height / 2f
        val r = min(cx, cy) * 0.84f

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 60) {
            val angle = (i * 6.0 - 90.0) * PI / 180.0
            val major = i % 5 == 0
            tickPaint.color = if (major) Color.argb(200, 255, 255, 255) else Color.argb(70, 255, 255, 255)
            tickPaint.strokeWidth = if (major) max(2.2f, r * 0.024f) else max(1.2f, r * 0.012f)
            val rIn = r * if (major) 0.84f else 0.90f
            val rOut = r * 0.96f
            c.drawLine(
                (cx + cos(angle) * rIn).toFloat(), (cy + sin(angle) * rIn).toFloat(),
                (cx + cos(angle) * rOut).toFloat(), (cy + sin(angle) * rOut).toFloat(),
                tickPaint
            )
        }

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = r * 0.22f
        }
        val fm = numPaint.fontMetrics
        val vOff = -(fm.ascent + fm.descent) / 2f
        c.drawText("12", cx, cy - r * 0.62f + vOff, numPaint)
        c.drawText("3", cx + r * 0.64f, cy + vOff, numPaint)
        c.drawText("6", cx, cy + r * 0.64f + vOff, numPaint)
        c.drawText("9", cx - r * 0.64f, cy + vOff, numPaint)
        return out
    }

    /** Dark Glass Search & Lens pill card. */
    fun searchPillCard(ctx: Context, size: WidgetSize, gs: GlassStyle): Bitmap {
        val pillStyle = gs.copy(corner = 40)
        val out = glassCard(ctx, size, pillStyle)
        val c = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val accent = Prefs.accentColor(ctx)

        // Left "G" badge
        val gPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = h * 0.48f
            textAlign = Paint.Align.CENTER
        }
        val fm = gPaint.fontMetrics
        val baseY = h / 2f - (fm.ascent + fm.descent) / 2f
        c.drawText("G", h * 0.56f, baseY, gPaint)

        // Subtle search hint text
        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 255, 255, 255)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = h * 0.26f
        }
        val hfm = hintPaint.fontMetrics
        c.drawText("Search…", h * 1.05f, h / 2f - (hfm.ascent + hfm.descent) / 2f, hintPaint)

        // Right inner pill ("Lens")
        val pillW = min(w * 0.38f, h * 2.4f)
        val pillPad = h * 0.14f
        val lensRect = RectF(w - pillW - pillPad, pillPad, w - pillPad, h - pillPad)
        val lensBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) }
        c.drawRoundRect(lensRect, lensRect.height() / 2f, lensRect.height() / 2f, lensBg)

        // Accent dot + "Lens" label
        val dotR = lensRect.height() * 0.16f
        c.drawCircle(lensRect.left + lensRect.height() * 0.42f, lensRect.centerY(), dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        val lensText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = h * 0.25f
            textAlign = Paint.Align.CENTER
        }
        val lfm = lensText.fontMetrics
        c.drawText("Lens", lensRect.centerX() + dotR * 0.9f, lensRect.centerY() - (lfm.ascent + lfm.descent) / 2f, lensText)
        return out
    }

    /** Custom Apps Glass Dock with 5 vibrant circular quick-launch slots. */
    fun appDockCard(ctx: Context, size: WidgetSize, gs: GlassStyle): Bitmap {
        val dockStyle = gs.copy(corner = 40)
        val out = glassCard(ctx, size, dockStyle)
        val c = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()

        val colors = intArrayOf(
            Color.parseColor("#EC4899"), // Phone
            Color.parseColor("#22C55E"), // Messages
            Color.parseColor("#38BDF8"), // Browser
            Color.parseColor("#7C5CFF"), // Camera
            Color.parseColor("#FACC15")  // Settings
        )
        val glyphs = arrayOf("P", "M", "W", "C", "S")
        val slotW = w / 5f
        val r = min(slotW * 0.36f, h * 0.36f)

        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = r * 0.92f
        }
        val fm = glyphPaint.fontMetrics
        val vOff = -(fm.ascent + fm.descent) / 2f

        for (i in 0 until 5) {
            val cx = slotW * i + slotW / 2f
            val cy = h / 2f
            circlePaint.color = colors[i]
            c.drawCircle(cx, cy, r, circlePaint)
            glyphPaint.color = if (i == 4) Color.parseColor("#111115") else Color.WHITE
            c.drawText(glyphs[i], cx, cy + vOff, glyphPaint)
        }
        return out
    }

    /** Bold typographic Motivational Quote widget ("BE FAST OR BE THE LAST" / "NO PAIN NO GAIN"). */
    fun quoteCard(ctx: Context, size: WidgetSize, gs: GlassStyle, quoteIndex: Int): Bitmap {
        val out = glassCard(ctx, size, gs)
        val c = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val accent = Prefs.accentColor(ctx)

        val quotes = arrayOf(
            Triple("BE", "FAST", "LAST"),
            Triple("NO", "PAIN", "GAIN"),
            Triple("STAY", "FOCUS", "WIN"),
            Triple("BUILD", "DREAM", "NOW")
        )
        val (topSmall, big1, big2) = quotes[quoteIndex.mod(quotes.size)]
        val midSmall = when (quoteIndex.mod(quotes.size)) {
            0 -> "OR BE THE"
            1 -> "NO"
            2 -> "ALWAYS"
            else -> "MAKE IT"
        }

        val cx = w / 2f
        val smallP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = min(w, h) * 0.085f
            letterSpacing = 0.08f
        }
        val big1P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22C55E")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = min(w, h) * 0.25f
        }
        val big2P = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = min(w, h) * 0.25f
        }

        c.drawText(topSmall, cx, h * 0.22f, smallP)
        c.drawText(big1, cx, h * 0.47f, big1P)
        c.drawText(midSmall, cx, h * 0.60f, smallP)
        c.drawText(big2, cx, h * 0.86f, big2P)
        return out
    }

    /** Lined Dark Glass Quick Note card matching the uploaded note widgets. */
    fun noteCard(ctx: Context, size: WidgetSize, gs: GlassStyle, text: String): Bitmap {
        val out = glassCard(ctx, size, gs)
        val c = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val accent = Prefs.accentColor(ctx)
        val pad = min(w, h) * 0.10f

        // Header "Note" + accent dot badge top-right
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = min(w, h) * 0.11f
        }
        c.drawText("Note", pad, pad + titleP.textSize, titleP)

        val badgeR = min(w, h) * 0.065f
        c.drawCircle(w - pad - badgeR, pad + badgeR, badgeR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        val lines = text.lines().filter { it.isNotBlank() }.take(4)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 255, 255, 255)
            strokeWidth = 1.5f
        }
        val itemP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = min(w, h) * 0.078f
        }

        val startY = pad + titleP.textSize * 2.1f
        val rowStep = (h - startY - pad * 0.7f) / 4f
        for (i in 0 until 4) {
            val y = startY + i * rowStep
            c.drawLine(pad, y + rowStep * 0.25f, w - pad, y + rowStep * 0.25f, linePaint)
            val line = lines.getOrNull(i) ?: continue
            val clipped = if (line.length > 34) line.take(33) + "…" else line
            c.drawText("› $clipped", pad, y, itemP)
        }
        return out
    }

    // ---------- Wallpaper Backdrop & Blur ----------

    private fun backdrop(ctx: Context, size: WidgetSize, gs: GlassStyle): Bitmap {
        val dm = ctx.resources.displayMetrics
        val src = WallpaperStore.loadBackground(ctx)
        val base: Bitmap = if (src != null) {
            val scaleX = src.width.toFloat() / dm.widthPixels
            val scaleY = src.height.toFloat() / dm.heightPixels
            val cx = dm.widthPixels * gs.posX / 100f
            val cy = dm.heightPixels * gs.posY / 100f
            val cw = (size.spanW * scaleX).toInt().coerceIn(1, src.width)
            val ch = (size.spanH * scaleY).toInt().coerceIn(1, src.height)
            val left = ((cx - size.spanW / 2f) * scaleX).toInt().coerceIn(0, src.width - cw)
            val top = ((cy - size.spanH / 2f) * scaleY).toInt().coerceIn(0, src.height - ch)
            Bitmap.createBitmap(src, left, top, cw, ch)
        } else {
            fallbackGradient(size.outW, size.outH)
        }
        return blur(base, gs.blur)
    }

    fun fallbackGradient(w: Int, h: Int): Bitmap {
        val bw = max(1, w / 4)
        val bh = max(1, h / 4)
        val b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val p = Paint().apply {
            shader = LinearGradient(
                0f, 0f, bw.toFloat(), bh.toFloat(),
                Color.parseColor("#1E1038"), Color.parseColor("#0B0B10"),
                Shader.TileMode.CLAMP
            )
        }
        Canvas(b).drawRect(0f, 0f, bw.toFloat(), bh.toFloat(), p)
        return b
    }

    fun blur(src: Bitmap, strength: Int): Bitmap {
        val s = strength.coerceIn(0, 100)
        if (s == 0) return src
        val targetW = max(16, 240 - (240 - 24) * s / 100)
        val scale = targetW.toFloat() / src.width.toFloat()
        val sw = max(1, targetW)
        val sh = max(1, (src.height * scale).roundToInt())
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        return boxBlur(small, 2, 2)
    }

    private fun boxBlur(bmp: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val a = IntArray(w * h)
        val b = IntArray(w * h)
        bmp.getPixels(a, 0, w, 0, 0, w, h)
        var from = a
        var to = b
        repeat(passes) {
            blurPass(from, to, w, h, radius, true)
            blurPass(to, from, w, h, radius, false)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(from, 0, w, 0, 0, w, h)
        return out
    }

    private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val stride = if (horizontal) 1 else w
        val div = 2 * r + 1
        for (line in 0 until lines) {
            val base = if (horizontal) line * w else line
            var sa = 0
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val c = src[base + i.coerceIn(0, len - 1) * stride]
                sa += c ushr 24
                sr += (c shr 16) and 0xff
                sg += (c shr 8) and 0xff
                sb += c and 0xff
            }
            for (i in 0 until len) {
                dst[base + i * stride] =
                    ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = src[base + (i + r + 1).coerceIn(0, len - 1) * stride]
                val rem = src[base + (i - r).coerceIn(0, len - 1) * stride]
                sa += (add ushr 24) - (rem ushr 24)
                sr += ((add shr 16) and 0xff) - ((rem shr 16) and 0xff)
                sg += ((add shr 8) and 0xff) - ((rem shr 8) and 0xff)
                sb += (add and 0xff) - (rem and 0xff)
            }
        }
    }
}
