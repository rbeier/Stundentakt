package de.stundentakt.data

import android.content.Context
import android.provider.Settings
import de.stundentakt.domain.Clock
import java.time.ZoneId
import android.os.SystemClock as AndroidSystemClock

/**
 * Die echte Uhr: einzige Stelle, an der die Domäne an die Systemzeit angeschlossen wird
 * (ARC-21). Die Boot-Kennung ist der Boot-Zähler des Systems (`Settings.Global.BOOT_COUNT`,
 * ohne Berechtigung lesbar); sie ändert sich bei jedem Neustart (ROB-04).
 */
class SystemClock(private val context: Context) : Clock {
    override fun wallClockMillis(): Long = System.currentTimeMillis()

    override fun monotonicMillis(): Long = AndroidSystemClock.elapsedRealtime()

    override fun zone(): ZoneId = ZoneId.systemDefault()

    override fun bootId(): String {
        val count = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, UNKNOWN)
        return count.toString()
    }

    private companion object {
        const val UNKNOWN = -1
    }
}
