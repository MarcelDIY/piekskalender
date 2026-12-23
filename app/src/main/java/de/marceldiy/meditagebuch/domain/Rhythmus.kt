package de.marceldiy.meditagebuch.domain

import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

enum class AlarmTyp { VORAB, HAUPT }

data class Alarm(val typ: AlarmTyp, val zeitpunkt: ZonedDateTime)

/** Lage des heutigen Tages im Rhythmus. */
sealed interface TagesStatus {
    /** Noch keine Daten (weder Eintrag noch Anker). */
    data object Unbekannt : TagesStatus
    data object HeuteFaellig : TagesStatus
    data class Ueberfaellig(val tageSeitFaellig: Long, val tageSeitEintrag: Long?) : TagesStatus
    data class Erledigt(val eintrag: Eintrag, val naechster: LocalDate) : TagesStatus
    data class Naechster(val datum: LocalDate) : TagesStatus
}

/**
 * Rhythmus „alle N Tage“ (N = [Einstellungen.rhythmusTage], Standard 2): fällig = letzter Eintrag + N Tage,
 * ohne Einträge der Anker. Wird verspätet oder an einem Nicht-Fälligkeitstag gespritzt, rechnet sich der Plan
 * ab diesem Eintrag neu.
 */
object Rhythmus {
    const val STANDARD_TAGE = 2
    const val MIN_TAGE = 1
    const val MAX_TAGE = 14

    /** Anzeige des Rhythmus, z. B. „Jeden Tag“, „Jeden 2. Tag“, „Alle 7 Tage“. */
    fun text(tage: Int): String = when (tage) {
        1 -> "Jeden Tag"
        2 -> "Jeden 2. Tag"
        else -> "Alle $tage Tage"
    }

    fun letzter(eintraege: List<Eintrag>): Eintrag? = eintraege.maxWithOrNull(EINTRAG_ORDNUNG)

    fun faellig(eintraege: List<Eintrag>, anker: LocalDate?, tage: Int = STANDARD_TAGE): LocalDate? =
        letzter(eintraege)?.datum?.plusDays(tage.toLong()) ?: anker

    fun status(eintraege: List<Eintrag>, anker: LocalDate?, heute: LocalDate, tage: Int = STANDARD_TAGE): TagesStatus {
        val f = faellig(eintraege, anker, tage) ?: return TagesStatus.Unbekannt
        val heutiger = eintraege.filter { it.datum == heute }.maxWithOrNull(EINTRAG_ORDNUNG)
        if (heutiger != null) return TagesStatus.Erledigt(heutiger, f)
        return when {
            f == heute -> TagesStatus.HeuteFaellig
            f.isBefore(heute) -> TagesStatus.Ueberfaellig(
                ChronoUnit.DAYS.between(f, heute),
                letzter(eintraege)?.let { ChronoUnit.DAYS.between(it.datum, heute) },
            )
            else -> TagesStatus.Naechster(f)
        }
    }

    /** Nächster Tag, an dem gespritzt werden soll (bei Überfälligkeit: heute). */
    fun naechsterTag(eintraege: List<Eintrag>, anker: LocalDate?, heute: LocalDate, tage: Int = STANDARD_TAGE): LocalDate? {
        val f = faellig(eintraege, anker, tage) ?: return null
        return if (f.isBefore(heute)) heute else f
    }

    /** „geplant“-Tage im Monat: ab dem nächsten Tag (siehe [naechsterTag]) alle N Tage. */
    fun geplanteTage(monat: YearMonth, eintraege: List<Eintrag>, anker: LocalDate?, heute: LocalDate, tage: Int = STANDARD_TAGE): Set<LocalDate> {
        var d = naechsterTag(eintraege, anker, heute, tage) ?: return emptySet()
        val ende = monat.atEndOfMonth()
        val ergebnis = mutableSetOf<LocalDate>()
        while (!d.isAfter(ende)) {
            if (YearMonth.from(d) == monat) ergebnis.add(d)
            d = d.plusDays(tage.toLong())
        }
        return ergebnis
    }

    /**
     * Nächste Alarme ab jetzt (nur der nächste Zyklus; nach jedem Auslösen wird neu geplant).
     * Haupt-Erinnerung am Fälligkeitstag zur Uhrzeit; ist sie heute schon vorbei und noch kein Eintrag da,
     * kommt sie täglich wieder. Gerechnet als Ortszeit in der Zone von [jetzt] (Zeitumstellung!).
     * „Heute nicht mehr erinnern“ ([Einstellungen.ausgesetztAm] == heute, kein Eintrag heute): frühestens ab morgen.
     */
    fun naechsteAlarme(jetzt: ZonedDateTime, eintraege: List<Eintrag>, einst: Einstellungen): List<Alarm> {
        val heute = jetzt.toLocalDate()
        var tag = naechsterTag(eintraege, einst.anker, heute, einst.rhythmusTage) ?: return emptyList()
        val heuteGesperrt = HeuteNicht.aktiv(einst.ausgesetztAm, heute) && eintraege.none { it.datum == heute }
        if (heuteGesperrt && !tag.isAfter(heute)) tag = heute.plusDays(1)
        var haupt = ZonedDateTime.of(tag, einst.uhrzeit, jetzt.zone)
        while (!haupt.isAfter(jetzt)) {
            tag = tag.plusDays(1)
            haupt = ZonedDateTime.of(tag, einst.uhrzeit, jetzt.zone)
        }
        val alarme = mutableListOf<Alarm>()
        if (einst.vorab) {
            val vorab = haupt.minus(Duration.ofMinutes(Einstellungen.VORAB_MINUTEN))
            if (vorab.isAfter(jetzt) && !(heuteGesperrt && vorab.toLocalDate() == heute)) alarme.add(Alarm(AlarmTyp.VORAB, vorab))
        }
        alarme.add(Alarm(AlarmTyp.HAUPT, haupt))
        return alarme
    }
}
