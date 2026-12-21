package de.marceldiy.meditagebuch.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.marceldiy.meditagebuch.data.Datenstand
import de.marceldiy.meditagebuch.domain.Ansicht
import de.marceldiy.meditagebuch.domain.Bereiche
import de.marceldiy.meditagebuch.domain.Eintrag
import de.marceldiy.meditagebuch.domain.Rhythmus
import de.marceldiy.meditagebuch.domain.Rotation
import de.marceldiy.meditagebuch.domain.StelleId
import de.marceldiy.meditagebuch.domain.Verworfen
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// ===================== Körperkarte =====================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KarteSeite(stand: Datenstand, heute: LocalDate, nav: Navigation) {
    val a = nav.ansicht.value
    val v = stand.vorschlag()
    AnsichtUmschalter(a) { nav.ansicht.value = it }
    val ids = Bereiche.ALLE.filter { it.ansicht == a }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        KoerperKarte(
            ansicht = a, bereiche = ids, zustand = kachelInfo(stand, heute),
            markiert = v?.let { StelleId(it.bereich, it.stelle) }, hinweise = true,
            beschreibung = "Körperkarte ${if (a == Ansicht.VORNE) "Vorderseite" else "Rückseite"}",
            onTipp = { nav.oeffne(Blatt.BereichBlatt(it.bereich, it.stelle)) },
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
        )
        SeitenBeschriftung(a)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Legende(Farben.fresh, "bis 2 Wochen")
        Legende(Farben.rest, "2–6 Wochen")
        Legende(Farben.ok, "länger / nie")
        if (stand.einst.vorschlagAn) Legende(null, "nächste laut Plan", rand = Farben.primary)
        Legende(Farben.surface3, "gerade meiden", rand = Farben.muted)
        Legende(null, "ausgeschlossen", rand = Farben.ausLinie)
    }
    // Bereichsliste 2-spaltig
    ids.chunked(2).forEach { paar ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            paar.forEach { b ->
                val l = Rotation.letzterImBereich(stand.eintraege, b.id)
                val istV = v?.bereich == b.id
                val aus = b.id in stand.einst.ausgeschlossen
                val info = when {
                    aus -> "ausgeschlossen"
                    istV -> "nächster laut Plan"
                    l != null -> "zuletzt " + vorText(ChronoUnit.DAYS.between(l.datum, heute))
                    else -> "noch nie"
                }
                Column(
                    Modifier.weight(1f).alpha(if (aus) 0.55f else 1f).clip(RoundedCornerShape(16.dp))
                        .border(BorderStroke(1.dp, if (istV) Farben.primary else Farben.surface3), RoundedCornerShape(16.dp))
                        .background(Farben.surface).clickable { nav.oeffne(Blatt.BereichBlatt(b.id)) }
                        .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(b.kurz, fontWeight = FontWeight.Bold)
                    Text(info, color = if (istV) Farben.primary else Farben.muted, fontSize = 13.sp)
                }
            }
        }
    }
}

/** Segment Vorderseite / Rückseite (Körperkarte und Stellenwahl im Eintragen/Korrigieren). */
@Composable
fun AnsichtUmschalter(a: Ansicht, onWahl: (Ansicht) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).border(1.dp, Farben.outline, RoundedCornerShape(999.dp))) {
        listOf(Ansicht.VORNE to "Vorderseite", Ansicht.HINTEN to "Rückseite").forEach { (x, t) ->
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).background(if (a == x) Farben.primaryCont else Color.Transparent)
                    .clickable { onWahl(x) },
                contentAlignment = Alignment.Center,
            ) { Text(t, fontWeight = FontWeight.SemiBold, color = if (a == x) Farben.onPrimaryCont else Farben.text) }
        }
    }
}

/** „rechts“/„links“ über der Körperzeichnung (Körperseite, nicht Bildseite). */
@Composable
fun SeitenBeschriftung(a: Ansicht) {
    Row(Modifier.fillMaxWidth().padding(8.dp)) {
        Text(if (a == Ansicht.VORNE) "rechts" else "links", fontFamily = Mono, fontSize = 13.sp, color = Farben.muted)
        Box(Modifier.weight(1f))
        Text(if (a == Ansicht.VORNE) "links" else "rechts", fontFamily = Mono, fontSize = 13.sp, color = Farben.muted)
    }
}

@Composable
private fun Legende(fuellung: Color?, text: String, rand: Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        var m = Modifier.size(14.dp).clip(RoundedCornerShape(4.dp))
        if (fuellung != null) m = m.background(fuellung)
        if (rand != null) m = m.border(1.5.dp, rand, RoundedCornerShape(4.dp))
        Box(m)
        Text(text, color = Farben.muted, fontSize = 13.sp)
    }
}

// ===================== Verlauf =====================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerlaufSeite(stand: Datenstand, heute: LocalDate, nav: Navigation) {
    var monatText by rememberSaveable { mutableStateOf(YearMonth.from(heute).toString()) }
    val monat = YearMonth.parse(monatText)
    val rx = stand.einst.erfassungReaktion
    val nz = stand.einst.erfassungNotiz
    val ersterMonat = stand.eintraege.minOfOrNull { it.datum }?.let { YearMonth.from(it) } ?: YearMonth.from(heute)
    val zurueckOk = monat.isAfter(ersterMonat)
    val vorOk = monat.isBefore(YearMonth.from(heute))
    val proTag = stand.eintraege.filter { YearMonth.from(it.datum) == monat }.associateBy { it.datum }
    val geplant = Rhythmus.geplanteTage(monat, stand.eintraege, stand.einst.anker, heute, stand.tage)

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Farben.surface).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ if (zurueckOk) monatText = monat.minusMonths(1).toString() }, enabled = zurueckOk, modifier = Modifier.alpha(if (zurueckOk) 1f else 0.35f)) {
                Ikon(Ikone.PFEIL_L)
            }
            Text("${monatName(monat.atDay(1))} ${monat.year}", Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            IconButton({ if (vorOk) monatText = monat.plusMonths(1).toString() }, enabled = vorOk, modifier = Modifier.alpha(if (vorOk) 1f else 0.35f)) {
                Ikon(Ikone.PFEIL_R)
            }
        }
        // Monatsraster, Montag zuerst
        val versatz = monat.atDay(1).dayOfWeek.value - 1
        val zellen = List(versatz) { null } + (1..monat.lengthOfMonth()).map { monat.atDay(it) }
        Row { WOCHENTAGE_KURZ.forEach { Text(it, Modifier.weight(1f).padding(vertical = 4.dp), textAlign = TextAlign.Center, color = Farben.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) } }
        zellen.chunked(7).forEach { woche ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(vertical = 1.dp)) {
                for (i in 0 until 7) {
                    val d = woche.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (d != null) KalenderTag(d, proTag[d], d in geplant, d == heute, rx)
                    }
                }
            }
        }
        FlowRow(Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            KalLegende(Farben.primaryCont, Farben.primary, "gespritzt")
            KalLegende(null, Farben.outline, "geplant")
            if (rx) KalLegende(Farben.fresh, null, "Hautreaktion", klein = true)
        }
    }

    BtnTonal("PDF für die Praxis", Ikone.PDF, { nav.oeffne(Blatt.Pdf) })

    // Liste inkl. Verworfenem, neueste zuerst
    val liste: List<Any> = (stand.eintraege.filter { YearMonth.from(it.datum) == monat } + stand.verworfen.filter { YearMonth.from(it.datum) == monat })
        .sortedByDescending { if (it is Eintrag) it.datum.atTime(it.zeit) else (it as Verworfen).datum.atStartOfDay() }
    Liste {
        if (liste.isEmpty()) ListenEintrag("", "", "", "Keine Einträge in diesem Monat") {}
        liste.forEachIndexed { i, x ->
            if (i > 0) HorizontalDivider(color = Farben.surface3)
            when (x) {
                is Eintrag -> ListenEintrag(
                    "%02d.".format(x.datum.dayOfMonth), wochentag(x.datum), Bereiche.von(x.bereich).name,
                    "Stelle ${x.stelle + 1} · ${uhr(x.zeit)} Uhr",
                    onClick = { nav.oeffne(Blatt.EintragBearbeiten(x.id)) },
                    titelZusatz = { if (nz && x.notiz.isNotBlank()) Ikon(Ikone.NOTIZ, Modifier.padding(start = 6.dp), Farben.primary, 16.dp) },
                ) { if (rx) ChipKlein(x.reaktion ?: "ok", warn = x.reaktion != null) }
                is Verworfen -> ListenEintrag(
                    "%02d.".format(x.datum.dayOfMonth), wochentag(x.datum), "Einheit verworfen", "${x.grund} · zählt vom Vorrat ab", gedimmt = true,
                ) { ChipKlein("Vorrat −1") }
            }
        }
    }
}

@Composable
private fun KalenderTag(d: LocalDate, e: Eintrag?, geplant: Boolean, heute: Boolean, rx: Boolean) {
    var m = Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape)
    if (e != null) m = m.background(Farben.primaryCont).border(2.dp, Farben.primary, CircleShape)
    else if (geplant) m = m.border(1.5.dp, Farben.outline, CircleShape)
    if (heute) m = m.border(2.dp, Farben.text, CircleShape)
    Box(m, contentAlignment = Alignment.Center) {
        Text(
            "${d.dayOfMonth}", fontSize = 15.sp,
            fontWeight = if (heute) FontWeight.ExtraBold else if (e != null) FontWeight.Bold else FontWeight.Normal,
            color = if (e != null) Farben.onPrimaryCont else if (geplant) Farben.muted else Farben.text,
        )
        if (rx && e?.reaktion != null) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(6.dp).clip(CircleShape).background(Farben.fresh))
    }
}

@Composable
private fun KalLegende(fuellung: Color?, rand: Color?, text: String, klein: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        var m = Modifier.size(if (klein) 8.dp else 12.dp).clip(CircleShape)
        if (fuellung != null) m = m.background(fuellung)
        if (rand != null) m = m.border(1.5.dp, rand, CircleShape)
        Box(m)
        Text(text, color = Farben.muted, fontSize = 13.sp)
    }
}
