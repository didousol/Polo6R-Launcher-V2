package com.polo6r.launcher

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

data class CityPreset(
    val id: String,
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val defaultMethodId: String
) {
    val displayLabel: String get() = "$name • $country"
}

object CityCatalog {
    val cities: List<CityPreset> = listOf(
        // Algérie
        CityPreset("dz_bir_el_ater", "Bir El Ater", "Algérie", 34.7449, 8.0606, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_tebessa", "Tébessa", "Algérie", 35.4042, 8.1242, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_algiers", "Alger", "Algérie", 36.7538, 3.0588, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_oran", "Oran", "Algérie", 35.6971, -0.6308, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_constantine", "Constantine", "Algérie", 36.3650, 6.6147, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_annaba", "Annaba", "Algérie", 36.9000, 7.7667, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_setif", "Sétif", "Algérie", 36.1911, 5.4137, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_batna", "Batna", "Algérie", 35.5550, 6.1741, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_blida", "Blida", "Algérie", 36.4700, 2.8277, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_bejaia", "Béjaïa", "Algérie", 36.7509, 5.0567, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_tlemcen", "Tlemcen", "Algérie", 34.8783, -1.3150, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_biskra", "Biskra", "Algérie", 34.8504, 5.7281, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_ouargla", "Ouargla", "Algérie", 31.9493, 5.3250, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_ghardaia", "Ghardaïa", "Algérie", 32.4909, 3.6735, "Africa/Algiers", "ALGERIA"),
        CityPreset("dz_tamanrasset", "Tamanrasset", "Algérie", 22.7850, 5.5228, "Africa/Algiers", "ALGERIA"),

        // Maghreb & Monde Arabe
        CityPreset("tn_tunis", "Tunis", "Tunisie", 36.8065, 10.1815, "Africa/Tunis", "MWL"),
        CityPreset("tn_sfax", "Sfax", "Tunisie", 34.7406, 10.7603, "Africa/Tunis", "MWL"),
        CityPreset("ma_casablanca", "Casablanca", "Maroc", 33.5731, -7.5898, "Africa/Casablanca", "MWL"),
        CityPreset("ma_rabat", "Rabat", "Maroc", 34.0209, -6.8416, "Africa/Casablanca", "MWL"),
        CityPreset("ma_marrakech", "Marrakech", "Maroc", 31.6295, -7.9811, "Africa/Casablanca", "MWL"),
        CityPreset("eg_cairo", "Le Caire", "Égypte", 30.0444, 31.2357, "Africa/Cairo", "EGYPT"),
        CityPreset("sa_makkah", "La Mecque", "Arabie Saoudite", 21.4225, 39.8262, "Asia/Riyadh", "UMM_AL_QURA"),
        CityPreset("sa_madinah", "Médine", "Arabie Saoudite", 24.4672, 39.6112, "Asia/Riyadh", "UMM_AL_QURA"),
        CityPreset("sa_riyadh", "Riyad", "Arabie Saoudite", 24.7136, 46.6753, "Asia/Riyadh", "UMM_AL_QURA"),
        CityPreset("ae_dubai", "Dubaï", "Émirats", 25.2048, 55.2708, "Asia/Dubai", "UMM_AL_QURA"),
        CityPreset("tr_istanbul", "Istanbul", "Turquie", 41.0082, 28.9784, "Europe/Istanbul", "DIYANET"),

        // Europe & International
        CityPreset("fr_paris", "Paris", "France", 48.8566, 2.3522, "Europe/Paris", "UOIF"),
        CityPreset("fr_marseille", "Marseille", "France", 43.2965, 5.3698, "Europe/Paris", "UOIF"),
        CityPreset("fr_lyon", "Lyon", "France", 45.7640, 4.8357, "Europe/Paris", "UOIF"),
        CityPreset("be_brussels", "Bruxelles", "Belgique", 50.8503, 4.3517, "Europe/Brussels", "MWL"),
        CityPreset("gb_london", "Londres", "Royaume-Uni", 51.5072, -0.1276, "Europe/London", "MWL"),
        CityPreset("de_berlin", "Berlin", "Allemagne", 52.5200, 13.4050, "Europe/Berlin", "MWL"),
        CityPreset("es_madrid", "Madrid", "Espagne", 40.4168, -3.7038, "Europe/Madrid", "MWL"),
        CityPreset("it_rome", "Rome", "Italie", 41.9028, 12.4964, "Europe/Rome", "MWL"),
        CityPreset("ca_montreal", "Montréal", "Canada", 45.5017, -73.5673, "America/Toronto", "ISNA"),
        CityPreset("us_newyork", "New York", "États-Unis", 40.7128, -74.0060, "America/New_York", "ISNA")
    )

    fun findNearest(latitude: Double, longitude: Double): CityPreset {
        var best = cities.first()
        var bestDist = Double.MAX_VALUE
        val cosLat = cos(Math.toRadians(latitude))
        for (city in cities) {
            val dLat = city.latitude - latitude
            val dLon = (city.longitude - longitude) * cosLat
            val dist = sqrt(dLat.pow(2) + dLon.pow(2))
            if (dist < bestDist) {
                bestDist = dist
                best = city
            }
        }
        return best
    }
}
