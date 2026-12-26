package app.craftlibre.android

import android.app.Application

class Appli : Application() {
    override fun onCreate() {
        super.onCreate()
        Gestionnaire.ouvrir(this)
    }
}
