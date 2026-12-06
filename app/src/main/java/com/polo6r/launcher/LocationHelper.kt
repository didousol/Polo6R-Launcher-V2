package com.polo6r.launcher

import android.content.Context
import android.location.Geocoder
import android.location.Location
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread

object LocationHelper {

    fun resolveCityFromCoordinates(
        context: Context,
        location: Location,
        onResolved: (SavedLocation) -> Unit
    ) {
        val lat = location.latitude
        val lon = location.longitude
        val nearestPreset = CityCatalog.findNearest(lat, lon)
        val deviceTz = TimeZone.getDefault().id

        // Immediate offline resolution so UI updates without waiting for network
        val offlineFallback = SavedLocation(
            cityName = nearestPreset.name,
            countryName = nearestPreset.country,
            latitude = lat,
            longitude = lon,
            timeZoneId = deviceTz
        )
        onResolved(offlineFallback)

        // Optional best-effort Geocoder lookup in background if network geocoder is available
        if (Geocoder.isPresent()) {
            thread(isDaemon = true, name = "geo-lookup") {
                try {
                    val geocoder = Geocoder(context.applicationContext, Locale.FRANCE)
                    @Suppress("DEPRECATION")
                    val results = geocoder.getFromLocation(lat, lon, 1)
                    val addr = results?.firstOrNull()
                    if (addr != null) {
                        val city = addr.locality
                            ?: addr.subAdminArea
                            ?: addr.adminArea
                            ?: nearestPreset.name
                        val country = addr.countryName ?: nearestPreset.country
                        onResolved(
                            SavedLocation(
                                cityName = city,
                                countryName = country,
                                latitude = lat,
                                longitude = lon,
                                timeZoneId = deviceTz
                            )
                        )
                    }
                } catch (_: Exception) {
                    // Offline or Geocoder unavailable on TS7 head unit; keep offline nearest city
                }
            }
        }
    }
}
