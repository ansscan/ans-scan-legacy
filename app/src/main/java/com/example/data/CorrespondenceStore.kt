package com.example.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.CorrespondenceEntry
import com.example.model.CorrespondenceStatus
import com.example.model.CorrespondenceType
import com.example.util.ArabicUtils
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local JSON store for «دفتر متابعة» (correspondence register).
 * Stored inside app-private filesDir/correspondence/entries.json using atomic temp-file writes.
 */
class CorrespondenceRepository(private val context: Context) {

  private val baseDir = File(context.filesDir, "correspondence").apply { mkdirs() }
  private val indexFile = File(baseDir, "entries.json")

  suspend fun loadEntries(): List<CorrespondenceEntry> =
    withContext(Dispatchers.IO) {
      if (!indexFile.exists()) return@withContext emptyList()
      try {
        val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
        val out = mutableListOf<CorrespondenceEntry>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val type =
            runCatching { CorrespondenceType.valueOf(obj.optString("type", "OUTGOING")) }
              .getOrDefault(CorrespondenceType.OUTGOING)
          val status =
            runCatching { CorrespondenceStatus.valueOf(obj.optString("status", "AWAITING_REPLY")) }
              .getOrDefault(CorrespondenceStatus.AWAITING_REPLY)
          out.add(
            CorrespondenceEntry(
              id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
              type = type,
              number = obj.optString("number"),
              dateEpochMs = obj.optLong("dateEpochMs", System.currentTimeMillis()),
              entity = obj.optString("entity"),
              subject = obj.optString("subject"),
              attachments = obj.optString("attachments"),
              status = status,
              notes = obj.optString("notes"),
              createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
              updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            )
          )
        }
        out
      } catch (_: Exception) {
        emptyList()
      }
    }

  suspend fun upsertEntry(entry: CorrespondenceEntry): List<CorrespondenceEntry> =
    withContext(Dispatchers.IO) {
      val current = loadEntries().toMutableList()
      val idx = current.indexOfFirst { it.id == entry.id }
      if (idx >= 0) {
        current[idx] = entry.copy(updatedAt = System.currentTimeMillis())
      } else {
        current.add(0, entry)
      }
      writeEntries(current)
      current
    }

  suspend fun deleteEntry(entryId: String): List<CorrespondenceEntry> =
    withContext(Dispatchers.IO) {
      val updated = loadEntries().filterNot { it.id == entryId }
      writeEntries(updated)
      updated
    }

  private fun writeEntries(entries: List<CorrespondenceEntry>) {
    baseDir.mkdirs()
    val arr = JSONArray()
    entries.forEach { e ->
      arr.put(
        JSONObject().apply {
          put("id", e.id)
          put("type", e.type.name)
          put("number", e.number)
          put("dateEpochMs", e.dateEpochMs)
          put("entity", e.entity)
          put("subject", e.subject)
          put("attachments", e.attachments)
          put("status", e.status.name)
          put("notes", e.notes)
          put("createdAt", e.createdAt)
          put("updatedAt", e.updatedAt)
        }
      )
    }
    val tmp = File(baseDir, "${indexFile.name}.tmp")
    tmp.writeText(arr.toString(), Charsets.UTF_8)
    if (indexFile.exists()) indexFile.delete()
    if (!tmp.renameTo(indexFile)) {
      tmp.copyTo(indexFile, overwrite = true)
      tmp.delete()
    }
  }
}

object CorrespondenceExporter {

  // Landscape A4 in PostScript points (72 dpi) so every register column fits comfortably
  private const val PAGE_W = 842
  private const val PAGE_H = 595
  private const val MARGIN = 32f

  /**
   * Exports the correspondence register as a real RTL OOXML .xlsx spreadsheet
   * reusing OfficeExportGenerator.writeTableXlsx.
   */
  fun exportXlsx(
    context: Context,
    entries: List<CorrespondenceEntry>,
    outputFile: File,
  ): Boolean {
    if (entries.isEmpty()) return false
    val headers =
      listOf(
        context.getString(R.string.corr_field_type),
        context.getString(R.string.corr_field_number),
        context.getString(R.string.corr_field_date),
        context.getString(R.string.corr_field_entity),
        context.getString(R.string.corr_field_subject),
        context.getString(R.string.corr_field_attachments),
        context.getString(R.string.corr_field_status),
        context.getString(R.string.corr_field_notes),
      )
    val rows =
      entries.map { e ->
        listOf(
          context.getString(e.type.labelRes),
          e.number,
          ArabicUtils.formatArabicDate(e.dateEpochMs),
          e.entity,
          e.subject,
          e.attachments,
          context.getString(e.status.labelRes),
          e.notes,
        )
      }
    val widths = listOf(12, 16, 18, 26, 36, 22, 16, 30)
    return OfficeExportGenerator.writeTableXlsx(
      headers = headers,
      rows = rows,
      sheetName = context.getString(R.string.corr_xlsx_sheet_name),
      columnWidths = widths,
      outputFile = outputFile,
    )
  }

  /**
   * Exports the correspondence register as a paginated landscape A4 PDF table
   * drawn with Cairo font and RTL StaticLayout wrapping.
   */
  fun exportPdf(
    context: Context,
    entries: List<CorrespondenceEntry>,
    outputFile: File,
  ): Boolean {
    if (entries.isEmpty()) return false
    val typeface =
      try {
        ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
      } catch (_: Exception) {
        Typeface.DEFAULT
      }
    val boldTypeface = Typeface.create(typeface, Typeface.BOLD)

    val outgoingCount = entries.count { it.type == CorrespondenceType.OUTGOING }
    val incomingCount = entries.count { it.type == CorrespondenceType.INCOMING }
    val awaitingCount = entries.count { it.status == CorrespondenceStatus.AWAITING_REPLY }

    val tableW = PAGE_W - MARGIN * 2 // 778f
    // Columns ordered right-to-left (drawn starting from right edge):
    // النوع(50), الرقم(68), التاريخ(82), الجهة(115), الموضوع(160), المرفقات(90), الحالة(73), ملاحظات(140) -> sum = 778
    val colWidths = floatArrayOf(50f, 68f, 82f, 115f, 160f, 90f, 73f, 140f)
    val colHeaders =
      listOf(
        context.getString(R.string.corr_field_type),
        context.getString(R.string.corr_field_number),
        context.getString(R.string.corr_field_date),
        context.getString(R.string.corr_field_entity),
        context.getString(R.string.corr_field_subject),
        context.getString(R.string.corr_field_attachments),
        context.getString(R.string.corr_field_status),
        context.getString(R.string.corr_field_notes),
      )

    // Precompute left X for each column so column 0 is rightmost (natural Arabic RTL reading order)
    val colLeftX = FloatArray(colWidths.size)
    var rightEdge = PAGE_W - MARGIN
    for (i in colWidths.indices) {
      rightEdge -= colWidths[i]
      colLeftX[i] = rightEdge
    }

    val pdf = PdfDocument()
    var pageNum = 0
    val headerPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 9.5f
        this.typeface = boldTypeface
      }
    val cellPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF111827.toInt()
        textSize = 9f
        this.typeface = typeface
      }
    val titlePaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF111827.toInt()
        textSize = 18f
        this.typeface = boldTypeface
      }
    val subPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF374151.toInt()
        textSize = 10.5f
        this.typeface = typeface
      }
    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD1D5DB.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.7f
      }
    val headerFill = Paint().apply { color = 0xFF0E7A5D.toInt() }
    val altRowFill = Paint().apply { color = 0xFFF3F4F6.toInt() }

    fun startNewPage(canvasOut: (PdfDocument.Page) -> Unit): PdfDocument.Page {
      pageNum++
      val p = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
      val c = p.canvas
      c.drawColor(Color.WHITE)
      drawRtl(c, context.getString(R.string.corr_pdf_title), MARGIN, 22f, tableW.toInt(), titlePaint, Layout.Alignment.ALIGN_CENTER)
      val summary =
        context.getString(
          R.string.corr_summary_line,
          ArabicUtils.toArabicIndicDigits(outgoingCount),
          ArabicUtils.toArabicIndicDigits(incomingCount),
          ArabicUtils.toArabicIndicDigits(awaitingCount),
        )
      drawRtl(c, "$summary  •  ${ArabicUtils.formatArabicDate(System.currentTimeMillis())}", MARGIN, 48f, tableW.toInt(), subPaint, Layout.Alignment.ALIGN_CENTER)

      // Table header row
      val hdrTop = 72f
      val hdrH = 26f
      c.drawRect(MARGIN, hdrTop, PAGE_W - MARGIN, hdrTop + hdrH, headerFill)
      for (i in colHeaders.indices) {
        drawRtl(
          c,
          colHeaders[i],
          colLeftX[i] + 3f,
          hdrTop + 6f,
          (colWidths[i] - 6f).toInt(),
          headerPaint,
          Layout.Alignment.ALIGN_CENTER,
        )
        c.drawRect(colLeftX[i], hdrTop, colLeftX[i] + colWidths[i], hdrTop + hdrH, borderPaint)
      }
      canvasOut(p)
      return p
    }

    return try {
      var currentPage = startNewPage {}
      var y = 98f
      val bottomLimit = PAGE_H - 36f

      entries.forEachIndexed { rowIdx, e ->
        val values =
          listOf(
            context.getString(e.type.labelRes),
            e.number.ifBlank { "—" },
            ArabicUtils.formatArabicDate(e.dateEpochMs),
            e.entity.ifBlank { "—" },
            e.subject.ifBlank { "—" },
            e.attachments.ifBlank { "—" },
            context.getString(e.status.labelRes),
            e.notes.ifBlank { "—" },
          )

        val layouts =
          values.mapIndexed { i, text ->
            buildRtlLayout(text, (colWidths[i] - 8f).toInt().coerceAtLeast(10), cellPaint)
          }
        val rowH = (layouts.maxOfOrNull { it.height } ?: 14) + 12f

        if (y + rowH > bottomLimit) {
          pdf.finishPage(currentPage)
          currentPage = startNewPage {}
          y = 98f
        }

        val c = currentPage.canvas
        if (rowIdx % 2 == 1) {
          c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, altRowFill)
        }
        layouts.forEachIndexed { i, layout ->
          c.save()
          c.translate(colLeftX[i] + 4f, y + 6f)
          layout.draw(c)
          c.restore()
          c.drawRect(RectF(colLeftX[i], y, colLeftX[i] + colWidths[i], y + rowH), borderPaint)
        }
        y += rowH
      }

      pdf.finishPage(currentPage)
      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        pdf.writeTo(fos)
        fos.flush()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      pdf.close()
    }
  }

  private fun buildRtlLayout(text: String, width: Int, paint: TextPaint): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .setTextDirection(TextDirectionHeuristics.RTL)
      .setIncludePad(false)
      .build()

  private fun drawRtl(
    canvas: Canvas,
    text: String,
    x: Float,
    y: Float,
    width: Int,
    paint: TextPaint,
    align: Layout.Alignment,
  ) {
    if (width <= 0 || text.isEmpty()) return
    val layout =
      StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(align)
        .setTextDirection(TextDirectionHeuristics.RTL)
        .setIncludePad(false)
        .build()
    canvas.save()
    canvas.translate(x, y)
    layout.draw(canvas)
    canvas.restore()
  }
}
