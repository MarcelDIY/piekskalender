package de.marceldiy.meditagebuch.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ExportTest {
    private val bestand = Bestand(
        eintraege = listOf(
            Eintrag(2, LocalDate.of(2026, 12, 21), LocalTime.of(20, 7), "ba-l", 1, "Rötung", "Notiz; mit \"Zeichen\""),
            Eintrag(1, LocalDate.of(2026, 12, 19), LocalTime.of(20, 2), "oa-r", 0),
        ),
        meiden = listOf(Meiden("os-r", 3, LocalDate.of(2026, 12, 10))),
        packungen = listOf(Packung(1, LocalDate.of(2026, 12, 1), 14)),
        verworfen = listOf(Verworfen(1, LocalDate.of(2026, 12, 20), "Heruntergefallen")),
        einstellungen = Einstellungen(ausgeschlossen = setOf("oa-l"), anker = LocalDate.of(2026, 12, 1)),
    )

    @Test fun csv_format() {
        val csv = Export.csv(bestand)
        assertTrue(csv.startsWith("﻿typ;datum;zeit;bereich;stelle;reaktion;notiz\r\n"))
        val zeilen = csv.removePrefix("﻿").trimEnd().split("\r\n")
        assertEquals(4, zeilen.size)
        assertEquals("injektion;2026-12-19;20:02;Oberarm rechts;1;;", zeilen[1])
        assertEquals("verworfen;2026-12-20;;;;;Heruntergefallen", zeilen[2])
        assertEquals("injektion;2026-12-21;20:07;Bauch links;2;Rötung;\"Notiz; mit \"\"Zeichen\"\"\"", zeilen[3])
    }

    @Test fun json_vollstaendigOhnePasswort() {
        val j = Export.json(bestand, LocalDateTime.of(2026, 12, 21, 20, 10, 5, 123))
        assertTrue(j.contains("\"schemaVersion\": 1"))
        assertTrue(j.contains("\"erstellt\": \"2026-12-21T20:10:05\""))
        assertTrue(j.contains("{\"datum\": \"2026-12-19\", \"zeit\": \"20:02\", \"bereich\": \"oa-r\", \"stelle\": 1, \"reaktion\": null, \"notiz\": \"\"}"))
        assertTrue(j.contains("\"notiz\": \"Notiz; mit \\\"Zeichen\\\"\""))
        assertTrue(j.contains("{\"bereich\": \"os-r\", \"stelle\": 4, \"seit\": \"2026-12-10\"}"))
        assertTrue(j.contains("{\"start\": \"2026-12-01\", \"inhalt\": 14}"))
        assertTrue(j.contains("{\"datum\": \"2026-12-20\", \"grund\": \"Heruntergefallen\"}"))
        assertTrue(j.contains("\"ausgeschlossen\": [\"oa-l\"]"))
        assertFalse(j.lowercase().contains("passwort"))
        // Chronologisch: 19.12. vor 21.12.
        assertTrue(j.indexOf("2026-12-19\", \"zeit") < j.indexOf("2026-12-21\", \"zeit"))
        // Klammern ausgeglichen (grober Struktur-Check)
        assertEquals(j.count { it == '{' }, j.count { it == '}' })
        assertEquals(j.count { it == '[' }, j.count { it == ']' })
    }

    @Test fun json_leererBestand() {
        val j = Export.json(Bestand(emptyList(), emptyList(), emptyList(), emptyList(), Einstellungen()), LocalDateTime.of(2026, 1, 1, 0, 0))
        assertTrue(j.contains("\"eintraege\": [],"))
        assertTrue(j.contains("\"anker\": null"))
    }

    @Test fun jsonString_escaping() {
        assertEquals("\"a\\\\b\\n\\u0001\"", Export.str("a\\b\n\u0001"))
    }

    // seit 0.1.2: unbekannte Bereichs-ID bricht Export/Bericht nicht ab
    @Test fun unbekannterBereich_wirdAlsUnbekanntAusgegeben() {
        assertEquals("unbekannt (xx-?)", Bereiche.von("xx-?").name)
        assertTrue(Bereiche.von("xx-?").zellen.isEmpty())
        val x = Eintrag(9, LocalDate.of(2026, 12, 21), LocalTime.of(20, 0), "xx-?", 2)
        val csv = Export.csv(bestand.copy(eintraege = listOf(x)))
        assertTrue(csv.contains("injektion;2026-12-21;20:00;unbekannt (xx-?);3;;"))
        val z = Bericht.zeilen(listOf(x), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), false, false)
        assertEquals("unbekannt (xx-?)", z.single()[2])
        assertEquals(4, Geometrie.ausschnitt(Bereiche.von("xx-?"), 10f, 1f).size)
    }
}
