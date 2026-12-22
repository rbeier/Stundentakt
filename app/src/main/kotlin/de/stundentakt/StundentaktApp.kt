package de.stundentakt

import android.app.Application

class StundentaktApp : Application() {
    val container: AppContainer by lazy { AppContainer() }
}
