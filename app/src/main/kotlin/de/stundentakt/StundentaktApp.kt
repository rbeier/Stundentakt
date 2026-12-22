package de.stundentakt

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StundentaktApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val container: AppContainer by lazy { AppContainer(this, appScope) }

    override fun onCreate() {
        super.onCreate()
        // PRIV-21: Aufbewahrungslöschung beim App-Start und danach stündlich.
        appScope.launch { container.retentionCleaner.runPeriodically() }
    }
}
