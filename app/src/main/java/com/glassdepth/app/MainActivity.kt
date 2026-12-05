package com.glassdepth.app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private enum class Tab { SETTINGS, WIDGETS, WALLPAPERS }

    private data class WidgetItem(
        val title: String,
        val category: String,
        val keywords: String,
        val providerClass: Class<*>,
        val widthDp: Int,
        val heightDp: Int,
        val previewBuilder: (GlassStyle) -> Bitmap,
        val hasEditNote: Boolean = false
    )

    private var currentTab = Tab.WIDGETS
    private var selectedWpCategory = WallpaperCategory.DEPTH
    private var selectedAccent = Prefs.ACCENT_PALETTE[0]
    private var searchQuery = ""

    private lateinit var headerTitle: TextView
    private lateinit var tabWidgets: View
    private lateinit var tabWallpapers: View
    private lateinit var tabSettings: View

    private lateinit var navSettingsPill: View
    private lateinit var navWidgetsPill: View
    private lateinit var navWallpapersPill: View
    private lateinit var navSettingsLabel: TextView
    private lateinit var navWidgetsLabel: TextView
    private lateinit var navWallpapersLabel: TextView

    private lateinit var widgetsContainer: LinearLayout
    private lateinit var wpCategoriesRow: LinearLayout
    private lateinit var wallpapersGrid: LinearLayout
    private lateinit var wpStatus: TextView
    private lateinit var wpProgress: ProgressBar
    private lateinit var btnPickPhoto: MaterialButton

    private lateinit var switchRealtime: MaterialSwitch
    private lateinit var switchTransparent: MaterialSwitch
    private lateinit var seekGlobalBlur: SeekBar
    private lateinit var seekGlobalFrost: SeekBar
    private lateinit var seekGlobalCorner: SeekBar
    private lateinit var settingsSwatchesRow: LinearLayout

    private val photoPicker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) processCustomPhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupBottomNav()
        setupWidgetsSearch()
        setupSettingsTab()
        setupWallpapersTab()

        selectTab(Tab.WIDGETS)

        if (intent?.getBooleanExtra("open_note_editor", false) == true) {
            showNoteEditorDialog()
        }
    }

    override fun onResume() {
        super.onResume()
        renderWidgetsCatalog()
        refreshWallpaperStatus()
    }

    private fun bindViews() {
        headerTitle = findViewById(R.id.header_title)
        tabWidgets = findViewById(R.id.tab_widgets)
        tabWallpapers = findViewById(R.id.tab_wallpapers)
        tabSettings = findViewById(R.id.tab_settings)

        navSettingsPill = findViewById(R.id.nav_settings_pill)
        navWidgetsPill = findViewById(R.id.nav_widgets_pill)
        navWallpapersPill = findViewById(R.id.nav_wallpapers_pill)
        navSettingsLabel = findViewById(R.id.nav_settings_label)
        navWidgetsLabel = findViewById(R.id.nav_widgets_label)
        navWallpapersLabel = findViewById(R.id.nav_wallpapers_label)

        widgetsContainer = findViewById(R.id.widgets_container)
        wpCategoriesRow = findViewById(R.id.wp_categories_row)
        wallpapersGrid = findViewById(R.id.wallpapers_grid)
        wpStatus = findViewById(R.id.wp_status)
        wpProgress = findViewById(R.id.wp_progress)
        btnPickPhoto = findViewById(R.id.btn_pick_photo)

        switchRealtime = findViewById(R.id.switch_realtime)
        switchTransparent = findViewById(R.id.switch_transparent)
        seekGlobalBlur = findViewById(R.id.seek_global_blur)
        seekGlobalFrost = findViewById(R.id.seek_global_frost)
        seekGlobalCorner = findViewById(R.id.seek_global_corner)
        settingsSwatchesRow = findViewById(R.id.settings_color_swatches)
    }

    // ---------- Bottom Navigation ----------

    private fun setupBottomNav() {
        findViewById<View>(R.id.nav_settings).setOnClickListener { selectTab(Tab.SETTINGS) }
        findViewById<View>(R.id.nav_widgets).setOnClickListener { selectTab(Tab.WIDGETS) }
        findViewById<View>(R.id.nav_wallpapers).setOnClickListener { selectTab(Tab.WALLPAPERS) }
    }

    private fun selectTab(tab: Tab) {
        currentTab = tab
        tabSettings.visibility = if (tab == Tab.SETTINGS) View.VISIBLE else View.GONE
        tabWidgets.visibility = if (tab == Tab.WIDGETS) View.VISIBLE else View.GONE
        tabWallpapers.visibility = if (tab == Tab.WALLPAPERS) View.VISIBLE else View.GONE

        headerTitle.setText(
            when (tab) {
                Tab.SETTINGS -> R.string.header_settings
                Tab.WIDGETS -> R.string.header_widgets
                Tab.WALLPAPERS -> R.string.header_wallpapers
            }
        )

        val activeBg = ContextCompat.getDrawable(this, R.drawable.bg_nav_pill_active)
        navSettingsPill.background = if (tab == Tab.SETTINGS) activeBg else null
        navWidgetsPill.background = if (tab == Tab.WIDGETS) activeBg else null
        navWallpapersPill.background = if (tab == Tab.WALLPAPERS) activeBg else null

        val primary = ContextCompat.getColor(this, R.color.text_primary)
        val secondary = ContextCompat.getColor(this, R.color.text_secondary)
        navSettingsLabel.setTextColor(if (tab == Tab.SETTINGS) primary else secondary)
        navWidgetsLabel.setTextColor(if (tab == Tab.WIDGETS) primary else secondary)
        navWallpapersLabel.setTextColor(if (tab == Tab.WALLPAPERS) primary else secondary)
    }

    // ---------- TAB 1: GLASS WIDGETS CATALOG ----------

    private fun setupWidgetsSearch() {
        val searchBox = findViewById<EditText>(R.id.et_search_widgets)
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim()?.lowercase().orEmpty()
                renderWidgetsCatalog()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun buildWidgetCatalog(): List<WidgetItem> {
        val accent = Prefs.accentColor(this)
        return listOf(
            WidgetItem(
                title = getString(R.string.widget_battery_label),
                category = getString(R.string.cat_battery),
                keywords = "battery level standard power charging percentage",
                providerClass = BatteryWidget::class.java,
                widthDp = 160,
                heightDp = 160,
                previewBuilder = { gs ->
                    GlassRenderer.batteryCard(this, GlassRenderer.sizeFromDp(this, 160, 160), gs, 75, false)
                }
            ),
            WidgetItem(
                title = getString(R.string.widget_clock_label),
                category = getString(R.string.cat_clocks),
                keywords = "clock time digital split hours minutes",
                providerClass = ClockWidget::class.java,
                widthDp = 260,
                heightDp = 120,
                previewBuilder = { gs ->
                    renderDigitalClockPreview(gs, accent)
                }
            ),
            WidgetItem(
                title = getString(R.string.widget_analog_label),
                category = getString(R.string.cat_clocks),
                keywords = "analog clock dial hands watch time",
                providerClass = AnalogClockWidget::class.java,
                widthDp = 160,
                heightDp = 160,
                previewBuilder = { gs ->
                    renderAnalogPreviewWithHands(gs)
                }
            ),
            WidgetItem(
                title = getString(R.string.widget_date_label),
                category = getString(R.string.cat_clocks),
                keywords = "date calendar day month today",
                providerClass = DateWidget::class.java,
                widthDp = 160,
                heightDp = 160,
                previewBuilder = { gs ->
                    renderDatePreview(gs, accent)
                }
            ),
            WidgetItem(
                title = getString(R.string.widget_dock_label),
                category = getString(R.string.cat_apps),
                keywords = "apps dock custom shortcuts launcher phone camera",
                providerClass = AppDockWidget::class.java,
                widthDp = 280,
                heightDp = 64,
                previewBuilder = { gs ->
                    GlassRenderer.appDockCard(this, GlassRenderer.sizeFromDp(this, 280, 64), gs)
                }
            ),
            WidgetItem(
                title = getString(R.string.widget_search_label),
                category = getString(R.string.cat_apps),
                keywords = "search google lens bar pill web",
                providerClass = SearchWidget::class.java,
                widthDp = 280,
                heightDp = 58,
                previewBuilder = { gs ->
                    GlassRenderer.searchPillCard(this, GlassRenderer.sizeFromDp(this, 280, 58), gs)
                }
            ),
            WidgetItem(
                title = getString(R.string.widget_quote_label),
                category = getString(R.string.cat_quotes_notes),
                keywords = "quote motivation fast last pain gain text",
                providerClass = QuoteWidget::class.java,
                widthDp = 160,
                heightDp = 160,
                previewBuilder = { gs ->
                    GlassRenderer.quoteCard(this, GlassRenderer.sizeFromDp(this, 160, 160), gs, Prefs.quoteIndex(this))
                }
            ),
            WidgetItem(
                title = getString(R.string.widget_note_label),
                category = getString(R.string.cat_quotes_notes),
                keywords = "note checklist memo tasks todo lines",
                providerClass = NoteWidget::class.java,
                widthDp = 260,
                heightDp = 140,
                previewBuilder = { gs ->
                    GlassRenderer.noteCard(this, GlassRenderer.sizeFromDp(this, 260, 140), gs, Prefs.noteText(this))
                },
                hasEditNote = true
            )
        )
    }

    private fun renderWidgetsCatalog() {
        widgetsContainer.removeAllViews()
        val gs = GlassStyle(
            blur = Prefs.globalBlur(this),
            tint = Prefs.globalFrost(this),
            corner = Prefs.globalCorner(this)
        )
        val filtered = buildWidgetCatalog().filter { item ->
            searchQuery.isEmpty() ||
                item.title.lowercase().contains(searchQuery) ||
                item.category.lowercase().contains(searchQuery) ||
                item.keywords.contains(searchQuery)
        }

        val grouped = filtered.groupBy { it.category }
        for ((category, items) in grouped) {
            val sectionCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_glass_card)
                setPadding(dp(16), dp(14), dp(16), dp(16))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(14) }
            }

            val catTitle = TextView(this).apply {
                text = category
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
                textSize = 13f
                letterSpacing = 0.12f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }
            sectionCard.addView(catTitle)

            for (item in items) {
                val itemRow = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(12) }
                }

                val preview = ImageView(this).apply {
                    setImageBitmap(item.previewBuilder(gs))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    adjustViewBounds = true
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(if (item.heightDp <= 70) 68 else 148)
                    )
                    setOnClickListener { pinWidget(item.providerClass) }
                }
                itemRow.addView(preview)

                val footer = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8) }
                }

                val label = TextView(this).apply {
                    text = item.title
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
                    textSize = 13f
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                footer.addView(label)

                if (item.hasEditNote) {
                    val editBtn = TextView(this).apply {
                        text = getString(R.string.btn_edit_note)
                        setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
                        textSize = 12f
                        background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_chip_dark)
                        setPadding(dp(12), dp(6), dp(12), dp(6))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(8) }
                        setOnClickListener { showNoteEditorDialog() }
                    }
                    footer.addView(editBtn)
                }

                val addBtn = TextView(this).apply {
                    text = getString(R.string.btn_add_widget)
                    setTextColor(Color.WHITE)
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_chip_selected)
                    setPadding(dp(14), dp(6), dp(14), dp(6))
                    setOnClickListener { pinWidget(item.providerClass) }
                }
                footer.addView(addBtn)

                itemRow.addView(footer)
                sectionCard.addView(itemRow)
            }

            widgetsContainer.addView(sectionCard)
        }
    }

    private fun renderDigitalClockPreview(gs: GlassStyle, accent: Int): Bitmap {
        val size = GlassRenderer.sizeFromDp(this, 260, 120)
        val bmp = GlassRenderer.glassCard(this, size, gs)
        val c = Canvas(bmp)
        val cx = bmp.width / 2f
        val cy = bmp.height / 2f
        val topP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            textAlign = Paint.Align.CENTER
            textSize = bmp.height * 0.14f
        }
        val timeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = bmp.height * 0.44f
        }
        val amP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = bmp.height * 0.14f
        }
        c.drawText("THU, 31 JAN", cx, cy - bmp.height * 0.22f, topP)
        c.drawText("02:30", cx, cy + bmp.height * 0.16f, timeP)
        c.drawText("AM", cx, cy + bmp.height * 0.36f, amP)
        return bmp
    }

    private fun renderAnalogPreviewWithHands(gs: GlassStyle): Bitmap {
        val size = GlassRenderer.sizeFromDp(this, 160, 160)
        val bmp = GlassRenderer.analogDialCard(this, size, gs)
        val c = Canvas(bmp)
        val cx = bmp.width / 2f
        val cy = bmp.height / 2f
        val r = minOf(cx, cy) * 0.56f
        val hourHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = maxOf(4f, r * 0.08f)
            strokeCap = Paint.Cap.ROUND
        }
        val minHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Prefs.accentColor(this@MainActivity)
            strokeWidth = maxOf(3f, r * 0.055f)
            strokeCap = Paint.Cap.ROUND
        }
        c.drawLine(cx, cy, cx + r * 0.52f, cy - r * 0.32f, hourHand)
        c.drawLine(cx, cy, cx + r * 0.15f, cy - r * 0.85f, minHand)
        c.drawCircle(cx, cy, r * 0.09f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        return bmp
    }

    private fun renderDatePreview(gs: GlassStyle, accent: Int): Bitmap {
        val size = GlassRenderer.sizeFromDp(this, 160, 160)
        val bmp = GlassRenderer.glassCard(this, size, gs)
        val c = Canvas(bmp)
        val cx = bmp.width / 2f
        val p1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = bmp.height * 0.13f
        }
        val p2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = bmp.height * 0.42f
        }
        val p3 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            textAlign = Paint.Align.CENTER
            textSize = bmp.height * 0.12f
        }
        c.drawText("THURSDAY", cx, bmp.height * 0.28f, p1)
        c.drawText("31", cx, bmp.height * 0.66f, p2)
        c.drawText("JANUARY 2026", cx, bmp.height * 0.84f, p3)
        return bmp
    }

    private fun pinWidget(cls: Class<*>) {
        val mgr = AppWidgetManager.getInstance(this)
        if (mgr.isRequestPinAppWidgetSupported) {
            Toast.makeText(this, R.string.widget_added_hint, Toast.LENGTH_SHORT).show()
            mgr.requestPinAppWidget(ComponentName(this, cls), null, null)
        } else {
            Toast.makeText(this, R.string.pin_unsupported, Toast.LENGTH_LONG).show()
        }
    }

    private fun showNoteEditorDialog() {
        val input = EditText(this).apply {
            setText(Prefs.noteText(this@MainActivity))
            hint = getString(R.string.note_dialog_hint)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            minLines = 4
            setPadding(dp(20), dp(14), dp(20), dp(14))
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.note_dialog_title)
            .setView(input)
            .setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_save) { _, _ ->
                Prefs.setNoteText(this, input.text.toString())
                WidgetUpdater.updateAll(this)
                renderWidgetsCatalog()
            }
            .show()
    }

    // ---------- TAB 2: WALLPAPERS & DEPTH STUDIO ----------

    private fun setupWallpapersTab() {
        btnPickPhoto.setOnClickListener {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        renderCategoryCircles()
        renderWallpapersGrid()
    }

    private fun renderCategoryCircles() {
        wpCategoriesRow.removeAllViews()
        for (cat in WallpaperCategory.entries) {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(16) }
                setOnClickListener {
                    selectedWpCategory = cat
                    renderCategoryCircles()
                    renderWallpapersGrid()
                }
            }

            val sample = WallpaperPresets.byCategory(cat).first()
            val circleSize = dp(60)
            val ring = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(circleSize, circleSize)
                setPadding(dp(3), dp(3), dp(3), dp(3))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#18181E"))
                    setStroke(
                        dp(2),
                        if (cat == selectedWpCategory) ContextCompat.getColor(this@MainActivity, R.color.accent_purple)
                        else ContextCompat.getColor(this@MainActivity, R.color.card_stroke)
                    )
                }
            }

            val thumbView = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(makeCircleThumb(WallpaperPresets.renderPreset(sample, 120, 120).first))
            }
            ring.addView(thumbView)
            col.addView(ring)

            val label = TextView(this).apply {
                text = cat.label
                textSize = 11f
                setTextColor(
                    ContextCompat.getColor(
                        this@MainActivity,
                        if (cat == selectedWpCategory) R.color.text_primary else R.color.text_secondary
                    )
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
            }
            col.addView(label)
            wpCategoriesRow.addView(col)
        }
    }

    private fun makeCircleThumb(src: Bitmap): Bitmap {
        val s = minOf(src.width, src.height)
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawCircle(s / 2f, s / 2f, s / 2f, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(src, (s - src.width) / 2f, (s - src.height) / 2f, p)
        src.recycle()
        return out
    }

    private fun renderWallpapersGrid() {
        wallpapersGrid.removeAllViews()
        val items = WallpaperPresets.byCategory(selectedWpCategory)
        val cols = if (selectedWpCategory == WallpaperCategory.DEPTH) 3 else 2
        val cardH = dp(if (cols == 3) 210 else 240)

        var idx = 0
        while (idx < items.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
            for (c in 0 until cols) {
                val preset = items.getOrNull(idx + c)
                if (preset == null) {
                    val spacer = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, cardH, 1f)
                    }
                    row.addView(spacer)
                    continue
                }
                val card = FrameLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, cardH, 1f).apply {
                        if (c < cols - 1) marginEnd = dp(10)
                    }
                    background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_glass_card)
                    clipToOutline = true
                    setOnClickListener {
                        startActivity(
                            Intent(this@MainActivity, DepthStudioActivity::class.java)
                                .putExtra(DepthStudioActivity.EXTRA_PRESET_ID, preset.id)
                        )
                    }
                }
                val img = ImageView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                card.addView(img)
                row.addView(card)

                Thread {
                    val bmp = WallpaperPresets.renderThumbnail(preset, 270, 560)
                    runOnUiThread { img.setImageBitmap(bmp) }
                }.start()
            }
            wallpapersGrid.addView(row)
            idx += cols
        }
    }

    private fun refreshWallpaperStatus() {
        if (WallpaperStore.hasWallpaper(this)) {
            wpStatus.setText(
                if (WallpaperStore.hasCutout(this)) R.string.status_ready_depth
                else R.string.status_ready_flat
            )
        } else {
            wpStatus.setText(R.string.status_ready_depth)
        }
    }

    private fun processCustomPhoto(uri: Uri) {
        wpProgress.visibility = View.VISIBLE
        btnPickPhoto.isEnabled = false
        wpStatus.setText(R.string.status_processing)

        Thread {
            val bg = try {
                WallpaperStore.decodeAndFit(this, uri)
            } catch (_: Exception) {
                null
            }
            runOnUiThread {
                if (bg == null) {
                    wpProgress.visibility = View.GONE
                    btnPickPhoto.isEnabled = true
                    wpStatus.setText(R.string.status_failed)
                    return@runOnUiThread
                }
                SubjectCutout.extract(bg) { fg ->
                    Thread {
                        WallpaperStore.save(this, bg, fg)
                        runOnUiThread {
                            wpProgress.visibility = View.GONE
                            btnPickPhoto.isEnabled = true
                            refreshWallpaperStatus()
                            WidgetUpdater.updateAll(this)
                            startActivity(Intent(this, DepthStudioActivity::class.java))
                        }
                    }.start()
                }
            }
        }.start()
    }

    // ---------- TAB 3: SETTINGS ----------

    private fun setupSettingsTab() {
        loadSettingsIntoViews()

        findViewById<MaterialButton>(R.id.btn_settings_reset).setOnClickListener {
            Prefs.resetGlobalSettings(this)
            loadSettingsIntoViews()
            WidgetUpdater.updateAll(this)
            renderWidgetsCatalog()
            Toast.makeText(this, R.string.settings_reset, Toast.LENGTH_SHORT).show()
        }

        findViewById<MaterialButton>(R.id.btn_settings_save).setOnClickListener {
            Prefs.setRealtimeUpdates(this, switchRealtime.isChecked)
            Prefs.setTransparentColor(this, switchTransparent.isChecked)
            Prefs.setAccentColor(this, selectedAccent)
            Prefs.setGlobalBlur(this, seekGlobalBlur.progress)
            Prefs.setGlobalFrost(this, seekGlobalFrost.progress)
            Prefs.setGlobalCorner(this, seekGlobalCorner.progress)
            WidgetUpdater.updateAll(this)
            renderWidgetsCatalog()
            Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSettingsIntoViews() {
        switchRealtime.isChecked = Prefs.realtimeUpdates(this)
        switchTransparent.isChecked = Prefs.transparentColor(this)
        selectedAccent = Prefs.accentColor(this)
        seekGlobalBlur.progress = Prefs.globalBlur(this)
        seekGlobalFrost.progress = Prefs.globalFrost(this)
        seekGlobalCorner.progress = Prefs.globalCorner(this)
        renderAccentSwatches()
    }

    private fun renderAccentSwatches() {
        settingsSwatchesRow.removeAllViews()
        for (color in Prefs.ACCENT_PALETTE) {
            val isSel = color == selectedAccent
            val swatch = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                    marginEnd = dp(10)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    if (isSel) setStroke(dp(3), Color.WHITE)
                    else setStroke(dp(1), Color.parseColor("#44FFFFFF"))
                }
                setOnClickListener {
                    selectedAccent = color
                    renderAccentSwatches()
                }
            }
            settingsSwatchesRow.addView(swatch)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
