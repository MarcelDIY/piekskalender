package de.marceldiy.meditagebuch.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.LocalTime
import javax.net.ssl.SSLHandshakeException

class Stufe2Test {
    private val heute = LocalDate.of(2026, 12, 21)
    private fun e(d: LocalDate, reaktion: String? = null, notiz: String = "") = Eintrag(d.toEpochDay(), d, LocalTime.of(20, 5), "ba-l", 1, reaktion, notiz)

    // ---------- WebDAV ----------
    @Test fun webdav_adressePruefen() {
        assertEquals("Keine WebDAV-Adresse eingetragen", WebDav.pruefeAdresse("  "))
        assertEquals("Adresse muss mit https:// beginnen (http:// nur im Heimnetz)", WebDav.pruefeAdresse("nas.fritz.box/dav"))
        assertEquals("Adresse ohne Servername", WebDav.pruefeAdresse("https:///dav"))
        assertNull(WebDav.pruefeAdresse("https://nas.local:5006/medi"))
        assertNull(WebDav.pruefeAdresse("http://192.0.2.10:5005/tagebuch"))
        assertTrue(WebDav.istUnverschluesselt("HTTP://192.0.2.10"))
        assertFalse(WebDav.istUnverschluesselt("https://nas"))
    }

    @Test fun webdav_dateiUrl() {
        assertEquals("https://nas/medi/piekskalender.json", WebDav.dateiUrl("https://nas/medi", WebDav.DATEI_JSON))
        assertEquals("https://nas/medi/piekskalender.csv", WebDav.dateiUrl(" https://nas/medi// ", WebDav.DATEI_CSV))
    }

    @Test fun webdav_fehlerImKlartext() {
        assertTrue(WebDav.statusText(401).contains("Benutzer oder Passwort"))
        assertTrue(WebDav.statusText(503).contains("Server"))
        assertTrue(WebDav.fehlerText(SSLHandshakeException("x")).contains("Zertifikat"))
        assertTrue(WebDav.fehlerText(UnknownHostException("nas")).contains("lokale Netz"))
        assertTrue(WebDav.fehlerText(ConnectException("refused")).contains("Nicht erreichbar"))
    }

    // ---------- PDF-Bericht ----------
    @Test fun bericht_zeitraum() {
        val l = listOf(e(LocalDate.of(2026, 1, 3)), e(heute))
        assertEquals(LocalDate.of(2026, 9, 22), Bericht.von(Zeitraum.DREI, heute, l))
        assertEquals(LocalDate.of(2026, 6, 22), Bericht.von(Zeitraum.SECHS, heute, l))
        assertEquals(LocalDate.of(2026, 1, 3), Bericht.von(Zeitraum.ALLES, heute, l))
        // Kurzer Verlauf: nicht vor dem ersten Eintrag
        assertEquals(heute.minusDays(4), Bericht.von(Zeitraum.DREI, heute, listOf(e(heute.minusDays(4)))))
        assertEquals(heute, Bericht.von(Zeitraum.ALLES, heute, emptyList()))
    }

    @Test fun bericht_kennzahlen_mitAuslassung() {
        // alle 2 Tage, aber 15.12. fehlt; 19.12. letzter → 21.12. heute offen
        val l = listOf(11, 13, 17, 19).map { e(LocalDate.of(2026, 12, it)) }
        val k = Bericht.kennzahlen(l, LocalDate.of(2026, 12, 11), heute.minusDays(1))
        assertEquals(4, k.anzahl)
        assertEquals(5, k.soll)
        assertEquals(1, k.luecken)
        assertEquals(2, k.serie)
    }

    @Test fun sollTage_verspaetetIstKeineAuslassung_undUeberfaellig() {
        // 3 Tage Abstand = verspätet, keine Auslassung
        val l = listOf(e(LocalDate.of(2026, 12, 10)), e(LocalDate.of(2026, 12, 13)))
        assertEquals(2, Statistik.sollTage(l, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 14)))
        // danach überfällig: 15., 17., 19. fehlen bis 20.12.
        assertEquals(5, Statistik.sollTage(l, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 20)))
    }

    @Test fun bericht_zeilen_undSpalten() {
        val l = listOf(e(LocalDate.of(2026, 12, 19), "Rötung", "klein"), e(LocalDate.of(2026, 12, 17)))
        assertEquals(listOf("Datum", "Zeit", "Bereich", "Stelle"), Bericht.kopf(false, false))
        val z = Bericht.zeilen(l, LocalDate.of(2026, 12, 1), heute, mitReaktion = true, mitNotiz = true)
        assertEquals(listOf("17.12.2026", "20:05", "Bauch links", "2", "–", ""), z[0])
        assertEquals(listOf("19.12.2026", "20:05", "Bauch links", "2", "Rötung", "klein"), z[1])
        assertEquals(4, Bericht.zeilen(l, LocalDate.of(2026, 12, 18), heute, false, false)[0].size)
        assertEquals(1, Bericht.zeilen(l, LocalDate.of(2026, 12, 18), heute, false, false).size)
    }

    @Test fun bericht_seiten() {
        assertEquals(listOf(IntRange.EMPTY), Bericht.seiten(0, 20, 30))
        assertEquals(listOf(0 until 20), Bericht.seiten(20, 20, 30))
        assertEquals(listOf(0 until 20, 20 until 50, 50 until 51), Bericht.seiten(51, 20, 30))
    }

    @Test fun json_enthaeltKeineZugangsdaten() {
        val einst = Einstellungen(webdavUrl = "https://nas/geheim-ordner", webdavBenutzer = "nutzer1", webdavPasswortGeheim = "GEHEIM123")
        val j = Export.json(Bestand(emptyList(), emptyList(), emptyList(), emptyList(), einst), java.time.LocalDateTime.of(2026, 12, 21, 20, 0))
        assertFalse(j.contains("GEHEIM123"))
        assertFalse(j.contains("nutzer1"))
        assertFalse(j.contains("geheim-ordner"))
    }
}
