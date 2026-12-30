package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.CaseBundleResult
import com.example.model.ReceiptRecord
import com.example.model.RedactionBox
import com.example.model.SavedTextStamp
import com.example.model.ScanFilter
import com.example.model.ScannedDocument
import com.example.model.TextStampColor
import com.example.util.ArabicUtils
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun loadCairoTypeface(context: Context): Typeface =
  try {
    ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
  } catch (_: Exception) {
    Typeface.DEFAULT
  }

private fun drawRtlText(
  canvas: Canvas,
  text: String,
  x: Float,
  y: Float,
  width: Int,
  paint: TextPaint,
  align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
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

// -----------------------------------------------------------------------------
// 1) Redaction Processor («تظليل البيانات»)
// -----------------------------------------------------------------------------

object RedactionProcessor {

  /**
   * Burns solid pure-black rectangles directly into the decoded page bitmap pixels
   * and writes a NEW JPEG file so the original image is never modified and hidden
   * data cannot be recovered from the output image/PDF.
   */
  fun burnRedactionBoxesToFile(
    sourceFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    boxes: List<RedactionBox>,
    outputFile: File,
    maxDim: Int = 2400,
  ): Boolean {
    if (!sourceFile.exists() || !sourceFile.isFile || boxes.isEmpty()) return false
    val src =
      ImageProcessor.loadProcessedBitmap(
        file = sourceFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = maxDim,
        useCache = false,
      ) ?: return false

    var mutableBmp: Bitmap? = null
    return try {
      mutableBmp = src.copy(Bitmap.Config.ARGB_8888, true) ?: return false
      val canvas = Canvas(mutableBmp)
      val blackPaint =
        Paint().apply {
          color = Color.BLACK
          style = Paint.Style.FILL
          isAntiAlias = false
        }
      val w = mutableBmp.width.toFloat()
      val h = mutableBmp.height.toFloat()
      boxes.forEach { rawBox ->
        val b = rawBox.normalized()
        if (b.width > 0.004f && b.height > 0.004f) {
          canvas.drawRect(b.left * w, b.top * h, b.right * w, b.bottom * h, blackPaint)
        }
      }

      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        if (!mutableBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)) {
          outputFile.delete()
          return false
        }
        fos.flush()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      false
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      if (mutableBmp != null && !mutableBmp.isRecycled) mutableBmp.recycle()
      if (!src.isRecycled) src.recycle()
    }
  }
}

// -----------------------------------------------------------------------------
// 2) Case Bundle Generator («ملف القضية» with real PDF index page)
// -----------------------------------------------------------------------------

object CaseBundleGenerator {

  private const val A4_W = 595
  private const val A4_H = 842
  private const val MARGIN = 38f
  private const val ROWS_PER_INDEX_PAGE = 17
  private const val MAX_PAGE_RENDER_DIM = 1550

  fun buildCaseBundlePdf(
    context: Context,
    bundleTitle: String,
    dateLine: String,
    documents: List<ScannedDocument>,
    pageFileProvider: (docId: String, fileName: String) -> File,
    outputFile: File,
    isCancelled: () -> Boolean,
    onProgress: (docIdx: Int, totalDocs: Int) -> Unit,
  ): CaseBundleResult? {
    if (documents.isEmpty()) return null
    val validDocs = documents.filter { it.pages.isNotEmpty() }
    if (validDocs.isEmpty()) return null

    val contentPageCount = validDocs.sumOf { it.pages.size }
    val indexPageCount = max(1, ceil(validDocs.size.toDouble() / ROWS_PER_INDEX_PAGE.toDouble()).toInt())
    val totalPages = indexPageCount + contentPageCount

    // Precompute exact page ranges (1-based, including index pages)
    data class IndexRow(
      val order: Int,
      val title: String,
      val startPage: Int,
      val endPage: Int,
    )

    val rows = mutableListOf<IndexRow>()
    var cursor = indexPageCount + 1
    validDocs.forEachIndexed { idx, doc ->
      val start = cursor
      val end = cursor + doc.pages.size - 1
      rows.add(IndexRow(order = idx + 1, title = doc.name, startPage = start, endPage = end))
      cursor = end + 1
    }

    val pdf = PdfDocument()
    val typeface = loadCairoTypeface(context)
    var createdPageNumber = 0

    return try {
      // 1) Render the real index page(s) («فهرس الملف»)
      val chunks = rows.chunked(ROWS_PER_INDEX_PAGE)
      for ((chunkIdx, chunkRows) in chunks.withIndex()) {
        if (isCancelled()) return null
        createdPageNumber++
        val info = PdfDocument.PageInfo.Builder(A4_W, A4_H, createdPageNumber).create()
        val page = pdf.startPage(info)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val contentW = (A4_W - MARGIN * 2).toInt()
        var y = MARGIN

        // Header banner
        val bannerPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111827.toInt()
            style = Paint.Style.FILL
          }
        val bannerRect = RectF(MARGIN, y, A4_W - MARGIN, y + 66f)
        canvas.drawRoundRect(bannerRect, 10f, 10f, bannerPaint)

        val titlePaint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
          }
        drawRtlText(
          canvas,
          context.getString(R.string.case_bundle_index_title),
          MARGIN + 14f,
          y + 10f,
          contentW - 28,
          titlePaint,
          Layout.Alignment.ALIGN_CENTER,
        )

        val subPaint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD1FAE5.toInt()
            textSize = 11.5f
            this.typeface = typeface
          }
        val subLine = "$bundleTitle  •  $dateLine"
        drawRtlText(
          canvas,
          subLine,
          MARGIN + 14f,
          y + 42f,
          contentW - 28,
          subPaint,
          Layout.Alignment.ALIGN_CENTER,
        )
        y += 84f

        // Table header
        val headerBgPaint = Paint().apply { color = 0xFFF3F4F6.toInt() }
        val borderPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD1D5DB.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1f
          }
        val colHeaderH = 30f
        canvas.drawRect(MARGIN, y, A4_W - MARGIN, y + colHeaderH, headerBgPaint)
        canvas.drawRect(MARGIN, y, A4_W - MARGIN, y + colHeaderH, borderPaint)

        val colNumW = 42f
        val colPagesW = 104f
        val colTitleW = contentW - colNumW - colPagesW

        // RTL column boundaries: Right = رقم, Center = المستند, Left = الصفحات
        val numLeft = A4_W - MARGIN - colNumW
        val pagesRight = MARGIN + colPagesW

        val colTitlePaint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111827.toInt()
            textSize = 11.5f
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
          }
        drawRtlText(
          canvas,
          context.getString(R.string.case_bundle_index_col_num),
          numLeft + 4f,
          y + 7f,
          (colNumW - 8f).toInt(),
          colTitlePaint,
          Layout.Alignment.ALIGN_CENTER,
        )
        drawRtlText(
          canvas,
          context.getString(R.string.case_bundle_index_col_item),
          pagesRight + 8f,
          y + 7f,
          (colTitleW - 16f).toInt(),
          colTitlePaint,
          Layout.Alignment.ALIGN_NORMAL,
        )
        drawRtlText(
          canvas,
          context.getString(R.string.case_bundle_index_col_pages),
          MARGIN + 6f,
          y + 7f,
          (colPagesW - 12f).toInt(),
          colTitlePaint,
          Layout.Alignment.ALIGN_CENTER,
        )
        canvas.drawLine(numLeft, y, numLeft, y + colHeaderH, borderPaint)
        canvas.drawLine(pagesRight, y, pagesRight, y + colHeaderH, borderPaint)
        y += colHeaderH

        val cellPaint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1F2937.toInt()
            textSize = 11f
            this.typeface = typeface
          }
        val zebraPaint = Paint().apply { color = 0xFFFAFAFA.toInt() }
        val rowH = 34f

        chunkRows.forEachIndexed { rIdx, row ->
          if (rIdx % 2 == 1) {
            canvas.drawRect(MARGIN, y, A4_W - MARGIN, y + rowH, zebraPaint)
          }
          canvas.drawRect(MARGIN, y, A4_W - MARGIN, y + rowH, borderPaint)
          canvas.drawLine(numLeft, y, numLeft, y + rowH, borderPaint)
          canvas.drawLine(pagesRight, y, pagesRight, y + rowH, borderPaint)

          drawRtlText(
            canvas,
            ArabicUtils.toArabicIndicDigits(row.order),
            numLeft + 4f,
            y + 9f,
            (colNumW - 8f).toInt(),
            cellPaint,
            Layout.Alignment.ALIGN_CENTER,
          )
          val truncatedName = if (row.title.length > 46) row.title.take(45) + "…" else row.title
          drawRtlText(
            canvas,
            truncatedName,
            pagesRight + 8f,
            y + 9f,
            (colTitleW - 16f).toInt(),
            cellPaint,
            Layout.Alignment.ALIGN_NORMAL,
          )
          val pagesLabel =
            if (row.startPage == row.endPage) {
              context.getString(R.string.case_bundle_page_single, ArabicUtils.toArabicIndicDigits(row.startPage))
            } else {
              context.getString(
                R.string.case_bundle_page_range,
                ArabicUtils.toArabicIndicDigits(row.startPage),
                ArabicUtils.toArabicIndicDigits(row.endPage),
              )
            }
          drawRtlText(
            canvas,
            pagesLabel,
            MARGIN + 6f,
            y + 9f,
            (colPagesW - 12f).toInt(),
            cellPaint,
            Layout.Alignment.ALIGN_CENTER,
          )
          y += rowH
        }

        // Total pages footer on the index page
        val totalText =
          context.getString(
            R.string.case_bundle_index_total,
            ArabicUtils.toArabicIndicDigits(totalPages),
          )
        val totalBg =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFECFDF5.toInt()
            style = Paint.Style.FILL
          }
        val totalBorder =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF10B981.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1f
          }
        val footerY = A4_H - MARGIN - 42f
        val footerRect = RectF(MARGIN, footerY, A4_W - MARGIN, footerY + 32f)
        canvas.drawRoundRect(footerRect, 8f, 8f, totalBg)
        canvas.drawRoundRect(footerRect, 8f, 8f, totalBorder)

        val totalPaint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF065F46.toInt()
            textSize = 11.5f
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
          }
        drawRtlText(
          canvas,
          totalText,
          MARGIN + 10f,
          footerY + 8f,
          contentW - 20,
          totalPaint,
          Layout.Alignment.ALIGN_CENTER,
        )

        if (chunks.size > 1) {
          val idxPageNotePaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
              color = 0xFF6B7280.toInt()
              textSize = 9.5f
              this.typeface = typeface
            }
          drawRtlText(
            canvas,
            "${ArabicUtils.toArabicIndicDigits(chunkIdx + 1)} / ${ArabicUtils.toArabicIndicDigits(chunks.size)}",
            MARGIN,
            A4_H - MARGIN + 4f,
            contentW,
            idxPageNotePaint,
            Layout.Alignment.ALIGN_CENTER,
          )
        }

        pdf.finishPage(page)
      }

      // 2) Append all actual document pages in exact order (one bitmap decoded at a time)
      val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      validDocs.forEachIndexed { docIdx, doc ->
        if (isCancelled()) return null
        onProgress(docIdx + 1, validDocs.size)
        doc.pages.forEach { sp ->
          if (isCancelled()) return null
          val file = pageFileProvider(doc.id, sp.fileName)
          val bmp =
            ImageProcessor.loadProcessedBitmap(
              file = file,
              rotationDegrees = sp.rotationDegrees,
              filter = sp.effectiveFilter(doc.filter),
              maxDimension = MAX_PAGE_RENDER_DIM,
              useCache = false,
              noteAnnotation = sp.noteAnnotation,
            ) ?: return@forEach
          try {
            createdPageNumber++
            val isLandscape = bmp.width > bmp.height
            val pageW = if (isLandscape) A4_H else A4_W
            val pageH = if (isLandscape) A4_W else A4_H
            val info = PdfDocument.PageInfo.Builder(pageW, pageH, createdPageNumber).create()
            val page = pdf.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val pad = 16f
            val availW = pageW - pad * 2f
            val availH = pageH - pad * 2f
            val scale = min(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
            val dw = bmp.width * scale
            val dh = bmp.height * scale
            val left = (pageW - dw) / 2f
            val top = (pageH - dh) / 2f
            val dstRect = RectF(left, top, left + dw, top + dh)
            canvas.drawBitmap(bmp, null, dstRect, drawPaint)

            pdf.finishPage(page)
          } finally {
            if (!bmp.isRecycled) bmp.recycle()
          }
        }
      }

      if (isCancelled()) return null
      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        pdf.writeTo(fos)
        fos.flush()
      }
      if (outputFile.exists() && outputFile.length() > 0L) {
        CaseBundleResult(
          filePath = outputFile.absolutePath,
          displayName = outputFile.nameWithoutExtension,
          itemCount = validDocs.size,
          indexPageCount = indexPageCount,
          totalPages = createdPageNumber,
          fileSizeBytes = outputFile.length(),
        )
      } else {
        outputFile.delete()
        null
      }
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      null
    } catch (_: Exception) {
      outputFile.delete()
      null
    } finally {
      try {
        pdf.close()
      } catch (_: Exception) {}
    }
  }
}

// -----------------------------------------------------------------------------
// 3) Receipt of Original Repository & Renderer («استلمت الأصل»)
// -----------------------------------------------------------------------------

class ReceiptRepository(private val context: Context) {
  companion object {
    private const val DIR_NAME = "receipts"
    private const val INDEX_FILE = "receipts_index.json"
    private const val MAX_RECEIPTS = 30
  }

  private val dir: File = File(context.filesDir, DIR_NAME).apply { mkdirs() }
  private val indexFile: File = File(dir, INDEX_FILE)

  fun signatureFile(fileName: String): File = File(dir, fileName)

  suspend fun loadReceipts(): List<ReceiptRecord> =
    withContext(Dispatchers.IO) {
      if (!indexFile.exists()) return@withContext emptyList()
      try {
        val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
        val out = mutableListOf<ReceiptRecord>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
          val sigName =
            if (obj.isNull("signatureFileName")) null
            else obj.optString("signatureFileName").takeIf { it.isNotBlank() && File(dir, it).exists() }
          out.add(
            ReceiptRecord(
              id = id,
              receiverName = obj.optString("receiverName"),
              receiverTitle = obj.optString("receiverTitle"),
              dateText = obj.optString("dateText"),
              docDescription = obj.optString("docDescription"),
              pageCountText = obj.optString("pageCountText"),
              signatureFileName = sigName,
              createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            )
          )
        }
        out.sortedByDescending { it.createdAt }
      } catch (_: Exception) {
        emptyList()
      }
    }

  suspend fun saveReceipt(
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: Bitmap?,
  ): ReceiptRecord =
    withContext(Dispatchers.IO) {
      dir.mkdirs()
      val id = UUID.randomUUID().toString()
      var sigFileName: String? = null
      if (signatureBitmap != null && !signatureBitmap.isRecycled) {
        val fname = "receipt_sig_${id}.png"
        val outFile = File(dir, fname)
        try {
          FileOutputStream(outFile).use { fos ->
            signatureBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            fos.flush()
          }
          if (outFile.exists() && outFile.length() > 0L) sigFileName = fname
        } catch (_: Exception) {
          outFile.delete()
        }
      }
      val record =
        ReceiptRecord(
          id = id,
          receiverName = receiverName.trim(),
          receiverTitle = receiverTitle.trim(),
          dateText = dateText.trim(),
          docDescription = docDescription.trim(),
          pageCountText = pageCountText.trim(),
          signatureFileName = sigFileName,
          createdAt = System.currentTimeMillis(),
        )
      val existing = loadReceipts().toMutableList()
      existing.add(0, record)
      val kept = existing.sortedByDescending { it.createdAt }.take(MAX_RECEIPTS)
      val removed = existing.filter { item -> kept.none { it.id == item.id } }
      removed.forEach { old -> old.signatureFileName?.let { File(dir, it).delete() } }
      persist(kept)
      record
    }

  suspend fun deleteReceipt(receiptId: String): List<ReceiptRecord> =
    withContext(Dispatchers.IO) {
      val current = loadReceipts()
      current.firstOrNull { it.id == receiptId }?.signatureFileName?.let { File(dir, it).delete() }
      val remaining = current.filterNot { it.id == receiptId }
      persist(remaining)
      remaining
    }

  private fun persist(list: List<ReceiptRecord>) {
    val arr = JSONArray()
    list.forEach { rec ->
      arr.put(
        JSONObject()
          .put("id", rec.id)
          .put("receiverName", rec.receiverName)
          .put("receiverTitle", rec.receiverTitle)
          .put("dateText", rec.dateText)
          .put("docDescription", rec.docDescription)
          .put("pageCountText", rec.pageCountText)
          .put("signatureFileName", rec.signatureFileName ?: JSONObject.NULL)
          .put("createdAt", rec.createdAt)
      )
    }
    val tmp = File(dir, "$INDEX_FILE.tmp")
    FileOutputStream(tmp).use { fos ->
      fos.write(arr.toString(2).toByteArray(Charsets.UTF_8))
      fos.flush()
    }
    if (indexFile.exists()) indexFile.delete()
    tmp.renameTo(indexFile)
  }
}

object ReceiptPageRenderer {

  private const val PAGE_W = 1240
  private const val PAGE_H = 1754

  fun renderToFile(
    context: Context,
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: Bitmap?,
    outputFile: File,
  ): Boolean {
    var bmp: Bitmap? = null
    return try {
      bmp = Bitmap.createBitmap(PAGE_W, PAGE_H, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bmp)
      canvas.drawColor(Color.WHITE)

      val typeface = loadCairoTypeface(context)
      val boldTypeface = Typeface.create(typeface, Typeface.BOLD)
      val margin = 82f
      val contentW = (PAGE_W - margin * 2).toInt()

      // Outer official frame
      val framePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF1F2937.toInt()
          style = Paint.Style.STROKE
          strokeWidth = 4f
        }
      canvas.drawRoundRect(
        RectF(margin - 20f, margin - 20f, PAGE_W - margin + 20f, PAGE_H - margin + 20f),
        20f,
        20f,
        framePaint,
      )

      var y = margin + 26f

      // Dark official header bar
      val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111827.toInt() }
      canvas.drawRoundRect(RectF(margin, y, PAGE_W - margin, y + 124f), 16f, 16f, headerBg)

      val headerTitlePaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          textSize = 46f
          this.typeface = boldTypeface
        }
      drawRtlText(
        canvas,
        context.getString(R.string.receipt_header_title),
        margin + 24f,
        y + 30f,
        contentW - 48,
        headerTitlePaint,
        Layout.Alignment.ALIGN_CENTER,
      )
      y += 170f

      // Acknowledgement sentence
      val stmtPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF374151.toInt()
          textSize = 29f
          this.typeface = typeface
        }
      val stmtH =
        drawRtlText(
          canvas,
          context.getString(R.string.receipt_statement_line),
          margin + 12f,
          y,
          contentW - 24,
          stmtPaint,
          Layout.Alignment.ALIGN_CENTER,
        )
      y += stmtH + 46f

      // Field rows
      val labelPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF065F46.toInt()
          textSize = 26f
          this.typeface = boldTypeface
        }
      val valuePaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF111827.toInt()
          textSize = 30f
          this.typeface = typeface
        }
      val rowBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF9FAFB.toInt() }
      val rowBorder =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFFD1D5DB.toInt()
          style = Paint.Style.STROKE
          strokeWidth = 2f
        }

      fun drawFieldRow(label: String, value: String, minHeight: Float = 112f) {
        val displayVal = value.trim().ifEmpty { "—" }
        val textLayout =
          StaticLayout.Builder.obtain(displayVal, 0, displayVal.length, valuePaint, contentW - 60)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        val boxH = max(minHeight, textLayout.height + 76f)
        val rect = RectF(margin, y, PAGE_W - margin, y + boxH)
        canvas.drawRoundRect(rect, 14f, 14f, rowBg)
        canvas.drawRoundRect(rect, 14f, 14f, rowBorder)
        drawRtlText(canvas, label, margin + 28f, y + 18f, contentW - 56, labelPaint, Layout.Alignment.ALIGN_NORMAL)
        drawRtlText(canvas, displayVal, margin + 28f, y + 58f, contentW - 56, valuePaint, Layout.Alignment.ALIGN_NORMAL)
        y += boxH + 26f
      }

      drawFieldRow(context.getString(R.string.receipt_receiver_name_label), receiverName)
      drawFieldRow(context.getString(R.string.receipt_receiver_title_label), receiverTitle)
      drawFieldRow(context.getString(R.string.receipt_date_label), dateText)
      drawFieldRow(context.getString(R.string.receipt_doc_desc_label), docDescription, minHeight = 154f)
      drawFieldRow(context.getString(R.string.receipt_page_count_label), pageCountText)

      // Signature area
      val sigBoxTop = y + 20f
      val sigBoxBottom = min(PAGE_H - margin - 90f, sigBoxTop + 310f)
      val sigRect = RectF(margin, sigBoxTop, PAGE_W - margin, sigBoxBottom)
      canvas.drawRoundRect(sigRect, 16f, 16f, rowBg)
      canvas.drawRoundRect(sigRect, 16f, 16f, rowBorder)
      drawRtlText(
        canvas,
        context.getString(R.string.receipt_signature_label),
        margin + 28f,
        sigBoxTop + 18f,
        contentW - 56,
        labelPaint,
        Layout.Alignment.ALIGN_NORMAL,
      )

      if (signatureBitmap != null && !signatureBitmap.isRecycled) {
        val innerPad = 36f
        val availW = sigRect.width() - innerPad * 2f
        val availH = sigRect.height() - 80f
        val scale = min(availW / signatureBitmap.width.toFloat(), availH / signatureBitmap.height.toFloat())
        val dw = signatureBitmap.width * scale
        val dh = signatureBitmap.height * scale
        val left = sigRect.centerX() - dw / 2f
        val top = sigBoxTop + 62f + (availH - dh) / 2f
        canvas.drawBitmap(
          signatureBitmap,
          null,
          RectF(left, top, left + dw, top + dh),
          Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
      }

      // Footer note
      val footerPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF6B7280.toInt()
          textSize = 22f
          this.typeface = typeface
        }
      drawRtlText(
        canvas,
        "Ans scan • ${context.getString(R.string.receipt_header_title)}",
        margin,
        PAGE_H - margin - 38f,
        contentW,
        footerPaint,
        Layout.Alignment.ALIGN_CENTER,
      )

      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        if (!bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)) {
          outputFile.delete()
          return false
        }
        fos.flush()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      false
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      if (bmp != null && !bmp.isRecycled) bmp.recycle()
    }
  }
}

// -----------------------------------------------------------------------------
// 4) Text Stamp Library Repository & Renderer («مكتبة الأختام»)
// -----------------------------------------------------------------------------

class TextStampRepository(private val context: Context) {
  companion object {
    private const val DIR_NAME = "text_stamps"
    private const val INDEX_FILE = "stamps_index.json"
  }

  private val dir: File = File(context.filesDir, DIR_NAME).apply { mkdirs() }
  private val indexFile: File = File(dir, INDEX_FILE)

  suspend fun loadStamps(): List<SavedTextStamp> =
    withContext(Dispatchers.IO) {
      if (!indexFile.exists()) {
        // Seed the 3 default Egyptian inspection text stamps on very first run
        val now = System.currentTimeMillis()
        val defaults =
          listOf(
            SavedTextStamp(
              id = "default_reviewed",
              name = context.getString(R.string.stamp_lib_default_1),
              text = context.getString(R.string.stamp_lib_default_1),
              color = TextStampColor.BLUE,
              createdAt = now,
            ),
            SavedTextStamp(
              id = "default_true_copy",
              name = context.getString(R.string.stamp_lib_default_2),
              text = context.getString(R.string.stamp_lib_default_2),
              color = TextStampColor.RED,
              createdAt = now - 1L,
            ),
            SavedTextStamp(
              id = "default_original_seal",
              name = context.getString(R.string.stamp_lib_default_3),
              text = context.getString(R.string.stamp_lib_default_3),
              color = TextStampColor.RED,
              createdAt = now - 2L,
            ),
          )
        persist(defaults)
        return@withContext defaults
      }
      try {
        val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
        val out = mutableListOf<SavedTextStamp>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
          val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
          val text = obj.optString("text").takeIf { it.isNotBlank() } ?: continue
          val colorKey = obj.optString("color")
          val color =
            TextStampColor.entries.firstOrNull { it.name.equals(colorKey, ignoreCase = true) }
              ?: TextStampColor.RED
          out.add(
            SavedTextStamp(
              id = id,
              name = name,
              text = text,
              color = color,
              createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            )
          )
        }
        out.sortedByDescending { it.createdAt }
      } catch (_: Exception) {
        emptyList()
      }
    }

  suspend fun createStamp(name: String, text: String, color: TextStampColor): List<SavedTextStamp> =
    withContext(Dispatchers.IO) {
      val current = loadStamps().toMutableList()
      current.add(
        0,
        SavedTextStamp(
          id = UUID.randomUUID().toString(),
          name = name.trim(),
          text = text.trim(),
          color = color,
          createdAt = System.currentTimeMillis(),
        ),
      )
      persist(current)
      current
    }

  suspend fun deleteStamp(stampId: String): List<SavedTextStamp> =
    withContext(Dispatchers.IO) {
      val remaining = loadStamps().filterNot { it.id == stampId }
      persist(remaining)
      remaining
    }

  private fun persist(list: List<SavedTextStamp>) {
    dir.mkdirs()
    val arr = JSONArray()
    list.forEach { s ->
      arr.put(
        JSONObject()
          .put("id", s.id)
          .put("name", s.name)
          .put("text", s.text)
          .put("color", s.color.name)
          .put("createdAt", s.createdAt)
      )
    }
    val tmp = File(dir, "$INDEX_FILE.tmp")
    FileOutputStream(tmp).use { fos ->
      fos.write(arr.toString(2).toByteArray(Charsets.UTF_8))
      fos.flush()
    }
    if (indexFile.exists()) indexFile.delete()
    tmp.renameTo(indexFile)
  }
}

object TextStampRenderer {

  /**
   * Renders a crisp transparent official double-bordered rectangular stamp bitmap.
   */
  fun renderStampBitmap(context: Context, stamp: SavedTextStamp): Bitmap {
    val typeface = Typeface.create(loadCairoTypeface(context), Typeface.BOLD)
    val textSizePx = 48f
    val textPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = stamp.color.argb
        textSize = textSizePx
        this.typeface = typeface
      }

    val maxLineW = 540
    val desiredW =
      ceil(Layout.getDesiredWidth(stamp.text, textPaint)).toInt().coerceIn(220, maxLineW)
    val layout =
      StaticLayout.Builder.obtain(stamp.text, 0, stamp.text.length, textPaint, desiredW)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setTextDirection(TextDirectionHeuristics.RTL)
        .setIncludePad(false)
        .build()

    val padX = 42
    val padY = 26
    val bmpW = (desiredW + padX * 2).coerceAtLeast(240)
    val bmpH = (layout.height + padY * 2).coerceAtLeast(110)

    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.TRANSPARENT)

    val outerStroke =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = stamp.color.argb
        style = Paint.Style.STROKE
        strokeWidth = 7f
      }
    val innerStroke =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = stamp.color.argb
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
      }
    val tintBg =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = (stamp.color.argb and 0x00FFFFFF) or 0x12000000
        style = Paint.Style.FILL
      }

    val outerRect = RectF(6f, 6f, bmpW - 6f, bmpH - 6f)
    val innerRect = RectF(16f, 16f, bmpW - 16f, bmpH - 16f)
    canvas.drawRoundRect(outerRect, 14f, 14f, tintBg)
    canvas.drawRoundRect(outerRect, 14f, 14f, outerStroke)
    canvas.drawRoundRect(innerRect, 10f, 10f, innerStroke)

    canvas.save()
    canvas.translate(padX.toFloat(), ((bmpH - layout.height) / 2f))
    layout.draw(canvas)
    canvas.restore()

    return bitmap
  }

  /**
   * Burns the placed text stamp directly into a NEW page JPEG file.
   */
  fun burnStampOntoPage(
    context: Context,
    sourcePageFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    stamp: SavedTextStamp,
    centerXFraction: Float,
    centerYFraction: Float,
    widthFraction: Float,
    stampRotationDegrees: Float,
    outputFile: File,
    maxDim: Int = 2400,
  ): Boolean {
    if (!sourcePageFile.exists() || !sourcePageFile.isFile) return false
    val pageBmp =
      ImageProcessor.loadProcessedBitmap(
        file = sourcePageFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = maxDim,
        useCache = false,
      ) ?: return false

    var mutableBmp: Bitmap? = null
    var stampBmp: Bitmap? = null
    return try {
      mutableBmp = pageBmp.copy(Bitmap.Config.ARGB_8888, true) ?: return false
      stampBmp = renderStampBitmap(context, stamp)

      val canvas = Canvas(mutableBmp)
      val drawW = (mutableBmp.width * widthFraction).coerceAtLeast(60f)
      val aspect = stampBmp.height.toFloat() / stampBmp.width.toFloat().coerceAtLeast(1f)
      val drawH = drawW * aspect
      val cx = centerXFraction * mutableBmp.width
      val cy = centerYFraction * mutableBmp.height

      val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      canvas.save()
      canvas.translate(cx, cy)
      canvas.rotate(stampRotationDegrees)
      canvas.drawBitmap(
        stampBmp,
        Rect(0, 0, stampBmp.width, stampBmp.height),
        RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f),
        paint,
      )
      canvas.restore()

      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        if (!mutableBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)) {
          outputFile.delete()
          return false
        }
        fos.flush()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      false
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      if (stampBmp != null && !stampBmp.isRecycled) stampBmp.recycle()
      if (mutableBmp != null && !mutableBmp.isRecycled) mutableBmp.recycle()
      if (!pageBmp.isRecycled) pageBmp.recycle()
    }
  }
}
