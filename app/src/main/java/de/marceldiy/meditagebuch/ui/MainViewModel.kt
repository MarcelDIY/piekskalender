package de.marceldiy.meditagebuch.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.marceldiy.meditagebuch.data.Datenstand
import de.marceldiy.meditagebuch.data.Repository
import de.marceldiy.meditagebuch.domain.Bereiche
import de.marceldiy.meditagebuch.domain.Eintrag
import de.marceldiy.meditagebuch.domain.HeuteNicht
import de.marceldiy.meditagebuch.domain.Nachtragen
import de.marceldiy.meditagebuch.domain.Rhythmus
import de.marceldiy.meditagebuch.domain.Rotation
import de.marceldiy.meditagebuch.erinnerung.Erinnerung
import de.marceldiy.meditagebuch.sicherung.Tresor
import de.marceldiy.meditagebuch.sicherung.WebDavSicherung
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

/** Meldung für die Snackbar; rueckgaengig = optionale Aktion „Rückgängig“. */
data class Meldung(val text: String, val rueckgaengig: (() -> Unit)? = null)

@OptIn(FlowPreview::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)

    val stand: StateFlow<Datenstand> = repo.datenstand.stateIn(viewModelScope, SharingStarted.Eagerly, Datenstand())

    private val _heute = MutableStateFlow(LocalDate.now())
    val heute: StateFlow<LocalDate> = _heute

    private val _naechsteErinnerung = MutableStateFlow<ZonedDateTime?>(null)
    val naechsteErinnerung: StateFlow<ZonedDateTime?> = _naechsteErinnerung

    private val _meldungen = MutableSharedFlow<Meldung>(extraBufferCapacity = 4)
    val meldungen = _meldungen.asSharedFlow()

    init {
        // Nach jeder Änderung an Einträgen oder Einstellungen neu planen
        viewModelScope.launch {
            stand.filter { it.geladen }.debounce(300).collect { planen(it) }
        }
        // „Heute“ auch über Mitternacht aktuell halten (Alarme planen sich selbst, hier nur Anzeige)
        viewModelScope.launch {
            while (true) {
                val jetzt = LocalDateTime.now()
                val bisMitternacht = Duration.between(jetzt, jetzt.toLocalDate().plusDays(1).atStartOfDay()).toMillis()
                delay(bisMitternacht + 1_000)
                _heute.value = LocalDate.now()
            }
        }
    }

    private fun planen(s: Datenstand) {
        _naechsteErinnerung.value = Erinnerung.planen(getApplication(), s)
    }

    /** Beim Zurückkehren in die App: Datum aktualisieren und neu planen. */
    fun auffrischen() {
        _heute.value = LocalDate.now()
        if (stand.value.geladen) planen(stand.value)
    }

    private fun melden(text: String, rueckgaengig: (() -> Unit)? = null) { _meldungen.tryEmit(Meldung(text, rueckgaengig)) }

    // ---------- Einträge ----------
    fun speichern(datum: LocalDate, bereich: String, stelle: Int, reaktion: String?, notiz: String) = viewModelScope.launch {
        if (!Nachtragen.datumErlaubt(datum, LocalDate.now())) { melden(ZUKUNFT_TEXT); return@launch }
        val zeit = if (datum == LocalDate.now()) LocalTime.now().withSecond(0).withNano(0) else stand.value.einst.uhrzeit
        val e = Eintrag(0, datum, zeit, bereich, stelle, reaktion, notiz.trim())
        val id = repo.eintragNeu(e)
        ausgesetztAufheben(datum)
        sicherungEinplanen()
        melden("Eingetragen: ${Bereiche.von(bereich).kurz}, Stelle ${stelle + 1}") {
            viewModelScope.launch { repo.eintragLoeschen(id); melden("Eintrag zurückgenommen") }
        }
    }

    fun aendern(e: Eintrag) = viewModelScope.launch {
        if (!Nachtragen.datumErlaubt(e.datum, LocalDate.now())) { melden(ZUKUNFT_TEXT); return@launch }
        repo.eintragAendern(e)
        ausgesetztAufheben(e.datum)
        sicherungEinplanen()
        melden("Eintrag vom ${kurzDatum(e.datum)} gespeichert")
    }

    fun loeschen(e: Eintrag) = viewModelScope.launch {
        repo.eintragLoeschen(e.id)
        sicherungEinplanen()
        melden("Eintrag vom ${kurzDatum(e.datum)} gelöscht") { viewModelScope.launch { repo.eintragWiederherstellen(e) } }
    }

    /** Eintrag für heute → „Heute nicht mehr erinnern“ erledigt sich, Schlüssel löschen. */
    private suspend fun ausgesetztAufheben(eintragDatum: LocalDate) {
        if (HeuteNicht.nachEintragLoeschen(stand.value.einst.ausgesetztAm, eintragDatum, LocalDate.now())) repo.loescheAusgesetzt()
    }

    // ---------- Heute nicht mehr erinnern ----------
    /** Knopf auf der Heute-Karte; [kartenDatum] = angezeigter Tag (Mitternacht-Schutz wie bei der Benachrichtigung). */
    fun heuteNichtErinnern(kartenDatum: LocalDate) = viewModelScope.launch {
        if (!Erinnerung.heuteNicht(getApplication(), kartenDatum)) auffrischen()
    }

    /** Rückgängig am selben Tag: Schlüssel löschen; die Neuplanung läuft über den Datenstand (Uhrzeit vorbei → morgen). */
    fun heuteNichtZurueck() = viewModelScope.launch { repo.loescheAusgesetzt() }

    /** Reaktion am zuletzt genutzten Eintrag einer Stelle setzen (Bereich-Sheet). */
    fun reaktionSetzen(e: Eintrag, reaktion: String?) = viewModelScope.launch { repo.eintragAendern(e.copy(reaktion = reaktion)) }

    // ---------- Meiden / Bereiche ----------
    fun meiden(bereich: String, stelle: Int, an: Boolean) = viewModelScope.launch { repo.meiden(bereich, stelle, an, LocalDate.now()) }

    fun ausschliessenUmschalten(bereich: String) {
        val neu = Rotation.umschalten(stand.value.einst.ausgeschlossen, bereich)
        if (neu == null) { melden("Mindestens ein Bereich muss aktiv bleiben"); return }
        viewModelScope.launch { repo.setzeAusgeschlossen(neu) }
    }

    fun aufnehmen(bereich: String) = viewModelScope.launch {
        repo.setzeAusgeschlossen(stand.value.einst.ausgeschlossen - bereich)
        melden("${Bereiche.von(bereich).name} wieder aktiv")
    }

    // ---------- Vorrat ----------
    fun packungNeu(start: LocalDate, inhalt: Int) = viewModelScope.launch {
        repo.packungNeu(start, inhalt); melden("Packung mit $inhalt Einheiten hinzugefügt")
    }

    fun verworfenNeu(grund: String) = viewModelScope.launch {
        repo.verworfenNeu(LocalDate.now(), grund); melden("Verworfen eingetragen · Vorrat −1")
    }

    // ---------- Einstellungen ----------
    fun uhrzeit(z: LocalTime) = viewModelScope.launch {
        repo.setzeUhrzeit(z); melden("Erinnerung jetzt um ${uhr(z)} Uhr")
    }
    fun vorab(an: Boolean) = viewModelScope.launch { repo.setzeVorab(an) }
    fun erfassungReaktion(an: Boolean) = viewModelScope.launch { repo.setzeErfassungReaktion(an) }
    fun erfassungNotiz(an: Boolean) = viewModelScope.launch { repo.setzeErfassungNotiz(an) }
    fun nameInBenachrichtigung(an: Boolean) = viewModelScope.launch { repo.setzeNameInBenachrichtigung(an) }
    fun medikament(name: String) {
        if (name.trim() != stand.value.einst.medikament) viewModelScope.launch { repo.setzeMedikament(name) }
    }
    fun rhythmus(tage: Int) = viewModelScope.launch {
        repo.setzeRhythmus(tage.coerceIn(Rhythmus.MIN_TAGE, Rhythmus.MAX_TAGE)); melden("Rhythmus: ${Rhythmus.text(tage)}")
    }
    fun vorschlagAn(an: Boolean) = viewModelScope.launch { repo.setzeVorschlag(an) }
    fun verschieben(bereich: String, richtung: Int) = viewModelScope.launch {
        repo.setzeReihenfolge(Bereiche.verschieben(stand.value.einst.reihenfolge, bereich, richtung))
    }
    fun reihenfolgeVorlage() = viewModelScope.launch { repo.setzeReihenfolge(Bereiche.IDS); melden("Reihenfolge der Vorlage übernommen") }
    fun packungsgroessen(l: List<Int>) = viewModelScope.launch { repo.setzePackungsgroessen(l) }
    fun warnTage(t: Int) = viewModelScope.launch {
        repo.setzeWarnTage(t); melden("Hinweis ab $t Tagen Restreichweite")
    }

    fun testErinnerung() {
        Erinnerung.testIn1Minute(getApplication()); melden("Test-Erinnerung in 1 Minute")
    }

    /** Ersteinrichtung abschließen; optional echter Eintrag für die letzte Injektion. */
    fun einrichtungAbschliessen(anker: LocalDate, letzte: Eintrag?, uhrzeit: LocalTime, medikament: String, tage: Int, vorschlagAn: Boolean) =
        viewModelScope.launch {
            if (letzte != null) repo.eintragNeu(letzte)
            repo.einrichtungAbschliessen(anker, uhrzeit, medikament, tage, vorschlagAn)
        }

    fun meldung(text: String) = melden(text)

    private companion object {
        const val ZUKUNFT_TEXT = "Datum in der Zukunft, nicht gespeichert"
    }

    // ---------- Stufe 2: WebDAV ----------
    private val _syncLaeuft = MutableStateFlow(false)
    val syncLaeuft: StateFlow<Boolean> = _syncLaeuft

    /** Automatisch nach jeder Änderung an Einträgen – nur wenn eingeschaltet und Adresse gesetzt (WorkManager, nur WLAN). */
    private fun sicherungEinplanen() {
        val e = stand.value.einst
        if (e.autoSicherung && e.webdavUrl.isNotBlank()) WebDavSicherung.einplanen(getApplication())
    }

    /** Letzter Schreibvorgang der Zugangsdaten – die Synchronisierung wartet darauf. */
    private var zugangJob: Job? = null

    /** Zugangsdaten speichern (beim Verlassen eines Feldes, nicht je Tastendruck); nur wenn geändert. */
    fun zugangSpeichern(url: String, benutzer: String, passwort: String) {
        val e = stand.value.einst
        val vorher = zugangJob
        zugangJob = viewModelScope.launch {
            vorher?.join()
            if (url != e.webdavUrl || benutzer != e.webdavBenutzer) repo.setzeWebdav(url, benutzer)
            if (passwort != passwortKlartext()) repo.setzePasswortGeheim(Tresor.verschluesseln(passwort))
        }
    }
    fun passwortKlartext(): String = Tresor.entschluesseln(stand.value.einst.webdavPasswortGeheim)
    fun autoSicherung(an: Boolean) = viewModelScope.launch {
        repo.setzeAutoSicherung(an); melden(if (an) "Automatische Sicherung an" else "Automatische Sicherung aus")
    }

    fun jetztSynchronisieren() {
        if (_syncLaeuft.value) return
        _syncLaeuft.value = true
        viewModelScope.launch {
            try {
                zugangJob?.join()
                val r = WebDavSicherung.laufen(getApplication())
                melden(if (r.ok) "Gesichert" else r.text)
            } finally {
                _syncLaeuft.value = false
            }
        }
    }
}
