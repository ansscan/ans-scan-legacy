package com.example.data

import android.content.Context
import com.example.model.BarcodeScanRecord
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local JSON store for the last 20 QR/barcode scans (value, format label, timestamp).
 * Stored inside app-private filesDir without any network sync or logging.
 */
class BarcodeHistoryRepository(context: Context) {
  private val historyFile = File(context.filesDir, "barcode_history.json")
  private val maxEntries = 20

  suspend fun loadHistory(): List<BarcodeScanRecord> =
    withContext(Dispatchers.IO) {
      if (!historyFile.exists()) return@withContext emptyList()
      try {
        val raw = historyFile.readText(Charsets.UTF_8)
        val arr = JSONArray(raw)
        val items = mutableListOf<BarcodeScanRecord>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val value = obj.optString("value").takeIf { it.isNotEmpty() } ?: continue
          val id = obj.optString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
          val format = obj.optString("format").ifBlank { "QR / Barcode" }
          val scannedAt = obj.optLong("scannedAt", System.currentTimeMillis())
          items.add(BarcodeScanRecord(id = id, value = value, formatLabel = format, scannedAt = scannedAt))
        }
        items.sortedByDescending { it.scannedAt }.take(maxEntries)
      } catch (_: Exception) {
        emptyList()
      }
    }

  suspend fun addScan(value: String, formatLabel: String, scannedAt: Long = System.currentTimeMillis()): List<BarcodeScanRecord> =
    withContext(Dispatchers.IO) {
      val current = loadHistory()
      val record =
        BarcodeScanRecord(
          id = UUID.randomUUID().toString(),
          value = value,
          formatLabel = formatLabel,
          scannedAt = scannedAt,
        )
      val updated = (listOf(record) + current).take(maxEntries)
      writeAtomically(updated)
      updated
    }

  suspend fun clearHistory(): List<BarcodeScanRecord> =
    withContext(Dispatchers.IO) {
      if (historyFile.exists()) {
        historyFile.delete()
      }
      emptyList()
    }

  private fun writeAtomically(items: List<BarcodeScanRecord>) {
    val arr = JSONArray()
    items.forEach { item ->
      val obj = JSONObject()
      obj.put("id", item.id)
      obj.put("value", item.value)
      obj.put("format", item.formatLabel)
      obj.put("scannedAt", item.scannedAt)
      arr.put(obj)
    }
    val tmp = File(historyFile.parentFile, "${historyFile.name}.tmp")
    FileOutputStream(tmp).use { fos ->
      fos.write(arr.toString(2).toByteArray(Charsets.UTF_8))
      fos.flush()
    }
    if (historyFile.exists()) historyFile.delete()
    tmp.renameTo(historyFile)
  }
}
