package de.marceldiy.meditagebuch.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Export über SAF (Datei speichern, keine Speicherberechtigung) oder Teilen-Intent.
 * Die Launcher hängen an der Activity, damit das Ergebnis auch nach dem Schließen des Sheets ankommt.
 * Der Export-Cache wird nach dem Teilen (und beim Start) geleert.
 */
class ExportHelfer(private val act: ComponentActivity, private val melden: (String) -> Unit) {
    private var ausstehend: String? = null

    private val csvSpeichern = act.registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { schreiben(it) }
    private val jsonSpeichern = act.registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { schreiben(it) }
    private val teilenLauncher = act.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { cacheLeeren() }

    private val exportOrdner get() = File(act.cacheDir, "export")

    private fun schreiben(uri: Uri?) {
        val text = ausstehend ?: return
        ausstehend = null
        if (uri == null) return
        runCatching { act.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) } }
            .onSuccess { melden("Gespeichert") }
            .onFailure { melden("Speichern fehlgeschlagen: ${it.message}") }
    }

    fun speichern(csv: Boolean, inhalt: String, name: String) {
        ausstehend = inhalt
        if (csv) csvSpeichern.launch(name) else jsonSpeichern.launch(name)
    }

    fun teilen(csv: Boolean, inhalt: String, name: String) {
        cacheLeeren()
        val datei = File(exportOrdner.apply { mkdirs() }, name)
        datei.writeText(inhalt, Charsets.UTF_8)
        teilenDatei(datei, if (csv) "text/csv" else "application/json")
    }

    /** PDF im Hintergrund erzeugen und teilen. */
    fun pdfTeilen(stand: de.marceldiy.meditagebuch.data.Datenstand, zeitraum: de.marceldiy.meditagebuch.domain.Zeitraum) {
        cacheLeeren()
        val heute = java.time.LocalDate.now()
        val datei = File(exportOrdner.apply { mkdirs() }, de.marceldiy.meditagebuch.domain.Export.dateiname("pdf", heute))
        act.lifecycleScope.launch {
            val ok = withContext(Dispatchers.Default) {
                runCatching { de.marceldiy.meditagebuch.pdf.PdfBericht.erstellen(stand, zeitraum, heute, datei) }
            }
            ok.onSuccess { teilenDatei(datei, "application/pdf") }
                .onFailure { melden("PDF konnte nicht erstellt werden: ${it.message}") }
        }
    }

    private fun teilenDatei(datei: File, mime: String) {
        val uri = FileProvider.getUriForFile(act, "${act.packageName}.dateien", datei)
        val senden = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        teilenLauncher.launch(Intent.createChooser(senden, "Export teilen"))
    }

    fun cacheLeeren() {
        exportOrdner.listFiles()?.forEach { it.delete() }
    }
}
