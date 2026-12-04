package com.sharpscan.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class ExportFormat { PDF, JPG }

object Storage {
    suspend fun save(context: Context, source: File, displayName: String, format: ExportFormat): Uri =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToMediaStore(context, source, displayName, format)
            } else {
                saveToAppDir(context, source, displayName, format)
            }
        }

    fun mimeOf(format: ExportFormat): String =
        if (format == ExportFormat.JPG) "image/jpeg" else "application/pdf"

    private fun saveToMediaStore(context: Context, source: File, displayName: String, format: ExportFormat): Uri {
        val image = format == ExportFormat.JPG
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeOf(format))
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                if (image) "${Environment.DIRECTORY_PICTURES}/SharpScan" else Environment.DIRECTORY_DOWNLOADS,
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection =
            if (image) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, values) ?: error("Penyimpanan tidak tersedia")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { it.copyTo(output) }
            } ?: error("Gagal menulis file")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    // API < 29 tanpa izin storage: simpan di folder aplikasi, buka lewat FileProvider.
    private fun saveToAppDir(context: Context, source: File, displayName: String, format: ExportFormat): Uri {
        val image = format == ExportFormat.JPG
        val base = context.getExternalFilesDir(if (image) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir
        val target = File(File(base, "SharpScan").apply { mkdirs() }, displayName)
        source.inputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", target)
    }
}
