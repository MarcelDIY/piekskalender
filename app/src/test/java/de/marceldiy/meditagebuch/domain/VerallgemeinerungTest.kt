package de.marceldiy.meditagebuch.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

/** 0.2.0: Rhythmus alle N Tage, Medikament frei, Packungsgrößen frei, Plan-Reihenfolge, Übernahme aus 0.1.x. */
class VerallgemeinerungTest {
    private val heute = LocalDate.of(2026, 12, 21)
    private val zone = ZoneId.of("Europe/Berlin")
    private fun e(d: LocalDate, bereich: String = "ba-l", stelle: Int = 1, id: Long = d.toEpochDay()) =
        Eintrag(id, d, LocalTime.of(20, 5), bereich, stelle)
    private fun alleNTage(n: Int, bis: LocalDate, anzahl: Int) = (0 until anzahl).map { e(bis.minusDays((n * it).toLong())) }

    // ---------- Rhythmus N ----------
    @Test fun rhythmus_faelligUndStatus_fuerN1_2_3_7() {
        val l = listOf(e(heute.minusDays(1)))
        assertEquals(heute, Rhythmus.faellig(l, null, 1))
        assertEquals(heute.plusDays(1), Rhythmus.faellig(l, null, 2))
        assertEquals(heute.plusDays(2), Rhythmus.faellig(l, null, 3))
        assertEquals(heute.plusDays(6), Rhythmus.faellig(l, null, 7))
        assertEquals(TagesStatus.HeuteFaellig, Rhythmus.status(l, null, heute, 1))
        assertEquals(TagesStatus.Naechster(heute.plusDays(6)), Rhythmus.status(l, null, heute, 7))
        // Standard bleibt 2 (Verhalten wie 0.1.x)
        assertEquals(Rhythmus.faellig(l, null, 2), Rhythmus.faellig(l, null))
    }

    @Test fun rhythmus_ueberfaelligBeiN3() {
        val l = listOf(e(heute.minusDays(5)))
        val st = Rhythmus.status(l, null, heute, 3) as TagesStatus.Ueberfaellig
        assertEquals(2, st.tageSeitFaellig)
        assertEquals(5L, st.tageSeitEintrag)
        assertEquals(heute, Rhythmus.naechsterTag(l, null, heute, 3))
    }

    @Test fun rhythmus_geplanteTage_fuerN1_3_7() {
        val l = listOf(e(LocalDate.of(2026, 12, 1)))
        val dez = YearMonth.of(2026, 12)
        val start = LocalDate.of(2026, 12, 1)
        assertEquals(31 - 21 + 1, Rhythmus.geplanteTage(dez, l, null, heute, 1).size)  // täglich ab heute (überfällig)
        assertEquals((0..3).map { heute.plusDays(3L * it) }.filter { YearMonth.from(it) == dez }.toSet(), Rhythmus.geplanteTage(dez, l, null, heute, 3))
        val wochen = Rhythmus.geplanteTage(dez, listOf(e(LocalDate.of(2026, 12, 20))), null, heute, 7)
        assertEquals(setOf(LocalDate.of(2026, 12, 27)), wochen)
        assertTrue(Rhythmus.geplanteTage(YearMonth.of(2026, 11), l, null, start, 7).isEmpty())
    }

    @Test fun rhythmus_alarmeNutzenEinstellung() {
        val l = listOf(e(heute))
        val jetzt = ZonedDateTime.of(heute, LocalTime.of(21, 0), zone)
        val a7 = Rhythmus.naechsteAlarme(jetzt, l, Einstellungen(rhythmusTage = 7))
        assertEquals(ZonedDateTime.of(heute.plusDays(7), LocalTime.of(20, 0), zone), a7.last().zeitpunkt)
        val a1 = Rhythmus.naechsteAlarme(jetzt, l, Einstellungen(rhythmusTage = 1, vorab = false))
        assertEquals(listOf(ZonedDateTime.of(heute.plusDays(1), LocalTime.of(20, 0), zone)), a1.map { it.zeitpunkt })
    }

    @Test fun rhythmus_text() {
        assertEquals("Jeden Tag", Rhythmus.text(1))
        assertEquals("Jeden 2. Tag", Rhythmus.text(2))
        assertEquals("Alle 3 Tage", Rhythmus.text(3))
        assertEquals("Alle 14 Tage", Rhythmus.text(14))
    }

    // ---------- Serie, Soll, Bilanz ----------
    @Test fun serie_mitN() {
        assertEquals(10, Statistik.serie(alleNTage(1, heute, 10), 1))
        assertEquals(1, Statistik.serie(alleNTage(2, heute, 10), 1))   // bei N = 1 ist jeder 2. Tag eine Lücke
        assertEquals(5, Statistik.serie(alleNTage(3, heute, 5), 3))
        assertEquals(4, Statistik.serie(alleNTage(7, heute, 4), 7))
        assertEquals(1, Statistik.serie(alleNTage(8, heute, 4), 7))
    }

    @Test fun sollTage_mitN() {
        val von = LocalDate.of(2026, 12, 1)
        // N = 1: Einträge 1. und 5. → 2., 3., 4. fehlen
        assertEquals(5, Statistik.sollTage(listOf(e(von), e(von.plusDays(4))), von, von.plusDays(4), 1))
        // N = 3: 1. und 10. → 4. und 7. fehlen; danach 13. bis 14.12. noch nicht
        assertEquals(4, Statistik.sollTage(listOf(e(von), e(von.plusDays(9))), von, von.plusDays(11), 3))
        // N = 7: 4 Wochen lückenlos
        assertEquals(4, Statistik.sollTage(alleNTage(7, heute, 4), heute.minusDays(21), heute, 7))
        // N = 7: verspätet (9 Tage) ist keine Lücke
        assertEquals(2, Statistik.sollTage(listOf(e(von), e(von.plusDays(9))), von, von.plusDays(10), 7))
    }

    @Test fun bilanz30_mitN7() {
        val l = alleNTage(7, heute.minusDays(1), 5)   // 20.12., 13.12., 6.12., 29.11., 22.11.
        assertEquals(Bilanz(5, 5), Statistik.bilanz30(l, heute, 7))
    }

    @Test fun kennzahlen_mitN7() {
        val l = listOf(e(LocalDate.of(2026, 12, 1)), e(LocalDate.of(2026, 12, 15)))
        val k = Bericht.kennzahlen(l, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 20), 7)
        assertEquals(2, k.anzahl)
        assertEquals(3, k.soll)      // 8.12. fehlt
        assertEquals(1, k.luecken)
        assertEquals(1, k.serie)
    }

    // ---------- Vorrat ----------
    @Test fun vorrat_reichweiteMitN() {
        val p = listOf(Packung(1, heute, 4))
        assertEquals(heute.plusDays(3), Vorrat.berechne(p, emptyList(), emptyList(), heute, heute, 10, 1)!!.bis)
        assertEquals(heute.plusDays(6), Vorrat.berechne(p, emptyList(), emptyList(), heute, heute, 10, 2)!!.bis)
        assertEquals(heute.plusDays(21), Vorrat.berechne(p, emptyList(), emptyList(), heute, heute, 10, 7)!!.bis)
        assertFalse(Vorrat.berechne(p, emptyList(), emptyList(), heute, heute, 10, 7)!!.knapp)
        assertTrue(Vorrat.berechne(p, emptyList(), emptyList(), heute, heute, 10, 3)!!.knapp)
    }

    @Test fun packungsgroessen_ausText() {
        assertEquals(emptyList<Int>(), Vorrat.groessenAusText(""))
        assertEquals(emptyList<Int>(), Vorrat.groessenAusText("  ,  "))
        assertEquals(listOf(14), Vorrat.groessenAusText("14"))
        assertEquals(listOf(14, 42, 28), Vorrat.groessenAusText("14, 42; 28"))
        assertEquals(listOf(14, 42), Vorrat.groessenAusText("14 14 42"))
        assertNull(Vorrat.groessenAusText("1, 2, 3, 4"))
        assertNull(Vorrat.groessenAusText("0"))
        assertNull(Vorrat.groessenAusText("201"))
        assertNull(Vorrat.groessenAusText("zehn"))
    }

    // ---------- Doppel-Check ohne Wertung ----------
    @Test fun zuDichtHinweis_mitN() {
        val l = listOf(e(heute.minusDays(1), id = 1))
        assertNull(Nachtragen.zuDichtHinweis(l, heute, tage = 1))                       // täglich: gestern ist normal
        assertEquals("Für diesen Tag gibt es schon einen Eintrag.", Nachtragen.zuDichtHinweis(l, heute.minusDays(1), tage = 1))
        val l2 = listOf(e(heute.minusDays(2), id = 1))
        assertEquals("Der letzte Eintrag ist erst 2 Tage her.", Nachtragen.zuDichtHinweis(l2, heute, tage = 3))
        assertNull(Nachtragen.zuDichtHinweis(l2, heute.plusDays(1), tage = 3))
        assertEquals("Der nächste Eintrag folgt schon 2 Tage später.", Nachtragen.zuDichtHinweis(l2, heute.minusDays(4), tage = 7))
    }

    // ---------- Medikamentenname ----------
    @Test fun erinnerungTitel_nameLeerOderGesetzt() {
        assertEquals("Injektion fällig", Texte.erinnerungTitel(Einstellungen()))
        assertEquals("Injektion fällig", Texte.erinnerungTitel(Einstellungen(nameInBenachrichtigung = true)))
        assertEquals("Injektion fällig", Texte.erinnerungTitel(Einstellungen(nameInBenachrichtigung = true, medikament = "   ")))
        assertEquals("Injektion fällig", Texte.erinnerungTitel(Einstellungen(nameInBenachrichtigung = false, medikament = "Mein Medikament")))
        assertEquals("Injektion fällig: Mein Medikament", Texte.erinnerungTitel(Einstellungen(nameInBenachrichtigung = true, medikament = " Mein Medikament ")))
    }

    // ---------- Übernahme aus 0.1.2 (Update ohne Datenverlust) ----------
    private val bestand012: Map<String, Any?> = mapOf(
        "uhrzeit" to "19:30", "vorab" to false, "erfassung_reaktion" to true, "erfassung_notiz" to true, "warn_tage" to 14,
        "ausgeschlossen" to setOf("gs-l"), "anker" to "2026-11-02", "einrichtung_fertig" to true,
        "name_in_benachrichtigung" to true, "webdav_url" to "https://nas.example/dav", "webdav_benutzer" to "nutzer",
        "webdav_passwort_geheim" to "abc", "auto_sicherung" to false, "sync_zeit" to "2026-12-20T20:01:02",
        "sync_ok" to true, "sync_text" to "Gesichert",
    )

    @Test fun update_von012_behaeltAllesUndSetztBisherigesVerhalten() {
        val e = Speicher.einstellungen(bestand012)
        // alte Werte unverändert
        assertEquals(LocalTime.of(19, 30), e.uhrzeit)
        assertFalse(e.vorab)
        assertTrue(e.erfassungReaktion)
        assertTrue(e.erfassungNotiz)
        assertEquals(14, e.warnTage)
        assertEquals(setOf("gs-l"), e.ausgeschlossen)
        assertEquals(LocalDate.of(2026, 11, 2), e.anker)
        assertTrue(e.einrichtungFertig)
        assertTrue(e.nameInBenachrichtigung)
        assertEquals("https://nas.example/dav", e.webdavUrl)
        assertEquals("nutzer", e.webdavBenutzer)
        assertEquals("abc", e.webdavPasswortGeheim)
        assertFalse(e.autoSicherung)
        assertEquals(LocalDateTime.of(2026, 12, 20, 20, 1, 2), e.syncZeit)
        assertEquals(true, e.syncOk)
        assertEquals("Gesichert", e.syncText)
        // neue Werte = bisheriges Verhalten
        assertEquals(2, e.rhythmusTage)
        assertTrue(e.vorschlagAn)
        assertEquals(Bereiche.IDS, e.reihenfolge)
        assertEquals(listOf(14, 42), e.packungsgroessen)
        // 0.1.x hatte nur einen Schalter, keinen Namen: nichts zu übernehmen, Erinnerung bleibt neutral, bis ein Name eingetragen ist
        assertEquals("", e.medikament)
        assertEquals("Injektion fällig", Texte.erinnerungTitel(e))
    }

    @Test fun update_von012_vorschlagUndRotationUnveraendert() {
        val e = Speicher.einstellungen(bestand012)
        val l = listOf(Eintrag(1, heute.minusDays(2), LocalTime.of(20, 0), "oa-r", 2), Eintrag(2, heute, LocalTime.of(20, 0), "oa-l", 5))
        assertEquals(Rotation.vorschlag(l, emptySet(), e.ausgeschlossen), Rotation.vorschlag(l, emptySet(), e.ausgeschlossen, e.reihenfolge))
        assertEquals(Rhythmus.faellig(l, e.anker), Rhythmus.faellig(l, e.anker, e.rhythmusTage))
    }

    @Test fun neueInstallation_ohneSchluessel_keinePackungsVorgabe() {
        val e = Speicher.einstellungen(emptyMap())
        assertEquals(emptyList<Int>(), e.packungsgroessen)
        assertFalse(e.einrichtungFertig)
        assertEquals(2, e.rhythmusTage)
        assertTrue(e.vorschlagAn)
        assertEquals("", e.medikament)
        assertEquals(LocalTime.of(20, 0), e.uhrzeit)
    }

    @Test fun gespeicherteNeueWerte_werdenGelesen() {
        val e = Speicher.einstellungen(bestand012 + mapOf(
            "medikament" to "  Mein Medikament ", "rhythmus_tage" to 7, "vorschlag_an" to false,
            "reihenfolge" to "ba-r,ba-l,oa-r", "packungsgroessen" to "",
        ))
        assertEquals("Mein Medikament", e.medikament)
        assertEquals(7, e.rhythmusTage)
        assertFalse(e.vorschlagAn)
        assertEquals(listOf("ba-r", "ba-l", "oa-r", "oa-l", "os-r", "os-l", "gs-r", "gs-l"), e.reihenfolge)
        assertEquals(emptyList<Int>(), e.packungsgroessen)   // ausdrücklich leer bleibt leer
    }

    @Test fun kaputteWerte_fallenAufStandardZurueck() {
        val e = Speicher.einstellungen(mapOf("rhythmus_tage" to 99, "uhrzeit" to "kaputt", "anker" to "nie", "packungsgroessen" to "x", "reihenfolge" to "zz,oa-l,oa-l"))
        assertEquals(14, e.rhythmusTage)
        assertEquals(LocalTime.of(20, 0), e.uhrzeit)
        assertNull(e.anker)
        assertEquals(emptyList<Int>(), e.packungsgroessen)
        assertEquals("oa-l", e.reihenfolge.first())
        assertEquals(8, e.reihenfolge.size)
        assertEquals(1, Speicher.einstellungen(mapOf("rhythmus_tage" to 0)).rhythmusTage)
    }

    // ---------- Plan-Reihenfolge ----------
    @Test fun reihenfolge_lesenUndVerschieben() {
        assertEquals(Bereiche.IDS, Bereiche.reihenfolge(null))
        assertEquals(Bereiche.IDS, Bereiche.reihenfolge(""))
        val r = Bereiche.verschieben(Bereiche.IDS, "ba-r", -1)
        assertEquals(listOf("oa-r", "ba-r", "oa-l"), r.take(3))
        assertEquals(r, Bereiche.verschieben(r, "oa-r", -1))          // oben bleibt oben
        assertEquals(Bereiche.IDS, Bereiche.verschieben(Bereiche.IDS, "xx", 1))
        assertEquals("gs-l", Bereiche.verschieben(Bereiche.IDS, "gs-l", 1).last())
        assertEquals(Bereiche.IDS, Bereiche.reihenfolge(Speicher.reihenfolgeText(Bereiche.IDS)))
    }

    @Test fun rotation_folgtEigenerReihenfolge() {
        val eigene = listOf("ba-r", "ba-l", "os-r", "os-l", "oa-r", "oa-l", "gs-r", "gs-l")
        assertEquals(Vorschlag("ba-r", 0), Rotation.vorschlag(emptyList(), emptySet(), emptySet(), eigene))
        val l = listOf(e(heute, "ba-l", 3))
        assertEquals("os-r", Rotation.naechsterBereich(l, emptySet(), emptySet(), eigene))
        assertEquals(Vorschlag("os-r", 0), Rotation.vorschlag(l, emptySet(), setOf(), eigene))
        // ausgeschlossen wird übersprungen, auch in eigener Reihenfolge
        assertEquals("os-l", Rotation.naechsterBereich(l, emptySet(), setOf("os-r"), eigene))
        // Standard-Reihenfolge wie bisher
        assertEquals("os-r", Rotation.naechsterBereich(l, emptySet(), emptySet()))
    }

    // ---------- Eintragen-Blatt: Vorauswahl ----------
    @Test fun startAuswahl_ohnePlan_keineVorauswahl() {
        val l = listOf(e(heute.minusDays(2), "oa-r", 0))
        assertNull(Rotation.startAuswahl(null, false, l, emptySet(), emptySet()))
        assertNull(Rotation.startAuswahl(null, false, emptyList(), emptySet(), emptySet()))
        // Vorgabe aus der Körperkarte gilt auch ohne Plan
        assertEquals(StelleId("gs-r", 4), Rotation.startAuswahl(StelleId("gs-r", 4), false, l, emptySet(), emptySet()))
    }

    @Test fun startAuswahl_mitPlan_wieBisher() {
        val l = listOf(e(heute.minusDays(2), "oa-r", 0))
        assertEquals(StelleId("oa-l", 0), Rotation.startAuswahl(null, true, l, emptySet(), emptySet()))
        // keine Stelle frei: erster aktiver Bereich der Reihenfolge
        val alle = Bereiche.IDS.flatMap { b -> (0..5).map { StelleId(b, it) } }.toSet()
        assertEquals(StelleId("oa-l", 0), Rotation.startAuswahl(null, true, l, alle, setOf("oa-r")))
    }

    // ---------- Name zentral ----------
    @Test fun marke_nameUndDateiname() {
        assertEquals("Piekskalender", Marke.NAME)
        assertEquals("piekskalender", Marke.DATEI)
        assertEquals("piekskalender-2026-12-21.csv", Export.dateiname("csv", heute))
        assertEquals("mein-tagebuch-oe", Marke.dateiname("Mein Tagebuch Ö"))
        assertEquals("tagebuch", Marke.dateiname("!!!"))
    }

    @Test fun json_enthaeltNeueEinstellungen() {
        val einst = Einstellungen(medikament = "Mein Medikament", rhythmusTage = 3, vorschlagAn = false, packungsgroessen = listOf(10, 30))
        val j = Export.json(Bestand(emptyList(), emptyList(), emptyList(), emptyList(), einst), LocalDateTime.of(2026, 12, 21, 20, 0))
        assertTrue(j.contains("\"app\": \"piekskalender\""))
        assertTrue(j.contains("\"medikament\": \"Mein Medikament\""))
        assertTrue(j.contains("\"rhythmusTage\": 3"))
        assertTrue(j.contains("\"vorschlagAn\": false"))
        assertTrue(j.contains("\"reihenfolge\": [\"oa-r\", \"oa-l\""))
        assertTrue(j.contains("\"packungsgroessen\": [10, 30]"))
        assertEquals(j.count { it == '{' }, j.count { it == '}' })
        assertEquals(j.count { it == '[' }, j.count { it == ']' })
    }
}
