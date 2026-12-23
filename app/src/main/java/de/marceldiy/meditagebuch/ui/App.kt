package de.marceldiy.meditagebuch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.marceldiy.meditagebuch.domain.Ansicht
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/** Was gerade als Bottom Sheet offen ist. */
sealed interface Blatt {
    data class Bestaetigen(val bereich: String? = null, val stelle: Int? = null, val datum: LocalDate? = null) : Blatt
    data class EintragBearbeiten(val id: Long) : Blatt
    data class BereichBlatt(val bereich: String, val stelle: Int? = null) : Blatt
    data class VorratBlatt(val formPackung: Boolean = false) : Blatt
    data object Warn : Blatt
    data class Export(val art: String) : Blatt
    data object Pdf : Blatt
    data object RhythmusWahl : Blatt
    data object PackungsWahl : Blatt
}

enum class Tab(val titel: String, val ikon: String) {
    HEUTE("Heute", Ikone.HEUTE), KARTE("Körperkarte", Ikone.KARTE), VERLAUF("Verlauf", Ikone.VERLAUF), EINST("Einstellungen", Ikone.EINST)
}

/** Gemeinsamer UI-Zustand, den die Seiten brauchen. */
class Navigation(val blatt: MutableState<Blatt?>, val tab: MutableState<Tab>, val ansicht: MutableState<Ansicht>) {
    fun oeffne(b: Blatt) { blatt.value = b }
    fun zu() { blatt.value = null }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediOberflaeche(vm: MainViewModel, bestaetigenAnfrage: MutableState<Boolean>, export: ExportHelfer) {
    val stand by vm.stand.collectAsStateWithLifecycle()
    val heute by vm.heute.collectAsStateWithLifecycle()
    val naechste by vm.naechsteErinnerung.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val tabState = rememberSaveable { mutableStateOf(Tab.HEUTE) }
    val nav = remember { Navigation(mutableStateOf(null), tabState, mutableStateOf(Ansicht.VORNE)) }
    var tab by tabState

    LaunchedEffect(Unit) {
        vm.meldungen.collect { m ->
            scope.launch {
                snack.currentSnackbarData?.dismiss()
                val r = withTimeoutOrNull(5000) {
                    snack.showSnackbar(m.text, actionLabel = if (m.rueckgaengig != null) "Rückgängig" else null, duration = SnackbarDuration.Indefinite)
                }
                if (r == null) snack.currentSnackbarData?.dismiss()
                if (r == SnackbarResult.ActionPerformed) m.rueckgaengig?.invoke()
            }
        }
    }

    if (!stand.geladen) { Box(Modifier.fillMaxSize().background(Farben.bg)); return }
    if (!stand.einst.einrichtungFertig) { Einrichtung(vm, heute); return }

    LaunchedEffect(bestaetigenAnfrage.value) {
        if (bestaetigenAnfrage.value) {
            bestaetigenAnfrage.value = false
            tab = Tab.HEUTE
            if (stand.eintraege.none { it.datum == heute }) nav.oeffne(Blatt.Bestaetigen())
        }
    }

    Scaffold(
        containerColor = Farben.bg,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            Row(Modifier.fillMaxWidth().background(Farben.bg).statusBarsPadding().heightIn(min = 60.dp).padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(tab.titel, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Farben.surface) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Ikon(t.ikon, farbe = if (tab == t) Farben.onPrimaryCont else Farben.muted) },
                        label = { Text(t.titel, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Farben.primaryCont, selectedTextColor = Farben.text, unselectedTextColor = Farben.muted,
                        ),
                    )
                }
            }
        },
    ) { innen ->
        Column(
            Modifier.padding(innen).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (tab) {
                Tab.HEUTE -> HeuteSeite(stand, heute, naechste, nav, { vm.heuteNichtErinnern(it) }, { vm.heuteNichtZurueck() })
                Tab.KARTE -> KarteSeite(stand, heute, nav)
                Tab.VERLAUF -> VerlaufSeite(stand, heute, nav)
                Tab.EINST -> EinstellungenSeite(stand, vm, nav)
            }
        }
    }

    val offen = nav.blatt.value
    if (offen != null) {
        val zustand = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { nav.zu() }, sheetState = zustand, containerColor = Farben.surface2,
        ) {
            Column(
                Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (offen) {
                    is Blatt.Bestaetigen -> BestaetigenBlatt(offen, stand, heute, vm, nav)
                    is Blatt.EintragBearbeiten -> EintragBlatt(offen.id, stand, heute, vm, nav)
                    is Blatt.BereichBlatt -> BereichBlatt(offen, stand, heute, vm, nav)
                    is Blatt.VorratBlatt -> VorratBlatt(offen.formPackung, stand, heute, vm, nav)
                    is Blatt.Warn -> WarnBlatt(stand, vm, nav)
                    is Blatt.Export -> ExportBlatt(offen.art, stand, export, nav)
                    is Blatt.Pdf -> PdfBlatt(stand, export, nav)
                    is Blatt.RhythmusWahl -> RhythmusBlatt(stand, vm, nav)
                    is Blatt.PackungsWahl -> PackungenBlatt(stand, vm, nav)
                }
            }
        }
    }
}
