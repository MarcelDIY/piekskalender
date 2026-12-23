package de.marceldiy.meditagebuch.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.marceldiy.meditagebuch.domain.Bestand
import de.marceldiy.meditagebuch.domain.Eintrag
import de.marceldiy.meditagebuch.domain.Einstellungen
import de.marceldiy.meditagebuch.domain.Meiden
import de.marceldiy.meditagebuch.domain.Packung
import de.marceldiy.meditagebuch.domain.Rotation
import de.marceldiy.meditagebuch.domain.Speicher
import de.marceldiy.meditagebuch.domain.Vorschlag
import de.marceldiy.meditagebuch.domain.Verworfen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime

private val Context.einstellungenStore: DataStore<Preferences> by preferencesDataStore(name = "einstellungen")

private object Schluessel {
    val UHRZEIT = stringPreferencesKey(Speicher.UHRZEIT)
    val VORAB = booleanPreferencesKey(Speicher.VORAB)
    val RX = booleanPreferencesKey(Speicher.REAKTION)
    val NZ = booleanPreferencesKey(Speicher.NOTIZ)
    val WARN = intPreferencesKey(Speicher.WARN)
    val AUS = stringSetPreferencesKey(Speicher.AUS)
    val ANKER = stringPreferencesKey(Speicher.ANKER)
    val FERTIG = booleanPreferencesKey(Speicher.FERTIG)
    val NAME = booleanPreferencesKey(Speicher.NAME_ZEIGEN)
    val DAV_URL = stringPreferencesKey(Speicher.DAV_URL)
    val DAV_USER = stringPreferencesKey(Speicher.DAV_USER)
    val DAV_PW = stringPreferencesKey(Speicher.DAV_PW)
    val AUTO = booleanPreferencesKey(Speicher.AUTO)
    val SYNC_ZEIT = stringPreferencesKey(Speicher.SYNC_ZEIT)
    val SYNC_OK = booleanPreferencesKey(Speicher.SYNC_OK)
    val SYNC_TEXT = stringPreferencesKey(Speicher.SYNC_TEXT)
    val MEDIKAMENT = stringPreferencesKey(Speicher.MEDIKAMENT)
    val RHYTHMUS = intPreferencesKey(Speicher.RHYTHMUS)
    val VORSCHLAG = booleanPreferencesKey(Speicher.VORSCHLAG)
    val REIHENFOLGE = stringPreferencesKey(Speicher.REIHENFOLGE)
    val PACKUNGEN = stringPreferencesKey(Speicher.PACKUNGEN)
    val AUSGESETZT = stringPreferencesKey(Speicher.AUSGESETZT)
}

/** Lesen über [Speicher] (reines Kotlin, mit Unit-Tests für das Update von 0.1.x). */
private fun Preferences.zuEinstellungen() = Speicher.einstellungen(asMap().mapKeys { it.key.name })

/** Alle Daten auf einen Blick (für Oberfläche, Erinnerung und Export). */
data class Datenstand(
    val eintraege: List<Eintrag> = emptyList(),
    val meiden: List<Meiden> = emptyList(),
    val packungen: List<Packung> = emptyList(),
    val verworfen: List<Verworfen> = emptyList(),
    val einst: Einstellungen = Einstellungen(),
    val geladen: Boolean = false,
) {
    val meidenIds get() = meiden.map { it.schluessel }.toSet()
    /** Rhythmus N in Tagen. */
    val tage get() = einst.rhythmusTage
    /** Nächste Stelle laut Plan; null, wenn die Anzeige ausgeschaltet ist oder keine Stelle frei ist. */
    fun vorschlag(): Vorschlag? =
        if (einst.vorschlagAn) Rotation.vorschlag(eintraege, meidenIds, einst.ausgeschlossen, einst.reihenfolge) else null
    fun bestand() = Bestand(eintraege, meiden, packungen, verworfen, einst)
}

class Repository(context: Context) {
    private val dao = TagebuchDatenbank.hole(context).dao()
    private val store = context.applicationContext.einstellungenStore

    val einstellungen: Flow<Einstellungen> = store.data.map { it.zuEinstellungen() }

    val datenstand: Flow<Datenstand> = combine(
        dao.eintraege(), dao.meiden(), dao.packungen(), dao.verworfen(), einstellungen,
    ) { e, m, p, v, s ->
        Datenstand(e.map { it.zuDomain() }, m.map { it.zuDomain() }, p.map { it.zuDomain() }, v.map { it.zuDomain() }, s, true)
    }

    /** Einmaliger Lesezugriff (Receiver, Export). */
    suspend fun jetzt(): Datenstand = Datenstand(
        dao.eintraegeJetzt().map { it.zuDomain() },
        dao.meidenJetzt().map { it.zuDomain() },
        dao.packungenJetzt().map { it.zuDomain() },
        dao.verworfenJetzt().map { it.zuDomain() },
        einstellungen.first(),
        true,
    )

    // ---------- Einträge ----------
    suspend fun eintragNeu(e: Eintrag): Long = dao.eintragNeu(EintragEntity.von(e.copy(id = 0)))
    suspend fun eintragWiederherstellen(e: Eintrag) { dao.eintragNeu(EintragEntity.von(e)) }
    suspend fun eintragAendern(e: Eintrag) = dao.eintragAendern(EintragEntity.von(e))
    suspend fun eintragLoeschen(id: Long) = dao.eintragLoeschen(id)

    // ---------- Meiden / Vorrat ----------
    suspend fun meiden(bereich: String, stelle: Int, an: Boolean, heute: LocalDate) {
        if (an) dao.meidenSetzen(MeidenEntity(bereich, stelle, heute)) else dao.meidenAufheben(bereich, stelle)
    }
    suspend fun packungNeu(start: LocalDate, inhalt: Int) { dao.packungNeu(PackungEntity(0, start, inhalt)) }
    suspend fun verworfenNeu(datum: LocalDate, grund: String) { dao.verworfenNeu(VerworfenEntity(0, datum, grund)) }

    // ---------- Einstellungen ----------
    suspend fun setzeUhrzeit(z: LocalTime) = store.edit { it[Schluessel.UHRZEIT] = "%02d:%02d".format(z.hour, z.minute) }
    suspend fun setzeVorab(an: Boolean) = store.edit { it[Schluessel.VORAB] = an }
    suspend fun setzeErfassungReaktion(an: Boolean) = store.edit { it[Schluessel.RX] = an }
    suspend fun setzeErfassungNotiz(an: Boolean) = store.edit { it[Schluessel.NZ] = an }
    suspend fun setzeWarnTage(t: Int) = store.edit { it[Schluessel.WARN] = t }
    suspend fun setzeAusgeschlossen(s: Set<String>) = store.edit { it[Schluessel.AUS] = s }
    suspend fun setzeNameInBenachrichtigung(an: Boolean) = store.edit { it[Schluessel.NAME] = an }
    suspend fun setzeWebdav(url: String, benutzer: String) = store.edit {
        it[Schluessel.DAV_URL] = url.trim(); it[Schluessel.DAV_USER] = benutzer.trim()
    }
    suspend fun setzePasswortGeheim(geheim: String) = store.edit { it[Schluessel.DAV_PW] = geheim }
    suspend fun setzeAutoSicherung(an: Boolean) = store.edit { it[Schluessel.AUTO] = an }
    suspend fun setzeSyncStatus(zeit: java.time.LocalDateTime, ok: Boolean, text: String) = store.edit {
        it[Schluessel.SYNC_ZEIT] = zeit.withNano(0).toString(); it[Schluessel.SYNC_OK] = ok; it[Schluessel.SYNC_TEXT] = text
    }
    suspend fun setzeMedikament(name: String) = store.edit { it[Schluessel.MEDIKAMENT] = name.trim() }
    suspend fun setzeRhythmus(tage: Int) = store.edit { it[Schluessel.RHYTHMUS] = tage }
    suspend fun setzeVorschlag(an: Boolean) = store.edit { it[Schluessel.VORSCHLAG] = an }
    suspend fun setzeReihenfolge(l: List<String>) = store.edit { it[Schluessel.REIHENFOLGE] = Speicher.reihenfolgeText(l) }
    suspend fun setzePackungsgroessen(l: List<Int>) = store.edit { it[Schluessel.PACKUNGEN] = Speicher.packungenText(l) }
    /** „Heute nicht mehr erinnern“: Tag merken bzw. Schlüssel löschen. */
    suspend fun setzeAusgesetzt(tag: LocalDate) = store.edit { it[Schluessel.AUSGESETZT] = tag.toString() }
    suspend fun loescheAusgesetzt() = store.edit { it.remove(Schluessel.AUSGESETZT) }

    /** Ersteinrichtung: schreibt alle neuen Einstellungen ausdrücklich (neue Installationen ohne Packungsgrößen-Vorgabe). */
    suspend fun einrichtungAbschliessen(anker: LocalDate, uhrzeit: LocalTime, medikament: String, tage: Int, vorschlagAn: Boolean) = store.edit {
        it[Schluessel.ANKER] = anker.toString()
        it[Schluessel.UHRZEIT] = "%02d:%02d".format(uhrzeit.hour, uhrzeit.minute)
        it[Schluessel.MEDIKAMENT] = medikament.trim()
        it[Schluessel.NAME] = medikament.isNotBlank()
        it[Schluessel.RHYTHMUS] = tage
        it[Schluessel.VORSCHLAG] = vorschlagAn
        it[Schluessel.PACKUNGEN] = ""
        it[Schluessel.FERTIG] = true
    }
}
