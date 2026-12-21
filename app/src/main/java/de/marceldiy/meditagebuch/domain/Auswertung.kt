package de.marceldiy.meditagebuch.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Einträge im Fenster (ist) und geplante Tage im Fenster (soll). */
data class Bilanz(val ist: Int, val soll: Int)

object Statistik {
    /**
     * Serie: Einträge in Folge ohne Lücke (Abstand ≤ N Tage), vom neuesten rückwärts; jeder Tag zählt einmal.
     * tage = Rhythmus N.
     */
    fun serie(eintraege: List<Eintrag>, tage: Int = Rhythmus.STANDARD_TAGE): Int {
        val daten = eintraege.map { it.datum }.distinct().sorted()
        if (daten.isEmpty()) return 0
        var n = 1
        for (i in daten.size - 1 downTo 1) {
            if (ChronoUnit.DAYS.between(daten[i - 1], daten[i]) <= tage) n++ else break
        }
        return n
    }

    /**
     * Bilanz der letzten 30 Tage. Fenster = heute−29 … heute.
     * Ist = Einträge im Fenster. Soll = Fälligkeitstage im Fenster (siehe [sollTage]),
     * heute nur, wenn heute schon eingetragen ist.
     */
    fun bilanz30(eintraege: List<Eintrag>, heute: LocalDate, tage: Int = Rhythmus.STANDARD_TAGE): Bilanz {
        val start = heute.minusDays(29)
        val ist = eintraege.count { !it.datum.isBefore(start) && !it.datum.isAfter(heute) }
        val ende = if (eintraege.any { it.datum == heute }) heute else heute.minusDays(1)
        return Bilanz(ist, sollTage(eintraege, start, ende, tage))
    }

    /**
     * Fälligkeitstage im Zeitraum von…bis nach dem tatsächlichen Verlauf (Rhythmus N = tage):
     * jeder Eintrag zählt als erfüllter Fälligkeitstag; dazu kommen ausgelassene Tage –
     * zwischen zwei Einträgen mit g Tagen Abstand floor(g/N)−1 (verspätet ≠ ausgelassen),
     * nach dem letzten Eintrag letzter+N, +2N … bis „bis“. Vor dem ersten Eintrag zählt nichts.
     */
    fun sollTage(eintraege: List<Eintrag>, von: LocalDate, bis: LocalDate, tage: Int = Rhythmus.STANDARD_TAGE): Int {
        val daten = eintraege.map { it.datum }.distinct().sorted()
        if (daten.isEmpty() || bis.isBefore(von)) return 0
        val n = tage.toLong()
        fun drin(d: LocalDate) = !d.isBefore(von) && !d.isAfter(bis)
        var soll = daten.count(::drin)
        for (i in 0 until daten.size - 1) {
            val g = ChronoUnit.DAYS.between(daten[i], daten[i + 1])
            for (k in 1 until g / n) if (drin(daten[i].plusDays(n * k))) soll++
        }
        var d = daten.last().plusDays(n)
        while (!d.isAfter(bis)) { if (drin(d)) soll++; d = d.plusDays(n) }
        return soll
    }
}

data class PackungsStand(val packung: Packung, val uebrig: Int)

data class VorratStand(
    val rest: Int,
    val bis: LocalDate?,
    val tage: Long,
    val knapp: Boolean,
    val verbraucht: Int,
    val packungen: List<PackungsStand>,
)

object Vorrat {
    /**
     * rest = Σ Inhalt − (Einträge + Verworfene ab frühestem Packungsstart), nicht unter 0.
     * Reichweite ab dem nächsten Fälligkeitstag, jede Einheit = N Tage (tage). null = keine Packung erfasst.
     */
    fun berechne(
        packungen: List<Packung>,
        eintraege: List<Eintrag>,
        verworfen: List<Verworfen>,
        naechsterTag: LocalDate?,
        heute: LocalDate,
        warnTage: Int,
        tage: Int = Rhythmus.STANDARD_TAGE,
    ): VorratStand? {
        if (packungen.isEmpty()) return null
        val start = packungen.minOf { it.start }
        val gesamt = packungen.sumOf { it.inhalt }
        val verbraucht = eintraege.count { !it.datum.isBefore(start) } + verworfen.count { !it.datum.isBefore(start) }
        val rest = maxOf(0, gesamt - verbraucht)
        val erster = naechsterTag ?: heute
        val bis = if (rest > 0) erster.plusDays((rest - 1).toLong() * tage) else null
        val tage = if (bis != null) ChronoUnit.DAYS.between(heute, bis) else 0L
        // Älteste Packung wird zuerst verbraucht
        var weg = verbraucht
        val stand = packungen.sortedWith(compareBy<Packung>({ it.start }, { it.id })).map { p ->
            val ab = minOf(p.inhalt, weg)
            weg -= ab
            PackungsStand(p, p.inhalt - ab)
        }
        return VorratStand(rest, bis, tage, tage < warnTage, verbraucht, stand)
    }

    const val MIN_INHALT = 1
    const val MAX_INHALT = 200
    /** Höchstens so viele Packungsgrößen als Schnellwahl. */
    const val MAX_SCHNELLWAHL = 3

    fun inhaltGueltig(n: Int?) = n != null && n in MIN_INHALT..MAX_INHALT

    /**
     * Packungsgrößen aus Freitext („14, 42“): Komma, Semikolon oder Leerzeichen trennen, doppelte fallen weg.
     * Leer = keine Schnellwahl. null = ungültig (keine Zahl, außerhalb 1–200 oder mehr als 3 Werte).
     */
    fun groessenAusText(text: String): List<Int>? {
        val teile = text.split(',', ';', ' ').map { it.trim() }.filter { it.isNotEmpty() }
        val zahlen = teile.map { it.toIntOrNull() ?: return null }
        if (zahlen.any { !inhaltGueltig(it) }) return null
        val ohneDoppelte = zahlen.distinct()
        return if (ohneDoppelte.size > MAX_SCHNELLWAHL) null else ohneDoppelte
    }
}

/** Nachtragen: Datumswahl, Überfällig-Frage, weicher Hinweis bei zu dichtem Abstand. */
object Nachtragen {
    enum class DatumChip(val label: String, val tageZurueck: Long?) {
        HEUTE("Heute", 0), GESTERN("Gestern", 1), VORGESTERN("Vorgestern", 2), DATUM("Datum…", null)
    }

    fun datumFuer(chip: DatumChip, heute: LocalDate, gewaehlt: LocalDate? = null): LocalDate =
        chip.tageZurueck?.let { heute.minusDays(it) } ?: requireNotNull(gewaehlt) { "Datum fehlt" }

    fun chipFuer(datum: LocalDate, heute: LocalDate): DatumChip =
        DatumChip.entries.firstOrNull { it.tageZurueck != null && heute.minusDays(it.tageZurueck) == datum } ?: DatumChip.DATUM

    /** Frage bei Überfälligkeit oder null. */
    fun ueberfaelligFrage(status: TagesStatus): String? {
        if (status !is TagesStatus.Ueberfaellig) return null
        val t = status.tageSeitEintrag ?: return "Noch kein Eintrag. Schon erledigt?"
        return "Seit $t ${if (t == 1L) "Tag" else "Tagen"} kein Eintrag. Schon erledigt?"
    }

    /**
     * Weicher Hinweis ohne Wertung, wenn der neue Eintrag näher als der Rhythmus N (tage) am letzten Eintrag davor
     * (gleicher Tag eingeschlossen) oder am nächsten späteren Eintrag liegt. Bei N = 2 wie bisher: ≤ 1 Tag.
     * ohneId = Eintrag, der gerade bearbeitet wird.
     */
    fun zuDichtHinweis(eintraege: List<Eintrag>, datum: LocalDate, ohneId: Long? = null, tage: Int = Rhythmus.STANDARD_TAGE): String? {
        val andere = eintraege.filter { it.id != ohneId }
        val vorher = andere.filter { !it.datum.isAfter(datum) }.maxWithOrNull(EINTRAG_ORDNUNG)
        if (vorher != null) {
            val abstand = ChronoUnit.DAYS.between(vorher.datum, datum)
            if (abstand == 0L) return "Für diesen Tag gibt es schon einen Eintrag."
            if (abstand < tage) return "Der letzte Eintrag ist erst ${tageText(abstand)} her."
        }
        val nachher = andere.filter { it.datum.isAfter(datum) }.minWithOrNull(EINTRAG_ORDNUNG) ?: return null
        val abstand = ChronoUnit.DAYS.between(datum, nachher.datum)
        return if (abstand < tage) "Der nächste Eintrag folgt schon ${tageText(abstand)} später." else null
    }

    private fun tageText(n: Long) = if (n == 1L) "1 Tag" else "$n Tage"

    /** Datum darf nicht in der Zukunft liegen. */
    fun datumErlaubt(datum: LocalDate, heute: LocalDate) = !datum.isAfter(heute)
}
