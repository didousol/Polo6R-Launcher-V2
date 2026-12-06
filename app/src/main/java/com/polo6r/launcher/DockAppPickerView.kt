package com.polo6r.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.concurrent.thread

data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable
)

class DockAppPickerView(
    context: Context,
    private val prefs: LauncherPrefs,
    private val onAppSelected: (slot: Int, packageName: String) -> Unit,
    private val onResetSlot: (slot: Int) -> Unit,
    private val onClose: () -> Unit
) : FrameLayout(context) {

    private var theme: DashboardTheme = DashboardThemes.fromId(prefs.selectedThemeId)
    private var lang: AppLanguage = AppLanguage.fromCode(prefs.selectedLanguageCode)
    private val textPrimary = Color.rgb(241, 245, 249)
    private val textMuted = Color.rgb(148, 163, 184)

    private var targetSlot = 0
    private var searchQuery = ""
    private var allApps: List<InstalledAppEntry> = emptyList()
    private var isLoading = false

    private val dialogCard: LinearLayout
    private val titleView: TextView
    private val resetBtn: TextView
    private val closeBtn: TextView
    private val searchInput: EditText
    private val grid: GridLayout
    private val loadingText: TextView

    init {
        setBackgroundColor(Color.argb(215, 2, 6, 16))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClose() }

        dialogCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = boxBg(theme.bgBase, theme.accent, 20f, 1.5f)
            isClickable = true
        }

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleView = TextView(context).apply {
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.DEFAULT_BOLD
        }
        headerRow.addView(titleView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        resetBtn = makeActionBtn(AppStrings.dockPickerReset(lang), false) {
            onResetSlot(targetSlot)
        }
        headerRow.addView(resetBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42)).apply {
            rightMargin = dp(10)
        })

        closeBtn = makeActionBtn(AppStrings.closeWord(lang), true) {
            onClose()
        }
        headerRow.addView(closeBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42)))

        dialogCard.addView(headerRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })

        searchInput = EditText(context).apply {
            hint = AppStrings.dockPickerSearchHint(lang)
            setHintTextColor(textMuted)
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = boxBg(theme.cardInner, theme.borderSubtle, 12f, 1f)
            isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    searchQuery = s?.toString() ?: ""
                    renderAppsGrid()
                }
            })
        }
        dialogCard.addView(searchInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(46)
        ).apply { bottomMargin = dp(12) })

        loadingText = TextView(context).apply {
            text = "..."
            setTextColor(textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        dialogCard.addView(loadingText)

        val scroll = ScrollView(context).apply { isFillViewport = true }
        grid = GridLayout(context).apply { columnCount = 5 }
        scroll.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        dialogCard.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val cardLp = LayoutParams(dp(980), dp(560), Gravity.CENTER)
        addView(dialogCard, cardLp)
    }

    fun openForSlot(slot: Int) {
        targetSlot = slot.coerceIn(0, 5)
        theme = DashboardThemes.fromId(prefs.selectedThemeId)
        lang = AppLanguage.fromCode(prefs.selectedLanguageCode)

        dialogCard.background = boxBg(theme.bgBase, theme.accent, 20f, 1.5f)
        titleView.text = AppStrings.dockPickerTitle(lang, targetSlot + 1)
        resetBtn.visibility = View.VISIBLE
        resetBtn.text = AppStrings.dockPickerReset(lang)
        resetBtn.background = boxBg(theme.cardInner, theme.borderSubtle, 12f, 1f)
        closeBtn.text = AppStrings.closeWord(lang)
        closeBtn.setTextColor(theme.accent)
        closeBtn.background = boxBg(theme.cardActive, theme.accent, 12f, 1.2f)
        searchInput.hint = AppStrings.dockPickerSearchHint(lang)
        searchInput.background = boxBg(theme.cardInner, theme.borderSubtle, 12f, 1f)
        searchQuery = ""
        searchInput.setText("")

        loadAppsIfNeeded()
        renderAppsGrid()
    }

    fun openAppDrawer() {
        targetSlot = -1
        theme = DashboardThemes.fromId(prefs.selectedThemeId)
        lang = AppLanguage.fromCode(prefs.selectedLanguageCode)

        dialogCard.background = boxBg(theme.bgBase, theme.accent, 20f, 1.5f)
        titleView.text = AppStrings.dockItems(lang).firstOrNull() ?: "Applications"
        resetBtn.visibility = View.GONE
        closeBtn.text = AppStrings.closeWord(lang)
        closeBtn.setTextColor(theme.accent)
        closeBtn.background = boxBg(theme.cardActive, theme.accent, 12f, 1.2f)
        searchInput.hint = AppStrings.dockPickerSearchHint(lang)
        searchInput.background = boxBg(theme.cardInner, theme.borderSubtle, 12f, 1f)
        searchQuery = ""
        searchInput.setText("")

        loadAppsIfNeeded()
        renderAppsGrid()
    }

    private fun loadAppsIfNeeded() {
        if (allApps.isNotEmpty() || isLoading) return
        isLoading = true
        loadingText.visibility = View.VISIBLE
        thread(isDaemon = true, name = "load-installed-apps") {
            val pm = context.packageManager
            val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = try {
                pm.queryIntentActivities(queryIntent, PackageManager.MATCH_ALL)
            } catch (_: Exception) {
                pm.queryIntentActivities(queryIntent, 0)
            }
            val seen = HashSet<String>()
            val list = ArrayList<InstalledAppEntry>(resolved.size)
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName) continue
                if (!seen.add(pkg)) continue
                val label = try {
                    ri.loadLabel(pm).toString()
                } catch (_: Exception) {
                    pkg.substringAfterLast('.')
                }
                val icon = try {
                    ri.loadIcon(pm)
                } catch (_: Exception) {
                    pm.defaultActivityIcon
                }
                list.add(InstalledAppEntry(pkg, label, icon))
            }
            list.sortBy { it.label.lowercase() }
            post {
                isLoading = false
                loadingText.visibility = View.GONE
                allApps = list
                renderAppsGrid()
            }
        }
    }

    private fun renderAppsGrid() {
        grid.removeAllViews()
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            allApps
        } else {
            allApps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
        val currentPkg = if (targetSlot >= 0) prefs.getDockPackage(targetSlot) else null

        for (app in filtered) {
            val active = currentPkg != null && app.packageName == currentPkg
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(10), dp(8), dp(10))
                background = boxBg(
                    if (active) theme.cardActive else theme.cardInner,
                    if (active) theme.accent else theme.borderSubtle,
                    14f,
                    if (active) 1.5f else 1f
                )
                setOnClickListener {
                    onAppSelected(targetSlot, app.packageName)
                }
            }

            val iconView = ImageView(context).apply {
                setImageDrawable(app.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = app.label
            }
            cell.addView(iconView, LinearLayout.LayoutParams(dp(46), dp(46)).apply {
                bottomMargin = dp(6)
            })

            cell.addView(TextView(context).apply {
                text = app.label
                setTextColor(if (active) theme.accent else textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
            })

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(5), dp(5), dp(5))
            }
            grid.addView(cell, params)
        }
    }

    private fun makeActionBtn(label: String, accent: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(if (accent) theme.accent else textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(14), 0, dp(14), 0)
            background = boxBg(
                if (accent) theme.cardActive else theme.cardInner,
                if (accent) theme.accent else theme.borderSubtle,
                12f,
                1f
            )
            setOnClickListener { onClick() }
        }
    }

    private fun boxBg(fill: Int, stroke: Int, radiusDp: Float, strokeDp: Float): GradientDrawable {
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
