package com.example.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin offline table structure detector & exporter.
 *
 * Uses Tesseract OCR word bounding boxes:
 *  1. Clusters words into rows by vertical overlap / baseline proximity.
 *  2. Finds column boundaries from x-projection whitespace gaps across aligned rows.
 *  3. Verifies genuine grid density & column alignment (rejects ordinary prose paragraphs!).
 *  4. Exports the verified/user-edited grid to:
 *     (a) a real RTL OOXML .xlsx file where every cell is an Excel cell, and
 *     (b) a real RTL Cairo-font PDF table view with crisp grid lines & pagination.
 */
object TableDetectionEngine {

  data class DetectedTable(
    val rows: List<List<String>>, // rows[0] is treated as header row; column order is RTL (index 0 = rightmost)
    val columnCount: Int,
  ) {
    val rowCount: Int get() = rows.size

    fun updateCell(rowIndex: Int, colIndex: Int, newValue: String): DetectedTable {
      if (rowIndex !in rows.indices || colIndex !in 0 until columnCount) return this
      val updated =
        rows.mapIndexed { r, row ->
          if (r == rowIndex) {
            row.mapIndexed { c, cell -> if (c == colIndex) newValue.trim() else cell }
          } else {
            row
          }
        }
      return copy(rows = updated)
    }
  }

  sealed interface TableDetectionResult {
    data class Found(val table: DetectedTable) : TableDetectionResult
    data object NoTableFound : TableDetectionResult
    data object NoTextFound : TableDetectionResult
  }

  private data class WordRow(
    val words: MutableList<TesseractOcrEngine.OcrWordBox>,
    var top: Int,
    var bottom: Int,
  ) {
    val centerY: Float get() = (top + bottom) * 0.5f
    val height: Int get() = (bottom - top).coerceAtLeast(1)
  }

  fun detectTable(ocrResult: TesseractOcrEngine.TesseractWordBoxResult): TableDetectionResult {
    val words = ocrResult.words.filter { it.text.isNotBlank() && it.width > 0 && it.height > 0 }
    if (words.isEmpty()) return TableDetectionResult.NoTextFound
    if (words.size < 4) return TableDetectionResult.NoTableFound

    val pageW = ocrResult.imageWidth.coerceAtLeast(1)
    val heights = words.map { it.height }.sorted()
    val medianH = heights[heights.size / 2].coerceAtLeast(8)

    // 1. Cluster words into rows using vertical overlap + center proximity
    val sortedByY = words.sortedBy { it.centerY }
    val rows = mutableListOf<WordRow>()
    for (w in sortedByY) {
      val match =
        rows.lastOrNull { row ->
          val overlap = min(row.bottom, w.bottom) - max(row.top, w.top)
          val minH = min(row.height, w.height).coerceAtLeast(1)
          val centerDiff = abs(row.centerY - w.centerY)
          overlap >= minH * 0.40f || centerDiff <= medianH * 0.50f
        }
      if (match != null) {
        match.words.add(w)
        if (w.top < match.top) match.top = w.top
        if (w.bottom > match.bottom) match.bottom = w.bottom
      } else {
        rows.add(WordRow(mutableListOf(w), w.top, w.bottom))
      }
    }

    if (rows.size < 2) return TableDetectionResult.NoTableFound

    // 2. Identify rows that have genuine internal column gaps (ignoring single-line prose/titles)
    val minInternalGap = max((medianH * 1.15f).toInt(), (pageW * 0.024f).toInt())
    val wordGapRows =
      rows.filter { row ->
        if (row.words.size < 2) return@filter false
        val xs = row.words.sortedBy { it.left }
        var bigGaps = 0
        for (i in 0 until xs.lastIndex) {
          val gap = xs[i + 1].left - xs[i].right
          if (gap >= minInternalGap) bigGaps++
        }
        bigGaps >= 1
      }

    // Need at least 2 multi-segment rows to form a table
    if (wordGapRows.size < 2) return TableDetectionResult.NoTableFound

    // 3. Build horizontal X-projection density across candidate rows
    val projection = IntArray(pageW)
    val rowWordSpans =
      wordGapRows.map { row ->
        val sorted = row.words.sortedBy { it.left }
        // Group adjacent words separated by normal space into phrase spans so normal word spaces
        // inside a cell never falsely split one cell into two columns!
        val spans = mutableListOf<IntRange>()
        var curStart = sorted.first().left
        var curEnd = sorted.first().right
        for (i in 1 until sorted.size) {
          val w = sorted[i]
          val gap = w.left - curEnd
          if (gap < minInternalGap) {
            curEnd = max(curEnd, w.right)
          } else {
            spans.add(curStart..curEnd)
            curStart = w.left
            curEnd = w.right
          }
        }
        spans.add(curStart..curEnd)
        spans
      }

    var minContentX = pageW
    var maxContentX = 0
    rowWordSpans.forEach { spans ->
      spans.forEach { range ->
        val l = range.first.coerceIn(0, pageW - 1)
        val r = range.last.coerceIn(l, pageW - 1)
        if (l < minContentX) minContentX = l
        if (r > maxContentX) maxContentX = r
        for (x in l..r) projection[x]++
      }
    }

    if (maxContentX <= minContentX + 20) return TableDetectionResult.NoTableFound

    // Allow tiny occupancy tolerance (1 row out of >=6) so one stray wide header word doesn't fuse columns
    val gapOccThreshold = if (wordGapRows.size >= 6) 1 else 0
    val minValleyWidth = max((medianH * 0.65f).toInt(), (pageW * 0.014f).toInt())

    val boundaries = mutableListOf<Int>()
    var inGap = false
    var gapStart = 0
    for (x in minContentX..maxContentX) {
      val empty = projection[x] <= gapOccThreshold
      if (empty && !inGap) {
        inGap = true
        gapStart = x
      } else if (!empty && inGap) {
        inGap = false
        val gapLen = x - gapStart
        if (gapLen >= minValleyWidth) {
          boundaries.add((gapStart + x) / 2)
        }
      }
    }

    if (boundaries.isEmpty()) return TableDetectionResult.NoTableFound

    // Columns in physical left-to-right order
    val colCount = boundaries.size + 1
    if (colCount < 2 || colCount > 14) return TableDetectionResult.NoTableFound

    fun colIndexLtr(cx: Float): Int {
      for (i in boundaries.indices) {
        if (cx < boundaries[i]) return i
      }
      return boundaries.size
    }

    // 4. Populate grid from rows that belong to the table (at least 1 word; contiguous block preference)
    //    Check each row's column occupancy
    val candidateGrid = mutableListOf<Pair<Boolean, List<String>>>() // (isMultiCol, rtlCells)
    for (row in rows) {
      val bucketsLtr = Array(colCount) { mutableListOf<TesseractOcrEngine.OcrWordBox>() }
      row.words.forEach { w ->
        bucketsLtr[colIndexLtr(w.centerX)].add(w)
      }
      val nonEmptyCols = bucketsLtr.count { it.isNotEmpty() }
      // Reverse to RTL order so index 0 is the rightmost column (natural Arabic table order!)
      val rtlCells =
        bucketsLtr.reversed().map { bucket ->
          formatCellText(bucket)
        }
      candidateGrid.add((nonEmptyCols >= 2) to rtlCells)
    }

    // Keep the widest contiguous table block allowing at most 1 single-col continuation row inside
    val multiColIndices = candidateGrid.indices.filter { candidateGrid[it].first }
    if (multiColIndices.size < 2) return TableDetectionResult.NoTableFound

    val firstIdx = multiColIndices.first()
    val lastIdx = multiColIndices.last()
    val trimmedBlock = candidateGrid.subList(firstIdx, lastIdx + 1)

    // Strict honesty check: reject ordinary prose where columns don't actually align
    val multiColShare = trimmedBlock.count { it.first }.toFloat() / trimmedBlock.size.toFloat()
    val filledCells = trimmedBlock.sumOf { pair -> pair.second.count { it.isNotBlank() } }
    val totalCells = trimmedBlock.size * colCount
    val fillRatio = filledCells.toFloat() / totalCells.coerceAtLeast(1).toFloat()

    if (multiColShare < 0.60f || fillRatio < 0.40f) {
      return TableDetectionResult.NoTableFound
    }

    val finalRows = trimmedBlock.map { it.second }
    // Ensure every row strictly has colCount cells
    val normalizedRows = finalRows.map { r ->
      if (r.size == colCount) r else List(colCount) { i -> r.getOrNull(i).orEmpty() }
    }

    return TableDetectionResult.Found(
      DetectedTable(
        rows = normalizedRows,
        columnCount = colCount,
      )
    )
  }

  private fun formatCellText(words: List<TesseractOcrEngine.OcrWordBox>): String {
    if (words.isEmpty()) return ""
    if (words.size == 1) return words.first().text.trim()
    val hasArabic = words.any { w -> w.text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' } }
    val ordered = if (hasArabic) words.sortedByDescending { it.centerX } else words.sortedBy { it.centerX }
    return ordered.joinToString(" ") { it.text.trim() }.trim()
  }

  /**
   * Exports [table] as a real OOXML .xlsx file where every detected cell is its own cell.
   * Reuses [OfficeExportGenerator.writeTableXlsx] directly.
   */
  fun writeTableXlsx(
    table: DetectedTable,
    sheetName: String,
    outputFile: File,
  ): Boolean {
    if (table.rows.isEmpty() || table.columnCount == 0) return false
    val headers = table.rows.first()
    val bodyRows = if (table.rows.size > 1) table.rows.drop(1) else emptyList()
    val colWidths =
      List(table.columnCount) { colIdx ->
        val maxLen = table.rows.maxOfOrNull { it.getOrNull(colIdx)?.length ?: 0 } ?: 10
        (maxLen + 6).coerceIn(14, 42)
      }
    return OfficeExportGenerator.writeTableXlsx(
      headers = headers,
      rows = bodyRows,
      sheetName = sheetName,
      columnWidths = colWidths,
      outputFile = outputFile,
    )
  }

  /**
   * Exports [table] as a real RTL Cairo-font PDF showing crisp table grid lines.
   * Switches automatically to A4 landscape for wide tables (>= 5 columns).
   */
  fun writeTablePdf(
    context: Context,
    title: String,
    table: DetectedTable,
    outputFile: File,
  ): Boolean {
    if (table.rows.isEmpty() || table.columnCount == 0) return false
    outputFile.parentFile?.mkdirs()

    val isLandscape = table.columnCount >= 5
    val pageW = if (isLandscape) 842 else 595
    val pageH = if (isLandscape) 595 else 842
    val margin = 32f
    val contentW = pageW - margin * 2f

    val typeface =
      try {
        ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
      } catch (_: Exception) {
        Typeface.DEFAULT
      }
    val boldTypeface = Typeface.create(typeface, Typeface.BOLD)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(6, 41, 31)
      textSize = 15f
      this.typeface = boldTypeface
    }
    val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(6, 41, 31)
      textSize = if (table.columnCount >= 6) 8.5f else 10f
      this.typeface = boldTypeface
    }
    val bodyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(24, 28, 32)
      textSize = if (table.columnCount >= 6) 8f else 9.5f
      this.typeface = typeface
    }
    val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(25, 195, 150)
      style = Paint.Style.FILL
    }
    val altRowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(242, 246, 245)
      style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(180, 192, 189)
      strokeWidth = 0.8f
      style = Paint.Style.STROKE
    }

    // Compute proportional column widths from text lengths
    val weights =
      FloatArray(table.columnCount) { col ->
        val avgLen = table.rows.map { (it.getOrNull(col)?.length ?: 0).coerceAtLeast(3) }.average()
        avgLen.toFloat().coerceIn(4f, 28f)
      }
    val totalWeight = weights.sum().coerceAtLeast(1f)
    val colWidths = FloatArray(table.columnCount) { i -> (weights[i] / totalWeight) * contentW }
    val cellPadH = 5f
    val cellPadV = 5f

    fun buildCellLayout(text: String, paint: TextPaint, colWidth: Float): StaticLayout {
      val innerW = (colWidth - cellPadH * 2f).toInt().coerceAtLeast(18)
      return StaticLayout.Builder.obtain(text, 0, text.length, paint, innerW)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setTextDirection(TextDirectionHeuristics.RTL)
        .setIncludePad(false)
        .build()
    }

    fun measureRowHeight(row: List<String>, paint: TextPaint): Float {
      var maxH = 16f
      for (c in 0 until table.columnCount) {
        val lay = buildCellLayout(row.getOrNull(c).orEmpty(), paint, colWidths[c])
        if (lay.height > maxH) maxH = lay.height.toFloat()
      }
      return maxH + cellPadV * 2f
    }

    fun drawRow(canvas: Canvas, yTop: Float, row: List<String>, rowH: Float, isHeader: Boolean, rowIndex: Int) {
      if (isHeader) {
        canvas.drawRect(margin, yTop, margin + contentW, yTop + rowH, headerBgPaint)
      } else if (rowIndex % 2 == 1) {
        canvas.drawRect(margin, yTop, margin + contentW, yTop + rowH, altRowBgPaint)
      }
      // Draw columns RTL: index 0 sits at the RIGHT edge of the page
      var rightEdge = margin + contentW
      val paint = if (isHeader) headerTextPaint else bodyTextPaint
      for (c in 0 until table.columnCount) {
        val cw = colWidths[c]
        val leftEdge = rightEdge - cw
        canvas.drawRect(leftEdge, yTop, rightEdge, yTop + rowH, borderPaint)
        val txt = row.getOrNull(c).orEmpty()
        if (txt.isNotEmpty()) {
          val lay = buildCellLayout(txt, paint, cw)
          val tx = leftEdge + cellPadH
          val ty = yTop + (rowH - lay.height) * 0.5f
          canvas.save()
          canvas.translate(tx, ty)
          lay.draw(canvas)
          canvas.restore()
        }
        rightEdge = leftEdge
      }
    }

    val pdf = PdfDocument()
    var pageNum = 1
    var currentPage: PdfDocument.Page? = null
    var canvas: Canvas? = null
    var cursorY = margin

    val headerRow = table.rows.first()
    val headerRowH = measureRowHeight(headerRow, headerTextPaint)

    fun startNewPage(includeTitle: Boolean) {
      currentPage?.let { pdf.finishPage(it) }
      val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create()
      val pg = pdf.startPage(info)
      currentPage = pg
      val c = pg.canvas
      canvas = c
      c.drawColor(Color.WHITE)
      cursorY = margin
      if (includeTitle && title.isNotBlank()) {
        val titleLay =
          StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, contentW.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        c.save()
        c.translate(margin, cursorY)
        titleLay.draw(c)
        c.restore()
        cursorY += titleLay.height + 12f
      }
      drawRow(c, cursorY, headerRow, headerRowH, isHeader = true, rowIndex = 0)
      cursorY += headerRowH
    }

    val tmpFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
    return try {
      startNewPage(includeTitle = true)
      val bodyRows = if (table.rows.size > 1) table.rows.drop(1) else emptyList()
      bodyRows.forEachIndexed { idx, row ->
        val rh = measureRowHeight(row, bodyTextPaint)
        if (cursorY + rh > pageH - margin) {
          startNewPage(includeTitle = false)
        }
        canvas?.let { c ->
          drawRow(c, cursorY, row, rh, isHeader = false, rowIndex = idx)
        }
        cursorY += rh
      }
      currentPage?.let { pdf.finishPage(it) }
      currentPage = null

      FileOutputStream(tmpFile).use { fos ->
        pdf.writeTo(fos)
        fos.flush()
      }
      pdf.close()

      if (!tmpFile.exists() || tmpFile.length() == 0L) {
        tmpFile.delete()
        return false
      }
      if (outputFile.exists()) outputFile.delete()
      if (!tmpFile.renameTo(outputFile)) {
        tmpFile.copyTo(outputFile, overwrite = true)
        tmpFile.delete()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      try {
        pdf.close()
      } catch (_: Exception) {}
      tmpFile.delete()
      outputFile.delete()
      false
    }
  }
}
