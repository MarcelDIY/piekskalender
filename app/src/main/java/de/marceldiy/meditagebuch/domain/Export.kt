package de.marceldiy.meditagebuch.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Datenbestand für Export (ohne Passwort). */
data class Bestand(
    val eintraege: List<Eintrag>,
    val meiden: List<Meiden>,
    val packungen: List<Packung>,
    val verworfen: List<Verworfen>,
    val einstellungen: Einstellungen,
)

object Export {
    const val SCHEMA_VERSION = 1
    private val ZEIT = DateTimeFormatter.ofPattern("HH:mm")

    /**
     * CSV für Excel (de): UTF-8 mit BOM, Semikolon, CRLF.
     * Spalten typ;datum;zeit;bereich;stelle;reaktion;notiz – typ = injektion | verworfen (Grund steht in notiz).
     */
    fun csv(b: Bestand): String {
        val sb = StringBuilder().append(Char(0xFEFF)) // BOM für Excel
        sb.append("typ;datum;zeit;bereich;stelle;reaktion;notiz\r\n")
        data class Zeile(val datum: LocalDate, val sortZeit: String, val felder: List<String>)
        val zeilen = b.eintraege.map {
            Zeile(it.datum, it.zeit.format(ZEIT), listOf("injektion", it.datum.toString(), it.zeit.format(ZEIT),
                Bereiche.von(it.bereich).name, (it.stelle + 1).toString(), it.reaktion ?: "", it.notiz))
        } + b.verworfen.map {
            Zeile(it.datum, "", listOf("verworfen", it.datum.toString(), "", "", "", "", it.grund))
        }
        zeilen.sortedWith(compareBy({ it.datum }, { it.sortZeit })).forEach { z ->
            sb.append(z.felder.joinToString(";") { csvFeld(it) }).append("\r\n")
        }
        return sb.toString()
    }

    fun csvFeld(s: String): String =
        if (s.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    /** JSON-Vollsicherung, importfähig aufgebaut (schemaVersion, IDs der Bereiche, Stelle 1–6). */
    fun json(b: Bestand, erstellt: LocalDateTime): String {
        val e = b.einstellungen
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"app\": ${str(Marke.DATEI)},\n")
        sb.append("  \"schemaVersion\": $SCHEMA_VERSION,\n")
        sb.append("  \"erstellt\": ${str(erstellt.withNano(0).toString())},\n")
        sb.append("  \"eintraege\": [")
        sb.append(b.eintraege.chronologisch().joinToString(",") {
            "\n    {\"datum\": ${str(it.datum.toString())}, \"zeit\": ${str(it.zeit.format(ZEIT))}, \"bereich\": ${str(it.bereich)}, " +
                "\"stelle\": ${it.stelle + 1}, \"reaktion\": ${it.reaktion?.let { r -> str(r) } ?: "null"}, \"notiz\": ${str(it.notiz)}}"
        })
        sb.append(if (b.eintraege.isEmpty()) "],\n" else "\n  ],\n")
        sb.append("  \"meiden\": [")
        sb.append(b.meiden.joinToString(",") {
            "\n    {\"bereich\": ${str(it.bereich)}, \"stelle\": ${it.stelle + 1}, \"seit\": ${str(it.seit.toString())}}"
        })
        sb.append(if (b.meiden.isEmpty()) "],\n" else "\n  ],\n")
        sb.append("  \"packungen\": [")
        sb.append(b.packungen.sortedBy { it.start }.joinToString(",") {
            "\n    {\"start\": ${str(it.start.toString())}, \"inhalt\": ${it.inhalt}}"
        })
        sb.append(if (b.packungen.isEmpty()) "],\n" else "\n  ],\n")
        sb.append("  \"verworfen\": [")
        sb.append(b.verworfen.sortedBy { it.datum }.joinToString(",") {
            "\n    {\"datum\": ${str(it.datum.toString())}, \"grund\": ${str(it.grund)}}"
        })
        sb.append(if (b.verworfen.isEmpty()) "],\n" else "\n  ],\n")
        sb.append("  \"einstellungen\": {")
        sb.append("\"uhrzeit\": ${str(e.uhrzeit.format(ZEIT))}, \"vorab\": ${e.vorab}, ")
        sb.append("\"erfassungReaktion\": ${e.erfassungReaktion}, \"erfassungNotiz\": ${e.erfassungNotiz}, ")
        sb.append("\"warnTage\": ${e.warnTage}, \"ausgeschlossen\": [${e.ausgeschlossen.sorted().joinToString(", ") { str(it) }}], ")
        sb.append("\"anker\": ${e.anker?.let { str(it.toString()) } ?: "null"}, ")
        sb.append("\"nameInBenachrichtigung\": ${e.nameInBenachrichtigung}, ")
        sb.append("\"medikament\": ${str(e.medikament)}, \"rhythmusTage\": ${e.rhythmusTage}, \"vorschlagAn\": ${e.vorschlagAn}, ")
        sb.append("\"reihenfolge\": [${e.reihenfolge.joinToString(", ") { str(it) }}], ")
        sb.append("\"packungsgroessen\": [${e.packungsgroessen.joinToString(", ")}]}\n")
        sb.append("}\n")
        return sb.toString()
    }

    /** JSON-String mit Escaping. */
    fun str(s: String): String {
        val sb = StringBuilder("\"")
        for (c in s) {
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                c < ' ' -> sb.append(String.format("\\u%04x", c.code))
                else -> sb.append(c)
            }
        }
        return sb.append('"').toString()
    }

    fun dateiname(endung: String, heute: LocalDate) = "${Marke.DATEI}-$heute.$endung"
}
