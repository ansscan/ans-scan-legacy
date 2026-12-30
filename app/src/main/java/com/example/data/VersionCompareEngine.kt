package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.CompareSource
import com.example.util.ArabicUtils
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class VersionCompareComputation(
  val bitmapA: Bitmap,
  val bitmapB: Bitmap,
  val diffOverlay: Bitmap,
  val diffPercent: Double,
  val isExactIdentical: Boolean,
  val sameOriginalDimensions: Boolean,
  val labelA: String,
  val labelB: String,
) {
  fun recycleAll() {
    if (!bitmapA.isRecycled) bitmapA.recycle()
    if (!bitmapB.isRecycled) bitmapB.recycle()
    if (!diffOverlay.isRecycled) diffOverlay.recycle()
  }
}

object VersionCompareEngine {

  private const val MAX_COMPARE_DIM = 960
  private const val PIXEL_CHANNEL_DIFF_THRESHOLD = 28

  fun computeComparison(
    context: Context,
    sourceA: CompareSource,
    sourceB: CompareSource,
    pageFileProvider: (docId: String, fileName: String) -> File,
  ): VersionCompareComputation? {
    val rawA = decodeSourceBitmap(context, sourceA, pageFileProvider, MAX_COMPARE_DIM) ?: return null
    val rawB = decodeSourceBitmap(context, sourceB, pageFileProvider, MAX_COMPARE_DIM)
    if (rawB == null) {
      if (!rawA.isRecycled) rawA.recycle()
      return null
    }

    val dimsA = readOriginalDimensions(context, sourceA, pageFileProvider)
    val dimsB = readOriginalDimensions(context, sourceB, pageFileProvider)
    val sameOrigDims =
      dimsA != null && dimsB != null && dimsA.first == dimsB.first && dimsA.second == dimsB.second

    val targetW = rawA.width.coerceAtLeast(1)
    val targetH = rawA.height.coerceAtLeast(1)

    val normA =
      if (rawA.config == Bitmap.Config.ARGB_8888 && rawA.width == targetW && rawA.height == targetH) {
        rawA
      } else {
        rawA.copy(Bitmap.Config.ARGB_8888, false).also { if (!rawA.isRecycled) rawA.recycle() }
      }

    // Fit B into A's canvas size cleanly on a white background so dimensions match pixel-for-pixel
    val normB =
      if (rawB.width == targetW && rawB.height == targetH && rawB.config == Bitmap.Config.ARGB_8888) {
        rawB
      } else {
        val fitted = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(fitted)
        c.drawColor(Color.WHITE)
        val scale = min(targetW.toFloat() / rawB.width.coerceAtLeast(1), targetH.toFloat() / rawB.height.coerceAtLeast(1))
        val drawW = (rawB.width * scale)
        val drawH = (rawB.height * scale)
        val dx = (targetW - drawW) / 2f
        val dy = (targetH - drawH) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(rawB, null, RectF(dx, dy, dx + drawW, dy + drawH), paint)
        if (!rawB.isRecycled) rawB.recycle()
        fitted
      }

    val totalPixels = targetW * targetH
    val pixelsA = IntArray(totalPixels)
    val pixelsB = IntArray(totalPixels)
    val overlayPixels = IntArray(totalPixels)
    normA.getPixels(pixelsA, 0, targetW, 0, 0, targetW, targetH)
    normB.getPixels(pixelsB, 0, targetW, 0, 0, targetW, targetH)

    var diffCount = 0
    var exactDiffCount = 0
    val highlightColor = Color.argb(150, 239, 68, 68) // crisp translucent red

    for (i in 0 until totalPixels) {
      val pA = pixelsA[i]
      val pB = pixelsB[i]
      if (pA != pB) {
        exactDiffCount++
        val dr = abs(Color.red(pA) - Color.red(pB))
        val dg = abs(Color.green(pA) - Color.green(pB))
        val db = abs(Color.blue(pA) - Color.blue(pB))
        val maxDelta = max(dr, max(dg, db))
        if (maxDelta >= PIXEL_CHANNEL_DIFF_THRESHOLD) {
          diffCount++
          overlayPixels[i] = highlightColor
        } else {
          overlayPixels[i] = 0
        }
      } else {
        overlayPixels[i] = 0
      }
    }

    val diffOverlay = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    diffOverlay.setPixels(overlayPixels, 0, targetW, 0, 0, targetW, targetH)

    val diffPercent = if (totalPixels > 0) (diffCount.toDouble() * 100.0 / totalPixels.toDouble()) else 0.0
    val isExactIdentical = sameOrigDims && (exactDiffCount == 0 || diffCount == 0)

    return VersionCompareComputation(
      bitmapA = normA,
      bitmapB = normB,
      diffOverlay = diffOverlay,
      diffPercent = diffPercent,
      isExactIdentical = isExactIdentical,
      sameOriginalDimensions = sameOrigDims,
      labelA = sourceLabel(context, sourceA),
      labelB = sourceLabel(context, sourceB),
    )
  }

  private fun sourceLabel(context: Context, source: CompareSource): String =
    when (source) {
      is CompareSource.LibraryPage ->
        "${source.docName} (${context.getString(R.string.compare_page_suffix, source.pageIndex + 1)})"
      is CompareSource.GalleryImage -> source.displayName
    }

  private fun readOriginalDimensions(
    context: Context,
    source: CompareSource,
    pageFileProvider: (String, String) -> File,
  ): Pair<Int, Int>? =
    try {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      when (source) {
        is CompareSource.LibraryPage -> {
          val file = pageFileProvider(source.docId, source.fileName)
          if (!file.exists()) return null
          BitmapFactory.decodeFile(file.absolutePath, opts)
          val rotated = ((source.rotationDegrees % 180) + 180) % 180 == 90
          if (rotated) opts.outHeight to opts.outWidth else opts.outWidth to opts.outHeight
        }
        is CompareSource.GalleryImage -> {
          val uri = Uri.parse(source.uriString)
          context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
          }
          if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
        }
      }
    } catch (_: Exception) {
      null
    }

  private fun decodeSourceBitmap(
    context: Context,
    source: CompareSource,
    pageFileProvider: (String, String) -> File,
    maxDim: Int,
  ): Bitmap? =
    when (source) {
      is CompareSource.LibraryPage -> {
        val file = pageFileProvider(source.docId, source.fileName)
        ImageProcessor.loadProcessedBitmap(
          file = file,
          rotationDegrees = source.rotationDegrees,
          filter = source.effectiveFilter,
          maxDimension = maxDim,
          useCache = false,
        )
      }
      is CompareSource.GalleryImage -> {
        decodeSampledUri(context, Uri.parse(source.uriString), maxDim)
      }
    }

  private fun decodeSampledUri(context: Context, uri: Uri, maxDim: Int): Bitmap? =
    try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

      var sample = 1
      val largest = max(bounds.outWidth, bounds.outHeight)
      while (largest / sample > maxDim * 2) {
        sample *= 2
      }
      val opts =
        BitmapFactory.Options().apply {
          inSampleSize = sample
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      val decoded =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null

      val scale = min(1f, maxDim.toFloat() / max(decoded.width, decoded.height).coerceAtLeast(1))
      if (scale < 0.99f) {
        val matrix = Matrix().apply { postScale(scale, scale) }
        val scaled = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (scaled !== decoded && !decoded.isRecycled) decoded.recycle()
        scaled
      } else {
        decoded
      }
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Exception) {
      null
    }

  /**
   * Renders a clean single comparison JPEG showing Version A, Version B (with optional red diff
   * overlay), title header, labels, and the real diff percentage line.
   */
  fun renderComparisonImageToFile(
    context: Context,
    comp: VersionCompareComputation,
    showDiffHighlight: Boolean,
    outputFile: File,
  ): Boolean {
    val outW = 1480
    val pad = 36
    val gap = 24
    val headerH = 150
    val labelH = 44
    val panelW = (outW - pad * 2 - gap) / 2
    val aspect = comp.bitmapA.height.toFloat() / comp.bitmapA.width.coerceAtLeast(1).toFloat()
    val panelH = (panelW * aspect).roundToInt().coerceIn(420, 1150)
    val outH = headerH + labelH + panelH + pad

    var canvasBmp: Bitmap? = null
    return try {
      canvasBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(canvasBmp)
      canvas.drawColor(Color.WHITE)

      val typeface = loadCairo(context)
      val titlePaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF111827.toInt()
          textSize = 36f
          this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }
      val subPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF374151.toInt()
          textSize = 24f
          this.typeface = typeface
        }
      val diffPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = if (comp.isExactIdentical) 0xFF047857.toInt() else 0xFFB91C1C.toInt()
          textSize = 26f
          this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }

      val innerW = outW - pad * 2
      drawRtl(canvas, context.getString(R.string.compare_pdf_title), pad.toFloat(), 26f, innerW, titlePaint, Layout.Alignment.ALIGN_CENTER)

      val statusLine =
        if (comp.isExactIdentical) {
          context.getString(R.string.compare_identical_exact)
        } else {
          context.getString(
            R.string.compare_diff_percent_line,
            ArabicUtils.toArabicIndicDigits(String.format(java.util.Locale.US, "%.2f", comp.diffPercent)),
          )
        }
      drawRtl(canvas, statusLine, pad.toFloat(), 78f, innerW, diffPaint, Layout.Alignment.ALIGN_CENTER)

      val dateLine = ArabicUtils.formatArabicDateTime(System.currentTimeMillis())
      drawRtl(canvas, dateLine, pad.toFloat(), 114f, innerW, subPaint, Layout.Alignment.ALIGN_CENTER)

      val borderPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFFD1D5DB.toInt()
          style = Paint.Style.STROKE
          strokeWidth = 2f
        }
      val labelPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF1F2937.toInt()
          textSize = 21f
          this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }

      // RTL order: Version A on the right, Version B on the left
      val rightX = pad + panelW + gap
      val leftX = pad
      val topY = headerH + labelH

      drawRtl(canvas, "${context.getString(R.string.compare_version_a_label)}: ${comp.labelA}", rightX.toFloat(), headerH.toFloat(), panelW, labelPaint, Layout.Alignment.ALIGN_CENTER)
      drawRtl(canvas, "${context.getString(R.string.compare_version_b_label)}: ${comp.labelB}", leftX.toFloat(), headerH.toFloat(), panelW, labelPaint, Layout.Alignment.ALIGN_CENTER)

      val rectA = Rect(rightX, topY, rightX + panelW, topY + panelH)
      val rectB = Rect(leftX, topY, leftX + panelW, topY + panelH)
      val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

      canvas.drawBitmap(comp.bitmapA, null, rectA, bmpPaint)
      canvas.drawRect(rectA, borderPaint)

      canvas.drawBitmap(comp.bitmapB, null, rectB, bmpPaint)
      if (showDiffHighlight && !comp.isExactIdentical) {
        canvas.drawBitmap(comp.diffOverlay, null, rectB, bmpPaint)
      }
      canvas.drawRect(rectB, borderPaint)

      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        if (!canvasBmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)) {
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
      if (canvasBmp != null && !canvasBmp.isRecycled) canvasBmp.recycle()
    }
  }

  /**
   * Exports the comparison as a single landscape A4 PDF page using the framework PdfDocument.
   */
  fun renderComparisonPdfToFile(
    context: Context,
    comp: VersionCompareComputation,
    showDiffHighlight: Boolean,
    outputFile: File,
  ): Boolean {
    val tmpImg = File(outputFile.parentFile, "tmp_cmp_${System.currentTimeMillis()}.jpg")
    return try {
      if (!renderComparisonImageToFile(context, comp, showDiffHighlight, tmpImg)) return false
      val img = BitmapFactory.decodeFile(tmpImg.absolutePath) ?: return false
      val pdf = PdfDocument()
      try {
        val pageW = 842
        val pageH = 595
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        val margin = 22f
        val availW = pageW - margin * 2
        val availH = pageH - margin * 2
        val scale = min(availW / img.width.toFloat(), availH / img.height.toFloat())
        val drawW = img.width * scale
        val drawH = img.height * scale
        val left = (pageW - drawW) / 2f
        val top = (pageH - drawH) / 2f
        canvas.drawBitmap(img, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
        pdf.finishPage(page)

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos ->
          pdf.writeTo(fos)
          fos.flush()
        }
        outputFile.exists() && outputFile.length() > 0L
      } finally {
        pdf.close()
        if (!img.isRecycled) img.recycle()
      }
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      tmpImg.delete()
    }
  }

  private fun loadCairo(context: Context): Typeface =
    try {
      ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
    } catch (_: Exception) {
      Typeface.DEFAULT
    }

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
