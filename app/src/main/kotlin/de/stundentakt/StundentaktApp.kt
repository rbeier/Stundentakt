package de.stundentakt

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

open class StundentaktApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val container: AppContainer by lazy { createContainer(appScope) }

    /** Tests ersetzen den Container (Robolectric, `@Config(application = ...)`). */
    protected open fun createContainer(scope: CoroutineScope): AppContainer = AppContainer(this, scope)

    override fun onCreate() {
        super.onCreate()
        // PRIV-21: Aufbewahrungslöschung beim App-Start und danach stündlich.
        appScope.launch { container.retentionCleaner.runPeriodically() }
        // ENF-06: Abschalten des Dienstes in den Systemeinstellungen soll sofort sichtbar werden.
        container.statusMonitor.observeSystemSettings(this)
        // FRI-32: Freigabefenster enden bei Hintergrund und Bildschirm aus.
        container.gateRevocation.attach(this)
    }
}
