package com.glassdepth.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlin.math.abs
import kotlin.math.exp

/**
 * DepthX Live Wallpaper Engine (3 layers, back to front):
 *   1. Background wallpaper (moves least)
 *   2. Live Depth Clock rendered via DepthClockRenderer (moves medium)
 *   3. Subject Cutout foreground (moves most, occluding the clock for true depth)
 */
class DepthWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DepthEngine()

    inner class DepthEngine : Engine(), SensorEventListener {

        private val signX = 1f
        private val signY = 1f

        private val handler = Handler(Looper.getMainLooper())
        private var gyro: Sensor? = null
        private var visible = false

        private var w = 0
        private var h = 0

        private var bg: Bitmap? = null
        private var fg: Bitmap? = null
        private var blurred: Bitmap? = null
        private var loadedStamp = -1L

        private var clockOn = true
        private var depthEnabled = true
        private var clockStyle = DepthClockStyle.TALL_CONDENSED
        private var clockColor = Color.WHITE
        private var dateFormat = DepthDateFormat.CLEAN_DMY
        private var clockY = 38
        private var clockScale = 62
        private var parallax = 65
        private var realtime = true

        private var angX = 0f
        private var angY = 0f
        private var lastNs = 0L
        private var targetX = 0f
        private var targetY = 0f
        private var curX = 0f
        private var curY = 0f
        private var lastDrawX = 999f
        private var lastDrawY = 999f
        private var lastMinute = -1L
        private var needsRedraw = true

        private var timeText = ""
        private var dateText = ""

        private val bgBase = RectF()
        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

        private val frame = object : Runnable {
            override fun run() {
                if (!visible) return
                stepAndDraw()
                handler.postDelayed(this, if (realtime) FRAME_MS else FRAME_MS_SAVER)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            w = width
            h = height
            bgBase.set(-0.05f * w, -0.05f * h, 1.05f * w, 1.05f * h)
            needsRedraw = true
            if (visible) draw()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            handler.removeCallbacks(frame)
            if (visible) {
                reloadIfNeeded()
                refreshTexts(System.currentTimeMillis())
                startSensor()
                handler.post(frame)
            } else {
                stopSensor()
                lastNs = 0L
                angX = 0f
                angY = 0f
                targetX = 0f
                targetY = 0f
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(frame)
            stopSensor()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(frame)
            stopSensor()
            super.onDestroy()
        }

        private fun reloadIfNeeded() {
            val ctx = applicationContext
            clockOn = Prefs.clockOn(ctx)
            depthEnabled = Prefs.depthEnabled(ctx)
            clockStyle = Prefs.clockStyle(ctx)
            clockColor = Prefs.clockColor(ctx)
            dateFormat = Prefs.dateFormat(ctx)
            clockY = Prefs.clockY(ctx)
            clockScale = Prefs.clockScale(ctx)
            parallax = Prefs.parallax(ctx)
            realtime = Prefs.realtimeUpdates(ctx)

            val stamp = WallpaperStore.stamp(ctx)
            if (stamp != loadedStamp || bg == null) {
                loadedStamp = stamp
                val savedBg = WallpaperStore.loadBackground(ctx)
                if (savedBg != null) {
                    bg = savedBg
                    fg = WallpaperStore.loadForeground(ctx)
                } else {
                    // Default out-of-the-box Crimson GT depth preset
                    val (presetBg, presetFg) = WallpaperPresets.renderPreset(WallpaperPresets.ALL.first(), 720, 1600)
                    bg = presetBg
                    fg = presetFg
                }
                blurred = bg?.let { GlassRenderer.blur(it, 70) }
            }
            needsRedraw = true
        }

        private fun refreshTexts(now: Long) {
            val is24 = android.text.format.DateFormat.is24HourFormat(this@DepthWallpaperService)
            timeText = DepthClockRenderer.formatTime(now, is24)
            dateText = DepthClockRenderer.formatDate(now, dateFormat)
            lastMinute = now / 60000L
        }

        private fun startSensor() {
            val sm = this@DepthWallpaperService.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            gyro?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }

        private fun stopSensor() {
            val sm = this@DepthWallpaperService.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            sm.unregisterListener(this)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null) return
            val now = event.timestamp
            if (lastNs != 0L) {
                val dt = (now - lastNs) / 1_000_000_000f
                if (dt in 0f..0.2f) {
                    val decay = exp(-dt / 0.9f)
                    angX = (angX + event.values[1] * dt) * decay
                    angY = (angY + event.values[0] * dt) * decay
                    targetX = (signX * angX / 0.35f).coerceIn(-1f, 1f)
                    targetY = (signY * angY / 0.35f).coerceIn(-1f, 1f)
                }
            }
            lastNs = now
        }

        private fun stepAndDraw() {
            curX += (targetX - curX) * 0.25f
            curY += (targetY - curY) * 0.25f

            val minute = System.currentTimeMillis() / 60000L
            if (minute != lastMinute) {
                refreshTexts(System.currentTimeMillis())
                needsRedraw = true
            }
            val moved = abs(curX - lastDrawX) > 0.002f || abs(curY - lastDrawY) > 0.002f
            if (moved || needsRedraw) {
                draw()
                lastDrawX = curX
                lastDrawY = curY
                needsRedraw = false
            }
        }

        private fun draw() {
            if (w == 0 || h == 0) return
            val holder = surfaceHolder
            if (!holder.surface.isValid) return
            var locked: Canvas? = null
            try {
                locked = holder.lockHardwareCanvas()
            } catch (_: Exception) {
            }
            val canvas = locked ?: return
            try {
                paintFrame(canvas)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun paintFrame(canvas: Canvas) {
            val photo = bg ?: return
            val shift = w * 0.056f * (parallax / 100f)
            val bgX = curX * shift * 0.25f
            val bgY = curY * shift * 0.25f
            val clockX = curX * shift * 0.60f
            val clockYOff = curY * shift * 0.60f
            val fgX = curX * shift
            val fgY = curY * shift

            canvas.drawColor(Color.BLACK)

            // 1) Background layer
            canvas.save()
            canvas.translate(bgX, bgY)
            canvas.drawBitmap(photo, null, bgBase, bitmapPaint)
            canvas.restore()

            // 2) Live Depth Clock layer
            if (clockOn) {
                DepthClockRenderer.drawClock(
                    canvas = canvas,
                    w = w.toFloat(),
                    h = h.toFloat(),
                    style = clockStyle,
                    color = clockColor,
                    dateFormat = dateFormat,
                    clockYPct = clockY,
                    clockScalePct = clockScale,
                    blurredBg = blurred,
                    timeText = timeText,
                    dateText = dateText,
                    bgOffsetX = bgX,
                    bgOffsetY = bgY,
                    clockOffsetX = clockX,
                    clockOffsetY = clockYOff
                )
            }

            // 3) Subject cutout foreground layer
            if (depthEnabled) {
                fg?.let {
                    canvas.save()
                    canvas.translate(fgX, fgY)
                    canvas.drawBitmap(it, null, bgBase, bitmapPaint)
                    canvas.restore()
                }
            }
        }
    }

    companion object {
        private const val FRAME_MS = 33L
        private const val FRAME_MS_SAVER = 66L
    }
}
