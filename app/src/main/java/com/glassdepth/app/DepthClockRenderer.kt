package com.glassdepth.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shared DepthX clock renderer used by both DepthWallpaperService (live wallpaper)
 * and DepthStudioActivity (full-screen interactive preview).
 * Supports all 5 depth typography styles inspired by the uploaded DepthX & GlassDepth designs.
 */
object DepthClockRenderer {

    fun formatTime(now: Long, is24Hour: Boolean): String {
        val pattern = if (is24Hour) "HH:mm" else "hh:mm"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now))
    }

    fun formatDate(now: Long, fmt: DepthDateFormat): String {
        if (fmt == DepthDateFormat.HIDDEN || fmt.pattern.isEmpty()) return ""
        val raw = SimpleDateFormat(fmt.pattern, Locale.getDefault()).format(Date(now))
        return if (fmt == DepthDateFormat.FULL_UPPER) raw.uppercase(Locale.getDefault()) else raw
    }

    fun drawClock(
        canvas: Canvas,
        w: Float,
        h: Float,
        style: DepthClockStyle,
        color: Int,
        dateFormat: DepthDateFormat,
        clockYPct: Int,
        clockScalePct: Int,
        blurredBg: Bitmap?,
        timeText: String,
        dateText: String,
        bgOffsetX: Float = 0f,
        bgOffsetY: Float = 0f,
        clockOffsetX: Float = 0f,
        clockOffsetY: Float = 0f
    ) {
        val scaleFactor = 0.65f + (clockScalePct.coerceIn(0, 100) / 100f) * 0.70f
        val cy = h * (0.16f + (clockYPct.coerceIn(0, 100) / 100f) * 0.56f)

        canvas.save()
        canvas.translate(clockOffsetX, clockOffsetY)

        when (style) {
            DepthClockStyle.TALL_CONDENSED -> drawTallCondensed(canvas, w, cy, scaleFactor, color, timeText, dateText)
            DepthClockStyle.STACKED_SPLIT -> drawStackedSplit(canvas, w, cy, scaleFactor, color, timeText, dateText)
            DepthClockStyle.BOLD_POSTER -> drawBoldPoster(canvas, w, cy, scaleFactor, color, timeText, dateText)
            DepthClockStyle.RETRO_OUTLINE -> drawRetroOutline(canvas, w, cy, scaleFactor, color, timeText, dateText)
            DepthClockStyle.GLASS_CARD -> drawGlassCard(
                canvas, w, h, cy, scaleFactor, color, blurredBg, timeText, dateText,
                bgOffsetX - clockOffsetX, bgOffsetY - clockOffsetY
            )
        }

        canvas.restore()
    }

    /** Tall condensed vertical-fade digits ("0230" style behind car/subject). */
    private fun drawTallCondensed(
        canvas: Canvas,
        w: Float,
        cy: Float,
        scale: Float,
        color: Int,
        timeText: String,
        dateText: String
    ) {
        val digits = timeText.replace(":", "")
        val baseSize = w * 0.34f * scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textSize = baseSize
            textScaleX = 0.58f
        }

        val topY = cy - baseSize * 0.85f
        val bottomY = cy + baseSize * 0.62f
        val faded = Color.argb(65, Color.red(color), Color.green(color), Color.blue(color))
        paint.shader = LinearGradient(0f, topY, 0f, bottomY, color, faded, Shader.TileMode.CLAMP)

        canvas.save()
        canvas.scale(1f, 1.55f, w / 2f, cy)
        val fm = paint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(digits, w / 2f, baseline, paint)
        canvas.restore()

        if (dateText.isNotEmpty()) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.parseColor("#FACC15")
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                textSize = w * 0.056f * scale
                setShadowLayer(8f, 0f, 3f, Color.argb(140, 0, 0, 0))
            }
            canvas.drawText(dateText, w / 2f, cy + baseSize * 0.38f, dp)
        }
    }

    /** Two-line giant stacked HH / MM (solid top, outlined or contrasting bottom). */
    private fun drawStackedSplit(
        canvas: Canvas,
        w: Float,
        cy: Float,
        scale: Float,
        color: Int,
        timeText: String,
        dateText: String
    ) {
        val parts = timeText.split(":")
        val hh = parts.getOrElse(0) { "02" }
        val mm = parts.getOrElse(1) { "30" }
        val size = w * 0.36f * scale

        if (dateText.isNotEmpty()) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(230, Color.red(color), Color.green(color), Color.blue(color))
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                textSize = w * 0.042f * scale
                letterSpacing = 0.14f
            }
            canvas.drawText(dateText, w / 2f, cy - size * 0.92f, dp)
        }

        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = size
            setShadowLayer(12f, 0f, 4f, Color.argb(90, 0, 0, 0))
        }
        val botPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = size
            style = Paint.Style.STROKE
            strokeWidth = maxOf(4f, w * 0.012f)
        }

        canvas.drawText(hh, w / 2f, cy - size * 0.06f, topPaint)
        canvas.drawText(mm, w / 2f, cy + size * 0.86f, botPaint)
    }

    /** Heavy solid poster digits ("0230" full width bold). */
    private fun drawBoldPoster(
        canvas: Canvas,
        w: Float,
        cy: Float,
        scale: Float,
        color: Int,
        timeText: String,
        dateText: String
    ) {
        val digits = timeText.replace(":", "")
        val size = w * 0.30f * scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = size
            textScaleX = 0.84f
            setShadowLayer(16f, 0f, 6f, Color.argb(110, 0, 0, 0))
        }
        val fm = paint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(digits, w / 2f, baseline, paint)

        if (dateText.isNotEmpty()) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(230, Color.red(color), Color.green(color), Color.blue(color))
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                textSize = w * 0.044f * scale
                letterSpacing = 0.12f
            }
            canvas.drawText(dateText, w / 2f, cy - size * 0.56f, dp)
        }
    }

    /** Crisp retro outline digits with soft outer glow. */
    private fun drawRetroOutline(
        canvas: Canvas,
        w: Float,
        cy: Float,
        scale: Float,
        color: Int,
        timeText: String,
        dateText: String
    ) {
        val digits = timeText.replace(":", "")
        val size = w * 0.27f * scale
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = maxOf(3f, w * 0.009f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = size
            letterSpacing = 0.06f
            setShadowLayer(10f, 0f, 0f, Color.argb(120, Color.red(color), Color.green(color), Color.blue(color)))
        }
        val fm = stroke.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(digits, w / 2f, baseline, stroke)

        if (dateText.isNotEmpty()) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(225, Color.red(color), Color.green(color), Color.blue(color))
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textSize = w * 0.040f * scale
                letterSpacing = 0.14f
            }
            canvas.drawText(dateText, w / 2f, cy + size * 0.48f, dp)
        }
    }

    /** Frosted glass rounded panel clock behind the subject (classic GlassDepth style). */
    private fun drawGlassCard(
        canvas: Canvas,
        w: Float,
        h: Float,
        cy: Float,
        scale: Float,
        color: Int,
        blurredBg: Bitmap?,
        timeText: String,
        dateText: String,
        relBgX: Float,
        relBgY: Float
    ) {
        val gw = (w * 0.78f * scale).coerceAtMost(w * 0.92f)
        val gh = gw * 0.52f
        val rect = RectF((w - gw) / 2f, cy - gh / 2f, (w + gw) / 2f, cy + gh / 2f)
        val radius = gw * 0.11f
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        canvas.save()
        canvas.clipPath(path)
        if (blurredBg != null) {
            val bgRect = RectF(-0.05f * w, -0.05f * h, 1.05f * w, 1.05f * h)
            canvas.save()
            canvas.translate(relBgX, relBgY)
            canvas.drawBitmap(blurredBg, null, bgRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            canvas.drawColor(Color.argb(135, 18, 18, 24))
        }
        canvas.drawRect(rect, Paint().apply { this.color = Color.argb(44, 255, 255, 255) })
        val sheen = Paint().apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(Color.argb(85, 255, 255, 255), Color.TRANSPARENT, Color.argb(26, 255, 255, 255)),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, sheen)
        canvas.restore()

        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(2f, w * 0.003f)
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(Color.argb(190, 255, 255, 255), Color.argb(30, 255, 255, 255), Color.argb(110, 255, 255, 255)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, rim)

        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            textSize = gh * 0.48f
            setShadowLayer(gh * 0.04f, 0f, gh * 0.015f, Color.argb(80, 0, 0, 0))
        }
        val fm = tp.fontMetrics
        val timeBase = rect.centerY() - (fm.ascent + fm.descent) / 2f - if (dateText.isNotEmpty()) gh * 0.08f else 0f
        canvas.drawText(timeText, rect.centerX(), timeBase, tp)

        if (dateText.isNotEmpty()) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.argb(220, Color.red(color), Color.green(color), Color.blue(color))
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textSize = gh * 0.12f
            }
            canvas.drawText(dateText, rect.centerX(), rect.bottom - gh * 0.16f, dp)
        }
    }
}
