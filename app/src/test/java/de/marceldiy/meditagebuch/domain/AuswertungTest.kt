package de.marceldiy.meditagebuch.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AuswertungTest {
    private val heute = LocalDate.of(2026, 12, 21)
    private fun e(datum: LocalDate, id: Long = datum.toEpochDay()) = Eintrag(id, datum, LocalTime.of(20, 0), "oa-r", 0)
    private fun alle2TageBis(letzter: LocalDate, n: Int) = (0 until n).map { e(letzter.minusDays(2L * it)) }

    // ---------- Vorrat ----------
    private fun vorrat(p: List<Packung>, l: List<Eintrag> = emptyList(), v: List<Verworfen> = emptyList(), naechster: LocalDate? = heute, warn: Int = 10) =
        Vorrat.berechne(p, l, v, naechster, heute, warn)

    @Test fun vorrat_keinePackung_null() {
        assertNull(vorrat(emptyList()))
    }

    @Test fun vorrat_einePackung14() {
        val s = vorrat(listOf(Packung(1, heute, 14)))!!
        assertEquals(14, s.rest)
        assertEquals(heute.plusDays(26), s.bis)
        assertEquals(26L, s.tage)
        assertFalse(s.knapp)
    }

    @Test fun vorrat_14plus42_mitVerworfenem_aeltesteZuerst() {
        val p = listOf(Packung(1, LocalDate.of(2026, 9, 8), 14), Packung(2, LocalDate.of(2026, 10, 6), 42))
        val l = alle2TageBis(LocalDate.of(2026, 12, 19), 52) // 52 Einträge, alle ab 08.09.? → nein, nur die ab Start zählen
        val zaehlend = l.count { !it.datum.isBefore(LocalDate.of(2026, 9, 8)) }
        val v = listOf(Verworfen(1, LocalDate.of(2026, 12, 9), "Beim Aufziehen verloren"))
        val s = vorrat(p, l, v)!!
        assertEquals(zaehlend + 1, s.verbraucht)
        assertEquals(56 - zaehlend - 1, s.rest)
        assertEquals(0, s.packungen[0].uebrig)               // älteste zuerst aufgebraucht
        assertEquals(s.rest, s.packungen[1].uebrig)
    }

    @Test fun vorrat_eintraegeVorPackungsstart_zaehlenNicht() {
        val l = listOf(e(heute.minusDays(4)), e(heute.minusDays(2)), e(heute))
        val s = vorrat(listOf(Packung(1, heute.minusDays(2), 14)), l)!!
        assertEquals(2, s.verbraucht)
        assertEquals(12, s.rest)
    }

    @Test fun vorrat_restNull() {
        val l = (0 until 20).map { e(heute.minusDays(it.toLong())) }
        val s = vorrat(listOf(Packung(1, heute.minusDays(30), 14)), l)!!
        assertEquals(0, s.rest)
        assertNull(s.bis)
        assertEquals(0L, s.tage)
        assertTrue(s.knapp)
    }

    @Test fun vorrat_reichweite_heuteOffen_bzwErledigt() {
        val p = listOf(Packung(1, heute, 3))
        val offen = vorrat(p, naechster = heute)!!
        assertEquals(heute.plusDays(4), offen.bis)
        val erledigt = vorrat(p, listOf(e(heute)), naechster = heute.plusDays(2))!!
        assertEquals(2, erledigt.rest)
        assertEquals(heute.plusDays(4), erledigt.bis)
    }

    @Test fun vorrat_knappAnDerSchwelle() {
        // tage = (rest-1)*2 bei naechster = heute → rest 5,6,7 ergibt 8,10,12; für 9/11 naechster = morgen
        fun tage(rest: Int, naechster: LocalDate) = vorrat(listOf(Packung(1, heute, rest)), naechster = naechster)!!
        val t9 = tage(5, heute.plusDays(1)); assertEquals(9L, t9.tage); assertTrue(t9.knapp)
        val t10 = tage(6, heute); assertEquals(10L, t10.tage); assertFalse(t10.knapp)
        val t11 = tage(6, heute.plusDays(1)); assertEquals(11L, t11.tage); assertFalse(t11.knapp)
    }

    @Test fun vorrat_inhaltGrenzen() {
        assertTrue(Vorrat.inhaltGueltig(1)); assertTrue(Vorrat.inhaltGueltig(200))
        assertFalse(Vorrat.inhaltGueltig(0)); assertFalse(Vorrat.inhaltGueltig(201)); assertFalse(Vorrat.inhaltGueltig(null))
    }

    // ---------- Statistik ----------
    @Test fun serie_mitLuecke() {
        assertEquals(0, Statistik.serie(emptyList()))
        val l = listOf(e(heute.minusDays(20)), e(heute.minusDays(10)), e(heute.minusDays(8)), e(heute.minusDays(5)), e(heute.minusDays(3)))
        // 10→8 (2), 8→5 (3!) → Serie bricht: nur 5 und 3
        assertEquals(2, Statistik.serie(l))
        assertEquals(30, Statistik.serie(alle2TageBis(heute, 30)))
    }

    @Test fun bilanz30_30Tage_wieMockup() {
        // Mockup: letzter Eintrag 19.12., heute 21.12. noch offen → 14 / 14; nach heutigem Eintrag 15 / 15
        val l = alle2TageBis(LocalDate.of(2026, 12, 19), 60)
        assertEquals(Bilanz(14, 14), Statistik.bilanz30(l, heute))
        assertEquals(Bilanz(15, 15), Statistik.bilanz30(l + e(heute), heute))
    }

    @Test fun bilanz30_luecke_und_neuerNutzer() {
        val l = alle2TageBis(LocalDate.of(2026, 12, 19), 60).filter { it.datum != LocalDate.of(2026, 12, 9) }
        assertEquals(Bilanz(13, 14), Statistik.bilanz30(l, heute))
        // Neu: erster Eintrag vor 4 Tagen → Soll zählt erst ab dann
        val neu = listOf(e(heute.minusDays(4)), e(heute.minusDays(2)))
        assertEquals(Bilanz(2, 2), Statistik.bilanz30(neu, heute))
        assertEquals(Bilanz(0, 0), Statistik.bilanz30(emptyList(), heute))
    }

    // ---------- Nachtragen ----------
    @Test fun nachtragen_datumChips() {
        assertEquals(heute, Nachtragen.datumFuer(Nachtragen.DatumChip.HEUTE, heute))
        assertEquals(heute.minusDays(1), Nachtragen.datumFuer(Nachtragen.DatumChip.GESTERN, heute))
        assertEquals(heute.minusDays(2), Nachtragen.datumFuer(Nachtragen.DatumChip.VORGESTERN, heute))
        assertEquals(LocalDate.of(2026, 12, 1), Nachtragen.datumFuer(Nachtragen.DatumChip.DATUM, heute, LocalDate.of(2026, 12, 1)))
        assertEquals(Nachtragen.DatumChip.GESTERN, Nachtragen.chipFuer(heute.minusDays(1), heute))
        assertEquals(Nachtragen.DatumChip.DATUM, Nachtragen.chipFuer(heute.minusDays(5), heute))
        assertFalse(Nachtragen.datumErlaubt(heute.plusDays(1), heute))
        // Nachgetragener Eintrag setzt den Rhythmus ab seinem Datum
        assertEquals(heute.plusDays(1), Rhythmus.faellig(listOf(e(heute.minusDays(1))), null))
    }

    @Test fun nachtragen_ueberfaelligFrage() {
        val l = listOf(e(heute.minusDays(5)))
        val frage = Nachtragen.ueberfaelligFrage(Rhythmus.status(l, null, heute))
        assertEquals("Seit 5 Tagen kein Eintrag. Schon erledigt?", frage)
        assertNull(Nachtragen.ueberfaelligFrage(Rhythmus.status(listOf(e(heute.minusDays(2))), null, heute)))
        assertEquals("Seit 1 Tag kein Eintrag. Schon erledigt?",
            Nachtragen.ueberfaelligFrage(TagesStatus.Ueberfaellig(1, 1)))
    }

    @Test fun nachtragen_zuDichtHinweis() {
        val l = listOf(e(heute.minusDays(1), 7))
        assertEquals("Der letzte Eintrag ist erst 1 Tag her.", Nachtragen.zuDichtHinweis(l, heute))
        assertEquals("Für diesen Tag gibt es schon einen Eintrag.", Nachtragen.zuDichtHinweis(l, heute.minusDays(1)))
        assertNull(Nachtragen.zuDichtHinweis(l, heute.plusDays(1)))
        assertNull(Nachtragen.zuDichtHinweis(emptyList(), heute))
        // beim Bearbeiten zählt der eigene Eintrag nicht
        assertNull(Nachtragen.zuDichtHinweis(l, heute.minusDays(1), ohneId = 7))
    }

    // seit 0.1.2: Hinweis auch, wenn der nächste spätere Eintrag ≤ 1 Tag danach liegt
    @Test fun nachtragen_zuDichtHinweis_auchVorEinemSpaeterenEintrag() {
        val l = listOf(e(heute.minusDays(6), 1), e(heute, 2))
        assertEquals("Der nächste Eintrag folgt schon 1 Tag später.", Nachtragen.zuDichtHinweis(l, heute.minusDays(1)))
        assertNull(Nachtragen.zuDichtHinweis(l, heute.minusDays(2)))   // 2 Tage davor ist regulär
        assertNull(Nachtragen.zuDichtHinweis(l, heute.minusDays(3)))
        // Vorgänger hat Vorrang vor Nachfolger
        assertEquals("Der letzte Eintrag ist erst 1 Tag her.", Nachtragen.zuDichtHinweis(l, heute.minusDays(5)))
        // beim Bearbeiten zählt der eigene spätere Eintrag nicht
        assertNull(Nachtragen.zuDichtHinweis(l, heute.minusDays(1), ohneId = 2))
    }

    // seit 0.1.2: mehrere Einträge am selben Tag zählen in der Serie einmal
    @Test fun serie_zaehltJedenTagEinmal() {
        val l = listOf(e(heute, 1), e(heute, 2), e(heute.minusDays(2), 3), e(heute.minusDays(2), 4), e(heute.minusDays(2), 5))
        assertEquals(2, Statistik.serie(l))
        assertEquals(1, Statistik.serie(listOf(e(heute, 1), e(heute, 2))))
    }
}
