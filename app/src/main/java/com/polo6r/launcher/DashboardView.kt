package com.polo6r.launcher

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class GpsState {
    SEARCHING,
    CONNECTED,
    DISABLED,
    PERMISSION_DENIED
}

private data class DockCustomSlot(
    val packageName: String,
    val label: String,
    val iconBitmap: Bitmap?
)

class DashboardView(
    context: Context,
    private val prefs: LauncherPrefs,
    private val mediaHelper: MediaControlHelper,
    private val onAction: (String) -> Unit
) : View(context) {

    private var theme: DashboardTheme = DashboardThemes.fromId(prefs.selectedThemeId)
        .withEffectiveIconPack(prefs.selectedIconPackId)
    private var roadStyle: RoadStyle = RoadStyle.fromId(prefs.selectedRoadStyleId)
    private var speedometerStyle: SpeedometerStyle = SpeedometerStyle.fromId(prefs.selectedSpeedometerStyleId)
    private var lang: AppLanguage = AppLanguage.fromCode(prefs.selectedLanguageCode)

    private val warmGold = Color.rgb(251, 191, 36)
    private val textPrimary = Color.rgb(241, 245, 249)
    private val textMuted = Color.rgb(148, 163, 184)
    private val statusGreen = Color.rgb(52, 211, 153)
    private val statusAmber = Color.rgb(251, 191, 36)
    private val statusRed = Color.rgb(248, 113, 113)

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val addGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
    private val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val tfRegular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val tfMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val tfBold = Typeface.create("sans-serif", Typeface.BOLD)

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
    private var dateFmt = SimpleDateFormat("EEE dd MMM yyyy", lang.locale)
    private val nowDate = Date()

    // Speed, compass & trip telemetry
    private var targetSpeedKmh = 0f
    private var displaySpeedKmh = 0f
    private var gpsState = GpsState.SEARCHING
    private var tripDistanceKm = 0.0
    private var maxSpeedKmh = 0f
    private var headingLabel = "--"

    // Separate road motion phase (moves ONLY when car moves) from ambient UI phase (equalizer/stars)
    private var roadPhase = 0f
    private var ambientPhase = 0f
    private var lastFrameMs = System.currentTimeMillis()
    private var isAnimating = false

    private var navCenterActive = false
    private var headlightsDetected = false
    private var leftBlinkerOn = false
    private var rightBlinkerOn = false

    // Vehicle bitmap + paint color + exact taillight LED overlay
    private var currentVehicle: VehicleModel = VehicleCatalog.findById(prefs.selectedVehicleId)
    private var currentCarColor: CarPaintColor = CarPaintColor.fromId(prefs.selectedCarColorId)
    private var vehicleBitmap: Bitmap? = null
    private var taillightOverlay: CarColorProcessor.TaillightOverlay? = null
    private var vehicleLoadToken = 0
    private val vehicleSrcRect = Rect()
    private val vehicleDstRect = RectF(528f, 332f, 752f, 488f)
    private val blinkerLeftSrcRect = Rect()
    private val blinkerRightSrcRect = Rect()
    private val blinkerLeftDstRect = RectF()
    private val blinkerRightDstRect = RectF()
    private val speedArcRect = RectF(472f, 112f, 808f, 448f)
    private val sportDialRect = RectF(526f, 88f, 754f, 316f)
    private val chronoDialRect = RectF(540f, 100f, 740f, 300f)
    private val twinLeftRect = RectF(478f, 102f, 622f, 246f)
    private val twinRightRect = RectF(658f, 102f, 802f, 246f)
    private val centerClipPath = Path()
    private val asphaltPath = Path()
    private val beamPath = Path()
    private val shadowRect = RectF()
    private val tireShadowRect = RectF()

    // Real Mosque & Per-Theme Scenic Road backdrop bitmaps
    private var mosqueBitmap: Bitmap? = null
    private val mosqueSrcRect = Rect()
    private val mosqueDstRect = RectF(20f, 80f, 396f, 252f)
    private var roadBackdropBitmap: Bitmap? = null
    private var loadedRoadBackdropId: String? = null
    private var roadLoadToken = 0
    private val roadBackdropSrcRect = Rect()
    private val roadBackdropDstRect = RectF(415f, 155f, 865f, 515f)
    private val roadFullSrcRect = Rect()
    private val roadFullDstRect = RectF(0f, 0f, 1280f, 676f)

    // Custom background bitmap cache
    private var customBgBitmap: Bitmap? = null
    private val bgSrcRect = Rect()
    private val bgDstRect = RectF(0f, 0f, 1280f, 720f)
    private var loadedBgMode: BackgroundMode? = null
    private var loadedBgTitle: String = ""

    // Prayer schedule cache
    private var cachedSchedule: PrayerSchedule? = null
    private var lastScheduleMinute = -1L
    private var lastScheduleKey = ""

    // Media & connectivity state cache
    private var wifiConnected = false
    private var bluetoothOn = false
    private var lastStatusCheckMs = 0L
    private var nowPlaying: NowPlayingState = mediaHelper.getNowPlaying(lang)
    private val artSrcRect = Rect()
    private val artDstRect = RectF()
    private var lastMediaCheckMs = 0L

    // Customizable Bottom Dock cache
    private val customDockSlots = arrayOfNulls<DockCustomSlot>(6)
    private val dockIconSrc = Rect()
    private val dockIconDst = RectF()

    // Touch & Long-press / tactile button press feedback
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var pressedDockSlot = -1
    private var pressedMediaBtn = -1
    private var longPressTriggered = false
    private val longPressRunnable = Runnable {
        if (pressedDockSlot in 0..5) {
            val slot = pressedDockSlot
            longPressTriggered = true
            pressedDockSlot = -1
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            invalidate()
            onAction("dock_pick:$slot")
        }
    }

    private val frameRunnable = Runnable { invalidate() }

    init {
        loadMosqueAssetAsync()
        loadRoadBackdropAsync(roadStyle)
        loadVehicleBitmapAsync(currentVehicle, currentCarColor)
        reloadCustomBackground()
        reloadDockSlots()
        refreshPrayerSchedule(force = true)
    }

    private fun loadMosqueAssetAsync() {
        thread(isDaemon = true, name = "mosque-asset") {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val mBmp = try {
                BitmapFactory.decodeResource(resources, R.drawable.img_mosque_real, opts)
            } catch (_: Throwable) {
                null
            }
            post {
                if (mBmp != null) {
                    mosqueBitmap = mBmp
                    mosqueSrcRect.set(0, 0, mBmp.width, mBmp.height)
                }
                invalidate()
            }
        }
    }

    private fun updateRoadSrcRects(rBmp: Bitmap, style: RoadStyle) {
        val w = rBmp.width.coerceAtLeast(1)
        val h = rBmp.height.coerceAtLeast(1)

        // Boxed mode (415..865 x 155..515 -> aspect 1.25)
        val boxTopNorm = (style.srcTopNorm * 0.62f).coerceIn(0f, 0.50f)
        val boxTopPx = (h * boxTopNorm).toInt().coerceIn(0, h - 1)
        val boxH = (h - boxTopPx).coerceAtLeast(1)
        val boxCropW = (boxH * (450f / 360f)).toInt().coerceIn(1, w)
        val boxCenterPx = (w * (0.5f + style.centerOffsetX)).toInt()
        val boxLeft = (boxCenterPx - boxCropW / 2).coerceIn(0, (w - boxCropW).coerceAtLeast(0))
        roadBackdropSrcRect.set(boxLeft, boxTopPx, boxLeft + boxCropW, h)

        // Panoramic full-width mode (0..1280 x 0..676 -> aspect 1.893)
        val panTopNorm = style.srcTopNorm.coerceIn(0f, 0.65f)
        val panTopPx = (h * panTopNorm).toInt().coerceIn(0, h - 1)
        val panH = (h - panTopPx).coerceAtLeast(1)
        val panAspect = 1280f / 676f
        val panCropW = (panH * panAspect).toInt()
        if (panCropW <= w) {
            val panCenterPx = (w * (0.5f + style.centerOffsetX)).toInt()
            val panLeft = (panCenterPx - panCropW / 2).coerceIn(0, (w - panCropW).coerceAtLeast(0))
            roadFullSrcRect.set(panLeft, panTopPx, panLeft + panCropW, h)
        } else {
            val adjCropH = (w / panAspect).toInt().coerceIn(1, panH)
            val adjTop = (h - adjCropH).coerceIn(0, (h - adjCropH).coerceAtLeast(0))
            roadFullSrcRect.set(0, adjTop, w, h)
        }
    }

    private fun loadRoadBackdropAsync(style: RoadStyle) {
        val resId = style.backdropResId
        if (style.id == loadedRoadBackdropId && (resId == null || roadBackdropBitmap != null)) return
        loadedRoadBackdropId = style.id
        val token = ++roadLoadToken
        if (resId == null) {
            val old = roadBackdropBitmap
            roadBackdropBitmap = null
            if (old != null && !old.isRecycled) old.recycle()
            invalidate()
            return
        }
        thread(isDaemon = true, name = "road-backdrop") {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val rBmp = try {
                BitmapFactory.decodeResource(resources, resId, opts)
            } catch (_: Throwable) {
                null
            }
            post {
                if (token != roadLoadToken) {
                    rBmp?.let { if (!it.isRecycled) it.recycle() }
                    return@post
                }
                val old = roadBackdropBitmap
                roadBackdropBitmap = rBmp
                if (rBmp != null) {
                    updateRoadSrcRects(rBmp, style)
                }
                if (old != null && old !== rBmp && !old.isRecycled) {
                    old.recycle()
                }
                invalidate()
            }
        }
    }

    fun setNavCenterActive(active: Boolean) {
        navCenterActive = active
        invalidate()
    }

    fun setHeadlightsDetected(on: Boolean) {
        if (headlightsDetected != on) {
            headlightsDetected = on
            invalidate()
        }
    }

    fun setTurnSignals(left: Boolean, right: Boolean) {
        if (leftBlinkerOn != left || rightBlinkerOn != right) {
            leftBlinkerOn = left
            rightBlinkerOn = right
            invalidate()
        }
    }

    fun isHeadlightsDetected(): Boolean = headlightsDetected

    fun currentSchedule(): PrayerSchedule? = cachedSchedule

    fun startAnimation() {
        if (!isAnimating) {
            isAnimating = true
            lastFrameMs = System.currentTimeMillis()
            removeCallbacks(frameRunnable)
            postInvalidateOnAnimation()
        }
    }

    fun stopAnimation() {
        isAnimating = false
        removeCallbacks(frameRunnable)
        removeCallbacks(longPressRunnable)
    }

    fun refreshMediaNow() {
        lastMediaCheckMs = 0L
        nowPlaying = mediaHelper.getNowPlaying(lang)
        invalidate()
    }

    fun reloadConfig() {
        theme = DashboardThemes.fromId(prefs.selectedThemeId)
            .withEffectiveIconPack(prefs.selectedIconPackId)
        val nextRoad = RoadStyle.fromId(prefs.selectedRoadStyleId)
        roadStyle = nextRoad
        loadRoadBackdropAsync(nextRoad)
        speedometerStyle = SpeedometerStyle.fromId(prefs.selectedSpeedometerStyleId)
        val nextLang = AppLanguage.fromCode(prefs.selectedLanguageCode)
        if (nextLang != lang) {
            lang = nextLang
            dateFmt = SimpleDateFormat("EEE dd MMM yyyy", lang.locale)
        }
        val nextVehicle = VehicleCatalog.findById(prefs.selectedVehicleId)
        val nextColor = CarPaintColor.fromId(prefs.selectedCarColorId)
        if (nextVehicle.id != currentVehicle.id || nextColor != currentCarColor || vehicleBitmap == null) {
            currentVehicle = nextVehicle
            currentCarColor = nextColor
            loadVehicleBitmapAsync(nextVehicle, nextColor)
        }
        reloadCustomBackground()
        reloadDockSlots()
        refreshPrayerSchedule(force = true)
        nowPlaying = mediaHelper.getNowPlaying(lang)
        invalidate()
    }

    fun reloadDockSlots() {
        val pm = context.packageManager
        for (i in 0..5) {
            val pkg = prefs.getDockPackage(i)
            if (pkg.isNullOrEmpty()) {
                customDockSlots[i]?.iconBitmap?.let { if (!it.isRecycled) it.recycle() }
                customDockSlots[i] = null
            } else {
                val existing = customDockSlots[i]
                if (existing != null && existing.packageName == pkg && existing.iconBitmap != null && !existing.iconBitmap.isRecycled) {
                    continue
                }
                existing?.iconBitmap?.let { if (!it.isRecycled) it.recycle() }
                customDockSlots[i] = try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    val label = pm.getApplicationLabel(appInfo).toString()
                    val bmp = drawableToBitmap(pm.getApplicationIcon(appInfo), 84)
                    DockCustomSlot(pkg, label, bmp)
                } catch (_: PackageManager.NameNotFoundException) {
                    null
                }
            }
        }
        invalidate()
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(c)
        return bmp
    }

    private fun reloadCustomBackground() {
        val mode = prefs.backgroundMode
        val title = prefs.backgroundTitle
        if (mode == loadedBgMode && title == loadedBgTitle && (mode == BackgroundMode.DEFAULT_COCKPIT || customBgBitmap != null)) {
            return
        }
        loadedBgMode = mode
        loadedBgTitle = title
        customBgBitmap?.let {
            if (!it.isRecycled) it.recycle()
        }
        customBgBitmap = null
        if (mode == BackgroundMode.CUSTOM_IMAGE) {
            val loaded = BackgroundManager.loadSavedBackground(context)
            if (loaded != null) {
                customBgBitmap = loaded
                bgSrcRect.set(0, 0, loaded.width, loaded.height)
            }
        }
    }

    fun updateTelemetry(kmh: Float, deltaKm: Double, bearingDeg: Float?) {
        targetSpeedKmh = kmh.coerceIn(0f, 260f)
        if (targetSpeedKmh > maxSpeedKmh) maxSpeedKmh = targetSpeedKmh
        tripDistanceKm += deltaKm
        if (bearingDeg != null && targetSpeedKmh > 3f) {
            val dirs = arrayOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
            val idx = (((bearingDeg % 360f) + 360f) % 360f / 45f).roundToInt() % 8
            headingLabel = dirs[idx]
        }
        gpsState = GpsState.CONNECTED
    }

    fun resetTripTelemetry() {
        tripDistanceKm = 0.0
        maxSpeedKmh = 0f
        invalidate()
    }

    fun setGpsState(state: GpsState) {
        gpsState = state
        if (state != GpsState.CONNECTED) {
            targetSpeedKmh = 0f
        }
        invalidate()
    }

    private fun loadVehicleBitmapAsync(vehicle: VehicleModel, paintColor: CarPaintColor) {
        val token = ++vehicleLoadToken
        thread(isDaemon = true, name = "car-recolor") {
            val raw = try {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(resources, vehicle.drawableResId, opts)
            } catch (_: OutOfMemoryError) {
                null
            }
            if (raw == null) return@thread

            val finalBmp = if (paintColor == CarPaintColor.ORIGINAL) {
                raw
            } else {
                val recolored = CarColorProcessor.applyPaintColor(raw, paintColor)
                if (recolored !== raw && !raw.isRecycled) raw.recycle()
                recolored
            }
            val overlay = try {
                CarColorProcessor.extractTaillightOverlay(finalBmp)
            } catch (_: Throwable) {
                null
            }

            post {
                if (token != vehicleLoadToken) {
                    if (!finalBmp.isRecycled) finalBmp.recycle()
                    overlay?.glowBitmap?.let { if (!it.isRecycled) it.recycle() }
                    overlay?.blinkerBitmap?.let { if (!it.isRecycled) it.recycle() }
                    return@post
                }
                val oldBmp = vehicleBitmap
                val oldOverlay = taillightOverlay
                vehicleBitmap = finalBmp
                taillightOverlay = overlay
                vehicleSrcRect.set(0, 0, finalBmp.width, finalBmp.height)
                val halfSrcW = finalBmp.width / 2
                blinkerLeftSrcRect.set(0, 0, halfSrcW, finalBmp.height)
                blinkerRightSrcRect.set(halfSrcW, 0, finalBmp.width, finalBmp.height)
                val midDstX = (vehicleDstRect.left + vehicleDstRect.right) * 0.5f
                blinkerLeftDstRect.set(vehicleDstRect.left, vehicleDstRect.top, midDstX, vehicleDstRect.bottom)
                blinkerRightDstRect.set(midDstX, vehicleDstRect.top, vehicleDstRect.right, vehicleDstRect.bottom)
                if (oldBmp != null && oldBmp !== finalBmp && !oldBmp.isRecycled) {
                    oldBmp.recycle()
                }
                if (oldOverlay != null && oldOverlay !== overlay) {
                    if (!oldOverlay.glowBitmap.isRecycled) oldOverlay.glowBitmap.recycle()
                    if (!oldOverlay.blinkerBitmap.isRecycled) oldOverlay.blinkerBitmap.recycle()
                }
                invalidate()
            }
        }
    }

    private fun refreshPrayerSchedule(force: Boolean = false) {
        val now = System.currentTimeMillis()
        val minuteBucket = now / 60_000L
        val loc = prefs.savedLocation
        val method = PrayerMethod.fromId(prefs.prayerMethodId)
        val key = "${loc.latitude},${loc.longitude},${loc.timeZoneId},${method.id},${prefs.useHanafiAsr},${lang.code}"
        if (force || minuteBucket != lastScheduleMinute || key != lastScheduleKey || cachedSchedule == null) {
            lastScheduleMinute = minuteBucket
            lastScheduleKey = key
            cachedSchedule = PrayerTimesCalculator.calculate(
                latitude = loc.latitude,
                longitude = loc.longitude,
                timeZoneId = loc.timeZoneId,
                method = method,
                useHanafiAsr = prefs.useHanafiAsr,
                nowMillis = now,
                lang = lang
            )
        }
    }

    private fun refreshPassiveStatus(nowMs: Long) {
        if (nowMs - lastStatusCheckMs >= 3000L) {
            lastStatusCheckMs = nowMs
            try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val net = cm?.activeNetwork
                val caps = cm?.getNetworkCapabilities(net)
                wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            } catch (_: Exception) {
                wifiConnected = false
            }
            try {
                val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                bluetoothOn = bm?.adapter?.isEnabled == true
            } catch (_: Exception) {
                bluetoothOn = false
            }
        }
        if (nowMs - lastMediaCheckMs >= 900L) {
            lastMediaCheckMs = nowMs
            nowPlaying = mediaHelper.getNowPlaying(lang)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val now = System.currentTimeMillis()
        val dt = ((now - lastFrameMs).coerceIn(1L, 60L)) / 1000f
        lastFrameMs = now
        nowDate.time = now

        displaySpeedKmh += (targetSpeedKmh - displaySpeedKmh) * min(1f, dt * 6f)
        if (displaySpeedKmh < 0.8f && targetSpeedKmh < 0.8f) displaySpeedKmh = 0f

        // Road & car motion advances ONLY when car actually moves (speed > 0.8 km/h), scaled by car speed!
        if (displaySpeedKmh > 0.8f) {
            val speedRate = displaySpeedKmh / 11f
            roadPhase = (roadPhase + dt * speedRate) % 1000f
        }
        ambientPhase = (ambientPhase + dt) % 1000f

        refreshPrayerSchedule()
        refreshPassiveStatus(now)

        canvas.save()
        canvas.scale(width / 1280f, height / 720f)

        drawBackdrop(canvas)
        drawTopBar(canvas)
        drawMosqueNextPrayerWidget(canvas)
        drawQuickControls(canvas)
        if (!navCenterActive) {
            drawCenterSpeedAndRoad(canvas)
        }
        drawUnifiedMediaCard(canvas)
        drawBottomDock(canvas)
        drawFooterBar(canvas)

        if (prefs.nightDimEnabled) {
            p.reset()
            p.color = Color.argb(90, 2, 5, 14)
            canvas.drawRect(0f, 0f, 1280f, 720f, p)
        }

        // Re-draw vivid headlight, taillight & turn-signal luminescence ABOVE night veil
        val anyTurnSignal = leftBlinkerOn || rightBlinkerOn
        if (!navCenterActive && (headlightsDetected || prefs.nightDimEnabled || anyTurnSignal)) {
            drawVehicleLightsLuminousPass(canvas)
        }

        canvas.restore()

        if (isAnimating) {
            postInvalidateOnAnimation()
        }
    }

    private fun isBlinkLitNow(): Boolean = ((System.currentTimeMillis() / 360L) % 2L) == 0L

    private fun drawBackdrop(c: Canvas) {
        val bgBmp = customBgBitmap
        val hasCustomBg = (prefs.backgroundMode == BackgroundMode.CUSTOM_IMAGE && bgBmp != null && !bgBmp.isRecycled)
        val rBmp = roadBackdropBitmap
        val hasRoadPhoto = (rBmp != null && !rBmp.isRecycled && roadStyle.backdropResId != null)
        val mixRoad = prefs.mixRoadWithBackground

        if (hasCustomBg && bgBmp != null) {
            c.drawBitmap(bgBmp, bgSrcRect, bgDstRect, imgPaint)
            if (mixRoad && hasRoadPhoto && rBmp != null) {
                // Blend panoramic road scene into the custom wallpaper so both merge like one artwork
                imgPaint.alpha = 172
                c.drawBitmap(rBmp, roadFullSrcRect, roadFullDstRect, imgPaint)
                imgPaint.alpha = 255
            }
            val dimAlpha = if (mixRoad) (prefs.backgroundDimAlpha * 0.60f).toInt() else prefs.backgroundDimAlpha
            p.reset()
            p.color = Color.argb(dimAlpha, 3, 8, 20)
            c.drawRect(0f, 0f, 1280f, 720f, p)
        } else if (mixRoad && hasRoadPhoto && rBmp != null) {
            // Fill base underneath footer bar first
            p.reset(); p.color = theme.bgBase
            c.drawRect(0f, 0f, 1280f, 720f, p)

            // Full panoramic road background across the cockpit with horizon & lane aligned to vehicle
            c.drawBitmap(rBmp, roadFullSrcRect, roadFullDstRect, imgPaint)

            // Soft vignette on side/top periphery + smooth fade to theme base near footer
            val bR = Color.red(theme.bgBase)
            val bG = Color.green(theme.bgBase)
            val bB = Color.blue(theme.bgBase)
            bgPaint.shader = RadialGradient(
                640f, 340f, 720f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(42, bR, bG, bB),
                    Color.argb(122, bR, bG, bB)
                ),
                floatArrayOf(0.28f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, 1280f, 676f, bgPaint)
            bgPaint.shader = null

            bgPaint.shader = LinearGradient(
                0f, 610f, 0f, 676f,
                Color.TRANSPARENT,
                theme.bgBase,
                Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 610f, 1280f, 676f, bgPaint)
            bgPaint.shader = null
        } else {
            bgPaint.shader = LinearGradient(
                0f, 0f, 0f, 720f,
                theme.bgTop, theme.bgBase, Shader.TileMode.CLAMP
            )
            c.drawRect(0f, 0f, 1280f, 720f, bgPaint)
            bgPaint.shader = null

            if (mixRoad && roadStyle.backdropResId == null) {
                // Full-width panoramic Digital Cockpit grid horizon when Digital road theme is selected
                val hy = 276f
                drawLine(c, 0f, hy, 1280f, hy, Color.argb(120, 56, 189, 248), 1.5f)
                for (g in -9..9) {
                    drawLine(c, 640f + g * 24f, hy, 640f + g * 98f, 720f, Color.argb(36, 56, 189, 248), 1.1f)
                }
            }
        }

        val (gr, gg, gb) = theme.glowRgb
        glowPaint.shader = RadialGradient(
            640f, 340f, 390f,
            intArrayOf(Color.argb(46, gr, gg, gb), Color.argb(14, gr, gg, gb), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(640f, 340f, 390f, glowPaint)
        glowPaint.shader = null
    }

    private fun drawTopBar(c: Canvas) {
        p.reset()
        p.isAntiAlias = true
        p.color = Color.argb(215, Color.red(theme.bgBase), Color.green(theme.bgBase), Color.blue(theme.bgBase))
        c.drawRect(0f, 0f, 1280f, 62f, p)
        drawLine(c, 0f, 62f, 1280f, 62f, theme.borderSubtle, 1.5f)

        drawPill(c, 18f, 13f, 182f, 49f, theme.cardInner, theme.borderSubtle)
        drawCircleDot(c, 35f, 31f, 4.5f, theme.accent)
        drawText(c, "VAG LAUNCHER", 47f, 36f, 13.5f, textPrimary, tfBold)

        drawText(c, timeFmt.format(nowDate), 196f, 41f, 28f, textPrimary, tfBold)
        val formattedDate = dateFmt.format(nowDate).replaceFirstChar { it.uppercase(lang.locale) }
        drawText(c, formattedDate, 290f, 38f, 15.5f, textMuted, tfMedium)

        val blinkLit = isBlinkLitNow()
        if (leftBlinkerOn) {
            val lCol = if (blinkLit) Color.rgb(34, 238, 120) else Color.argb(75, 34, 238, 120)
            drawText(c, "◀", 514f, 40f, 21f, lCol, tfBold, Paint.Align.CENTER)
        }
        if (rightBlinkerOn) {
            val rCol = if (blinkLit) Color.rgb(34, 238, 120) else Color.argb(75, 34, 238, 120)
            drawText(c, "▶", 548f, 40f, 21f, rCol, tfBold, Paint.Align.CENTER)
        }

        if (headlightsDetected || prefs.nightDimEnabled) {
            drawStatusChip(
                c,
                576f,
                14f,
                82f,
                if (headlightsDetected) "ILL" else "NUIT",
                if (headlightsDetected) statusGreen else theme.accent
            )
        }

        drawStatusChip(c, 668f, 14f, 102f, "Wi-Fi", if (wifiConnected) statusGreen else textMuted)
        drawStatusChip(c, 780f, 14f, 92f, "BT", if (bluetoothOn) theme.accent else textMuted)
        val (gpsText, gpsColor) = when (gpsState) {
            GpsState.CONNECTED -> "GPS $headingLabel" to statusGreen
            GpsState.SEARCHING -> "GPS..." to statusAmber
            GpsState.DISABLED -> "GPS OFF" to statusRed
            GpsState.PERMISSION_DENIED -> "GPS !" to statusRed
        }
        drawStatusChip(c, 882f, 14f, 106f, gpsText, gpsColor)

        drawPill(c, 1002f, 12f, 1262f, 50f, theme.cardInner, theme.borderColor)
        drawText(
            c,
            "${currentVehicle.shortTitle}  ⚙",
            1132f,
            37f,
            16f,
            theme.accent,
            tfBold,
            Paint.Align.CENTER
        )
    }

    private fun drawStatusChip(c: Canvas, left: Float, top: Float, width: Float, label: String, dotColor: Int) {
        drawPill(c, left, top, left + width, top + 34f, theme.cardInner, theme.borderSubtle)
        drawCircleDot(c, left + 16f, top + 17f, 4f, dotColor)
        drawText(c, label, left + 28f, top + 23f, 14f, textPrimary, tfMedium)
    }

    /**
     * Real Photorealistic Mosque Next-Prayer Widget with dynamic clock/prayer time atmospheric lighting.
     */
    private fun drawMosqueNextPrayerWidget(c: Canvas) {
        drawPanel(c, 18f, 78f, 398f, 342f)
        val loc = prefs.savedLocation
        val schedule = cachedSchedule
        val modeTag = if (prefs.locationMode == LocationMode.AUTO_GPS) AppStrings.modeGps(lang) else AppStrings.modeManual(lang)

        val cal = Calendar.getInstance(TimeZone.getTimeZone(loc.timeZoneId)).apply {
            timeInMillis = nowDate.time
        }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60f + cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f
        val fajrM = schedule?.fajr?.minutesOfDay?.toFloat() ?: 310f
        val sunriseM = schedule?.sunrise?.minutesOfDay?.toFloat() ?: 395f
        val asrM = schedule?.asr?.minutesOfDay?.toFloat() ?: 945f
        val maghribM = schedule?.maghrib?.minutesOfDay?.toFloat() ?: 1105f
        val ishaM = schedule?.isha?.minutesOfDay?.toFloat() ?: 1190f

        // 0=DAWN, 1=DAY, 2=AFTERNOON, 3=SUNSET, 4=NIGHT
        val skyPhase = when {
            nowMin in (fajrM - 25f)..(sunriseM + 20f) -> 0
            nowMin in (sunriseM + 20f)..asrM -> 1
            nowMin in asrM..(maghribM - 25f) -> 2
            nowMin in (maghribM - 25f)..(maghribM + 35f) -> 3
            else -> 4
        }

        c.save()
        val widgetClip = Path().apply {
            addRoundRect(20f, 80f, 396f, 340f, 18f, 18f, Path.Direction.CW)
        }
        c.clipPath(widgetClip)

        // Draw Real Photorealistic Mosque Photo
        val mBmp = mosqueBitmap
        if (mBmp != null && !mBmp.isRecycled) {
            c.drawBitmap(mBmp, mosqueSrcRect, mosqueDstRect, imgPaint)
        }

        // Dynamic time-of-day sky & atmospheric lighting overlay over the real mosque photo
        val (topOverlay, botOverlay) = when (skyPhase) {
            0 -> Color.argb(140, 28, 22, 72) to Color.argb(135, 168, 82, 92)      // Dawn / Fajr
            1 -> Color.argb(55, 8, 28, 68) to Color.argb(115, 6, 16, 36)         // Crisp Daytime / Dhuhr
            2 -> Color.argb(75, 42, 32, 16) to Color.argb(125, 180, 108, 42)     // Golden Afternoon / Asr
            3 -> Color.argb(135, 48, 20, 68) to Color.argb(145, 224, 88, 36)     // Sunset / Maghrib
            else -> Color.argb(175, 4, 10, 28) to Color.argb(185, 6, 16, 40)     // Night / Isha
        }
        bgPaint.shader = LinearGradient(
            0f, 80f, 0f, 250f,
            intArrayOf(topOverlay, botOverlay, theme.bgBase),
            floatArrayOf(0f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(20f, 80f, 396f, 254f, bgPaint)
        bgPaint.shader = null

        // Top readability scrim for Next Prayer title & city
        bgPaint.shader = LinearGradient(
            20f, 80f, 20f, 146f,
            Color.argb(150, 2, 6, 18),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        c.drawRect(20f, 80f, 396f, 146f, bgPaint)
        bgPaint.shader = null

        // Celestial Sun / Moon & Stars synced to real clock
        if (skyPhase in 1..3) {
            val daySpan = (maghribM - sunriseM).coerceAtLeast(360f)
            val sunProg = ((nowMin - sunriseM) / daySpan).coerceIn(0f, 1f)
            val sunX = 286f + sunProg * 88f
            val sunY = 148f - sin(sunProg * Math.PI).toFloat() * 44f
            val sunCol = if (skyPhase == 3) Color.rgb(255, 132, 54) else Color.rgb(253, 224, 71)
            glowPaint.shader = RadialGradient(
                sunX, sunY, 32f,
                intArrayOf(Color.argb(160, Color.red(sunCol), Color.green(sunCol), Color.blue(sunCol)), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(sunX, sunY, 32f, glowPaint)
            glowPaint.shader = null
            drawCircleDot(c, sunX, sunY, 10f, sunCol)
        } else {
            val stars = listOf(298f to 98f, 324f to 114f, 348f to 94f, 276f to 118f, 368f to 120f)
            for ((idx, pt) in stars.withIndex()) {
                val tw = (170 * (0.65f + 0.35f * sin(ambientPhase * 2.4f + idx))).toInt().coerceIn(50, 210)
                drawCircleDot(c, pt.first, pt.second, 1.6f, Color.argb(tw, 241, 245, 249))
            }
            val nightSpan = (1440f - ishaM + fajrM).coerceAtLeast(300f)
            val elapsedNight = if (nowMin >= ishaM) nowMin - ishaM else (1440f - ishaM + nowMin)
            val moonProg = (elapsedNight / nightSpan).coerceIn(0f, 1f)
            val moonX = 312f + moonProg * 54f
            val moonY = 122f - sin(moonProg * Math.PI).toFloat() * 20f
            p.reset(); p.isAntiAlias = true
            p.color = warmGold
            c.drawCircle(moonX, moonY, 10.5f, p)
            p.color = Color.rgb(8, 16, 40)
            c.drawCircle(moonX + 4.5f, moonY - 2.5f, 9f, p)
        }

        // Bottom dark plate behind Next Prayer card
        p.reset(); p.isAntiAlias = true; p.color = theme.bgBase
        c.drawRect(20f, 242f, 396f, 340f, p)
        c.restore()

        drawText(c, AppStrings.nextPrayerHeader(lang), 36f, 108f, 13f, theme.accent, tfBold)
        drawText(c, "${loc.cityName} • $modeTag", 36f, 129f, 13f, textPrimary, tfMedium)

        if (schedule != null) {
            drawPill(c, 32f, 246f, 384f, 328f, theme.cardInner, theme.borderColor, 16f)
            drawText(c, schedule.nextPrayerName.uppercase(), 52f, 282f, 24f, textPrimary, tfBold)
            drawText(c, schedule.countdownLabel, 52f, 310f, 14f, theme.accent, tfMedium)

            drawText(
                c,
                schedule.nextPrayerTime,
                364f,
                302f,
                38f,
                textPrimary,
                tfBold,
                Paint.Align.RIGHT
            )
        }
    }

    private fun drawQuickControls(c: Canvas) {
        drawPanel(c, 18f, 356f, 398f, 516f)
        drawText(c, AppStrings.quickControls(lang), 38f, 386f, 14f, textMuted, tfBold)

        val nightSub = when {
            headlightsDetected && prefs.nightDimEnabled -> AppStrings.headlightsOnSub(lang)
            prefs.nightDimEnabled -> AppStrings.activeWord(lang)
            prefs.nightModePolicy == NightModePolicy.AUTO_HEADLIGHT -> AppStrings.headlightsAutoWaitSub(lang)
            else -> AppStrings.openWord(lang)
        }

        val titles = listOf(AppStrings.wifi(lang), AppStrings.bluetooth(lang), AppStrings.nightDim(lang))
        val subs = listOf(
            if (wifiConnected) AppStrings.connected(lang) else AppStrings.openWord(lang),
            if (bluetoothOn) AppStrings.enabledWord(lang) else AppStrings.openWord(lang),
            nightSub
        )
        val quickIconTypes = listOf(
            DashboardIconType.WIFI,
            DashboardIconType.BLUETOOTH,
            DashboardIconType.NIGHT
        )
        for (i in 0..2) {
            val left = 34f + i * 118f
            val right = left + 108f
            val isNightActive = (i == 2 && (prefs.nightDimEnabled || headlightsDetected))
            drawPill(
                c,
                left,
                400f,
                right,
                498f,
                if (isNightActive) theme.cardActive else theme.cardInner,
                if (isNightActive) theme.accent else theme.borderSubtle,
                16f
            )
            DashboardIconRenderer.drawThemedIcon(
                c = c,
                type = quickIconTypes[i],
                cx = (left + right) / 2f,
                cy = 430f,
                size = 38f,
                theme = theme,
                active = isNightActive || (i == 0 && wifiConnected) || (i == 1 && bluetoothOn)
            )
            drawText(c, titles[i], (left + right) / 2f, 469f, 14.5f, textPrimary, tfBold, Paint.Align.CENTER)
            drawText(c, subs[i], (left + right) / 2f, 487f, 11f, if (i == 2 && headlightsDetected) statusGreen else textMuted, tfMedium, Paint.Align.CENTER)
        }
    }

    private fun drawCenterSpeedAndRoad(c: Canvas) {
        val seamlessUnified = prefs.mixRoadWithBackground
        if (seamlessUnified) {
            // Subtle open panoramic framing without an opaque cutout box so the road blends seamlessly with the background
            p.reset()
            p.isAntiAlias = true
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.2f
            p.color = Color.argb(72, Color.red(theme.borderColor), Color.green(theme.borderColor), Color.blue(theme.borderColor))
            c.drawRoundRect(414f, 78f, 866f, 516f, 20f, 20f, p)
            p.style = Paint.Style.FILL
        } else {
            drawPanel(c, 414f, 78f, 866f, 516f)
        }

        c.save()
        centerClipPath.reset()
        centerClipPath.addRoundRect(415f, 79f, 865f, 515f, 19f, 19f, Path.Direction.CW)
        c.clipPath(centerClipPath)

        drawRealisticRoadStage(c)

        // Trip & Max telemetry cleanly placed at top corners (no Car <-> Nav toggle!)
        drawText(c, String.format(Locale.US, "%.1f km", tripDistanceKm), 434f, 108f, 12.5f, textMuted, tfBold)
        drawText(c, "MAX ${maxSpeedKmh.roundToInt()}", 846f, 108f, 12.5f, textMuted, tfBold, Paint.Align.RIGHT)

        drawSpeedometerGauge(c)

        drawRearViewVehicle(c)
        c.restore()
    }

    private fun drawSpeedometerGauge(c: Canvas) {
        if (speedometerStyle == SpeedometerStyle.OFF) return

        val unit = prefs.speedUnit
        val shownSpeed = if (gpsState == GpsState.CONNECTED) {
            if (unit == SpeedUnit.MPH) displaySpeedKmh * 0.621371f else displaySpeedKmh
        } else {
            -1f
        }
        val speedText = if (shownSpeed >= 0f) shownSpeed.roundToInt().toString() else "--"
        val progress = (displaySpeedKmh / 240f).coerceIn(0f, 1f)
        val (gpsMsg, gpsMsgColor) = when (gpsState) {
            GpsState.CONNECTED -> AppStrings.gpsActive(lang) to statusGreen
            GpsState.SEARCHING -> AppStrings.gpsSearching(lang) to statusAmber
            GpsState.DISABLED -> AppStrings.gpsDisabled(lang) to statusRed
            GpsState.PERMISSION_DENIED -> AppStrings.gpsDenied(lang) to statusRed
        }

        when (speedometerStyle) {
            SpeedometerStyle.OFF -> Unit

            SpeedometerStyle.MINIMAL_PILL -> {
                drawPill(c, 536f, 88f, 744f, 166f, Color.argb(185, 8, 15, 32), theme.borderSubtle, 20f)
                drawText(c, speedText, 622f, 140f, 44f, textPrimary, tfBold, Paint.Align.RIGHT)
                drawText(c, unit.label, 632f, 134f, 15f, theme.accent, tfBold, Paint.Align.LEFT)
                drawCircleDot(c, 642f, 150f, 3.5f, gpsMsgColor)
                drawText(c, gpsMsg, 652f, 154f, 10.5f, gpsMsgColor, tfBold, Paint.Align.LEFT)
                drawLine(c, 556f, 160f, 724f, 160f, Color.argb(55, 148, 163, 184), 3.5f)
                if (progress > 0.005f) {
                    drawLine(c, 556f, 160f, 556f + 168f * progress, 160f, theme.accent, 3.5f)
                }
            }

            SpeedometerStyle.DIGITAL_HUD -> {
                drawPill(c, 466f, 88f, 814f, 188f, Color.argb(195, 6, 12, 26), theme.borderColor, 18f)
                drawText(c, speedText, 640f, 146f, 54f, textPrimary, tfBold, Paint.Align.CENTER)
                drawText(c, unit.label, 728f, 132f, 16f, theme.accent, tfBold, Paint.Align.LEFT)
                drawText(c, gpsMsg, 728f, 150f, 10.5f, gpsMsgColor, tfBold, Paint.Align.LEFT)

                // 18-segment VAG Virtual Cockpit LED speed bar
                val segCount = 18
                val filledSegs = (progress * segCount).roundToInt()
                val segStartX = 486f
                val segW = 13.5f
                val segGap = 3.8f
                for (i in 0 until segCount) {
                    val sx = segStartX + i * (segW + segGap)
                    val segColor = when {
                        i >= filledSegs -> Color.argb(48, 148, 163, 184)
                        i >= 14 -> statusRed
                        i >= 10 -> theme.secondaryAccent
                        else -> theme.accent
                    }
                    p.reset(); p.isAntiAlias = true
                    p.color = segColor
                    c.drawRoundRect(sx, 164f, sx + segW, 176f, 3f, 3f, p)
                }
            }

            SpeedometerStyle.ARC_CLASSIC -> {
                p.reset()
                p.isAntiAlias = true
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = 9f
                p.color = Color.argb(48, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
                c.drawArc(speedArcRect, 172f, 196f, false, p)

                val cx = 640f
                val cy = 280f
                for (i in 0..20) {
                    val angleDeg = 172.0 + i * 9.8
                    val rad = Math.toRadians(angleDeg)
                    val rOuter = 158f
                    val rInner = if (i % 4 == 0) 143f else 150f
                    val tickColor = if (i % 4 == 0) theme.borderColor else Color.argb(80, 148, 163, 184)
                    drawLine(
                        c,
                        cx + cos(rad).toFloat() * rOuter,
                        cy + sin(rad).toFloat() * rOuter,
                        cx + cos(rad).toFloat() * rInner,
                        cy + sin(rad).toFloat() * rInner,
                        tickColor,
                        if (i % 4 == 0) 2.5f else 1.5f
                    )
                }

                if (progress > 0.005f) {
                    p.color = theme.accent
                    p.strokeWidth = 7.5f
                    c.drawArc(speedArcRect, 172f, 196f * progress, false, p)
                }
                p.style = Paint.Style.FILL

                drawText(c, speedText, 640f, 224f, 68f, textPrimary, tfBold, Paint.Align.CENTER)
                drawText(c, unit.label, 640f, 249f, 17f, theme.accent, tfBold, Paint.Align.CENTER)
                drawText(c, gpsMsg, 640f, 268f, 11f, gpsMsgColor, tfBold, Paint.Align.CENTER)
            }

            SpeedometerStyle.SPORT_RING -> {
                val cx = 640f
                val cy = 202f
                p.reset(); p.isAntiAlias = true
                p.color = Color.argb(175, 5, 10, 24)
                c.drawCircle(cx, cy, 114f, p)

                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = 10f
                p.color = Color.argb(46, 148, 163, 184)
                c.drawArc(sportDialRect, 135f, 270f, false, p)

                // Redline sector (top 25%)
                p.color = Color.argb(95, 248, 113, 113)
                c.drawArc(sportDialRect, 338f, 67f, false, p)

                if (progress > 0.005f) {
                    p.color = if (progress > 0.75f) statusRed else theme.accent
                    p.strokeWidth = 10f
                    c.drawArc(sportDialRect, 135f, 270f * progress, false, p)
                }

                for (i in 0..24) {
                    val deg = 135.0 + i * 11.25
                    val rad = Math.toRadians(deg)
                    val rOut = 104f
                    val rIn = if (i % 4 == 0) 90f else 97f
                    val col = if (i >= 19) statusRed else if (i % 4 == 0) textPrimary else Color.argb(110, 148, 163, 184)
                    drawLine(
                        c,
                        cx + cos(rad).toFloat() * rOut,
                        cy + sin(rad).toFloat() * rOut,
                        cx + cos(rad).toFloat() * rIn,
                        cy + sin(rad).toFloat() * rIn,
                        col,
                        if (i % 4 == 0) 2.4f else 1.3f
                    )
                }

                // Glowing sweeping motorsport needle tip
                val needleRad = Math.toRadians(135.0 + 270.0 * progress)
                drawLine(
                    c,
                    cx + cos(needleRad).toFloat() * 68f,
                    cy + sin(needleRad).toFloat() * 68f,
                    cx + cos(needleRad).toFloat() * 102f,
                    cy + sin(needleRad).toFloat() * 102f,
                    statusRed,
                    3.5f
                )
                p.style = Paint.Style.FILL

                drawText(c, speedText, cx, cy + 12f, 54f, textPrimary, tfBold, Paint.Align.CENTER)
                drawText(c, unit.label, cx, cy + 36f, 15f, theme.accent, tfBold, Paint.Align.CENTER)
                drawText(c, gpsMsg, cx, cy + 58f, 10.5f, gpsMsgColor, tfBold, Paint.Align.CENTER)
            }

            SpeedometerStyle.TWIN_TURBO -> {
                // Left Gauge: Speed Dial
                val lcx = 550f
                val lcy = 174f
                val rcx = 730f
                val rcy = 174f
                val dynProg = if (displaySpeedKmh > 0.8f) ((displaySpeedKmh % 48f) / 48f * 0.72f + progress * 0.28f).coerceIn(0f, 1f) else 0.08f

                // Connecting bridge
                drawPill(c, 588f, 148f, 692f, 200f, Color.argb(180, 6, 12, 26), theme.borderSubtle, 14f)
                drawText(c, gpsMsg, 640f, 178f, 9.5f, gpsMsgColor, tfBold, Paint.Align.CENTER)
                drawText(c, headingLabel, 640f, 193f, 11f, theme.accent, tfBold, Paint.Align.CENTER)

                fun drawTwinDial(x: Float, y: Float, rectF: RectF, prog: Float, gLabel: String, gVal: String) {
                    p.reset(); p.isAntiAlias = true
                    p.color = Color.argb(190, 5, 10, 24)
                    c.drawCircle(x, y, 74f, p)
                    p.style = Paint.Style.STROKE
                    p.strokeCap = Paint.Cap.ROUND
                    p.strokeWidth = 7f
                    p.color = Color.argb(50, 148, 163, 184)
                    c.drawArc(rectF, 135f, 270f, false, p)
                    if (prog > 0.005f) {
                        p.color = if (prog > 0.78f) statusRed else theme.accent
                        c.drawArc(rectF, 135f, 270f * prog, false, p)
                    }
                    p.style = Paint.Style.FILL
                    drawText(c, gVal, x, y + 10f, 34f, textPrimary, tfBold, Paint.Align.CENTER)
                    drawText(c, gLabel, x, y + 32f, 11.5f, theme.accent, tfBold, Paint.Align.CENTER)
                }

                drawTwinDial(lcx, lcy, twinLeftRect, progress, unit.label, speedText)
                drawTwinDial(
                    rcx,
                    rcy,
                    twinRightRect,
                    dynProg,
                    "DRIVE",
                    if (displaySpeedKmh > 0.8f) "${(dynProg * 7).roundToInt()}K" else "IDLE"
                )
            }

            SpeedometerStyle.NEON_CYBER -> {
                // Futuristic angled cyber HUD bracket
                drawPill(c, 476f, 88f, 804f, 182f, Color.argb(165, 4, 10, 22), theme.borderSubtle, 10f)
                val bracketCol = theme.accent
                // Corner tech brackets
                drawLine(c, 476f, 108f, 476f, 88f, bracketCol, 3f)
                drawLine(c, 476f, 88f, 502f, 88f, bracketCol, 3f)
                drawLine(c, 804f, 108f, 804f, 88f, bracketCol, 3f)
                drawLine(c, 778f, 88f, 804f, 88f, bracketCol, 3f)
                drawLine(c, 476f, 162f, 476f, 182f, bracketCol, 3f)
                drawLine(c, 476f, 182f, 502f, 182f, bracketCol, 3f)
                drawLine(c, 804f, 162f, 804f, 182f, bracketCol, 3f)
                drawLine(c, 778f, 182f, 804f, 182f, bracketCol, 3f)

                drawText(c, speedText, 588f, 152f, 56f, textPrimary, tfBold, Paint.Align.RIGHT)
                drawText(c, unit.label.uppercase(), 602f, 134f, 16f, theme.accent, tfBold, Paint.Align.LEFT)
                drawText(c, gpsMsg, 602f, 154f, 11f, gpsMsgColor, tfBold, Paint.Align.LEFT)

                // Cyber scanline speed bar
                drawLine(c, 496f, 169f, 784f, 169f, Color.argb(55, 148, 163, 184), 5f)
                if (progress > 0.005f) {
                    drawLine(c, 496f, 169f, 496f + 288f * progress, 169f, theme.secondaryAccent, 5f)
                    drawCircleDot(c, 496f + 288f * progress, 169f, 5f, Color.WHITE)
                }
            }

            SpeedometerStyle.RETRO_VAG_LCD -> {
                // Iconic VW Golf / Polo MFA Retro LCD cluster block
                drawPill(c, 498f, 88f, 782f, 184f, Color.rgb(16, 26, 20), Color.rgb(74, 222, 128), 12f)
                drawText(c, "MFA  •  $gpsMsg", 516f, 108f, 10.5f, Color.rgb(134, 239, 172), tfBold)
                drawText(c, speedText, 640f, 156f, 54f, Color.rgb(220, 252, 231), Typeface.MONOSPACE, Paint.Align.CENTER)
                drawText(c, unit.label, 764f, 154f, 14f, Color.rgb(134, 239, 172), Typeface.MONOSPACE, Paint.Align.RIGHT)
                val cells = 14
                val lit = (progress * cells).roundToInt()
                for (i in 0 until cells) {
                    val sx = 516f + i * 18.2f
                    p.reset(); p.isAntiAlias = true
                    p.color = if (i < lit) Color.rgb(74, 222, 128) else Color.argb(45, 74, 222, 128)
                    c.drawRect(sx, 166f, sx + 14f, 175f, p)
                }
            }

            SpeedometerStyle.PRO_CORNER_BADGE -> {
                // Compact corner pill keeping sky & road 90% open
                drawPill(c, 428f, 118f, 578f, 174f, Color.argb(185, 6, 12, 26), theme.borderColor, 16f)
                drawText(c, speedText, 488f, 157f, 34f, textPrimary, tfBold, Paint.Align.RIGHT)
                drawText(c, unit.label, 496f, 152f, 13f, theme.accent, tfBold, Paint.Align.LEFT)
                drawCircleDot(c, 558f, 146f, 4.5f, gpsMsgColor)
            }

            SpeedometerStyle.ANALOG_NEEDLE_PRO -> {
                val cx = 640f
                val cy = 198f
                p.reset(); p.isAntiAlias = true
                p.color = Color.argb(205, 5, 10, 22)
                c.drawCircle(cx, cy, 106f, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2.4f
                p.color = theme.borderColor
                c.drawCircle(cx, cy, 106f, p)

                // Minor (every 10 km/h) & Major (every 20 km/h) ticks from 0..240
                for (step in 0..24) {
                    val deg = 135.0 + step * (270.0 / 24.0)
                    val rad = Math.toRadians(deg)
                    val isMajor = step % 2 == 0
                    val rOut = 97f
                    val rIn = if (isMajor) 84f else 90f
                    val tickCol = when {
                        step >= 20 -> statusRed
                        isMajor -> textPrimary
                        else -> Color.argb(120, 148, 163, 184)
                    }
                    drawLine(
                        c,
                        cx + cos(rad).toFloat() * rOut,
                        cy + sin(rad).toFloat() * rOut,
                        cx + cos(rad).toFloat() * rIn,
                        cy + sin(rad).toFloat() * rIn,
                        tickCol,
                        if (isMajor) 2.2f else 1.2f
                    )
                    if (step % 4 == 0) {
                        val labelVal = (step * 10).toString()
                        val lr = 68f
                        drawText(
                            c,
                            labelVal,
                            cx + cos(rad).toFloat() * lr,
                            cy + sin(rad).toFloat() * lr + 4f,
                            10f,
                            if (step >= 20) statusRed else textMuted,
                            tfBold,
                            Paint.Align.CENTER
                        )
                    }
                }

                // Sweeping red pointer needle from center hub
                val needleRad = Math.toRadians(135.0 + 270.0 * progress)
                drawLine(
                    c,
                    cx - cos(needleRad).toFloat() * 14f,
                    cy - sin(needleRad).toFloat() * 14f,
                    cx + cos(needleRad).toFloat() * 84f,
                    cy + sin(needleRad).toFloat() * 84f,
                    Color.argb(95, 248, 113, 113),
                    7f
                )
                drawLine(
                    c,
                    cx - cos(needleRad).toFloat() * 14f,
                    cy - sin(needleRad).toFloat() * 14f,
                    cx + cos(needleRad).toFloat() * 84f,
                    cy + sin(needleRad).toFloat() * 84f,
                    statusRed,
                    3.2f
                )
                p.style = Paint.Style.FILL
                drawCircleDot(c, cx, cy, 8f, Color.rgb(30, 41, 59))
                drawCircleDot(c, cx, cy, 4f, theme.accent)

                // Digital inlay in lower dial sector
                drawPill(c, cx - 44f, cy + 38f, cx + 44f, cy + 78f, Color.argb(210, 8, 15, 32), theme.borderSubtle, 10f)
                drawText(c, "$speedText ${unit.label}", cx, cy + 59f, 15f, textPrimary, tfBold, Paint.Align.CENTER)
                drawText(c, gpsMsg, cx, cy + 73f, 8.5f, gpsMsgColor, tfBold, Paint.Align.CENTER)
            }

            SpeedometerStyle.AUDI_VIRTUAL_ARC -> {
                // Dual angled lateral telemetry wings framing centered HUD speed
                drawPill(c, 558f, 90f, 722f, 186f, Color.argb(185, 6, 12, 26), theme.borderColor, 18f)
                drawText(c, speedText, 640f, 146f, 52f, textPrimary, tfBold, Paint.Align.CENTER)
                drawText(c, unit.label.uppercase(), 640f, 166f, 13f, theme.accent, tfBold, Paint.Align.CENTER)
                drawText(c, gpsMsg, 640f, 180f, 9.5f, gpsMsgColor, tfBold, Paint.Align.CENTER)

                val wingBars = 9
                val litSpeedBars = (progress * wingBars).roundToInt()
                val dynPowerProg = if (displaySpeedKmh > 0.8f) ((displaySpeedKmh % 48f) / 48f * 0.65f + progress * 0.35f).coerceIn(0f, 1f) else 0.1f
                val litPowerBars = (dynPowerProg * wingBars).roundToInt()
                for (i in 0 until wingBars) {
                    val y = 174f - i * 9.5f
                    val slant = i * 3.8f
                    val colL = when {
                        i >= litSpeedBars -> Color.argb(46, 148, 163, 184)
                        i >= 7 -> statusRed
                        else -> theme.accent
                    }
                    val colR = when {
                        i >= litPowerBars -> Color.argb(46, 148, 163, 184)
                        i >= 7 -> statusAmber
                        else -> theme.secondaryAccent
                    }
                    drawLine(c, 472f + slant, y, 542f + slant * 0.35f, y, colL, 5.5f)
                    drawLine(c, 738f - slant * 0.35f, y, 808f - slant, y, colR, 5.5f)
                }
                drawText(c, "SPEED", 488f, 194f, 9.5f, textMuted, tfBold, Paint.Align.LEFT)
                drawText(c, "BOOST", 792f, 194f, 9.5f, textMuted, tfBold, Paint.Align.RIGHT)
            }

            SpeedometerStyle.PORSCHE_CHRONO -> {
                val cx = 640f
                val cy = 200f
                p.reset(); p.isAntiAlias = true
                p.color = Color.argb(198, 8, 12, 20)
                c.drawCircle(cx, cy, 108f, p)

                // Outer Sport Chrono metallic bezel
                p.style = Paint.Style.STROKE
                p.strokeWidth = 3f
                p.color = warmGold
                c.drawCircle(cx, cy, 108f, p)
                p.strokeWidth = 1.2f
                p.color = Color.argb(100, 255, 255, 255)
                c.drawCircle(cx, cy, 94f, p)

                // 60 fine stopwatch perimeter ticks
                for (i in 0 until 60) {
                    val rad = Math.toRadians(i * 6.0 - 90.0)
                    val isFive = i % 5 == 0
                    val rO = 104f
                    val rI = if (isFive) 95f else 99f
                    drawLine(
                        c,
                        cx + cos(rad).toFloat() * rO,
                        cy + sin(rad).toFloat() * rO,
                        cx + cos(rad).toFloat() * rI,
                        cy + sin(rad).toFloat() * rI,
                        if (isFive) warmGold else Color.argb(110, 148, 163, 184),
                        if (isFive) 2.2f else 1.0f
                    )
                }

                // Sweeping chrono accent arc
                p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = 7f
                p.color = Color.argb(42, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
                c.drawArc(chronoDialRect, 135f, 270f, false, p)
                if (progress > 0.005f) {
                    p.color = theme.accent
                    c.drawArc(chronoDialRect, 135f, 270f * progress, false, p)
                }
                p.style = Paint.Style.FILL

                // 12 o'clock chrono top marker triangle
                asphaltPath.reset()
                asphaltPath.moveTo(cx, cy - 103f)
                asphaltPath.lineTo(cx - 6f, cy - 114f)
                asphaltPath.lineTo(cx + 6f, cy - 114f)
                asphaltPath.close()
                p.color = statusRed
                c.drawPath(asphaltPath, p)

                drawText(c, "CHRONO", cx, cy - 44f, 9.5f, warmGold, tfBold, Paint.Align.CENTER)
                drawText(c, speedText, cx, cy + 12f, 52f, textPrimary, tfBold, Paint.Align.CENTER)
                drawText(c, unit.label.uppercase(), cx, cy + 36f, 13.5f, theme.accent, tfBold, Paint.Align.CENTER)
                drawText(c, gpsMsg, cx, cy + 56f, 9.5f, gpsMsgColor, tfBold, Paint.Align.CENTER)
            }
        }
    }

    private fun drawRealisticRoadStage(c: Canvas) {
        val rs = roadStyle
        val hasPhotoBackdrop = (roadBackdropBitmap != null && !roadBackdropBitmap!!.isRecycled && rs.backdropResId != null)
        val seamlessUnified = prefs.mixRoadWithBackground
        val horizonY = if (hasPhotoBackdrop) {
            if (seamlessUnified) {
                val span = (1f - rs.srcTopNorm).coerceAtLeast(0.2f)
                (((rs.roadHorizonNorm - rs.srcTopNorm) / span) * 676f).coerceIn(235f, 385f)
            } else {
                val boxTop = (rs.srcTopNorm * 0.62f).coerceIn(0f, 0.50f)
                val span = (1f - boxTop).coerceAtLeast(0.2f)
                (155f + ((rs.roadHorizonNorm - boxTop) / span) * 360f).coerceIn(245f, 395f)
            }
        } else {
            276f
        }
        val roadBottomY = 515f
        val vpX = 640f

        val rBmp = roadBackdropBitmap
        if (seamlessUnified && hasPhotoBackdrop) {
            // Full panoramic road is already rendered in drawBackdrop(); keep center transparent with a subtle road-bottom grounding gradient
            roadPaint.shader = LinearGradient(
                0f, 455f, 0f, 515f,
                Color.TRANSPARENT,
                Color.argb(72, 2, 6, 16),
                Shader.TileMode.CLAMP
            )
            c.drawRect(415f, 455f, 865f, 515f, roadPaint)
            roadPaint.shader = null
        } else {
            // Fill top sky above photo smoothly with cockpit theme gradient
            roadPaint.shader = LinearGradient(
                0f, 79f, 0f, roadBottomY,
                intArrayOf(theme.bgBase, rs.skyColor, rs.shoulderColor),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(415f, 79f, 865f, roadBottomY, roadPaint)
            roadPaint.shader = null

            if (hasPhotoBackdrop && rBmp != null) {
                // Boxed scenic road photo mode
                c.drawBitmap(rBmp, roadBackdropSrcRect, roadBackdropDstRect, imgPaint)
                roadPaint.shader = LinearGradient(
                    0f, 155f, 0f, 232f,
                    intArrayOf(theme.bgBase, Color.argb(145, Color.red(theme.bgBase), Color.green(theme.bgBase), Color.blue(theme.bgBase)), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawRect(415f, 155f, 865f, 232f, roadPaint)
                roadPaint.shader = null

                roadPaint.shader = LinearGradient(
                    0f, 455f, 0f, 515f,
                    Color.TRANSPARENT,
                    Color.argb(115, 2, 6, 16),
                    Shader.TileMode.CLAMP
                )
                c.drawRect(415f, 455f, 865f, 515f, roadPaint)
                roadPaint.shader = null
            } else {
                // Digital Cockpit Neon Horizon Grid Theme (no photo)
                glowPaint.shader = RadialGradient(
                    vpX, horizonY, 210f,
                    intArrayOf(Color.argb(120, 56, 189, 248), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.save()
                c.scale(1.6f, 0.4f, vpX, horizonY)
                c.drawCircle(vpX, horizonY, 210f, glowPaint)
                c.restore()
                glowPaint.shader = null

                drawLine(c, 415f, horizonY, 865f, horizonY, Color.argb(160, 56, 189, 248), 1.8f)
                for (g in -5..5) {
                    val topX = vpX + g * 18f
                    val botX = vpX + g * 74f
                    drawLine(c, topX, horizonY, botX, roadBottomY, Color.argb(48, 56, 189, 248), 1.2f)
                }

                // Painted asphalt polygon ONLY for procedural Digital Cockpit mode
                asphaltPath.reset()
                asphaltPath.moveTo(576f, horizonY)
                asphaltPath.lineTo(704f, horizonY)
                asphaltPath.lineTo(870f, roadBottomY)
                asphaltPath.lineTo(410f, roadBottomY)
                asphaltPath.close()

                roadPaint.shader = LinearGradient(
                    0f, horizonY, 0f, roadBottomY,
                    intArrayOf(Color.argb(80, Color.red(rs.asphaltTop), Color.green(rs.asphaltTop), Color.blue(rs.asphaltTop)), rs.asphaltTop, rs.asphaltBottom),
                    floatArrayOf(0f, 0.25f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawPath(asphaltPath, roadPaint)
                roadPaint.shader = null
            }
        }

        // Subtle animated speed-motion elements integrated directly ON the real photo road (stationary when speed == 0!)
        val motionPhase = roadPhase % 1f
        val moving = displaySpeedKmh > 0.8f
        val lr = Color.red(rs.lampGlowColor)
        val lg = Color.green(rs.lampGlowColor)
        val lb = Color.blue(rs.lampGlowColor)
        val cr = Color.red(rs.centerMarkColor)
        val cg = Color.green(rs.centerMarkColor)
        val cb = Color.blue(rs.centerMarkColor)

        if (!hasPhotoBackdrop) {
            val er = Color.red(rs.edgeLineColor)
            val eg = Color.green(rs.edgeLineColor)
            val eb = Color.blue(rs.edgeLineColor)
            roadPaint.shader = LinearGradient(
                0f, horizonY, 0f, roadBottomY,
                Color.argb(20, er, eg, eb),
                rs.edgeLineColor,
                Shader.TileMode.CLAMP
            )
            roadPaint.strokeWidth = 2.8f
            roadPaint.style = Paint.Style.STROKE
            c.drawLine(578f, horizonY, 420f, roadBottomY, roadPaint)
            c.drawLine(702f, horizonY, 860f, roadBottomY, roadPaint)
            roadPaint.style = Paint.Style.FILL
            roadPaint.shader = null
        }

        // Animated lane dashes & roadside motion indicators when driving
        for (i in 0..7) {
            val tRaw = ((i / 8f) + motionPhase) % 1f
            val t = tRaw * tRaw
            val y = horizonY + t * (roadBottomY - horizonY)
            val leftEdge = 594f - t * 150f
            val rightEdge = 686f + t * 150f

            if (moving || !hasPhotoBackdrop) {
                val dashH = 5f + t * 18f
                val dashW = 2.0f + t * 4.2f
                val maxAlpha = if (hasPhotoBackdrop) 165 else 235
                val dashAlpha = (t * maxAlpha).toInt().coerceIn(0, maxAlpha)
                drawLine(
                    c,
                    vpX,
                    y,
                    vpX,
                    (y + dashH).coerceAtMost(roadBottomY),
                    Color.argb(dashAlpha, cr, cg, cb),
                    dashW
                )
            }

            if (moving && t > 0.16f) {
                val markerAlpha = (t * if (hasPhotoBackdrop) 130 else 195).toInt().coerceIn(10, 200)
                drawCircleDot(c, leftEdge, y, 1.4f + t * 2.0f, Color.argb(markerAlpha, lr, lg, lb))
                drawCircleDot(c, rightEdge, y, 1.4f + t * 2.0f, Color.argb(markerAlpha, lr, lg, lb))
            }

            if (displaySpeedKmh > 25f && t > 0.22f) {
                val windAlpha = (((displaySpeedKmh - 25f) / 135f).coerceIn(0.12f, 0.75f) * t * 145).toInt()
                val streakLen = 10f + t * 28f
                drawLine(c, leftEdge - 22f, y, leftEdge - 30f, y + streakLen, Color.argb(windAlpha, 186, 230, 253), 1.6f)
                drawLine(c, rightEdge + 22f, y, rightEdge + 30f, y + streakLen, Color.argb(windAlpha, 186, 230, 253), 1.6f)
            }
        }
    }

    private fun drawRearViewVehicle(c: Canvas) {
        val moving = displaySpeedKmh > 0.8f
        val progress = (displaySpeedKmh / 240f).coerceIn(0f, 1f)
        val bob = if (moving) sin(roadPhase * 9.0).toFloat() * min(2.6f, displaySpeedKmh / 48f) else 0f
        val sway = if (moving) sin(roadPhase * 2.8).toFloat() * min(1.6f, displaySpeedKmh / 90f) else 0f
        val dynScale = 1f - progress * 0.025f

        c.save()
        c.translate(sway, bob)
        c.scale(dynScale, dynScale, 640f, 488f)

        // Realistic ground-contact shadow layering: soft underbody + crisp left/right tire contact patches
        p.reset(); p.isAntiAlias = true
        p.color = Color.argb(150, 2, 4, 10)
        shadowRect.set(530f, 466f, 750f, 492f)
        c.drawOval(shadowRect, p)

        p.color = Color.argb(235, 1, 2, 6)
        tireShadowRect.set(554f, 474f, 594f, 488f)
        c.drawOval(tireShadowRect, p)
        tireShadowRect.set(686f, 474f, 726f, 488f)
        c.drawOval(tireShadowRect, p)

        val (gr, gg, gb) = theme.glowRgb
        glowPaint.shader = RadialGradient(
            640f, 482f, 138f,
            intArrayOf(Color.argb(64, gr, gg, gb), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.save()
        c.scale(1f, 0.25f, 640f, 482f)
        c.drawCircle(640f, 482f, 138f, glowPaint)
        c.restore()
        glowPaint.shader = null

        val bmp = vehicleBitmap
        if (bmp != null && !bmp.isRecycled) {
            c.drawBitmap(bmp, vehicleSrcRect, vehicleDstRect, imgPaint)
        }

        // Animated spinning rear tire tread lines ONLY when car moves
        if (moving) {
            val tireCenters = listOf(574f, 706f)
            val treadPhase = (roadPhase * 2.4f) % 1f
            val alpha = (95 + (displaySpeedKmh * 1.1f).toInt()).coerceIn(95, 210)
            for (tx in tireCenters) {
                for (step in 0..3) {
                    val f = (treadPhase + step / 4f) % 1f
                    val ty = 456f + f * 24f
                    drawLine(c, tx - 13f, ty, tx + 13f, ty, Color.argb(alpha, 203, 213, 225), 1.9f)
                }
            }
        }

        c.restore()
    }

    /**
     * Drawn AFTER night veil so car headlights, red LED taillights, and amber left/right blinkers
     * ("clignotant") glow unmistakably on the vehicle and road!
     */
    private fun drawVehicleLightsLuminousPass(c: Canvas) {
        val moving = displaySpeedKmh > 0.8f
        val progress = (displaySpeedKmh / 240f).coerceIn(0f, 1f)
        val bob = if (moving) sin(roadPhase * 9.0).toFloat() * min(2.6f, displaySpeedKmh / 48f) else 0f
        val sway = if (moving) sin(roadPhase * 2.8).toFloat() * min(1.6f, displaySpeedKmh / 90f) else 0f
        val dynScale = 1f - progress * 0.025f
        val lightsOn = headlightsDetected || prefs.nightDimEnabled
        val blinkLit = isBlinkLitNow()

        c.save()
        centerClipPath.reset()
        centerClipPath.addRoundRect(415f, 79f, 865f, 515f, 19f, 19f, Path.Direction.CW)
        c.clipPath(centerClipPath)

        if (lightsOn) {
            // Forward Headlight Beams projecting onto road ahead of the car
            beamPath.reset()
            beamPath.moveTo(566f, 412f)
            beamPath.lineTo(602f, 336f)
            beamPath.lineTo(678f, 336f)
            beamPath.lineTo(714f, 412f)
            beamPath.close()
            addGlowPaint.shader = LinearGradient(
                0f, 398f, 0f, 336f,
                Color.argb(128, 214, 240, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            c.drawPath(beamPath, addGlowPaint)
            addGlowPaint.shader = null
        }

        c.translate(sway, bob)
        c.scale(dynScale, dynScale, 640f, 488f)

        val tl = taillightOverlay
        val lx = vehicleDstRect.left + (tl?.leftXNorm ?: 0.24f) * vehicleDstRect.width()
        val ly = vehicleDstRect.top + (tl?.leftYNorm ?: 0.44f) * vehicleDstRect.height()
        val rx = vehicleDstRect.left + (tl?.rightXNorm ?: 0.76f) * vehicleDstRect.width()
        val ry = vehicleDstRect.top + (tl?.rightYNorm ?: 0.44f) * vehicleDstRect.height()
        val py = vehicleDstRect.top + (tl?.plateYNorm ?: 0.56f) * vehicleDstRect.height()

        if (lightsOn) {
            // Side headlight beam flare peeking from left & right front fenders
            for (fx in listOf(536f, 744f)) {
                addGlowPaint.shader = RadialGradient(
                    fx, 428f, 30f,
                    intArrayOf(Color.argb(135, 224, 242, 254), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawCircle(fx, 428f, 30f, addGlowPaint)
                addGlowPaint.shader = null
            }

            // Vivid Rear Taillight Crimson LED Blooms + Exact Pixel Overlay
            for ((tx, ty) in listOf(lx to ly, rx to ry)) {
                addGlowPaint.shader = RadialGradient(
                    tx, ty, 60f,
                    intArrayOf(
                        Color.argb(235, 255, 68, 42),
                        Color.argb(150, 239, 24, 24),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.save()
                c.scale(1.45f, 0.72f, tx, ty)
                c.drawCircle(tx, ty, 60f, addGlowPaint)
                c.restore()
                addGlowPaint.shader = null
            }

            if (tl != null && !tl.glowBitmap.isRecycled) {
                c.drawBitmap(tl.glowBitmap, vehicleSrcRect, vehicleDstRect, imgPaint)
            }

            // Cool-white LED rear license plate illumination
            addGlowPaint.shader = RadialGradient(
                640f, py, 26f,
                intArrayOf(Color.argb(145, 226, 244, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.save()
            c.scale(1.65f, 0.55f, 640f, py)
            c.drawCircle(640f, py, 26f, addGlowPaint)
            c.restore()
            addGlowPaint.shader = null

            // Red taillight reflection on the asphalt behind the bumper
            addGlowPaint.shader = RadialGradient(
                640f, 484f, 112f,
                intArrayOf(Color.argb(135, 239, 32, 32), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.save()
            c.scale(1.25f, 0.28f, 640f, 484f)
            c.drawCircle(640f, 484f, 112f, addGlowPaint)
            c.restore()
            addGlowPaint.shader = null
        }

        // Amber Turn Signals ("Clignotants" Left / Right) active in both Day & Night modes!
        if (blinkLit) {
            if (leftBlinkerOn) {
                drawAmberBlinkerSide(
                    c = c,
                    lampX = (lx - 10f).coerceAtLeast(vehicleDstRect.left + 18f),
                    lampY = ly,
                    mirrorX = vehicleDstRect.left + vehicleDstRect.width() * 0.14f,
                    mirrorY = vehicleDstRect.top + vehicleDstRect.height() * 0.30f,
                    groundX = 562f,
                    isLeft = true,
                    tl = tl
                )
            }
            if (rightBlinkerOn) {
                drawAmberBlinkerSide(
                    c = c,
                    lampX = (rx + 10f).coerceAtMost(vehicleDstRect.right - 18f),
                    lampY = ry,
                    mirrorX = vehicleDstRect.left + vehicleDstRect.width() * 0.86f,
                    mirrorY = vehicleDstRect.top + vehicleDstRect.height() * 0.30f,
                    groundX = 718f,
                    isLeft = false,
                    tl = tl
                )
            }
        }

        c.restore()
    }

    private fun drawAmberBlinkerSide(
        c: Canvas,
        lampX: Float,
        lampY: Float,
        mirrorX: Float,
        mirrorY: Float,
        groundX: Float,
        isLeft: Boolean,
        tl: CarColorProcessor.TaillightOverlay?
    ) {
        if (tl != null && !tl.blinkerBitmap.isRecycled) {
            if (isLeft) {
                c.drawBitmap(tl.blinkerBitmap, blinkerLeftSrcRect, blinkerLeftDstRect, imgPaint)
            } else {
                c.drawBitmap(tl.blinkerBitmap, blinkerRightSrcRect, blinkerRightDstRect, imgPaint)
            }
        }

        // Bright amber LED lamp cluster halo
        addGlowPaint.shader = RadialGradient(
            lampX, lampY, 54f,
            intArrayOf(
                Color.argb(250, 255, 198, 40),
                Color.argb(185, 255, 136, 0),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        c.save()
        c.scale(1.38f, 0.78f, lampX, lampY)
        c.drawCircle(lampX, lampY, 54f, addGlowPaint)
        c.restore()
        addGlowPaint.shader = null

        // Side-mirror amber LED turn repeater
        addGlowPaint.shader = RadialGradient(
            mirrorX, mirrorY, 18f,
            intArrayOf(Color.argb(235, 255, 185, 24), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(mirrorX, mirrorY, 18f, addGlowPaint)
        addGlowPaint.shader = null
        drawCircleDot(c, mirrorX, mirrorY, 3.2f, Color.rgb(255, 210, 65))

        // Amber indicator light reflection on asphalt beside the wheel
        addGlowPaint.shader = RadialGradient(
            groundX, 484f, 68f,
            intArrayOf(Color.argb(120, 255, 145, 0), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.save()
        c.scale(1.3f, 0.30f, groundX, 484f)
        c.drawCircle(groundX, 484f, 68f, addGlowPaint)
        c.restore()
        addGlowPaint.shader = null
    }

    /**
     * Clean Full-Height Media Card — NO upper mode/sync clutter!
     * Large song/video thumbnail + track title + artist + live equalizer + scrubbable progress + controls.
     */
    private fun drawUnifiedMediaCard(c: Canvas) {
        drawPanel(c, 882f, 78f, 1262f, 516f)
        val np = nowPlaying

        val isVideoLayout = np.isVideoSession && np.artwork != null && !np.artwork.isRecycled
        val artLeft = 898f
        val artTop = 94f
        val artRight = if (isVideoLayout) 1072f else 1024f
        val artBottom = if (isVideoLayout) 202f else 220f
        val artCenterX = (artLeft + artRight) * 0.5f
        val artCenterY = (artTop + artBottom) * 0.5f

        if (np.isPlaying) {
            val (gr, gg, gb) = theme.glowRgb
            glowPaint.shader = RadialGradient(
                artCenterX, artCenterY, 82f,
                intArrayOf(Color.argb(85, gr, gg, gb), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(artCenterX, artCenterY, 82f, glowPaint)
            glowPaint.shader = null
        }

        // Large Prominent Song / Video Thumbnail
        val art = np.artwork
        drawPill(
            c,
            artLeft,
            artTop,
            artRight,
            artBottom,
            theme.cardInner,
            if (np.isPlaying) theme.accent else theme.borderSubtle,
            16f
        )
        if (art != null && !art.isRecycled) {
            artSrcRect.set(0, 0, art.width, art.height)
            artDstRect.set(artLeft + 2f, artTop + 2f, artRight - 2f, artBottom - 2f)
            c.save()
            val artClip = Path().apply {
                addRoundRect(artDstRect, 14f, 14f, Path.Direction.CW)
            }
            c.clipPath(artClip)
            c.drawBitmap(art, artSrcRect, artDstRect, imgPaint)
            c.restore()

            if (isVideoLayout) {
                drawCircleDot(c, artCenterX, artCenterY, 17f, Color.argb(175, 2, 6, 23))
                drawText(c, if (np.isPlaying) "▶" else "❚❚", artCenterX + 1f, artCenterY + 6f, 15f, theme.accent, tfBold, Paint.Align.CENTER)
            }
        } else {
            // Sleek Album Vinyl Placeholder Thumbnail
            p.reset(); p.isAntiAlias = true
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2.6f
            p.color = Color.argb(135, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
            c.drawCircle(artCenterX, artCenterY, 44f, p)
            p.strokeWidth = 1.4f
            c.drawCircle(artCenterX, artCenterY, 30f, p)
            p.style = Paint.Style.FILL
            p.color = theme.accent
            c.drawCircle(artCenterX, artCenterY, 15f, p)
            drawText(c, if (np.isVideoSession) "▶" else "♫", artCenterX, artCenterY + 5f, 15f, theme.bgBase, tfBold, Paint.Align.CENTER)
        }

        // Clean Track Title & Artist beside thumbnail (no upper badge/option!)
        val infoX = artRight + 14f
        val maxLineChars = if (isVideoLayout) 13 else 16
        val (line1, line2) = splitTwoLines(np.title, maxLineChars)
        drawText(c, line1, infoX, 134f, 17.5f, textPrimary, tfBold)
        if (line2.isNotEmpty()) {
            drawText(c, line2, infoX, 158f, 16.5f, textPrimary, tfBold)
            if (np.artist.isNotEmpty()) {
                drawText(c, ellipsize(np.artist, maxLineChars + 3), infoX, 186f, 13f, textMuted, tfMedium)
            }
        } else if (np.artist.isNotEmpty()) {
            val sub = if (np.album.isNotEmpty()) "${np.artist} • ${np.album}" else np.artist
            drawText(c, ellipsize(sub, maxLineChars + 4), infoX, 166f, 13f, textMuted, tfMedium)
        }

        // Live Audio Equalizer Spectrum (y = 232..282)
        val barBaseY = 280f
        for (i in 0..19) {
            val bx = 900f + i * 17.4f
            val h = if (np.isPlaying) {
                10f + 38f * abs(sin(ambientPhase * 6.2f + i * 0.62f).toFloat())
            } else {
                7f + (i % 4) * 4f
            }
            p.reset(); p.isAntiAlias = true
            p.color = if (i % 2 == 0) theme.accent else theme.secondaryAccent
            c.drawRoundRect(bx, barBaseY - h, bx + 9f, barBaseY, 4f, 4f, p)
        }

        // Scrubbable Live Progress Bar (y = 294..326)
        val nowElapsed = SystemClock.elapsedRealtime()
        val posMs = np.estimatedPositionMs(nowElapsed)
        val durMs = np.durationMs
        val progFrac = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f

        drawLine(c, 900f, 302f, 1246f, 302f, Color.argb(60, 148, 163, 184), 6f)
        if (progFrac > 0.005f) {
            val fillX = 900f + (1246f - 900f) * progFrac
            drawLine(c, 900f, 302f, fillX, 302f, theme.accent, 6f)
            drawCircleDot(c, fillX, 302f, 6f, theme.accent)
        }
        if (durMs > 0L) {
            drawText(c, NowPlayingState.formatTime(posMs), 900f, 323f, 11.5f, textMuted, tfMedium)
            drawText(c, NowPlayingState.formatTime(durMs), 1246f, 323f, 11.5f, textMuted, tfMedium, Paint.Align.RIGHT)
        }

        // Big Tactile Transport Controls (y = 338..418) using theme-matched icons
        drawPill(
            c,
            898f,
            338f,
            1004f,
            418f,
            if (pressedMediaBtn == 0) theme.cardActive else theme.cardInner,
            if (pressedMediaBtn == 0) theme.accent else theme.borderSubtle,
            15f
        )
        DashboardIconRenderer.drawThemedIcon(c, DashboardIconType.PREV, 951f, 378f, 32f, theme)

        drawPill(
            c,
            1016f,
            338f,
            1128f,
            418f,
            if (np.isPlaying || pressedMediaBtn == 1) theme.cardActive else theme.cardInner,
            theme.accent,
            16f
        )
        DashboardIconRenderer.drawThemedIcon(
            c,
            if (np.isPlaying) DashboardIconType.PAUSE else DashboardIconType.PLAY,
            1072f,
            378f,
            34f,
            theme,
            active = true
        )

        drawPill(
            c,
            1140f,
            338f,
            1246f,
            418f,
            if (pressedMediaBtn == 2) theme.cardActive else theme.cardInner,
            if (pressedMediaBtn == 2) theme.accent else theme.borderSubtle,
            15f
        )
        DashboardIconRenderer.drawThemedIcon(c, DashboardIconType.NEXT, 1193f, 378f, 32f, theme)

        // Volume Row (y = 432..502)
        drawPill(
            c,
            898f,
            432f,
            976f,
            502f,
            if (pressedMediaBtn == 3) theme.cardActive else theme.cardInner,
            if (pressedMediaBtn == 3) theme.accent else theme.borderSubtle,
            15f
        )
        drawText(c, "VOL −", 937f, 473f, 14f, textPrimary, tfBold, Paint.Align.CENTER)

        drawPill(c, 986f, 432f, 1158f, 502f, theme.bgBase, theme.borderSubtle, 15f)
        val barLeft = 1002f
        val barRight = 1142f
        val barY = 480f
        drawLine(c, barLeft, barY, barRight, barY, Color.argb(65, 148, 163, 184), 6f)
        val fillRight = barLeft + (barRight - barLeft) * (np.volumePercent / 100f)
        if (np.volumePercent > 0) {
            drawLine(c, barLeft, barY, fillRight, barY, theme.accent, 6f)
        }
        drawText(c, AppStrings.volumeLabel(lang, np.volumePercent), 1072f, 461f, 13.5f, textPrimary, tfBold, Paint.Align.CENTER)

        drawPill(
            c,
            1168f,
            432f,
            1246f,
            502f,
            if (pressedMediaBtn == 4) theme.cardActive else theme.cardInner,
            if (pressedMediaBtn == 4) theme.accent else theme.borderSubtle,
            15f
        )
        drawText(c, "VOL +", 1207f, 473f, 14f, theme.accent, tfBold, Paint.Align.CENTER)
    }

    private fun drawBottomDock(c: Canvas) {
        drawPanel(c, 18f, 532f, 1262f, 662f, 20f)
        val defaultItems = AppStrings.dockItems(lang)
        val dockIconTypes = listOf(
            DashboardIconType.APPS,
            DashboardIconType.MAPS,
            DashboardIconType.PHONE,
            DashboardIconType.MUSIC,
            DashboardIconType.SYSTEM,
            DashboardIconType.SETTINGS
        )
        val step = (1262f - 18f) / 6f

        for (i in 0..5) {
            val left = 26f + i * step
            val right = left + step - 16f
            val custom = customDockSlots[i]
            val highlighted = (pressedDockSlot == i) || (custom == null && ((i == 5) || (i == 1 && navCenterActive)))
            drawPill(
                c,
                left,
                544f,
                right,
                650f,
                if (highlighted) theme.cardActive else theme.cardInner,
                if (highlighted) theme.accent else theme.borderSubtle,
                16f
            )
            val cx = (left + right) / 2f
            if (custom != null && custom.iconBitmap != null && !custom.iconBitmap.isRecycled) {
                val half = 25f
                dockIconSrc.set(0, 0, custom.iconBitmap.width, custom.iconBitmap.height)
                dockIconDst.set(cx - half, 554f, cx + half, 554f + half * 2f)
                c.drawBitmap(custom.iconBitmap, dockIconSrc, dockIconDst, imgPaint)
                drawText(c, ellipsize(custom.label, 13), cx, 634f, 14f, textPrimary, tfBold, Paint.Align.CENTER)
            } else {
                DashboardIconRenderer.drawThemedIcon(
                    c = c,
                    type = dockIconTypes[i],
                    cx = cx,
                    cy = 580f,
                    size = 46f,
                    theme = theme,
                    active = highlighted
                )
                drawText(c, defaultItems[i], cx, 634f, 14.5f, textPrimary, tfBold, Paint.Align.CENTER)
            }
        }
    }

    private fun drawFooterBar(c: Canvas) {
        drawLine(c, 0f, 676f, 1280f, 676f, theme.borderSubtle, 1f)
        drawText(c, "‹", 420f, 709f, 32f, textMuted, tfRegular, Paint.Align.CENTER)
        drawText(c, "⌂", 640f, 709f, 26f, theme.accent, tfBold, Paint.Align.CENTER)
        drawText(c, "▢", 860f, 709f, 24f, textMuted, tfRegular, Paint.Align.CENTER)
    }

    private fun drawPanel(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float = 20f) {
        p.reset()
        p.isAntiAlias = true
        p.color = if (prefs.mixRoadWithBackground) {
            // Frosted cockpit glass so panoramic road background seamlessly continues behind every panel
            val alpha = (Color.alpha(theme.cardFill) * 0.78f).toInt().coerceIn(135, 195)
            Color.argb(alpha, Color.red(theme.cardFill), Color.green(theme.cardFill), Color.blue(theme.cardFill))
        } else {
            theme.cardFill
        }
        c.drawRoundRect(l, t, r, b, radius, radius, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.4f
        p.color = theme.borderColor
        c.drawRoundRect(l, t, r, b, radius, radius, p)
        p.style = Paint.Style.FILL
    }

    private fun drawPill(
        c: Canvas,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        fillColor: Int,
        strokeColor: Int,
        radius: Float = 14f
    ) {
        p.reset()
        p.isAntiAlias = true
        p.color = fillColor
        c.drawRoundRect(l, t, r, b, radius, radius, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f
        p.color = strokeColor
        c.drawRoundRect(l, t, r, b, radius, radius, p)
        p.style = Paint.Style.FILL
    }

    private fun drawCircleDot(c: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        p.reset()
        p.isAntiAlias = true
        p.color = color
        c.drawCircle(cx, cy, radius, p)
    }

    private fun drawLine(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, strokeW: Float) {
        p.reset()
        p.isAntiAlias = true
        p.color = color
        p.strokeWidth = strokeW
        p.strokeCap = Paint.Cap.ROUND
        c.drawLine(x1, y1, x2, y2, p)
    }

    private fun drawText(
        c: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        typeface: Typeface = tfRegular,
        align: Paint.Align = Paint.Align.LEFT
    ) {
        p.reset()
        p.isAntiAlias = true
        p.color = color
        p.textSize = size
        p.typeface = typeface
        p.textAlign = align
        c.drawText(text, x, y, p)
    }

    private fun ellipsize(s: String, maxChars: Int): String =
        if (s.length <= maxChars) s else s.take(maxChars - 1) + "…"

    private fun splitTwoLines(s: String, maxLineChars: Int): Pair<String, String> {
        if (s.length <= maxLineChars) return s to ""
        val breakIdx = s.lastIndexOf(' ', maxLineChars).let {
            if (it > 4) it else maxLineChars
        }
        val first = s.substring(0, breakIdx).trim()
        val rest = s.substring(breakIdx).trim()
        return first to ellipsize(rest, maxLineChars)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (width == 0 || height == 0) return true
        val vx = event.x * 1280f / width
        val vy = event.y * 720f / height

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = vx
                touchDownY = vy
                longPressTriggered = false

                if (vy in 532f..666f && vx in 18f..1262f) {
                    val slot = ((vx - 18f) / ((1262f - 18f) / 6f)).toInt().coerceIn(0, 5)
                    pressedDockSlot = slot
                    removeCallbacks(longPressRunnable)
                    postDelayed(longPressRunnable, 480L)
                    invalidate()
                } else {
                    pressedDockSlot = -1
                }

                pressedMediaBtn = when {
                    vx in 882f..1262f && vy in 334f..424f -> when {
                        vx < 1010f -> 0
                        vx < 1134f -> 1
                        else -> 2
                    }
                    vx in 882f..1262f && vy in 425f..516f -> when {
                        vx < 982f -> 3
                        vx > 1162f -> 4
                        else -> -1
                    }
                    else -> -1
                }
                if (pressedMediaBtn != -1) invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(vx - touchDownX) > 26f || abs(vy - touchDownY) > 26f) {
                    if (pressedDockSlot != -1) {
                        pressedDockSlot = -1
                        removeCallbacks(longPressRunnable)
                        invalidate()
                    }
                    if (pressedMediaBtn != -1) {
                        pressedMediaBtn = -1
                        invalidate()
                    }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                pressedDockSlot = -1
                pressedMediaBtn = -1
                removeCallbacks(longPressRunnable)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                val wasSlot = pressedDockSlot
                val wasMedia = pressedMediaBtn
                pressedDockSlot = -1
                pressedMediaBtn = -1
                if (wasSlot != -1 || wasMedia != -1) invalidate()

                if (longPressTriggered) {
                    longPressTriggered = false
                    return true
                }

                handleTap(vx, vy)
                return true
            }
        }
        return true
    }

    private fun handleTap(x: Float, y: Float) {
        when {
            y in 0f..64f -> when {
                x in 665f..772f -> onAction("wifi")
                x in 778f..874f -> onAction("bluetooth")
                x in 880f..990f -> onAction("gps_retry")
                x >= 998f -> onAction("v2_settings_vehicles")
            }
            x in 18f..398f && y in 78f..342f -> onAction("v2_settings_prayer")
            x in 18f..398f && y in 356f..516f -> when {
                x < 146f -> onAction("wifi")
                x < 264f -> onAction("bluetooth")
                else -> onAction("toggle_night_dim")
            }
            !navCenterActive && x in 414f..866f && y in 78f..516f -> when {
                y in 78f..126f && x < 510f -> onAction("reset_trip")
                y < 290f && (gpsState == GpsState.PERMISSION_DENIED || gpsState == GpsState.DISABLED) ->
                    onAction("gps_retry")
                y < 290f -> onAction("v2_settings_themes")
                else -> onAction("v2_settings_vehicles")
            }
            // Single Unified Media Card (882..1262, 78..516)
            x in 882f..1262f && y in 78f..516f -> when {
                y in 286f..330f && nowPlaying.durationMs > 0L -> {
                    val frac = ((x - 900f) / (1246f - 900f)).coerceIn(0f, 1f)
                    val targetMs = (nowPlaying.durationMs * frac).toLong()
                    mediaHelper.seekTo(targetMs)
                    postDelayed({ refreshMediaNow() }, 160L)
                }
                y in 78f..285f -> onAction("music_app_or_access")
                y in 331f..424f -> when {
                    x < 1010f -> onAction("media_prev")
                    x < 1134f -> onAction("media_play_pause")
                    else -> onAction("media_next")
                }
                y >= 425f -> when {
                    x < 982f -> onAction("media_vol_down")
                    x > 1162f -> onAction("media_vol_up")
                    else -> onAction("music_app_or_access")
                }
            }
            y in 532f..666f -> {
                val idx = ((x - 18f) / ((1262f - 18f) / 6f)).toInt().coerceIn(0, 5)
                val customPkg = customDockSlots[idx]?.packageName
                if (!customPkg.isNullOrEmpty()) {
                    onAction("dock_launch:$customPkg")
                } else {
                    onAction(listOf("apps", "maps", "phone", "music_app_open", "system_settings", "v2_settings")[idx])
                }
            }
            y > 676f -> when {
                x in 350f..490f -> onAction("apps")
                x in 570f..710f -> onAction("home_refresh")
                x in 790f..930f -> onAction("v2_settings")
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopAnimation()
        vehicleBitmap?.let { if (!it.isRecycled) it.recycle() }
        vehicleBitmap = null
        taillightOverlay?.glowBitmap?.let { if (!it.isRecycled) it.recycle() }
        taillightOverlay?.blinkerBitmap?.let { if (!it.isRecycled) it.recycle() }
        taillightOverlay = null
        mosqueBitmap?.let { if (!it.isRecycled) it.recycle() }
        mosqueBitmap = null
        roadBackdropBitmap?.let { if (!it.isRecycled) it.recycle() }
        roadBackdropBitmap = null
        customBgBitmap?.let { if (!it.isRecycled) it.recycle() }
        customBgBitmap = null
        for (i in 0..5) {
            customDockSlots[i]?.iconBitmap?.let { if (!it.isRecycled) it.recycle() }
            customDockSlots[i] = null
        }
    }
}
