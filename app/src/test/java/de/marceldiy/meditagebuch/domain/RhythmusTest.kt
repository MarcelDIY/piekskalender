package de.marceldiy.meditagebuch.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class RhythmusTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private fun d(j: Int, m: Int, t: Int) = LocalDate.of(j, m, t)
    private fun e(datum: LocalDate, id: Long = 1) = Eintrag(id, datum, LocalTime.of(20, 5), "oa-r", 0)
    private fun jetzt(datum: LocalDate, h: Int, min: Int = 0) = ZonedDateTime.of(datum, LocalTime.of(h, min), berlin)
    private val einst = Einstellungen()

    @Test fun ankerOhneEintraege() {
        val anker = d(2026, 12, 23)
        assertEquals(anker, Rhythmus.faellig(emptyList(), anker))
        assertEquals(TagesStatus.Naechster(anker), Rhythmus.status(emptyList(), anker, d(2026, 12, 21)))
        assertEquals(TagesStatus.HeuteFaellig, Rhythmus.status(emptyList(), anker, anker))
        assertEquals(TagesStatus.Unbekannt, Rhythmus.status(emptyList(), null, anker))
        val a = Rhythmus.naechsteAlarme(jetzt(d(2026, 12, 21), 10), emptyList(), einst.copy(anker = anker))
        assertEquals(ZonedDateTime.of(anker, LocalTime.of(20, 0), berlin), a.last().zeitpunkt)
    }

    @Test fun faelligIstLetzterPlus2() {
        val l = listOf(e(d(2026, 12, 19)))
        assertEquals(d(2026, 12, 21), Rhythmus.faellig(l, d(2020, 1, 1)))
        assertEquals(TagesStatus.HeuteFaellig, Rhythmus.status(l, null, d(2026, 12, 21)))
    }

    @Test fun erledigtHeute_keinAlarmHeute() {
        val heute = d(2026, 12, 21)
        val l = listOf(e(d(2026, 12, 19), 1), e(heute, 2))
        val st = Rhythmus.status(l, null, heute)
        assertTrue(st is TagesStatus.Erledigt && st.naechster == d(2026, 12, 23))
        val a = Rhythmus.naechsteAlarme(jetzt(heute, 19, 0), l, einst)
        assertEquals(listOf(AlarmTyp.VORAB, AlarmTyp.HAUPT), a.map { it.typ })
        assertEquals(d(2026, 12, 23), a.last().zeitpunkt.toLocalDate())
    }

    @Test fun vorab30MinutenVorher_undAus() {
        val heute = d(2026, 12, 21)
        val l = listOf(e(d(2026, 12, 19)))
        val a = Rhythmus.naechsteAlarme(jetzt(heute, 12), l, einst)
        assertEquals(jetzt(heute, 19, 30), a[0].zeitpunkt)
        assertEquals(AlarmTyp.VORAB, a[0].typ)
        assertEquals(jetzt(heute, 20, 0), a[1].zeitpunkt)
        val ohne = Rhythmus.naechsteAlarme(jetzt(heute, 12), l, einst.copy(vorab = false))
        assertEquals(listOf(Alarm(AlarmTyp.HAUPT, jetzt(heute, 20, 0))), ohne)
        // Vorab schon vorbei, Haupt noch nicht → nur Haupt
        val spaet = Rhythmus.naechsteAlarme(jetzt(heute, 19, 45), l, einst)
        assertEquals(listOf(AlarmTyp.HAUPT), spaet.map { it.typ })
    }

    @Test fun ueberfaellig_taeglicheAlarme() {
        val l = listOf(e(d(2026, 12, 15)))
        val heute = d(2026, 12, 21)
        val st = Rhythmus.status(l, null, heute) as TagesStatus.Ueberfaellig
        assertEquals(4L, st.tageSeitFaellig)
        assertEquals(6L, st.tageSeitEintrag)
        // vor der Uhrzeit: heute 20:00
        assertEquals(jetzt(heute, 20), Rhythmus.naechsteAlarme(jetzt(heute, 8), l, einst).last().zeitpunkt)
        // nach der Uhrzeit ohne Eintrag: morgen 20:00 (täglich)
        assertEquals(jetzt(heute.plusDays(1), 20), Rhythmus.naechsteAlarme(jetzt(heute, 20, 1), l, einst).last().zeitpunkt)
        // Fälligkeitstag selbst verpasst → am Folgetag wieder
        val f = d(2026, 12, 17)
        assertEquals(jetzt(f.plusDays(1), 20), Rhythmus.naechsteAlarme(jetzt(f, 21), l, einst).last().zeitpunkt)
    }

    @Test fun spritzenAmNichtFaelligkeitstag_setztRhythmusNeu() {
        val l = listOf(e(d(2026, 12, 19), 1), e(d(2026, 12, 20), 2))
        assertEquals(d(2026, 12, 22), Rhythmus.faellig(l, null))
        // verspätet: nächster Plan ab tatsächlichem Eintrag
        val spaet = listOf(e(d(2026, 12, 19), 1), e(d(2026, 12, 22), 2))
        assertEquals(d(2026, 12, 24), Rhythmus.faellig(spaet, null))
    }

    @Test fun sommerzeit_2026_bleibt20Uhr() {
        val l = listOf(e(d(2026, 3, 27)))
        val a = Rhythmus.naechsteAlarme(jetzt(d(2026, 3, 28), 20, 30), l, einst)
        val haupt = a.last().zeitpunkt
        assertEquals(LocalTime.of(20, 0), haupt.toLocalTime())
        assertEquals(d(2026, 3, 29), haupt.toLocalDate())
        assertEquals(2 * 3600, haupt.offset.totalSeconds)
        // Uhrzeit in der Lücke (02:30 existiert am 29.03. nicht) → wird auf 03:30 verschoben, nicht übersprungen
        val nacht = Rhythmus.naechsteAlarme(jetzt(d(2026, 3, 28), 21), l, einst.copy(uhrzeit = LocalTime.of(2, 30)))
        assertEquals(LocalTime.of(3, 30), nacht.last().zeitpunkt.toLocalTime())
        assertEquals(d(2026, 3, 29), nacht.last().zeitpunkt.toLocalDate())
    }

    @Test fun winterzeit_2026_und_2027() {
        val l = listOf(e(d(2026, 10, 23)))
        val haupt = Rhythmus.naechsteAlarme(jetzt(d(2026, 10, 24), 21), l, einst).last().zeitpunkt
        assertEquals(d(2026, 10, 25), haupt.toLocalDate())
        assertEquals(LocalTime.of(20, 0), haupt.toLocalTime())
        assertEquals(3600, haupt.offset.totalSeconds)
        // 2027: Wechsel am 28.03. und 31.10.
        val s = Rhythmus.naechsteAlarme(jetzt(d(2027, 3, 27), 21), listOf(e(d(2027, 3, 26))), einst).last().zeitpunkt
        assertEquals(LocalTime.of(20, 0), s.toLocalTime()); assertEquals(7200, s.offset.totalSeconds)
        val w = Rhythmus.naechsteAlarme(jetzt(d(2027, 10, 30), 21), listOf(e(d(2027, 10, 29))), einst).last().zeitpunkt
        assertEquals(LocalTime.of(20, 0), w.toLocalTime()); assertEquals(3600, w.offset.totalSeconds)
    }

    @Test fun monatsgrenze() {
        val l = listOf(e(d(2026, 12, 31)))
        assertEquals(d(2027, 1, 2), Rhythmus.faellig(l, null))
        val a = Rhythmus.naechsteAlarme(jetzt(d(2026, 12, 31), 21), l, einst)
        assertEquals(d(2027, 1, 2), a.last().zeitpunkt.toLocalDate())
    }

    @Test fun kalenderGeplant() {
        val l = listOf(e(d(2026, 12, 19)))
        val heute = d(2026, 12, 21)
        assertEquals(
            setOf(21, 23, 25, 27, 29, 31).map { d(2026, 12, it) }.toSet(),
            Rhythmus.geplanteTage(YearMonth.of(2026, 12), l, null, heute),
        )
        assertEquals(d(2027, 1, 2), Rhythmus.geplanteTage(YearMonth.of(2027, 1), l, null, heute).min())
        // überfällig: geplant ab heute
        val alt = listOf(e(d(2026, 12, 10)))
        assertEquals(heute, Rhythmus.geplanteTage(YearMonth.of(2026, 12), alt, null, heute).min())
        assertTrue(Rhythmus.geplanteTage(YearMonth.of(2026, 11), l, null, heute).isEmpty())
    }
}
