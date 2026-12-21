package de.marceldiy.meditagebuch.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.pm.PackageManager
import de.marceldiy.meditagebuch.domain.WebDav
import de.marceldiy.meditagebuch.domain.Einstellungen
import de.marceldiy.meditagebuch.domain.Marke
import de.marceldiy.meditagebuch.domain.Texte
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.marceldiy.meditagebuch.data.Datenstand
import de.marceldiy.meditagebuch.domain.Bereiche
import de.marceldiy.meditagebuch.domain.Eintrag
import de.marceldiy.meditagebuch.domain.Export
import de.marceldiy.meditagebuch.domain.Nachtragen
import de.marceldiy.meditagebuch.domain.Rhythmus
import de.marceldiy.meditagebuch.domain.Vorrat
import de.marceldiy.meditagebuch.erinnerung.Erinnerung
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UhrzeitDialog(start: LocalTime, onWahl: (LocalTime) -> Unit, onZu: () -> Unit) {
    val st = rememberTimePickerState(start.hour, start.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onZu,
        title = { Text("Erinnerungszeit") },
        text = { TimePicker(st) },
        confirmButton = { TextButton({ onWahl(LocalTime.of(st.hour, st.minute)); onZu() }) { Text("OK") } },
        dismissButton = { TextButton(onZu) { Text("Abbrechen") } },
        containerColor = Farben.surface2,
    )
}

@Composable
fun EinstellungenSeite(stand: Datenstand, vm: MainViewModel, nav: Navigation) {
    val ctx = LocalContext.current
    val e = stand.einst
    var uhrDialog by remember { mutableStateOf(false) }
    var akkuFrei by remember { mutableStateOf(Erinnerung.pruefen(ctx).first { it.name == "Akku" }.stufe == Erinnerung.Stufe.OK) }
    LifecycleResumeEffect(Unit) {
        akkuFrei = Erinnerung.pruefen(ctx).first { it.name == "Akku" }.stufe == Erinnerung.Stufe.OK
        onPauseOrDispose { }
    }

    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).border(1.dp, Farben.ok, RoundedCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Ikon(Ikone.HANDY, farbe = Farben.ok, groesse = 26.dp)
        Column {
            Text("Alle Daten bleiben auf diesem Handy.", fontWeight = FontWeight.Bold)
            Text("Kein Konto, keine Cloud. Kopien gehen nur dorthin, wo du sie hinschickst.", color = Farben.muted, fontSize = 14.sp)
        }
    }

    // Medikamentenname: gespeichert beim Verlassen des Feldes oder der Seite
    var medikament by remember { mutableStateOf(e.medikament) }
    val nameSpeichern by rememberUpdatedState({ vm.medikament(medikament) })
    DisposableEffect(Unit) { onDispose { nameSpeichern() } }

    Gruppe("Erinnerung") {
        Zeile("Rhythmus", "Abstand zwischen zwei Injektionen", Ikone.VERLAUF, onClick = { nav.oeffne(Blatt.RhythmusWahl) }) {
            Text(Rhythmus.text(e.rhythmusTage), fontWeight = FontWeight.Medium, color = Farben.primary)
        }
        Zeile("Uhrzeit", Rhythmus.text(e.rhythmusTage), Ikone.UHR, trenner = true, onClick = { uhrDialog = true }) {
            Text(uhr(e.uhrzeit), fontFamily = Mono, fontWeight = FontWeight.Medium, color = Farben.primary)
        }
        Zeile("Vorab-Erinnerung", if (e.vorab) "30 Minuten vorher" else "Aus", Ikone.GLOCKE, trenner = true) {
            Schalter(e.vorab, "Vorab-Erinnerung") { vm.vorab(it) }
        }
        HorizontalDivider(color = Farben.surface3)
        Feld("Medikament (optional)", medikament, "z. B. Mein Medikament", tastatur = KeyboardType.Text, onFertig = nameSpeichern) { medikament = it }
        Zeile(
            "Name in der Erinnerung zeigen",
            when {
                !e.nameInBenachrichtigung -> "Neutral: „${Texte.NEUTRAL}“"
                e.medikament.isBlank() -> "Erst oben einen Namen eintragen, bis dahin „${Texte.NEUTRAL}“"
                else -> "„${Texte.erinnerungTitel(e)}“"
            },
            Ikone.NOTIZ,
        ) {
            Schalter(e.nameInBenachrichtigung, "Medikamentenname in der Erinnerung") { vm.nameInBenachrichtigung(it) }
        }
        Zeile(
            "Akku: nicht einschränken",
            if (akkuFrei) "Erledigt: Die App darf im Hintergrund erinnern"
            else "Antippen. Bei Samsung zusätzlich: Akku → Hintergrundnutzung → App nicht unter „Schlafende Apps“",
            Ikone.AKKU, trenner = true,
            onClick = { starte(ctx, Erinnerung.akkuIntent(ctx)) },
        ) { Box(Modifier.size(10.dp).clip(CircleShape).background(if (akkuFrei) Farben.ok else Farben.rest)) }
    }
    if (uhrDialog) UhrzeitDialog(e.uhrzeit, { vm.uhrzeit(it) }, { uhrDialog = false })

    Gruppe("Erfassung") {
        Zeile("Hautreaktionen erfassen", "Auswahl wie Rötung oder Schwellung", Ikone.ZIEL) {
            Schalter(e.erfassungReaktion, "Hautreaktionen erfassen") { vm.erfassungReaktion(it) }
        }
        Zeile("Notizen erfassen", "Freitext zu jeder Injektion", Ikone.NOTIZ, trenner = true) {
            Schalter(e.erfassungNotiz, "Notizen erfassen") { vm.erfassungNotiz(it) }
        }
    }

    val v = Vorrat.berechne(stand.packungen, stand.eintraege, stand.verworfen,
        Rhythmus.naechsterTag(stand.eintraege, e.anker, LocalDate.now(), e.rhythmusTage), LocalDate.now(), e.warnTage, e.rhythmusTage)
    Gruppe("Vorrat") {
        Zeile("Nachbestellen-Hinweis", "Wenn der Vorrat nur noch so lange reicht", Ikone.WARN, onClick = { nav.oeffne(Blatt.Warn) }) {
            Text("${e.warnTage} Tage", fontFamily = Mono, fontWeight = FontWeight.Medium, color = Farben.primary)
        }
        Zeile(
            "Packungen & Verworfenes",
            if (v == null) "Noch keine Packung erfasst" else "${stand.packungen.size} ${if (stand.packungen.size == 1) "Packung" else "Packungen"} · ${stand.verworfen.size} verworfen · ${v.rest} übrig",
            Ikone.BOX, trenner = true, onClick = { nav.oeffne(Blatt.VorratBlatt(formPackung = v == null)) },
        )
        Zeile(
            "Packungsgrößen zur Schnellwahl",
            if (e.packungsgroessen.isEmpty()) "Keine, nur freie Eingabe" else e.packungsgroessen.joinToString(" · ") { "$it Stück" },
            Ikone.BOX, trenner = true, onClick = { nav.oeffne(Blatt.PackungsWahl) },
        )
    }

    Gruppe("Injektionsbereiche") {
        Bereiche.GRUPPEN.forEachIndexed { i, (name, k) ->
            if (i > 0) HorizontalDivider(color = Farben.surface3)
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("r" to "Rechts", "l" to "Links").forEach { (s, t) ->
                        val id = "$k-$s"
                        val an = id !in e.ausgeschlossen
                        FChip(t, an, { vm.ausschliessenUmschalten(id) }, ikon = if (an) Ikone.HAKEN else null)
                    }
                }
            }
        }
        HorizontalDivider(color = Farben.surface3)
        Text(
            "${8 - e.ausgeschlossen.size} von 8 Bereichen aktiv · Ausgeschlossene erscheinen auf der Karte grau und werden übersprungen, wenn der Plan an ist.",
            color = Farben.muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp),
        )
    }

    PlanGruppe(e, vm)

    WebDavGruppe(stand, vm)

    Gruppe("Daten exportieren") {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BtnOutline("CSV", Ikone.DOWNLOAD, { nav.oeffne(Blatt.Export("CSV")) }, Modifier.weight(1f))
            BtnOutline("JSON", Ikone.DOWNLOAD, { nav.oeffne(Blatt.Export("JSON")) }, Modifier.weight(1f))
        }
    }

    // Version; 7× tippen schaltet die Test-Erinnerung frei
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
    var tipps by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Ersetzt keine ärztliche Beratung", color = Farben.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Text("Version $version", color = Farben.muted, fontSize = 13.sp, fontFamily = Mono,
            modifier = Modifier.clickable { tipps++; if (tipps == 7) vm.meldung("Test-Funktionen freigeschaltet") }.padding(8.dp))
        if (tipps >= 7) BtnOutline("Test-Erinnerung in 1 Minute", Ikone.GLOCKE, { vm.testErinnerung() })
    }
}

// ===================== Plan: nächste Stelle und Reihenfolge =====================
@Composable
private fun PlanGruppe(e: Einstellungen, vm: MainViewModel) {
    Gruppe("Dein Plan") {
        Zeile("Nächste Stelle laut Plan zeigen", if (e.vorschlagAn) "Reihum durch die Bereiche in deiner Reihenfolge" else "Aus, du wählst die Stelle jedes Mal selbst", Ikone.ZIEL) {
            Schalter(e.vorschlagAn, "Nächste Stelle laut Plan zeigen") { vm.vorschlagAn(it) }
        }
        if (e.vorschlagAn) {
            HorizontalDivider(color = Farben.surface3)
            e.reihenfolge.forEachIndexed { i, id ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}.", fontFamily = Mono, color = Farben.muted, modifier = Modifier.width(32.dp))
                    Text(Bereiche.von(id).name, Modifier.weight(1f), color = if (id in e.ausgeschlossen) Farben.muted else Farben.text)
                    IconButton({ vm.verschieben(id, -1) }, enabled = i > 0) { Ikon(Ikone.PFEIL_O, groesse = 20.dp) }
                    IconButton({ vm.verschieben(id, 1) }, enabled = i < e.reihenfolge.size - 1) { Ikon(Ikone.PFEIL_U, groesse = 20.dp) }
                }
            }
            HorizontalDivider(color = Farben.surface3)
            Text(
                "Vorlage ist das Schema, das in vielen Packungsbeilagen steht: Oberarme, Bauch, Oberschenkel, Gesäß, jeweils rechts und dann links. " +
                    "Stimme die Reihenfolge mit deiner Praxis ab.",
                color = Farben.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            )
            Box(Modifier.padding(start = 8.dp, bottom = 8.dp)) {
                BtnText("Vorlage wiederherstellen", { vm.reihenfolgeVorlage() })
            }
        }
    }
}

// ===================== Rhythmus und Packungsgrößen =====================
@Composable
fun RhythmusBlatt(stand: Datenstand, vm: MainViewModel, nav: Navigation) {
    BlattTitel("Rhythmus", "Wie viele Tage liegen zwischen zwei Injektionen? Das steht in der Packungsbeilage oder kommt aus deiner Praxis.")
    Chips {
        (Rhythmus.MIN_TAGE..Rhythmus.MAX_TAGE).forEach { t ->
            FChip(Rhythmus.text(t), t == stand.einst.rhythmusTage, { vm.rhythmus(t); nav.zu() })
        }
    }
    BtnText("Schließen", { nav.zu() })
}

@Composable
fun PackungenBlatt(stand: Datenstand, vm: MainViewModel, nav: Navigation) {
    var text by remember { mutableStateOf(stand.einst.packungsgroessen.joinToString(", ")) }
    val werte = Vorrat.groessenAusText(text)
    BlattTitel("Packungsgrößen", "Bis zu ${Vorrat.MAX_SCHNELLWAHL} Größen als Schnellwahl beim Erfassen einer Packung. Leer lassen, wenn du lieber jedes Mal tippst.")
    OutlinedTextField(
        text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Stückzahlen, mit Komma getrennt") },
        placeholder = { Text("z. B. 14, 28") }, singleLine = true, isError = werte == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Farben.bg, focusedContainerColor = Farben.bg, unfocusedBorderColor = Farben.outline),
    )
    if (werte == null) Text("Nur ganze Zahlen von 1 bis 200, höchstens ${Vorrat.MAX_SCHNELLWAHL} Werte", color = Farben.fresh, fontSize = 13.sp)
    BtnGross("Speichern", Ikone.CHECK, { if (werte != null) { vm.packungsgroessen(werte); nav.zu() } }, enabled = werte != null)
    BtnText("Schließen", { nav.zu() })
}

// ===================== Export-Auswahl =====================
@Composable
fun ExportBlatt(art: String, stand: Datenstand, export: ExportHelfer, nav: Navigation) {
    val csv = art == "CSV"
    BlattTitel(
        if (csv) "CSV exportieren" else "JSON-Sicherung",
        if (csv) "Tabelle aller Einträge und verworfenen Einheiten. Öffnet sich in Excel oder LibreOffice."
        else "Vollständige Sicherung aller Daten und Einstellungen (ohne Passwörter).",
    )
    fun inhalt() = if (csv) Export.csv(stand.bestand()) else Export.json(stand.bestand(), LocalDateTime.now())
    val name = Export.dateiname(if (csv) "csv" else "json", LocalDate.now())
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BtnOutline("Als Datei speichern", Ikone.DOWNLOAD, { export.speichern(csv, inhalt(), name); nav.zu() }, Modifier.weight(1f))
        BtnOutline("Teilen", Ikone.PFEIL_R, { export.teilen(csv, inhalt(), name); nav.zu() }, Modifier.weight(1f))
    }
    BtnText("Schließen", { nav.zu() })
}

// ===================== Ersteinrichtung =====================
@Composable
fun Einrichtung(vm: MainViewModel, heute: LocalDate) {
    val ctx = LocalContext.current
    var medikament by remember { mutableStateOf("") }
    var tage by remember { mutableIntStateOf(Rhythmus.STANDARD_TAGE) }
    var plan by remember { mutableStateOf(true) }
    var startHeute by remember { mutableStateOf(false) }
    var letzte by remember { mutableStateOf(heute) }
    var chip by remember { mutableStateOf(Nachtragen.DatumChip.HEUTE) }
    var datumDialog by remember { mutableStateOf(false) }
    var bereich by remember { mutableStateOf<String?>(null) }
    var stelle by remember { mutableStateOf<Int?>(null) }
    var uhrzeit by remember { mutableStateOf(LocalTime.of(20, 0)) }
    var uhrDialog by remember { mutableStateOf(false) }
    var pruef by remember { mutableStateOf(Erinnerung.pruefen(ctx)) }
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { pruef = Erinnerung.pruefen(ctx) }
    LifecycleResumeEffect(Unit) { pruef = Erinnerung.pruefen(ctx); onPauseOrDispose { } }
    val leer = remember { Datenstand(geladen = true) }
    var nr = 0

    Column(
        Modifier.fillMaxSize().background(Farben.bg).systemBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Willkommen im ${Marke.NAME}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp)
        Text("Ein paar kurze Fragen, dann erinnert dich die App in deinem Rhythmus. Alle Daten bleiben auf diesem Handy.",
            color = Farben.muted)

        Schritt(++nr, "Dein Medikament (optional)") {
            OutlinedTextField(
                medikament, { medikament = it }, Modifier.fillMaxWidth(), placeholder = { Text("z. B. Mein Medikament") }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Farben.bg, focusedContainerColor = Farben.bg, unfocusedBorderColor = Farben.outline),
            )
            Text("Steht dann in der Erinnerung und im PDF. Leer lassen geht auch.", color = Farben.muted, fontSize = 14.sp)
        }

        Schritt(++nr, "Wie oft?") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BtnOutline("−", null, { tage = (tage - 1).coerceAtLeast(Rhythmus.MIN_TAGE) })
                Text(Rhythmus.text(tage), Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                BtnOutline("+", null, { tage = (tage + 1).coerceAtMost(Rhythmus.MAX_TAGE) })
            }
            Text("Das steht in der Packungsbeilage oder kommt aus deiner Praxis. Später in den Einstellungen änderbar.", color = Farben.muted, fontSize = 14.sp)
        }

        Schritt(++nr, "Wann war die letzte Injektion?") {
            Chips {
                FChip("Ich starte heute", startHeute, { startHeute = true })
                listOf(Nachtragen.DatumChip.HEUTE, Nachtragen.DatumChip.GESTERN, Nachtragen.DatumChip.VORGESTERN).forEach { c ->
                    FChip(c.label, !startHeute && chip == c, { startHeute = false; chip = c; letzte = Nachtragen.datumFuer(c, heute) })
                }
                FChip(if (!startHeute && chip == Nachtragen.DatumChip.DATUM) kurzDatum(letzte) else "Datum…",
                    !startHeute && chip == Nachtragen.DatumChip.DATUM, { datumDialog = true })
            }
            if (datumDialog) DatumDialog(letzte, heute, { startHeute = false; letzte = it; chip = Nachtragen.chipFuer(it, heute) }, { datumDialog = false })
            val naechste = letzte.plusDays(tage.toLong())
            Text(
                if (startHeute) "Die erste Injektion ist heute fällig."
                else "Nächste Injektion: ${wochentag(naechste, true)}, ${kurzDatum(naechste)}",
                color = Farben.muted, fontSize = 14.sp,
            )
        }

        Schritt(++nr, "Nächste Stelle nach deinem Plan zeigen?") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (plan) "Ja, nächste Stelle zeigen" else "Nein, ich wähle selbst", Modifier.weight(1f))
                Schalter(plan, "Nächste Stelle laut Plan zeigen") { plan = it }
            }
            Text(
                "Die App geht reihum durch die Bereiche in deiner Reihenfolge und zeigt die nächste Stelle. Vorlage ist das Schema " +
                    "vieler Packungsbeilagen, die Reihenfolge änderst du in den Einstellungen. Stimme deinen Plan mit deiner Praxis ab.",
                color = Farben.muted, fontSize = 14.sp,
            )
        }

        if (!startHeute) Schritt(++nr, "Welche Stelle war das? (optional)") {
            Text(
                if (plan) "Dann setzt dein Plan dort fort. Ohne Angabe beginnt er beim ersten Bereich, Stelle 1."
                else "Wird als erster Eintrag gespeichert.",
                color = Farben.muted, fontSize = 14.sp,
            )
            Chips {
                FChip("Weiß ich nicht", bereich == null, { bereich = null; stelle = null })
                Bereiche.ALLE.forEach { b -> FChip(b.kurz, bereich == b.id, { bereich = b.id; stelle = 0 }) }
            }
            val b = bereich
            if (b != null) StellenGrid(leer, heute, b, stelle) { stelle = it }
        }

        Schritt(++nr, "Wann soll die Erinnerung kommen?") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${Rhythmus.text(tage)} um", Modifier.weight(1f))
                BtnText(uhr(uhrzeit) + " Uhr", { uhrDialog = true })
            }
            if (uhrDialog) UhrzeitDialog(uhrzeit, { uhrzeit = it }, { uhrDialog = false })
        }

        Schritt(++nr, "Erinnerungen erlauben") {
            pruef.filter { it.name != "Kanal" }.forEach { p ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = p.stufe != Erinnerung.Stufe.OK) {
                        if (p.name == "Benachrichtigungen" && Build.VERSION.SDK_INT >= 33) erlaubnis.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else starte(ctx, Erinnerung.einstellungIntent(ctx, p.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(ampel(p.stufe)))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.SemiBold)
                        Text(p.hinweis, color = Farben.muted, fontSize = 13.sp)
                    }
                }
            }
        }

        Text(
            "${Marke.NAME} ist ein Tagebuch mit Erinnerung. Es gibt keine medizinischen Empfehlungen und ersetzt keine Absprache mit deiner Arztpraxis.",
            color = Farben.muted, fontSize = 14.sp,
        )
        BtnGross("Verstanden, los geht’s", Ikone.CHECK, {
            val anker = if (startHeute) heute else letzte.plusDays(tage.toLong())
            val b = bereich
            val s = stelle
            val eintrag = if (!startHeute && b != null && s != null) Eintrag(0, letzte, uhrzeit, b, s) else null
            vm.einrichtungAbschliessen(anker, eintrag, uhrzeit, medikament, tage, plan)
        })
    }
}

@Composable
private fun Schritt(n: Int, titel: String, inhalt: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Farben.surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(26.dp).clip(CircleShape).border(1.dp, Farben.outline, CircleShape), contentAlignment = Alignment.Center) {
                Text("$n", fontFamily = Mono, fontSize = 13.sp)
            }
            Text(titel, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
        inhalt()
    }
}

// ===================== Stufe 2: Export ins Heimnetz (WebDAV) =====================
@Composable
private fun WebDavGruppe(stand: Datenstand, vm: MainViewModel) {
    val ctx = LocalContext.current
    val e = stand.einst
    val laeuft by vm.syncLaeuft.collectAsStateWithLifecycle()
    var url by remember { mutableStateOf(e.webdavUrl) }
    var benutzer by remember { mutableStateOf(e.webdavBenutzer) }
    var passwort by remember { mutableStateOf(vm.passwortKlartext()) }
    var zeigen by remember { mutableStateOf(false) }
    val fokus = LocalFocusManager.current
    // Zugangsdaten nur beim Verlassen eines Feldes, beim Synchronisieren und beim Verlassen der Seite speichern
    val speichern by rememberUpdatedState({ vm.zugangSpeichern(url.trim(), benutzer.trim(), passwort) })
    DisposableEffect(Unit) { onDispose { speichern() } }
    // Android 17: Zugriff aufs lokale Netz ist eine Laufzeit-Berechtigung („Geräte in der Nähe“)
    val lan = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { erlaubt ->
        if (erlaubt) vm.jetztSynchronisieren() else vm.meldung("Ohne „Geräte in der Nähe“ erreicht die App den Server im Heimnetz nicht")
    }
    fun synchronisieren() {
        fokus.clearFocus()
        speichern()
        if (Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(ctx, LAN_RECHT) != PackageManager.PERMISSION_GRANTED
        ) lan.launch(LAN_RECHT) else vm.jetztSynchronisieren()
    }
    Gruppe("Export ins Heimnetz") {
        Zeile("Automatisch sichern", "Nur über WLAN, nach jedem Eintrag", Ikone.WLAN) {
            Schalter(e.autoSicherung, "Automatisch sichern") { vm.autoSicherung(it) }
        }
        Feld("WebDAV-Adresse", url, "https://…/${Marke.DATEI}", onFertig = speichern) { url = it }
        if (WebDav.istUnverschluesselt(url)) Text(
            "Unverschlüsselt (http). Nur im eigenen Heimnetz verwenden.", color = Farben.rest, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Feld("Benutzer", benutzer, "", onFertig = speichern) { benutzer = it }
        Feld("Passwort", passwort, "", passwortFeld = true, zeigen = zeigen, onZeigen = { zeigen = !zeigen }, onFertig = speichern) { passwort = it }
        val statusText = when {
            laeuft -> "Synchronisiere …"
            e.syncZeit == null -> "Noch nicht synchronisiert"
            e.syncOk == true -> "Zuletzt synchronisiert ${if (e.syncZeit.toLocalDate() == LocalDate.now()) "heute" else kurzDatum(e.syncZeit.toLocalDate())} ${uhr(e.syncZeit.toLocalTime())}"
            else -> "Fehler ${kurzDatum(e.syncZeit.toLocalDate())} ${uhr(e.syncZeit.toLocalTime())}: ${e.syncText}"
        }
        val farbe = if (e.syncOk == false && !laeuft) Farben.fresh else Farben.ok
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(farbe.copy(alpha = 0.1f)).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Ikon(Ikone.SYNC, farbe = farbe, groesse = 22.dp)
            Text(statusText, color = farbe, fontSize = 14.sp)
        }
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            BtnOutline("Jetzt synchronisieren", null, { synchronisieren() }, Modifier.fillMaxWidth())
        }
    }
}

private const val LAN_RECHT = "android.permission.ACCESS_LOCAL_NETWORK"

@Composable
private fun Feld(
    label: String, wert: String, platzhalter: String, passwortFeld: Boolean = false, zeigen: Boolean = false,
    onZeigen: () -> Unit = {}, tastatur: KeyboardType = KeyboardType.Uri, onFertig: () -> Unit, onChange: (String) -> Unit,
) {
    val fokus = LocalFocusManager.current
    var hatteFokus by remember { mutableStateOf(false) }
    OutlinedTextField(
        wert, onChange,
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).onFocusChanged {
            // Fokusverlust = Feld verlassen → speichern
            if (hatteFokus && !it.isFocused) onFertig()
            hatteFokus = it.isFocused
        },
        label = { Text(label) }, singleLine = true,
        placeholder = if (platzhalter.isNotEmpty()) ({ Text(platzhalter) }) else null,
        visualTransformation = if (passwortFeld && !zeigen) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (passwortFeld) KeyboardType.Password else tastatur, autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { fokus.clearFocus() }),
        trailingIcon = if (passwortFeld) ({ TextButton(onZeigen) { Text(if (zeigen) "Verbergen" else "Zeigen") } }) else null,
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Farben.bg, focusedContainerColor = Farben.bg, unfocusedBorderColor = Farben.outline),
    )
}
