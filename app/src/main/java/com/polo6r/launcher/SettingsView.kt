package com.polo6r.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread
import kotlin.math.cos
import kotlin.math.sin

enum class SettingsTab {
    VEHICLES,
    ROAD,
    BACKGROUND,
    ICONS,
    THEME_COLORS,
    SPEEDOMETER,
    PRAYER_LOCATION,
    LANGUAGE,
    GPS,
    LIGHTS,
    SYSTEM_MEDIA
}

class SettingsView(
    context: Context,
    private val prefs: LauncherPrefs,
    private val mediaHelper: MediaControlHelper,
    private val onBack: () -> Unit,
    private val onConfigChanged: () -> Unit,
    private val onSystemAction: (String) -> Unit
) : LinearLayout(context) {

    private var theme: DashboardTheme = DashboardThemes.fromId(prefs.selectedThemeId)
        .withEffectiveIconPack(prefs.selectedIconPackId)
    private var lang: AppLanguage = AppLanguage.fromCode(prefs.selectedLanguageCode)
    private val textPrimary = Color.rgb(241, 245, 249)
    private val textMuted = Color.rgb(148, 163, 184)
    private val statusGreen = Color.rgb(52, 211, 153)

    private var activeTab = SettingsTab.VEHICLES
    private var selectedCategory = "Tous"
    private var cityFilter = ""
    private var wikiSearchQuery = "night highway"
    private var wikiResults: List<OnlineWallpaper> = emptyList()
    private var isSearchingWiki = false
    private var downloadingUrl: String? = null

    private val sidebar: LinearLayout
    private val sidebarTitle: TextView
    private val themeGroupLabel: TextView
    private val optionsGroupLabel: TextView
    private val sidebarDivider: View
    private val sidebarButtons = mutableMapOf<SettingsTab, TextView>()
    private val backBtn: TextView
    private val sysBtn: TextView
    private val contentContainer: LinearLayout
    private val contentScroll: ScrollView
    private val loadedThumbs = mutableListOf<Bitmap>()

    private var liveGpsSummary = "En attente du GPS..."
    private var liveGpsOk = false
    private var liveHeadlightsOn = false
    private var liveLeftBlinker = false
    private var liveRightBlinker = false

    init {
        orientation = HORIZONTAL
        setBackgroundColor(theme.bgBase)
        isClickable = true
        isFocusable = true

        sidebar = LinearLayout(context).apply {
            orientation = VERTICAL
            setBackgroundColor(theme.bgTop)
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        addView(sidebar, LayoutParams(dp(258), LayoutParams.MATCH_PARENT))

        backBtn = makePillButton(AppStrings.backToDashboard(lang), active = true) {
            contentContainer.removeAllViews()
            releaseThumbs()
            onBack()
        }
        sidebar.addView(backBtn, LayoutParams(LayoutParams.MATCH_PARENT, dp(46)).apply {
            bottomMargin = dp(12)
        })

        sidebarTitle = TextView(context).apply {
            text = AppStrings.settingsTitle(lang)
            setTextColor(textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), 0, 0, dp(6))
        }
        sidebar.addView(sidebarTitle)

        val sidebarScroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false }
        val navList = LinearLayout(context).apply { orientation = VERTICAL }

        sidebarButtons[SettingsTab.VEHICLES] = makeTabButton(AppStrings.tabVehicles(lang)) {
            switchTab(SettingsTab.VEHICLES)
        }
        navList.addView(sidebarButtons[SettingsTab.VEHICLES], LayoutParams(LayoutParams.MATCH_PARENT, dp(44)).apply {
            bottomMargin = dp(8)
        })

        themeGroupLabel = makeSidebarGroupLabel(AppStrings.settingsGroupTheme(lang))
        navList.addView(themeGroupLabel)

        val themeTabs = listOf(
            SettingsTab.ROAD to AppStrings.tabRoad(lang),
            SettingsTab.BACKGROUND to AppStrings.tabBackground(lang),
            SettingsTab.ICONS to AppStrings.tabIcons(lang),
            SettingsTab.THEME_COLORS to AppStrings.tabThemeColors(lang),
            SettingsTab.SPEEDOMETER to AppStrings.tabSpeedometer(lang)
        )
        for ((tab, title) in themeTabs) {
            val btn = makeTabButton(title) { switchTab(tab) }
            sidebarButtons[tab] = btn
            navList.addView(btn, LayoutParams(LayoutParams.MATCH_PARENT, dp(42)).apply {
                bottomMargin = dp(5)
            })
        }

        optionsGroupLabel = makeSidebarGroupLabel(AppStrings.settingsGroupOptions(lang))
        navList.addView(optionsGroupLabel)

        val otherTabs = listOf(
            SettingsTab.PRAYER_LOCATION to AppStrings.tabPrayer(lang),
            SettingsTab.LANGUAGE to AppStrings.tabLanguage(lang),
            SettingsTab.GPS to AppStrings.tabGpsOnly(lang),
            SettingsTab.LIGHTS to AppStrings.tabLights(lang),
            SettingsTab.SYSTEM_MEDIA to AppStrings.tabSystem(lang)
        )
        for ((tab, title) in otherTabs) {
            val btn = makeTabButton(title) { switchTab(tab) }
            sidebarButtons[tab] = btn
            navList.addView(btn, LayoutParams(LayoutParams.MATCH_PARENT, dp(42)).apply {
                bottomMargin = dp(5)
            })
        }

        sidebarScroll.addView(navList, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        sidebar.addView(sidebarScroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
            bottomMargin = dp(8)
        })

        sysBtn = makePillButton("⚙  Android", active = false) {
            onSystemAction("system_settings")
        }
        sidebar.addView(sysBtn, LayoutParams(LayoutParams.MATCH_PARENT, dp(44)))

        sidebarDivider = View(context).apply { setBackgroundColor(theme.borderSubtle) }
        addView(sidebarDivider, LayoutParams(dp(1), LayoutParams.MATCH_PARENT))

        contentScroll = ScrollView(context).apply { isFillViewport = true }
        contentContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(24), dp(18), dp(24), dp(28))
        }
        contentScroll.addView(contentContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(contentScroll, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        renderTab()
    }

    fun openTab(tab: SettingsTab) {
        activeTab = tab
        contentScroll.scrollTo(0, 0)
        renderTab()
    }

    fun releaseViewsAndThumbs() {
        contentContainer.removeAllViews()
        releaseThumbs()
    }

    fun refreshCurrentTab() {
        if (visibility == VISIBLE) renderTab()
    }

    fun updateGpsDiagnostics(summary: String, ok: Boolean) {
        liveGpsSummary = summary
        liveGpsOk = ok
        if (visibility == VISIBLE && activeTab == SettingsTab.GPS) {
            renderTab()
        }
    }

    fun updateHeadlightStatus(on: Boolean) {
        liveHeadlightsOn = on
        if (visibility == VISIBLE && activeTab == SettingsTab.LIGHTS) {
            renderTab()
        }
    }

    fun updateTurnSignalStatus(left: Boolean, right: Boolean) {
        liveLeftBlinker = left
        liveRightBlinker = right
        if (visibility == VISIBLE && activeTab == SettingsTab.LIGHTS) {
            renderTab()
        }
    }

    private fun switchTab(tab: SettingsTab) {
        if (activeTab == tab) return
        activeTab = tab
        contentScroll.scrollTo(0, 0)
        renderTab()
    }

    private fun applyThemeAndLangToShell() {
        theme = DashboardThemes.fromId(prefs.selectedThemeId)
            .withEffectiveIconPack(prefs.selectedIconPackId)
        lang = AppLanguage.fromCode(prefs.selectedLanguageCode)

        setBackgroundColor(theme.bgBase)
        sidebar.setBackgroundColor(theme.bgTop)
        sidebarDivider.setBackgroundColor(theme.borderSubtle)
        sidebarTitle.text = AppStrings.settingsTitle(lang)
        themeGroupLabel.text = AppStrings.settingsGroupTheme(lang)
        themeGroupLabel.setTextColor(theme.accent)
        optionsGroupLabel.text = AppStrings.settingsGroupOptions(lang)
        optionsGroupLabel.setTextColor(theme.accent)
        backBtn.text = AppStrings.backToDashboard(lang)
        backBtn.background = roundedBox(theme.cardActive, theme.accent, 14f, 1.5f)
        backBtn.setTextColor(theme.accent)
        sysBtn.background = roundedBox(theme.cardInner, theme.borderSubtle, 14f, 1f)

        sidebarButtons[SettingsTab.VEHICLES]?.text = AppStrings.tabVehicles(lang)
        sidebarButtons[SettingsTab.ROAD]?.text = AppStrings.tabRoad(lang)
        sidebarButtons[SettingsTab.BACKGROUND]?.text = AppStrings.tabBackground(lang)
        sidebarButtons[SettingsTab.ICONS]?.text = AppStrings.tabIcons(lang)
        sidebarButtons[SettingsTab.THEME_COLORS]?.text = AppStrings.tabThemeColors(lang)
        sidebarButtons[SettingsTab.SPEEDOMETER]?.text = AppStrings.tabSpeedometer(lang)
        sidebarButtons[SettingsTab.PRAYER_LOCATION]?.text = AppStrings.tabPrayer(lang)
        sidebarButtons[SettingsTab.LANGUAGE]?.text = AppStrings.tabLanguage(lang)
        sidebarButtons[SettingsTab.GPS]?.text = AppStrings.tabGpsOnly(lang)
        sidebarButtons[SettingsTab.LIGHTS]?.text = AppStrings.tabLights(lang)
        sidebarButtons[SettingsTab.SYSTEM_MEDIA]?.text = AppStrings.tabSystem(lang)
    }

    private fun renderTab() {
        applyThemeAndLangToShell()
        contentContainer.removeAllViews()
        releaseThumbs()

        sidebarButtons.forEach { (tab, view) ->
            val selected = tab == activeTab
            view.background = roundedBox(
                if (selected) theme.cardActive else Color.TRANSPARENT,
                if (selected) theme.accent else theme.borderSubtle,
                12f
            )
            view.setTextColor(if (selected) theme.accent else textPrimary)
        }

        when (activeTab) {
            SettingsTab.VEHICLES -> renderVehiclesTab()
            SettingsTab.ROAD -> renderRoadTab()
            SettingsTab.BACKGROUND -> renderBackgroundTab()
            SettingsTab.ICONS -> renderIconsTab()
            SettingsTab.THEME_COLORS -> renderThemeColorsTab()
            SettingsTab.SPEEDOMETER -> renderSpeedometerTab()
            SettingsTab.PRAYER_LOCATION -> renderPrayerLocationTab()
            SettingsTab.LANGUAGE -> renderLanguageTab()
            SettingsTab.GPS -> renderGpsTab()
            SettingsTab.LIGHTS -> renderLightsTab()
            SettingsTab.SYSTEM_MEDIA -> renderSystemMediaTab()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // 1. VEHICLES (All VW cars + other brands + paint color)
    // ---------------------------------------------------------------------------------------------
    private fun renderVehiclesTab() {
        val totalCount = VehicleCatalog.vehicles.size
        contentContainer.addView(
            makeSectionHeader(
                "Voitures & Couleur carrosserie ($totalCount modèles)",
                "Volkswagen, Fiat, Renault, Peugeot, Audi, Mercedes, Hyundai, SEAT & BMW"
            )
        )

        contentContainer.addView(makeSubLabel("Couleur du véhicule"))
        val colorScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        val colorRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        val currentColor = CarPaintColor.fromId(prefs.selectedCarColorId)

        for (paintColor in CarPaintColor.entries) {
            val selected = paintColor == currentColor
            val item = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(6), dp(12), dp(6))
                background = roundedBox(
                    if (selected) theme.cardActive else theme.cardInner,
                    if (selected) theme.accent else theme.borderSubtle,
                    18f,
                    if (selected) 1.5f else 1f
                )
                setOnClickListener {
                    prefs.selectedCarColorId = paintColor.id
                    onConfigChanged()
                    renderTab()
                }
            }
            val dot = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(paintColor.swatchColor)
                    setStroke(dp(1), Color.WHITE)
                }
            }
            item.addView(dot, LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(8) })
            item.addView(TextView(context).apply {
                text = paintColor.label
                setTextColor(if (selected) theme.accent else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.DEFAULT_BOLD
            })
            colorRow.addView(item, LayoutParams(LayoutParams.WRAP_CONTENT, dp(42)).apply {
                rightMargin = dp(8)
            })
        }
        colorScroll.addView(colorRow)
        contentContainer.addView(colorScroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(16)
        })

        val chipScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        val chipRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        for (cat in VehicleCatalog.categories) {
            val selected = cat == selectedCategory
            val count = if (cat == "Tous") {
                VehicleCatalog.vehicles.size
            } else {
                VehicleCatalog.vehicles.count { it.category == cat }
            }
            val chip = TextView(context).apply {
                text = "$cat ($count)"
                setTextColor(if (selected) Color.rgb(3, 8, 20) else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(8), dp(16), dp(8))
                background = roundedBox(
                    if (selected) theme.accent else theme.cardInner,
                    if (selected) theme.accent else theme.borderSubtle,
                    20f
                )
                setOnClickListener {
                    selectedCategory = cat
                    renderTab()
                }
            }
            chipRow.addView(chip, LayoutParams(LayoutParams.WRAP_CONTENT, dp(42)).apply {
                rightMargin = dp(10)
            })
        }
        chipScroll.addView(chipRow)
        contentContainer.addView(chipScroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(14)
        })

        val filtered = if (selectedCategory == "Tous") {
            VehicleCatalog.vehicles
        } else {
            VehicleCatalog.vehicles.filter { it.category == selectedCategory }
        }

        val currentId = prefs.selectedVehicleId
        val grid = GridLayout(context).apply { columnCount = 3 }

        for (vehicle in filtered) {
            val isSelected = vehicle.id == currentId
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = roundedBox(
                    if (isSelected) theme.cardActive else theme.cardInner,
                    if (isSelected) theme.accent else theme.borderSubtle,
                    16f,
                    if (isSelected) 2f else 1f
                )
                setOnClickListener {
                    prefs.selectedVehicleId = vehicle.id
                    onConfigChanged()
                    renderTab()
                }
            }

            val thumb = ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = vehicle.fullTitle
                val bmp = decodeThumbnail(vehicle.drawableResId)
                if (bmp != null) {
                    if (isSelected && currentColor != CarPaintColor.ORIGINAL) {
                        val tinted = CarColorProcessor.applyPaintColor(bmp, currentColor)
                        if (tinted !== bmp) loadedThumbs.add(tinted)
                        setImageBitmap(tinted)
                    } else {
                        setImageBitmap(bmp)
                    }
                }
            }
            card.addView(thumb, LayoutParams(LayoutParams.MATCH_PARENT, dp(108)).apply {
                bottomMargin = dp(8)
            })

            card.addView(TextView(context).apply {
                text = vehicle.brand
                setTextColor(theme.accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
            })

            card.addView(TextView(context).apply {
                text = vehicle.modelName + if (isSelected) "  ✓" else ""
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = Typeface.DEFAULT_BOLD
            })

            card.addView(TextView(context).apply {
                text = vehicle.subtitle
                setTextColor(textMuted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            })

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            grid.addView(card, params)
        }

        contentContainer.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // 2. ROAD SCENES
    // ---------------------------------------------------------------------------------------------
    private fun renderRoadTab() {
        contentContainer.addView(
            makeSectionHeader(
                "Route & Paysages (${RoadStyle.entries.size} scènes)",
                "Choisissez le décor routier derrière votre véhicule en mouvement"
            )
        )

        val roadGrid = GridLayout(context).apply { columnCount = 3 }
        val activeRoad = RoadStyle.fromId(prefs.selectedRoadStyleId)
        for (rs in RoadStyle.entries) {
            val selected = rs == activeRoad
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(10), dp(10), dp(10), dp(10))
                background = roundedBox(
                    if (selected) theme.cardActive else theme.cardInner,
                    if (selected) theme.accent else theme.borderSubtle,
                    14f,
                    if (selected) 2f else 1f
                )
                setOnClickListener {
                    prefs.selectedRoadStyleId = rs.id
                    onConfigChanged()
                    renderTab()
                }
            }

            if (rs.backdropResId != null) {
                val preview = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    contentDescription = rs.label(lang)
                    decodeThumbnail(rs.backdropResId, sample = 2)?.let { setImageBitmap(it) }
                }
                card.addView(preview, LayoutParams(LayoutParams.MATCH_PARENT, dp(88)).apply {
                    bottomMargin = dp(8)
                })
            } else {
                val digitalPreview = View(context).apply {
                    background = roundedBox(rs.asphaltBottom, rs.centerMarkColor, 10f, 1.5f)
                }
                card.addView(digitalPreview, LayoutParams(LayoutParams.MATCH_PARENT, dp(88)).apply {
                    bottomMargin = dp(8)
                })
            }

            card.addView(TextView(context).apply {
                text = rs.label(lang) + if (selected) "  ✓" else ""
                setTextColor(if (selected) theme.accent else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.DEFAULT_BOLD
            })

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            roadGrid.addView(card, params)
        }
        contentContainer.addView(roadGrid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // 3. BACKGROUND WALLPAPERS
    // ---------------------------------------------------------------------------------------------
    private fun renderBackgroundTab() {
        contentContainer.addView(
            makeSectionHeader(
                "Arrière-plan (Fonds d’écran)",
                "Personnalisez le fond général du tableau de bord, l’assombrissement ou importez depuis la galerie"
            )
        )

        val statusCard = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedBox(theme.cardActive, theme.accent, 14f, 1.5f)
        }
        statusCard.addView(TextView(context).apply {
            val activeDesc = if (prefs.backgroundMode == BackgroundMode.DEFAULT_COCKPIT) {
                "Fond actif : Couleur du thème (${theme.name})"
            } else {
                "Fond actif : ${prefs.backgroundTitle} (enregistré localement)"
            }
            text = activeDesc
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
        })
        contentContainer.addView(statusCard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        })

        val actionRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        val defaultBtn = makePillButton("↺  Fond du thème par défaut", prefs.backgroundMode == BackgroundMode.DEFAULT_COCKPIT) {
            prefs.backgroundMode = BackgroundMode.DEFAULT_COCKPIT
            prefs.backgroundTitle = "Cockpit"
            BackgroundManager.clearSavedBackground(context)
            onConfigChanged()
            renderTab()
        }
        val galleryBtn = makePillButton("📁  Choisir depuis la galerie", false) {
            onSystemAction("pick_background_gallery")
        }
        actionRow.addView(defaultBtn, LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(10) })
        actionRow.addView(galleryBtn, LayoutParams(0, dp(48), 1f))
        contentContainer.addView(actionRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(10)
        })

        val mixActive = prefs.mixRoadWithBackground
        val mixBtn = makePillButton(
            if (mixActive) "🛣  Panorama unique : Route fusionnée à l’arrière-plan ✓"
            else "🛣  Panorama unique : Désactivé (Route encadrée)",
            mixActive
        ) {
            prefs.mixRoadWithBackground = !prefs.mixRoadWithBackground
            onConfigChanged()
            renderTab()
        }
        contentContainer.addView(mixBtn, LayoutParams(LayoutParams.MATCH_PARENT, dp(46)).apply {
            bottomMargin = dp(14)
        })

        val dimRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dimPct = ((prefs.backgroundDimAlpha / 255f) * 100).toInt()
        dimRow.addView(TextView(context).apply {
            text = "Assombrissement lisibilité : $dimPct%"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        dimRow.addView(makePillButton("Plus clair (−)", false) {
            prefs.backgroundDimAlpha -= 25
            onConfigChanged()
            renderTab()
        }, LayoutParams(dp(140), dp(44)).apply { rightMargin = dp(10) })

        dimRow.addView(makePillButton("Plus sombre (+)", false) {
            prefs.backgroundDimAlpha += 25
            onConfigChanged()
            renderTab()
        }, LayoutParams(dp(140), dp(44)))
        contentContainer.addView(dimRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(18)
        })

        contentContainer.addView(makeSubLabel("Fonds HD intégrés hors-ligne (${BackgroundManager.builtInWallpapers.size} scènes)"))
        val builtInGrid = GridLayout(context).apply { columnCount = 3 }
        for (wp in BackgroundManager.builtInWallpapers) {
            val isCurrent = prefs.backgroundMode == BackgroundMode.CUSTOM_IMAGE && prefs.backgroundTitle == wp.title
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = roundedBox(
                    if (isCurrent) theme.cardActive else theme.cardInner,
                    if (isCurrent) theme.accent else theme.borderSubtle,
                    12f,
                    if (isCurrent) 2f else 1f
                )
                setOnClickListener {
                    applyBuiltInWallpaper(wp)
                }
            }
            val thumb = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = wp.title
                decodeThumbnail(wp.drawableResId, sample = 2)?.let { setImageBitmap(it) }
            }
            card.addView(thumb, LayoutParams(LayoutParams.MATCH_PARENT, dp(64)).apply {
                bottomMargin = dp(5)
            })
            card.addView(TextView(context).apply {
                text = wp.title + if (isCurrent) "  ✓" else ""
                setTextColor(if (isCurrent) theme.accent else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
            })
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            builtInGrid.addView(card, params)
        }
        contentContainer.addView(builtInGrid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(18)
        })

        contentContainer.addView(makeSubLabel("Fonds gratuits prêts à télécharger (${BackgroundManager.curatedFreeWallpapers.size} scènes HD)"))
        val presetGrid = GridLayout(context).apply { columnCount = 2 }
        for (wp in BackgroundManager.curatedFreeWallpapers) {
            val isLoading = downloadingUrl == wp.imageUrl
            val isCurrent = prefs.backgroundMode == BackgroundMode.CUSTOM_IMAGE && prefs.backgroundTitle == wp.title
            val label = if (isLoading) "Téléchargement..." else if (isCurrent) "${wp.title}  ✓" else wp.title
            val btn = makePillButton(label, isCurrent) {
                downloadAndApplyWallpaper(wp)
            }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(46)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            presetGrid.addView(btn, params)
        }
        contentContainer.addView(presetGrid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(18)
        })

        contentContainer.addView(makeSubLabel("Rechercher des images libres (Wikimedia Commons)"))
        val searchRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        val searchInput = EditText(context).apply {
            hint = "Mot-clé (ex: night road, volkswagen, mountains, mosque...)"
            setHintTextColor(textMuted)
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setText(wikiSearchQuery)
            setSelection(wikiSearchQuery.length)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundedBox(theme.cardInner, theme.borderSubtle, 12f)
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    wikiSearchQuery = s?.toString() ?: ""
                }
            })
        }
        searchRow.addView(searchInput, LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(10) })
        searchRow.addView(makePillButton(if (isSearchingWiki) "Recherche..." else "Rechercher", true) {
            searchFreeWallpapers()
        }, LayoutParams(dp(150), dp(48)))
        contentContainer.addView(searchRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        })

        if (wikiResults.isNotEmpty()) {
            val resGrid = GridLayout(context).apply { columnCount = 2 }
            for (wp in wikiResults) {
                val isLoading = downloadingUrl == wp.imageUrl
                val btn = makePillButton(
                    if (isLoading) "Téléchargement..." else wp.title,
                    prefs.backgroundMode == BackgroundMode.CUSTOM_IMAGE && prefs.backgroundTitle == wp.title
                ) {
                    downloadAndApplyWallpaper(wp)
                }
                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(46)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(5), dp(5), dp(5), dp(5))
                }
                resGrid.addView(btn, params)
            }
            contentContainer.addView(resGrid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    // ---------------------------------------------------------------------------------------------
    // 4. ICONS (Independent Icon Pack selector with live 6-icon strip preview)
    // ---------------------------------------------------------------------------------------------
    private fun renderIconsTab() {
        contentContainer.addView(
            makeSectionHeader(
                "Packs d’icônes (${IconPackStyle.entries.size} styles)",
                "Choisissez votre style d’icônes indépendamment des couleurs du thème"
            )
        )

        val baseTheme = DashboardThemes.fromId(prefs.selectedThemeId)
        val activePackId = prefs.selectedIconPackId
        val followTheme = activePackId == "THEME_DEFAULT"

        // Option: Follow active theme's default icon style
        val followCard = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedBox(
                if (followTheme) theme.cardActive else theme.cardInner,
                if (followTheme) theme.accent else theme.borderSubtle,
                14f,
                if (followTheme) 2f else 1f
            )
            setOnClickListener {
                prefs.selectedIconPackId = "THEME_DEFAULT"
                onConfigChanged()
                renderTab()
            }
        }
        followCard.addView(TextView(context).apply {
            text = "Automatique (suivre le thème : ${baseTheme.iconStyle.label(lang)})" + if (followTheme) "  ✓" else ""
            setTextColor(if (followTheme) theme.accent else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
        })
        contentContainer.addView(followCard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(14)
        })

        val grid = GridLayout(context).apply { columnCount = 2 }
        for (pack in IconPackStyle.entries) {
            val active = activePackId == pack.name
            val previewTheme = baseTheme.copy(iconStyle = pack)
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = roundedBox(
                    if (active) theme.cardActive else theme.cardInner,
                    if (active) theme.accent else theme.borderSubtle,
                    14f,
                    if (active) 2f else 1f
                )
                setOnClickListener {
                    prefs.selectedIconPackId = pack.name
                    onConfigChanged()
                    renderTab()
                }
            }
            card.addView(TextView(context).apply {
                text = pack.label(lang) + if (active) "  ✓" else ""
                setTextColor(if (active) theme.accent else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, 0, 0, dp(8))
            })

            val iconStrip = object : View(context) {
                override fun onDraw(canvas: Canvas) {
                    super.onDraw(canvas)
                    val sampleIcons = listOf(
                        DashboardIconType.APPS,
                        DashboardIconType.MAPS,
                        DashboardIconType.PHONE,
                        DashboardIconType.MUSIC,
                        DashboardIconType.SYSTEM,
                        DashboardIconType.SETTINGS
                    )
                    val iconSize = dp(28).toFloat()
                    val step = width.toFloat() / sampleIcons.size
                    sampleIcons.forEachIndexed { idx, iconType ->
                        DashboardIconRenderer.drawThemedIcon(
                            c = canvas,
                            type = iconType,
                            cx = step * idx + step * 0.5f,
                            cy = height * 0.5f,
                            size = iconSize,
                            theme = previewTheme,
                            active = (idx == 1)
                        )
                    }
                }
            }
            card.addView(iconStrip, LayoutParams(LayoutParams.MATCH_PARENT, dp(40)))

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            grid.addView(card, params)
        }
        contentContainer.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // 5. THEME COLORS (16 Cockpit Color Themes)
    // ---------------------------------------------------------------------------------------------
    private fun renderThemeColorsTab() {
        contentContainer.addView(
            makeSectionHeader(
                "Couleurs du thème (${DashboardThemes.themes.size} palettes)",
                "Personnalisez les couleurs du cockpit, des cartes, des bordures et des jauges"
            )
        )

        val activeThemeId = prefs.selectedThemeId
        val themeGrid = GridLayout(context).apply { columnCount = 3 }
        for (t in DashboardThemes.themes) {
            val active = t.id == activeThemeId
            val effectivePreviewTheme = t.withEffectiveIconPack(prefs.selectedIconPackId)
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = roundedBox(
                    t.cardInner,
                    if (active) t.accent else t.borderSubtle,
                    14f,
                    if (active) 2f else 1f
                )
                setOnClickListener {
                    prefs.selectedThemeId = t.id
                    onConfigChanged()
                    renderTab()
                }
            }
            val topRow = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val swatch1 = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(t.accent)
                    setStroke(dp(1), Color.WHITE)
                }
            }
            val swatch2 = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(t.secondaryAccent)
                    setStroke(dp(1), Color.WHITE)
                }
            }
            topRow.addView(swatch1, LayoutParams(dp(15), dp(15)).apply { rightMargin = dp(4) })
            topRow.addView(swatch2, LayoutParams(dp(13), dp(13)).apply { rightMargin = dp(8) })
            topRow.addView(TextView(context).apply {
                text = t.name + if (active) "  ✓" else ""
                setTextColor(if (active) t.accent else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.DEFAULT_BOLD
            })
            card.addView(topRow)
            card.addView(TextView(context).apply {
                text = t.subtitle
                setTextColor(textMuted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setPadding(0, dp(3), 0, dp(6))
            })

            val iconPreviewStrip = object : View(context) {
                override fun onDraw(canvas: Canvas) {
                    super.onDraw(canvas)
                    val sampleIcons = listOf(
                        DashboardIconType.MAPS,
                        DashboardIconType.MUSIC,
                        DashboardIconType.PHONE,
                        DashboardIconType.SETTINGS
                    )
                    val iconSize = dp(24).toFloat()
                    val step = width.toFloat() / sampleIcons.size
                    sampleIcons.forEachIndexed { idx, iconType ->
                        DashboardIconRenderer.drawThemedIcon(
                            c = canvas,
                            type = iconType,
                            cx = step * idx + step * 0.5f,
                            cy = height * 0.5f,
                            size = iconSize,
                            theme = effectivePreviewTheme,
                            active = (idx == 0)
                        )
                    }
                }
            }
            card.addView(iconPreviewStrip, LayoutParams(LayoutParams.MATCH_PARENT, dp(32)))

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            themeGrid.addView(card, params)
        }
        contentContainer.addView(themeGrid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // 6. SPEEDOMETER COUNTERS + UNIT
    // ---------------------------------------------------------------------------------------------
    private fun renderSpeedometerTab() {
        contentContainer.addView(
            makeSectionHeader(
                "Compteur de vitesse (${SpeedometerStyle.entries.size} styles)",
                "Choisissez votre style de compteur (aiguille, HUD, sport, chrono) ou masquez-le"
            )
        )

        contentContainer.addView(makeSubLabel("Unité de vitesse"))
        val unitRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        unitRow.addView(makePillButton("km/h", prefs.speedUnit == SpeedUnit.KMH) {
            prefs.speedUnit = SpeedUnit.KMH
            onConfigChanged()
            renderTab()
        }, LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(10) })
        unitRow.addView(makePillButton("mph", prefs.speedUnit == SpeedUnit.MPH) {
            prefs.speedUnit = SpeedUnit.MPH
            onConfigChanged()
            renderTab()
        }, LayoutParams(0, dp(46), 1f))
        contentContainer.addView(unitRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(18)
        })

        contentContainer.addView(makeSubLabel("Thème du compteur (Aperçu visuel)"))
        val speedoGrid = GridLayout(context).apply { columnCount = 3 }
        val activeSpeedo = SpeedometerStyle.fromId(prefs.selectedSpeedometerStyleId)
        for (sp in SpeedometerStyle.entries) {
            val active = sp == activeSpeedo
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(10), dp(10), dp(10), dp(10))
                background = roundedBox(
                    if (active) theme.cardActive else theme.cardInner,
                    if (active) theme.accent else theme.borderSubtle,
                    14f,
                    if (active) 2f else 1f
                )
                setOnClickListener {
                    prefs.selectedSpeedometerStyleId = sp.id
                    onConfigChanged()
                    renderTab()
                }
            }
            val miniPreview = object : View(context) {
                private val mp = Paint(Paint.ANTI_ALIAS_FLAG)
                private val mRect = RectF()
                private val mPath = Path()
                override fun onDraw(canvas: Canvas) {
                    super.onDraw(canvas)
                    drawSpeedometerMiniature(
                        c = canvas,
                        w = width.toFloat(),
                        h = height.toFloat(),
                        style = sp,
                        p = mp,
                        rect = mRect,
                        path = mPath
                    )
                }
            }
            card.addView(miniPreview, LayoutParams(LayoutParams.MATCH_PARENT, dp(86)).apply {
                bottomMargin = dp(8)
            })
            card.addView(TextView(context).apply {
                text = sp.label(lang) + if (active) "  ✓" else ""
                setTextColor(if (active) theme.accent else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
            })
            card.addView(TextView(context).apply {
                text = sp.subtitle(lang)
                setTextColor(textMuted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setPadding(0, dp(2), 0, 0)
                maxLines = 1
            })
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            speedoGrid.addView(card, params)
        }
        contentContainer.addView(speedoGrid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // 7. PRAYER & CITY
    // ---------------------------------------------------------------------------------------------
    private fun renderPrayerLocationTab() {
        val loc = prefs.savedLocation
        val method = PrayerMethod.fromId(prefs.prayerMethodId)
        val schedule = PrayerTimesCalculator.calculate(
            loc.latitude, loc.longitude, loc.timeZoneId, method, prefs.useHanafiAsr, lang = lang
        )

        contentContainer.addView(makeSectionHeader("Horaires de prière & Ville", "Calcul astronomique hors-ligne selon votre ville et méthode"))

        val previewCard = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = roundedBox(theme.cardActive, theme.accent, 16f, 1.5f)
        }
        previewCard.addView(TextView(context).apply {
            val modeLabel = if (prefs.locationMode == LocationMode.AUTO_GPS) "GPS Auto" else "Ville Manuelle"
            text = "📍 ${loc.cityName} (${loc.countryName})  •  $modeLabel  •  ${schedule.nextPrayerName} : ${schedule.nextPrayerTime}"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
        })
        previewCard.addView(TextView(context).apply {
            text = "Fajr ${schedule.fajr.timeText}   |   Dhuhr ${schedule.dhuhr.timeText}   |   Asr ${schedule.asr.timeText}   |   Maghrib ${schedule.maghrib.timeText}   |   Isha ${schedule.isha.timeText}"
            setTextColor(theme.accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(8), 0, 0)
        })
        contentContainer.addView(previewCard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(14)
        })

        val modeRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        modeRow.addView(makePillButton("📍  GPS Automatique", prefs.locationMode == LocationMode.AUTO_GPS) {
            prefs.locationMode = LocationMode.AUTO_GPS
            onSystemAction("gps_refresh_location")
            onConfigChanged()
            renderTab()
        }, LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(10) })
        modeRow.addView(makePillButton("🏙  Ville Manuelle", prefs.locationMode == LocationMode.MANUAL_CITY) {
            prefs.locationMode = LocationMode.MANUAL_CITY
            onConfigChanged()
            renderTab()
        }, LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(10) })
        modeRow.addView(makePillButton("↻  Actualiser GPS", false) {
            prefs.locationMode = LocationMode.AUTO_GPS
            onSystemAction("gps_refresh_location")
            renderTab()
        }, LayoutParams(0, dp(48), 1f))
        contentContainer.addView(modeRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(16)
        })

        contentContainer.addView(makeSubLabel("Méthode de calcul"))
        for (m in PrayerMethod.entries) {
            val active = m.id == method.id
            val row = makePillButton((if (active) "●  " else "○  ") + m.displayName, active) {
                prefs.prayerMethodId = m.id
                onConfigChanged()
                renderTab()
            }
            row.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            row.setPadding(dp(16), 0, dp(16), 0)
            contentContainer.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, dp(46)).apply {
                bottomMargin = dp(8)
            })
        }

        val asrRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        asrRow.addView(makePillButton("Asr : Standard (Maliki / Shafi'i)", !prefs.useHanafiAsr) {
            prefs.useHanafiAsr = false
            onConfigChanged()
            renderTab()
        }, LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(10) })
        asrRow.addView(makePillButton("Asr : Hanafi", prefs.useHanafiAsr) {
            prefs.useHanafiAsr = true
            onConfigChanged()
            renderTab()
        }, LayoutParams(0, dp(46), 1f))
        contentContainer.addView(asrRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6)
            bottomMargin = dp(16)
        })

        contentContainer.addView(makeSubLabel("Sélectionner une ville manuellement"))
        val searchBox = EditText(context).apply {
            hint = "Rechercher une ville (ex: Bir El Ater, Alger, Oran, Paris...)"
            setHintTextColor(textMuted)
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setText(cityFilter)
            setSelection(cityFilter.length)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = roundedBox(theme.cardInner, theme.borderSubtle, 12f)
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val next = s?.toString() ?: ""
                    if (next != cityFilter) {
                        cityFilter = next
                        updateCityGrid()
                    }
                }
            })
        }
        contentContainer.addView(searchBox, LayoutParams(LayoutParams.MATCH_PARENT, dp(48)).apply {
            bottomMargin = dp(12)
        })

        val cityGrid = GridLayout(context).apply {
            tag = "city_grid"
            columnCount = 3
        }
        contentContainer.addView(cityGrid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        populateCityGrid(cityGrid)
    }

    // ---------------------------------------------------------------------------------------------
    // 8. LANGUAGE (Dedicated Tab)
    // ---------------------------------------------------------------------------------------------
    private fun renderLanguageTab() {
        contentContainer.addView(
            makeSectionHeader(
                "Langue / Language / اللغة / Sprache",
                "Choisissez la langue du tableau de bord, des prières et des réglages"
            )
        )

        val grid = GridLayout(context).apply { columnCount = 2 }
        val descriptions = mapOf(
            AppLanguage.FR to "Interface complète en Français",
            AppLanguage.EN to "Full English cockpit interface",
            AppLanguage.AR to "واجهة عربية كاملة لمواقيت الصلاة والعداد",
            AppLanguage.DE to "Vollständige deutsche Cockpit-Oberfläche"
        )
        for (l in AppLanguage.entries) {
            val selected = l == lang
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(18), dp(16), dp(18), dp(16))
                background = roundedBox(
                    if (selected) theme.cardActive else theme.cardInner,
                    if (selected) theme.accent else theme.borderSubtle,
                    16f,
                    if (selected) 2f else 1f
                )
                setOnClickListener {
                    prefs.selectedLanguageCode = l.code
                    onConfigChanged()
                    renderTab()
                }
            }
            card.addView(TextView(context).apply {
                text = l.nativeName + if (selected) "  ✓" else ""
                setTextColor(if (selected) theme.accent else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = Typeface.DEFAULT_BOLD
            })
            card.addView(TextView(context).apply {
                text = descriptions[l] ?: ""
                setTextColor(textMuted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(0, dp(4), 0, 0)
            })
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            grid.addView(card, params)
        }
        contentContainer.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // 9. GPS (Dedicated Tab)
    // ---------------------------------------------------------------------------------------------
    private fun renderGpsTab() {
        contentContainer.addView(
            makeSectionHeader(
                "GPS & Télémétrie Trajet",
                "État du récepteur GPS TS7 en temps réel, localisation automatique et remise à zéro trajet"
            )
        )

        contentContainer.addView(makeSubLabel("Diagnostic GPS en direct"))
        val gpsCard = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = roundedBox(theme.cardInner, if (liveGpsOk) statusGreen else theme.borderSubtle, 14f)
        }
        gpsCard.addView(TextView(context).apply {
            text = liveGpsSummary
            setTextColor(if (liveGpsOk) statusGreen else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
        })
        gpsCard.addView(TextView(context).apply {
            val modeTxt = if (prefs.locationMode == LocationMode.AUTO_GPS) "Localisation Auto GPS" else "Ville Manuelle"
            text = "Ville : ${prefs.savedLocation.cityName} • Mode : $modeTxt • Unité : ${prefs.speedUnit.label}"
            setTextColor(textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(0, dp(6), 0, 0)
        })
        contentContainer.addView(gpsCard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(14)
        })

        val gpsBtnRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        gpsBtnRow.addView(makePillButton("↻  Relancer / Permission GPS", true) {
            onSystemAction("gps_retry")
        }, LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(10) })
        gpsBtnRow.addView(makePillButton("⚙  Localisation Android", false) {
            onSystemAction("location_settings")
        }, LayoutParams(0, dp(48), 1f))
        contentContainer.addView(gpsBtnRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(18)
        })

        contentContainer.addView(makeSubLabel("Détection de ville & Compteur Trajet"))
        val extraRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        extraRow.addView(makePillButton("📍  Actualiser Ville par GPS", prefs.locationMode == LocationMode.AUTO_GPS) {
            prefs.locationMode = LocationMode.AUTO_GPS
            onSystemAction("gps_refresh_location")
            onConfigChanged()
            renderTab()
        }, LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(10) })
        extraRow.addView(makePillButton("↺  Réinitialiser Trajet (0.0 km)", false) {
            onSystemAction("reset_trip")
        }, LayoutParams(0, dp(48), 1f))
        contentContainer.addView(extraRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // 10. HEADLIGHTS & NIGHT MODE (Dedicated Tab)
    // ---------------------------------------------------------------------------------------------
    private fun renderLightsTab() {
        contentContainer.addView(
            makeSectionHeader(
                "Phares, Feux AR & Mode Nuit",
                "Contrôle automatique de l’éclairage véhicule (fil ILL TS7 / coucher du soleil) et mode nuit cockpit"
            )
        )

        contentContainer.addView(makeSubLabel("Déclenchement du mode nuit"))
        val nightPolicyRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        val policies = listOf(
            NightModePolicy.AUTO_HEADLIGHT to "🔦 Phares Auto (ILL)",
            NightModePolicy.AUTO_SUNSET to "☾ Coucher du soleil",
            NightModePolicy.MANUAL to "🖐 Manuel"
        )
        for ((pol, label) in policies) {
            val active = prefs.nightModePolicy == pol
            val btn = makePillButton(if (active) "$label ✓" else label, active) {
                prefs.nightModePolicy = pol
                onConfigChanged()
                renderTab()
            }
            nightPolicyRow.addView(btn, LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(8) })
        }
        contentContainer.addView(nightPolicyRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(16)
        })

        contentContainer.addView(makeSubLabel("État des phares & éclairage véhicule"))
        val lightCard = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = roundedBox(theme.cardInner, if (liveHeadlightsOn) statusGreen else theme.borderSubtle, 14f)
        }
        lightCard.addView(TextView(context).apply {
            text = if (liveHeadlightsOn) {
                "Signal Phares / ILL TS7 : DÉTECTÉ — Feux arrière & faisceaux avant allumés"
            } else {
                "Signal Phares / ILL TS7 : Éteint (Éclairage Jour)"
            }
            setTextColor(if (liveHeadlightsOn) statusGreen else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.DEFAULT_BOLD
        })
        lightCard.addView(TextView(context).apply {
            text = "Lorsque vos phares sont allumés ou que le Mode Nuit est actif, les feux arrière rouges du véhicule s’illuminent sur la route."
            setTextColor(textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(0, dp(6), 0, 0)
        })
        contentContainer.addView(lightCard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(16)
        })

        contentContainer.addView(makeSubLabel("Contrôle manuel immédiat"))
        val isNight = prefs.nightDimEnabled
        val manualBtn = makePillButton(
            if (isNight) "🌙  Mode Nuit & Feux Allumés : ACTIVÉ (Touchez pour éteindre)"
            else "☀  Mode Jour : ACTIF (Touchez pour allumer les feux & mode nuit)",
            isNight
        ) {
            if (prefs.nightModePolicy != NightModePolicy.MANUAL) {
                prefs.nightModePolicy = NightModePolicy.MANUAL
            }
            onSystemAction("toggle_night_dim")
            onConfigChanged()
            renderTab()
        }
        contentContainer.addView(manualBtn, LayoutParams(LayoutParams.MATCH_PARENT, dp(52)).apply {
            bottomMargin = dp(18)
        })

        contentContainer.addView(makeSubLabel("Clignotants CANBUS du véhicule"))
        val anyBlink = liveLeftBlinker || liveRightBlinker
        val blinkerCard = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = roundedBox(theme.cardInner, if (anyBlink) statusGreen else theme.borderSubtle, 14f)
        }
        val blinkerStateText = when {
            liveLeftBlinker && liveRightBlinker -> "Signal Clignotant CANBUS : ◀  FEUX DE DÉTRESSE (WARNING)  ▶"
            liveLeftBlinker -> "Signal Clignotant CANBUS : ◀  CLIGNOTANT GAUCHE ACTIF"
            liveRightBlinker -> "Signal Clignotant CANBUS : CLIGNOTANT DROITE ACTIF  ▶"
            else -> "Signal Clignotant CANBUS : En veille (commandé par le commodo du véhicule)"
        }
        blinkerCard.addView(TextView(context).apply {
            text = blinkerStateText
            setTextColor(if (anyBlink) statusGreen else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.DEFAULT_BOLD
        })
        blinkerCard.addView(TextView(context).apply {
            text = "Les clignotants gauche, droite et warning du véhicule sur la route s’allument automatiquement dès réception du signal CANBUS TS7."
            setTextColor(textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(0, dp(6), 0, 0)
        })
        contentContainer.addView(blinkerCard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // 10. MEDIA & SYSTEM (Dedicated Tab)
    // ---------------------------------------------------------------------------------------------
    private fun renderSystemMediaTab() {
        contentContainer.addView(
            makeSectionHeader(
                "Média, Dock & Système",
                "Synchronisation automatique audio/vidéo, raccourcis du dock et réglages Android"
            )
        )

        contentContainer.addView(makeSubLabel("Détection automatique du lecteur audio & vidéo"))
        val accessGranted = mediaHelper.hasNotificationListenerAccess()
        val mediaBtn = makePillButton(
            if (accessGranted) "✓  Détection automatique activée (titre, pochette & contrôle)" else "Activer la synchronisation média automatique",
            accessGranted
        ) {
            onSystemAction("open_notification_access")
        }
        contentContainer.addView(mediaBtn, LayoutParams(LayoutParams.MATCH_PARENT, dp(52)).apply {
            bottomMargin = dp(18)
        })

        contentContainer.addView(makeSubLabel("Barre d’applications du bas (Dock)"))
        val dockTip = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = roundedBox(theme.cardInner, theme.borderSubtle, 14f)
        }
        dockTip.addView(TextView(context).apply {
            text = "Astuce : faites un appui long sur n’importe quelle icône en bas de l’écran d’accueil pour choisir l’application associée."
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        })
        contentContainer.addView(dockTip, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(12)
        })

        contentContainer.addView(makeSubLabel("Raccourcis Système"))
        val sysRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        sysRow.addView(makePillButton("Launcher par défaut", true) {
            onSystemAction("home_settings")
        }, LayoutParams(0, dp(48), 1.15f).apply { rightMargin = dp(8) })
        sysRow.addView(makePillButton("↺ Réinit. Dock", false) {
            onSystemAction("reset_dock")
        }, LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(8) })
        sysRow.addView(makePillButton("Wi-Fi", false) {
            onSystemAction("wifi")
        }, LayoutParams(0, dp(48), 0.8f).apply { rightMargin = dp(8) })
        sysRow.addView(makePillButton("Bluetooth", false) {
            onSystemAction("bluetooth")
        }, LayoutParams(0, dp(48), 0.9f))
        contentContainer.addView(sysRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------
    private fun updateCityGrid() {
        val grid = contentContainer.findViewWithTag<GridLayout>("city_grid") ?: return
        populateCityGrid(grid)
    }

    private fun populateCityGrid(grid: GridLayout) {
        grid.removeAllViews()
        val q = cityFilter.trim().lowercase()
        val matching = if (q.isEmpty()) {
            CityCatalog.cities
        } else {
            CityCatalog.cities.filter {
                it.name.lowercase().contains(q) || it.country.lowercase().contains(q)
            }
        }
        val activeCity = prefs.savedLocation.cityName
        for (city in matching) {
            val isCurrent = city.name.equals(activeCity, ignoreCase = true)
            val btn = makePillButton("${city.name} (${city.country})", isCurrent) {
                prefs.locationMode = LocationMode.MANUAL_CITY
                prefs.savedLocation = SavedLocation(
                    cityName = city.name,
                    countryName = city.country,
                    latitude = city.latitude,
                    longitude = city.longitude,
                    timeZoneId = city.timeZoneId
                )
                onConfigChanged()
                renderTab()
            }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(48)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            grid.addView(btn, params)
        }
    }

    private fun searchFreeWallpapers() {
        if (isSearchingWiki) return
        isSearchingWiki = true
        renderTab()
        val q = wikiSearchQuery
        thread(isDaemon = true, name = "wiki-bg-search") {
            val found = try {
                BackgroundManager.searchWikimediaCommons(q)
            } catch (_: Exception) {
                emptyList()
            }
            post {
                isSearchingWiki = false
                wikiResults = found
                if (found.isEmpty()) {
                    Toast.makeText(context, "Aucun résultat (vérifiez le Wi-Fi ou essayez un autre mot)", Toast.LENGTH_SHORT).show()
                }
                if (activeTab == SettingsTab.BACKGROUND) renderTab()
            }
        }
    }

    private fun downloadAndApplyWallpaper(wp: OnlineWallpaper) {
        if (downloadingUrl != null) return
        downloadingUrl = wp.imageUrl
        renderTab()
        thread(isDaemon = true, name = "bg-download") {
            val ok = try {
                BackgroundManager.downloadAndSave(context, wp.imageUrl)
            } catch (_: Exception) {
                false
            }
            post {
                downloadingUrl = null
                if (ok) {
                    prefs.backgroundMode = BackgroundMode.CUSTOM_IMAGE
                    prefs.backgroundTitle = wp.title
                    onConfigChanged()
                    Toast.makeText(context, "Fond d’écran appliqué : ${wp.title}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Échec du téléchargement (vérifiez la connexion Wi-Fi)", Toast.LENGTH_SHORT).show()
                }
                if (activeTab == SettingsTab.BACKGROUND) renderTab()
            }
        }
    }

    private fun applyBuiltInWallpaper(wp: BuiltInWallpaper) {
        if (downloadingUrl != null) return
        downloadingUrl = "builtin:${wp.title}"
        thread(isDaemon = true, name = "bg-builtin") {
            val ok = try {
                BackgroundManager.applyBuiltInWallpaper(context, wp)
            } catch (_: Exception) {
                false
            }
            post {
                downloadingUrl = null
                if (ok) {
                    prefs.backgroundMode = BackgroundMode.CUSTOM_IMAGE
                    prefs.backgroundTitle = wp.title
                    onConfigChanged()
                    Toast.makeText(context, "Fond appliqué : ${wp.title}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Impossible d’appliquer ce fond", Toast.LENGTH_SHORT).show()
                }
                if (activeTab == SettingsTab.BACKGROUND) renderTab()
            }
        }
    }

    private fun decodeThumbnail(resId: Int, sample: Int = 2): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(resources, resId, opts)?.also { loadedThumbs.add(it) }
        } catch (_: OutOfMemoryError) {
            try {
                val fallback = BitmapFactory.Options().apply {
                    inSampleSize = 4
                    inScaled = false
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(resources, resId, fallback)?.also { loadedThumbs.add(it) }
            } catch (_: OutOfMemoryError) {
                null
            }
        }
    }

    fun releaseThumbs() {
        loadedThumbs.forEach { if (!it.isRecycled) it.recycle() }
        loadedThumbs.clear()
    }

    private fun makeSidebarGroupLabel(label: String): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(theme.accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(8), dp(4), dp(4))
        }
    }

    private fun makeSectionHeader(titleText: String, subText: String): LinearLayout {
        return LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(0, 0, 0, dp(12))
            addView(TextView(context).apply {
                text = titleText
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
                typeface = Typeface.DEFAULT_BOLD
            })
            addView(TextView(context).apply {
                text = subText
                setTextColor(textMuted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            })
        }
    }

    private fun makeSubLabel(label: String): TextView {
        return TextView(context).apply {
            text = label.uppercase()
            setTextColor(theme.accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(8))
        }
    }

    private fun makeTabButton(label: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(12), 0, dp(10), 0)
            maxLines = 1
            setOnClickListener { onClick() }
        }
    }

    private fun drawSpeedometerMiniature(
        c: Canvas,
        w: Float,
        h: Float,
        style: SpeedometerStyle,
        p: Paint,
        rect: RectF,
        path: Path
    ) {
        if (w <= 4f || h <= 4f) return
        val rad = dp(10).toFloat()
        rect.set(0f, 0f, w, h)
        p.reset(); p.isAntiAlias = true
        p.color = Color.rgb(8, 13, 25)
        c.drawRoundRect(rect, rad, rad, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f
        p.color = theme.borderSubtle
        c.drawRoundRect(rect, rad, rad, p)
        p.style = Paint.Style.FILL

        val cx = w * 0.5f
        val cy = h * 0.5f
        val accent = theme.accent
        val secondary = theme.secondaryAccent
        val redCol = Color.rgb(248, 113, 113)
        val greenLcd = Color.rgb(74, 222, 128)
        val goldCol = Color.rgb(250, 204, 21)

        when (style) {
            SpeedometerStyle.OFF -> {
                // Clean open road & rear car silhouette preview (no counter)
                p.color = Color.rgb(24, 34, 54)
                path.reset()
                path.moveTo(w * 0.15f, h * 0.92f)
                path.lineTo(w * 0.40f, h * 0.36f)
                path.lineTo(w * 0.60f, h * 0.36f)
                path.lineTo(w * 0.85f, h * 0.92f)
                path.close()
                c.drawPath(path, p)
                p.color = accent
                p.strokeWidth = 2f
                c.drawLine(cx, h * 0.42f, cx, h * 0.54f, p)
                c.drawLine(cx, h * 0.62f, cx, h * 0.80f, p)
                // Mini car body
                p.color = Color.rgb(203, 213, 225)
                rect.set(cx - w * 0.16f, h * 0.62f, cx + w * 0.16f, h * 0.80f)
                c.drawRoundRect(rect, 5f, 5f, p)
                p.color = redCol
                c.drawCircle(cx - w * 0.11f, h * 0.72f, 2.5f, p)
                c.drawCircle(cx + w * 0.11f, h * 0.72f, 2.5f, p)
            }

            SpeedometerStyle.MINIMAL_PILL -> {
                rect.set(w * 0.16f, h * 0.18f, w * 0.84f, h * 0.82f)
                p.color = Color.argb(210, 12, 20, 38)
                c.drawRoundRect(rect, h * 0.22f, h * 0.22f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = theme.borderColor
                c.drawRoundRect(rect, h * 0.22f, h * 0.22f, p)
                p.style = Paint.Style.FILL
                p.color = textPrimary; p.textAlign = Paint.Align.CENTER
                p.textSize = h * 0.36f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("84", cx - w * 0.06f, cy + h * 0.11f, p)
                p.color = accent; p.textSize = h * 0.14f; p.textAlign = Paint.Align.LEFT
                c.drawText("km/h", cx + w * 0.07f, cy + h * 0.08f, p)
                p.color = Color.argb(60, 148, 163, 184)
                c.drawLine(w * 0.24f, h * 0.70f, w * 0.76f, h * 0.70f, p)
                p.color = accent; p.strokeWidth = 3f
                c.drawLine(w * 0.24f, h * 0.70f, w * 0.56f, h * 0.70f, p)
            }

            SpeedometerStyle.DIGITAL_HUD -> {
                rect.set(w * 0.10f, h * 0.14f, w * 0.90f, h * 0.86f)
                p.color = Color.argb(215, 10, 18, 34)
                c.drawRoundRect(rect, h * 0.18f, h * 0.18f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = accent
                c.drawRoundRect(rect, h * 0.18f, h * 0.18f, p)
                p.style = Paint.Style.FILL
                p.color = textPrimary; p.textAlign = Paint.Align.CENTER
                p.textSize = h * 0.36f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("84", cx, h * 0.54f, p)
                // 12 LED segments
                val segs = 12
                val startX = w * 0.17f
                val segW = (w * 0.66f) / segs * 0.72f
                val gap = (w * 0.66f) / segs * 0.28f
                for (i in 0 until segs) {
                    val sx = startX + i * (segW + gap)
                    p.color = when {
                        i >= 7 -> Color.argb(50, 148, 163, 184)
                        i >= 5 -> secondary
                        else -> accent
                    }
                    rect.set(sx, h * 0.66f, sx + segW, h * 0.76f)
                    c.drawRoundRect(rect, 2f, 2f, p)
                }
            }

            SpeedometerStyle.ARC_CLASSIC -> {
                val r = h * 0.56f
                val arcCy = h * 0.80f
                rect.set(cx - r, arcCy - r, cx + r, arcCy + r)
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 5f
                p.color = Color.argb(55, 148, 163, 184)
                c.drawArc(rect, 175f, 190f, false, p)
                p.color = accent
                c.drawArc(rect, 175f, 105f, false, p)
                p.style = Paint.Style.FILL; p.color = textPrimary
                p.textAlign = Paint.Align.CENTER; p.textSize = h * 0.35f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("84", cx, h * 0.68f, p)
                p.color = accent; p.textSize = h * 0.13f
                c.drawText("km/h", cx, h * 0.84f, p)
            }

            SpeedometerStyle.SPORT_RING -> {
                val r = h * 0.37f
                rect.set(cx - r, cy - r, cx + r, cy + r)
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 5f
                p.color = Color.argb(55, 148, 163, 184)
                c.drawArc(rect, 135f, 270f, false, p)
                p.color = redCol
                c.drawArc(rect, 340f, 65f, false, p)
                p.color = accent
                c.drawArc(rect, 135f, 145f, false, p)
                val radAng = Math.toRadians(135.0 + 145.0)
                p.strokeWidth = 2.6f; p.color = redCol
                c.drawLine(
                    cx + cos(radAng).toFloat() * r * 0.58f,
                    cy + sin(radAng).toFloat() * r * 0.58f,
                    cx + cos(radAng).toFloat() * r * 0.96f,
                    cy + sin(radAng).toFloat() * r * 0.96f,
                    p
                )
                p.style = Paint.Style.FILL; p.color = textPrimary
                p.textAlign = Paint.Align.CENTER; p.textSize = h * 0.30f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("84", cx, cy + h * 0.10f, p)
            }

            SpeedometerStyle.ANALOG_NEEDLE_PRO -> {
                val r = h * 0.39f
                p.color = Color.rgb(5, 10, 22)
                c.drawCircle(cx, cy, r, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f; p.color = theme.borderColor
                c.drawCircle(cx, cy, r, p)
                for (i in 0..12) {
                    val deg = 135.0 + i * (270.0 / 12.0)
                    val a = Math.toRadians(deg)
                    p.color = if (i >= 10) redCol else textPrimary
                    p.strokeWidth = if (i % 2 == 0) 2f else 1f
                    c.drawLine(
                        cx + cos(a).toFloat() * (r * 0.72f),
                        cy + sin(a).toFloat() * (r * 0.72f),
                        cx + cos(a).toFloat() * (r * 0.92f),
                        cy + sin(a).toFloat() * (r * 0.92f),
                        p
                    )
                }
                val nAng = Math.toRadians(235.0)
                p.strokeWidth = 2.8f; p.color = redCol
                c.drawLine(cx, cy, cx + cos(nAng).toFloat() * (r * 0.78f), cy + sin(nAng).toFloat() * (r * 0.78f), p)
                p.style = Paint.Style.FILL; p.color = accent
                c.drawCircle(cx, cy, 4f, p)
            }

            SpeedometerStyle.AUDI_VIRTUAL_ARC -> {
                rect.set(cx - w * 0.19f, h * 0.16f, cx + w * 0.19f, h * 0.84f)
                p.color = Color.argb(210, 8, 15, 30)
                c.drawRoundRect(rect, 10f, 10f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f; p.color = accent
                c.drawRoundRect(rect, 10f, 10f, p)
                p.style = Paint.Style.FILL
                p.color = textPrimary; p.textAlign = Paint.Align.CENTER; p.textSize = h * 0.34f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("84", cx, cy + h * 0.10f, p)
                p.strokeWidth = 3f
                for (i in 0 until 6) {
                    val y = h * 0.74f - i * (h * 0.095f)
                    val slant = i * 2.4f
                    p.color = if (i < 4) accent else Color.argb(55, 148, 163, 184)
                    c.drawLine(w * 0.10f + slant, y, w * 0.27f + slant * 0.3f, y, p)
                    p.color = if (i < 3) secondary else Color.argb(55, 148, 163, 184)
                    c.drawLine(w * 0.73f - slant * 0.3f, y, w * 0.90f - slant, y, p)
                }
            }

            SpeedometerStyle.PORSCHE_CHRONO -> {
                val r = h * 0.38f
                p.color = Color.rgb(10, 14, 24)
                c.drawCircle(cx, cy, r, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f; p.color = goldCol
                c.drawCircle(cx, cy, r, p)
                rect.set(cx - r * 0.80f, cy - r * 0.80f, cx + r * 0.80f, cy + r * 0.80f)
                p.strokeWidth = 4f; p.strokeCap = Paint.Cap.ROUND; p.color = accent
                c.drawArc(rect, 135f, 160f, false, p)
                val nAng = Math.toRadians(295.0)
                p.strokeWidth = 2.2f; p.color = goldCol
                c.drawLine(cx, cy, cx + cos(nAng).toFloat() * (r * 0.70f), cy + sin(nAng).toFloat() * (r * 0.70f), p)
                p.style = Paint.Style.FILL; p.color = textPrimary
                p.textAlign = Paint.Align.CENTER; p.textSize = h * 0.24f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("84", cx, cy + h * 0.26f, p)
            }

            SpeedometerStyle.TWIN_TURBO -> {
                val r = h * 0.31f
                val lcx = w * 0.31f
                val rcx = w * 0.69f
                for ((x, prog, label) in listOf(Triple(lcx, 150f, "84"), Triple(rcx, 195f, "3K"))) {
                    p.style = Paint.Style.FILL; p.color = Color.rgb(6, 12, 26)
                    c.drawCircle(x, cy, r, p)
                    rect.set(x - r * 0.84f, cy - r * 0.84f, x + r * 0.84f, cy + r * 0.84f)
                    p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.strokeCap = Paint.Cap.ROUND
                    p.color = Color.argb(55, 148, 163, 184)
                    c.drawArc(rect, 135f, 270f, false, p)
                    p.color = accent
                    c.drawArc(rect, 135f, prog, false, p)
                    p.style = Paint.Style.FILL; p.color = textPrimary
                    p.textAlign = Paint.Align.CENTER; p.textSize = h * 0.24f; p.typeface = Typeface.DEFAULT_BOLD
                    c.drawText(label, x, cy + h * 0.08f, p)
                }
            }

            SpeedometerStyle.NEON_CYBER -> {
                rect.set(w * 0.12f, h * 0.16f, w * 0.88f, h * 0.84f)
                p.color = Color.rgb(6, 12, 24)
                c.drawRoundRect(rect, 6f, 6f, p)
                p.strokeWidth = 2.6f; p.color = accent
                // Corner brackets
                c.drawLine(w * 0.12f, h * 0.34f, w * 0.12f, h * 0.16f, p)
                c.drawLine(w * 0.12f, h * 0.16f, w * 0.24f, h * 0.16f, p)
                c.drawLine(w * 0.88f, h * 0.34f, w * 0.88f, h * 0.16f, p)
                c.drawLine(w * 0.76f, h * 0.16f, w * 0.88f, h * 0.16f, p)
                c.drawLine(w * 0.12f, h * 0.66f, w * 0.12f, h * 0.84f, p)
                c.drawLine(w * 0.12f, h * 0.84f, w * 0.24f, h * 0.84f, p)
                c.drawLine(w * 0.88f, h * 0.66f, w * 0.88f, h * 0.84f, p)
                c.drawLine(w * 0.76f, h * 0.84f, w * 0.88f, h * 0.84f, p)
                p.color = textPrimary; p.textAlign = Paint.Align.CENTER; p.textSize = h * 0.36f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("84", cx, cy + h * 0.08f, p)
                p.strokeWidth = 3f; p.color = secondary
                c.drawLine(w * 0.20f, h * 0.74f, w * 0.64f, h * 0.74f, p)
                p.color = Color.WHITE
                c.drawCircle(w * 0.64f, h * 0.74f, 3.2f, p)
            }

            SpeedometerStyle.RETRO_VAG_LCD -> {
                rect.set(w * 0.12f, h * 0.16f, w * 0.88f, h * 0.84f)
                p.color = Color.rgb(16, 28, 20)
                c.drawRoundRect(rect, 8f, 8f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f; p.color = greenLcd
                c.drawRoundRect(rect, 8f, 8f, p)
                p.style = Paint.Style.FILL
                p.color = Color.rgb(134, 239, 172); p.textAlign = Paint.Align.LEFT; p.textSize = h * 0.11f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("MFA", w * 0.18f, h * 0.30f, p)
                p.color = Color.rgb(220, 252, 231); p.textAlign = Paint.Align.CENTER; p.textSize = h * 0.34f; p.typeface = Typeface.MONOSPACE
                c.drawText("84", cx, h * 0.60f, p)
                for (i in 0 until 10) {
                    val bx = w * 0.18f + i * (w * 0.065f)
                    p.color = if (i < 6) greenLcd else Color.argb(45, 74, 222, 128)
                    c.drawRect(bx, h * 0.69f, bx + w * 0.048f, h * 0.77f, p)
                }
            }

            SpeedometerStyle.PRO_CORNER_BADGE -> {
                // Wide scenic road preview with compact top-left pill
                p.color = Color.rgb(22, 32, 50)
                path.reset()
                path.moveTo(w * 0.18f, h * 0.92f)
                path.lineTo(w * 0.42f, h * 0.38f)
                path.lineTo(w * 0.58f, h * 0.38f)
                path.lineTo(w * 0.82f, h * 0.92f)
                path.close()
                c.drawPath(path, p)
                rect.set(w * 0.07f, h * 0.14f, w * 0.48f, h * 0.48f)
                p.color = Color.argb(220, 6, 12, 26)
                c.drawRoundRect(rect, 10f, 10f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f; p.color = accent
                c.drawRoundRect(rect, 10f, 10f, p)
                p.style = Paint.Style.FILL; p.color = textPrimary
                p.textAlign = Paint.Align.LEFT; p.textSize = h * 0.22f; p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("84", w * 0.13f, h * 0.38f, p)
                p.color = accent; p.textSize = h * 0.11f
                c.drawText("km/h", w * 0.30f, h * 0.37f, p)
            }
        }
    }

    private fun makePillButton(label: String, active: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(if (active) theme.accent else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), 0)
            background = roundedBox(
                if (active) theme.cardActive else theme.cardInner,
                if (active) theme.accent else theme.borderSubtle,
                14f,
                if (active) 1.5f else 1f
            )
            setOnClickListener { onClick() }
        }
    }

    private fun roundedBox(fill: Int, stroke: Int, radiusDp: Float, strokeDp: Float = 1f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp.toInt()).toFloat()
            setColor(fill)
            setStroke(dp(strokeDp.toInt()).coerceAtLeast(1), stroke)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
