package de.marceldiy.meditagebuch.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Gespeicherte Einstellungen (DataStore-Schlüssel → Wert) lesen, ohne Android-Abhängigkeit.
 * Fehlt ein Schlüssel, gilt das Verhalten der Version davor. Damit behält ein Update von 0.1.x
 * alles bei: Rhythmus 2, Plan-Anzeige an, Packungsgrößen 14 und 42 als Schnellwahl.
 */
object Speicher {
    // Schlüsselnamen – nie umbenennen, sonst gehen gespeicherte Einstellungen verloren
    const val UHRZEIT = "uhrzeit"
    const val VORAB = "vorab"
    const val REAKTION = "erfassung_reaktion"
    const val NOTIZ = "erfassung_notiz"
    const val WARN = "warn_tage"
    const val AUS = "ausgeschlossen"
    const val ANKER = "anker"
    const val FERTIG = "einrichtung_fertig"
    const val NAME_ZEIGEN = "name_in_benachrichtigung"
    const val DAV_URL = "webdav_url"
    const val DAV_USER = "webdav_benutzer"
    const val DAV_PW = "webdav_passwort_geheim"
    const val AUTO = "auto_sicherung"
    const val SYNC_ZEIT = "sync_zeit"
    const val SYNC_OK = "sync_ok"
    const val SYNC_TEXT = "sync_text"
    // ab 0.2.0
    const val MEDIKAMENT = "medikament"
    const val RHYTHMUS = "rhythmus_tage"
    const val VORSCHLAG = "vorschlag_an"
    const val REIHENFOLGE = "reihenfolge"
    const val PACKUNGEN = "packungsgroessen"
    // ab 0.2.1
    const val AUSGESETZT = "ausgesetzt_am"

    /** Schnellwahl der Packungsgrößen, wie sie bis 0.1.x fest eingebaut war – Vorbelegung für bestehende Installationen. */
    val PACKUNGEN_BISHER = listOf(14, 42)

    fun einstellungen(w: Map<String, Any?>): Einstellungen {
        fun text(k: String) = w[k] as? String
        fun schalter(k: String) = w[k] as? Boolean
        fun zahl(k: String) = w[k] as? Int
        val fertig = schalter(FERTIG) ?: false
        return Einstellungen(
            uhrzeit = text(UHRZEIT)?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.of(20, 0),
            vorab = schalter(VORAB) ?: true,
            erfassungReaktion = schalter(REAKTION) ?: false,
            erfassungNotiz = schalter(NOTIZ) ?: false,
            warnTage = zahl(WARN) ?: 10,
            ausgeschlossen = (w[AUS] as? Set<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet(),
            anker = text(ANKER)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            einrichtungFertig = fertig,
            nameInBenachrichtigung = schalter(NAME_ZEIGEN) ?: false,
            webdavUrl = text(DAV_URL) ?: "",
            webdavBenutzer = text(DAV_USER) ?: "",
            webdavPasswortGeheim = text(DAV_PW) ?: "",
            autoSicherung = schalter(AUTO) ?: true,
            syncZeit = text(SYNC_ZEIT)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() },
            syncOk = schalter(SYNC_OK),
            syncText = text(SYNC_TEXT) ?: "",
            medikament = text(MEDIKAMENT)?.trim() ?: "",
            rhythmusTage = zahl(RHYTHMUS)?.coerceIn(Rhythmus.MIN_TAGE, Rhythmus.MAX_TAGE) ?: Rhythmus.STANDARD_TAGE,
            vorschlagAn = schalter(VORSCHLAG) ?: true,
            reihenfolge = Bereiche.reihenfolge(text(REIHENFOLGE)),
            // Fehlt der Schlüssel: bestehende Installation (Einrichtung fertig) → bisherige 14/42, neue → keine
            packungsgroessen = text(PACKUNGEN)?.let { Vorrat.groessenAusText(it) ?: emptyList() }
                ?: if (fertig) PACKUNGEN_BISHER else emptyList(),
            // Fehlt oder ungültig → null (keine Wirkung)
            ausgesetztAm = text(AUSGESETZT)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        )
    }

    fun reihenfolgeText(l: List<String>) = l.joinToString(",")
    fun packungenText(l: List<Int>) = l.joinToString(",")
}
