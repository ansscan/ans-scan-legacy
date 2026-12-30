package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import com.example.model.FilledInspectionRecord
import com.example.model.InspectionFieldKey
import com.example.model.InspectionTemplate
import com.example.util.ArabicUtils
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists built-in + custom inspection templates and saved filled reports in
 * app-private filesDir/inspection_templates/.
 */
class InspectionTemplateRepository(private val context: Context) {

  private val baseDir = File(context.filesDir, "inspection_templates").apply { mkdirs() }
  private val signaturesDir = File(baseDir, "signatures").apply { mkdirs() }
  private val templatesFile = File(baseDir, "templates.json")
  private val recordsFile = File(baseDir, "filled_records.json")

  fun signatureFile(fileName: String): File = File(signaturesDir, fileName)

  suspend fun loadTemplates(): List<InspectionTemplate> =
    withContext(Dispatchers.IO) {
      if (!templatesFile.exists()) {
        val seeded = defaultBuiltInTemplates()
        writeTemplates(seeded)
        return@withContext seeded
      }
      try {
        val arr = JSONArray(templatesFile.readText(Charsets.UTF_8))
        val out = mutableListOf<InspectionTemplate>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val fieldsArr = obj.optJSONArray("fields") ?: JSONArray()
          val fields = mutableListOf<InspectionFieldKey>()
          for (f in 0 until fieldsArr.length()) {
            runCatching { InspectionFieldKey.valueOf(fieldsArr.optString(f)) }
              .getOrNull()
              ?.let(fields::add)
          }
          val checksArr = obj.optJSONArray("checklistItems") ?: JSONArray()
          val checks = mutableListOf<String>()
          for (c in 0 until checksArr.length()) {
            val s = checksArr.optString(c).trim()
            if (s.isNotEmpty()) checks.add(s)
          }
          out.add(
            InspectionTemplate(
              id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
              name = obj.optString("name"),
              fields = fields.ifEmpty { InspectionFieldKey.entries.toList() },
              checklistItems = checks,
              isBuiltIn = obj.optBoolean("isBuiltIn", false),
              createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            )
          )
        }
        if (out.isEmpty()) defaultBuiltInTemplates() else out
      } catch (_: Exception) {
        defaultBuiltInTemplates()
      }
    }

  suspend fun createCustomTemplate(
    name: String,
    fields: List<InspectionFieldKey>,
    checklistItems: List<String>,
  ): List<InspectionTemplate> =
    withContext(Dispatchers.IO) {
      val current = loadTemplates().toMutableList()
      current.add(
        InspectionTemplate(
          id = UUID.randomUUID().toString(),
          name = name.trim(),
          fields = fields,
          checklistItems = checklistItems.map { it.trim() }.filter { it.isNotEmpty() },
          isBuiltIn = false,
          createdAt = System.currentTimeMillis(),
        )
      )
      writeTemplates(current)
      current
    }

  suspend fun deleteCustomTemplate(templateId: String): List<InspectionTemplate> =
    withContext(Dispatchers.IO) {
      val current = loadTemplates()
      val updated = current.filterNot { it.id == templateId && !it.isBuiltIn }
      writeTemplates(updated)
      updated
    }

  suspend fun loadRecords(): List<FilledInspectionRecord> =
    withContext(Dispatchers.IO) {
      if (!recordsFile.exists()) return@withContext emptyList()
      try {
        val arr = JSONArray(recordsFile.readText(Charsets.UTF_8))
        val out = mutableListOf<FilledInspectionRecord>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val valuesObj = obj.optJSONObject("fieldValues") ?: JSONObject()
          val map = mutableMapOf<String, String>()
          val keys = valuesObj.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            map[k] = valuesObj.optString(k)
          }
          val checked = jsonStringList(obj.optJSONArray("checkedItems"))
          val unchecked = jsonStringList(obj.optJSONArray("uncheckedItems"))
          out.add(
            FilledInspectionRecord(
              id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
              templateId = obj.optString("templateId"),
              templateName = obj.optString("templateName"),
              fieldValues = map,
              checkedItems = checked,
              uncheckedItems = unchecked,
              signatureFileName = obj.optString("signatureFileName").takeIf { it.isNotBlank() },
              createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
              updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            )
          )
        }
        out.sortedByDescending { it.updatedAt }
      } catch (_: Exception) {
        emptyList()
      }
    }

  suspend fun saveRecord(
    existingRecordId: String?,
    template: InspectionTemplate,
    fieldValues: Map<String, String>,
    checkedItems: List<String>,
    uncheckedItems: List<String>,
    signatureBitmap: Bitmap?,
    existingSignatureFileName: String?,
  ): Pair<FilledInspectionRecord, List<FilledInspectionRecord>> =
    withContext(Dispatchers.IO) {
      baseDir.mkdirs()
      signaturesDir.mkdirs()
      val recId = existingRecordId ?: UUID.randomUUID().toString()

      var sigName = existingSignatureFileName
      if (signatureBitmap != null && !signatureBitmap.isRecycled) {
        val outName = "tmpl_sig_${recId}.png"
        val outFile = File(signaturesDir, outName)
        FileOutputStream(outFile).use { fos ->
          signatureBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
          fos.flush()
        }
        sigName = outName
      }

      val now = System.currentTimeMillis()
      val record =
        FilledInspectionRecord(
          id = recId,
          templateId = template.id,
          templateName = template.name,
          fieldValues = fieldValues,
          checkedItems = checkedItems,
          uncheckedItems = uncheckedItems,
          signatureFileName = sigName,
          createdAt = now,
          updatedAt = now,
        )

      val current = loadRecords().toMutableList()
      val idx = current.indexOfFirst { it.id == recId }
      if (idx >= 0) {
        current[idx] = record.copy(createdAt = current[idx].createdAt)
      } else {
        current.add(0, record)
      }
      writeRecords(current)
      record to current.sortedByDescending { it.updatedAt }
    }

  suspend fun deleteRecord(recordId: String): List<FilledInspectionRecord> =
    withContext(Dispatchers.IO) {
      val current = loadRecords()
      val target = current.firstOrNull { it.id == recordId }
      target?.signatureFileName?.let { name -> File(signaturesDir, name).delete() }
      val updated = current.filterNot { it.id == recordId }
      writeRecords(updated)
      updated
    }

  private fun defaultBuiltInTemplates(): List<InspectionTemplate> {
    val allFields = InspectionFieldKey.entries.toList()
    return listOf(
      InspectionTemplate(
        id = "builtin_pharmacy_visit",
        name = context.getString(R.string.tmpl_default_visit_name),
        fields = allFields,
        checklistItems =
          listOf(
            "عدم وجود صيدلي مدير أو مناوب وقت المرور",
            "وجود أدوية منتهية الصلاحية بالأرفف أو الثلاجة",
            "عدم التزام بدرجة حرارة التخزين / سلسلة التبريد",
            "عدم وجود أو انتظام سجل الأدوية المؤثرة على الحالة النفسية",
            "وجود مستحضرات مجهولة المصدر أو غير مسجلة",
            "نقص اشتراطات النظافة أو التهوية داخل الصيدلية",
            "عدم وضع الترخيص أو اللافتة بمكان ظاهر",
          ),
        isBuiltIn = true,
      ),
      InspectionTemplate(
        id = "builtin_warning",
        name = context.getString(R.string.tmpl_default_warning_name),
        fields = allFields,
        checklistItems =
          listOf(
            "مخالفة لائحة الأسعار المقررة",
            "نقص أو تأخر في تحديث سجلات التفتيش",
            "ملاحظات تخزين وترتيب أرفف تحتاج تصحيح",
            "عدم توفر أو انتهاء صلاحية طفاية الحريق",
            "عدم التزام ببطاقات التعريف الخاصة بالعاملين",
            "مخالفات إدارية بسيطة تستوجب مهلة للتصحيح",
          ),
        isBuiltIn = true,
      ),
      InspectionTemplate(
        id = "builtin_destruction",
        name = context.getString(R.string.tmpl_default_destruction_name),
        fields = allFields,
        checklistItems =
          listOf(
            "أدوية منتهية الصلاحية ومفصولة عن البيع",
            "أدوية تالفة بسبب سوء التخزين أو الحرارة",
            "عبوات مفتوحة أو ملوثة أو فاقدة لبيانات التشغيلة",
            "مستحضرات غير مطابقة للمواصفات الظاهرية",
            "مستحضرات مسحوبة بقرار أو منشور رسمي",
          ),
        isBuiltIn = true,
      ),
    )
  }

  private fun writeTemplates(templates: List<InspectionTemplate>) {
    baseDir.mkdirs()
    val arr = JSONArray()
    templates.forEach { t ->
      arr.put(
        JSONObject().apply {
          put("id", t.id)
          put("name", t.name)
          put("isBuiltIn", t.isBuiltIn)
          put("createdAt", t.createdAt)
          put("fields", JSONArray(t.fields.map { it.name }))
          put("checklistItems", JSONArray(t.checklistItems))
        }
      )
    }
    atomicWrite(templatesFile, arr.toString())
  }

  private fun writeRecords(records: List<FilledInspectionRecord>) {
    baseDir.mkdirs()
    val arr = JSONArray()
    records.forEach { r ->
      val valuesObj = JSONObject()
      r.fieldValues.forEach { (k, v) -> valuesObj.put(k, v) }
      arr.put(
        JSONObject().apply {
          put("id", r.id)
          put("templateId", r.templateId)
          put("templateName", r.templateName)
          put("fieldValues", valuesObj)
          put("checkedItems", JSONArray(r.checkedItems))
          put("uncheckedItems", JSONArray(r.uncheckedItems))
          put("signatureFileName", r.signatureFileName.orEmpty())
          put("createdAt", r.createdAt)
          put("updatedAt", r.updatedAt)
        }
      )
    }
    atomicWrite(recordsFile, arr.toString())
  }

  private fun atomicWrite(target: File, content: String) {
    val tmp = File(target.parentFile, "${target.name}.tmp")
    tmp.writeText(content, Charsets.UTF_8)
    if (target.exists()) target.delete()
    if (!tmp.renameTo(target)) {
      tmp.copyTo(target, overwrite = true)
      tmp.delete()
    }
  }

  private fun jsonStringList(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    val out = mutableListOf<String>()
    for (i in 0 until arr.length()) {
      val s = arr.optString(i).trim()
      if (s.isNotEmpty()) out.add(s)
    }
    return out
  }
}

/**
 * Generates a real A4 official PDF report using framework PdfDocument + Canvas
 * with bundled Cairo font, RTL StaticLayout line wrapping, checkboxes, and signature.
 */
object InspectionReportPdfGenerator {

  private const val A4_W = 595
  private const val A4_H = 842
  private const val MARGIN = 36f

  fun exportReportPdf(
    context: Context,
    record: FilledInspectionRecord,
    signatureBitmap: Bitmap?,
    signatureFile: File?,
    outputFile: File,
  ): Pair<Boolean, Int> {
    val typeface =
      try {
        ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
      } catch (_: Exception) {
        Typeface.DEFAULT
      }
    val bold = Typeface.create(typeface, Typeface.BOLD)
    val contentW = (A4_W - MARGIN * 2).toInt()

    val titlePaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 18f
        this.typeface = bold
      }
    val subPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD1FAE5.toInt()
        textSize = 10.5f
        this.typeface = typeface
      }
    val sectionPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF0E7A5D.toInt()
        textSize = 12.5f
        this.typeface = bold
      }
    val labelPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF374151.toInt()
        textSize = 10.5f
        this.typeface = bold
      }
    val valuePaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF111827.toInt()
        textSize = 11f
        this.typeface = typeface
      }
    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD1D5DB.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 0.8f
      }
    val bannerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111827.toInt() }
    val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF9FAFB.toInt() }

    val pdf = PdfDocument()
    var pageNum = 0
    var currentPage: PdfDocument.Page? = null
    var y = MARGIN

    fun startPage(): Canvas {
      currentPage?.let { pdf.finishPage(it) }
      pageNum++
      val p = pdf.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, pageNum).create())
      currentPage = p
      val c = p.canvas
      c.drawColor(Color.WHITE)

      // Outer thin frame
      c.drawRect(18f, 18f, A4_W - 18f, A4_H - 18f, borderPaint)

      if (pageNum == 1) {
        c.drawRoundRect(RectF(MARGIN, MARGIN, A4_W - MARGIN, MARGIN + 60f), 8f, 8f, bannerFill)
        drawRtl(c, record.templateName, MARGIN + 12f, MARGIN + 10f, contentW - 24, titlePaint, Layout.Alignment.ALIGN_CENTER)
        val dateVal = record.fieldValues[InspectionFieldKey.DATE.name].orEmpty()
          .ifBlank { ArabicUtils.formatArabicDate(record.updatedAt) }
        drawRtl(c, dateVal, MARGIN + 12f, MARGIN + 38f, contentW - 24, subPaint, Layout.Alignment.ALIGN_CENTER)
        y = MARGIN + 78f
      } else {
        y = MARGIN
      }
      return c
    }

    fun ensureSpace(needed: Float): Canvas {
      val cur = currentPage ?: return startPage()
      return if (y + needed > A4_H - 46f) startPage() else cur.canvas
    }

    return try {
      var canvas = startPage()

      // Ordered form fields (skip SIGNATURE; rendered at bottom)
      val orderedFields =
        listOf(
          InspectionFieldKey.FACILITY_NAME,
          InspectionFieldKey.ADDRESS,
          InspectionFieldKey.LICENSE_NUMBER,
          InspectionFieldKey.DATE,
          InspectionFieldKey.INSPECTOR_NAME,
          InspectionFieldKey.NOTES,
          InspectionFieldKey.DECISION,
        )

      orderedFields.forEach { key ->
        val raw = record.fieldValues[key.name]
        if (raw == null) return@forEach // field wasn't included in this template
        val displayVal = raw.trim().ifEmpty { "—" }
        val labelStr = "${context.getString(key.labelRes)}:"
        val valLayout = buildRtlLayout(displayVal, contentW - 135, valuePaint)
        val rowH = (valLayout.height.coerceAtLeast(18)) + 16f
        canvas = ensureSpace(rowH + 6f)

        canvas.drawRoundRect(RectF(MARGIN, y, A4_W - MARGIN, y + rowH), 5f, 5f, boxFill)
        canvas.drawRoundRect(RectF(MARGIN, y, A4_W - MARGIN, y + rowH), 5f, 5f, borderPaint)

        // Label on the right (RTL)
        drawRtl(canvas, labelStr, A4_W - MARGIN - 118f, y + 8f, 110, labelPaint, Layout.Alignment.ALIGN_NORMAL)
        // Value on the left of label
        canvas.save()
        canvas.translate(MARGIN + 10f, y + 8f)
        valLayout.draw(canvas)
        canvas.restore()

        y += rowH + 6f
      }

      // Checklist section
      if (record.checkedItems.isNotEmpty() || record.uncheckedItems.isNotEmpty()) {
        canvas = ensureSpace(46f)
        y += 8f
        drawRtl(
          canvas,
          context.getString(R.string.tmpl_pdf_checked_section),
          MARGIN,
          y,
          contentW,
          sectionPaint,
          Layout.Alignment.ALIGN_NORMAL,
        )
        y += 22f

        val checkedPaint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB91C1C.toInt()
            textSize = 10.5f
            this.typeface = bold
          }
        if (record.checkedItems.isEmpty()) {
          val h = drawRtl(canvas, context.getString(R.string.tmpl_pdf_no_checked), MARGIN, y, contentW, valuePaint, Layout.Alignment.ALIGN_NORMAL)
          y += h + 10f
        } else {
          record.checkedItems.forEach { item ->
            val layout = buildRtlLayout("☑  $item", contentW - 16, checkedPaint)
            canvas = ensureSpace(layout.height + 10f)
            canvas.save()
            canvas.translate(MARGIN + 8f, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 6f
          }
          y += 6f
        }

        if (record.uncheckedItems.isNotEmpty()) {
          canvas = ensureSpace(32f)
          drawRtl(
            canvas,
            context.getString(R.string.tmpl_pdf_unchecked_section),
            MARGIN,
            y,
            contentW,
            labelPaint,
            Layout.Alignment.ALIGN_NORMAL,
          )
          y += 20f
          record.uncheckedItems.forEach { item ->
            val layout = buildRtlLayout("☐  $item", contentW - 16, valuePaint)
            canvas = ensureSpace(layout.height + 8f)
            canvas.save()
            canvas.translate(MARGIN + 8f, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 5f
          }
        }
      }

      // Signature block if template includes SIGNATURE
      val hasSigField = record.fieldValues.containsKey(InspectionFieldKey.SIGNATURE.name)
      if (hasSigField || signatureBitmap != null || (signatureFile?.exists() == true)) {
        val loadedSig =
          signatureBitmap?.takeIf { !it.isRecycled }
            ?: signatureFile?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
        val shouldRecycleLoaded = loadedSig != null && loadedSig !== signatureBitmap

        canvas = ensureSpace(110f)
        y += 14f
        val sigBoxW = 210f
        val sigBoxH = 86f
        val sigLeft = MARGIN + 6f
        canvas.drawRoundRect(RectF(sigLeft, y, sigLeft + sigBoxW, y + sigBoxH), 6f, 6f, borderPaint)
        drawRtl(
          canvas,
          context.getString(R.string.tmpl_pdf_signature_title),
          sigLeft + 8f,
          y + 6f,
          (sigBoxW - 16f).toInt(),
          labelPaint,
          Layout.Alignment.ALIGN_CENTER,
        )
        if (loadedSig != null) {
          val maxW = sigBoxW - 24f
          val maxH = sigBoxH - 30f
          val sc = min(maxW / loadedSig.width.coerceAtLeast(1), maxH / loadedSig.height.coerceAtLeast(1))
          val dw = loadedSig.width * sc
          val dh = loadedSig.height * sc
          val dx = sigLeft + (sigBoxW - dw) / 2f
          val dy = y + 26f + (maxH - dh) / 2f
          canvas.drawBitmap(loadedSig, null, RectF(dx, dy, dx + dw, dy + dh), Paint(Paint.FILTER_BITMAP_FLAG))
          if (shouldRecycleLoaded && !loadedSig.isRecycled) loadedSig.recycle()
        }
        y += sigBoxH
      }

      currentPage?.let { pdf.finishPage(it) }
      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        pdf.writeTo(fos)
        fos.flush()
      }
      (outputFile.exists() && outputFile.length() > 0L) to pageNum
    } catch (_: Exception) {
      outputFile.delete()
      false to 0
    } finally {
      pdf.close()
    }
  }

  private fun buildRtlLayout(text: String, width: Int, paint: TextPaint): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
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
  ): Int {
    if (width <= 0 || text.isEmpty()) return 0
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
    return layout.height
  }
}
