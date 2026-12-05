package com.glassdepth.app

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch

/**
 * Full-screen DepthX Studio: live interactive preview of Background + Depth Clock + Subject Cutout
 * matching the uploaded Depth wallpaper preview screenshots.
 */
class DepthStudioActivity : AppCompatActivity() {

    private lateinit var preview: ImageView
    private lateinit var controlsSheet: View
    private lateinit var styleChipsRow: LinearLayout
    private lateinit var colorSwatchesRow: LinearLayout
    private lateinit var dateChipsRow: LinearLayout
    private lateinit var switchDepth: MaterialSwitch
    private lateinit var seekY: SeekBar
    private lateinit var seekScale: SeekBar
    private lateinit var seekParallax: SeekBar

    private var bgBitmap: Bitmap? = null
    private var fgBitmap: Bitmap? = null
    private var blurredBitmap: Bitmap? = null

    private var selectedStyle = DepthClockStyle.TALL_CONDENSED
    private var selectedColor = Color.WHITE
    private var selectedDateFmt = DepthDateFormat.CLEAN_DMY
    private var depthEnabled = true
    private var clockY = 38
    private var clockScale = 62
    private var parallax = 65

    private val photoPicker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) loadCustomPhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_depth_studio)

        preview = findViewById(R.id.studio_preview)
        controlsSheet = findViewById(R.id.studio_controls)
        styleChipsRow = findViewById(R.id.studio_style_chips)
        colorSwatchesRow = findViewById(R.id.studio_color_swatches)
        dateChipsRow = findViewById(R.id.studio_date_chips)
        switchDepth = findViewById(R.id.studio_switch_depth)
        seekY = findViewById(R.id.studio_seek_y)
        seekScale = findViewById(R.id.studio_seek_scale)
        seekParallax = findViewById(R.id.studio_seek_parallax)

        findViewById<ImageButton>(R.id.btn_studio_back).setOnClickListener { finish() }
        findViewById<View>(R.id.btn_toggle_panel).setOnClickListener {
            controlsSheet.visibility = if (controlsSheet.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        preview.setOnClickListener {
            controlsSheet.visibility = if (controlsSheet.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }

        // Load initial settings
        selectedStyle = Prefs.clockStyle(this)
        selectedColor = Prefs.clockColor(this)
        selectedDateFmt = Prefs.dateFormat(this)
        depthEnabled = Prefs.depthEnabled(this)
        clockY = Prefs.clockY(this)
        clockScale = Prefs.clockScale(this)
        parallax = Prefs.parallax(this)

        val presetId = intent.getStringExtra(EXTRA_PRESET_ID)
        val preset = presetId?.let { WallpaperPresets.byId(it) }
        if (preset != null) {
            selectedStyle = preset.defaultClockStyle
            selectedColor = preset.defaultClockColor
            clockY = preset.defaultClockY
            loadPreset(preset)
        } else {
            loadSavedOrDefault()
        }

        setupControls()
    }

    private fun setupControls() {
        switchDepth.isChecked = depthEnabled
        seekY.progress = clockY
        seekScale.progress = clockScale
        seekParallax.progress = parallax

        switchDepth.setOnCheckedChangeListener { _, checked ->
            depthEnabled = checked
            Prefs.setDepthEnabled(this, checked)
            renderComposite()
        }
        seekY.onProgress {
            clockY = it
            Prefs.setClockY(this, it)
            renderComposite()
        }
        seekScale.onProgress {
            clockScale = it
            Prefs.setClockScale(this, it)
            renderComposite()
        }
        seekParallax.onProgress {
            parallax = it
            Prefs.setParallax(this, it)
        }

        findViewById<MaterialButton>(R.id.btn_studio_photo).setOnClickListener {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        findViewById<MaterialButton>(R.id.btn_studio_apply).setOnClickListener {
            applyWallpaper()
        }

        renderStyleChips()
        renderColorSwatches()
        renderDateChips()
    }

    private fun loadPreset(preset: WallpaperPreset) {
        Thread {
            val (bg, fg) = WallpaperPresets.renderPreset(preset, 720, 1600)
            val blur = GlassRenderer.blur(bg, 70)
            runOnUiThread {
                bgBitmap = bg
                fgBitmap = fg
                blurredBitmap = blur
                renderComposite()
            }
        }.start()
    }

    private fun loadSavedOrDefault() {
        Thread {
            val savedBg = WallpaperStore.loadBackground(this)
            val pair = if (savedBg != null) {
                savedBg to WallpaperStore.loadForeground(this)
            } else {
                WallpaperPresets.renderPreset(WallpaperPresets.ALL.first(), 720, 1600)
            }
            val blur = GlassRenderer.blur(pair.first, 70)
            runOnUiThread {
                bgBitmap = pair.first
                fgBitmap = pair.second
                blurredBitmap = blur
                renderComposite()
            }
        }.start()
    }

    private fun loadCustomPhoto(uri: Uri) {
        Toast.makeText(this, R.string.status_processing, Toast.LENGTH_SHORT).show()
        Thread {
            val bg = try {
                WallpaperStore.decodeAndFit(this, uri)
            } catch (_: Exception) {
                null
            }
            runOnUiThread {
                if (bg == null) {
                    Toast.makeText(this, R.string.status_failed, Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                SubjectCutout.extract(bg) { fg ->
                    Thread {
                        WallpaperStore.save(this, bg, fg)
                        val blur = GlassRenderer.blur(bg, 70)
                        runOnUiThread {
                            bgBitmap = bg
                            fgBitmap = fg
                            blurredBitmap = blur
                            WidgetUpdater.updateAll(this)
                            renderComposite()
                        }
                    }.start()
                }
            }
        }.start()
    }

    private fun renderStyleChips() {
        styleChipsRow.removeAllViews()
        for (style in DepthClockStyle.entries) {
            val chip = TextView(this).apply {
                text = style.label
                textSize = 12f
                setTextColor(Color.WHITE)
                background = ContextCompat.getDrawable(
                    this@DepthStudioActivity,
                    if (style == selectedStyle) R.drawable.bg_chip_selected else R.drawable.bg_chip_dark
                )
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener {
                    selectedStyle = style
                    Prefs.setClockStyle(this@DepthStudioActivity, style)
                    renderStyleChips()
                    renderComposite()
                }
            }
            styleChipsRow.addView(chip)
        }
    }

    private fun renderColorSwatches() {
        colorSwatchesRow.removeAllViews()
        for (color in Prefs.DEPTH_CLOCK_COLORS) {
            val isSel = color == selectedColor
            val swatch = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(10) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    if (isSel) setStroke(dp(3), ContextCompat.getColor(this@DepthStudioActivity, R.color.accent_purple))
                    else setStroke(dp(1), Color.parseColor("#55FFFFFF"))
                }
                setOnClickListener {
                    selectedColor = color
                    Prefs.setClockColor(this@DepthStudioActivity, color)
                    renderColorSwatches()
                    renderComposite()
                }
            }
            colorSwatchesRow.addView(swatch)
        }
    }

    private fun renderDateChips() {
        dateChipsRow.removeAllViews()
        for (fmt in DepthDateFormat.entries) {
            val chip = TextView(this).apply {
                text = fmt.label
                textSize = 11f
                setTextColor(Color.WHITE)
                background = ContextCompat.getDrawable(
                    this@DepthStudioActivity,
                    if (fmt == selectedDateFmt) R.drawable.bg_chip_selected else R.drawable.bg_chip_dark
                )
                setPadding(dp(12), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener {
                    selectedDateFmt = fmt
                    Prefs.setDateFormat(this@DepthStudioActivity, fmt)
                    renderDateChips()
                    renderComposite()
                }
            }
            dateChipsRow.addView(chip)
        }
    }

    private fun renderComposite() {
        val bg = bgBitmap ?: return
        val w = bg.width
        val h = bg.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val full = RectF(0f, 0f, w.toFloat(), h.toFloat())

        // 1) Background
        c.drawBitmap(bg, null, full, paint)

        // 2) Live Depth Clock
        val now = System.currentTimeMillis()
        val is24 = android.text.format.DateFormat.is24HourFormat(this)
        DepthClockRenderer.drawClock(
            canvas = c,
            w = w.toFloat(),
            h = h.toFloat(),
            style = selectedStyle,
            color = selectedColor,
            dateFormat = selectedDateFmt,
            clockYPct = clockY,
            clockScalePct = clockScale,
            blurredBg = blurredBitmap,
            timeText = DepthClockRenderer.formatTime(now, is24),
            dateText = DepthClockRenderer.formatDate(now, selectedDateFmt)
        )

        // 3) Subject cutout in front
        if (depthEnabled) {
            fgBitmap?.let { c.drawBitmap(it, null, full, paint) }
        }

        preview.setImageBitmap(out)
    }

    private fun applyWallpaper() {
        Prefs.setClockOn(this, true)
        Prefs.setClockStyle(this, selectedStyle)
        Prefs.setClockColor(this, selectedColor)
        Prefs.setDateFormat(this, selectedDateFmt)
        Prefs.setDepthEnabled(this, depthEnabled)
        Prefs.setClockY(this, clockY)
        Prefs.setClockScale(this, clockScale)
        Prefs.setParallax(this, parallax)

        val bg = bgBitmap
        if (bg != null) {
            Thread {
                WallpaperStore.save(this, bg, fgBitmap)
                runOnUiThread {
                    WidgetUpdater.updateAll(this)
                    openLiveWallpaperPicker()
                }
            }.start()
        } else {
            openLiveWallpaperPicker()
        }
    }

    private fun openLiveWallpaperPicker() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            ComponentName(this, DepthWallpaperService::class.java)
        )
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.pin_unsupported, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PRESET_ID = "preset_id"
    }
}
