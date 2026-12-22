package de.stundentakt.data

import android.content.Context
import android.provider.Settings
import de.stundentakt.domain.Clock
import java.time.ZoneId
import java.util.UUID
import android.os.SystemClock as AndroidSystemClock

/**
 * Die echte Uhr: einzige Stelle, an der die Domäne an die Systemzeit angeschlossen wird
 * (ARC-21). Die Boot-Kennung ist der Boot-Zähler des Systems (`Settings.Global.BOOT_COUNT`,
 * ohne Berechtigung lesbar); sie ändert sich bei jedem Neustart (ROB-04, OPEN-03).
 *
 * Fehlt der Zähler (Hersteller-ROM ohne Wert), greift ein Rückfall: eine zufällige Kennung, die in
 * den privaten Einstellungen der App liegt und neu gewürfelt wird, sobald die monotone Uhr
 * rückwärts gelaufen ist (nur ein Neustart setzt sie zurück). Schwäche: ein Neustart bleibt
 * unbemerkt, wenn die monotone Uhr bis zum nächsten Aufruf den alten Stand schon wieder überholt
 * hat. Die Wanduhr bleibt bewusst außen vor, sonst ließe sich über Zeitverstellen ein
 * "neuer Boot" erzeugen.
 */
class SystemClock(private val context: Context) : Clock {
    override fun wallClockMillis(): Long = System.currentTimeMillis()

    override fun monotonicMillis(): Long = AndroidSystemClock.elapsedRealtime()

    override fun zone(): ZoneId = ZoneId.systemDefault()

    override fun bootId(): String {
        val count = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, UNKNOWN)
        return if (count >= 0) count.toString() else fallbackBootId()
    }

    private fun fallbackBootId(): String = synchronized(LOCK) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = monotonicMillis()
        var id = prefs.getString(KEY_ID, null)
        if (id == null || now < prefs.getLong(KEY_LAST_MONOTONIC, 0L)) {
            id = "r-" + UUID.randomUUID()
        }
        prefs.edit().putString(KEY_ID, id).putLong(KEY_LAST_MONOTONIC, now).apply()
        id
    }

    private companion object {
        const val UNKNOWN = -1
        const val PREFS = "boot_id_fallback"
        const val KEY_ID = "id"
        const val KEY_LAST_MONOTONIC = "last_monotonic"
        val LOCK = Any()
    }
}
