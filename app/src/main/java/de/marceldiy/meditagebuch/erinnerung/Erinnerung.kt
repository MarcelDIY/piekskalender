package de.marceldiy.meditagebuch.erinnerung

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.marceldiy.meditagebuch.MainActivity
import de.marceldiy.meditagebuch.R
import de.marceldiy.meditagebuch.data.Datenstand
import de.marceldiy.meditagebuch.data.Repository
import de.marceldiy.meditagebuch.domain.AlarmTyp
import de.marceldiy.meditagebuch.domain.Bereiche
import de.marceldiy.meditagebuch.domain.Einstellungen
import de.marceldiy.meditagebuch.domain.HeuteNicht
import de.marceldiy.meditagebuch.domain.Rhythmus
import de.marceldiy.meditagebuch.domain.Marke
import de.marceldiy.meditagebuch.domain.Texte
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Erinnerungen über AlarmManager.setAlarmClock (Doze-fest). Geplant wird immer nur der nächste Zyklus;
 * nach jedem Auslösen, bei Datenänderung, App-Start, Neustart, Update und Zeitänderung wird neu geplant.
 */
object Erinnerung {
    const val KANAL = "erinnerung"
    const val AKTION_ALARM = "de.marceldiy.meditagebuch.ALARM"
    const val AKTION_SPAETER = "de.marceldiy.meditagebuch.SPAETER"
    const val AKTION_VERSTANDEN = "de.marceldiy.meditagebuch.VERSTANDEN"
    const val AKTION_HEUTE_NICHT = "de.marceldiy.meditagebuch.HEUTE_NICHT"
    const val HEUTE_NICHT_TEXT = "Heute nicht mehr erinnern"
    /** Datum des Alarms (ISO) an der Aktion „Heute nicht mehr erinnern“ – Mitternacht-Schutz. */
    const val EXTRA_DATUM = "alarm_datum"
    const val EXTRA_NOTIF = "notif_id"
    const val EXTRA_TYP = "typ"
    const val EXTRA_OEFFNEN = "oeffne_bestaetigen"
    const val NOTIF_HAUPT = 1
    const val NOTIF_VORAB = 2
    private const val SPAETER_MINUTEN = 30L

    // Request-Codes der PendingIntents
    private const val RC_VORAB = 10
    private const val RC_HAUPT = 11
    private const val RC_SPAETER = 12
    private const val RC_TEST = 13

    private val hintergrund = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun kanalAnlegen(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) == null) {
            val k = NotificationChannel(KANAL, "Erinnerung", NotificationManager.IMPORTANCE_HIGH)
            k.description = "Erinnerung an die Injektion"
            k.lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            nm.createNotificationChannel(k)
        }
    }

    private fun alarmIntent(ctx: Context, typ: String, rc: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, rc,
            Intent(ctx, AlarmEmpfaenger::class.java).setAction(AKTION_ALARM).putExtra(EXTRA_TYP, typ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun appOeffnen(ctx: Context, bestaetigen: Boolean, rc: Int): PendingIntent =
        PendingIntent.getActivity(
            ctx, rc,
            Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_OEFFNEN, bestaetigen),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun exakteAlarmeErlaubt(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun stellen(ctx: Context, zeitpunkt: ZonedDateTime, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val ms = zeitpunkt.toInstant().toEpochMilli()
        try {
            if (exakteAlarmeErlaubt(ctx)) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(ms, appOeffnen(ctx, false, 20)), pi)
                return
            }
        } catch (_: SecurityException) {
            // Erlaubnis zwischenzeitlich entzogen → Rückfall unten
        }
        // Rückfall ohne Erlaubnis für exakte Alarme: ungenau, aber Doze-tauglich
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
    }

    /** Plant die nächsten Alarme neu; liefert den Zeitpunkt der nächsten Haupt-Erinnerung. */
    fun planen(ctx: Context, stand: Datenstand, jetzt: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val vorab = alarmIntent(ctx, AlarmTyp.VORAB.name, RC_VORAB)
        val haupt = alarmIntent(ctx, AlarmTyp.HAUPT.name, RC_HAUPT)
        am.cancel(vorab)
        am.cancel(haupt)
        if (!stand.einst.einrichtungFertig) return null
        // Heute schon eingetragen → offene Erinnerungen und „später“ wegräumen
        if (stand.eintraege.any { it.datum == jetzt.toLocalDate() }) {
            am.cancel(alarmIntent(ctx, "SPAETER", RC_SPAETER))
            NotificationManagerCompat.from(ctx).cancel(NOTIF_HAUPT)
            NotificationManagerCompat.from(ctx).cancel(NOTIF_VORAB)
        }
        val alarme = Rhythmus.naechsteAlarme(jetzt, stand.eintraege, stand.einst)
        alarme.forEach { a -> stellen(ctx, a.zeitpunkt, if (a.typ == AlarmTyp.VORAB) vorab else haupt) }
        return alarme.lastOrNull()?.zeitpunkt
    }

    /** Neu planen im Hintergrund (Receiver, App-Start). */
    fun planenAsync(ctx: Context, fertig: (() -> Unit)? = null) {
        val app = ctx.applicationContext
        hintergrund.launch {
            try { planen(app, Repository(app).jetzt()) } finally { fertig?.invoke() }
        }
    }

    fun spaeter(ctx: Context) {
        stellen(ctx, ZonedDateTime.now().plusMinutes(SPAETER_MINUTEN), alarmIntent(ctx, "SPAETER", RC_SPAETER))
    }

    fun testIn1Minute(ctx: Context) {
        stellen(ctx, ZonedDateTime.now().plusMinutes(1), alarmIntent(ctx, "TEST", RC_TEST))
    }

    /** Zeigt die Benachrichtigung zum Alarm-Typ (HAUPT, VORAB, SPAETER, TEST). */
    fun zeigen(ctx: Context, typ: String, stand: Datenstand) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        kanalAnlegen(ctx)
        val heute = LocalDate.now()
        val erledigt = stand.eintraege.any { it.datum == heute }
        if (erledigt && typ != "TEST") return
        // „Heute nicht mehr erinnern“ gilt für VORAB, HAUPT und SPAETER, nicht für die Test-Erinnerung
        if (HeuteNicht.aktiv(stand.einst.ausgesetztAm, heute) && typ != "TEST") return
        val text = benachrichtigungText(stand)
        val oeffentlich = NotificationCompat.Builder(ctx, KANAL)
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle("${Marke.NAME}: Erinnerung")
            .build()
        val b = NotificationCompat.Builder(ctx, KANAL)
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(oeffentlich)
            .setAutoCancel(true)
        val nm = NotificationManagerCompat.from(ctx)
        try {
            if (typ == AlarmTyp.VORAB.name) {
                b.setContentTitle("In ${Einstellungen.VORAB_MINUTEN} Minuten: Injektion")
                    .setContentIntent(appOeffnen(ctx, false, 21))
                    .addAction(0, "Verstanden", aktion(ctx, AKTION_VERSTANDEN, 31))
                    .addAction(0, HEUTE_NICHT_TEXT, heuteNichtAktion(ctx, heute, NOTIF_VORAB, 33))
                nm.notify(NOTIF_VORAB, b.build())
            } else {
                val titel = Texte.erinnerungTitel(stand.einst)
                b.setContentTitle(if (typ == "TEST") "$titel (Test)" else titel)
                    .setContentIntent(appOeffnen(ctx, false, 22))
                    .addAction(0, "Gespritzt", appOeffnen(ctx, true, 23))
                    .addAction(0, "In 30 Min. erinnern", aktion(ctx, AKTION_SPAETER, 32))
                    // Test-Erinnerung ohne Datum → Aktion schließt nur die Benachrichtigung
                    .addAction(0, HEUTE_NICHT_TEXT,
                        if (typ == "TEST") heuteNichtAktion(ctx, null, NOTIF_HAUPT, 35) else heuteNichtAktion(ctx, heute, NOTIF_HAUPT, 34))
                nm.cancel(NOTIF_VORAB)
                nm.notify(NOTIF_HAUPT, b.build())
            }
        } catch (_: SecurityException) {
            // Benachrichtigungen nicht erlaubt – Statuszeile auf „Heute“ zeigt das an
        }
    }

    /** Text unter dem Titel: Stelle nur, wenn die Plan-Anzeige an ist. */
    private fun benachrichtigungText(stand: Datenstand): String {
        if (!stand.einst.vorschlagAn) return "Zum Eintragen antippen"
        val v = stand.vorschlag() ?: return "Keine Stelle frei. Meiden prüfen"
        return "Nächste laut Plan: ${Bereiche.von(v.bereich).name}, Stelle ${v.stelle + 1}"
    }

    private fun aktion(ctx: Context, action: String, rc: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, rc, Intent(ctx, AktionEmpfaenger::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun heuteNichtAktion(ctx: Context, datum: LocalDate?, notif: Int, rc: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, rc,
            Intent(ctx, AktionEmpfaenger::class.java).setAction(AKTION_HEUTE_NICHT)
                .putExtra(EXTRA_DATUM, datum?.toString()).putExtra(EXTRA_NOTIF, notif),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /**
     * „Heute nicht mehr erinnern“ (Benachrichtigung oder Heute-Karte). Setzt den Tag nur, wenn [alarmDatum] heute ist
     * und heute fällig/überfällig ohne Eintrag ist; dann VORAB/HAUPT/SPAETER löschen, Benachrichtigungen schließen,
     * neu planen. Liefert true, wenn gesetzt wurde.
     */
    suspend fun heuteNicht(ctx: Context, alarmDatum: LocalDate?): Boolean {
        val repo = Repository(ctx)
        val stand = repo.jetzt()
        val heute = LocalDate.now()
        val status = Rhythmus.status(stand.eintraege, stand.einst.anker, heute, stand.tage)
        if (!HeuteNicht.setzenErlaubt(alarmDatum, heute, status)) return false
        repo.setzeAusgesetzt(heute)
        ctx.getSystemService(AlarmManager::class.java).cancel(alarmIntent(ctx, "SPAETER", RC_SPAETER))
        NotificationManagerCompat.from(ctx).cancel(NOTIF_HAUPT)
        NotificationManagerCompat.from(ctx).cancel(NOTIF_VORAB)
        planen(ctx, repo.jetzt())
        return true
    }

    // ---------- Status für die Ampel auf „Heute“ ----------
    enum class Stufe { OK, WARNUNG, FEHLER }

    data class Pruefung(val name: String, val stufe: Stufe, val hinweis: String)

    fun pruefen(ctx: Context): List<Pruefung> {
        val nmc = NotificationManagerCompat.from(ctx)
        val an = nmc.areNotificationsEnabled()
        val kanal = ctx.getSystemService(NotificationManager::class.java).getNotificationChannel(KANAL)
        val wichtig = kanal?.importance ?: NotificationManager.IMPORTANCE_HIGH
        val akku = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
        return listOf(
            Pruefung("Benachrichtigungen", if (an) Stufe.OK else Stufe.FEHLER, if (an) "erlaubt" else "aus, antippen zum Erlauben"),
            Pruefung("Exakte Alarme", if (exakteAlarmeErlaubt(ctx)) Stufe.OK else Stufe.FEHLER,
                if (exakteAlarmeErlaubt(ctx)) "erlaubt" else "nicht erlaubt, antippen"),
            Pruefung("Kanal", when {
                wichtig == NotificationManager.IMPORTANCE_NONE -> Stufe.FEHLER
                wichtig < NotificationManager.IMPORTANCE_HIGH -> Stufe.WARNUNG
                else -> Stufe.OK
            }, if (wichtig >= NotificationManager.IMPORTANCE_HIGH) "hohe Wichtigkeit" else "Wichtigkeit gesenkt, antippen"),
            Pruefung("Akku", if (akku) Stufe.OK else Stufe.WARNUNG, if (akku) "nicht eingeschränkt" else "eingeschränkt, antippen"),
        )
    }

    /** Intent in die passende Systemeinstellung je Prüfung. */
    fun einstellungIntent(ctx: Context, name: String): Intent = when (name) {
        "Benachrichtigungen" -> Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        "Exakte Alarme" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:${ctx.packageName}"))
        else Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
        "Kanal" -> Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, KANAL)
        else -> akkuIntent(ctx)
    }

    @android.annotation.SuppressLint("BatteryLife")
    fun akkuIntent(ctx: Context): Intent =
        Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:${ctx.packageName}"))
}

/** Löst Erinnerungen aus und plant danach den nächsten Zyklus. */
class AlarmEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val typ = intent.getStringExtra(Erinnerung.EXTRA_TYP) ?: return
        val app = context.applicationContext
        val warten = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val stand = Repository(app).jetzt()
                Erinnerung.zeigen(app, typ, stand)
                if (typ == AlarmTyp.HAUPT.name || typ == AlarmTyp.VORAB.name) Erinnerung.planen(app, stand)
            } finally {
                warten.finish()
            }
        }
    }
}

/** Aktionen aus der Benachrichtigung: „In 30 Min. erinnern“, „Verstanden“, „Heute nicht mehr erinnern“. */
class AktionEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nm = NotificationManagerCompat.from(context)
        when (intent.action) {
            Erinnerung.AKTION_SPAETER -> { nm.cancel(Erinnerung.NOTIF_HAUPT); Erinnerung.spaeter(context) }
            Erinnerung.AKTION_VERSTANDEN -> nm.cancel(Erinnerung.NOTIF_VORAB)
            Erinnerung.AKTION_HEUTE_NICHT -> {
                val datum = intent.getStringExtra(Erinnerung.EXTRA_DATUM)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val notif = intent.getIntExtra(Erinnerung.EXTRA_NOTIF, Erinnerung.NOTIF_HAUPT)
                val app = context.applicationContext
                val warten = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        // Nicht gesetzt (Test, Vortag, nicht fällig): nur diese Benachrichtigung schließen
                        if (!Erinnerung.heuteNicht(app, datum)) nm.cancel(notif)
                    } finally {
                        warten.finish()
                    }
                }
            }
        }
    }
}

/** Neuplanung nach Neustart, App-Update, Zeit-/Zonenänderung und geänderter Alarm-Erlaubnis. */
class ZeitEmpfaenger : BroadcastReceiver() {
    private val erlaubt = buildSet {
        addAll(listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED))
        // Erlaubnis-Änderung für exakte Alarme gibt es erst ab Android 12
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in erlaubt) return
        val warten = goAsync()
        Erinnerung.planenAsync(context) { warten.finish() }
    }
}
