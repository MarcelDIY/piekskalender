package de.marceldiy.meditagebuch.domain

import java.time.LocalDate

/**
 * „Heute nicht mehr erinnern“ (ab 0.2.1): unterdrückt nur die Erinnerungen des laufenden Tages.
 * Fälligkeit, Status, Kalender, Vorrat und Statistik bleiben unberührt – gespeichert wird nur das Datum
 * ([Einstellungen.ausgesetztAm]). Ein Datum, das nicht heute ist, ist wirkungslos.
 */
object HeuteNicht {
    /** Knopf/Aktion sinnvoll: heute fällig oder überfällig und noch nicht eingetragen. */
    fun knopfZeigen(status: TagesStatus): Boolean =
        status is TagesStatus.HeuteFaellig || status is TagesStatus.Ueberfaellig

    /** Wirkt nur am gespeicherten Tag selbst. */
    fun aktiv(ausgesetztAm: LocalDate?, heute: LocalDate): Boolean = ausgesetztAm != null && ausgesetztAm == heute

    /**
     * Darf die Aktion den Tag setzen? Nur wenn das Datum der Benachrichtigung bzw. der angezeigten Karte
     * ([alarmDatum]) heute ist (Mitternacht-Schutz) und heute fällig/überfällig ohne Eintrag ist.
     * Sonst (Test-Erinnerung ohne Datum, Aktion vom Vortag, nicht fälliger Tag) nur Benachrichtigung schließen.
     */
    fun setzenErlaubt(alarmDatum: LocalDate?, heute: LocalDate, status: TagesStatus): Boolean =
        alarmDatum != null && alarmDatum == heute && knopfZeigen(status)

    /** Ein Eintrag für heute löscht den gespeicherten Tag. */
    fun nachEintragLoeschen(ausgesetztAm: LocalDate?, eintragDatum: LocalDate, heute: LocalDate): Boolean =
        ausgesetztAm != null && eintragDatum == heute
}
