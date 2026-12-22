package de.stundentakt.enforcement.overlay

import android.content.Context
import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Wurzelansicht eines Overlay-Fensters. Der Klassenname darf **nicht** auf `Activity` enden:
 * der Ereignisfilter aus Plan 05 wertet eigene Fenster nur dann als Vordergrundwechsel, wenn
 * der Klassenname so endet (ENF-16). Ein Test hält das fest.
 *
 * Zurück-Taste (ENF-15): Die Ansicht schluckt die Taste und ruft [onBack] genau einmal je
 * Tastendruck auf. Ab Android 13 kommt die Zurück-Geste je nach App-Einstellung nicht mehr als
 * Taste, sondern als Rückruf am `OnBackInvokedDispatcher` an; deshalb ist beides angebunden.
 */
internal class OverlayRootView(context: Context, private val onBack: (() -> Unit)?) : FrameLayout(context) {
    private var backCallback: OnBackInvokedCallback? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handler = onBack
        if (handler != null && event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) handler()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val handler = onBack ?: return
        if (Build.VERSION.SDK_INT >= 33) {
            val callback = OnBackInvokedCallback { handler() }
            backCallback = callback
            findOnBackInvokedDispatcher()
                ?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        }
    }

    override fun onDetachedFromWindow() {
        if (Build.VERSION.SDK_INT >= 33) {
            backCallback?.let { findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(it) }
        }
        backCallback = null
        super.onDetachedFromWindow()
    }
}

/**
 * Ein Compose-Inhalt in einem eigenen Fenster am `WindowManager`.
 *
 * Android-Hintergrund: Ein `ComposeView` läuft normalerweise innerhalb einer Activity, die ihm
 * Lebenszyklus, Zustandsspeicher und ViewModel-Speicher liefert. Ein Overlay hat keine Activity;
 * deshalb hängt hier ein eigener [OverlayLifecycleOwner] an der **Wurzel** des Fensters (Compose
 * sucht ihn von der Fensterwurzel aus). Beim Entfernen wird die Komposition abgebaut und der
 * Besitzer zerstört, damit nichts im Speicher hängen bleibt.
 */
internal class ComposeOverlayWindow(
    context: Context,
    private val host: WindowHost,
    private val params: WindowManager.LayoutParams,
    onBack: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    private val owner = OverlayLifecycleOwner()
    private val root = OverlayRootView(context, onBack)
    private val compose = ComposeView(context)

    var isShown: Boolean = false
        private set

    init {
        root.setViewTreeLifecycleOwner(owner)
        root.setViewTreeSavedStateRegistryOwner(owner)
        root.setViewTreeViewModelStoreOwner(owner)
        compose.setContent { OverlayTheme(content) }
        root.addView(compose)
    }

    /** `false`, wenn das System das Fenster ablehnt (Berechtigung weg). Dann bleibt nichts zurück. */
    fun show(): Boolean {
        if (isShown) return true
        return try {
            host.add(root, params)
            owner.resume()
            isShown = true
            true
        } catch (_: SecurityException) {
            owner.destroy()
            false
        } catch (_: WindowManager.BadTokenException) {
            owner.destroy()
            false
        }
    }

    /** Einmalig: danach ist das Fenster weg und der Besitzer zerstört. Ein zweiter Aufruf ist harmlos. */
    fun remove() {
        if (!isShown) return
        isShown = false
        compose.disposeComposition()
        try {
            host.remove(root)
        } catch (_: IllegalArgumentException) {
            // Das System hat das Fenster schon entfernt.
        }
        owner.destroy()
    }
}
