package de.marceldiy.meditagebuch.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

// ---------- Formatierung (deutsch) ----------
private val DE = Locale.GERMANY
fun kurzDatum(d: LocalDate) = "%02d.%02d.".format(d.dayOfMonth, d.monthValue)
fun wochentag(d: LocalDate, lang: Boolean = false): String =
    d.dayOfWeek.getDisplayName(if (lang) TextStyle.FULL else TextStyle.SHORT, DE).removeSuffix(".")
fun uhr(z: LocalTime) = "%02d:%02d".format(z.hour, z.minute)
fun vorText(t: Long) = when (t) { 0L -> "heute"; 1L -> "gestern"; else -> "vor $t Tagen" }
fun monatName(d: LocalDate, kurz: Boolean = false): String =
    d.month.getDisplayName(if (kurz) TextStyle.SHORT else TextStyle.FULL_STANDALONE, DE)
val WOCHENTAGE_KURZ = DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT, DE).removeSuffix(".") }

// ---------- Icons (eigene Strichpfade, viewBox 24) ----------
object Ikone {
    const val SPRITZE = "m18 2 4 4M20 4l-4 4M14.5 5.5l4 4M16.5 7.5 8 16l-3-3 8.5-8.5M10 11l1.5 1.5M12 9l1.5 1.5M6.5 14.5 2 22l7.5-4.5"
    const val CHECK = "M21.5 12a9.5 9.5 0 1 1-19 0a9.5 9.5 0 1 1 19 0M7.5 12.5l3 3 6-6.5"
    const val HEUTE = "M4 11 12 4.5l8 6.5v9a1 1 0 0 1-1 1h-4.5v-6h-5v6H5a1 1 0 0 1-1-1z"
    const val KARTE = "M14.2 4.5a2.2 2.2 0 1 1-4.4 0a2.2 2.2 0 1 1 4.4 0M6 8.5h12M9 8.5l.5 5.5-1 7.5M15 8.5l-.5 5.5 1 7.5M9.6 14h4.8"
    const val VERLAUF = "M5.5 5h13a2 2 0 0 1 2 2v11.5a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zM3.5 10h17M8 3v4M16 3v4"
    const val EINST = "M4 6h9M17 6h3M4 12h3M11 12h9M4 18h11M19 18h1M17 6a2 2 0 1 1-4 0a2 2 0 1 1 4 0M11 12a2 2 0 1 1-4 0a2 2 0 1 1 4 0M19 18a2 2 0 1 1-4 0a2 2 0 1 1 4 0"
    const val WARN = "M12 3 2 20h20zM12 10v4M12 17.5v.01"
    const val BOX = "M3 8l9-5 9 5v8l-9 5-9-5zM3 8l9 5 9-5M12 13v8"
    const val PFEIL_R = "m9 6 6 6-6 6"
    const val PFEIL_L = "m15 6-6 6 6 6"
    const val PFEIL_O = "m6 15 6-6 6 6"
    const val PFEIL_U = "m6 9 6 6 6-6"
    const val UHR = "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0M12 7v5l3 2"
    const val GLOCKE = "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10.3 21a1.9 1.9 0 0 0 3.4 0"
    const val ZIEL = "M20 12a8 8 0 1 1-16 0a8 8 0 1 1 16 0M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0"
    const val NOTIZ = "M5 4h14v11l-5 5H5zM14 20v-5h5M8.5 9h7M8.5 12.5h4"
    const val HANDY = "M8.5 2h7a2.5 2.5 0 0 1 2.5 2.5v15a2.5 2.5 0 0 1-2.5 2.5h-7A2.5 2.5 0 0 1 6 19.5v-15A2.5 2.5 0 0 1 8.5 2zM10 11.5h4v4h-4zM10.8 11.5V10a1.2 1.2 0 0 1 2.4 0v1.5"
    const val DOWNLOAD = "M12 4v11M7 10l5 5 5-5M5 20h14"
    const val MINUS = "M5 12h14"
    const val HAKEN = "m5 12.5 4.5 4.5L19 7.5"
    const val AKKU = "M9 3h6M7.5 5h9a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-9a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM12 9l-2 4h4l-2 4"
    const val WLAN = "M2 9a15 15 0 0 1 20 0M5.5 12.5a10 10 0 0 1 13 0M9 16a5 5 0 0 1 6 0M12.5 19a.5.5 0 1 1-1 0a.5.5 0 1 1 1 0"
    const val SYNC = "M20 12a8 8 0 0 1-14 5.3M4 12a8 8 0 0 1 14-5.3M18 3v4h-4M6 21v-4h4"
    const val PDF = "M14 3H6a1 1 0 0 0-1 1v16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V8zM14 3v5h5M12 11v6M9 14l3 3 3-3"
    const val VERBOT = "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0M5.6 5.6l12.8 12.8"
}

@Composable
fun Ikon(d: String, modifier: Modifier = Modifier, farbe: Color = Farben.muted, groesse: Dp = 24.dp) {
    val pfad = remember(d) { PathParser().parsePathString(d).toPath() }
    Canvas(modifier.size(groesse)) {
        val s = size.width / 24f
        scale(s, s, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(pfad, farbe, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

// ---------- Bausteine ----------
@Composable
fun KarteBox(modifier: Modifier = Modifier, inhalt: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Farben.surface), content = inhalt)
}

@Composable
fun Gruppe(titel: String, inhalt: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titel.uppercase(), color = Farben.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 6.dp))
        KarteBox(inhalt = inhalt)
    }
}

@Composable
fun Zeile(
    titel: String,
    unter: String? = null,
    ikon: String? = null,
    onClick: (() -> Unit)? = null,
    trenner: Boolean = false,
    rechts: @Composable RowScope.() -> Unit = {},
) {
    if (trenner) HorizontalDivider(color = Farben.surface3)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (ikon != null) Ikon(ikon)
        Column(Modifier.weight(1f)) {
            Text(titel)
            if (unter != null) Text(unter, color = Farben.muted, fontSize = 13.sp)
        }
        rechts()
    }
}

@Composable
fun Schalter(an: Boolean, beschreibung: String, onChange: (Boolean) -> Unit) {
    Switch(
        checked = an, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Farben.onPrimary, checkedTrackColor = Farben.primary,
            uncheckedThumbColor = Farben.muted, uncheckedTrackColor = Farben.surface3, uncheckedBorderColor = Farben.outline,
        ),
        modifier = Modifier.semantics { contentDescription = beschreibung },
    )
}

@Composable
fun FChip(text: String, an: Boolean, onClick: () -> Unit, enabled: Boolean = true, mono: Boolean = false, ikon: String? = null) {
    FilterChip(
        selected = an, onClick = onClick, enabled = enabled,
        label = { Text(text, fontWeight = FontWeight.SemiBold, fontFamily = if (mono) Mono else null) },
        leadingIcon = if (ikon != null) ({ Ikon(ikon, farbe = Farben.onPrimaryCont, groesse = 16.dp) }) else null,
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Farben.primaryCont, selectedLabelColor = Farben.onPrimaryCont,
            labelColor = Farben.text,
        ),
        border = FilterChipDefaults.filterChipBorder(enabled = enabled, selected = an, borderColor = Farben.outline, selectedBorderColor = Color.Transparent),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(inhalt: @Composable FlowRowScope.() -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp), content = inhalt)
}

@Composable
fun BtnGross(text: String, ikon: String?, onClick: () -> Unit, modifier: Modifier = Modifier, hoehe: Dp = 56.dp, enabled: Boolean = true) {
    Button(
        onClick, modifier.fillMaxWidth().heightIn(min = hoehe), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Farben.primary, contentColor = Farben.onPrimary),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        if (ikon != null) { Ikon(ikon, farbe = Farben.onPrimary, groesse = 22.dp); Box(Modifier.size(12.dp)) }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@Composable
fun BtnTonal(text: String, ikon: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick, modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Farben.primaryCont, contentColor = Farben.onPrimaryCont),
    ) {
        if (ikon != null) { Ikon(ikon, farbe = Farben.onPrimaryCont, groesse = 22.dp); Box(Modifier.size(10.dp)) }
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BtnText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, farbe: Color = Farben.primary) {
    TextButton(onClick, modifier.heightIn(min = 48.dp)) { Text(text, color = farbe, fontWeight = FontWeight.Bold) }
}

@Composable
fun BtnOutline(text: String, ikon: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick, modifier.heightIn(min = 44.dp), border = BorderStroke(1.dp, Farben.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Farben.text),
    ) {
        if (ikon != null) { Ikon(ikon, farbe = Farben.text, groesse = 20.dp); Box(Modifier.size(8.dp)) }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Hinweiszeile(titel: String, unter: String? = null, ikon: String = Ikone.WARN, ikonFarbe: Color = Farben.rest, onClick: (() -> Unit)? = null, rechts: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Farben.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Ikon(ikon, farbe = ikonFarbe)
        Column(Modifier.weight(1f)) {
            Text(titel)
            if (unter != null) Text(unter, color = Farben.muted, fontSize = 13.sp)
        }
        rechts()
    }
}

@Composable
fun AbschnittTitel(text: String) {
    Text(text, color = Farben.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}

@Composable
fun Pill(text: String, farbe: Color = Farben.rest) {
    Text(
        text, color = farbe, fontWeight = FontWeight.Bold, fontSize = 12.sp,
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(farbe.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun ChipKlein(text: String, warn: Boolean = false) {
    val m = Modifier.clip(RoundedCornerShape(8.dp))
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        color = if (warn) Farben.fresh else Farben.muted,
        modifier = (if (warn) m.background(Farben.fresh.copy(alpha = 0.16f)) else m.border(1.dp, Farben.outline, RoundedCornerShape(8.dp)))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Systemeinstellung öffnen; fehlt die Seite auf dem Gerät, kurzer Hinweis statt Absturz. */
fun starte(ctx: android.content.Context, intent: android.content.Intent) {
    try {
        ctx.startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(ctx, "Diese Einstellung gibt es auf diesem Gerät nicht.", android.widget.Toast.LENGTH_SHORT).show()
    }
}
