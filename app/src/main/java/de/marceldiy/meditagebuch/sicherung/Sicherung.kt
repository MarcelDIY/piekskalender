package de.marceldiy.meditagebuch.sicherung

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.marceldiy.meditagebuch.data.Datenstand
import de.marceldiy.meditagebuch.data.Repository
import de.marceldiy.meditagebuch.domain.Export
import de.marceldiy.meditagebuch.domain.WebDav
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.KeyStore
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Passwort mit AES-Schlüssel aus dem Android-Keystore (verlässt das Gerät nie). */
object Tresor {
    // Alias nie ändern, sonst ist das gespeicherte Passwort nicht mehr lesbar
    private const val ALIAS = "medi-tagebuch-webdav"

    private fun schluessel(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return gen.generateKey()
    }

    fun verschluesseln(klartext: String): String {
        if (klartext.isEmpty()) return ""
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, schluessel())
        val daten = c.iv + c.doFinal(klartext.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(daten, Base64.NO_WRAP)
    }

    fun entschluesseln(geheim: String): String {
        if (geheim.isEmpty()) return ""
        return try {
            val daten = Base64.decode(geheim, Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, schluessel(), GCMParameterSpec(128, daten, 0, 12))
            String(c.doFinal(daten, 12, daten.size - 12), Charsets.UTF_8)
        } catch (_: Exception) {
            "" // Schlüssel weg (z. B. nach Geräte-Umzug) → Passwort neu eingeben
        }
    }
}

/** Ergebnis eines Sicherungslaufs. */
data class SyncErgebnis(val ok: Boolean, val text: String)

object WebDavSicherung {
    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).writeTimeout(30, TimeUnit.SECONDS).build()
    }

    /** Schreibt <name>.json und <name>.csv (siehe WebDav.DATEI_JSON/DATEI_CSV, überschreiben); legt den Ordner bei Bedarf an. */
    suspend fun hochladen(stand: Datenstand, passwort: String): SyncErgebnis = withContext(Dispatchers.IO) {
        val url = stand.einst.webdavUrl
        WebDav.pruefeAdresse(url)?.let { return@withContext SyncErgebnis(false, it) }
        val auth = if (stand.einst.webdavBenutzer.isNotEmpty()) Credentials.basic(stand.einst.webdavBenutzer, passwort, Charsets.UTF_8) else null
        val dateien = listOf(
            WebDav.DATEI_JSON to (Export.json(stand.bestand(), LocalDateTime.now()) to "application/json; charset=utf-8"),
            WebDav.DATEI_CSV to (Export.csv(stand.bestand()) to "text/csv; charset=utf-8"),
        )
        try {
            for ((name, inhalt) in dateien) {
                var code = put(WebDav.dateiUrl(url, name), inhalt.first, inhalt.second, auth)
                if (code == 404 || code == 409) {
                    // Ordner fehlt → anlegen und noch einmal
                    mkcol(WebDav.ordner(url), auth)
                    code = put(WebDav.dateiUrl(url, name), inhalt.first, inhalt.second, auth)
                }
                if (code !in 200..299) return@withContext SyncErgebnis(false, WebDav.statusText(code))
            }
            SyncErgebnis(true, "ok")
        } catch (e: Exception) {
            SyncErgebnis(false, WebDav.fehlerText(e))
        }
    }

    private fun put(url: String, text: String, typ: String, auth: String?): Int {
        val r = Request.Builder().url(url).put(text.toRequestBody(typ.toMediaType()))
        if (auth != null) r.header("Authorization", auth)
        client.newCall(r.build()).execute().use { return it.code }
    }

    private fun mkcol(url: String, auth: String?) {
        val r = Request.Builder().url(url).method("MKCOL", null)
        if (auth != null) r.header("Authorization", auth)
        client.newCall(r.build()).execute().close()
    }

    /** Lauf mit Status-Speicherung (für Knopf und Hintergrund). */
    suspend fun laufen(ctx: Context): SyncErgebnis {
        val repo = Repository(ctx.applicationContext)
        val stand = repo.jetzt()
        val ergebnis = hochladen(stand, Tresor.entschluesseln(stand.einst.webdavPasswortGeheim))
        repo.setzeSyncStatus(LocalDateTime.now(), ergebnis.ok, ergebnis.text)
        return ergebnis
    }

    /** Nach jedem Eintrag: nur über WLAN (unmetered), ersetzt einen noch wartenden Auftrag. */
    fun einplanen(ctx: Context) {
        val auftrag = OneTimeWorkRequestBuilder<SicherungsWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("webdav-sicherung", ExistingWorkPolicy.REPLACE, auftrag)
    }
}

class SicherungsWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val e = WebDavSicherung.laufen(applicationContext)
        // Netzfehler: später erneut (höchstens 5 Versuche); Anmelde-/Adressfehler: nicht wiederholen
        return when {
            e.ok -> Result.success()
            runAttemptCount < 5 && (e.text.contains("erreichbar") || e.text.contains("Zeitüberschreitung") || e.text.contains("Server")) -> Result.retry()
            else -> Result.failure()
        }
    }
}
