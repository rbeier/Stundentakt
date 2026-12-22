package de.stundentakt.ui.friction

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle

/**
 * Beendet alle Freigabefenster, sobald die App in den Hintergrund geht oder der Bildschirm ausgeht
 * (FRI-32). "Hintergrund" heißt: keine Activity der App ist mehr gestartet. Eine
 * Konfigurationsänderung (Drehen) zählt nicht, sonst fiele das Fenster mitten im Bearbeiten weg.
 */
class GateRevocation(private val gate: FrictionGate) : Application.ActivityLifecycleCallbacks {
    private var startedActivities = 0

    fun attach(application: Application) {
        application.registerActivityLifecycleCallbacks(this)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_SCREEN_OFF) gate.revokeAll()
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        // Wie SystemBroadcasts: auf API 31/32 die einfache Variante (keine zusätzliche Berechtigung).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            application.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            application.registerReceiver(receiver, filter)
        }
    }

    override fun onActivityStarted(activity: Activity) {
        startedActivities++
    }

    override fun onActivityStopped(activity: Activity) {
        startedActivities = (startedActivities - 1).coerceAtLeast(0)
        if (startedActivities == 0 && !activity.isChangingConfigurations) gate.revokeAll()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
