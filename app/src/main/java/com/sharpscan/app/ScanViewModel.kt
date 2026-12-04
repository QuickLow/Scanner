package com.sharpscan.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.sharpscan.app.data.ExportFormat
import com.sharpscan.app.data.HistoryStore
import com.sharpscan.app.data.ScanRecord
import com.sharpscan.app.data.Storage
import com.sharpscan.app.data.pageName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class UiState(
    val history: List<ScanRecord> = emptyList(),
    val current: ScanRecord? = null,
    val working: Boolean = false,
    val message: String? = null,
    val openUri: Uri? = null,
    val openMime: String = "",
)

class ScanViewModel(application: Application) : AndroidViewModel(application) {
    private val context: Context = application.applicationContext
    private val scansDir = File(application.filesDir, "scans")
    private val store = HistoryStore(File(application.filesDir, "history.json"))

    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.update { it.copy(history = store.load()) }
        }
    }

    fun onScanResult(intent: Intent) {
        viewModelScope.launch {
            val result = runCatching { GmsDocumentScanningResult.fromActivityResultIntent(intent) }.getOrNull()
            val pages = result?.pages.orEmpty()
            if (pages.isEmpty()) {
                _state.update { it.copy(message = "Tidak ada halaman yang tersimpan.") }
                return@launch
            }

            _state.update { it.copy(working = true) }
            val id = UUID.randomUUID().toString()
            val dir = File(scansDir, id)
            try {
                dir.mkdirs()
                pages.forEachIndexed { index, page ->
                    val target = File(dir, pageName(index))
                    context.contentResolver.openInputStream(page.imageUri)?.use { input ->
                        target.outputStream().use { input.copyTo(it) }
                    } ?: error("Halaman ${index + 1} tidak bisa dibaca")
                }
                val pdfPath = result?.pdf?.let { pdf ->
                    val target = File(dir, "doc.pdf")
                    context.contentResolver.openInputStream(pdf.uri)?.use { input ->
                        target.outputStream().use { input.copyTo(it) }
                    }
                    target.absolutePath
                }
                val record = ScanRecord(
                    id = id,
                    name = defaultName(),
                    createdAt = System.currentTimeMillis(),
                    pageCount = pages.size,
                    dir = dir.absolutePath,
                    pdfPath = pdfPath,
                )
                val history = store.add(record)
                _state.update { it.copy(working = false, current = record, history = history) }
            } catch (e: Exception) {
                dir.deleteRecursively()
                _state.update {
                    it.copy(
                        working = false,
                        message = "Gagal menyimpan hasil scan: ${e.message ?: "kesalahan tidak diketahui"}",
                    )
                }
            }
        }
    }

    fun onScanCancelled() {
        _state.update { it.copy(working = false) }
    }

    fun onScannerError() {
        _state.update {
            it.copy(
                working = false,
                message = "Scanner perlu diunduh sekali. Sambungkan internet lalu buka lagi.",
            )
        }
    }

    fun export(format: ExportFormat) {
        _state.value.current?.let { export(it, format) }
    }

    fun export(record: ScanRecord, format: ExportFormat) {
        viewModelScope.launch {
            _state.update { it.copy(working = true) }
            try {
                val uri = when (format) {
                    ExportFormat.PDF -> {
                        val pdf = record.pdfPath?.let(::File)?.takeIf { it.exists() }
                            ?: error("PDF tidak tersedia untuk scan ini")
                        Storage.save(context, pdf, "${record.name}.pdf", format)
                    }

                    ExportFormat.JPG -> {
                        var first: Uri? = null
                        for (index in 0 until record.pageCount) {
                            val page = File(record.dir, pageName(index))
                            if (!page.exists()) continue
                            val saved = Storage.save(
                                context,
                                page,
                                "${record.name}_${(index + 1).toString().padStart(2, '0')}.jpg",
                                format,
                            )
                            if (first == null) first = saved
                        }
                        first ?: error("File halaman tidak ditemukan")
                    }
                }
                _state.update {
                    it.copy(
                        working = false,
                        message = savedMessage(format),
                        openUri = uri,
                        openMime = Storage.mimeOf(format),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(working = false, message = "Ekspor gagal: ${e.message ?: "kesalahan tidak diketahui"}")
                }
            }
        }
    }

    fun open(record: ScanRecord) {
        val pdf = record.pdfPath?.let(::File)?.takeIf { it.exists() }
        if (pdf != null) {
            openFile(pdf, "application/pdf")
            return
        }
        val firstPage = File(record.dir, pageName(0))
        if (firstPage.exists()) openFile(firstPage, "image/jpeg")
    }

    fun delete(record: ScanRecord) {
        viewModelScope.launch {
            File(record.dir).deleteRecursively()
            val history = store.delete(record.id)
            _state.update { state ->
                state.copy(
                    history = history,
                    current = state.current?.takeIf { it.id != record.id },
                )
            }
        }
    }

    fun rename(record: ScanRecord, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val history = store.rename(record.id, trimmed)
            _state.update { state ->
                state.copy(
                    history = history,
                    current = state.current?.let { if (it.id == record.id) it.copy(name = trimmed) else it },
                )
            }
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            scansDir.deleteRecursively()
            _state.update { it.copy(history = store.clear(), current = null) }
        }
    }

    fun closeResult() {
        _state.update { it.copy(current = null) }
    }

    fun openSaved() {
        val current = _state.value
        val uri = current.openUri ?: return
        openUri(uri, current.openMime)
    }

    fun clearMessage() {
        _state.update { it.copy(message = null, openUri = null, openMime = "") }
    }

    private fun savedMessage(format: ExportFormat): String {
        val location = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (format == ExportFormat.PDF) "Downloads" else "Pictures/SharpScan"
        } else {
            "folder aplikasi"
        }
        return if (format == ExportFormat.PDF) "PDF tersimpan di $location" else "JPG tersimpan di $location"
    }

    private fun openFile(file: File, mime: String) {
        val uri = runCatching {
            androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        }.getOrNull() ?: return
        openUri(uri, mime)
    }

    private fun openUri(uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            _state.update { state -> state.copy(message = "Tidak ada aplikasi untuk membuka file ini.") }
        }
    }

    private fun defaultName(): String =
        "Scan_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
}
