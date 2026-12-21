package de.marceldiy.meditagebuch.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class RotationTest {
    private val t0 = LocalDate.of(2026, 1, 1)
    private fun e(tag: Int, bereich: String, stelle: Int, id: Long = tag.toLong()) =
        Eintrag(id, t0.plusDays(tag.toLong()), LocalTime.of(20, 0), bereich, stelle)

    /** Hängt n Einträge an, jeweils nach dem Vorschlag. */
    private fun folge(start: List<Eintrag>, n: Int, meiden: Set<StelleId> = emptySet(), aus: Set<String> = emptySet()): List<Eintrag> {
        val l = start.toMutableList()
        repeat(n) {
            val v = Rotation.vorschlag(l, meiden, aus)!!
            l.add(e(l.size * 2, v.bereich, v.stelle, l.size.toLong() + 1))
        }
        return l
    }

    @Test fun leereHistorie_beginntBeiOberarmRechtsStelle1() {
        assertEquals(Vorschlag("oa-r", 0), Rotation.vorschlag(emptyList(), emptySet(), emptySet()))
    }

    @Test fun sechzehnEintraege_jederBereichZweimal_Nummern1dann2() {
        val l = folge(emptyList(), 16)
        Bereiche.IDS.forEach { b -> assertEquals(2, l.count { it.bereich == b }) }
        assertEquals(Bereiche.IDS, l.take(8).map { it.bereich })
        assertEquals(List(8) { 0 }, l.take(8).map { it.stelle })
        assertEquals(List(8) { 1 }, l.drop(8).map { it.stelle })
    }

    @Test fun umlauf_6nach1() {
        val l = listOf(e(0, "oa-r", 5))
        assertEquals(0, Rotation.besteStelle("oa-r", l, emptySet()))
    }

    @Test fun gemiedeneStelle_wirdUebersprungen() {
        val l = listOf(e(0, "oa-r", 0))
        assertEquals(2, Rotation.besteStelle("oa-r", l, setOf(StelleId("oa-r", 1))))
    }

    @Test fun ganzGemiedenerBereich_wirdUebersprungen() {
        val meiden = (0..5).map { StelleId("oa-l", it) }.toSet()
        val l = listOf(e(0, "oa-r", 0))
        assertNull(Rotation.besteStelle("oa-l", l, meiden))
        assertEquals(Vorschlag("ba-r", 0), Rotation.vorschlag(l, meiden, emptySet()))
    }

    @Test fun ausgeschlosseneBereiche_werdenUebersprungen() {
        val l = listOf(e(0, "oa-r", 0))
        assertEquals("ba-r", Rotation.naechsterBereich(l, emptySet(), setOf("oa-l")))
        // Beide Arme ausgeschlossen, Start ohne Einträge → Bauch rechts
        assertEquals("ba-r", Rotation.naechsterBereich(emptyList(), emptySet(), setOf("oa-r", "oa-l")))
    }

    @Test fun allesGemiedenOderAusgeschlossen_keinVorschlag() {
        val meiden = Bereiche.IDS.flatMap { b -> (0..5).map { StelleId(b, it) } }.toSet()
        assertNull(Rotation.vorschlag(emptyList(), meiden, emptySet()))
        val teil = (0..5).map { StelleId("os-l", it) }.toSet()
        assertNull(Rotation.vorschlag(emptyList(), teil, Bereiche.IDS.toSet() - "os-l"))
    }

    @Test fun korrigierterEintrag_wirktAufNaechstenVorschlag() {
        val l = listOf(e(0, "oa-r", 0))
        assertEquals("oa-l", Rotation.vorschlag(l, emptySet(), emptySet())!!.bereich)
        val korrigiert = listOf(l[0].copy(bereich = "os-r", stelle = 3))
        assertEquals(Vorschlag("os-l", 0), Rotation.vorschlag(korrigiert, emptySet(), emptySet()))
        // im korrigierten Bereich geht es nach Stelle 4 mit 5 weiter
        assertEquals(4, Rotation.besteStelle("os-r", korrigiert, emptySet()))
    }

    @Test fun nachgetragenerEintrag_zaehltChronologisch() {
        // Eintrag für gestern nachgetragen (höhere ID, älteres Datum) bestimmt nicht den nächsten Bereich
        val l = listOf(e(4, "ba-r", 0, id = 1), e(2, "oa-l", 0, id = 2))
        assertEquals("ba-l", Rotation.naechsterBereich(l, emptySet(), emptySet()))
    }

    /** Abgleich mit dem Beispielverlauf des Mockups (60 Einträge, Z. 636–655). */
    @Test fun mockupBeispielverlauf_ergibtDieselbenStellen() {
        val l = mutableListOf<Eintrag>()
        for (j in 0 until 60) {
            val b = Bereiche.IDS[(j + 7) % 8]
            val s = Rotation.besteStelle(b, l, emptySet())!!
            l.add(e(j * 2, b, s, j.toLong() + 1))
        }
        // Ab dem 2. Eintrag ist die Mockup-Folge genau die Rotation
        val ausRotation = folge(listOf(l[0]), 59)
        assertEquals(l.map { it.bereich to it.stelle }, ausRotation.map { it.bereich to it.stelle })
        // Letzter Eintrag: Bauch rechts, Stelle 2 (8. Nutzung des Bereichs)
        assertEquals("ba-r" to 1, l.last().bereich to l.last().stelle)
        // Mockup meidet die zuletzt genutzte Stelle Oberschenkel rechts; Vorschlag „heute“ = Bauch links, Stelle 2
        val osr = Rotation.letzterImBereich(l, "os-r")!!
        val meiden = setOf(StelleId("os-r", osr.stelle))
        assertEquals(Vorschlag("ba-l", 1), Rotation.vorschlag(l, meiden, emptySet()))
    }

    @Test fun kachelZustand_grenzen() {
        val heute = t0.plusDays(100)
        val l = listOf(
            Eintrag(1, heute.minusDays(14), LocalTime.NOON, "oa-r", 0),
            Eintrag(2, heute.minusDays(15), LocalTime.NOON, "oa-r", 1),
            Eintrag(3, heute.minusDays(42), LocalTime.NOON, "oa-r", 2),
            Eintrag(4, heute.minusDays(43), LocalTime.NOON, "oa-r", 3),
        )
        val m = setOf(StelleId("oa-r", 0))
        assertEquals(KachelZustand.MEIDEN, Rotation.kachelZustand("oa-r", 0, l, m, heute))
        assertEquals(KachelZustand.FRISCH, Rotation.kachelZustand("oa-r", 0, l, emptySet(), heute))
        assertEquals(KachelZustand.RUHT, Rotation.kachelZustand("oa-r", 1, l, m, heute))
        assertEquals(KachelZustand.RUHT, Rotation.kachelZustand("oa-r", 2, l, m, heute))
        assertEquals(KachelZustand.OK, Rotation.kachelZustand("oa-r", 3, l, m, heute))
        assertEquals(KachelZustand.OK, Rotation.kachelZustand("oa-r", 4, l, m, heute))
    }

    @Test fun ausschliessen_mindestensEinBereichBleibt() {
        var aus = emptySet<String>()
        Bereiche.IDS.dropLast(1).forEach { aus = Rotation.umschalten(aus, it)!! }
        assertEquals(7, aus.size)
        assertNull(Rotation.umschalten(aus, Bereiche.IDS.last()))
        assertEquals(6, Rotation.umschalten(aus, "oa-r")!!.size)
    }

    @Test fun geometrie_kachelnummernUndTreffer() {
        val b = Bereiche.von("os-r")
        assertEquals(6, b.zellen.size)
        // Raster: oben links = Nummer 1, unten rechts = Nummer 2
        val oL = Geometrie.mitte(b.zellen[0])
        val uR = Geometrie.mitte(b.zellen[1])
        assertTrue(oL.y < uR.y && oL.x < uR.x)
        assertTrue(Geometrie.enthaelt(b.zellen[0], oL))
        assertTrue(!Geometrie.enthaelt(b.zellen[1], oL))
        Bereiche.ALLE.forEach { ber -> ber.zellen.forEach { assertTrue(Geometrie.enthaelt(it, Geometrie.mitte(it))) } }
    }
}
