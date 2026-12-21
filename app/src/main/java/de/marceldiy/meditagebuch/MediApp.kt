package de.marceldiy.meditagebuch

import android.app.Application
import de.marceldiy.meditagebuch.erinnerung.Erinnerung

class MediApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Erinnerung.kanalAnlegen(this)
        // Bei jedem App-Start neu planen
        Erinnerung.planenAsync(this)
    }
}
