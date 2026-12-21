package de.marceldiy.meditagebuch.domain

/** Texte, die von Einstellungen abhängen (reines Kotlin, testbar). */
object Texte {
    const val NEUTRAL = "Injektion fällig"

    /** Titel der Erinnerung: Medikamentenname nur, wenn eingetragen und „Name zeigen“ an ist. */
    fun erinnerungTitel(e: Einstellungen): String =
        if (e.nameInBenachrichtigung && e.medikament.isNotBlank()) "Injektion fällig: ${e.medikament.trim()}" else NEUTRAL
}
