package de.marceldiy.meditagebuch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.marceldiy.meditagebuch.data.Datenstand
import de.marceldiy.meditagebuch.domain.Bereiche
import de.marceldiy.meditagebuch.domain.Geometrie
import de.marceldiy.meditagebuch.domain.HeuteNicht
import de.marceldiy.meditagebuch.domain.Nachtragen
import de.marceldiy.meditagebuch.domain.Rhythmus
import de.marceldiy.meditagebuch.domain.Rotation
import de.marceldiy.meditagebuch.domain.Statistik
import de.marceldiy.meditagebuch.domain.StelleId
import de.marceldiy.meditagebuch.domain.TagesStatus
import de.marceldiy.meditagebuch.domain.Vorrat
import de.marceldiy.meditagebuch.erinnerung.Erinnerung
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Kleine Karte eines Bereichs mit markierter Stelle (Mini-Karte). */
@Composable
fun MiniKarte(stand: Datenstand, heute: LocalDate, bereich: String, stelle: Int?, breite: Int = 96) {
    val b = Bereiche.von(bereich)
    KoerperKarte(
        ansicht = b.ansicht, bereiche = listOf(b),
        zustand = kachelInfo(stand, heute),
        markiert = stelle?.let { StelleId(bereich, it) },
        ausschnitt = Geometrie.ausschnitt(b, 10f, 0.75f), schrift = 10f,
        beschreibung = "${b.name}${stelle?.let { ", Stelle ${it + 1}" } ?: ""}",
        modifier = Modifier.width(breite.dp),
    )
}

fun kachelInfo(stand: Datenstand, heute: LocalDate): KachelInfo {
    val m = stand.meidenIds
    return { b, i -> if (b in stand.einst.ausgeschlossen) null else Rotation.kachelZustand(b, i, stand.eintraege, m, heute) }
}

@Composable
fun HeuteSeite(
    stand: Datenstand, heute: LocalDate, naechste: ZonedDateTime?, nav: Navigation,
    heuteNicht: (LocalDate) -> Unit = {}, heuteNichtZurueck: () -> Unit = {},
) {
    val status = Rhythmus.status(stand.eintraege, stand.einst.anker, heute, stand.tage)
    val plan = stand.einst.vorschlagAn
    val v = stand.vorschlag()
    val rx = stand.einst.erfassungReaktion
    val nz = stand.einst.erfassungNotiz
    val f = Rhythmus.faellig(stand.eintraege, stand.einst.anker, stand.tage)

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Farben.heldOben, Farben.surface2, Farben.surface2)))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (status) {
            is TagesStatus.Erledigt -> {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Ikon(Ikone.CHECK, farbe = Farben.ok, groesse = 26.dp)
                        Text("Erledigt um ${uhr(status.eintrag.zeit)} Uhr", color = Farben.ok, fontWeight = FontWeight.Bold)
                    }
                    Text("Nächste Injektion ${wochentag(status.naechster, true)}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
                        lineHeight = 30.sp, modifier = Modifier.padding(top = 10.dp))
                    ZeitZeile("${kurzDatum(status.naechster)} · ", uhr(stand.einst.uhrzeit), " Uhr")
                }
                if (plan) VorschlagKarte(stand, heute, v, "Danach laut deinem Plan", "Heute: ${Bereiche.stelleText(status.eintrag.bereich, status.eintrag.stelle)}", nav)
                else ZuletztKarte(stand, heute)
                if (rx || nz) BtnText(
                    if (rx && nz) "Hautreaktion oder Notiz ergänzen" else if (rx) "Hautreaktion ergänzen" else "Notiz ergänzen",
                    { nav.oeffne(Blatt.EintragBearbeiten(status.eintrag.id)) },
                )
            }
            is TagesStatus.Naechster -> {
                Column {
                    Text(eyebrow(heute), color = Farben.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    val wann = if (status.datum == heute.plusDays(1)) "morgen" else wochentag(status.datum, true)
                    Text("Nächste Injektion $wann", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp, modifier = Modifier.padding(top = 4.dp))
                    ZeitZeile("${kurzDatum(status.datum)} · ", uhr(stand.einst.uhrzeit), " Uhr")
                }
                if (plan) VorschlagKarte(stand, heute, v, "Nächste laut deinem Plan", null, nav) else ZuletztKarte(stand, heute)
                BtnText("Heute trotzdem eintragen", { nav.oeffne(Blatt.Bestaetigen()) })
            }
            else -> {
                Column {
                    Text(eyebrow(heute), color = Farben.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    Text("Injektion heute fällig", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp, modifier = Modifier.padding(top = 4.dp))
                    ZeitZeile("Erinnerung ", uhr(stand.einst.uhrzeit), " Uhr")
                }
                val frage = Nachtragen.ueberfaelligFrage(status)
                if (frage != null && f != null) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Farben.surface).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(frage, Modifier.weight(1f), fontSize = 14.sp)
                        BtnText("Nachtragen", { nav.oeffne(Blatt.Bestaetigen(datum = f)) })
                    }
                }
                if (plan) VorschlagKarte(stand, heute, v, "Nächste Stelle laut deinem Plan", v?.let { grundText(stand, it.bereich, heute) }, nav)
                else ZuletztKarte(stand, heute)
                BtnGross("Gespritzt", Ikone.SPRITZE, { nav.oeffne(Blatt.Bestaetigen()) })
                // Nur bei fällig/überfällig ohne Eintrag; neutral, keine Empfehlung
                if (HeuteNicht.knopfZeigen(status)) {
                    if (HeuteNicht.aktiv(stand.einst.ausgesetztAm, heute)) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Farben.surface).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Heute keine Erinnerung mehr", Modifier.weight(1f), fontSize = 14.sp)
                            BtnText("Rückgängig", heuteNichtZurueck)
                        }
                    } else BtnText(Erinnerung.HEUTE_NICHT_TEXT, { heuteNicht(heute) })
                }
            }
        }
    }

    // Statistik
    val t = Statistik.bilanz30(stand.eintraege, heute, stand.tage)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatKachel(Modifier.weight(1f), "Serie", "${Statistik.serie(stand.eintraege, stand.tage)}", " in Folge", "Einträge ohne Lücke")
        Column(
            Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Farben.surface).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Letzte 30 Tage", color = Farben.muted, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${t.ist}", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text(" / ${t.soll}", color = Farben.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Punkte(minOf(t.ist, t.soll), t.soll)
        }
    }

    VorratKachel(stand, heute, nav)

    // Gemiedene Stellen
    if (stand.meiden.isNotEmpty()) {
        val n = stand.meiden.size
        Hinweiszeile(
            if (n == 1) "1 Stelle wird gerade gemieden" else "$n Stellen werden gerade gemieden",
            stand.meiden.joinToString(" · ") { "${Bereiche.von(it.bereich).kurz} ${it.stelle + 1}: gemieden seit ${kurzDatum(it.seit)}" },
            onClick = {
                val m = stand.meiden.first()
                nav.tab.value = Tab.KARTE
                nav.ansicht.value = Bereiche.von(m.bereich).ansicht
                nav.oeffne(Blatt.BereichBlatt(m.bereich))
            },
        )
    }

    ErinnerungsStatus(naechste)
}

private fun eyebrow(d: LocalDate) = "${wochentag(d, true)}, ${d.dayOfMonth}. ${monatName(d)}".uppercase()

fun grundText(stand: Datenstand, bereich: String, heute: LocalDate): String {
    val l = Rotation.letzterImBereich(stand.eintraege, bereich) ?: return "Bereich noch nie genutzt"
    return "Bereich zuletzt " + vorText(ChronoUnit.DAYS.between(l.datum, heute))
}

@Composable
private fun ZeitZeile(vor: String, wert: String, nach: String) {
    Row(Modifier.padding(top = 6.dp)) {
        Text(vor, color = Farben.muted)
        Text(wert, fontFamily = Mono, fontWeight = FontWeight.Medium)
        Text(nach, color = Farben.muted)
    }
}

@Composable
private fun VorschlagKarte(stand: Datenstand, heute: LocalDate, v: de.marceldiy.meditagebuch.domain.Vorschlag?, label: String, grund: String?, nav: Navigation) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Farben.surface)
            .padding(start = 6.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (v == null) {
            Column(Modifier.padding(start = 10.dp).clickable { nav.tab.value = Tab.KARTE }) {
                Text("Keine Stelle frei. Meiden prüfen", fontWeight = FontWeight.Bold)
                Text("Alle Stellen der aktiven Bereiche sind gemieden.", color = Farben.muted, fontSize = 13.sp)
            }
            return@Row
        }
        MiniKarte(stand, heute, v.bereich, v.stelle)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = Farben.muted, fontSize = 13.sp)
            Text(Bereiche.von(v.bereich).name, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Text("Stelle ${v.stelle + 1}", color = Farben.primary, fontWeight = FontWeight.SemiBold)
            if (grund != null) Text(grund, color = Farben.muted, fontSize = 13.sp)
        }
    }
}

/** Ohne Plan-Anzeige: nur die Information, wo zuletzt eingetragen wurde (keine Vorauswahl). */
@Composable
private fun ZuletztKarte(stand: Datenstand, heute: LocalDate) {
    val l = Rhythmus.letzter(stand.eintraege)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Farben.surface)
            .padding(start = 6.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (l == null) {
            Column(Modifier.padding(start = 10.dp)) {
                Text("Noch kein Eintrag", fontWeight = FontWeight.Bold)
                Text("Beim Eintragen wählst du Bereich und Stelle.", color = Farben.muted, fontSize = 13.sp)
            }
            return@Row
        }
        MiniKarte(stand, heute, l.bereich, l.stelle)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Zuletzt", color = Farben.muted, fontSize = 13.sp)
            Text(Bereiche.von(l.bereich).name, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Text("Stelle ${l.stelle + 1} · ${vorText(ChronoUnit.DAYS.between(l.datum, heute))}", color = Farben.muted)
        }
    }
}

@Composable
private fun StatKachel(modifier: Modifier, lbl: String, zahl: String, klein: String, unter: String) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Farben.surface).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(lbl, color = Farben.muted, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(zahl, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text(klein, color = Farben.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(unter, color = Farben.muted, fontSize = 13.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Punkte(ist: Int, soll: Int) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(soll) { i ->
            val m = Modifier.size(8.dp).clip(CircleShape)
            Box(if (i < ist) m.background(Farben.ok.copy(alpha = 0.85f)) else m.border(1.5.dp, Farben.muted, CircleShape))
        }
    }
}

@Composable
fun VorratKachel(stand: Datenstand, heute: LocalDate, nav: Navigation) {
    val n = Rhythmus.naechsterTag(stand.eintraege, stand.einst.anker, heute, stand.tage)
    val v = Vorrat.berechne(stand.packungen, stand.eintraege, stand.verworfen, n, heute, stand.einst.warnTage, stand.tage)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Farben.surface)
            .clickable { nav.oeffne(Blatt.VorratBlatt(formPackung = v == null)) }
            .heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Farben.surface3), contentAlignment = Alignment.Center) {
            Ikon(Ikone.BOX, farbe = Farben.primary, groesse = 22.dp)
        }
        Column(Modifier.weight(1f)) {
            if (v == null) {
                Text("Vorrat erfassen", fontWeight = FontWeight.SemiBold)
                Text("Packung eintragen, dann zeigt die App die Reichweite", color = Farben.muted, fontSize = 13.sp)
            } else {
                Row {
                    Text("${v.rest}", fontWeight = FontWeight.Bold)
                    Text(" ${if (v.rest == 1) "Einheit" else "Einheiten"} übrig")
                }
                Text(v.bis?.let { "reicht bis ca. ${wochentag(it)}, ${kurzDatum(it)}" } ?: "Vorrat aufgebraucht", color = Farben.muted, fontSize = 13.sp)
            }
        }
        if (v != null && v.knapp) Pill("Nachbestellen")
        Ikon(Ikone.PFEIL_R, groesse = 20.dp)
    }
}

/** „Nächste Erinnerung …“ plus Ampel (Benachrichtigungen, exakte Alarme, Kanal, Akku). */
@Composable
private fun ErinnerungsStatus(naechste: ZonedDateTime?) {
    val ctx = LocalContext.current
    var pruefungen by remember { mutableStateOf(Erinnerung.pruefen(ctx)) }
    LifecycleResumeEffect(Unit) {
        pruefungen = Erinnerung.pruefen(ctx)
        onPauseOrDispose { }
    }
    LaunchedEffect(naechste) { pruefungen = Erinnerung.pruefen(ctx) }
    val schlimmste = pruefungen.maxOf { it.stufe }
    val farbe = ampel(schlimmste)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Farben.surface).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Ikon(Ikone.GLOCKE, farbe = farbe)
            Column(Modifier.weight(1f)) {
                Text(
                    if (naechste != null) "Nächste Erinnerung: ${wochentag(naechste.toLocalDate())}, ${kurzDatum(naechste.toLocalDate())} ${uhr(naechste.toLocalTime())}"
                    else "Keine Erinnerung geplant",
                )
                Text(
                    if (schlimmste == Erinnerung.Stufe.OK) "Erinnerung ist bereit" else "Bitte prüfen: Punkt antippen",
                    color = Farben.muted, fontSize = 13.sp,
                )
            }
        }
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            pruefungen.forEach { p ->
                val ok = p.stufe == Erinnerung.Stufe.OK
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, Farben.outline, RoundedCornerShape(10.dp))
                        .then(if (!ok) Modifier.clickable { starte(ctx, Erinnerung.einstellungIntent(ctx, p.name)) } else Modifier)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(ampel(p.stufe)))
                    Text(p.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        val offen = pruefungen.filter { it.stufe != Erinnerung.Stufe.OK }
        if (offen.isNotEmpty()) Text(offen.joinToString(" · ") { "${it.name}: ${it.hinweis}" }, color = Farben.muted, fontSize = 13.sp)
    }
}

fun ampel(s: Erinnerung.Stufe): Color = when (s) {
    Erinnerung.Stufe.OK -> Farben.ok
    Erinnerung.Stufe.WARNUNG -> Farben.rest
    Erinnerung.Stufe.FEHLER -> Farben.fresh
}
