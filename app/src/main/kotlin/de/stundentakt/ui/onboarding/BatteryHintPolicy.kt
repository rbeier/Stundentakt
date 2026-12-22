package de.stundentakt.ui.onboarding

/**
 * Erkennt Hersteller, deren Energiesparmechanismen Hintergrunddienste und
 * Bedienungshilfen-Dienste erfahrungsgemäß aggressiv beenden (ONB-12, ROB-21).
 *
 * Bewusste Auswahl bekannter Hersteller (angelehnt an dontkillmyapp.com); Stock-nahe
 * Geräte (z. B. Google) erhalten keinen unnötigen Hinweis.
 */
object BatteryHintPolicy {
    private val aggressiveManufacturers = setOf(
        "xiaomi",
        "redmi",
        "poco",
        "huawei",
        "honor",
        "oneplus",
        "oppo",
        "realme",
        "vivo",
        "iqoo",
        "samsung",
        "meizu",
        "asus",
        "hmd",
        "nokia",
        "tecno",
        "infinix",
        "itel",
    )

    fun shouldShowHint(manufacturer: String): Boolean {
        val normalized = manufacturer.trim().lowercase()
        if (normalized.isEmpty()) return false
        return aggressiveManufacturers.any { oem ->
            normalized == oem ||
                normalized.startsWith("$oem ") ||
                normalized.contains(" $oem ") ||
                normalized.endsWith(" $oem")
        }
    }
}
