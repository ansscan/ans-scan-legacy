package com.example.data

import android.content.Context
import com.example.model.LastWorkAction
import com.example.model.LastWorkRecord
import com.example.widget.LastWorkWidgetProvider
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class LastWorkStore(private val context: Context) {
  private val storeFile = File(context.filesDir, "last_work_records.json")
  private val lock = Any()

  fun loadRecentWork(): List<LastWorkRecord> = synchronized(lock) {
    if (!storeFile.exists()) return emptyList()
    try {
      val text = storeFile.readText()
      val array = JSONArray(text)
      val list = mutableListOf<LastWorkRecord>()
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val actionStr = obj.optString("action")
        val action = LastWorkAction.entries.firstOrNull { it.name == actionStr } ?: LastWorkAction.SCAN
        list.add(
          LastWorkRecord(
            docId = obj.getString("docId"),
            docName = obj.getString("docName"),
            action = action,
            timestampEpochMs = obj.optLong("timestamp", System.currentTimeMillis()),
            pageCount = obj.optInt("pageCount", 1),
          )
        )
      }
      list
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun getLatestWork(): LastWorkRecord? = loadRecentWork().firstOrNull()

  fun recordWork(
    docId: String,
    docName: String,
    action: LastWorkAction,
    pageCount: Int,
  ): List<LastWorkRecord> = synchronized(lock) {
    val existing = loadRecentWork().filterNot { it.docId == docId }.toMutableList()
    val record = LastWorkRecord(
      docId = docId,
      docName = docName,
      action = action,
      timestampEpochMs = System.currentTimeMillis(),
      pageCount = pageCount,
    )
    existing.add(0, record)
    val trimmed = existing.take(10)
    saveList(trimmed)
    try {
      LastWorkWidgetProvider.updateAll(context)
    } catch (_: Exception) {}
    trimmed
  }

  fun updateDocName(docId: String, newName: String): List<LastWorkRecord> = synchronized(lock) {
    val existing = loadRecentWork()
    if (existing.none { it.docId == docId }) return existing
    val updated = existing.map {
      if (it.docId == docId) it.copy(docName = newName) else it
    }
    saveList(updated)
    try {
      LastWorkWidgetProvider.updateAll(context)
    } catch (_: Exception) {}
    updated
  }

  fun removeDoc(docId: String): List<LastWorkRecord> = synchronized(lock) {
    val existing = loadRecentWork()
    val filtered = existing.filterNot { it.docId == docId }
    if (filtered.size != existing.size) {
      saveList(filtered)
      try {
        LastWorkWidgetProvider.updateAll(context)
      } catch (_: Exception) {}
    }
    filtered
  }

  private fun saveList(list: List<LastWorkRecord>) {
    try {
      val array = JSONArray()
      list.forEach { rec ->
        val obj = JSONObject().apply {
          put("docId", rec.docId)
          put("docName", rec.docName)
          put("action", rec.action.name)
          put("timestamp", rec.timestampEpochMs)
          put("pageCount", rec.pageCount)
        }
        array.put(obj)
      }
      val temp = File(context.filesDir, "last_work_records.json.tmp")
      temp.writeText(array.toString())
      if (storeFile.exists()) storeFile.delete()
      temp.renameTo(storeFile)
    } catch (_: Exception) {}
  }
}
