package de.marceldiy.meditagebuch.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Negativ- und Randfälle: leerer Vorrat, alles gemieden/ausgeschlossen,
 * Datum in der Zukunft, Zeitumstellung, Export mit Sonderzeichen.
 */
class NegativTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val heute = LocalDate.of(2026, 12, 21)
    private fun e(datum: LocalDate, bereich: String = "oa-r", stelle: Int = 0, id: Long = datum.toEpochDay(), zeit: LocalTime = LocalTime.of(20, 0)) =
        Eintrag(id, datum, zeit, bereich, stelle)
    private fun jetzt(datum: LocalDate, h: Int, min: Int = 0) = ZonedDateTime.of(datum, LocalTime.of(h, min), berlin)
    private val alle6 = fun(b: String) = (0..5).map { StelleId(b, it) }.toSet()

    // ---------- Rotation ----------
    @Test fun rotation_leereHistorie_alleBereicheAusgeschlossen_keinVorschlag() {
        assertNull(Rotation.vorschlag(emptyList(), emptySet(), Bereiche.IDS.toSet()))
        assertNull(Rotation.naechsterBereich(emptyList(), emptySet(), Bereiche.IDS.toSet()))
    }

    @Test fun rotation_leereHistorie_alle48StellenGemieden_keinVorschlag() {
        val alles = Bereiche.IDS.flatMap { alle6(it) }.toSet()
        assertEquals(48, alles.size)
        assertNull(Rotation.vorschlag(emptyList(), alles, emptySet()))
        assertNull(Rotation.besteStelle("oa-r", emptyList(), alle6("oa-r")))
    }

    @Test fun rotation_gemiedenUndAusgeschlossenKombiniert_keinVorschlag() {
        // sieben Bereiche ausgeschlossen, im achten alle 6 Stellen gemieden
        val aus = Bereiche.IDS.filter { it != "gs-l" }.toSet()
        assertNull(Rotation.vorschlag(listOf(e(heute.minusDays(2), "gs-l", 2)), alle6("gs-l"), aus))
    }

    @Test fun rotation_letzterBereichAusgeschlossen_springtWeiter() {
        assertEquals(Vorschlag("oa-l", 0), Rotation.vorschlag(listOf(e(heute, "oa-r", 3)), emptySet(), setOf("oa-r")))
    }

    @Test fun rotation_umlaufNachLetztemBereich() {
        assertEquals("oa-r", Rotation.naechsterBereich(listOf(e(heute, "gs-l", 5)), emptySet(), emptySet()))
    }

    @Test fun rotation_nurEinBereichAktiv_nurEineStelleFrei_bleibtDort() {
        val aus = Bereiche.IDS.filter { it != "ba-r" }.toSet()
        val meiden = alle6("ba-r") - StelleId("ba-r", 4)
        val l = listOf(e(heute.minusDays(2), "ba-r", 4))
        assertEquals(Vorschlag("ba-r", 4), Rotation.vorschlag(l, meiden, aus))
    }

    @Test fun rotation_unbekannterBereichImEintrag_stuerztNichtAb() {
        // Beschädigte Daten: Rotation beginnt dann einfach vorn
        assertEquals("oa-r", Rotation.naechsterBereich(listOf(e(heute, "xx-?", 0)), emptySet(), emptySet()))
    }

    @Test fun rotation_zweiEintraegeAmSelbenTag_spaeterGewinnt() {
        val l = listOf(
            e(heute, "oa-r", 0, id = 1, zeit = LocalTime.of(8, 0)),
            e(heute, "ba-r", 2, id = 2, zeit = LocalTime.of(20, 0)),
        )
        assertEquals("ba-l", Rotation.naechsterBereich(l, emptySet(), emptySet()))
    }

    @Test fun kachelZustand_meidenSchlaegtFrisch_undZukunftsdatumStuerztNicht() {
        val l = listOf(e(heute.plusDays(3), "oa-r", 1))
        assertEquals(KachelZustand.MEIDEN, Rotation.kachelZustand("oa-r", 1, l, setOf(StelleId("oa-r", 1)), heute))
        // Zukunft zählt (noch) als „frisch“ – kein Absturz, kein negatives Wirrwarr
        assertEquals(KachelZustand.FRISCH, Rotation.kachelZustand("oa-r", 1, l, emptySet(), heute))
    }

    @Test fun umschalten_letzterBereichAbgelehnt_undAufnehmenFunktioniert() {
        val sieben = Bereiche.IDS.drop(1).toSet()
        assertNull(Rotation.umschalten(sieben, "oa-r"))
        assertEquals(sieben - "gs-l", Rotation.umschalten(sieben, "gs-l"))
    }

    // ---------- Rhythmus / Alarme ----------
    @Test fun rhythmus_ohneEintragOhneAnker_nichtsPlanbar() {
        val einst = Einstellungen()
        assertNull(Rhythmus.faellig(emptyList(), null))
        assertNull(Rhythmus.naechsterTag(emptyList(), null, heute))
        assertTrue(Rhythmus.naechsteAlarme(jetzt(heute, 10), emptyList(), einst).isEmpty())
        assertTrue(Rhythmus.geplanteTage(java.time.YearMonth.of(2026, 12), emptyList(), null, heute).isEmpty())
    }

    @Test fun rhythmus_eintragInDerZukunft_keinAbsturz() {
        val l = listOf(e(heute.plusDays(5)))
        assertEquals(TagesStatus.Naechster(heute.plusDays(7)), Rhythmus.status(l, null, heute))
        val a = Rhythmus.naechsteAlarme(jetzt(heute, 10), l, Einstellungen())
        assertEquals(heute.plusDays(7), a.last().zeitpunkt.toLocalDate())
        assertFalse(Nachtragen.datumErlaubt(heute.plusDays(5), heute))
    }

    @Test fun rhythmus_ueberfaelligSehrLange_weiterhinTaeglich() {
        val l = listOf(e(heute.minusDays(60)))
        val a = Rhythmus.naechsteAlarme(jetzt(heute, 21), l, Einstellungen())
        assertEquals(heute.plusDays(1), a.last().zeitpunkt.toLocalDate())
        val b = Rhythmus.naechsteAlarme(jetzt(heute, 9), l, Einstellungen())
        assertEquals(heute, b.last().zeitpunkt.toLocalDate())
    }

    @Test fun alarm_genauZurAlarmzeit_zaehltAlsVorbei() {
        val l = listOf(e(heute.minusDays(2)))
        val a = Rhythmus.naechsteAlarme(jetzt(heute, 20, 0), l, Einstellungen())
        assertEquals(heute.plusDays(1), a.last().zeitpunkt.toLocalDate())
    }

    @Test fun alarm_vorabSchonVorbei_nurHaupt() {
        val l = listOf(e(heute.minusDays(2)))
        val a = Rhythmus.naechsteAlarme(jetzt(heute, 19, 45), l, Einstellungen())
        assertEquals(listOf(AlarmTyp.HAUPT), a.map { it.typ })
    }

    @Test fun alarm_vorabUeberMitternacht() {
        // Erinnerung 00:10 → Vorab 23:40 am Vortag
        val einst = Einstellungen(uhrzeit = LocalTime.of(0, 10))
        val l = listOf(e(heute.minusDays(1)))   // fällig morgen (heute+1) um 00:10
        val a = Rhythmus.naechsteAlarme(jetzt(heute, 20), l, einst)
        assertEquals(listOf(AlarmTyp.VORAB, AlarmTyp.HAUPT), a.map { it.typ })
        assertEquals(jetzt(heute, 23, 40), a[0].zeitpunkt)
        assertEquals(jetzt(heute.plusDays(1), 0, 10), a[1].zeitpunkt)
    }

    @Test fun alarm_uhrzeitInDerSommerzeitLuecke_keinAbsturz() {
        // 29.03.2026: 02:00–03:00 gibt es nicht
        val einst = Einstellungen(uhrzeit = LocalTime.of(2, 30), vorab = false)
        val l = listOf(e(LocalDate.of(2026, 3, 27)))
        val jz = jetzt(LocalDate.of(2026, 3, 28), 12)
        val a = Rhythmus.naechsteAlarme(jz, l, einst)
        assertEquals(1, a.size)
        assertTrue(a[0].zeitpunkt.isAfter(jz))
        assertEquals(LocalDate.of(2026, 3, 29), a[0].zeitpunkt.toLocalDate())
        assertEquals(LocalTime.of(3, 30), a[0].zeitpunkt.toLocalTime())
    }

    @Test fun alarm_uhrzeitInDerWinterzeitDoppelstunde_genauEinMal() {
        // 25.10.2026: 02:30 gibt es zweimal – es darf genau ein Alarm entstehen, in der Zukunft
        val einst = Einstellungen(uhrzeit = LocalTime.of(2, 30), vorab = false)
        val l = listOf(e(LocalDate.of(2026, 10, 23)))
        val jz = jetzt(LocalDate.of(2026, 10, 24), 12)
        val a = Rhythmus.naechsteAlarme(jz, l, einst)
        assertEquals(1, a.size)
        assertTrue(a[0].zeitpunkt.isAfter(jz))
        assertEquals(LocalDate.of(2026, 10, 25), a[0].zeitpunkt.toLocalDate())
    }

    @Test fun status_erledigtHeute_auchWennAnkerInZukunft() {
        val l = listOf(e(heute))
        val s = Rhythmus.status(l, heute.plusDays(10), heute)
        assertTrue(s is TagesStatus.Erledigt)
    }

    @Test fun geplanteTage_vergangenerMonat_leer() {
        val l = listOf(e(heute.minusDays(1)))
        assertTrue(Rhythmus.geplanteTage(java.time.YearMonth.of(2026, 11), l, null, heute).isEmpty())
    }

    // ---------- Vorrat ----------
    private fun vorrat(p: List<Packung>, l: List<Eintrag> = emptyList(), v: List<Verworfen> = emptyList(), naechster: LocalDate? = heute, warn: Int = 10) =
        Vorrat.berechne(p, l, v, naechster, heute, warn)

    @Test fun vorrat_leer_bleibtNull_auchMitEintraegenUndVerworfenem() {
        assertNull(vorrat(emptyList(), listOf(e(heute)), listOf(Verworfen(1, heute, "x"))))
        assertNull(vorrat(emptyList(), naechster = null))
    }

    @Test fun vorrat_mehrVerbrauchtAlsInhalt_restNullKeinNegativ() {
        val l = (0 until 20).map { e(heute.minusDays(2L * it)) }
        val s = vorrat(listOf(Packung(1, heute.minusDays(60), 14)), l)!!
        assertEquals(0, s.rest)
        assertNull(s.bis)
        assertEquals(0L, s.tage)
        assertTrue(s.knapp)
        assertTrue(s.packungen.all { it.uebrig == 0 })
    }

    @Test fun vorrat_naechsterTagNull_nimmtHeute() {
        val s = vorrat(listOf(Packung(1, heute, 3)), naechster = null)!!
        assertEquals(heute.plusDays(4), s.bis)
    }

    @Test fun vorrat_verworfenVorPackungsstart_zaehltNicht_undZukunftsStartVerbrauchtNichts() {
        val s = vorrat(listOf(Packung(1, heute, 14)), v = listOf(Verworfen(1, heute.minusDays(3), "x")))!!
        assertEquals(14, s.rest)
        val z = vorrat(listOf(Packung(1, heute.plusDays(10), 14)), listOf(e(heute)))!!
        assertEquals(14, z.rest)
    }

    @Test fun vorrat_warnschwelleNull_nieKnappBeiRestUndHeute() {
        val s = vorrat(listOf(Packung(1, heute, 5)), warn = 0)!!
        assertEquals(0L + 8, s.tage)
        assertFalse(s.knapp)
    }

    @Test fun vorrat_zweiPackungenGleicherStart_stabileReihenfolge() {
        val s = vorrat(listOf(Packung(2, heute, 14), Packung(1, heute, 14)), (0 until 16).map { e(heute.plusDays(it.toLong() * 0).minusDays(0), id = it + 1L) })
        // 16 Einträge am selben Tag zählen alle (Datensatz-Anzahl), älteste ID zuerst aufgebraucht
        assertEquals(12, s!!.rest)
        assertEquals(1L, s.packungen[0].packung.id)
        assertEquals(0, s.packungen[0].uebrig)
        assertEquals(12, s.packungen[1].uebrig)
    }

    @Test fun vorrat_inhaltUngueltig() {
        assertFalse(Vorrat.inhaltGueltig(null))
        assertFalse(Vorrat.inhaltGueltig(0))
        assertFalse(Vorrat.inhaltGueltig(-14))
        assertFalse(Vorrat.inhaltGueltig(201))
        assertTrue(Vorrat.inhaltGueltig(1))
        assertTrue(Vorrat.inhaltGueltig(200))
    }

    // ---------- Nachtragen ----------
    @Test fun nachtragen_datumChipOhneDatum_wirftKlareFehlermeldung() {
        try {
            Nachtragen.datumFuer(Nachtragen.DatumChip.DATUM, heute, null)
            fail("Erwartet: IllegalArgumentException")
        } catch (ex: IllegalArgumentException) {
            assertEquals("Datum fehlt", ex.message)
        }
    }

    @Test fun nachtragen_zukunftUndHeute() {
        assertTrue(Nachtragen.datumErlaubt(heute, heute))
        assertTrue(Nachtragen.datumErlaubt(heute.minusDays(400), heute))
        assertFalse(Nachtragen.datumErlaubt(heute.plusDays(1), heute))
        assertEquals(Nachtragen.DatumChip.DATUM, Nachtragen.chipFuer(heute.plusDays(1), heute))
    }

    @Test fun nachtragen_ueberfaelligFrage_nurBeiUeberfaellig() {
        listOf(TagesStatus.Unbekannt, TagesStatus.HeuteFaellig, TagesStatus.Naechster(heute)).forEach {
            assertNull(Nachtragen.ueberfaelligFrage(it))
        }
        assertNull(Nachtragen.ueberfaelligFrage(TagesStatus.Erledigt(e(heute), heute.plusDays(2))))
        assertEquals("Noch kein Eintrag. Schon erledigt?", Nachtragen.ueberfaelligFrage(TagesStatus.Ueberfaellig(3, null)))
    }

    @Test fun nachtragen_zuDichtHinweis_mehrereEintraege_nimmtDenLetztenDavor() {
        val l = listOf(e(heute.minusDays(10)), e(heute.minusDays(4)), e(heute.minusDays(1)))
        assertNull(Nachtragen.zuDichtHinweis(l, heute.minusDays(7)))   // Vorgänger 3 Tage davor
        assertEquals("Der letzte Eintrag ist erst 1 Tag her.", Nachtragen.zuDichtHinweis(l, heute.minusDays(3)))
        assertNull(Nachtragen.zuDichtHinweis(l, heute.minusDays(30)))  // vor allen Einträgen
    }

    // ---------- Statistik ----------
    @Test fun statistik_leerUndEinzeln() {
        assertEquals(0, Statistik.serie(emptyList()))
        assertEquals(1, Statistik.serie(listOf(e(heute))))
        assertEquals(Bilanz(0, 0), Statistik.bilanz30(emptyList(), heute))
        assertEquals(0, Statistik.sollTage(emptyList(), heute.minusDays(5), heute))
        assertEquals(0, Statistik.sollTage(listOf(e(heute)), heute, heute.minusDays(1)))
    }

    @Test fun statistik_zukunftsEintragZaehltNichtInDieBilanz() {
        val l = listOf(e(heute.minusDays(2)), e(heute.plusDays(3)))
        assertEquals(1, Statistik.bilanz30(l, heute).ist)
    }

    // ---------- Export ----------
    private fun bestand(eintraege: List<Eintrag> = emptyList(), einst: Einstellungen = Einstellungen()) =
        Bestand(eintraege, emptyList(), emptyList(), emptyList(), einst)

    @Test fun csv_leererBestand_nurKopfzeileMitBom() {
        assertEquals("﻿typ;datum;zeit;bereich;stelle;reaktion;notiz\r\n", Export.csv(bestand()))
    }

    @Test fun csv_umlauteZeilenumbruchUndAnfuehrungszeichen() {
        val x = Eintrag(1, heute, LocalTime.of(7, 5), "gs-r", 5, "Verhärtung", "Größe 3 cm;\nzweite \"Zeile\"\r\nÜ")
        val csv = Export.csv(bestand(listOf(x)))
        assertTrue(csv.contains("injektion;2026-12-21;07:05;Gesäß rechts;6;Verhärtung;\"Größe 3 cm;\nzweite \"\"Zeile\"\"\r\nÜ\"\r\n"))
    }

    @Test fun json_steuerzeichenUndUmlauteInNotiz_bleibenGueltig() {
        val x = Eintrag(1, heute, LocalTime.of(20, 0), "oa-r", 0, null, "Ä\u0007\t\"\\")
        val j = Export.json(bestand(listOf(x)), LocalDateTime.of(2026, 12, 21, 20, 0))
        assertTrue(j.contains("\"notiz\": \"Ä\\u0007\\t\\\"\\\\\""))
    }

    @Test fun export_ohneZugangsdaten_auchInCsv() {
        val einst = Einstellungen(webdavUrl = "https://nas/ordner", webdavBenutzer = "nutzer2", webdavPasswortGeheim = "TOPGEHEIM")
        val csv = Export.csv(bestand(listOf(e(heute)), einst))
        listOf("TOPGEHEIM", "nutzer2", "https://nas").forEach { assertFalse(csv.contains(it)) }
    }

    // ---------- WebDAV / Bericht ----------
    @Test fun webdav_adresseSonderfaelle() {
        assertEquals("Adresse muss mit https:// beginnen (http:// nur im Heimnetz)", WebDav.pruefeAdresse("ftp://nas/x"))
        assertEquals("Adresse ohne Servername", WebDav.pruefeAdresse("http://"))
        assertNull(WebDav.pruefeAdresse("  HTTPS://NAS.local/medi  "))
        assertEquals("Keine WebDAV-Adresse eingetragen", WebDav.pruefeAdresse(""))
    }

    @Test fun webdav_unbekannteStatusUndFehler() {
        assertEquals("Unerwartete Antwort (302)", WebDav.statusText(302))
        assertTrue(WebDav.statusText(507).contains("voll"))
        assertEquals("Fehler: RuntimeException", WebDav.fehlerText(RuntimeException()))
        assertTrue(WebDav.fehlerText(SecurityException("x")).contains("nicht erlaubt"))
        assertTrue(WebDav.fehlerText(java.net.SocketTimeoutException()).contains("Zeitüberschreitung"))
    }

    @Test fun bericht_leerUndZukunft() {
        assertEquals(Kennzahlen(0, 0, 0, 0), Bericht.kennzahlen(emptyList(), heute.minusDays(30), heute))
        assertTrue(Bericht.zeilen(emptyList(), heute.minusDays(30), heute, true, true).isEmpty())
        // Zukunftseintrag erscheint nicht im Bericht bis „heute“
        assertTrue(Bericht.zeilen(listOf(e(heute.plusDays(2))), heute.minusDays(30), heute, false, false).isEmpty())
    }
}
