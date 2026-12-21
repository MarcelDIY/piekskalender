package de.marceldiy.meditagebuch.domain

import de.marceldiy.meditagebuch.BuildConfig

/**
 * Anzeigename der App. Festgelegt an genau einer Stelle: `val anzeigename` in app/build.gradle.kts
 * (setzt auch den Namen unter dem App-Symbol). Die applicationId und das Kotlin-Paket bleiben davon unberührt.
 */
object Marke {
    val NAME: String = BuildConfig.ANZEIGENAME

    /** Präfix für Dateinamen (Exporte, Sicherung), aus dem Namen abgeleitet: „Piekskalender“ → „piekskalender“. */
    val DATEI: String = dateiname(NAME)

    fun dateiname(name: String): String =
        name.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
            .replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "tagebuch" }
}
