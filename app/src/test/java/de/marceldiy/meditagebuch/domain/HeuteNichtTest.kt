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

/** 0.2.1 „Heute nicht mehr erinnern“: wirkt nur auf die Erinnerungen des Tages, Fachlogik bleibt unverändert. */
class HeuteNichtTest {
    private val heute = LocalDate.of(2026, 12, 23)
    private val gestern = heute.minusDays(1)
    private val morgen = heute.plusDays(1)
    private val zone = ZoneId.of("Europe/Berlin")
    private var nextId = 1L
    private fun e(d: LocalDate) = Eintrag(nextId++, d, LocalTime.of(20, 5), "oa-r", 0)
    private fun um(h: Int, m: Int = 0) = ZonedDateTime.of(heute, LocalTime.of(h, m), zone)
    private fun einst(n: Int = 2, ausgesetzt: LocalDate? = null, vorab: Boolean = true) =
        Einstellungen(rhythmusTage = n, ausgesetztAm = ausgesetzt, vorab = vorab, einrichtungFertig = true)

    // ---------- Knopf-Sichtbarkeit ----------
    @Test fun knopf_nurBeiFaelligOderUeberfaelligOhneEintrag() {
        val faellig = Rhythmus.status(listOf(e(heute.minusDays(2))), null, heute, 2)
        val ueber = Rhythmus.status(listOf(e(heute.minusDays(4))), null, heute, 2)
        val erledigt = Rhythmus.status(listOf(e(heute.minusDays(2)), e(heute)), null, heute, 2)
        val naechster = Rhythmus.status(listOf(e(gestern)), null, heute, 2)
        val unbekannt = Rhythmus.status(emptyList(), null, heute, 2)
        assertTrue(faellig is TagesStatus.HeuteFaellig); assertTrue(HeuteNicht.knopfZeigen(faellig))
        assertTrue(ueber is TagesStatus.Ueberfaellig); assertTrue(HeuteNicht.knopfZeigen(ueber))
        assertFalse(HeuteNicht.knopfZeigen(erledigt))
        assertFalse(HeuteNicht.knopfZeigen(naechster))
        assertFalse(HeuteNicht.knopfZeigen(unbekannt))
    }

    // ---------- naechsteAlarme ----------
    @Test fun alarme_ausgesetztHeute_vorUhrzeit_erstMorgen() {
        val l = listOf(e(heute.minusDays(2)))
        val ohne = Rhythmus.naechsteAlarme(um(10), l, einst())
        assertEquals(heute, ohne.last().zeitpunkt.toLocalDate())        // Kontrolle: sonst heute
        val mit = Rhythmus.naechsteAlarme(um(10), l, einst(ausgesetzt = heute))
        assertEquals(listOf(AlarmTyp.VORAB, AlarmTyp.HAUPT), mit.map { it.typ })
        assertTrue(mit.all { it.zeitpunkt.toLocalDate() == morgen })
        assertEquals(ZonedDateTime.of(morgen, LocalTime.of(20, 0), zone), mit.last().zeitpunkt)
    }

    @Test fun alarme_ausgesetztHeute_nachUhrzeit_erstMorgen() {
        val l = listOf(e(heute.minusDays(2)))
        val mit = Rhythmus.naechsteAlarme(um(21), l, einst(ausgesetzt = heute))
        assertTrue(mit.isNotEmpty())
        assertTrue(mit.all { it.zeitpunkt.toLocalDate() == morgen })
        // nach der Uhrzeit identisch mit „ohne“ (überfällig → morgen)
        assertEquals(Rhythmus.naechsteAlarme(um(21), l, einst()), mit)
    }

    @Test fun alarme_ausgesetztHeute_ueberfaellig_morgenWieder() {
        val l = listOf(e(heute.minusDays(5)))
        val mit = Rhythmus.naechsteAlarme(um(8), l, einst(ausgesetzt = heute))
        assertEquals(ZonedDateTime.of(morgen, LocalTime.of(20, 0), zone), mit.last().zeitpunkt)
    }

    @Test fun alarme_vorabKurzNachMitternacht_nichtMehrHeute() {
        // Uhrzeit 00:10 → Vorab wäre heute 23:40; am ausgesetzten Tag nicht planen
        val l = listOf(e(heute.minusDays(2)))
        val einstellung = einst(ausgesetzt = heute).copy(uhrzeit = LocalTime.of(0, 10))
        val mit = Rhythmus.naechsteAlarme(um(12), l, einstellung)
        assertEquals(listOf(AlarmTyp.HAUPT), mit.map { it.typ })
        assertEquals(ZonedDateTime.of(morgen, LocalTime.of(0, 10), zone), mit.single().zeitpunkt)
    }

    @Test fun alarme_ausgesetztGestern_wirkungslos() {
        val l = listOf(e(heute.minusDays(2)))
        for (h in listOf(8, 19, 21)) {
            assertEquals(Rhythmus.naechsteAlarme(um(h), l, einst()), Rhythmus.naechsteAlarme(um(h), l, einst(ausgesetzt = gestern)))
        }
        // auch ein Datum in der Zukunft wirkt nicht auf heute
        assertEquals(Rhythmus.naechsteAlarme(um(8), l, einst()), Rhythmus.naechsteAlarme(um(8), l, einst(ausgesetzt = morgen)))
    }

    @Test fun alarme_nichtFaelligerTag_unveraendert() {
        val l = listOf(e(gestern))   // N=2: morgen fällig
        assertEquals(Rhythmus.naechsteAlarme(um(8), l, einst()), Rhythmus.naechsteAlarme(um(8), l, einst(ausgesetzt = heute)))
    }

    @Test fun alarme_mitEintragHeute_wieOhne() {
        val l = listOf(e(heute.minusDays(2)), e(heute))
        assertEquals(Rhythmus.naechsteAlarme(um(8), l, einst()), Rhythmus.naechsteAlarme(um(8), l, einst(ausgesetzt = heute)))
    }

    @Test fun alarme_n1_n2_n7() {
        for (n in listOf(1, 2, 7)) {
            val l = listOf(e(heute.minusDays(n.toLong())))   // heute fällig
            val ohne = Rhythmus.naechsteAlarme(um(10), l, einst(n))
            assertEquals("N=$n ohne", heute, ohne.last().zeitpunkt.toLocalDate())
            val mit = Rhythmus.naechsteAlarme(um(10), l, einst(n, heute))
            assertTrue("N=$n mit", mit.all { it.zeitpunkt.toLocalDate() == morgen })
            assertEquals("N=$n", ZonedDateTime.of(morgen, LocalTime.of(20, 0), zone), mit.last().zeitpunkt)
        }
    }

    // ---------- Rückgängig ----------
    @Test fun rueckgaengig_vorUhrzeit_heuteWieder_nachUhrzeit_erstMorgen() {
        val l = listOf(e(heute.minusDays(2)))
        // Rückgängig = Schlüssel gelöscht (ausgesetztAm = null)
        assertEquals(ZonedDateTime.of(heute, LocalTime.of(20, 0), zone), Rhythmus.naechsteAlarme(um(10), l, einst()).last().zeitpunkt)
        val nach = Rhythmus.naechsteAlarme(um(21), l, einst())
        assertTrue("keine Sofort-Erinnerung", nach.all { it.zeitpunkt.isAfter(um(21)) && it.zeitpunkt.toLocalDate() == morgen })
    }

    // ---------- Mitternacht-Schutz ----------
    @Test fun setzen_nurWennAlarmdatumHeute() {
        val faellig = TagesStatus.HeuteFaellig
        assertTrue(HeuteNicht.setzenErlaubt(heute, heute, faellig))
        assertFalse("Aktion vom Vortag nach Mitternacht", HeuteNicht.setzenErlaubt(gestern, heute, faellig))
        assertFalse("Test-Erinnerung ohne Datum", HeuteNicht.setzenErlaubt(null, heute, faellig))
        assertTrue(HeuteNicht.setzenErlaubt(heute, heute, TagesStatus.Ueberfaellig(1, 3)))
        assertFalse("nicht fälliger Tag", HeuteNicht.setzenErlaubt(heute, heute, TagesStatus.Naechster(morgen)))
        assertFalse("schon eingetragen", HeuteNicht.setzenErlaubt(heute, heute, TagesStatus.Erledigt(e(heute), morgen.plusDays(1))))
        assertFalse(HeuteNicht.setzenErlaubt(heute, heute, TagesStatus.Unbekannt))
    }

    @Test fun aktiv_nurAmSelbenTag() {
        assertTrue(HeuteNicht.aktiv(heute, heute))
        assertFalse(HeuteNicht.aktiv(gestern, heute))
        assertFalse(HeuteNicht.aktiv(null, heute))
    }

    // ---------- Eintrag heute löscht den Schlüssel ----------
    @Test fun eintragHeute_loeschtSchluessel() {
        assertTrue(HeuteNicht.nachEintragLoeschen(heute, heute, heute))
        assertFalse("Nachtrag für gestern", HeuteNicht.nachEintragLoeschen(heute, gestern, heute))
        assertFalse("kein Schlüssel", HeuteNicht.nachEintragLoeschen(null, heute, heute))
    }

    // ---------- Regression: Fachlogik unverändert ----------
    @Test fun regression_faellig_status_geplant_vorrat_soll() {
        val l = listOf(e(heute.minusDays(4)), e(heute.minusDays(2)))
        val s = einst(ausgesetzt = heute)
        // Alle Funktionen bekommen nur anker/tage – ausgesetztAm kann sie nicht beeinflussen; Werte wie 0.2.0
        assertEquals(heute, Rhythmus.faellig(l, s.anker, s.rhythmusTage))
        assertEquals(TagesStatus.HeuteFaellig, Rhythmus.status(l, s.anker, heute, s.rhythmusTage))
        assertEquals(heute, Rhythmus.naechsterTag(l, s.anker, heute, s.rhythmusTage))
        val geplant = Rhythmus.geplanteTage(YearMonth.of(2026, 12), l, s.anker, heute, s.rhythmusTage)
        assertEquals(setOf(23, 25, 27, 29, 31).map { LocalDate.of(2026, 12, it) }.toSet(), geplant)
        val v = Vorrat.berechne(listOf(Packung(1, heute.minusDays(10), 14)), l, emptyList(),
            Rhythmus.naechsterTag(l, s.anker, heute, s.rhythmusTage), heute, s.warnTage, s.rhythmusTage)!!
        assertEquals(12, v.rest)
        assertEquals(heute.plusDays(22), v.bis)
        assertEquals(2, Statistik.sollTage(l, heute.minusDays(4), heute.minusDays(1), s.rhythmusTage))
        assertEquals(Statistik.bilanz30(l, heute, 2), Statistik.bilanz30(l, heute, s.rhythmusTage))
    }

    // ---------- Speicher ----------
    @Test fun speicher_ohneOderUngueltig_null() {
        assertNull(Speicher.einstellungen(emptyMap()).ausgesetztAm)
        assertNull(Speicher.einstellungen(mapOf("einrichtung_fertig" to true)).ausgesetztAm)
        assertNull(Speicher.einstellungen(mapOf("ausgesetzt_am" to "kaputt")).ausgesetztAm)
        assertNull(Speicher.einstellungen(mapOf("ausgesetzt_am" to "")).ausgesetztAm)
        assertNull(Speicher.einstellungen(mapOf("ausgesetzt_am" to 20261223)).ausgesetztAm)
        assertEquals(heute, Speicher.einstellungen(mapOf("ausgesetzt_am" to "2026-12-23")).ausgesetztAm)
        assertEquals("ausgesetzt_am", Speicher.AUSGESETZT)
    }

    // ---------- Export ----------
    @Test fun json_ohneSchluessel_schemaGleich() {
        val b = Bestand(listOf(e(heute)), emptyList(), emptyList(), emptyList(), einst(ausgesetzt = heute))
        val j = Export.json(b, LocalDateTime.of(2026, 12, 23, 20, 0))
        assertFalse(j.contains("ausgesetzt"))
        assertTrue(j.contains("\"datum\": \"2026-12-23\""))   // Eintrag ist drin
        assertTrue(j.contains("\"schemaVersion\": 1,"))
        assertEquals(1, Export.SCHEMA_VERSION)
        assertFalse(Export.csv(b).contains("ausgesetzt"))
    }
}
