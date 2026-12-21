package de.marceldiy.meditagebuch.ui

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import de.marceldiy.meditagebuch.domain.Ansicht
import de.marceldiy.meditagebuch.domain.Bereich
import de.marceldiy.meditagebuch.domain.Geometrie
import de.marceldiy.meditagebuch.domain.KachelZustand
import de.marceldiy.meditagebuch.domain.Punkt
import de.marceldiy.meditagebuch.domain.StelleId

private fun svgPfad(d: String): Path = PathParser().parsePathString(d).toPath()

private object KoerperPfade {
    val vorne by lazy { svgPfad(Geometrie.KOERPER_VORNE) }
    val vorneLinien by lazy { svgPfad(Geometrie.LINIEN_VORNE) }
    val hinten by lazy { svgPfad(Geometrie.KOERPER_HINTEN) }
    val armL by lazy { svgPfad(Geometrie.ARM_LINKS_BILD) }
    val armR by lazy { svgPfad(Geometrie.ARM_RECHTS_BILD) }
    val hintenLinien by lazy { svgPfad(Geometrie.LINIEN_HINTEN) }
}

/** Zustand einer Kachel für die Zeichnung; null = Bereich ausgeschlossen. */
typealias KachelInfo = (bereich: String, stelle: Int) -> KachelZustand?

/**
 * Körperkarte in der viewBox 300×450 des Mockups (oder einem Ausschnitt daraus).
 * Kacheln als Polygone, Treffer per Punkt-im-Polygon; daneben getippt zählt die nächste Kachel,
 * wenn ihre Mitte höchstens [toleranz] (viewBox-Einheiten) entfernt ist.
 */
@Composable
fun KoerperKarte(
    ansicht: Ansicht,
    bereiche: List<Bereich>,
    zustand: KachelInfo,
    modifier: Modifier = Modifier,
    markiert: StelleId? = null,
    gewaehlt: StelleId? = null,
    hinweise: Boolean = false,
    ausschnitt: FloatArray = floatArrayOf(0f, 0f, 300f, 450f),
    schrift: Float = 11f,
    beschreibung: String = "Körperkarte",
    toleranz: Float = 14f,
    onTipp: ((StelleId) -> Unit)? = null,
) {
    val messer = rememberTextMeasurer()
    val puls by rememberInfiniteTransition(label = "puls").animateFloat(
        1f, 0.3f, InfiniteRepeatableSpec(tween(900), RepeatMode.Reverse), label = "puls",
    )
    val (vx, vy, vw, vh) = ausschnitt.toList()
    val tipp = if (onTipp != null) Modifier.pointerInput(bereiche, vx, vy, vw, toleranz) {
        detectTapGestures { o ->
            val s = size.width / vw
            val p = Punkt(o.x / s + vx, o.y / s + vy)
            for (b in bereiche) b.zellen.forEachIndexed { i, poly ->
                if (Geometrie.enthaelt(poly, p)) { onTipp(StelleId(b.id, i)); return@detectTapGestures }
            }
            // Knapp daneben: nächste Kachelmitte innerhalb der Toleranz
            var best: StelleId? = null
            var bestAbstand = toleranz * toleranz
            for (b in bereiche) b.zellen.forEachIndexed { i, poly ->
                val m = Geometrie.mitte(poly)
                val d = (m.x - p.x) * (m.x - p.x) + (m.y - p.y) * (m.y - p.y)
                if (d <= bestAbstand) { bestAbstand = d; best = StelleId(b.id, i) }
            }
            best?.let(onTipp)
        }
    } else Modifier
    val polyPfade = remember(bereiche) { bereiche.associate { b -> b.id to b.zellen.map { polyPfad(it) } } }

    Canvas(
        modifier.aspectRatio(vw / vh).clipToBounds().then(tipp).semantics { contentDescription = beschreibung },
    ) {
        val s = size.width / vw
        withTransform({
            translate(-vx * s, -vy * s)
            scale(s, s, Offset.Zero)
        }) {
            koerper(ansicht, hinweise)
            // Hervorgehobene Kacheln zuletzt zeichnen, damit der Rahmen oben liegt
            val reihenfolge = bereiche.flatMap { b -> b.zellen.indices.map { StelleId(b.id, it) } }
                .sortedBy { if (it == markiert || it == gewaehlt) 1 else 0 }
            for (k in reihenfolge) {
                val b = bereiche.first { it.id == k.bereich }
                val poly = b.zellen[k.stelle]
                val pfad = polyPfade.getValue(k.bereich)[k.stelle]
                val z = zustand(k.bereich, k.stelle)
                when (z) {
                    null -> drawPath(pfad, Farben.ausLinie, style = Stroke(1.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 2f))))
                    KachelZustand.MEIDEN -> {
                        drawPath(pfad, Farben.surface3.copy(alpha = 0.9f), style = Fill)
                        drawPath(pfad, Farben.bg, style = Stroke(1.6f, join = StrokeJoin.Round))
                        val a = poly[0]; val c = poly[poly.size / 2]
                        drawLine(Farben.muted, Offset(a.x, a.y), Offset(c.x, c.y), 1.4f)
                    }
                    else -> {
                        val farbe = when (z) { KachelZustand.FRISCH -> Farben.fresh; KachelZustand.RUHT -> Farben.rest; else -> Farben.ok }
                        drawPath(pfad, farbe.copy(alpha = 0.9f), style = Fill)
                        drawPath(pfad, Farben.bg, style = Stroke(1.6f, join = StrokeJoin.Round))
                    }
                }
                if (k == gewaehlt) drawPath(pfad, Farben.text, style = Stroke(3f, join = StrokeJoin.Round))
                else if (k == markiert) drawPath(pfad, Farben.primary.copy(alpha = puls), style = Stroke(3f, join = StrokeJoin.Round))
            }
        }
        // Nummern außerhalb der Transformation (Schriftgröße in Pixeln)
        for (b in bereiche) b.zellen.forEachIndexed { i, poly ->
            val m = Geometrie.mitte(poly)
            val z = zustand(b.id, i)
            val farbe = when (z) { null -> Farben.muted.copy(alpha = 0.6f); KachelZustand.MEIDEN -> Farben.muted; else -> Farben.kachelText }
            val stil = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium, color = farbe, fontSize = (schrift * s / density / fontScale).sp)
            val lay = messer.measure("${i + 1}", stil)
            drawText(lay, topLeft = Offset((m.x - vx) * s - lay.size.width / 2f, (m.y - vy) * s - lay.size.height / 2f))
        }
        if (hinweise) massangaben(ansicht, s, vx, vy, messer)
    }
}

private fun polyPfad(poly: List<Punkt>) = Path().apply {
    moveTo(poly[0].x, poly[0].y)
    for (i in 1 until poly.size) lineTo(poly[i].x, poly[i].y)
    close()
}

private fun DrawScope.koerper(ansicht: Ansicht, @Suppress("UNUSED_PARAMETER") hinweise: Boolean) {
    val linie = Stroke(1.6f, cap = StrokeCap.Round)
    if (ansicht == Ansicht.VORNE) {
        drawPath(KoerperPfade.vorne, Farben.body)
        drawCircle(Farben.bodyLine, 2.6f, Offset(150f, 100f), style = linie)
        drawPath(KoerperPfade.vorneLinien, Farben.bodyLine, style = linie)
    } else {
        drawPath(KoerperPfade.hinten, Farben.body)
        for (arm in listOf(KoerperPfade.armL, KoerperPfade.armR)) {
            drawPath(arm, Farben.body)
            drawPath(arm, Farben.bg, style = Stroke(3f))
        }
        drawPath(KoerperPfade.hintenLinien, Farben.bodyLine, style = linie)
    }
}

/** Maßangaben wie im Mockup (Pfeile + Text). */
private fun DrawScope.massangaben(ansicht: Ansicht, s: Float, vx: Float, vy: Float, messer: androidx.compose.ui.text.TextMeasurer) {
    fun o(x: Float, y: Float) = Offset((x - vx) * s, (y - vy) * s)
    fun pfeil(x1: Float, y1: Float, x2: Float, y2: Float) {
        val a = o(x1, y1); val b = o(x2, y2)
        drawLine(Farben.muted, a, b, 1.1f * s)
        for ((p, q) in listOf(a to b, b to a)) {
            val d = (p - q); val l = d.getDistance(); val u = d / l
            val n = Offset(-u.y, u.x); val k = 3.2f * s
            val spitze = Path().apply {
                moveTo(p.x, p.y)
                lineTo(p.x - u.x * k + n.x * k * 0.6f, p.y - u.y * k + n.y * k * 0.6f)
                lineTo(p.x - u.x * k - n.x * k * 0.6f, p.y - u.y * k - n.y * k * 0.6f)
                close()
            }
            drawPath(spitze, Farben.muted)
        }
    }
    fun text(t: String, x: Float, y: Float, mitte: Boolean = false) {
        val lay = messer.measure(t, TextStyle(color = Farben.muted, fontSize = (9.5f * s / density / fontScale).sp))
        val p = o(x, y)
        drawText(lay, topLeft = Offset(if (mitte) p.x - lay.size.width / 2f else p.x, p.y - lay.size.height * 0.75f))
    }
    if (ansicht == Ansicht.VORNE) {
        pfeil(131f, 100f, 145f, 100f); text("5 cm vom Nabel", 150f, 30f, true)
        pfeil(120f, 230f, 106f, 258f); text("eine Handbreite", 150f, 196f, true); text("von der Leiste", 150f, 208f, true)
        pfeil(96f, 378f, 96f, 424f); text("eine Handbreite", 102f, 398f); text("vom Knie", 102f, 410f)
    } else {
        pfeil(43f, 68f, 43f, 114f); text("eine Handbreite", 76f, 88f); text("von der Schulter", 76f, 100f)
        pfeil(43f, 220f, 43f, 250f); text("eine Handbreite", 76f, 232f); text("vom Ellenbogen", 76f, 244f)
    }
}

