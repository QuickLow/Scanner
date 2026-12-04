package com.sharpscan.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ScanRecord(
    val id: String,
    val name: String,
    val createdAt: Long,
    val pageCount: Int,
    val dir: String,
    val pdfPath: String?,
)

fun pageName(index: Int): String = "page_${(index + 1).toString().padStart(2, '0')}.jpg"

// Metadata riwayat disimpan sebagai satu file JSON kecil. Cukup untuk daftar scan,
// tanpa menambah Room/KSP ke build.
class HistoryStore(private val file: File) {
    private val mutex = Mutex()

    suspend fun load(): List<ScanRecord> = withContext(Dispatchers.IO) {
        mutex.withLock { read() }
    }

    suspend fun add(record: ScanRecord): List<ScanRecord> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = read().filterNot { it.id == record.id } + record
            write(list)
            list.sortedByDescending { it.createdAt }
        }
    }

    suspend fun rename(id: String, newName: String): List<ScanRecord> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = read().map { if (it.id == id) it.copy(name = newName) else it }
            write(list)
            list.sortedByDescending { it.createdAt }
        }
    }

    suspend fun delete(id: String): List<ScanRecord> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = read().filterNot { it.id == id }
            write(list)
            list.sortedByDescending { it.createdAt }
        }
    }

    suspend fun clear(): List<ScanRecord> = withContext(Dispatchers.IO) {
        mutex.withLock {
            write(emptyList())
            emptyList()
        }
    }

    private fun read(): List<ScanRecord> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                ScanRecord(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    createdAt = item.getLong("createdAt"),
                    pageCount = item.getInt("pageCount"),
                    dir = item.getString("dir"),
                    pdfPath = item.optString("pdfPath").takeIf { it.isNotEmpty() },
                )
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    private fun write(list: List<ScanRecord>) {
        val array = JSONArray()
        list.forEach { record ->
            array.put(
                JSONObject().apply {
                    put("id", record.id)
                    put("name", record.name)
                    put("createdAt", record.createdAt)
                    put("pageCount", record.pageCount)
                    put("dir", record.dir)
                    put("pdfPath", record.pdfPath ?: "")
                },
            )
        }
        file.parentFile?.mkdirs()
        file.writeText(array.toString())
    }
}
