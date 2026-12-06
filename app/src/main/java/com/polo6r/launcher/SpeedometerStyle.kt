package com.polo6r.launcher

enum class SpeedometerStyle(
    val id: String,
    val nameFr: String,
    val nameEn: String,
    val nameAr: String,
    val nameDe: String,
    val descFr: String,
    val descEn: String,
    val descAr: String,
    val descDe: String
) {
    OFF(
        id = "OFF",
        nameFr = "Masqué (Sans compteur)",
        nameEn = "Hidden (No Counter)",
        nameAr = "مخفي (بدون عداد)",
        nameDe = "Ausgeblendet",
        descFr = "Route et voiture uniquement",
        descEn = "Clean road & car view only",
        descAr = "السيارة والطريق فقط",
        descDe = "Nur Straße & Fahrzeug"
    ),
    MINIMAL_PILL(
        id = "MINIMAL_PILL",
        nameFr = "Minimaliste (Sans arc)",
        nameEn = "Minimalist (No Arc)",
        nameAr = "بسيط بدون قوس",
        nameDe = "Minimalistisch",
        descFr = "Chiffres épurés flottants",
        descEn = "Clean floating speed digits",
        descAr = "أرقام سرعة عائمة نظيفة",
        descDe = "Klare schwebende Zahl"
    ),
    DIGITAL_HUD(
        id = "DIGITAL_HUD",
        nameFr = "Virtual Cockpit HUD",
        nameEn = "Virtual Cockpit HUD",
        nameAr = "شاشة رقمية HUD",
        nameDe = "Digital Cockpit HUD",
        descFr = "Barre LED segmentée VAG",
        descEn = "Segmented LED speed bar",
        descAr = "شريط سرعة LED حديث",
        descDe = "LED-Segmentbalken"
    ),
    ARC_CLASSIC(
        id = "ARC_CLASSIC",
        nameFr = "Demi-cercle Classique",
        nameEn = "Classic Half-Arc",
        nameAr = "نصف دائرة كلاسيكي",
        nameDe = "Klassischer Halbkreis",
        descFr = "Arc semi-circulaire d’origine",
        descEn = "Original half-circle gauge",
        descAr = "نصف الدائرة الأصلي",
        descDe = "Klassischer Halbkreis"
    ),
    SPORT_RING(
        id = "SPORT_RING",
        nameFr = "Cadran Sport GTI / R",
        nameEn = "Sport Dial GTI / R",
        nameAr = "عداد رياضي GTI / R",
        nameDe = "Sport-Tacho GTI / R",
        descFr = "Cercle sport avec aiguille LED",
        descEn = "Sport dial with glowing needle",
        descAr = "قرص رياضي مع مؤشر مضيء",
        descDe = "Sport-Zifferblatt mit Zeiger"
    ),
    ANALOG_NEEDLE_PRO(
        id = "ANALOG_NEEDLE_PRO",
        nameFr = "Compteur Aiguille OEM",
        nameEn = "OEM Analog Needle",
        nameAr = "عداد إبرة كلاسيكي OEM",
        nameDe = "Analog-Tacho OEM",
        descFr = "Graduations 0–240 + aiguille rouge",
        descEn = "0–240 scale + red needle",
        descAr = "مقياس 0-240 مع إبرة حمراء",
        descDe = "0–240 Skala + roter Zeiger"
    ),
    AUDI_VIRTUAL_ARC(
        id = "AUDI_VIRTUAL_ARC",
        nameFr = "Virtual Wing Cockpit",
        nameEn = "Virtual Wing Cluster",
        nameAr = "عداد أجنحة افتراضي",
        nameDe = "Virtual Wing Cockpit",
        descFr = "Ailes latérales LED + vitesse",
        descEn = "Dual angled telemetry wings",
        descAr = "أجنحة قياس مزدوجة حديثة",
        descDe = "Zwei LED-Telemetrieflügel"
    ),
    PORSCHE_CHRONO(
        id = "PORSCHE_CHRONO",
        nameFr = "Sport Chrono GT",
        nameEn = "Sport Chrono GT",
        nameAr = "سبورت كرونو GT",
        nameDe = "Sport Chrono GT",
        descFr = "Bague chrono dorée & digitale",
        descEn = "Motorsport chrono ring dial",
        descAr = "حلقة كرونو رياضية",
        descDe = "Motorsport-Chronoring"
    ),
    TWIN_TURBO(
        id = "TWIN_TURBO",
        nameFr = "Double Cadran Chrono",
        nameEn = "Twin Chrono Gauges",
        nameAr = "عداد مزدوج كرونو",
        nameDe = "Doppel-Chrono",
        descFr = "Double compteur vitesse & boost",
        descEn = "Twin speed & power dials",
        descAr = "مؤشر مزدوج للسرعة والقوة",
        descDe = "Doppelinstrument Tacho & Power"
    ),
    NEON_CYBER(
        id = "NEON_CYBER",
        nameFr = "Cyber Horizon Matrix",
        nameEn = "Cyber Horizon Matrix",
        nameAr = "مصفوفة سايبر نيون",
        nameDe = "Cyber Horizon Matrix",
        descFr = "Viseur futuriste angulaire",
        descEn = "Futuristic angled HUD brackets",
        descAr = "واجهة سايبر مستقبلية",
        descDe = "Futuristisches Cyber-HUD"
    ),
    RETRO_VAG_LCD(
        id = "RETRO_VAG_LCD",
        nameFr = "Compteur MFA Rétro",
        nameEn = "Retro VAG MFA Cluster",
        nameAr = "شاشة VAG كلاسيكية MFA",
        nameDe = "Retro VAG MFA-Display",
        descFr = "Affichage digital style Golf/Polo",
        descEn = "Classic Golf/Polo LCD block",
        descAr = "شاشة رقمية كلاسيكية",
        descDe = "Klassisches MFA-LCD-Display"
    ),
    PRO_CORNER_BADGE(
        id = "PRO_CORNER_BADGE",
        nameFr = "Badge Discret en Coin",
        nameEn = "Compact Corner Badge",
        nameAr = "شارة زاوية مدمجة",
        nameDe = "Kompakt-Eckenanzeige",
        descFr = "Laisse 90% du paysage libre",
        descEn = "Keeps sky & road wide open",
        descAr = "يترك المنظر مفتوحاً بالكامل",
        descDe = "Lässt volle Sicht auf Straße"
    );

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> nameFr
        AppLanguage.EN -> nameEn
        AppLanguage.AR -> nameAr
        AppLanguage.DE -> nameDe
    }

    fun subtitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> descFr
        AppLanguage.EN -> descEn
        AppLanguage.AR -> descAr
        AppLanguage.DE -> descDe
    }

    companion object {
        fun fromId(id: String?): SpeedometerStyle =
            entries.firstOrNull { it.id == id } ?: ARC_CLASSIC
    }
}
