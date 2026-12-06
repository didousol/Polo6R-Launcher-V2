package com.polo6r.launcher

import android.Manifest
import android.app.Activity
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.ContentObserver
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import java.util.Calendar
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class MainActivity : Activity(), LocationListener {

    private lateinit var prefs: LauncherPrefs
    private lateinit var mediaHelper: MediaControlHelper
    private lateinit var rootContainer: FrameLayout
    private lateinit var dashboard: DashboardView
    private var navigationCenter: NavigationCenterView? = null
    private var dockAppPicker: DockAppPickerView? = null
    private var settingsView: SettingsView? = null
    private lateinit var locationManager: LocationManager

    private var navCenterOpen = false
    private var userOpenedMapSessionAtMs = 0L
    private var lastDismissedNavUpdatedAtMs = 0L
    private var lastAutoLocationUpdateMs = 0L
    private var lastFixSummary = "En attente du signal GPS..."
    private var hasGpsFix = false
    private var latestLat = 34.7449
    private var latestLon = 8.0606
    private var latestSpeedKmh: Float? = null
    private var latestBearing: Float? = null
    private var lastTripLocation: Location? = null

    private var mcuHeadlightsOn: Boolean? = null
    private var mcuLeftBlinker: Boolean = false
    private var mcuRightBlinker: Boolean = false
    private var lastObservedBrightness: Int = -1
    private var brightnessDropHeadlights: Boolean = false
    private var receiverRegistered = false
    private var settingsObserverRegistered = false

    private val uiHandler = Handler(Looper.getMainLooper())
    private val settingsObserver = object : ContentObserver(uiHandler) {
        override fun onChange(selfChange: Boolean) {
            checkSystemBrightnessAndIllKeys()
            checkSystemTurnSignalKeys()
            evaluateAutoNightMode()
            applyTurnSignalsToDashboard()
        }
    }

    private val headlightReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val action = intent.action ?: return
            when (action) {
                UiModeManager.ACTION_ENTER_CAR_MODE,
                UiModeManager.ACTION_EXIT_CAR_MODE,
                Intent.ACTION_CONFIGURATION_CHANGED -> {
                    checkSystemBrightnessAndIllKeys()
                    checkSystemTurnSignalKeys()
                    evaluateAutoNightMode()
                    applyTurnSignalsToDashboard()
                }
                else -> {
                    val state = extractHeadlightExtra(intent)
                    if (state != null) {
                        mcuHeadlightsOn = state
                    } else {
                        checkSystemBrightnessAndIllKeys()
                    }
                    val turnPair = extractTurnSignalExtra(intent)
                    if (turnPair != null) {
                        mcuLeftBlinker = turnPair.first
                        mcuRightBlinker = turnPair.second
                    } else {
                        checkSystemTurnSignalKeys()
                    }
                    evaluateAutoNightMode()
                    applyTurnSignalsToDashboard()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        prefs = LauncherPrefs(this)
        mediaHelper = MediaControlHelper(this)
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        latestLat = prefs.savedLocation.latitude
        latestLon = prefs.savedLocation.longitude

        rootContainer = FrameLayout(this)
        dashboard = DashboardView(this, prefs, mediaHelper) { action -> handleAction(action) }
        rootContainer.addView(
            dashboard,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        rootContainer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            layoutNavigationCenter()
        }

        setContentView(rootContainer)
        applyImmersiveFullscreen()
        refreshInstalledNavPackageSet()
        registerHeadlightReceivers()
        checkSystemBrightnessAndIllKeys()
        checkSystemTurnSignalKeys()
        evaluateAutoNightMode()
        applyTurnSignalsToDashboard()
        requestLocationUpdates()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
        checkSystemBrightnessAndIllKeys()
        checkSystemTurnSignalKeys()
        evaluateAutoNightMode()
        applyTurnSignalsToDashboard()
        MediaNotificationListener.onNavNotificationChanged = {
            evaluateAutoNavCenter()
        }
        mediaHelper.startObserving {
            dashboard.refreshMediaNow()
        }
        evaluateAutoNavCenter()
        if (settingsView == null || settingsView?.visibility != View.VISIBLE) {
            dashboard.reloadConfig()
            dashboard.startAnimation()
            if (navCenterOpen) navigationCenter?.activate()
        } else {
            settingsView?.refreshCurrentTab()
        }
    }

    override fun onPause() {
        super.onPause()
        dashboard.stopAnimation()
        navigationCenter?.deactivate()
        mediaHelper.stopObserving()
        MediaNotificationListener.onNavNotificationChanged = null
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyImmersiveFullscreen()
        checkSystemBrightnessAndIllKeys()
        evaluateAutoNightMode()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveFullscreen()
    }

    private fun registerHeadlightReceivers() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_CONFIGURATION_CHANGED)
                addAction(UiModeManager.ACTION_ENTER_CAR_MODE)
                addAction(UiModeManager.ACTION_EXIT_CAR_MODE)
                addAction("com.ts.MainUI.ILL_STATE")
                addAction("com.ts.MainUI.action.ILL")
                addAction("com.ts.MainUI.TURN_SIGNAL")
                addAction("com.ts.MainUI.LIGHT_STATE")
                addAction("com.ts.MainUI.CAN_INFO")
                addAction("com.ts.can.TURN_LIGHT")
                addAction("com.ts.can.CanCommonInfo")
                addAction("com.ts.can.CAR_INFO")
                addAction("com.ts.can.LIGHT_INFO")
                addAction("com.ts.car.ill")
                addAction("com.ts.car.turn")
                addAction("com.ts.car.light")
                addAction("com.ts.ill.state")
                addAction("com.ts.canbus.CAR_INFO")
                addAction("com.tw.car.ill")
                addAction("com.tw.car.turn")
                addAction("com.tw.car.light")
                addAction("com.tw.canbus.action")
                addAction("com.xyauto.broadcast.ILL_STATE")
                addAction("com.xyauto.broadcast.TURN_SIGNAL")
                addAction("com.xyauto.broadcast.LIGHT")
                addAction("com.xyauto.broadcast.CANBUS_INFO")
                addAction("com.fyt.car.turn")
                addAction("com.fyt.canbus")
                addAction("com.microntek.ill")
                addAction("com.microntek.turn")
                addAction("com.microntek.canbus")
                addAction("com.forfan.car.ill")
                addAction("com.forfan.car.turn")
                addAction("com.syu.ms.canbus")
                addAction("com.syu.canbus.CAR_INFO")
                addAction("com.android.intent.action.HEADLIGHT_STATE_CHANGED")
                addAction("com.android.intent.action.TURN_SIGNAL_CHANGED")
                addAction("android.car.intent.action.TURN_SIGNAL")
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(headlightReceiver, filter, RECEIVER_EXPORTED)
                } else {
                    @Suppress("DEPRECATION")
                    registerReceiver(headlightReceiver, filter)
                }
                receiverRegistered = true
            } catch (_: Exception) {
            }
        }
        if (!settingsObserverRegistered) {
            try {
                contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, settingsObserver)
                contentResolver.registerContentObserver(Settings.Global.CONTENT_URI, true, settingsObserver)
                contentResolver.registerContentObserver(Settings.Secure.CONTENT_URI, true, settingsObserver)
                settingsObserverRegistered = true
            } catch (_: Exception) {
            }
        }
    }

    private fun readSystemOrGlobalInt(key: String): Int? {
        try {
            val sysVal = Settings.System.getInt(contentResolver, key, Int.MIN_VALUE)
            if (sysVal != Int.MIN_VALUE) return sysVal
        } catch (_: Exception) {
        }
        try {
            val globVal = Settings.Global.getInt(contentResolver, key, Int.MIN_VALUE)
            if (globVal != Int.MIN_VALUE) return globVal
        } catch (_: Exception) {
        }
        return null
    }

    private fun checkSystemTurnSignalKeys() {
        val leftKeys = listOf("left_turn", "ts_left_turn", "can_left_light", "turn_left", "car_left_turn")
        val rightKeys = listOf("right_turn", "ts_right_turn", "can_right_light", "turn_right", "car_right_turn")
        for (idx in leftKeys.indices) {
            val lVal = readSystemOrGlobalInt(leftKeys[idx])
            val rVal = readSystemOrGlobalInt(rightKeys[idx])
            if (lVal != null && lVal in 0..1 && rVal != null && rVal in 0..1) {
                mcuLeftBlinker = (lVal == 1)
                mcuRightBlinker = (rVal == 1)
                return
            }
        }
        val combinedKeys = listOf(
            "turn_signal", "car_turn", "ts_turn", "ts_turn_light",
            "can_turn_light", "blinker_state", "canbus_turn_signal", "car_light_turn"
        )
        for (key in combinedKeys) {
            val v = readSystemOrGlobalInt(key)
            if (v != null && v in 0..3) {
                mcuLeftBlinker = (v == 1 || v == 3)
                mcuRightBlinker = (v == 2 || v == 3)
                return
            }
        }
    }

    private fun extractTurnSignalExtra(intent: Intent): Pair<Boolean, Boolean>? {
        val extras = intent.extras ?: return null
        val action = intent.action ?: ""
        var left: Boolean? = null
        var right: Boolean? = null
        for (lk in listOf("left", "left_turn", "turn_left", "left_light", "leftLight", "leftBlinker", "ts_left", "l_turn")) {
            if (extras.containsKey(lk)) {
                @Suppress("DEPRECATION")
                left = anyToBool(extras.get(lk))
                break
            }
        }
        for (rk in listOf("right", "right_turn", "turn_right", "right_light", "rightLight", "rightBlinker", "ts_right", "r_turn")) {
            if (extras.containsKey(rk)) {
                @Suppress("DEPRECATION")
                right = anyToBool(extras.get(rk))
                break
            }
        }
        for (hk in listOf("hazard", "double_flash", "warning", "emergency", "double_light", "flash_both")) {
            if (extras.containsKey(hk)) {
                @Suppress("DEPRECATION")
                if (anyToBool(extras.get(hk)) == true) return true to true
            }
        }
        if (left != null || right != null) {
            return (left ?: false) to (right ?: false)
        }
        val combinedKeys = mutableListOf("turn", "turn_signal", "turn_light", "turnLight", "blinker", "direction", "signal", "light_state")
        if (action.contains("turn", ignoreCase = true) || action.contains("blinker", ignoreCase = true)) {
            combinedKeys.add("state")
        }
        for (k in combinedKeys) {
            if (!extras.containsKey(k)) continue
            @Suppress("DEPRECATION")
            val v = extras.get(k)
            when (v) {
                is Number -> {
                    val n = v.toInt()
                    if (n in 0..3) return (n == 1 || n == 3) to (n == 2 || n == 3)
                }
                is String -> {
                    val s = v.lowercase()
                    return when {
                        s.contains("both") || s.contains("hazard") || s == "3" -> true to true
                        s.contains("left") || s == "1" -> true to false
                        s.contains("right") || s == "2" -> false to true
                        else -> false to false
                    }
                }
            }
        }
        return null
    }

    private fun anyToBool(v: Any?): Boolean? = when (v) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v == "1" || v.equals("true", true) || v.equals("on", true)
        else -> null
    }

    private fun applyTurnSignalsToDashboard() {
        dashboard.setTurnSignals(mcuLeftBlinker, mcuRightBlinker)
        settingsView?.updateTurnSignalStatus(mcuLeftBlinker, mcuRightBlinker)
    }

    private fun checkSystemBrightnessAndIllKeys() {
        val illKeys = listOf("ill_state", "ill", "car_ill", "ts_ill", "xy_ill_state", "backlight_day_night")
        for (key in illKeys) {
            try {
                val v = Settings.System.getInt(contentResolver, key, -1)
                if (v == 0 || v == 1) {
                    mcuHeadlightsOn = (v == 1)
                    return
                }
            } catch (_: Exception) {
            }
        }

        // Fallback for TS7 units that dim screen brightness automatically when ILL wire receives 12V
        try {
            val brightness = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, -1)
            if (brightness >= 0) {
                if (lastObservedBrightness >= 0) {
                    val delta = lastObservedBrightness - brightness
                    if (delta >= 28 && brightness <= 105) {
                        brightnessDropHeadlights = true
                    } else if (delta <= -28 && brightness >= 95) {
                        brightnessDropHeadlights = false
                    }
                }
                lastObservedBrightness = brightness
            }
        } catch (_: Exception) {
        }
    }

    private fun extractHeadlightExtra(intent: Intent): Boolean? {
        val extras = intent.extras ?: return null
        val keys = listOf("state", "ill", "status", "night", "on", "illumination")
        for (k in keys) {
            if (!extras.containsKey(k)) continue
            @Suppress("DEPRECATION")
            val v = extras.get(k)
            when (v) {
                is Boolean -> return v
                is Int -> return v != 0
                is String -> return v == "1" || v.equals("true", true) || v.equals("on", true)
            }
        }
        return null
    }

    private fun isHardwareHeadlightsOn(): Boolean {
        val systemNight =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val uiModeMgr = getSystemService(UI_MODE_SERVICE) as? UiModeManager
        val carNight = uiModeMgr?.nightMode == UiModeManager.MODE_NIGHT_YES
        return (mcuHeadlightsOn == true) || brightnessDropHeadlights || systemNight || carNight
    }

    private fun isSunsetNightNow(): Boolean {
        val cal = Calendar.getInstance()
        val nowMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val sched = dashboard.currentSchedule()
        if (sched != null) {
            val fajrMins = parseHHmm(sched.fajr.timeText) ?: 340
            val maghribMins = parseHHmm(sched.maghrib.timeText) ?: 1110
            return nowMins >= maghribMins || nowMins < fajrMins
        }
        return nowMins >= 19 * 60 || nowMins < 6 * 60
    }

    private fun parseHHmm(text: String): Int? {
        val parts = text.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun evaluateAutoNightMode() {
        val hwLights = isHardwareHeadlightsOn()
        dashboard.setHeadlightsDetected(hwLights)
        when (prefs.nightModePolicy) {
            NightModePolicy.AUTO_HEADLIGHT -> {
                if (prefs.nightDimEnabled != hwLights) {
                    prefs.nightDimEnabled = hwLights
                    dashboard.invalidate()
                }
            }
            NightModePolicy.AUTO_SUNSET -> {
                val shouldDim = hwLights || isSunsetNightNow()
                if (prefs.nightDimEnabled != shouldDim) {
                    prefs.nightDimEnabled = shouldDim
                    dashboard.invalidate()
                }
            }
            NightModePolicy.MANUAL -> {
                // Keep user's manual nightDimEnabled toggle
            }
        }
        navigationCenter?.setNightMode(prefs.nightDimEnabled)
    }

    private fun layoutNavigationCenter() {
        val nav = navigationCenter ?: return
        val w = rootContainer.width
        val h = rootContainer.height
        if (w <= 0 || h <= 0) return

        val left = (w * 414f / 1280f).roundToInt()
        val top = (h * 78f / 720f).roundToInt()
        val navW = (w * (866f - 414f) / 1280f).roundToInt()
        val navH = (h * (516f - 78f) / 720f).roundToInt()

        val lp = (nav.layoutParams as? FrameLayout.LayoutParams) ?: FrameLayout.LayoutParams(navW, navH)
        if (lp.width != navW || lp.height != navH || lp.leftMargin != left || lp.topMargin != top) {
            lp.width = navW
            lp.height = navH
            lp.leftMargin = left
            lp.topMargin = top
            nav.layoutParams = lp
        }
    }

    private fun refreshInstalledNavPackageSet() {
        val discovered = mutableSetOf<String>()
        val intents = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=a")),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS)
        )
        for (i in intents) {
            try {
                val list = packageManager.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY)
                for (ri in list) {
                    val pkg = ri.activityInfo?.packageName
                    if (!pkg.isNullOrBlank() && pkg != packageName) discovered.add(pkg)
                }
            } catch (_: Exception) {
            }
        }
        MediaNotificationListener.dynamicNavPackages = discovered
    }

    private fun evaluateAutoNavCenter() {
        val liveNav = MediaNotificationListener.activeNavNotification
        val liveActive = liveNav != null &&
            (System.currentTimeMillis() - liveNav.updatedAtMs < 300_000L) &&
            (liveNav.updatedAtMs > lastDismissedNavUpdatedAtMs)
        val launchedMapRecently = userOpenedMapSessionAtMs > 0L &&
            (System.currentTimeMillis() - userOpenedMapSessionAtMs < 600_000L)
        val shouldShowMaps = liveActive || launchedMapRecently

        if (shouldShowMaps) {
            if (!navCenterOpen) {
                showNavigationCenter()
            } else {
                navigationCenter?.activate()
            }
        } else if (navCenterOpen) {
            hideNavigationCenter()
        }
    }

    private fun openPreferredMapApp() {
        refreshInstalledNavPackageSet()
        lastDismissedNavUpdatedAtMs = 0L
        val candidates = listOf(prefs.selectedNavPackage) +
            MediaNotificationListener.knownNavPackages +
            MediaNotificationListener.dynamicNavPackages
        for (pkg in candidates) {
            if (pkg.isBlank()) continue
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                prefs.selectedNavPackage = pkg
                userOpenedMapSessionAtMs = System.currentTimeMillis()
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
                return
            }
        }
        userOpenedMapSessionAtMs = System.currentTimeMillis()
        evaluateAutoNavCenter()
    }

    private fun dismissNavigationCenterToCar() {
        userOpenedMapSessionAtMs = 0L
        lastDismissedNavUpdatedAtMs =
            MediaNotificationListener.activeNavNotification?.updatedAtMs ?: System.currentTimeMillis()
        hideNavigationCenter()
    }

    private fun showNavigationCenter() {
        val nav = navigationCenter ?: NavigationCenterView(
            context = this,
            prefs = prefs,
            onOpenExternalMaps = { openPreferredMapApp() },
            onReturnToCar = { dismissNavigationCenterToCar() }
        ).also {
            navigationCenter = it
            it.visibility = View.GONE
            rootContainer.addView(it)
            dockAppPicker?.bringToFront()
            settingsView?.bringToFront()
        }

        layoutNavigationCenter()
        nav.applyTheme(DashboardThemes.fromId(prefs.selectedThemeId).withEffectiveIconPack(prefs.selectedIconPackId))
        nav.setNightMode(prefs.nightDimEnabled)
        navCenterOpen = true
        dashboard.setNavCenterActive(true)
        nav.updateGps(latestLat, latestLon, latestSpeedKmh, latestBearing, prefs.speedUnit)
        nav.visibility = View.VISIBLE
        nav.alpha = 0f
        nav.translationX = 90f
        nav.animate().translationX(0f).alpha(1f).setDuration(220L).start()
        nav.activate()
    }

    private fun hideNavigationCenter() {
        navCenterOpen = false
        dashboard.setNavCenterActive(false)
        val nav = navigationCenter ?: return
        nav.deactivate()
        nav.animate()
            .translationX(90f)
            .alpha(0f)
            .setDuration(180L)
            .withEndAction {
                if (!navCenterOpen) {
                    nav.visibility = View.GONE
                    nav.translationX = 0f
                }
            }
            .start()
    }

    private fun ensureDockAppPicker(): DockAppPickerView {
        return dockAppPicker ?: DockAppPickerView(
            context = this,
            prefs = prefs,
            onAppSelected = { chosenSlot, pkg ->
                if (chosenSlot < 0) {
                    closeDockAppPicker()
                    handleAction("dock_launch:$pkg")
                } else {
                    prefs.setDockPackage(chosenSlot, pkg)
                    dashboard.reloadDockSlots()
                    closeDockAppPicker()
                }
            },
            onResetSlot = { chosenSlot ->
                prefs.setDockPackage(chosenSlot, null)
                dashboard.reloadDockSlots()
                closeDockAppPicker()
            },
            onClose = { closeDockAppPicker() }
        ).also {
            dockAppPicker = it
            rootContainer.addView(
                it,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
    }

    private fun openDockAppPicker(slot: Int) {
        val picker = ensureDockAppPicker()
        picker.bringToFront()
        picker.openForSlot(slot)
        picker.visibility = View.VISIBLE
    }

    private fun openAppDrawer() {
        val picker = ensureDockAppPicker()
        picker.bringToFront()
        picker.openAppDrawer()
        picker.visibility = View.VISIBLE
    }

    private fun closeDockAppPicker() {
        dockAppPicker?.visibility = View.GONE
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }

    private fun requestLocationUpdates() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            dashboard.setGpsState(GpsState.PERMISSION_DENIED)
            updateDiagnostics("Permission de localisation refusée. Touchez pour autoriser.", false)
            requestPermissions(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                REQ_LOCATION_PERMISSION
            )
            return
        }

        try {
            locationManager.removeUpdates(this)
            val gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            val netEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

            if (!gpsEnabled && !netEnabled) {
                dashboard.setGpsState(GpsState.DISABLED)
                updateDiagnostics("GPS désactivé dans les paramètres système TS7.", false)
                return
            }

            if (gpsEnabled) {
                dashboard.setGpsState(GpsState.SEARCHING)
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 650L, 0f, this)
                locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let {
                    handleIncomingLocation(it, isCached = true)
                }
            } else {
                dashboard.setGpsState(GpsState.DISABLED)
            }

            if (netEnabled) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 15_000L, 100f, this)
                if (!hasGpsFix) {
                    locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)?.let {
                        handleIncomingLocation(it, isCached = true)
                    }
                }
            }
        } catch (_: SecurityException) {
            dashboard.setGpsState(GpsState.PERMISSION_DENIED)
            updateDiagnostics("Accès GPS non autorisé.", false)
        } catch (_: Exception) {
            dashboard.setGpsState(GpsState.DISABLED)
            updateDiagnostics("Récepteur GPS indisponible sur cet appareil.", false)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOCATION_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                requestLocationUpdates()
            } else {
                dashboard.setGpsState(GpsState.PERMISSION_DENIED)
                updateDiagnostics("Permission GPS refusée. Activez-la dans Paramètres > Applications.", false)
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_BACKGROUND && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            thread(isDaemon = true, name = "import-gallery-bg") {
                val ok = BackgroundManager.importFromUri(this, uri)
                runOnUiThread {
                    if (ok) {
                        prefs.backgroundMode = BackgroundMode.CUSTOM_IMAGE
                        prefs.backgroundTitle = "Image Galerie"
                        dashboard.reloadConfig()
                        settingsView?.refreshCurrentTab()
                        Toast.makeText(this, "Fond d’écran importé", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Impossible de charger cette image", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onLocationChanged(location: Location) {
        handleIncomingLocation(location, isCached = false)
    }

    private fun handleIncomingLocation(location: Location, isCached: Boolean) {
        latestLat = location.latitude
        latestLon = location.longitude
        if (location.provider == LocationManager.GPS_PROVIDER) {
            hasGpsFix = true
            val speedKmh = if (location.hasSpeed()) location.speed * 3.6f else 0f
            latestSpeedKmh = speedKmh

            var deltaKm = 0.0
            if (!isCached && speedKmh > 2.5f) {
                val prev = lastTripLocation
                if (prev != null) {
                    val meters = prev.distanceTo(location)
                    if (meters in 1f..500f) deltaKm = meters / 1000.0
                }
                lastTripLocation = location
            } else if (!isCached) {
                lastTripLocation = location
            }

            val bearing = if (location.hasBearing()) location.bearing else null
            if (bearing != null) latestBearing = bearing
            dashboard.updateTelemetry(speedKmh, deltaKm, bearing)
            updateDiagnostics(
                "GPS actif • ${"%.4f".format(location.latitude)}, ${"%.4f".format(location.longitude)} • ${"%.1f".format(speedKmh)} km/h",
                true
            )
        }
        navigationCenter?.updateGps(latestLat, latestLon, latestSpeedKmh, latestBearing, prefs.speedUnit)

        val now = System.currentTimeMillis()
        if (prefs.locationMode == LocationMode.AUTO_GPS &&
            (now - lastAutoLocationUpdateMs > 60_000L || !isCached && lastAutoLocationUpdateMs == 0L)
        ) {
            lastAutoLocationUpdateMs = now
            LocationHelper.resolveCityFromCoordinates(this, location) { resolved ->
                runOnUiThread {
                    if (prefs.locationMode == LocationMode.AUTO_GPS) {
                        prefs.savedLocation = resolved
                        dashboard.reloadConfig()
                        evaluateAutoNightMode()
                        settingsView?.updateGpsDiagnostics(lastFixSummary, hasGpsFix)
                    }
                }
            }
        }
    }

    override fun onProviderDisabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            hasGpsFix = false
            latestSpeedKmh = null
            dashboard.setGpsState(GpsState.DISABLED)
            updateDiagnostics("GPS désactivé.", false)
        }
    }

    override fun onProviderEnabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            requestLocationUpdates()
        }
    }

    @Deprecated("Deprecated by Android")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    private fun updateDiagnostics(msg: String, ok: Boolean) {
        lastFixSummary = msg
        settingsView?.updateGpsDiagnostics(msg, ok)
    }

    private fun openSettings(tab: SettingsTab) {
        dashboard.stopAnimation()
        navigationCenter?.deactivate()
        val sv = settingsView ?: SettingsView(
            context = this,
            prefs = prefs,
            mediaHelper = mediaHelper,
            onBack = { closeSettings() },
            onConfigChanged = {
                dashboard.reloadConfig()
                evaluateAutoNightMode()
                val activeTheme = DashboardThemes.fromId(prefs.selectedThemeId)
                    .withEffectiveIconPack(prefs.selectedIconPackId)
                navigationCenter?.applyTheme(activeTheme)
            },
            onSystemAction = { act -> handleAction(act) }
        ).also {
            settingsView = it
            rootContainer.addView(
                it,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        sv.bringToFront()
        sv.updateGpsDiagnostics(lastFixSummary, hasGpsFix)
        sv.updateHeadlightStatus(dashboard.isHeadlightsDetected())
        sv.updateTurnSignalStatus(mcuLeftBlinker, mcuRightBlinker)
        sv.openTab(tab)
        sv.visibility = View.VISIBLE
    }

    private fun closeSettings() {
        settingsView?.let {
            it.visibility = View.GONE
            it.releaseViewsAndThumbs()
        }
        val activeTheme = DashboardThemes.fromId(prefs.selectedThemeId)
            .withEffectiveIconPack(prefs.selectedIconPackId)
        dashboard.reloadConfig()
        evaluateAutoNightMode()
        navigationCenter?.applyTheme(activeTheme)
        dashboard.startAnimation()
        if (navCenterOpen) navigationCenter?.activate()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val dp = dockAppPicker
        if (dp != null && dp.visibility == View.VISIBLE) {
            closeDockAppPicker()
            return
        }
        val sv = settingsView
        if (sv != null && sv.visibility == View.VISIBLE) {
            closeSettings()
            return
        }
        if (navCenterOpen) {
            dismissNavigationCenterToCar()
            return
        }
    }

    private fun handleAction(action: String) {
        try {
            if (action.startsWith("dock_pick:")) {
                val slot = action.substringAfter("dock_pick:").toIntOrNull() ?: return
                openDockAppPicker(slot)
                return
            }
            if (action.startsWith("dock_launch:")) {
                val pkg = action.substringAfter("dock_launch:")
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    if (MediaNotificationListener.isNavPackage(pkg)) {
                        prefs.selectedNavPackage = pkg
                        lastDismissedNavUpdatedAtMs = 0L
                        userOpenedMapSessionAtMs = System.currentTimeMillis()
                    } else {
                        userOpenedMapSessionAtMs = 0L
                    }
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                } else {
                    Toast.makeText(this, "Application introuvable", Toast.LENGTH_SHORT).show()
                }
                return
            }

            when (action) {
                "wifi" -> startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                "bluetooth" -> startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                "system_settings" -> startActivity(Intent(Settings.ACTION_SETTINGS))
                "location_settings" -> startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                "home_settings" -> startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                "open_notification_access" -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                "toggle_night_dim" -> {
                    prefs.nightDimEnabled = !prefs.nightDimEnabled
                    dashboard.invalidate()
                    navigationCenter?.setNightMode(prefs.nightDimEnabled)
                }
                "reset_dock" -> {
                    prefs.resetAllDockPackages()
                    dashboard.reloadDockSlots()
                    Toast.makeText(this, "Icônes du dock réinitialisées", Toast.LENGTH_SHORT).show()
                }
                "reset_trip" -> {
                    dashboard.resetTripTelemetry()
                    Toast.makeText(this, "Compteur trajet remis à zéro", Toast.LENGTH_SHORT).show()
                }
                "pick_background_gallery" -> {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                    }
                    startActivityForResult(intent, REQ_PICK_BACKGROUND)
                }
                "v2_settings" -> openSettings(SettingsTab.VEHICLES)
                "v2_settings_vehicles" -> openSettings(SettingsTab.VEHICLES)
                "v2_settings_themes" -> openSettings(SettingsTab.SPEEDOMETER)
                "v2_settings_prayer" -> openSettings(SettingsTab.PRAYER_LOCATION)
                "media_play_pause" -> {
                    mediaHelper.playPause()
                    dashboard.postDelayed({ dashboard.refreshMediaNow() }, 160L)
                }
                "media_prev" -> {
                    mediaHelper.previousTrack()
                    dashboard.postDelayed({ dashboard.refreshMediaNow() }, 200L)
                }
                "media_next" -> {
                    mediaHelper.nextTrack()
                    dashboard.postDelayed({ dashboard.refreshMediaNow() }, 200L)
                }
                "media_vol_up" -> {
                    mediaHelper.volumeUp()
                    dashboard.refreshMediaNow()
                }
                "media_vol_down" -> {
                    mediaHelper.volumeDown()
                    dashboard.refreshMediaNow()
                }
                "music_app_open" -> mediaHelper.openActiveMusicApp()
                "music_app_or_access" -> {
                    if (!mediaHelper.hasNotificationListenerAccess()) {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    } else {
                        mediaHelper.openActiveMusicApp()
                    }
                }
                "gps_retry" -> {
                    requestLocationUpdates()
                    Toast.makeText(this, "Actualisation du signal GPS...", Toast.LENGTH_SHORT).show()
                }
                "gps_refresh_location" -> {
                    lastAutoLocationUpdateMs = 0L
                    requestLocationUpdates()
                    Toast.makeText(this, "Détection GPS de la position...", Toast.LENGTH_SHORT).show()
                }
                "home_refresh" -> {
                    userOpenedMapSessionAtMs = 0L
                    if (navCenterOpen) hideNavigationCenter()
                    dashboard.reloadConfig()
                    evaluateAutoNightMode()
                    Toast.makeText(this, "Tableau de bord actualisé", Toast.LENGTH_SHORT).show()
                }
                "apps" -> {
                    userOpenedMapSessionAtMs = 0L
                    openAppDrawer()
                }
                "maps", "nav_center_open" -> openPreferredMapApp()
                "phone" -> {
                    userOpenedMapSessionAtMs = 0L
                    startActivity(Intent(Intent.ACTION_DIAL))
                }
            }
        } catch (_: Exception) {
            Toast.makeText(
                this,
                "Application ou fonction non disponible sur cette unité TS7",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun openAppOrUrl(packageName: String, url: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            startActivity(launch)
        } else {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (receiverRegistered) {
            try {
                unregisterReceiver(headlightReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
        if (settingsObserverRegistered) {
            try {
                contentResolver.unregisterContentObserver(settingsObserver)
            } catch (_: Exception) {
            }
            settingsObserverRegistered = false
        }
        mediaHelper.stopObserving()
        dashboard.stopAnimation()
        navigationCenter?.destroyMap()
        settingsView?.releaseThumbs()
        try {
            locationManager.removeUpdates(this)
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val REQ_LOCATION_PERMISSION = 42
        private const val REQ_PICK_BACKGROUND = 43
    }
}
