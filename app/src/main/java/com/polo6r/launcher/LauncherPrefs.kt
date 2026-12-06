package com.polo6r.launcher

import android.content.Context
import android.content.SharedPreferences

enum class LocationMode {
    AUTO_GPS,
    MANUAL_CITY
}

enum class SpeedUnit(val label: String, val multiplier: Float) {
    KMH("km/h", 3.6f),
    MPH("mph", 2.23694f)
}

enum class BackgroundMode {
    DEFAULT_COCKPIT,
    CUSTOM_IMAGE
}

enum class NightModePolicy {
    AUTO_HEADLIGHT,
    AUTO_SUNSET,
    MANUAL
}

data class SavedLocation(
    val cityName: String,
    val countryName: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String
)

class LauncherPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("polo6r_launcher_v2", Context.MODE_PRIVATE)

    var selectedVehicleId: String
        get() = prefs.getString(KEY_VEHICLE_ID, VehicleCatalog.DEFAULT_VEHICLE_ID)
            ?: VehicleCatalog.DEFAULT_VEHICLE_ID
        set(value) = prefs.edit().putString(KEY_VEHICLE_ID, value).apply()

    var selectedCarColorId: String
        get() = prefs.getString(KEY_CAR_COLOR_ID, CarPaintColor.ORIGINAL.id)
            ?: CarPaintColor.ORIGINAL.id
        set(value) = prefs.edit().putString(KEY_CAR_COLOR_ID, value).apply()

    var selectedThemeId: String
        get() = prefs.getString(KEY_THEME_ID, DashboardThemes.themes.first().id)
            ?: DashboardThemes.themes.first().id
        set(value) = prefs.edit().putString(KEY_THEME_ID, value).apply()

    var selectedIconPackId: String
        get() = prefs.getString(KEY_ICON_PACK_ID, "THEME_DEFAULT") ?: "THEME_DEFAULT"
        set(value) = prefs.edit().putString(KEY_ICON_PACK_ID, value).apply()

    var selectedRoadStyleId: String
        get() = prefs.getString(KEY_ROAD_STYLE_ID, RoadStyle.HIGHWAY_NIGHT.id)
            ?: RoadStyle.HIGHWAY_NIGHT.id
        set(value) = prefs.edit().putString(KEY_ROAD_STYLE_ID, value).apply()

    var selectedSpeedometerStyleId: String
        get() = prefs.getString(KEY_SPEEDOMETER_STYLE_ID, SpeedometerStyle.ARC_CLASSIC.id)
            ?: SpeedometerStyle.ARC_CLASSIC.id
        set(value) = prefs.edit().putString(KEY_SPEEDOMETER_STYLE_ID, value).apply()

    var selectedLanguageCode: String
        get() = prefs.getString(KEY_LANGUAGE_CODE, AppLanguage.FR.code) ?: AppLanguage.FR.code
        set(value) = prefs.edit().putString(KEY_LANGUAGE_CODE, value).apply()

    var nightDimEnabled: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_DIM, false)
        set(value) = prefs.edit().putBoolean(KEY_NIGHT_DIM, value).apply()

    var nightModePolicy: NightModePolicy
        get() = when (prefs.getString(KEY_NIGHT_POLICY, NightModePolicy.AUTO_HEADLIGHT.name)) {
            NightModePolicy.AUTO_SUNSET.name -> NightModePolicy.AUTO_SUNSET
            NightModePolicy.MANUAL.name -> NightModePolicy.MANUAL
            else -> NightModePolicy.AUTO_HEADLIGHT
        }
        set(value) = prefs.edit().putString(KEY_NIGHT_POLICY, value.name).apply()

    fun getDockPackage(slot: Int): String? {
        if (slot !in 0..5) return null
        val pkg = prefs.getString("${KEY_DOCK_PKG_PREFIX}$slot", "") ?: ""
        return pkg.takeIf { it.isNotBlank() }
    }

    fun setDockPackage(slot: Int, packageName: String?) {
        if (slot !in 0..5) return
        prefs.edit().putString("${KEY_DOCK_PKG_PREFIX}$slot", packageName?.trim().orEmpty()).apply()
    }

    fun resetAllDockPackages() {
        val editor = prefs.edit()
        for (i in 0..5) editor.remove("${KEY_DOCK_PKG_PREFIX}$i")
        editor.apply()
    }

    var altVideoPackage: String
        get() = prefs.getString(KEY_ALT_VIDEO_PKG, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ALT_VIDEO_PKG, value).apply()

    var altVideoLabel: String
        get() = prefs.getString(KEY_ALT_VIDEO_LABEL, "SmartTube") ?: "SmartTube"
        set(value) = prefs.edit().putString(KEY_ALT_VIDEO_LABEL, value).apply()

    var selectedNavPackage: String
        get() = prefs.getString(KEY_NAV_PACKAGE, "com.google.android.apps.maps") ?: "com.google.android.apps.maps"
        set(value) = prefs.edit().putString(KEY_NAV_PACKAGE, value).apply()

    var backgroundMode: BackgroundMode
        get() = if (prefs.getString(KEY_BG_MODE, BackgroundMode.DEFAULT_COCKPIT.name) == BackgroundMode.CUSTOM_IMAGE.name) {
            BackgroundMode.CUSTOM_IMAGE
        } else {
            BackgroundMode.DEFAULT_COCKPIT
        }
        set(value) = prefs.edit().putString(KEY_BG_MODE, value.name).apply()

    var backgroundTitle: String
        get() = prefs.getString(KEY_BG_TITLE, "Cockpit Sombre") ?: "Cockpit Sombre"
        set(value) = prefs.edit().putString(KEY_BG_TITLE, value).apply()

    var backgroundDimAlpha: Int
        get() = prefs.getInt(KEY_BG_DIM, 135).coerceIn(40, 225)
        set(value) = prefs.edit().putInt(KEY_BG_DIM, value.coerceIn(40, 225)).apply()

    var mixRoadWithBackground: Boolean
        get() = prefs.getBoolean(KEY_MIX_ROAD_BG, true)
        set(value) = prefs.edit().putBoolean(KEY_MIX_ROAD_BG, value).apply()

    var locationMode: LocationMode
        get() = when (prefs.getString(KEY_LOCATION_MODE, LocationMode.AUTO_GPS.name)) {
            LocationMode.MANUAL_CITY.name -> LocationMode.MANUAL_CITY
            else -> LocationMode.AUTO_GPS
        }
        set(value) = prefs.edit().putString(KEY_LOCATION_MODE, value.name).apply()

    var savedLocation: SavedLocation
        get() {
            val city = prefs.getString(KEY_CITY_NAME, "Bir El Ater") ?: "Bir El Ater"
            val country = prefs.getString(KEY_COUNTRY_NAME, "Algérie") ?: "Algérie"
            val lat = java.lang.Double.longBitsToDouble(
                prefs.getLong(KEY_LATITUDE, java.lang.Double.doubleToRawLongBits(34.7449))
            )
            val lon = java.lang.Double.longBitsToDouble(
                prefs.getLong(KEY_LONGITUDE, java.lang.Double.doubleToRawLongBits(8.0606))
            )
            val tz = prefs.getString(KEY_TIMEZONE_ID, "Africa/Algiers") ?: "Africa/Algiers"
            return SavedLocation(city, country, lat, lon, tz)
        }
        set(value) {
            prefs.edit()
                .putString(KEY_CITY_NAME, value.cityName)
                .putString(KEY_COUNTRY_NAME, value.countryName)
                .putLong(KEY_LATITUDE, java.lang.Double.doubleToRawLongBits(value.latitude))
                .putLong(KEY_LONGITUDE, java.lang.Double.doubleToRawLongBits(value.longitude))
                .putString(KEY_TIMEZONE_ID, value.timeZoneId)
                .apply()
        }

    var prayerMethodId: String
        get() = prefs.getString(KEY_PRAYER_METHOD, PrayerMethod.ALGERIA.id)
            ?: PrayerMethod.ALGERIA.id
        set(value) = prefs.edit().putString(KEY_PRAYER_METHOD, value).apply()

    var useHanafiAsr: Boolean
        get() = prefs.getBoolean(KEY_HANAFI_ASR, false)
        set(value) = prefs.edit().putBoolean(KEY_HANAFI_ASR, value).apply()

    var speedUnit: SpeedUnit
        get() = if (prefs.getString(KEY_SPEED_UNIT, SpeedUnit.KMH.name) == SpeedUnit.MPH.name) {
            SpeedUnit.MPH
        } else {
            SpeedUnit.KMH
        }
        set(value) = prefs.edit().putString(KEY_SPEED_UNIT, value.name).apply()

    companion object {
        private const val KEY_VEHICLE_ID = "selected_vehicle_id"
        private const val KEY_CAR_COLOR_ID = "selected_car_color_id"
        private const val KEY_THEME_ID = "selected_theme_id"
        private const val KEY_ICON_PACK_ID = "selected_icon_pack_id"
        private const val KEY_ROAD_STYLE_ID = "selected_road_style_id"
        private const val KEY_SPEEDOMETER_STYLE_ID = "selected_speedometer_style_id"
        private const val KEY_LANGUAGE_CODE = "selected_language_code"
        private const val KEY_NIGHT_DIM = "night_dim_enabled"
        private const val KEY_NIGHT_POLICY = "night_mode_policy"
        private const val KEY_DOCK_PKG_PREFIX = "dock_slot_pkg_"
        private const val KEY_ALT_VIDEO_PKG = "alt_video_package"
        private const val KEY_ALT_VIDEO_LABEL = "alt_video_label"
        private const val KEY_NAV_PACKAGE = "selected_nav_package"
        private const val KEY_BG_MODE = "background_mode"
        private const val KEY_BG_TITLE = "background_title"
        private const val KEY_BG_DIM = "background_dim_alpha"
        private const val KEY_MIX_ROAD_BG = "mix_road_with_background"
        private const val KEY_LOCATION_MODE = "location_mode"
        private const val KEY_CITY_NAME = "city_name"
        private const val KEY_COUNTRY_NAME = "country_name"
        private const val KEY_LATITUDE = "latitude_bits"
        private const val KEY_LONGITUDE = "longitude_bits"
        private const val KEY_TIMEZONE_ID = "timezone_id"
        private const val KEY_PRAYER_METHOD = "prayer_method_id"
        private const val KEY_HANAFI_ASR = "use_hanafi_asr"
        private const val KEY_SPEED_UNIT = "speed_unit"
    }
}
