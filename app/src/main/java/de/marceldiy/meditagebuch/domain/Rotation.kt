package de.marceldiy.meditagebuch.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Vorschlag(val bereich: String, val stelle: Int)

enum class KachelZustand { MEIDEN, FRISCH, RUHT, OK }

/**
 * Stellen-Rotation nach dem eigenen Plan der Nutzerin / des Nutzers:
 * - reihum durch die aktiven Bereiche in der eingestellten Reihenfolge (Vorlage: [Bereiche.IDS]),
 * - im Bereich die nächste Nummer nach der zuletzt benutzten (6 → 1), gemiedene überspringen.
 * Alle Funktionen erwarten beliebig sortierte Einträge und sortieren selbst chronologisch.
 */
object Rotation {

    fun letzterImBereich(eintraege: List<Eintrag>, bereich: String): Eintrag? =
        eintraege.filter { it.bereich == bereich }.maxWithOrNull(EINTRAG_ORDNUNG)

    fun letzteNutzung(eintraege: List<Eintrag>, bereich: String, stelle: Int): Eintrag? =
        eintraege.filter { it.bereich == bereich && it.stelle == stelle }.maxWithOrNull(EINTRAG_ORDNUNG)

    /** Nächste Stelle im Bereich oder null, wenn alle 6 gemieden sind. */
    fun besteStelle(bereich: String, eintraege: List<Eintrag>, meiden: Set<StelleId>): Int? {
        val letzter = letzterImBereich(eintraege, bereich)
        val start = if (letzter != null) letzter.stelle + 1 else 0
        for (k in 0 until 6) {
            val i = (start + k) % 6
            if (StelleId(bereich, i) !in meiden) return i
        }
        return null
    }

    /** Nächster Bereich reihum ab dem Bereich des letzten Eintrags; null = keine Stelle frei. */
    fun naechsterBereich(
        eintraege: List<Eintrag>, meiden: Set<StelleId>, ausgeschlossen: Set<String>, reihenfolge: List<String> = Bereiche.IDS,
    ): String? {
        val ids = reihenfolge
        val letzter = eintraege.maxWithOrNull(EINTRAG_ORDNUNG)
        val start = if (letzter != null) ids.indexOf(letzter.bereich) else -1
        for (k in 1..ids.size) {
            val b = ids[Math.floorMod(start + k, ids.size)]
            if (b !in ausgeschlossen && besteStelle(b, eintraege, meiden) != null) return b
        }
        return null
    }

    /** Nächste Stelle laut Plan oder null, wenn keine frei ist. */
    fun vorschlag(
        eintraege: List<Eintrag>, meiden: Set<StelleId>, ausgeschlossen: Set<String>, reihenfolge: List<String> = Bereiche.IDS,
    ): Vorschlag? {
        val b = naechsterBereich(eintraege, meiden, ausgeschlossen, reihenfolge) ?: return null
        return Vorschlag(b, besteStelle(b, eintraege, meiden)!!)
    }

    /**
     * Vorauswahl im Eintragen-Blatt: Vorgabe (z. B. aus der Körperkarte) vor Plan. Ohne Plan-Anzeige gibt es
     * keine Vorauswahl (null), die Stelle wählt man selbst. Mit Plan, aber ohne freie Stelle: erster aktiver
     * Bereich der Reihenfolge, damit das Blatt nicht leer startet.
     */
    fun startAuswahl(
        vorgabe: StelleId?, planAn: Boolean, eintraege: List<Eintrag>, meiden: Set<StelleId>,
        ausgeschlossen: Set<String>, reihenfolge: List<String> = Bereiche.IDS,
    ): StelleId? {
        if (vorgabe != null) return vorgabe
        if (!planAn) return null
        vorschlag(eintraege, meiden, ausgeschlossen, reihenfolge)?.let { return StelleId(it.bereich, it.stelle) }
        val b = reihenfolge.firstOrNull { it !in ausgeschlossen } ?: Bereiche.IDS.first()
        return StelleId(b, besteStelle(b, eintraege, meiden) ?: 0)
    }

    /** Farbe einer Kachel: meiden > ≤ 14 Tage frisch > ≤ 42 Tage ruht > sonst/nie ok. */
    fun kachelZustand(bereich: String, stelle: Int, eintraege: List<Eintrag>, meiden: Set<StelleId>, heute: LocalDate): KachelZustand {
        if (StelleId(bereich, stelle) in meiden) return KachelZustand.MEIDEN
        val e = letzteNutzung(eintraege, bereich, stelle) ?: return KachelZustand.OK
        val t = ChronoUnit.DAYS.between(e.datum, heute)
        return when {
            t <= 14 -> KachelZustand.FRISCH
            t <= 42 -> KachelZustand.RUHT
            else -> KachelZustand.OK
        }
    }

    /** Ausschließen: mindestens 1 Bereich bleibt aktiv. Liefert die neue Menge oder null (abgelehnt). */
    fun umschalten(ausgeschlossen: Set<String>, bereich: String): Set<String>? = when {
        bereich in ausgeschlossen -> ausgeschlossen - bereich
        ausgeschlossen.size >= Bereiche.IDS.size - 1 -> null
        else -> ausgeschlossen + bereich
    }
}
