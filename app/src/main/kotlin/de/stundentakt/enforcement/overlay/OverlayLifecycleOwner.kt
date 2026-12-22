package de.stundentakt.enforcement.overlay

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.SavedStateRegistryController

/**
 * Lebenszyklus, Zustandsspeicher und ViewModel-Speicher für ein Overlay-Fenster.
 *
 * Eine Activity bringt diese drei Dinge von selbst mit; ein Fenster, das der `WindowManager`
 * direkt verwaltet, nicht. Compose verlangt sie aber, sonst bricht es beim Anhängen ab. Jedes
 * Overlay-Fenster bekommt deshalb einen eigenen Besitzer, der beim Anzeigen auf RESUMED geht
 * und beim Entfernen zerstört wird.
 */
internal class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    init {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    fun resume() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }
}
