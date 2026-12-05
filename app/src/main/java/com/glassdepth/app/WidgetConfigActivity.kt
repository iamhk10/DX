package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.SeekBar
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

/**
 * Per-widget configuration screen opened when placing or reconfiguring any GlassDepth widget.
 */
class WidgetConfigActivity : AppCompatActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var preview: ImageView
    private lateinit var seekBlur: SeekBar
    private lateinit var seekTint: SeekBar
    private lateinit var seekCorner: SeekBar
    private lateinit var seekX: SeekBar
    private lateinit var seekY: SeekBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContentView(R.layout.activity_widget_config)
        preview = findViewById(R.id.cfg_preview)
        seekBlur = findViewById(R.id.seek_blur)
        seekTint = findViewById(R.id.seek_tint)
        seekCorner = findViewById(R.id.seek_corner)
        seekX = findViewById(R.id.seek_x)
        seekY = findViewById(R.id.seek_y)

        val s = Prefs.widgetStyle(this, widgetId)
        seekBlur.progress = s.blur
        seekTint.progress = s.tint
        seekCorner.progress = s.corner
        seekX.progress = s.posX
        seekY.progress = s.posY

        val refresh = { _: Int -> renderPreview() }
        seekBlur.onProgress(refresh)
        seekTint.onProgress(refresh)
        seekCorner.onProgress(refresh)
        seekX.onProgress(refresh)
        seekY.onProgress(refresh)

        findViewById<MaterialButton>(R.id.btn_save).setOnClickListener { save() }
        renderPreview()
    }

    private fun currentStyle() = GlassStyle(
        blur = seekBlur.progress,
        tint = seekTint.progress,
        corner = seekCorner.progress,
        posX = seekX.progress,
        posY = seekY.progress
    )

    private fun renderPreview() {
        val size = GlassRenderer.sizeFor(this, widgetId)
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)
        val provider = info?.provider?.className.orEmpty()
        val gs = currentStyle()
        val bmp = when {
            provider.endsWith("BatteryWidget") -> GlassRenderer.batteryCard(this, size, gs, 75, false)
            provider.endsWith("AnalogClockWidget") -> GlassRenderer.analogDialCard(this, size, gs)
            provider.endsWith("SearchWidget") -> GlassRenderer.searchPillCard(this, size, gs)
            provider.endsWith("AppDockWidget") -> GlassRenderer.appDockCard(this, size, gs)
            provider.endsWith("QuoteWidget") -> GlassRenderer.quoteCard(this, size, gs, Prefs.quoteIndex(this))
            provider.endsWith("NoteWidget") -> GlassRenderer.noteCard(this, size, gs, Prefs.noteText(this))
            else -> GlassRenderer.glassCard(this, size, gs)
        }
        preview.setImageBitmap(bmp)
    }

    private fun save() {
        Prefs.saveWidgetStyle(this, widgetId, currentStyle())

        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)
        if (info != null) {
            val update = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setComponent(info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
            sendBroadcast(update)
        }

        setResult(
            RESULT_OK,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        )
        finish()
    }
}
