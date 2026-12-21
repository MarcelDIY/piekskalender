package de.marceldiy.meditagebuch.pdf

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import de.marceldiy.meditagebuch.data.Datenstand
import de.marceldiy.meditagebuch.domain.Bereiche
import de.marceldiy.meditagebuch.domain.Bericht
import de.marceldiy.meditagebuch.domain.Marke
import de.marceldiy.meditagebuch.domain.Rhythmus
import de.marceldiy.meditagebuch.domain.Zeitraum
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * PDF für die Arztpraxis (A4, mehrseitig) mit android.graphics.pdf.PdfDocument – keine Fremdbibliothek.
 * Inhalt: Zeitraum, Erstelldatum, Kennzahlen, Tabelle (Reaktion/Notiz nur bei eingeschalteter Erfassung),
 * gemiedene Stellen, Fußzeile „Eigene Aufzeichnung“.
 */
object PdfBericht {
    private const val B = 595f   // A4 in Punkt
    private const val H = 842f
    private const val RAND = 48f
    private const val ZEILE = 18f

    private fun datum(d: LocalDate) = "%02d.%02d.%d".format(d.dayOfMonth, d.monthValue, d.year)

    fun erstellen(stand: Datenstand, zeitraum: Zeitraum, heute: LocalDate, ziel: File) {
        val von = Bericht.von(zeitraum, heute, stand.eintraege)
        val bis = heute
        val rx = stand.einst.erfassungReaktion
        val nz = stand.einst.erfassungNotiz
        // Kennzahlen bis gestern, heute nur wenn schon eingetragen (wie „Letzte 30 Tage“)
        val kBis = if (stand.eintraege.any { it.datum == heute }) heute else heute.minusDays(1)
        val k = Bericht.kennzahlen(stand.eintraege, von, kBis, stand.tage)
        val kopf = Bericht.kopf(rx, nz)
        val zeilen = Bericht.zeilen(stand.eintraege, von, bis, rx, nz)
        // Spaltenbreiten (Summe = B − 2·RAND = 499)
        val breiten = when {
            rx && nz -> floatArrayOf(68f, 40f, 110f, 40f, 72f, 169f)
            rx -> floatArrayOf(80f, 50f, 170f, 60f, 139f)
            nz -> floatArrayOf(72f, 44f, 130f, 44f, 209f)
            else -> floatArrayOf(100f, 70f, 229f, 100f)
        }
        val text = Paint().apply { textSize = 10f; isAntiAlias = true; color = 0xFF000000.toInt() }
        val fett = Paint(text).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val titel = Paint(fett).apply { textSize = 16f }
        val grau = Paint(text).apply { color = 0xFF555555.toInt(); textSize = 9f }
        val linie = Paint().apply { color = 0xFFBBBBBB.toInt(); strokeWidth = 0.6f }

        val ersteKopf = 210f   // Platz für Titel + Kennzahlen auf Seite 1
        val proErste = ((H - RAND - 40f - ersteKopf - ZEILE) / ZEILE).toInt()
        val proFolge = ((H - RAND - 40f - RAND - ZEILE) / ZEILE).toInt()
        val seiten = Bericht.seiten(zeilen.size, proErste, proFolge)
        val meidenZeilen = stand.meiden.map { "${Bereiche.von(it.bereich).name}, Stelle ${it.stelle + 1}, gemieden seit ${datum(it.seit)}" }

        val doc = PdfDocument()
        try {
            seiten.forEachIndexed { sNr, bereich ->
                val seite = doc.startPage(PdfDocument.PageInfo.Builder(B.toInt(), H.toInt(), sNr + 1).create())
                val c = seite.canvas
                var y = RAND
                if (sNr == 0) {
                    c.drawText("${Marke.NAME}: Injektionsprotokoll", RAND, y + 10f, titel); y += 30f
                    if (stand.einst.medikament.isNotBlank()) { c.drawText("Medikament: ${stand.einst.medikament}", RAND, y, text); y += 15f }
                    c.drawText("Zeitraum: ${datum(von)} – ${datum(bis)}", RAND, y, text); y += 15f
                    c.drawText("Erstellt am: ${datum(heute)}, ${"%02d:%02d".format(LocalDateTime.now().hour, LocalDateTime.now().minute)} Uhr", RAND, y, text); y += 15f
                    c.drawText("Rhythmus: ${Rhythmus.text(stand.tage)} · Erinnerung ${"%02d:%02d".format(stand.einst.uhrzeit.hour, stand.einst.uhrzeit.minute)} Uhr", RAND, y, text); y += 26f
                    val werte = listOf("Injektionen" to "${k.anzahl}", "Geplant im Zeitraum" to "${k.soll}", "Lücken" to "${k.luecken}", "Aktuelle Serie" to "${k.serie}")
                    val w = (B - 2 * RAND) / 4
                    werte.forEachIndexed { i, (l, v) ->
                        c.drawText(v, RAND + i * w, y + 14f, titel)
                        c.drawText(l, RAND + i * w, y + 30f, grau)
                    }
                    y += 50f
                    if (meidenZeilen.isNotEmpty()) {
                        tabellenZeile(c, listOf("Gerade gemiedene Stellen: " + meidenZeilen.joinToString(" · ")), floatArrayOf(B - 2 * RAND + 6f), y, grau)
                    }
                    y = RAND + ersteKopf
                }
                // Tabellenkopf
                tabellenZeile(c, kopf, breiten, y, fett); y += 6f
                c.drawLine(RAND, y, B - RAND, y, linie); y += ZEILE - 4f
                if (zeilen.isEmpty()) c.drawText("Keine Einträge im Zeitraum.", RAND, y, text)
                for (i in bereich) {
                    tabellenZeile(c, zeilen[i], breiten, y, text)
                    c.drawLine(RAND, y + 6f, B - RAND, y + 6f, linie)
                    y += ZEILE
                }
                // Fußzeile
                c.drawText("Eigene Aufzeichnung mit ${Marke.NAME} · ersetzt keine ärztliche Dokumentation", RAND, H - 28f, grau)
                val sText = "Seite ${sNr + 1} von ${seiten.size}"
                c.drawText(sText, B - RAND - grau.measureText(sText), H - 28f, grau)
                doc.finishPage(seite)
            }
            ziel.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    /** Eine Tabellenzeile; zu lange Zellen werden mit „…“ gekürzt. */
    private fun tabellenZeile(c: Canvas, zellen: List<String>, breiten: FloatArray, y: Float, p: Paint) {
        var x = RAND
        zellen.forEachIndexed { i, t ->
            val max = breiten[i] - 6f
            val n = p.breakText(t, true, max, null)
            val s = if (n < t.length) t.take(maxOf(0, p.breakText(t, true, max - p.measureText("…"), null))) + "…" else t
            c.drawText(s, x, y, p)
            x += breiten[i]
        }
    }
}
