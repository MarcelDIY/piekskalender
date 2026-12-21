package de.marceldiy.meditagebuch.domain

import de.marceldiy.meditagebuch.data.Datenstand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

/** Ergänzende Prüftests (0.2.0): Rhythmus N = 1/3/7 durchgängig, Plan aus, Übernahme aus 0.1.x, Randfälle. */
class ErgaenzungsTest {
    private val heute = LocalDate.of(2026, 12, 21)
    private val zone = ZoneId.of("Europe/Berlin")
    private var nextId = 1L
    private fun e(d: LocalDate, bereich: String = "ba-l", stelle: Int = 1) = Eintrag(nextId++, d, LocalTime.of(20, 5), bereich, stelle)
    private fun reihe(n: Int, bis: LocalDate, anzahl: Int) = (0 until anzahl).map { e(bis.minusDays((n * it).toLong())) }

    // ---------- bilanz30 / Kennzahlen für N = 1, 3, 7 ----------
    @Test fun bilanz30_n1_lueckenlos_und_mitLuecke() {
        val l = reihe(1, heute, 30)
        assertEquals(Bilanz(30, 30), Statistik.bilanz30(l, heute, 1))
        val mitLuecke = l.filter { it.datum != heute.minusDays(10) }
        assertEquals(Bilanz(29, 30), Statistik.bilanz30(mitLuecke, heute, 1))
    }

    @Test fun bilanz30_n3_regelmaessig() {
        val l = reihe(3, heute, 10)          // heute, -3, ..., -27
        assertEquals(Bilanz(10, 10), Statistik.bilanz30(l, heute, 3))
        // heute noch nicht eingetragen: letzter Eintrag gestern -> nächster Termin heute, zählt noch nicht als Lücke
        val l2 = reihe(3, heute.minusDays(1), 9)
        assertEquals(9, Statistik.bilanz30(l2, heute, 3).ist)
        assertTrue(Statistik.bilanz30(l2, heute, 3).soll >= 9)
    }

    @Test fun kennzahlen_n1_n3() {
        val von = LocalDate.of(2026, 12, 1)
        val bis = LocalDate.of(2026, 12, 10)
        val k1 = Bericht.kennzahlen(listOf(e(von), e(von.plusDays(1)), e(von.plusDays(4))), von, bis, 1)
        assertEquals(3, k1.anzahl)
        assertEquals(10, k1.soll)            // jeder Tag 1.-10.
        assertEquals(7, k1.luecken)
        val k3 = Bericht.kennzahlen(listOf(e(von), e(von.plusDays(3)), e(von.plusDays(6)), e(von.plusDays(9))), von, bis, 3)
        assertEquals(4, k3.soll)
        assertEquals(0, k3.luecken)
        assertEquals(4, k3.serie)
    }

    @Test fun kennzahlen_leer_negativ() {
        val k = Bericht.kennzahlen(emptyList(), heute.minusDays(30), heute, 7)
        assertEquals(0, k.anzahl); assertEquals(0, k.soll); assertEquals(0, k.luecken); assertEquals(0, k.serie)
        assertEquals(0, Statistik.sollTage(listOf(e(heute)), heute, heute.minusDays(1), 3))
    }

    // ---------- Alarme ----------
    @Test fun alarme_n3_ueberfaellig_kommtTaeglichWieder() {
        val l = listOf(e(heute.minusDays(5)))       // fällig war vorgestern
        val jetzt = ZonedDateTime.of(heute, LocalTime.of(21, 0), zone)
        val a = Rhythmus.naechsteAlarme(jetzt, l, Einstellungen(rhythmusTage = 3, vorab = false))
        assertEquals(listOf(ZonedDateTime.of(heute.plusDays(1), LocalTime.of(20, 0), zone)), a.map { it.zeitpunkt })
    }

    @Test fun alarme_n7_ohneEintrag_nutztAnker() {
        val anker = heute.plusDays(4)
        val jetzt = ZonedDateTime.of(heute, LocalTime.of(8, 0), zone)
        val a = Rhythmus.naechsteAlarme(jetzt, emptyList(), Einstellungen(rhythmusTage = 7, anker = anker))
        assertEquals(ZonedDateTime.of(anker, LocalTime.of(20, 0), zone), a.last().zeitpunkt)
        assertEquals(AlarmTyp.VORAB, a.first().typ)
    }

    @Test fun alarme_ohneEintragOhneAnker_keine() {
        val jetzt = ZonedDateTime.of(heute, LocalTime.of(8, 0), zone)
        assertTrue(Rhythmus.naechsteAlarme(jetzt, emptyList(), Einstellungen(rhythmusTage = 7)).isEmpty())
    }

    @Test fun alarme_zeitumstellung_n7() {
        // Letzter Eintrag 21.03.2026, N = 7 -> fällig 28.03.2026 20:00 (Sommerzeit beginnt 29.03.), 4.4. liegt danach
        val l = listOf(e(LocalDate.of(2026, 3, 22)))
        val jetzt = ZonedDateTime.of(LocalDate.of(2026, 3, 23), LocalTime.of(9, 0), zone)
        val a = Rhythmus.naechsteAlarme(jetzt, l, Einstellungen(rhythmusTage = 7, vorab = false))
        assertEquals(ZonedDateTime.of(LocalDate.of(2026, 3, 29), LocalTime.of(20, 0), zone), a.last().zeitpunkt)
        assertEquals(20, a.last().zeitpunkt.hour)
    }

    // ---------- Kalender ----------
    @Test fun geplanteTage_n14_ueberMonatsgrenze() {
        val l = listOf(e(LocalDate.of(2026, 12, 20)))
        assertEquals(emptySet<LocalDate>(), Rhythmus.geplanteTage(YearMonth.of(2026, 12), l, null, heute, 14))
        assertEquals(setOf(LocalDate.of(2027, 1, 3), LocalDate.of(2027, 1, 17), LocalDate.of(2027, 1, 31)),
            Rhythmus.geplanteTage(YearMonth.of(2027, 1), l, null, heute, 14))
    }

    @Test fun status_n1_heuteSchonEingetragen_naechsterIstMorgen() {
        val l = listOf(e(heute))
        val st = Rhythmus.status(l, null, heute, 1)
        assertEquals(TagesStatus.Erledigt(l[0], heute.plusDays(1)), st)
        assertEquals(heute.plusDays(1), Rhythmus.naechsterTag(l, null, heute, 1))
    }

    // ---------- Vorrat ----------
    @Test fun vorrat_n7_mitVerbrauchUndVerworfen() {
        val p = listOf(Packung(1, heute.minusDays(30), 10))
        val eintraege = reihe(7, heute.minusDays(7), 3)         // 3 Einträge
        val verw = listOf(Verworfen(1, heute.minusDays(2), "Sonstiges"))
        val s = Vorrat.berechne(p, eintraege, verw, heute, heute, 14, 7)!!
        assertEquals(6, s.rest)
        assertEquals(heute.plusDays(35), s.bis)                  // heute + (6-1)*7
        assertEquals(35L, s.tage)
        assertFalse(s.knapp)
    }

    @Test fun vorrat_leer_aufgebraucht() {
        val p = listOf(Packung(1, heute.minusDays(30), 2))
        val s = Vorrat.berechne(p, reihe(3, heute, 2), emptyList(), heute, heute, 10, 3)!!
        assertEquals(0, s.rest); assertNull(s.bis); assertEquals(0L, s.tage)
        assertNull(Vorrat.berechne(emptyList(), emptyList(), emptyList(), heute, heute, 10, 3))
    }

    // ---------- Doppel-Check (Abstand < N) ----------
    @Test fun zuDicht_grenzfall_abstandGleichN_keinHinweis() {
        val l = listOf(e(heute.minusDays(3)))
        assertNull(Nachtragen.zuDichtHinweis(l, heute, tage = 3))
        assertEquals("Der letzte Eintrag ist erst 2 Tage her.", Nachtragen.zuDichtHinweis(l, heute.minusDays(1), tage = 3))
        assertEquals("Der letzte Eintrag ist erst 1 Tag her.", Nachtragen.zuDichtHinweis(l, heute.minusDays(2), tage = 3))
    }

    @Test fun zuDicht_n2_wieBisher() {
        val l = listOf(e(heute.minusDays(1)))
        assertEquals("Der letzte Eintrag ist erst 1 Tag her.", Nachtragen.zuDichtHinweis(l, heute))
        assertNull(Nachtragen.zuDichtHinweis(listOf(e(heute.minusDays(2))), heute))
        assertEquals("Der nächste Eintrag folgt schon 1 Tag später.", Nachtragen.zuDichtHinweis(listOf(e(heute.plusDays(1))), heute))
    }

    @Test fun zuDicht_n7_beidseitig_undBearbeiten() {
        val a = e(heute.minusDays(10)); val b = e(heute.minusDays(2))
        // Datum in der Mitte: 4 Tage nach a, 4 Tage vor b -> beide < 7, der Vorgänger meldet sich zuerst
        assertEquals("Der letzte Eintrag ist erst 4 Tage her.", Nachtragen.zuDichtHinweis(listOf(a, b), heute.minusDays(6), tage = 7))
        // Eintrag b wird bearbeitet und auf heute verschoben: nur noch a zählt (10 Tage), kein Hinweis
        assertNull(Nachtragen.zuDichtHinweis(listOf(a, b), heute, ohneId = b.id, tage = 7))
        assertEquals("Für diesen Tag gibt es schon einen Eintrag.", Nachtragen.zuDichtHinweis(listOf(b), b.datum, tage = 7))
        assertNull(Nachtragen.zuDichtHinweis(emptyList(), heute, tage = 7))
    }

    // ---------- Plan AUS ----------
    @Test fun planAus_datenstandLiefertKeinenVorschlag() {
        val l = listOf(e(heute.minusDays(2), "oa-r", 0))
        assertNull(Datenstand(eintraege = l, einst = Einstellungen(vorschlagAn = false)).vorschlag())
        assertEquals(Vorschlag("oa-l", 0), Datenstand(eintraege = l, einst = Einstellungen(vorschlagAn = true)).vorschlag())
    }

    @Test fun planAus_startAuswahl_immerNull_auchBeiMeidenUndAusschluss() {
        val l = listOf(e(heute.minusDays(2), "oa-r", 0))
        val meiden = setOf(StelleId("oa-l", 0))
        assertNull(Rotation.startAuswahl(null, false, l, meiden, setOf("os-r"), Bereiche.IDS.reversed()))
        assertNull(Rotation.startAuswahl(null, false, emptyList(), emptySet(), emptySet()))
    }

    @Test fun planAn_alleGemieden_nullAberStartAuswahlFaengtAuf() {
        val alle = Bereiche.IDS.flatMap { b -> (0..5).map { StelleId(b, it) } }.toSet()
        assertNull(Rotation.vorschlag(emptyList(), alle, emptySet()))
        assertEquals("oa-r", Rotation.startAuswahl(null, true, emptyList(), alle, emptySet())!!.bereich)
    }

    // ---------- Übernahme aus 0.1.x, Randfälle ----------
    @Test fun update_einrichtungNichtFertig_keinePackungen() {
        val e = Speicher.einstellungen(mapOf("einrichtung_fertig" to false, "uhrzeit" to "20:00"))
        assertEquals(emptyList<Int>(), e.packungsgroessen)
    }

    @Test fun update_fertig_packungenAusdruecklichLeer_bleibtLeer() {
        val e = Speicher.einstellungen(mapOf("einrichtung_fertig" to true, "packungsgroessen" to ""))
        assertEquals(emptyList<Int>(), e.packungsgroessen)
    }

    @Test fun update_fertig_ohnePackungsSchluessel_14und42() {
        val e = Speicher.einstellungen(mapOf("einrichtung_fertig" to true))
        assertEquals(listOf(14, 42), e.packungsgroessen)
        assertEquals(2, e.rhythmusTage); assertTrue(e.vorschlagAn); assertEquals("", e.medikament)
    }

    @Test fun falscheTypen_fallenAufStandard() {
        val e = Speicher.einstellungen(mapOf("rhythmus_tage" to "7", "vorschlag_an" to "nein", "medikament" to 5, "reihenfolge" to 3))
        assertEquals(2, e.rhythmusTage); assertTrue(e.vorschlagAn); assertEquals("", e.medikament); assertEquals(Bereiche.IDS, e.reihenfolge)
    }

    @Test fun reihenfolge_ungueltigeID_inEintraegen_keinAbsturz() {
        val l = listOf(e(heute, "xx-9", 2))
        // Plan mit unbekanntem Bereich im letzten Eintrag: Start bei erstem Bereich der Reihenfolge
        assertEquals("oa-r", Rotation.naechsterBereich(l, emptySet(), emptySet()))
    }

    @Test fun rhythmusText_grenzen() {
        assertEquals("Alle 14 Tage", Rhythmus.text(Rhythmus.MAX_TAGE))
        assertEquals("Jeden Tag", Rhythmus.text(Rhythmus.MIN_TAGE))
    }
}
