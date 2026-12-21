package de.marceldiy.meditagebuch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.marceldiy.meditagebuch.data.Datenstand
import de.marceldiy.meditagebuch.domain.Ansicht
import de.marceldiy.meditagebuch.domain.Bereiche
import de.marceldiy.meditagebuch.domain.Geometrie
import de.marceldiy.meditagebuch.domain.KachelZustand
import de.marceldiy.meditagebuch.domain.Nachtragen
import de.marceldiy.meditagebuch.domain.REAKTIONEN
import de.marceldiy.meditagebuch.domain.Rhythmus
import de.marceldiy.meditagebuch.domain.Rotation
import de.marceldiy.meditagebuch.domain.StelleId
import de.marceldiy.meditagebuch.domain.VERWORFEN_GRUENDE
import de.marceldiy.meditagebuch.domain.Vorrat
import de.marceldiy.meditagebuch.domain.Einstellungen
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@Composable
fun BlattTitel(titel: String, unter: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(titel, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 26.sp)
        if (unter != null) Text(unter, color = Farben.muted, fontSize = 15.sp)
    }
}

/** Kachelraster eines Bereichs zum Antippen (stellenGrid im Mockup). */
@Composable
fun StellenGrid(stand: Datenstand, heute: LocalDate, bereich: String, gewaehlt: Int?, onWahl: (Int) -> Unit) {
    val b = Bereiche.von(bereich)
    val info = if (gewaehlt == null) "Stelle antippen" else {
        val z = Rotation.kachelZustand(bereich, gewaehlt, stand.eintraege, stand.meidenIds, heute)
        val e = Rotation.letzteNutzung(stand.eintraege, bereich, gewaehlt)
        "Stelle ${gewaehlt + 1} · " + when {
            z == KachelZustand.MEIDEN -> "gerade meiden"
            e != null -> "zuletzt " + vorText(ChronoUnit.DAYS.between(e.datum, heute))
            else -> "noch nie genutzt"
        }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Farben.surface).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        KoerperKarte(
            ansicht = b.ansicht, bereiche = listOf(b), zustand = kachelInfo(stand, heute),
            gewaehlt = gewaehlt?.let { StelleId(bereich, it) },
            ausschnitt = Geometrie.ausschnitt(b, 10f, 1.1f), schrift = 12f,
            beschreibung = "Stellen ${b.name}", onTipp = { onWahl(it.stelle) },
            modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth(),
        )
        Text(info, color = Farben.muted, fontSize = 13.sp)
    }
}

/**
 * Volle Körperansicht zur Stellenwahl (Eintragen, Eintrag korrigieren): wie die Seite Körperkarte,
 * Tipp auf eine Kachel wählt Bereich + Stelle. Startet auf der Seite der gewählten Stelle.
 * Ohne Auswahl (Plan-Anzeige aus) ist nichts markiert, bis man tippt.
 */
@Composable
fun KoerperWahl(stand: Datenstand, heute: LocalDate, bereich: String?, stelle: Int?, onWahl: (StelleId) -> Unit) {
    val v = stand.vorschlag()
    var seite by remember { mutableStateOf(bereich?.let { Bereiche.von(it).ansicht } ?: v?.let { Bereiche.von(it.bereich).ansicht } ?: Ansicht.VORNE) }
    val info = if (bereich == null || stelle == null) "Bereich und Stelle antippen" else {
        val z = Rotation.kachelZustand(bereich, stelle, stand.eintraege, stand.meidenIds, heute)
        val letzte = Rotation.letzteNutzung(stand.eintraege, bereich, stelle)
        "${Bereiche.stelleText(bereich, stelle)} · " + when {
            bereich in stand.einst.ausgeschlossen -> "Bereich ausgeschlossen"
            z == KachelZustand.MEIDEN -> "gerade meiden"
            letzte != null -> "zuletzt " + vorText(ChronoUnit.DAYS.between(letzte.datum, heute))
            else -> "noch nie genutzt"
        }
    }
    AnsichtUmschalter(seite) { seite = it }
    val ids = Bereiche.ALLE.filter { it.ansicht == seite }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Farben.surface).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SeitenBeschriftung(seite)
        KoerperKarte(
            ansicht = seite, bereiche = ids, zustand = kachelInfo(stand, heute),
            markiert = v?.let { StelleId(it.bereich, it.stelle) },
            gewaehlt = if (bereich != null && stelle != null) StelleId(bereich, stelle) else null,
            // Ausschnitt nur um die Kacheln der Seite → Kacheln so groß wie möglich
            ausschnitt = if (seite == Ansicht.VORNE) floatArrayOf(60f, 26f, 180f, 356f) else floatArrayOf(15f, 108f, 270f, 280f),
            schrift = if (seite == Ansicht.VORNE) 10f else 11f,
            beschreibung = "Stellenwahl ${if (seite == Ansicht.VORNE) "Vorderseite" else "Rückseite"}",
            onTipp = onWahl,
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
        )
        Text(info, color = Farben.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

@Composable
private fun ReaktionChips(reaktion: String?, onWahl: (String?) -> Unit, enabled: Boolean = true) {
    Chips { REAKTIONEN.forEach { r -> FChip(r, reaktion == r, { onWahl(if (reaktion == r) null else r) }, enabled) } }
}

@Composable
private fun NotizFeld(wert: String, platzhalter: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        wert, onChange, Modifier.fillMaxWidth(), placeholder = { Text(platzhalter) }, singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Farben.bg, focusedContainerColor = Farben.bg, unfocusedBorderColor = Farben.outline),
    )
}

/** Datumswahl (Nachtragen): nur heute oder früher. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatumDialog(start: LocalDate, heute: LocalDate, onWahl: (LocalDate) -> Unit, onZu: () -> Unit) {
    val heuteMs = heute.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    val st = rememberDatePickerState(
        initialSelectedDateMillis = start.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= heuteMs
            override fun isSelectableYear(year: Int) = year <= heute.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onZu,
        confirmButton = {
            TextButton({ st.selectedDateMillis?.let { onWahl(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }; onZu() }) { Text("OK") }
        },
        dismissButton = { TextButton(onZu) { Text("Abbrechen") } },
    ) { DatePicker(st) }
}

// ===================== Bestätigen (2 Taps) =====================
@Composable
fun BestaetigenBlatt(b: Blatt.Bestaetigen, stand: Datenstand, heute: LocalDate, vm: MainViewModel, nav: Navigation) {
    val e0 = stand.einst
    val vorgabe = if (b.bereich != null && b.stelle != null) StelleId(b.bereich, b.stelle) else null
    val start = remember { Rotation.startAuswahl(vorgabe, e0.vorschlagAn, stand.eintraege, stand.meidenIds, e0.ausgeschlossen, e0.reihenfolge) }
    var bereich by remember { mutableStateOf(start?.bereich) }
    var stelle by remember { mutableStateOf(start?.stelle) }
    // Körperansicht gleich offen, wenn nichts vorausgewählt ist oder der Plan keine freie Stelle hat
    var aendern by remember { mutableStateOf(start == null || (vorgabe == null && stand.vorschlag() == null)) }
    var datum by remember { mutableStateOf(b.datum ?: heute) }
    var chip by remember { mutableStateOf(Nachtragen.chipFuer(b.datum ?: heute, heute)) }
    var datumDialog by remember { mutableStateOf(false) }
    var reaktion by remember { mutableStateOf<String?>(null) }
    var notiz by remember { mutableStateOf("") }
    val rx = stand.einst.erfassungReaktion
    val nz = stand.einst.erfassungNotiz

    val zeitText = if (datum == heute) "${uhr(LocalTime.now())} Uhr" else "${uhr(stand.einst.uhrzeit)} Uhr"
    val tagText = when (chip) {
        Nachtragen.DatumChip.DATUM -> "${wochentag(datum, true)}, ${kurzDatum(datum)}"
        else -> chip.label
    }
    BlattTitel("Injektion eintragen", "$tagText, $zeitText")
    Chips {
        Nachtragen.DatumChip.entries.forEach { c ->
            FChip(if (c == Nachtragen.DatumChip.DATUM && chip == c) kurzDatum(datum) else c.label, chip == c, {
                if (c == Nachtragen.DatumChip.DATUM) datumDialog = true
                else { chip = c; datum = Nachtragen.datumFuer(c, heute) }
            })
        }
    }
    Nachtragen.zuDichtHinweis(stand.eintraege, datum, tage = stand.tage)?.let { Text("$it Trotzdem speichern ist möglich.", color = Farben.rest, fontSize = 14.sp) }
    if (datumDialog) DatumDialog(datum, heute, { d -> datum = d; chip = Nachtragen.chipFuer(d, heute) }, { datumDialog = false })

    val gb = bereich
    val gs = stelle
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Farben.surface).padding(start = 4.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (gb != null && gs != null) {
            MiniKarte(stand, heute, gb, gs, breite = 70)
            Column(Modifier.weight(1f)) {
                Text(Bereiche.von(gb).name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Stelle ${gs + 1}", color = Farben.muted)
            }
            BtnText(if (aendern) "Fertig" else "Ändern", { aendern = !aendern })
        } else {
            // Ohne Vorauswahl: nur zur Information, wo zuletzt eingetragen wurde
            val l = Rhythmus.letzter(stand.eintraege)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Noch keine Stelle gewählt", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    if (l != null) "Zuletzt: ${Bereiche.stelleText(l.bereich, l.stelle)} · ${vorText(ChronoUnit.DAYS.between(l.datum, heute))}" else "Noch kein Eintrag",
                    color = Farben.muted, fontSize = 14.sp,
                )
            }
        }
    }
    if (aendern || gb == null || gs == null) {
        AbschnittTitel("Stelle antippen")
        KoerperWahl(stand, heute, bereich, stelle) { bereich = it.bereich; stelle = it.stelle }
    }
    if (rx || nz) AbschnittTitel((if (rx && nz) "Hautreaktion & Notiz" else if (rx) "Hautreaktion" else "Notiz") + " (optional, später im Verlauf ergänzbar)")
    if (rx) ReaktionChips(reaktion, { reaktion = it })
    if (nz) NotizFeld(notiz, "Notiz (optional)") { notiz = it }
    BtnGross("Speichern", Ikone.CHECK, {
        if (gb != null && gs != null) {
            vm.speichern(datum, gb, gs, if (rx) reaktion else null, if (nz) notiz else "")
            nav.zu()
        }
    }, enabled = gb != null && gs != null)
}

// ===================== Eintrag bearbeiten =====================
@Composable
fun EintragBlatt(id: Long, stand: Datenstand, heute: LocalDate, vm: MainViewModel, nav: Navigation) {
    val e = stand.eintraege.firstOrNull { it.id == id } ?: run { BlattTitel("Eintrag nicht gefunden"); return }
    var bereich by remember { mutableStateOf(e.bereich) }
    var stelle by remember { mutableStateOf(e.stelle) }
    var reaktion by remember { mutableStateOf(e.reaktion) }
    var notiz by remember { mutableStateOf(e.notiz) }
    var datum by remember { mutableStateOf(e.datum) }
    var datumDialog by remember { mutableStateOf(false) }
    val rx = stand.einst.erfassungReaktion
    val nz = stand.einst.erfassungNotiz

    BlattTitel("${wochentag(datum, true)}, ${kurzDatum(datum)}", "${uhr(e.zeit)} Uhr · ${Bereiche.stelleText(bereich, stelle)}")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Datum: ${kurzDatum(datum)}${datum.year}", Modifier.weight(1f), color = Farben.muted)
        BtnText("Datum ändern", { datumDialog = true })
    }
    if (datum != e.datum) Nachtragen.zuDichtHinweis(stand.eintraege, datum, ohneId = e.id, tage = stand.tage)?.let { Text(it, color = Farben.rest, fontSize = 14.sp) }
    if (datumDialog) DatumDialog(datum, heute, { datum = it }, { datumDialog = false })
    AbschnittTitel("Stelle antippen")
    KoerperWahl(stand, heute, bereich, stelle) { bereich = it.bereich; stelle = it.stelle }
    if (rx) { AbschnittTitel("Hautreaktion"); ReaktionChips(reaktion, { reaktion = it }) }
    if (nz) { AbschnittTitel("Notiz"); NotizFeld(notiz, "z. B. Rötung 3 cm, nach 1 Tag weg") { notiz = it } }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        BtnText("Löschen", { vm.loeschen(e); nav.zu() }, Modifier.weight(1f))
        BtnGross("Speichern", null, {
            // Bei ausgeschalteter Erfassung bleiben gespeicherte Reaktion/Notiz unangetastet
            vm.aendern(e.copy(datum = datum, bereich = bereich, stelle = stelle,
                reaktion = if (rx) reaktion else e.reaktion, notiz = if (nz) notiz.trim() else e.notiz))
            nav.zu()
        }, Modifier.weight(1f), hoehe = 48.dp)
    }
}

// ===================== Bereich (Körperkarte) =====================
@Composable
fun BereichBlatt(b: Blatt.BereichBlatt, stand: Datenstand, heute: LocalDate, vm: MainViewModel, nav: Navigation) {
    var stelle by remember(b) { mutableStateOf(b.stelle) }
    val ber = Bereiche.von(b.bereich)
    val l = Rotation.letzterImBereich(stand.eintraege, b.bereich)
    val rx = stand.einst.erfassungReaktion
    val nz = stand.einst.erfassungNotiz
    BlattTitel(ber.name, if (l != null) "Bereich zuletzt ${kurzDatum(l.datum)} · Stelle ${l.stelle + 1}" else "Bereich noch nie genutzt")
    if (b.bereich in stand.einst.ausgeschlossen) {
        Hinweiszeile("Bereich ist ausgeschlossen", "Erscheint auf der Karte grau und wird übersprungen, wenn der Plan an ist", Ikone.VERBOT) {
            BtnText("Aufnehmen", { vm.aufnehmen(b.bereich) })
        }
    }
    StellenGrid(stand, heute, b.bereich, stelle) { stelle = it }
    val s = stelle ?: return
    val e = Rotation.letzteNutzung(stand.eintraege, b.bereich, s)
    val gemieden = stand.meiden.firstOrNull { it.bereich == b.bereich && it.stelle == s }
    val notizE = stand.eintraege.filter { it.bereich == b.bereich && it.stelle == s && it.notiz.isNotBlank() }.maxByOrNull { it.datum }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Farben.surface)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)) {
            Text("Stelle ${s + 1}", fontWeight = FontWeight.Bold)
            Text(
                (if (e != null) "Zuletzt ${wochentag(e.datum)}, ${kurzDatum(e.datum)} (${vorText(ChronoUnit.DAYS.between(e.datum, heute))})" else "Noch nie genutzt") +
                    (if (rx && e?.reaktion != null) " · ${e.reaktion}" else ""),
                color = Farben.muted, fontSize = 14.sp,
            )
            if (gemieden != null) Text("gemieden seit ${kurzDatum(gemieden.seit)}", color = Farben.rest, fontSize = 14.sp)
        }
        if (nz && notizE != null) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Farben.surface2).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Ikon(Ikone.NOTIZ, farbe = Farben.primary, groesse = 18.dp)
                Column {
                    Text(notizE.notiz, fontSize = 14.sp)
                    Text("Notiz vom ${kurzDatum(notizE.datum)}", color = Farben.muted, fontSize = 12.sp)
                }
            }
        }
        Zeile("Gerade meiden", if (stand.einst.vorschlagAn) "Wird im Plan übersprungen" else "Wird auf der Karte markiert") {
            Schalter(gemieden != null, "Stelle gerade meiden") { vm.meiden(b.bereich, s, it) }
        }
        if (rx) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Hautreaktion notieren")
                ReaktionChips(e?.reaktion, { r -> if (e != null) vm.reaktionSetzen(e, r) }, enabled = e != null)
            }
        }
    }
    if (stand.eintraege.none { it.datum == heute }) {
        BtnTonal("Für heute wählen", Ikone.SPRITZE, { nav.oeffne(Blatt.Bestaetigen(b.bereich, s)) })
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { BtnText("Schließen", { nav.zu() }) }
}

// ===================== Vorrat =====================
@Composable
fun VorratBlatt(formPackungStart: Boolean, stand: Datenstand, heute: LocalDate, vm: MainViewModel, nav: Navigation) {
    var form by remember { mutableStateOf(if (formPackungStart) "packung" else null) }
    val n = Rhythmus.naechsterTag(stand.eintraege, stand.einst.anker, heute, stand.tage)
    val v = Vorrat.berechne(stand.packungen, stand.eintraege, stand.verworfen, n, heute, stand.einst.warnTage, stand.tage)
    BlattTitel("Vorrat")
    if (v != null) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${v.rest}", fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 42.sp)
            Text(if (v.rest == 1) "Einheit übrig" else "Einheiten übrig", color = Farben.muted)
        }
        Row {
            Text(v.bis?.let { "Reicht bis ca. ${wochentag(it, true)}, ${kurzDatum(it)} (${v.tage} Tage)" } ?: "Vorrat aufgebraucht", color = Farben.muted)
            if (v.knapp) Text(" · Nachbestellen", color = Farben.rest, fontWeight = FontWeight.Bold)
        }
    } else {
        Text("Noch keine Packung erfasst. Trag die erste Packung ein, dann zeigt die App, wie lange der Vorrat reicht.", color = Farben.muted)
    }
    when (form) {
        "packung" -> PackungForm(heute, stand.einst.packungsgroessen, { form = null }) { start, inhalt -> vm.packungNeu(start, inhalt); form = null }
        "verworfen" -> VerworfenForm({ form = null }) { g -> vm.verworfenNeu(g); form = null }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BtnOutline("Neue Packung", Ikone.BOX, { form = "packung" }, Modifier.weight(1f))
            BtnOutline("Verworfen", Ikone.MINUS, { form = "verworfen" }, Modifier.weight(1f))
        }
    }
    if (v != null) {
        AbschnittTitel("Packungen")
        Liste {
            v.packungen.reversed().forEach { p ->
                ListenEintrag(
                    "%02d.".format(p.packung.start.dayOfMonth), monatName(p.packung.start, true),
                    "${p.packung.inhalt} Einheiten", "Start ${kurzDatum(p.packung.start)}${p.packung.start.year}",
                ) { ChipKlein(if (p.uebrig > 0) "noch ${p.uebrig}" else "aufgebraucht") }
            }
        }
    }
    AbschnittTitel("Verworfen")
    Liste {
        if (stand.verworfen.isEmpty()) ListenEintrag("", "", "", "Nichts verworfen") {}
        stand.verworfen.reversed().forEach { x ->
            ListenEintrag("%02d.".format(x.datum.dayOfMonth), monatName(x.datum, true), x.grund, null, gedimmt = true) { ChipKlein("−1") }
        }
    }
    BtnText("Schließen", { nav.zu() })
}

@Composable
private fun PackungForm(heute: LocalDate, schnellwahl: List<Int>, abbrechen: () -> Unit, ok: (LocalDate, Int) -> Unit) {
    var start by remember { mutableStateOf(heute) }
    var inhalt by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Farben.surface).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Neue Packung", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Startdatum", color = Farben.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                BtnText("${kurzDatum(start)}${start.year}", { dialog = true })
            }
            OutlinedTextField(
                inhalt, { t -> inhalt = t.filter { it.isDigit() }.take(3); fehler = false }, Modifier.weight(1f),
                label = { Text("Inhalt (Einheiten)") }, singleLine = true, isError = fehler,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        if (dialog) DatumDialog(start, heute, { start = it }, { dialog = false })
        // Schnellwahl aus den Einstellungen (leer = nur freie Eingabe)
        if (schnellwahl.isNotEmpty()) Chips {
            schnellwahl.forEach { m -> FChip("$m Stück", inhalt == "$m", { inhalt = "$m"; fehler = false }) }
        }
        if (fehler) Text("Bitte 1 bis 200 Einheiten eingeben", color = Farben.fresh, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BtnText("Abbrechen", abbrechen, Modifier.weight(1f))
            BtnGross("Hinzufügen", null, {
                val n = inhalt.toIntOrNull()
                if (Vorrat.inhaltGueltig(n)) ok(start, n!!) else fehler = true
            }, Modifier.weight(1f), hoehe = 44.dp)
        }
    }
}

@Composable
private fun VerworfenForm(abbrechen: () -> Unit, ok: (String) -> Unit) {
    var grund by remember { mutableStateOf(VERWORFEN_GRUENDE.first()) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Farben.surface).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Einheit verworfen", fontWeight = FontWeight.Bold)
        Text("Zählt vom Vorrat ab, ist aber keine Injektion.", color = Farben.muted, fontSize = 13.sp)
        Chips { VERWORFEN_GRUENDE.forEach { g -> FChip(g, grund == g, { grund = g }) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BtnText("Abbrechen", abbrechen, Modifier.weight(1f))
            BtnGross("Eintragen", null, { ok(grund) }, Modifier.weight(1f), hoehe = 44.dp)
        }
    }
}

// ===================== Nachbestellen-Schwelle =====================
@Composable
fun WarnBlatt(stand: Datenstand, vm: MainViewModel, nav: Navigation) {
    BlattTitel("Nachbestellen-Hinweis", "Hinweis erscheint, wenn der Vorrat nur noch so lange reicht")
    Chips {
        Einstellungen.WARN_STUFEN.forEach { t -> FChip("$t Tage", t == stand.einst.warnTage, { vm.warnTage(t); nav.zu() }) }
    }
    BtnText("Schließen", { nav.zu() })
}

// ===================== Listen-Bausteine =====================
@Composable
fun Liste(inhalt: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Farben.surface)) { inhalt() }
}

@Composable
fun ListenEintrag(
    tag: String, unterTag: String, titel: String, unter: String?, gedimmt: Boolean = false,
    onClick: (() -> Unit)? = null, titelZusatz: @Composable () -> Unit = {}, rechts: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.widthIn(min = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tag, fontFamily = Mono, fontWeight = FontWeight.Medium, fontSize = 18.sp)
            Text(unterTag, color = Farben.muted, fontSize = 12.sp, fontFamily = Mono)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(titel, fontWeight = FontWeight.SemiBold, color = if (gedimmt) Farben.muted else Farben.text)
                titelZusatz()
            }
            if (unter != null) Text(unter, color = Farben.muted, fontSize = 13.sp)
        }
        rechts()
    }
}

// ===================== PDF für die Praxis =====================
@Composable
fun PdfBlatt(stand: Datenstand, export: ExportHelfer, nav: Navigation) {
    var zeitraum by remember { mutableStateOf(de.marceldiy.meditagebuch.domain.Zeitraum.DREI) }
    BlattTitel("PDF für die Praxis", "Liste der Injektionen mit Kennzahlen. Zum Teilen per Mail, Messenger oder Drucker.")
    AbschnittTitel("Zeitraum")
    Chips { de.marceldiy.meditagebuch.domain.Zeitraum.entries.forEach { z -> FChip(z.label, zeitraum == z, { zeitraum = z }) } }
    if (stand.einst.erfassungReaktion || stand.einst.erfassungNotiz)
        Text("Hautreaktionen und Notizen werden mit ausgegeben, weil ihre Erfassung eingeschaltet ist.", color = Farben.muted, fontSize = 13.sp)
    BtnGross("Erstellen und teilen", Ikone.PDF, { export.pdfTeilen(stand, zeitraum); nav.zu() })
    BtnText("Schließen", { nav.zu() })
}
