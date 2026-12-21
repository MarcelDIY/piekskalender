package de.marceldiy.meditagebuch.domain

import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import javax.net.ssl.SSLException

/** WebDAV-Hilfen ohne Android-Abhängigkeit. */
object WebDav {
    val DATEI_JSON = "${Marke.DATEI}.json"
    val DATEI_CSV = "${Marke.DATEI}.csv"

    /** Prüft die Adresse; null = gültig, sonst Klartext-Fehler. */
    fun pruefeAdresse(url: String): String? {
        val u = url.trim()
        if (u.isEmpty()) return "Keine WebDAV-Adresse eingetragen"
        if (!u.startsWith("https://", true) && !u.startsWith("http://", true)) return "Adresse muss mit https:// beginnen (http:// nur im Heimnetz)"
        if (u.substringAfter("://").substringBefore('/').isBlank()) return "Adresse ohne Servername"
        return null
    }

    fun istUnverschluesselt(url: String) = url.trim().startsWith("http://", true)

    /** Ordner-Adresse mit genau einem abschließenden Schrägstrich. */
    fun ordner(url: String) = url.trim().trimEnd('/') + "/"

    fun dateiUrl(url: String, datei: String) = ordner(url) + datei

    /** HTTP-Status als Klartext. */
    fun statusText(code: Int): String = when (code) {
        401 -> "Anmeldung abgelehnt (401). Benutzer oder Passwort prüfen"
        403 -> "Kein Schreibrecht im Ordner (403)"
        404, 409 -> "Ordner nicht gefunden ($code)"
        405 -> "Adresse ist kein WebDAV-Ordner (405)"
        507 -> "Speicher auf dem Ziel voll (507)"
        in 500..599 -> "Fehler auf dem Server ($code)"
        else -> "Unerwartete Antwort ($code)"
    }

    /** Netzwerkfehler als Klartext. */
    fun fehlerText(e: Throwable): String = when (e) {
        is SSLException -> "Zertifikat nicht vertrauenswürdig oder HTTPS-Fehler"
        is UnknownHostException -> "Server nicht gefunden. Im WLAN? Zugriff aufs lokale Netz erlaubt?"
        is ConnectException, is NoRouteToHostException -> "Nicht erreichbar. Im WLAN? Zugriff aufs lokale Netz erlaubt?"
        is SocketTimeoutException -> "Zeitüberschreitung: Server antwortet nicht"
        is SecurityException -> "Zugriff aufs lokale Netz nicht erlaubt (Berechtigung „Geräte in der Nähe“)"
        is IOException -> "Verbindungsfehler: ${e.message ?: e.javaClass.simpleName}"
        else -> "Fehler: ${e.message ?: e.javaClass.simpleName}"
    }
}

enum class Zeitraum(val label: String, val monate: Long?) { DREI("3 Monate", 3), SECHS("6 Monate", 6), ALLES("Alles", null) }

data class Kennzahlen(val anzahl: Int, val soll: Int, val luecken: Int, val serie: Int)

/** Inhalt des PDF-Berichts für die Praxis (Darstellung macht die App). */
object Bericht {
    fun von(z: Zeitraum, heute: LocalDate, eintraege: List<Eintrag>): LocalDate {
        val erster = eintraege.minOfOrNull { it.datum } ?: heute
        return z.monate?.let { maxOf(heute.minusMonths(it).plusDays(1), minOf(erster, heute)) } ?: minOf(erster, heute)
    }

    fun kennzahlen(eintraege: List<Eintrag>, von: LocalDate, bis: LocalDate, tage: Int = Rhythmus.STANDARD_TAGE): Kennzahlen {
        val drin = eintraege.filter { !it.datum.isBefore(von) && !it.datum.isAfter(bis) }
        val soll = Statistik.sollTage(eintraege, von, bis, tage)
        return Kennzahlen(drin.size, soll, maxOf(0, soll - drin.size), Statistik.serie(eintraege.filter { !it.datum.isAfter(bis) }, tage))
    }

    fun kopf(mitReaktion: Boolean, mitNotiz: Boolean): List<String> =
        listOf("Datum", "Zeit", "Bereich", "Stelle") + (if (mitReaktion) listOf("Reaktion") else emptyList()) + (if (mitNotiz) listOf("Notiz") else emptyList())

    /** Tabellenzeilen, chronologisch. */
    fun zeilen(eintraege: List<Eintrag>, von: LocalDate, bis: LocalDate, mitReaktion: Boolean, mitNotiz: Boolean): List<List<String>> =
        eintraege.filter { !it.datum.isBefore(von) && !it.datum.isAfter(bis) }.chronologisch().map { e ->
            listOf(
                "%02d.%02d.%d".format(e.datum.dayOfMonth, e.datum.monthValue, e.datum.year),
                "%02d:%02d".format(e.zeit.hour, e.zeit.minute),
                Bereiche.von(e.bereich).name,
                "${e.stelle + 1}",
            ) + (if (mitReaktion) listOf(e.reaktion ?: "–") else emptyList()) + (if (mitNotiz) listOf(e.notiz) else emptyList())
        }

    /** Seitenaufteilung: erste Seite hat weniger Platz (Kopf + Kennzahlen). */
    fun seiten(anzahlZeilen: Int, ersteSeite: Int, folgeSeite: Int): List<IntRange> {
        if (anzahlZeilen == 0) return listOf(IntRange.EMPTY)
        val s = mutableListOf<IntRange>()
        var i = 0
        var platz = ersteSeite
        while (i < anzahlZeilen) {
            val ende = minOf(anzahlZeilen, i + platz)
            s.add(i until ende)
            i = ende
            platz = folgeSeite
        }
        return s
    }
}
