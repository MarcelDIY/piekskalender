package de.marceldiy.meditagebuch.domain

import java.time.LocalDate
import java.time.LocalTime

/** Ein Eintrag „gespritzt“. stelle = Index 0–5 (entspricht Nummer 1–6). */
data class Eintrag(
    val id: Long = 0,
    val datum: LocalDate,
    val zeit: LocalTime,
    val bereich: String,
    val stelle: Int,
    val reaktion: String? = null,
    val notiz: String = "",
)

/** Packung mit Startdatum und Inhalt (Einheiten). */
data class Packung(val id: Long = 0, val start: LocalDate, val inhalt: Int)

/** Verworfene Einheit: zählt vom Vorrat ab, ist aber keine Injektion. */
data class Verworfen(val id: Long = 0, val datum: LocalDate, val grund: String)

/** Stelle, die gerade gemieden wird. */
data class Meiden(val bereich: String, val stelle: Int, val seit: LocalDate) {
    val schluessel get() = StelleId(bereich, stelle)
}

data class StelleId(val bereich: String, val stelle: Int)

/** Einstellungen (DataStore). anker = erster Fälligkeitstag aus der Ersteinrichtung. */
data class Einstellungen(
    val uhrzeit: LocalTime = LocalTime.of(20, 0),
    val vorab: Boolean = true,
    val erfassungReaktion: Boolean = false,
    val erfassungNotiz: Boolean = false,
    val warnTage: Int = 10,
    val ausgeschlossen: Set<String> = emptySet(),
    val anker: LocalDate? = null,
    val einrichtungFertig: Boolean = false,
    val nameInBenachrichtigung: Boolean = false,
    // ab 0.2.0: Medikament frei, Rhythmus alle N Tage, Plan-Reihenfolge, Packungsgrößen
    val medikament: String = "",
    val rhythmusTage: Int = Rhythmus.STANDARD_TAGE,
    val vorschlagAn: Boolean = true,
    val reihenfolge: List<String> = Bereiche.IDS,
    val packungsgroessen: List<Int> = emptyList(),
    // ab 0.2.1: „Heute nicht mehr erinnern“ – wirkt nur, wenn das Datum heute ist; nie im Export
    val ausgesetztAm: LocalDate? = null,
    // Stufe 2: WebDAV-Sicherung (Passwort nur verschlüsselt, nie im Export)
    val webdavUrl: String = "",
    val webdavBenutzer: String = "",
    val webdavPasswortGeheim: String = "",
    val autoSicherung: Boolean = true,
    val syncZeit: java.time.LocalDateTime? = null,
    val syncOk: Boolean? = null,
    val syncText: String = "",
) {
    companion object {
        val WARN_STUFEN = listOf(7, 10, 14, 21, 28)
        const val VORAB_MINUTEN = 30L
    }
}

val REAKTIONEN = listOf("Rötung", "Schwellung", "Verhärtung", "Schmerz", "Bluterguss")
val VERWORFEN_GRUENDE = listOf("Spritze defekt", "Beim Aufziehen verloren", "Heruntergefallen", "Sonstiges")

/** Chronologische Sortierung: Datum, Uhrzeit, ID. */
val EINTRAG_ORDNUNG: Comparator<Eintrag> = compareBy<Eintrag>({ it.datum }, { it.zeit }, { it.id })

fun List<Eintrag>.chronologisch(): List<Eintrag> = sortedWith(EINTRAG_ORDNUNG)
