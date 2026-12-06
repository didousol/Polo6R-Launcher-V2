package com.polo6r.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
class NavigationCenterView(
    context: Context,
    private val prefs: LauncherPrefs,
    private val onOpenExternalMaps: () -> Unit,
    private val onReturnToCar: () -> Unit
) : FrameLayout(context) {

    private var theme: DashboardTheme = DashboardThemes.fromId(prefs.selectedThemeId)
    private var lang: AppLanguage = AppLanguage.fromCode(prefs.selectedLanguageCode)
    private var isNightMode = prefs.nightDimEnabled

    private var currentLat = prefs.savedLocation.latitude
    private var currentLon = prefs.savedLocation.longitude
    private var currentBearing = 0f
    private var hasBearing = false
    private var pageReady = false

    private val mapWebView: WebView
    private val borderOverlay: View
    private val backToCarBtn: TextView
    private val speedChip: TextView
    private val openExternalBtn: TextView
    private val zoomInBtn: TextView
    private val zoomOutBtn: TextView
    private val recenterBtn: TextView
    private val liveTurnBanner: LinearLayout
    private val liveTurnIcon: ImageView
    private val liveTurnTitle: TextView
    private val liveTurnSub: TextView

    private val textPrimary = Color.rgb(241, 245, 249)
    private val textMuted = Color.rgb(186, 198, 214)
    private val statusGreen = Color.rgb(52, 211, 153)

    init {
        val cornerPx = dp(20).toFloat()
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerPx)
            }
        }
        setBackgroundColor(theme.cardFill)

        // 1. Full-bleed live interactive road map viewport (zero external CDN dependency)
        mapWebView = WebView(context).apply {
            setBackgroundColor(Color.rgb(9, 14, 24))
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                useWideViewPort = false
                loadWithOverviewMode = false
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                userAgentString = "VAGLauncher/2.1 (Android Automotive TS7)"
            }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    pageReady = true
                    pushThemeAndModeToMap()
                    pushGpsToMap()
                }
            }
        }
        addView(mapWebView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 2. Top-left Return to Car button
        backToCarBtn = TextView(context).apply {
            text = AppStrings.backToCarLabel(lang)
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener { onReturnToCar() }
        }
        addView(
            backToCarBtn,
            LayoutParams(LayoutParams.WRAP_CONTENT, dp(36), Gravity.TOP or Gravity.START).apply {
                setMargins(dp(10), dp(10), 0, 0)
            }
        )

        // 3. Top-right Speed pill + Fullscreen external map button
        val topRightRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        speedChip = TextView(context).apply {
            text = "-- ${prefs.speedUnit.label}"
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(11), 0, dp(11), 0)
        }
        topRightRow.addView(speedChip, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(36)).apply {
            rightMargin = dp(6)
        })

        openExternalBtn = TextView(context).apply {
            text = "Maps ↗"
            setTextColor(Color.rgb(4, 10, 22))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(11), 0, dp(11), 0)
            setOnClickListener { onOpenExternalMaps() }
        }
        topRightRow.addView(openExternalBtn, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(36)))
        addView(
            topRightRow,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                setMargins(0, dp(10), dp(10), 0)
            }
        )

        // 4. Right-edge compact map zoom & recenter controls
        val mapControls = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        zoomInBtn = makeMapControlBtn("+") { evalJs("window.zoomBy && window.zoomBy(1);") }
        zoomOutBtn = makeMapControlBtn("−") { evalJs("window.zoomBy && window.zoomBy(-1);") }
        recenterBtn = makeMapControlBtn("⌖") { evalJs("window.recenterCar && window.recenterCar();") }

        val btnLp = LinearLayout.LayoutParams(dp(36), dp(36)).apply { bottomMargin = dp(6) }
        mapControls.addView(zoomInBtn, btnLp)
        mapControls.addView(zoomOutBtn, btnLp)
        mapControls.addView(recenterBtn, LinearLayout.LayoutParams(dp(36), dp(36)))

        addView(
            mapControls,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL or Gravity.END).apply {
                setMargins(0, dp(14), dp(10), 0)
            }
        )

        // 5. Compact bottom Turn-by-Turn banner (hidden unless Maps/Waze is actively guiding)
        liveTurnBanner = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            visibility = View.GONE
            setOnClickListener { onOpenExternalMaps() }
        }
        liveTurnIcon = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        liveTurnBanner.addView(liveTurnIcon, LinearLayout.LayoutParams(dp(28), dp(28)).apply {
            rightMargin = dp(10)
        })
        val turnTextCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        liveTurnTitle = TextView(context).apply {
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }
        liveTurnSub = TextView(context).apply {
            setTextColor(statusGreen)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }
        turnTextCol.addView(liveTurnTitle)
        turnTextCol.addView(liveTurnSub)
        liveTurnBanner.addView(turnTextCol, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        liveTurnBanner.addView(TextView(context).apply {
            text = "↗"
            setTextColor(statusGreen)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), 0, 0, 0)
        })

        addView(
            liveTurnBanner,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                setMargins(dp(10), 0, dp(10), dp(10))
            }
        )

        // 6. Outer crisp frame border matching DashboardView panels
        borderOverlay = View(context).apply {
            isClickable = false
            isFocusable = false
        }
        addView(borderOverlay, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        styleOverlayControls()
        mapWebView.loadDataWithBaseURL("https://vaglauncher.local/", buildRoadMapHtml(), "text/html", "utf-8", null)
    }

    fun applyTheme(newTheme: DashboardTheme) {
        theme = newTheme
        lang = AppLanguage.fromCode(prefs.selectedLanguageCode)
        backToCarBtn.text = AppStrings.backToCarLabel(lang)
        styleOverlayControls()
        pushThemeAndModeToMap()
        refreshTurnBanner()
    }

    fun setNightMode(night: Boolean) {
        if (isNightMode == night) return
        isNightMode = night
        pushThemeAndModeToMap()
    }

    fun activate() {
        lang = AppLanguage.fromCode(prefs.selectedLanguageCode)
        backToCarBtn.text = AppStrings.backToCarLabel(lang)
        mapWebView.onResume()
        evalJs("window.setPaused && window.setPaused(false);")
        pushThemeAndModeToMap()
        pushGpsToMap()
        refreshTurnBanner()
    }

    fun deactivate() {
        evalJs("window.setPaused && window.setPaused(true);")
        mapWebView.onPause()
    }

    fun destroyMap() {
        try {
            mapWebView.stopLoading()
            removeAllViews()
            mapWebView.destroy()
        } catch (_: Exception) {
        }
    }

    fun updateGps(
        lat: Double,
        lon: Double,
        speedKmh: Float?,
        bearingDeg: Float? = null,
        unit: SpeedUnit = prefs.speedUnit
    ) {
        currentLat = lat
        currentLon = lon
        if (bearingDeg != null && (speedKmh ?: 0f) > 2f) {
            currentBearing = bearingDeg
            hasBearing = true
        }
        speedChip.text = if (speedKmh != null) {
            val v = if (unit == SpeedUnit.MPH) speedKmh * 0.621371f else speedKmh
            "${v.toInt()} ${unit.label}"
        } else {
            "-- ${unit.label}"
        }
        if (visibility == View.VISIBLE) {
            pushGpsToMap()
            refreshTurnBanner()
        }
    }

    private fun refreshTurnBanner() {
        val liveSnap = MediaNotificationListener.activeNavNotification
        val isRecent = liveSnap != null && (System.currentTimeMillis() - liveSnap.updatedAtMs < 180_000L)
        if (!isRecent || liveSnap == null) {
            liveTurnBanner.visibility = View.GONE
            return
        }
        try {
            val icon = context.packageManager.getApplicationIcon(liveSnap.packageName)
            liveTurnIcon.setImageDrawable(icon)
        } catch (_: Exception) {
            liveTurnIcon.setImageDrawable(null)
        }
        liveTurnTitle.text = liveSnap.title.ifEmpty { "Navigation active" }
        val details = listOf(liveSnap.text, liveSnap.subText).filter { it.isNotEmpty() }.joinToString(" • ")
        liveTurnSub.text = details.ifEmpty { "Guidage en cours" }
        liveTurnBanner.visibility = View.VISIBLE
    }

    private fun styleOverlayControls() {
        val hudBg = Color.argb(215, 7, 13, 27)
        backToCarBtn.background = roundedPill(hudBg, theme.accent, 18f, 1.4f)
        backToCarBtn.setTextColor(textPrimary)

        speedChip.background = roundedPill(hudBg, theme.borderColor, 18f, 1.2f)
        openExternalBtn.background = roundedPill(theme.accent, theme.accent, 18f, 1f)

        val ctrlBg = Color.argb(210, 9, 16, 32)
        zoomInBtn.background = roundedPill(ctrlBg, theme.borderColor, 18f, 1f)
        zoomOutBtn.background = roundedPill(ctrlBg, theme.borderColor, 18f, 1f)
        recenterBtn.background = roundedPill(ctrlBg, theme.accent, 18f, 1.2f)
        recenterBtn.setTextColor(theme.accent)

        liveTurnBanner.background = roundedPill(Color.argb(228, 7, 16, 30), statusGreen, 14f, 1.4f)

        borderOverlay.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            setColor(Color.TRANSPARENT)
            setStroke(dp(1.5f), theme.borderColor)
        }
    }

    private fun pushThemeAndModeToMap() {
        if (!pageReady) return
        val accentHex = String.format(Locale.US, "#%06X", 0xFFFFFF and theme.accent)
        evalJs("window.setTheme && window.setTheme('$accentHex', $isNightMode);")
    }

    private fun pushGpsToMap() {
        if (!pageReady) return
        evalJs(
            String.format(
                Locale.US,
                "window.setCarPosition && window.setCarPosition(%.6f, %.6f, %.1f, %s);",
                currentLat,
                currentLon,
                currentBearing,
                hasBearing
            )
        )
    }

    private fun evalJs(js: String) {
        post {
            try {
                mapWebView.evaluateJavascript(js, null)
            } catch (_: Exception) {
            }
        }
    }

    private fun makeMapControlBtn(symbol: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = symbol
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setOnClickListener { onClick() }
        }
    }

    private fun roundedPill(fill: Int, stroke: Int, radiusDp: Float, strokeDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fill)
            setStroke(dp(strokeDp).coerceAtLeast(1), stroke)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun buildRoadMapHtml(): String {
        val accentHex = String.format(Locale.US, "#%06X", 0xFFFFFF and theme.accent)
        return """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
<style>
  html, body { margin:0; padding:0; width:100%; height:100%; overflow:hidden; background:#090e18; touch-action:none; }
  canvas { display:block; width:100%; height:100%; }
</style>
</head>
<body>
<canvas id="map"></canvas>
<script>
(function() {
  var canvas = document.getElementById('map');
  var ctx = canvas.getContext('2d');
  var dpr = Math.min(window.devicePixelRatio || 1, 2);
  var W = 452, H = 438;

  var carLat = $currentLat;
  var carLon = $currentLon;
  var viewLat = carLat;
  var viewLon = carLon;
  var targetBearing = $currentBearing;
  var dispBearing = targetBearing;
  var hasHeading = $hasBearing;
  var zoom = 16;
  var followMode = true;
  var paused = false;
  var nightMode = $isNightMode;
  var accentColor = '$accentHex';
  var pulse = 0;

  var tileCache = new Map();
  var MAX_CACHE = 180;

  function resize() {
    W = window.innerWidth || 452;
    H = window.innerHeight || 438;
    dpr = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.round(W * dpr);
    canvas.height = Math.round(H * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }
  window.addEventListener('resize', resize);
  resize();

  function lon2tx(lon, z) { return (lon + 180) / 360 * Math.pow(2, z); }
  function lat2ty(lat, z) {
    var cl = Math.max(-85.05, Math.min(85.05, lat));
    var r = cl * Math.PI / 180;
    return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * Math.pow(2, z);
  }
  function tx2lon(x, z) { return x / Math.pow(2, z) * 360 - 180; }
  function ty2lat(y, z) {
    var n = Math.PI - 2 * Math.PI * y / Math.pow(2, z);
    return 180 / Math.PI * Math.atan(0.5 * (Math.exp(n) - Math.exp(-n)));
  }

  function tileUrl(provider, z, x, y) {
    var sub = ['a','b','c','d'][(x + y) & 3];
    if (provider === 'carto_dark') {
      return 'https://' + sub + '.basemaps.cartocdn.com/rastertiles/dark_all/' + z + '/' + x + '/' + y + '.png';
    }
    if (provider === 'carto_voyager') {
      return 'https://' + sub + '.basemaps.cartocdn.com/rastertiles/voyager/' + z + '/' + x + '/' + y + '.png';
    }
    return 'https://tile.openstreetmap.org/' + z + '/' + x + '/' + y + '.png';
  }

  function getTile(z, x, y) {
    var maxT = Math.pow(2, z);
    var wx = ((x % maxT) + maxT) % maxT;
    if (y < 0 || y >= maxT) return null;
    var modeKey = nightMode ? 'N' : 'D';
    var key = modeKey + ':' + z + ':' + wx + ':' + y;
    var entry = tileCache.get(key);
    if (entry) return entry;

    if (tileCache.size >= MAX_CACHE) {
      var firstKey = tileCache.keys().next().value;
      tileCache.delete(firstKey);
    }

    var img = new Image();
    entry = { img: img, ready: false, failed: false, fallbackTried: false };
    tileCache.set(key, entry);

    img.onload = function() { entry.ready = true; entry.failed = false; };
    img.onerror = function() {
      if (!entry.fallbackTried) {
        entry.fallbackTried = true;
        img.src = tileUrl('osm', z, wx, y);
      } else {
        entry.failed = true;
      }
    };
    img.src = tileUrl(nightMode ? 'carto_dark' : 'carto_voyager', z, wx, y);
    return entry;
  }

  function drawOfflineBackdropGrid(cx, cy) {
    ctx.fillStyle = nightMode ? '#080e1b' : '#162033';
    ctx.fillRect(0, 0, W, H);
    ctx.strokeStyle = nightMode ? 'rgba(56, 189, 248, 0.09)' : 'rgba(148, 163, 184, 0.14)';
    ctx.lineWidth = 1;
    var step = 44;
    for (var gx = cx % step; gx < W; gx += step) {
      ctx.beginPath(); ctx.moveTo(gx, 0); ctx.lineTo(gx, H); ctx.stroke();
    }
    for (var gy = cy % step; gy < H; gy += step) {
      ctx.beginPath(); ctx.moveTo(0, gy); ctx.lineTo(W, gy); ctx.stroke();
    }
    // Subtle road radar rings
    for (var r = 64; r <= 240; r += 64) {
      ctx.beginPath();
      ctx.arc(cx, cy, r, 0, Math.PI * 2);
      ctx.stroke();
    }
  }

  function drawCarMarker(px, py) {
    ctx.save();
    ctx.translate(px, py);
    var rad = dispBearing * Math.PI / 180;

    // Pulsing GPS radar ring
    var ringR = 16 + Math.sin(pulse) * 5;
    ctx.beginPath();
    ctx.arc(0, 0, ringR, 0, Math.PI * 2);
    ctx.fillStyle = nightMode ? 'rgba(56, 189, 248, 0.16)' : 'rgba(37, 99, 235, 0.18)';
    ctx.fill();
    ctx.lineWidth = 1.5;
    ctx.strokeStyle = accentColor;
    ctx.stroke();

    ctx.rotate(rad);

    // Subtle forward guidance beam
    if (hasHeading) {
      var beam = ctx.createLinearGradient(0, 0, 0, -58);
      beam.addColorStop(0, 'rgba(56, 189, 248, 0.36)');
      beam.addColorStop(1, 'rgba(56, 189, 248, 0)');
      ctx.beginPath();
      ctx.moveTo(0, -6);
      ctx.lineTo(-22, -58);
      ctx.lineTo(22, -58);
      ctx.closePath();
      ctx.fillStyle = beam;
      ctx.fill();
    }

    // Automotive navigation chevron
    ctx.beginPath();
    ctx.moveTo(0, -15);
    ctx.lineTo(12, 12);
    ctx.lineTo(0, 6);
    ctx.lineTo(-12, 12);
    ctx.closePath();
    ctx.fillStyle = accentColor;
    ctx.fill();
    ctx.lineWidth = 2.2;
    ctx.strokeStyle = '#ffffff';
    ctx.stroke();

    ctx.restore();
  }

  function render() {
    pulse += 0.06;
    if (followMode) {
      viewLat += (carLat - viewLat) * 0.22;
      viewLon += (carLon - viewLon) * 0.22;
    }
    var diffB = ((targetBearing - dispBearing + 540) % 360) - 180;
    dispBearing += diffB * 0.22;

    var centerTx = lon2tx(viewLon, zoom);
    var centerTy = lat2ty(viewLat, zoom);
    var tileSize = 256;

    var carTx = lon2tx(carLon, zoom);
    var carTy = lat2ty(carLat, zoom);
    var carPx = W * 0.5 + (carTx - centerTx) * tileSize;
    var carPy = H * 0.5 + (carTy - centerTy) * tileSize;

    drawOfflineBackdropGrid(W * 0.5, H * 0.5);

    var minTx = Math.floor(centerTx - W / (2 * tileSize)) - 1;
    var maxTx = Math.floor(centerTx + W / (2 * tileSize)) + 1;
    var minTy = Math.floor(centerTy - H / (2 * tileSize)) - 1;
    var maxTy = Math.floor(centerTy + H / (2 * tileSize)) + 1;

    for (var ty = minTy; ty <= maxTy; ty++) {
      for (var tx = minTx; tx <= maxTx; tx++) {
        var drawX = Math.round(W * 0.5 + (tx - centerTx) * tileSize);
        var drawY = Math.round(H * 0.5 + (ty - centerTy) * tileSize);
        var t = getTile(zoom, tx, ty);
        if (t && t.ready) {
          ctx.drawImage(t.img, drawX, drawY, tileSize, tileSize);
        } else if (zoom > 10) {
          // Try parent tile scaled up while current tile downloads
          var ptx = Math.floor(tx / 2);
          var pty = Math.floor(ty / 2);
          var pt = getTile(zoom - 1, ptx, pty);
          if (pt && pt.ready) {
            var sx = (tx & 1) * 128;
            var sy = (ty & 1) * 128;
            ctx.drawImage(pt.img, sx, sy, 128, 128, drawX, drawY, tileSize, tileSize);
          }
        }
      }
    }

    drawCarMarker(carPx, carPy);

    if (!paused) {
      requestAnimationFrame(render);
    }
  }

  // Touch drag to pan road map manually
  var dragging = false, lastX = 0, lastY = 0;
  canvas.addEventListener('touchstart', function(e) {
    if (e.touches.length === 1) {
      dragging = true;
      lastX = e.touches[0].clientX;
      lastY = e.touches[0].clientY;
    }
  }, { passive: true });

  canvas.addEventListener('touchmove', function(e) {
    if (!dragging || e.touches.length !== 1) return;
    var nx = e.touches[0].clientX;
    var ny = e.touches[0].clientY;
    var dx = nx - lastX;
    var dy = ny - lastY;
    lastX = nx;
    lastY = ny;
    if (Math.abs(dx) + Math.abs(dy) > 1) {
      followMode = false;
      var cTx = lon2tx(viewLon, zoom) - dx / 256;
      var cTy = lat2ty(viewLat, zoom) - dy / 256;
      viewLon = tx2lon(cTx, zoom);
      viewLat = ty2lat(cTy, zoom);
    }
  }, { passive: true });

  canvas.addEventListener('touchend', function() { dragging = false; }, { passive: true });

  window.setCarPosition = function(lat, lon, bearing, activeHeading) {
    carLat = lat;
    carLon = lon;
    hasHeading = !!activeHeading;
    if (hasHeading) targetBearing = bearing || 0;
  };
  window.setTheme = function(accentHex, night) {
    accentColor = accentHex || '#38bdf8';
    nightMode = !!night;
  };
  window.zoomBy = function(delta) {
    zoom = Math.max(11, Math.min(18, zoom + delta));
  };
  window.recenterCar = function() {
    followMode = true;
    viewLat = carLat;
    viewLon = carLon;
  };
  window.setPaused = function(p) {
    var wasPaused = paused;
    paused = !!p;
    if (wasPaused && !paused) requestAnimationFrame(render);
  };

  requestAnimationFrame(render);
})();
</script>
</body>
</html>
        """.trimIndent()
    }
}
