package de.marceldiy.meditagebuch

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import de.marceldiy.meditagebuch.erinnerung.Erinnerung
import de.marceldiy.meditagebuch.ui.ExportHelfer
import de.marceldiy.meditagebuch.ui.MainViewModel
import de.marceldiy.meditagebuch.ui.MediOberflaeche
import de.marceldiy.meditagebuch.ui.MediTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    // „Gespritzt“ aus der Benachrichtigung → Bestätigen-Sheet öffnen
    private val bestaetigen = mutableStateOf(false)
    private lateinit var export: ExportHelfer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        export = ExportHelfer(this) { vm.meldung(it) }
        export.cacheLeeren()
        uebernehme(intent)
        setContent { MediTheme { MediOberflaeche(vm, bestaetigen, export) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        uebernehme(intent)
    }

    override fun onResume() {
        super.onResume()
        vm.auffrischen()
    }

    private fun uebernehme(i: Intent?) {
        if (i?.getBooleanExtra(Erinnerung.EXTRA_OEFFNEN, false) == true) {
            i.removeExtra(Erinnerung.EXTRA_OEFFNEN)
            bestaetigen.value = true
        }
    }
}
