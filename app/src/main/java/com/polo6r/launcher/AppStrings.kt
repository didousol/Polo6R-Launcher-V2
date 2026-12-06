package com.polo6r.launcher

import java.util.Locale

enum class AppLanguage(val code: String, val nativeName: String, val locale: Locale) {
    FR("fr", "Français", Locale.FRANCE),
    EN("en", "English", Locale.US),
    AR("ar", "العربية", Locale("ar", "DZ")),
    DE("de", "Deutsch", Locale.GERMANY);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FR
    }
}

object AppStrings {
    fun nextPrayerHeader(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "PROCHAINE PRIÈRE"
        AppLanguage.EN -> "NEXT PRAYER"
        AppLanguage.AR -> "الصلاة القادمة"
        AppLanguage.DE -> "NÄCHSTES GEBET"
    }

    fun modeGps(lang: AppLanguage) = when (lang) {
        AppLanguage.AR -> "GPS"
        else -> "GPS"
    }

    fun modeManual(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "MANUEL"
        AppLanguage.EN -> "MANUAL"
        AppLanguage.AR -> "يدوي"
        AppLanguage.DE -> "MANUELL"
    }

    fun countdownIn(lang: AppLanguage, hours: Int, mins: Int): String = when (lang) {
        AppLanguage.FR -> if (hours > 0) "dans ${hours}h ${mins}m" else "dans ${mins} min"
        AppLanguage.EN -> if (hours > 0) "in ${hours}h ${mins}m" else "in ${mins} min"
        AppLanguage.AR -> if (hours > 0) "بعد ${hours}س ${mins}د" else "بعد ${mins} د"
        AppLanguage.DE -> if (hours > 0) "in ${hours}Std ${mins}Min" else "in ${mins} Min"
    }

    fun quickControls(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "CONTRÔLES RAPIDES"
        AppLanguage.EN -> "QUICK CONTROLS"
        AppLanguage.AR -> "تحكم سريع"
        AppLanguage.DE -> "SCHNELLZUGRIFF"
    }

    fun wifi(lang: AppLanguage) = "Wi-Fi"
    fun bluetooth(lang: AppLanguage) = "Bluetooth"
    fun nightDim(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Mode Nuit"
        AppLanguage.EN -> "Night Dim"
        AppLanguage.AR -> "وضع ليلي"
        AppLanguage.DE -> "Nachtmodus"
    }

    fun connected(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Connecté"
        AppLanguage.EN -> "Connected"
        AppLanguage.AR -> "متصل"
        AppLanguage.DE -> "Verbunden"
    }

    fun openWord(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Ouvrir"
        AppLanguage.EN -> "Open"
        AppLanguage.AR -> "فتح"
        AppLanguage.DE -> "Öffnen"
    }

    fun enabledWord(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Activé"
        AppLanguage.EN -> "On"
        AppLanguage.AR -> "مفعل"
        AppLanguage.DE -> "An"
    }

    fun activeWord(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Actif"
        AppLanguage.EN -> "Active"
        AppLanguage.AR -> "نشط"
        AppLanguage.DE -> "Aktiv"
    }

    fun vehicleTab(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "🚗 Véhicule"
        AppLanguage.EN -> "🚗 Vehicle"
        AppLanguage.AR -> "🚗 السيارة"
        AppLanguage.DE -> "🚗 Fahrzeug"
    }

    fun navTab(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "🧭 Navigation ›"
        AppLanguage.EN -> "🧭 Navigation ›"
        AppLanguage.AR -> "🧭 الملاحة ›"
        AppLanguage.DE -> "🧭 Navigation ›"
    }

    fun gpsActive(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "GPS ACTIF"
        AppLanguage.EN -> "GPS ACTIVE"
        AppLanguage.AR -> "GPS نشط"
        AppLanguage.DE -> "GPS AKTIV"
    }

    fun gpsSearching(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "RECHERCHE GPS..."
        AppLanguage.EN -> "SEARCHING GPS..."
        AppLanguage.AR -> "جاري البحث عن GPS..."
        AppLanguage.DE -> "GPS SUCHT..."
    }

    fun gpsDisabled(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "GPS DÉSACTIVÉ"
        AppLanguage.EN -> "GPS OFF"
        AppLanguage.AR -> "GPS معطل"
        AppLanguage.DE -> "GPS AUS"
    }

    fun gpsDenied(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "PERMISSION GPS REQUISE"
        AppLanguage.EN -> "GPS PERMISSION NEEDED"
        AppLanguage.AR -> "مطلوب إذن GPS"
        AppLanguage.DE -> "GPS-BERECHTIGUNG"
    }

    fun musicTabLabel(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "♫ Musique"
        AppLanguage.EN -> "♫ Music"
        AppLanguage.AR -> "♫ موسيقى"
        AppLanguage.DE -> "♫ Musik"
    }

    fun videoTabLabel(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "▶ Vidéo"
        AppLanguage.EN -> "▶ Video"
        AppLanguage.AR -> "▶ فيديو"
        AppLanguage.DE -> "▶ Video"
    }

    fun volumeLabel(lang: AppLanguage, pct: Int) = when (lang) {
        AppLanguage.FR -> "Volume $pct%"
        AppLanguage.EN -> "Volume $pct%"
        AppLanguage.AR -> "الصوت $pct%"
        AppLanguage.DE -> "Lautstärke $pct%"
    }

    fun dockItems(lang: AppLanguage): List<String> = when (lang) {
        AppLanguage.FR -> listOf("Applications", "Navigation", "Téléphone", "Musique", "Sys. Android", "Réglages")
        AppLanguage.EN -> listOf("Apps", "Navigation", "Phone", "Music", "Android Sys", "Settings")
        AppLanguage.AR -> listOf("التطبيقات", "الملاحة", "الهاتف", "الموسيقى", "النظام", "الإعدادات")
        AppLanguage.DE -> listOf("Apps", "Navigation", "Telefon", "Musik", "System", "Einstell.")
    }

    fun settingsTitle(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "PARAMÈTRES"
        AppLanguage.EN -> "SETTINGS"
        AppLanguage.AR -> "الإعدادات"
        AppLanguage.DE -> "EINSTELLUNGEN"
    }

    fun backToDashboard(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "←  Tableau de bord"
        AppLanguage.EN -> "←  Dashboard"
        AppLanguage.AR -> "←  لوحة القيادة"
        AppLanguage.DE -> "←  Dashboard"
    }

    fun settingsGroupTheme(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "THÈME PERSONNALISÉ"
        AppLanguage.EN -> "PERSONALIZED THEME"
        AppLanguage.AR -> "تخصيص المظهر"
        AppLanguage.DE -> "DESIGN & STIL"
    }

    fun settingsGroupOptions(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "AUTRES OPTIONS"
        AppLanguage.EN -> "OTHER OPTIONS"
        AppLanguage.AR -> "إعدادات أخرى"
        AppLanguage.DE -> "WEITERE OPTIONEN"
    }

    fun tabVehicles(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "🚗  Voitures VW & Marques"
        AppLanguage.EN -> "🚗  VW Cars & Models"
        AppLanguage.AR -> "🚗  سيارات VW والموديلات"
        AppLanguage.DE -> "🚗  VW Modelle & Farbe"
    }

    fun tabRoad(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "🛣  Route (Paysages)"
        AppLanguage.EN -> "🛣  Road Scenes"
        AppLanguage.AR -> "🛣  مشاهد الطريق"
        AppLanguage.DE -> "🛣  Straßen-Szenen"
    }

    fun tabBackground(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "🖼  Arrière-plan (Fonds)"
        AppLanguage.EN -> "🖼  Background"
        AppLanguage.AR -> "🖼  الخلفية"
        AppLanguage.DE -> "🖼  Hintergrund"
    }

    fun tabIcons(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "✨  Icônes"
        AppLanguage.EN -> "✨  Icons"
        AppLanguage.AR -> "✨  الأيقونات"
        AppLanguage.DE -> "✨  Symbole / Icons"
    }

    fun tabThemeColors(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "🎨  Couleurs du thème"
        AppLanguage.EN -> "🎨  Theme Colors"
        AppLanguage.AR -> "🎨  ألوان الثيم"
        AppLanguage.DE -> "🎨  Design-Farben"
    }

    fun tabSpeedometer(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "⏱  Compteur vitesse"
        AppLanguage.EN -> "⏱  Speedometer"
        AppLanguage.AR -> "⏱  عداد السرعة"
        AppLanguage.DE -> "⏱  Tacho-Design"
    }

    fun tabPrayer(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "☾  Prière & Ville"
        AppLanguage.EN -> "☾  Prayer & City"
        AppLanguage.AR -> "☾  الصلاة والمدينة"
        AppLanguage.DE -> "☾  Gebet & Stadt"
    }

    fun tabLanguage(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "🌐  Langue"
        AppLanguage.EN -> "🌐  Language"
        AppLanguage.AR -> "🌐  اللغة"
        AppLanguage.DE -> "🌐  Sprache"
    }

    fun tabGpsOnly(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "📡  GPS"
        AppLanguage.EN -> "📡  GPS"
        AppLanguage.AR -> "📡  GPS"
        AppLanguage.DE -> "📡  GPS"
    }

    fun tabLights(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "🔦  Phares & Nuit"
        AppLanguage.EN -> "🔦  Lights & Night"
        AppLanguage.AR -> "🔦  الأضواء والليل"
        AppLanguage.DE -> "🔦  Licht & Nacht"
    }

    fun backToCarLabel(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "← 🚗 Voiture"
        AppLanguage.EN -> "← 🚗 Car"
        AppLanguage.AR -> "← 🚗 السيارة"
        AppLanguage.DE -> "← 🚗 Auto"
    }

    fun tabSystem(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "⚙  Média & Système"
        AppLanguage.EN -> "⚙  Media & System"
        AppLanguage.AR -> "⚙  الوسائط والنظام"
        AppLanguage.DE -> "⚙  Medien & System"
    }

    fun headlightAutoLabel(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Phares Auto"
        AppLanguage.EN -> "Auto Lights"
        AppLanguage.AR -> "أضواء تلقائية"
        AppLanguage.DE -> "Licht-Auto"
    }

    fun headlightsOnSub(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Phares ON"
        AppLanguage.EN -> "Lights ON"
        AppLanguage.AR -> "الأضواء تعمل"
        AppLanguage.DE -> "Licht AN"
    }

    fun headlightsAutoWaitSub(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Auto (Phares)"
        AppLanguage.EN -> "Auto (Lights)"
        AppLanguage.AR -> "تلقائي"
        AppLanguage.DE -> "Auto (Licht)"
    }

    fun dockPickerTitle(lang: AppLanguage, slotNum: Int) = when (lang) {
        AppLanguage.FR -> "Choisir l’application • Emplacement $slotNum"
        AppLanguage.EN -> "Choose App • Dock Slot $slotNum"
        AppLanguage.AR -> "اختر تطبيقاً • الخانة $slotNum"
        AppLanguage.DE -> "App wählen • Dock-Platz $slotNum"
    }

    fun dockPickerSearchHint(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Rechercher une application installée..."
        AppLanguage.EN -> "Search installed apps..."
        AppLanguage.AR -> "ابحث عن تطبيق..."
        AppLanguage.DE -> "Installierte App suchen..."
    }

    fun dockPickerReset(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "↺  Rétablir l’icône par défaut"
        AppLanguage.EN -> "↺  Reset to default"
        AppLanguage.AR -> "↺  استعادة الافتراضي"
        AppLanguage.DE -> "↺  Standard wiederherstellen"
    }

    fun closeWord(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "✕  Fermer"
        AppLanguage.EN -> "✕  Close"
        AppLanguage.AR -> "✕  إغلاق"
        AppLanguage.DE -> "✕  Schließen"
    }

    fun tapToSyncMedia(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Appuyez pour activer la détection média"
        AppLanguage.EN -> "Tap to enable automatic media sync"
        AppLanguage.AR -> "اضغط لتفعيل مزامنة الوسائط"
        AppLanguage.DE -> "Tippen für Auto-Medienerkennung"
    }

    fun readyToPlay(lang: AppLanguage) = when (lang) {
        AppLanguage.FR -> "Prêt à lire"
        AppLanguage.EN -> "Ready to play"
        AppLanguage.AR -> "جاهز للتشغيل"
        AppLanguage.DE -> "Bereit"
    }
}
