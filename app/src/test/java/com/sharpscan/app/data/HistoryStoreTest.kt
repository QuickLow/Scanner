package com.sharpscan.app.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HistoryStoreTest {
    @Test
    fun `simpan dan baca ulang metadata`() = runBlocking {
        val file = File.createTempFile("history", ".json").apply { delete() }
        val store = HistoryStore(file)
        val record = ScanRecord(
            id = "id-1",
            name = "Scan_20261203_1000",
            createdAt = 1_000L,
            pageCount = 3,
            dir = "scans/id-1",
            pdfPath = "scans/id-1/doc.pdf",
        )

        store.add(record)
        assertEquals(listOf(record), store.load())

        store.rename("id-1", "Nota")
        assertEquals("Nota", store.load().single().name)

        store.delete("id-1")
        assertTrue(store.load().isEmpty())
    }
}
