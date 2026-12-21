package de.marceldiy.meditagebuch.domain

import kotlin.math.cos
import kotlin.math.sin

/** Punkt in der viewBox 300×450 der Körperzeichnung. */
data class Punkt(val x: Float, val y: Float)

enum class Ansicht { VORNE, HINTEN }

/** Injektionsbereich mit 6 Kacheln (Index 0–5 = Nummer 1–6) als Polygone. */
data class Bereich(
    val id: String,
    val name: String,
    val kurz: String,
    val ansicht: Ansicht,
    val zellen: List<List<Punkt>>,
)

object Geometrie {
    /** Raster 3 Zeilen × 2 Spalten: oben 1|4, Mitte 3|6, unten 5|2. */
    val NUMMER = listOf(listOf(1, 4), listOf(3, 6), listOf(5, 2))

    private fun zellen(fn: (Int, Int) -> List<Punkt>): List<List<Punkt>> {
        val z = arrayOfNulls<List<Punkt>>(6)
        NUMMER.forEachIndexed { i, reihe -> reihe.forEachIndexed { j, n -> z[n - 1] = fn(i, j) } }
        return z.map { it!! }
    }

    private fun lerp(a: Punkt, b: Punkt, t: Float) = Punkt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    fun viereck(oL: Punkt, oR: Punkt, uL: Punkt, uR: Punkt): List<List<Punkt>> {
        fun p(u: Float, v: Float) = lerp(lerp(oL, oR, u), lerp(uL, uR, u), v)
        return zellen { i, j ->
            listOf(p(j / 2f, i / 3f), p((j + 1) / 2f, i / 3f), p((j + 1) / 2f, (i + 1) / 3f), p(j / 2f, (i + 1) / 3f))
        }
    }

    /** Bauch: Ringsegmente um den Nabel; aussenLinks = äußere Spalte liegt links im Bild. */
    fun faecher(cx: Float, cy: Float, r0: Float, r2: Float, aOben: Float, aUnten: Float, aussenLinks: Boolean): List<List<Punkt>> {
        val r1 = (r0 + r2) / 2
        fun pt(r: Float, a: Float): Punkt {
            val rad = Math.toRadians(a.toDouble())
            return Punkt((cx + r * cos(rad)).toFloat(), (cy + r * sin(rad)).toFloat())
        }
        return zellen { i, j ->
            val a0 = aOben + (aUnten - aOben) * i / 3f
            val a1 = aOben + (aUnten - aOben) * (i + 1) / 3f
            val aussen = if (aussenLinks) j == 0 else j == 1
            val (ri, ra) = if (aussen) r1 to r2 else r0 to r1
            val poly = mutableListOf<Punkt>()
            for (k in 0..6) poly.add(pt(ra, a0 + (a1 - a0) * k / 6f))
            for (k in 6 downTo 0) poly.add(pt(ri, a0 + (a1 - a0) * k / 6f))
            poly
        }
    }

    fun mitte(poly: List<Punkt>) = Punkt(poly.map { it.x }.average().toFloat(), poly.map { it.y }.average().toFloat())

    /** Punkt-im-Polygon (Strahlverfahren). */
    fun enthaelt(poly: List<Punkt>, p: Punkt): Boolean {
        var drin = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) drin = !drin
            j = i
        }
        return drin
    }

    /** Ausschnitt um einen Bereich mit Seitenverhältnis verh (Breite/Höhe): x, y, w, h. */
    fun ausschnitt(bereich: Bereich, rand: Float, verh: Float): FloatArray {
        val ps = bereich.zellen.flatten()
        if (ps.isEmpty()) return floatArrayOf(0f, 0f, 300f, 450f)
        var x0 = ps.minOf { it.x } - rand
        val x1 = ps.maxOf { it.x } + rand
        var y0 = ps.minOf { it.y } - rand
        val y1 = ps.maxOf { it.y } + rand
        var w = x1 - x0
        var h = y1 - y0
        if (w / h < verh) {
            val nw = h * verh; x0 -= (nw - w) / 2; w = nw
        } else {
            val nh = w / verh; y0 -= (nh - h) / 2; h = nh
        }
        return floatArrayOf(x0, y0, w, h)
    }

    // Körperumriss (eigene SVG-Pfade, viewBox 300×450)
    const val KOERPER_VORNE = "M72 0 C70 50 82 80 80 110 C76 150 58 180 56 220 C54 290 66 350 70 450 L140 450 C140 360 146 290 150 246 C154 290 160 360 160 450 L230 450 C234 350 246 290 244 220 C242 180 224 150 220 110 C218 80 230 50 228 0 Z"
    const val LINIEN_VORNE = "M84 194 Q118 224 146 242 M216 194 Q182 224 154 242 M92 430 q13 7 26 0 M182 430 q13 7 26 0"
    const val KOERPER_HINTEN = "M124 0 L176 0 L178 26 Q226 34 244 58 L230 130 Q222 190 226 236 Q244 300 246 450 L54 450 Q56 300 74 236 Q78 190 70 130 L56 58 Q74 34 122 26 Z"
    const val ARM_LINKS_BILD = "M50 60 Q24 70 20 110 L18 262 Q40 274 64 262 L68 120 Q66 80 50 60 Z"
    const val ARM_RECHTS_BILD = "M250 60 Q276 70 280 110 L282 262 Q260 274 236 262 L232 120 Q234 80 250 60 Z"
    const val LINIEN_HINTEN = "M150 34 V226 M150 352 V450 M30 252 q12 6 24 0 M246 252 q12 6 24 0"
    val NABEL = Punkt(150f, 100f)
}

object Bereiche {
    private fun p(x: Int, y: Int) = Punkt(x.toFloat(), y.toFloat())

    /** Reihenfolge = Vorlage für den Plan (Schema vieler Packungsbeilagen); in den Einstellungen änderbar. */
    val ALLE: List<Bereich> = listOf(
        Bereich("oa-r", "Oberarm rechts", "Oberarm re.", Ansicht.HINTEN, Geometrie.viereck(p(239, 120), p(275, 120), p(239, 214), p(277, 214))),
        Bereich("oa-l", "Oberarm links", "Oberarm li.", Ansicht.HINTEN, Geometrie.viereck(p(25, 120), p(61, 120), p(23, 214), p(61, 214))),
        Bereich("ba-r", "Bauch rechts", "Bauch re.", Ansicht.VORNE, Geometrie.faecher(150f, 100f, 20f, 64f, 235f, 125f, true)),
        Bereich("ba-l", "Bauch links", "Bauch li.", Ansicht.VORNE, Geometrie.faecher(150f, 100f, 20f, 64f, -55f, 55f, false)),
        Bereich("os-r", "Oberschenkel rechts", "Oberschenkel re.", Ansicht.VORNE, Geometrie.viereck(p(70, 262), p(126, 262), p(78, 372), p(132, 372))),
        Bereich("os-l", "Oberschenkel links", "Oberschenkel li.", Ansicht.VORNE, Geometrie.viereck(p(174, 262), p(230, 262), p(168, 372), p(222, 372))),
        Bereich("gs-r", "Gesäß rechts", "Gesäß re.", Ansicht.HINTEN, Geometrie.viereck(p(164, 306), p(210, 290), p(172, 370), p(220, 376))),
        Bereich("gs-l", "Gesäß links", "Gesäß li.", Ansicht.HINTEN, Geometrie.viereck(p(90, 290), p(136, 306), p(80, 376), p(128, 370))),
    )
    val IDS = ALLE.map { it.id }
    private val NACH_ID = ALLE.associateBy { it.id }

    /** Bereich zur ID; bei unbekannter ID (beschädigte/fremde Daten) ein leerer Platzhalter „unbekannt“ statt Absturz. */
    fun von(id: String): Bereich = NACH_ID[id] ?: Bereich(id, "unbekannt ($id)", "unbekannt", Ansicht.VORNE, emptyList())
    fun gibt(id: String) = id in NACH_ID

    /**
     * Gespeicherte Plan-Reihenfolge („oa-r,oa-l,…“) lesen: unbekannte und doppelte IDs fallen weg,
     * fehlende Bereiche kommen in Vorlagen-Reihenfolge hinten dran. Leer/null = Vorlage.
     */
    fun reihenfolge(text: String?): List<String> {
        val gelesen = text.orEmpty().split(',').map { it.trim() }.filter { gibt(it) }.distinct()
        return gelesen + IDS.filter { it !in gelesen }
    }

    /** Bereich in der Reihenfolge um eine Position verschieben (richtung −1 = nach oben, +1 = nach unten). */
    fun verschieben(reihenfolge: List<String>, id: String, richtung: Int): List<String> {
        val i = reihenfolge.indexOf(id)
        val j = i + richtung
        if (i < 0 || j !in reihenfolge.indices) return reihenfolge
        return reihenfolge.toMutableList().also { it[i] = it[j]; it[j] = id }
    }

    /** Gruppen für die Einstellungen: Anzeigename + Präfix. */
    val GRUPPEN = listOf("Oberarm" to "oa", "Bauch" to "ba", "Oberschenkel" to "os", "Gesäß" to "gs")

    fun stelleText(bereich: String, stelle: Int) = "${von(bereich).name} · Stelle ${stelle + 1}"
}
