package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.CropQuad
import com.example.model.EraseStroke
import com.example.model.PageNoteAnnotation
import com.example.model.RestoreEnhanceParams
import com.example.model.ScanFilter
import com.example.model.StampCorner
import com.example.model.StampSize
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Handles ColorMatrix document filters, bitmap rotation, cached thumbnails,
 * ID card vertical A4 composition, single/split A4 PDF export, JPEG export,
 * and zero-permission MediaStore Downloads saving (Android 10+).
 */
object ImageProcessor {
  // Standard A4 dimensions at 72 points per inch
  private const val A4_WIDTH_PT = 595
  private const val A4_HEIGHT_PT = 842
  private const val A4_MARGIN_PT = 24f

  // High-res A4 bitmap canvas for composed ID card pages (~150 DPI)
  private const val ID_PAGE_WIDTH_PX = 1240
  private const val ID_PAGE_HEIGHT_PX = 1754

  private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
  private val cacheSizeKb = (maxMemoryKb / 8).coerceIn(4 * 1024, 24 * 1024)

  private val bitmapCache =
    object : LruCache<String, Bitmap>(cacheSizeKb) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

  fun colorMatrixFor(filter: ScanFilter): ColorMatrix? =
    when (filter) {
      ScanFilter.ORIGINAL -> null
      ScanFilter.AUTO -> {
        val contrast = 1.22f
        val brightness = -10f
        val satMatrix = ColorMatrix().apply { setSaturation(1.08f) }
        val contrastMatrix =
          ColorMatrix(
            floatArrayOf(
              contrast, 0f, 0f, 0f, brightness,
              0f, contrast, 0f, 0f, brightness,
              0f, 0f, contrast, 0f, brightness,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        satMatrix.apply { postConcat(contrastMatrix) }
      }
      ScanFilter.BRIGHTEN -> {
        // Gentle paper lift without crushing dark ink strokes
        val contrast = 1.07f
        val lift = 28f
        ColorMatrix(
          floatArrayOf(
            contrast, 0f, 0f, 0f, lift,
            0f, contrast, 0f, 0f, lift,
            0f, 0f, contrast, 0f, lift,
            0f, 0f, 0f, 1f, 0f,
          )
        )
      }
      ScanFilter.ENHANCE -> {
        // Modest contrast and saturation boost for dull handheld phone photos
        val contrast = 1.28f
        val offset = -8f
        val satMatrix = ColorMatrix().apply { setSaturation(1.24f) }
        val contrastMatrix =
          ColorMatrix(
            floatArrayOf(
              contrast, 0f, 0f, 0f, offset,
              0f, contrast, 0f, 0f, offset,
              0f, 0f, contrast, 0f, offset,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        satMatrix.apply { postConcat(contrastMatrix) }
      }
      ScanFilter.COLOR_SCAN -> {
        // Color document scan look: whitens shadowed paper (200+ -> 255) while deepening ink
        // and keeping stamps/headers vibrant without turning into pure black & white.
        val contrast = 1.65f
        val offset = -60f
        val satMatrix = ColorMatrix().apply { setSaturation(1.32f) }
        val scanMatrix =
          ColorMatrix(
            floatArrayOf(
              contrast, 0f, 0f, 0f, offset,
              0f, contrast, 0f, 0f, offset,
              0f, 0f, contrast, 0f, offset,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        satMatrix.apply { postConcat(scanMatrix) }
      }
      ScanFilter.GRAYSCALE -> {
        val satMatrix = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.12f
        val brightness = -6f
        val contrastMatrix =
          ColorMatrix(
            floatArrayOf(
              contrast, 0f, 0f, 0f, brightness,
              0f, contrast, 0f, 0f, brightness,
              0f, 0f, contrast, 0f, brightness,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        satMatrix.apply { postConcat(contrastMatrix) }
      }
      ScanFilter.BLACK_AND_WHITE -> {
        val satMatrix = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 3.2f
        val thresholdShift = -290f
        val bwMatrix =
          ColorMatrix(
            floatArrayOf(
              contrast, 0f, 0f, 0f, thresholdShift,
              0f, contrast, 0f, 0f, thresholdShift,
              0f, 0f, contrast, 0f, thresholdShift,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        satMatrix.apply { postConcat(bwMatrix) }
      }
      ScanFilter.WHITEBOARD -> null // Handled by real pixel-level pipeline in transformBitmap
    }

  fun loadProcessedBitmap(
    file: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    maxDimension: Int,
    useCache: Boolean = true,
    context: Context? = null,
    noteAnnotation: PageNoteAnnotation? = null,
  ): Bitmap? {
    if (!file.exists() || !file.isFile) return null
    val normalizedRotation = normalizeRotation(rotationDegrees)
    val noteKey = noteAnnotation?.takeIf { it.text.isNotBlank() }?.cacheKey() ?: "none"
    val cacheKey = "${file.absolutePath}|${file.lastModified()}|$normalizedRotation|${filter.name}|$maxDimension|$noteKey"
    if (useCache) {
      bitmapCache.get(cacheKey)?.let { cached ->
        if (!cached.isRecycled) return cached
      }
    }

    val decoded = decodeSampledBitmap(file, maxDimension) ?: return null
    var processed = transformBitmap(decoded, normalizedRotation, filter)
    if (processed !== decoded) {
      decoded.recycle()
    }
    if (noteAnnotation != null && noteAnnotation.text.isNotBlank()) {
      val mutable =
        if (processed.isMutable) processed
        else {
          val copy = processed.copy(Bitmap.Config.ARGB_8888, true)
          if (copy != null && copy !== processed) processed.recycle()
          copy ?: processed
        }
      PageNoteRenderer.drawNoteOnBitmap(context, mutable, noteAnnotation)
      processed = mutable
    }
    if (useCache) {
      bitmapCache.put(cacheKey, processed)
    }
    return processed
  }

  /**
   * Real 4-point projective perspective warp using Matrix.setPolyToPoly(..., 4)
   * with bilinear pixel filtering (Paint.FILTER_BITMAP_FLAG).
   * Returns null if the quadrilateral is degenerate or non-convex.
   */
  fun warpPerspective(
    source: Bitmap,
    quad: CropQuad,
    maxOutputDim: Int = 2200,
  ): Bitmap? {
    val sw = source.width.toFloat()
    val sh = source.height.toFloat()
    if (sw < 8f || sh < 8f) return null

    val tlX = quad.topLeft.x * sw
    val tlY = quad.topLeft.y * sh
    val trX = quad.topRight.x * sw
    val trY = quad.topRight.y * sh
    val brX = quad.bottomRight.x * sw
    val brY = quad.bottomRight.y * sh
    val blX = quad.bottomLeft.x * sw
    val blY = quad.bottomLeft.y * sh

    if (!isConvexQuad(tlX, tlY, trX, trY, brX, brY, blX, blY)) {
      return null
    }

    val topW = hypot((trX - tlX).toDouble(), (trY - tlY).toDouble()).toFloat()
    val bottomW = hypot((brX - blX).toDouble(), (brY - blY).toDouble()).toFloat()
    val leftH = hypot((blX - tlX).toDouble(), (blY - tlY).toDouble()).toFloat()
    val rightH = hypot((brX - trX).toDouble(), (brY - trY).toDouble()).toFloat()

    var dstW = max(topW, bottomW)
    var dstH = max(leftH, rightH)
    if (dstW < 32f || dstH < 32f) return null

    val maxSide = max(dstW, dstH)
    if (maxSide > maxOutputDim) {
      val scale = maxOutputDim.toFloat() / maxSide
      dstW *= scale
      dstH *= scale
    }

    val outW = dstW.roundToInt().coerceAtLeast(32)
    val outH = dstH.roundToInt().coerceAtLeast(32)

    val srcPts = floatArrayOf(tlX, tlY, trX, trY, brX, brY, blX, blY)
    val dstPts = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())

    val matrix = Matrix()
    if (!matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)) {
      return null
    }

    return try {
      val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(output)
      canvas.drawColor(Color.WHITE)
      val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
      canvas.drawBitmap(source, matrix, paint)
      output
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Loads the source file at the given rotation, applies the real 4-point perspective warp,
   * and writes the cropped JPEG result without altering the original file.
   */
  fun savePerspectiveCrop(
    sourceFile: File,
    rotationDegrees: Int,
    quad: CropQuad,
    outputFile: File,
    quality: Int = 94,
  ): Boolean {
    val rotated =
      loadProcessedBitmap(
        file = sourceFile,
        rotationDegrees = rotationDegrees,
        filter = ScanFilter.ORIGINAL,
        maxDimension = 2600,
        useCache = false,
      ) ?: return false

    var warped: Bitmap? = null
    return try {
      warped = warpPerspective(rotated, quad, maxOutputDim = 2400) ?: return false
      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        warped.compress(Bitmap.CompressFormat.JPEG, quality, fos)
        fos.flush()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      rotated.recycle()
      warped?.recycle()
    }
  }

  /**
   * Composites a transparent signature PNG onto a page bitmap rendered at its current rotation
   * and effective filter. Position and width fraction are normalized to the rendered page bitmap
   * so placement on screen matches the baked output accurately.
   */
  fun compositeSignatureOntoPage(
    sourcePageFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    signaturePngFile: File,
    centerXFraction: Float,
    centerYFraction: Float,
    widthFraction: Float,
    signatureRotationDegrees: Float,
    outputFile: File,
    quality: Int = 94,
  ): Boolean {
    if (!sourcePageFile.exists() || !signaturePngFile.exists()) return false
    val pageBitmap =
      loadProcessedBitmap(
        file = sourcePageFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = 2400,
        useCache = false,
      ) ?: return false

    val sigBitmap =
      try {
        BitmapFactory.decodeFile(signaturePngFile.absolutePath)
      } catch (_: Exception) {
        null
      } ?: run {
        pageBitmap.recycle()
        return false
      }

    var outputBitmap: Bitmap? = null
    return try {
      outputBitmap = pageBitmap.copy(Bitmap.Config.ARGB_8888, true)
      val canvas = Canvas(outputBitmap)

      val pageW = outputBitmap.width.toFloat()
      val pageH = outputBitmap.height.toFloat()
      val targetWidth = (pageW * widthFraction).coerceAtLeast(16f)
      val scale = targetWidth / sigBitmap.width.toFloat()

      val cx = centerXFraction * pageW
      val cy = centerYFraction * pageH

      val matrix = Matrix().apply {
        postTranslate(-sigBitmap.width / 2f, -sigBitmap.height / 2f)
        postScale(scale, scale)
        postRotate(signatureRotationDegrees)
        postTranslate(cx, cy)
      }

      val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
      canvas.drawBitmap(sigBitmap, matrix, paint)

      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        outputBitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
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
      pageBitmap.recycle()
      sigBitmap.recycle()
      outputBitmap?.recycle()
    }
  }

  /**
   * Composites an Arabic RTL date/time chip (with optional short note) onto the rendered page
   * at the chosen corner and size, using the bundled Cairo font.
   */
  fun compositeDateStampOntoPage(
    context: Context,
    sourcePageFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    stampText: String,
    corner: StampCorner,
    size: StampSize,
    outputFile: File,
    quality: Int = 94,
  ): Boolean {
    if (!sourcePageFile.exists() || stampText.isBlank()) return false
    val pageBitmap =
      loadProcessedBitmap(
        file = sourcePageFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = 2400,
        useCache = false,
      ) ?: return false

    var outputBitmap: Bitmap? = null
    return try {
      outputBitmap = pageBitmap.copy(Bitmap.Config.ARGB_8888, true)
      val canvas = Canvas(outputBitmap)
      val pageW = outputBitmap.width.toFloat()
      val pageH = outputBitmap.height.toFloat()

      val textSizePx = (pageW * size.textSizeFractionOfWidth).coerceIn(18f, 96f)
      val typeface =
        try {
          ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
          Typeface.DEFAULT_BOLD
        }

      val textPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#ECEDEE")
          this.textSize = textSizePx
          this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }

      val padX = textSizePx * 0.7f
      val padY = textSizePx * 0.42f
      val margin = (pageW * 0.032f).coerceIn(18f, 90f)
      val maxTextWidth = (pageW * 0.72f - padX * 2f).toInt().coerceAtLeast(100)

      val layout =
        StaticLayout.Builder.obtain(stampText, 0, stampText.length, textPaint, maxTextWidth)
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .setTextDirection(TextDirectionHeuristics.RTL)
          .setIncludePad(false)
          .build()

      var maxLineWidth = 0f
      for (i in 0 until layout.lineCount) {
        maxLineWidth = max(maxLineWidth, layout.getLineWidth(i))
      }

      val chipW = (maxLineWidth + padX * 2f).coerceAtMost(pageW - margin * 2f)
      val chipH = layout.height.toFloat() + padY * 2f

      val left =
        when (corner) {
          StampCorner.TOP_LEFT, StampCorner.BOTTOM_LEFT -> margin
          StampCorner.TOP_RIGHT, StampCorner.BOTTOM_RIGHT -> (pageW - margin - chipW).coerceAtLeast(margin)
        }
      val top =
        when (corner) {
          StampCorner.TOP_LEFT, StampCorner.TOP_RIGHT -> margin
          StampCorner.BOTTOM_LEFT, StampCorner.BOTTOM_RIGHT -> (pageH - margin - chipH).coerceAtLeast(margin)
        }

      val chipRect = RectF(left, top, left + chipW, top + chipH)
      val radius = textSizePx * 0.5f

      val bgPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(214, 18, 19, 21) // #121315 semi-opaque pill
          style = Paint.Style.FILL
        }
      val borderPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(220, 25, 195, 150) // #19C396 emerald accent border
          style = Paint.Style.STROKE
          strokeWidth = (textSizePx * 0.085f).coerceAtLeast(2f)
        }

      canvas.drawRoundRect(chipRect, radius, radius, bgPaint)
      canvas.drawRoundRect(chipRect, radius, radius, borderPaint)

      canvas.save()
      val textStartX =
        when (corner) {
          StampCorner.TOP_LEFT, StampCorner.BOTTOM_LEFT -> left + padX
          StampCorner.TOP_RIGHT, StampCorner.BOTTOM_RIGHT -> left + chipW - padX - layout.width
        }
      canvas.translate(textStartX, top + padY)
      layout.draw(canvas)
      canvas.restore()

      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        outputBitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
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
      pageBitmap.recycle()
      outputBitmap?.recycle()
    }
  }

  private fun isConvexQuad(
    x0: Float, y0: Float,
    x1: Float, y1: Float,
    x2: Float, y2: Float,
    x3: Float, y3: Float,
  ): Boolean {
    val xs = floatArrayOf(x0, x1, x2, x3)
    val ys = floatArrayOf(y0, y1, y2, y3)
    var hasPos = false
    var hasNeg = false
    for (i in 0 until 4) {
      val ax = xs[(i + 1) % 4] - xs[i]
      val ay = ys[(i + 1) % 4] - ys[i]
      val bx = xs[(i + 2) % 4] - xs[(i + 1) % 4]
      val by = ys[(i + 2) % 4] - ys[(i + 1) % 4]
      val cross = ax * by - ay * bx
      if (cross > 1e-2f) hasPos = true
      if (cross < -1e-2f) hasNeg = true
      if (hasPos && hasNeg) return false
    }
    return hasPos || hasNeg
  }

  /**
   * Composes front and back ID card images onto a single white A4-proportioned JPEG page,
   * stacked vertically with a clean gap and scaled to fit without cropping or watermarks.
   */
  fun composeIdCardPage(
    context: Context,
    frontUri: Uri,
    backUri: Uri,
    outputFile: File,
    quality: Int = 92,
  ): Boolean {
    val frontBitmap = decodeSampledBitmapFromUri(context, frontUri, 1100) ?: return false
    val backBitmap =
      decodeSampledBitmapFromUri(context, backUri, 1100)
        ?: run {
          frontBitmap.recycle()
          return false
        }

    var canvasBitmap: Bitmap? = null
    return try {
      outputFile.parentFile?.mkdirs()
      canvasBitmap =
        Bitmap.createBitmap(ID_PAGE_WIDTH_PX, ID_PAGE_HEIGHT_PX, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(canvasBitmap)
      canvas.drawColor(Color.WHITE)

      val horizontalMargin = 84f
      val verticalMargin = 110f
      val gap = 64f
      val slotWidth = ID_PAGE_WIDTH_PX - (horizontalMargin * 2f)
      val slotHeight = (ID_PAGE_HEIGHT_PX - (verticalMargin * 2f) - gap) / 2f

      val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

      drawFitCentered(canvas, frontBitmap, RectF(horizontalMargin, verticalMargin, horizontalMargin + slotWidth, verticalMargin + slotHeight), paint)
      val secondTop = verticalMargin + slotHeight + gap
      drawFitCentered(canvas, backBitmap, RectF(horizontalMargin, secondTop, horizontalMargin + slotWidth, secondTop + slotHeight), paint)

      FileOutputStream(outputFile).use { fos ->
        canvasBitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
        fos.flush()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      frontBitmap.recycle()
      backBitmap.recycle()
      canvasBitmap?.recycle()
    }
  }

  private fun drawFitCentered(canvas: Canvas, bmp: Bitmap, bounds: RectF, paint: Paint) {
    val scale = min(bounds.width() / bmp.width.toFloat(), bounds.height() / bmp.height.toFloat())
    val w = bmp.width * scale
    val h = bmp.height * scale
    val left = bounds.left + (bounds.width() - w) / 2f
    val top = bounds.top + (bounds.height() - h) / 2f
    canvas.drawBitmap(bmp, null, RectF(left, top, left + w, top + h), paint)
  }

  fun evictFile(file: File) {
    val prefix = "${file.absolutePath}|"
    val keysToRemove = bitmapCache.snapshot().keys.filter { it.startsWith(prefix) }
    for (key in keysToRemove) {
      bitmapCache.remove(key)
    }
  }

  fun exportPdf(
    pageSpecs: List<ExportPageSpec>,
    outputFile: File,
    context: Context? = null,
    overlaySettings: ExportOverlaySettings? = null,
    skipOverlayIndices: Set<Int> = emptySet(),
    totalPagesOverride: Int? = null,
    startPageNumber: Int = 1,
    maxDimension: Int = 2048,
    orientation: com.example.model.PageOrientation = com.example.model.PageOrientation.PORTRAIT,
  ): Boolean {
    if (pageSpecs.isEmpty()) return false
    outputFile.parentFile?.mkdirs()

    val effectiveTotalPages = (totalPagesOverride ?: pageSpecs.size).coerceAtLeast(1)
    val pdfDocument = PdfDocument()
    return try {
      pageSpecs.forEachIndexed { index, spec ->
        val pageBitmap =
          loadProcessedBitmap(
            file = spec.file,
            rotationDegrees = spec.rotationDegrees,
            filter = spec.filter,
            maxDimension = maxDimension,
            useCache = false,
            context = context,
            noteAnnotation = spec.noteAnnotation,
          ) ?: return@forEachIndexed

        try {
          val pageNumber = startPageNumber + index
          val applyOverlay =
            context != null &&
              overlaySettings?.hasAnyOverlay == true &&
              index !in skipOverlayIndices

          val isLandscape =
            when (orientation) {
              com.example.model.PageOrientation.LANDSCAPE -> true
              com.example.model.PageOrientation.PORTRAIT -> false
              com.example.model.PageOrientation.AUTO -> pageBitmap.width > pageBitmap.height
            }
          val pageW = if (isLandscape) A4_HEIGHT_PT else A4_WIDTH_PT
          val pageH = if (isLandscape) A4_WIDTH_PT else A4_HEIGHT_PT

          val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
          val page = pdfDocument.startPage(pageInfo)
          val canvas = page.canvas
          canvas.drawColor(Color.WHITE)

          val topBand =
            if (applyOverlay) {
              ExportOverlayEngine.measureTopBandHeight(
                context = context,
                pageWidth = pageW.toFloat(),
                pageNumber = pageNumber,
                settings = overlaySettings,
              )
            } else 0f
          val bottomBand =
            if (applyOverlay) {
              ExportOverlayEngine.measureBottomBandHeight(
                context = context,
                pageWidth = pageW.toFloat(),
                pageNumber = pageNumber,
                totalPages = effectiveTotalPages,
                settings = overlaySettings,
              )
            } else 0f

          val topInset = maxOf(A4_MARGIN_PT, topBand)
          val bottomInset = maxOf(A4_MARGIN_PT, bottomBand)
          val contentWidth = (pageW - (A4_MARGIN_PT * 2f)).coerceAtLeast(20f)
          val contentHeight = (pageH - topInset - bottomInset).coerceAtLeast(20f)
          val scale =
            min(
              contentWidth / pageBitmap.width.toFloat(),
              contentHeight / pageBitmap.height.toFloat(),
            )
          val drawWidth = pageBitmap.width * scale
          val drawHeight = pageBitmap.height * scale
          val left = (pageW - drawWidth) / 2f
          val top = topInset + (contentHeight - drawHeight) / 2f
          val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

          canvas.drawBitmap(pageBitmap, null, RectF(left, top, left + drawWidth, top + drawHeight), paint)

          if (applyOverlay) {
            ExportOverlayEngine.drawOverlaysOnCanvas(
              context = context,
              canvas = canvas,
              pageWidth = pageW.toFloat(),
              pageHeight = pageH.toFloat(),
              pageNumber = pageNumber,
              totalPages = effectiveTotalPages,
              settings = overlaySettings,
            )
          }

          pdfDocument.finishPage(page)
        } finally {
          pageBitmap.recycle()
        }
      }

      if (pdfDocument.pages.isEmpty()) {
        false
      } else {
        FileOutputStream(outputFile).use { fos ->
          pdfDocument.writeTo(fos)
          fos.flush()
        }
        true
      }
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      pdfDocument.close()
    }
  }

  /**
   * Exports each page as its own single-page A4 PDF file without watermarks.
   */
  fun exportSeparatePdfs(
    pageSpecs: List<ExportPageSpec>,
    outputDir: File,
    baseFileName: String,
    context: Context? = null,
    overlaySettings: ExportOverlaySettings? = null,
    skipOverlayIndices: Set<Int> = emptySet(),
    maxDimension: Int = 2048,
    orientation: com.example.model.PageOrientation = com.example.model.PageOrientation.PORTRAIT,
  ): List<File> {
    if (pageSpecs.isEmpty()) return emptyList()
    if (outputDir.exists()) outputDir.deleteRecursively()
    outputDir.mkdirs()

    val created = mutableListOf<File>()
    pageSpecs.forEachIndexed { index, spec ->
      val pageNum = (index + 1).toString().padStart(2, '0')
      val outFile = File(outputDir, "${baseFileName}_page_$pageNum.pdf")
      val singleSkip = if (index in skipOverlayIndices) setOf(0) else emptySet()
      val ok =
        exportPdf(
          pageSpecs = listOf(spec),
          outputFile = outFile,
          context = context,
          overlaySettings = overlaySettings,
          skipOverlayIndices = singleSkip,
          totalPagesOverride = pageSpecs.size,
          startPageNumber = index + 1,
          maxDimension = maxDimension,
          orientation = orientation,
        )
      if (ok && outFile.exists()) {
        created.add(outFile)
      }
    }
    return created
  }

  fun exportJpegs(
    pageSpecs: List<ExportPageSpec>,
    outputDir: File,
    baseFileName: String,
    quality: Int = 92,
    maxDimension: Int = 2400,
  ): List<File> {
    if (pageSpecs.isEmpty()) return emptyList()
    if (outputDir.exists()) {
      outputDir.deleteRecursively()
    }
    outputDir.mkdirs()

    val exported = mutableListOf<File>()
    pageSpecs.forEachIndexed { index, spec ->
      val bitmap =
        loadProcessedBitmap(
          file = spec.file,
          rotationDegrees = spec.rotationDegrees,
          filter = spec.filter,
          maxDimension = maxDimension,
          useCache = false,
          noteAnnotation = spec.noteAnnotation,
        ) ?: return@forEachIndexed
      try {
        val pageNumber = (index + 1).toString().padStart(2, '0')
        val outFile = File(outputDir, "${baseFileName}_$pageNumber.jpg")
        FileOutputStream(outFile).use { fos ->
          bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
          fos.flush()
        }
        exported.add(outFile)
      } finally {
        bitmap.recycle()
      }
    }
    return exported
  }

  /**
   * Saves a PDF file into the public Downloads folder via MediaStore on Android 10+ (API 29+)
   * with zero runtime or manifest permissions.
   */
  fun savePdfToPublicDownloads(
    context: Context,
    sourcePdf: File,
    displayName: String,
  ): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !sourcePdf.exists()) return null
    val resolver = context.contentResolver
    val fileName = if (displayName.endsWith(".pdf", ignoreCase = true)) displayName else "$displayName.pdf"
    val values =
      ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Ans scan")
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
    val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    return try {
      resolver.openOutputStream(itemUri)?.use { out ->
        FileInputStream(sourcePdf).use { input ->
          input.copyTo(out)
          out.flush()
        }
      } ?: run {
        resolver.delete(itemUri, null, null)
        return null
      }
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(itemUri, values, null, null)
      itemUri
    } catch (_: Exception) {
      resolver.delete(itemUri, null, null)
      null
    }
  }

  fun saveZipToPublicDownloads(
    context: Context,
    sourceZip: File,
    displayName: String,
  ): Uri? = saveFileToPublicDownloads(context, sourceZip, displayName, "zip", "application/zip")

  /**
   * Saves a UTF-8 text file into the public Downloads folder via MediaStore on Android 10+ (API 29+)
   * with zero runtime or manifest permissions.
   */
  fun saveTextToPublicDownloads(
    context: Context,
    sourceTxt: File,
    displayName: String,
  ): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !sourceTxt.exists()) return null
    val resolver = context.contentResolver
    val fileName = if (displayName.endsWith(".txt", ignoreCase = true)) displayName else "$displayName.txt"
    val values =
      ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Ans scan")
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
    val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    return try {
      resolver.openOutputStream(itemUri)?.use { out ->
        FileInputStream(sourceTxt).use { input ->
          input.copyTo(out)
          out.flush()
        }
      } ?: run {
        resolver.delete(itemUri, null, null)
        return null
      }
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(itemUri, values, null, null)
      itemUri
    } catch (_: Exception) {
      resolver.delete(itemUri, null, null)
      null
    }
  }

  /**
   * Saves a JPEG image file into the public Downloads folder via MediaStore on Android 10+ (API 29+)
   * with zero runtime or manifest permissions.
   */
  fun saveImageToPublicDownloads(
    context: Context,
    sourceJpeg: File,
    displayName: String,
  ): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !sourceJpeg.exists()) return null
    val resolver = context.contentResolver
    val fileName = if (displayName.endsWith(".jpg", ignoreCase = true)) displayName else "$displayName.jpg"
    val values =
      ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "image/jpeg")
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Ans scan")
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
    val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    return try {
      resolver.openOutputStream(itemUri)?.use { out ->
        FileInputStream(sourceJpeg).use { input ->
          input.copyTo(out)
          out.flush()
        }
      } ?: run {
        resolver.delete(itemUri, null, null)
        return null
      }
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(itemUri, values, null, null)
      itemUri
    } catch (_: Exception) {
      resolver.delete(itemUri, null, null)
      null
    }
  }

  /**
   * Saves an arbitrary exported file (.docx, .xlsx, etc.) into Downloads/Ans scan via MediaStore
   * on Android 10+ (API 29+) with zero runtime or manifest permissions.
   */
  fun saveFileToPublicDownloads(
    context: Context,
    sourceFile: File,
    displayName: String,
    extension: String,
    mimeType: String,
  ): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !sourceFile.exists()) return null
    val resolver = context.contentResolver
    val cleanExt = extension.trimStart('.')
    val fileName =
      if (displayName.endsWith(".$cleanExt", ignoreCase = true)) displayName
      else "$displayName.$cleanExt"
    val values =
      ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, mimeType)
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Ans scan")
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
    val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    return try {
      resolver.openOutputStream(itemUri)?.use { out ->
        FileInputStream(sourceFile).use { input ->
          input.copyTo(out)
          out.flush()
        }
      } ?: run {
        resolver.delete(itemUri, null, null)
        return null
      }
      values.clear()
      values.put(MediaStore.Downloads.IS_PENDING, 0)
      resolver.update(itemUri, values, null, null)
      itemUri
    } catch (_: Exception) {
      resolver.delete(itemUri, null, null)
      null
    }
  }

  /**
   * Real bitmap whiteboard enhancement:
   * 1) Per-channel histogram stretch to whiten off-white/grey/tinted board background.
   * 2) Desaturate coloured background haze/noise while preserving dark marker readability.
   * 3) Smooth S-curve contrast curve keeping marker strokes dark and crisp.
   * Returns improved=false (and original unchanged) if the image cannot be meaningfully improved.
   */
  fun applyWhiteboardPipeline(source: Bitmap): WhiteboardProcessResult {
    val w = source.width
    val h = source.height
    if (w < 8 || h < 8) return WhiteboardProcessResult(source, improved = false)

    val totalPixels = w * h
    val pixels =
      try {
        IntArray(totalPixels).also { source.getPixels(it, 0, w, 0, 0, w, h) }
      } catch (_: OutOfMemoryError) {
        return WhiteboardProcessResult(source, improved = false)
      }

    // Build per-channel histograms (sampled if huge for snappy performance)
    val step = max(1, totalPixels / 250_000)
    val rHist = IntArray(256)
    val gHist = IntArray(256)
    val bHist = IntArray(256)
    var sampled = 0
    var satSum = 0L
    var idx = 0
    while (idx < totalPixels) {
      val c = pixels[idx]
      val r = (c shr 16) and 0xFF
      val g = (c shr 8) and 0xFF
      val b = c and 0xFF
      rHist[r]++
      gHist[g]++
      bHist[b]++
      val maxC = max(r, max(g, b))
      val minC = min(r, min(g, b))
      satSum += (maxC - minC)
      sampled++
      idx += step
    }
    if (sampled <= 0) return WhiteboardProcessResult(source, improved = false)

    val loTarget = (sampled * 0.01).toInt().coerceAtLeast(1)
    val hiTarget = (sampled * 0.88).toInt().coerceAtLeast(loTarget + 1)

    fun percentile(hist: IntArray, target: Int): Int {
      var acc = 0
      for (v in 0..255) {
        acc += hist[v]
        if (acc >= target) return v
      }
      return 255
    }

    val rLo = percentile(rHist, loTarget)
    val gLo = percentile(gHist, loTarget)
    val bLo = percentile(bHist, loTarget)
    val rHi = percentile(rHist, hiTarget)
    val gHi = percentile(gHist, hiTarget)
    val bHi = percentile(bHist, hiTarget)

    val rSpan = rHi - rLo
    val gSpan = gHi - gLo
    val bSpan = bHi - bLo
    val maxSpan = max(rSpan, max(gSpan, bSpan))
    val avgSat = satSum.toFloat() / sampled.toFloat()

    // Honest bailout: uniform/blank frame or already clean pure-white high-contrast sheet
    if (maxSpan < 22) {
      return WhiteboardProcessResult(source, improved = false)
    }
    val alreadyNormalized =
      rLo <= 12 && gLo <= 12 && bLo <= 12 &&
        rHi >= 246 && gHi >= 246 && bHi >= 246 &&
        avgSat < 8f
    if (alreadyNormalized) {
      return WhiteboardProcessResult(source, improved = false)
    }

    fun buildStretchLut(lo: Int, hi: Int): IntArray {
      val lut = IntArray(256)
      val span = (hi - lo).coerceAtLeast(16)
      for (v in 0..255) {
        val stretched = (((v - lo).toFloat() / span.toFloat()) * 255f).roundToInt().coerceIn(0, 255)
        lut[v] = stretched
      }
      return lut
    }

    val rLut = buildStretchLut(rLo, rHi)
    val gLut = buildStretchLut(gLo, gHi)
    val bLut = buildStretchLut(bLo, bHi)

    // Contrast curve keeping marker strokes dark and crisp while cleaning white background
    val curveLut = IntArray(256)
    for (v in 0..255) {
      val t = v / 255f
      val curved =
        when {
          t >= 0.78f -> {
            // Snap faint board grey/glare smoothly to clean white
            val norm = (t - 0.78f) / 0.22f
            (0.92f + norm * 0.08f).coerceIn(0f, 1f)
          }
          t <= 0.42f -> {
            // Deepen marker strokes crisply
            (t * t * 1.45f).coerceIn(0f, 0.50f)
          }
          else -> {
            // Smooth transition across midtones
            val mid = (t - 0.42f) / 0.36f
            (0.256f + mid * (0.92f - 0.256f)).coerceIn(0f, 1f)
          }
        }
      curveLut[v] = (curved * 255f).roundToInt().coerceIn(0, 255)
    }

    var changedPixels = 0
    for (i in 0 until totalPixels) {
      val c = pixels[i]
      val a = (c ushr 24) and 0xFF
      val r0 = rLut[(c shr 16) and 0xFF]
      val g0 = gLut[(c shr 8) and 0xFF]
      val b0 = bLut[c and 0xFF]

      val luma = ((r0 * 77 + g0 * 150 + b0 * 29) shr 8).coerceIn(0, 255)
      val maxC = max(r0, max(g0, b0))
      val minC = min(r0, min(g0, b0))
      val chroma = maxC - minC

      // Desaturate coloured background haze & marker noise
      val keepSat =
        when {
          luma >= 200 -> 0.08f
          luma >= 165 && chroma < 48 -> 0.20f
          luma >= 135 -> 0.45f
          else -> 0.65f
        }

      val rD = (luma + (r0 - luma) * keepSat).roundToInt().coerceIn(0, 255)
      val gD = (luma + (g0 - luma) * keepSat).roundToInt().coerceIn(0, 255)
      val bD = (luma + (b0 - luma) * keepSat).roundToInt().coerceIn(0, 255)

      val rF = curveLut[rD]
      val gF = curveLut[gD]
      val bF = curveLut[bD]

      val next = (a shl 24) or (rF shl 16) or (gF shl 8) or bF
      if (i % step == 0) {
        val origR = (c shr 16) and 0xFF
        val origG = (c shr 8) and 0xFF
        val origB = c and 0xFF
        if (kotlin.math.abs(rF - origR) + kotlin.math.abs(gF - origG) + kotlin.math.abs(bF - origB) > 18) {
          changedPixels++
        }
      }
      pixels[i] = next
    }

    // If almost nothing moved, be honest and keep original
    if (changedPixels < (sampled * 0.02).toInt().coerceAtLeast(1)) {
      return WhiteboardProcessResult(source, improved = false)
    }

    return try {
      val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      out.setPixels(pixels, 0, w, 0, 0, w, h)
      WhiteboardProcessResult(out, improved = true)
    } catch (_: OutOfMemoryError) {
      WhiteboardProcessResult(source, improved = false)
    }
  }

  /**
   * Quick honesty check run on a newly scanned whiteboard page to verify whether the pipeline
   * meaningfully improves it before auto-assigning the «سبورة» filter.
   */
  fun canWhiteboardImprove(file: File): Boolean {
    val sample = decodeSampledBitmap(file, 480) ?: return false
    return try {
      val res = applyWhiteboardPipeline(sample)
      if (res.bitmap !== sample) res.bitmap.recycle()
      res.improved
    } finally {
      sample.recycle()
    }
  }

  fun applyRestoreEnhance(
    source: Bitmap,
    params: RestoreEnhanceParams,
  ): RestoreEnhanceResult = ImageRestoreEraseProcessor.applyRestoreEnhance(source, params)

  fun applySmartErase(
    source: Bitmap,
    strokes: List<EraseStroke>,
  ): SmartEraseResult = ImageRestoreEraseProcessor.applySmartErase(source, strokes)

  /**
   * Runs restore/enhance at full safe resolution and writes the result JPEG.
   * Returns 1 = written, 0 = unchanged (no file written), -1 = error.
   */
  fun saveRestoredPage(
    sourcePageFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    params: RestoreEnhanceParams,
    outputFile: File,
    maxDimension: Int = 2600,
    quality: Int = 93,
  ): Int {
    if (params.isZero) return 0
    val base =
      loadProcessedBitmap(
        file = sourcePageFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = maxDimension,
        useCache = false,
      ) ?: return -1
    var processed: Bitmap? = null
    return try {
      val result = ImageRestoreEraseProcessor.applyRestoreEnhance(base, params)
      if (!result.changed) return 0
      processed = result.bitmap
      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        processed.compress(Bitmap.CompressFormat.JPEG, quality, fos)
        fos.flush()
      }
      if (outputFile.exists() && outputFile.length() > 0L) 1 else -1
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      -1
    } catch (_: Exception) {
      outputFile.delete()
      -1
    } finally {
      if (processed != null && processed !== base) processed.recycle()
      base.recycle()
    }
  }

  /**
   * Runs Smart Erase at safe high resolution and writes the result JPEG.
   * Returns 1 = written, 0 = unchanged (no file written), -1 = error.
   */
  fun saveSmartErasedPage(
    sourcePageFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    strokes: List<EraseStroke>,
    outputFile: File,
    maxDimension: Int = 2200,
    quality: Int = 93,
  ): Int {
    if (strokes.isEmpty()) return 0
    val base =
      loadProcessedBitmap(
        file = sourcePageFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = maxDimension,
        useCache = false,
      ) ?: return -1
    var processed: Bitmap? = null
    return try {
      val result = ImageRestoreEraseProcessor.applySmartErase(base, strokes)
      if (!result.changed) return 0
      processed = result.bitmap
      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        processed.compress(Bitmap.CompressFormat.JPEG, quality, fos)
        fos.flush()
      }
      if (outputFile.exists() && outputFile.length() > 0L) 1 else -1
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      -1
    } catch (_: Exception) {
      outputFile.delete()
      -1
    } finally {
      if (processed != null && processed !== base) processed.recycle()
      base.recycle()
    }
  }

  /**
   * Gentle book gutter lighting lift + modest contrast boost (NOT geometric dewarping).
   * Used when the «تسطيح» toggle is enabled in Book Spread mode.
   */
  fun applyBookFlatten(source: Bitmap, isRightPage: Boolean): Bitmap {
    val w = source.width
    val h = source.height
    if (w < 8 || h < 8) return source
    val pixels =
      try {
        IntArray(w * h).also { source.getPixels(it, 0, w, 0, 0, w, h) }
      } catch (_: OutOfMemoryError) {
        return source
      }

    // Precompute per-column illumination lift near the center spine/gutter
    val liftLut = FloatArray(w)
    for (x in 0 until w) {
      // Right page has spine at x=0 (left edge); left page has spine at x=w-1 (right edge)
      val distFromSpine = if (isRightPage) x.toFloat() / w else (w - 1 - x).toFloat() / w
      // Strongest lift in the inner 28% near the spine, smoothly tapering to 1.0
      val factor = if (distFromSpine < 0.28f) {
        1f + (1f - distFromSpine / 0.28f) * 0.20f
      } else {
        1.03f
      }
      liftLut[x] = factor
    }

    val contrast = 1.12f
    for (y in 0 until h) {
      val rowOffset = y * w
      for (x in 0 until w) {
        val c = pixels[rowOffset + x]
        val a = (c ushr 24) and 0xFF
        val gain = liftLut[x]
        val r = (((((c shr 16) and 0xFF) * gain) - 128f) * contrast + 128f).roundToInt().coerceIn(0, 255)
        val g = (((((c shr 8) and 0xFF) * gain) - 128f) * contrast + 128f).roundToInt().coerceIn(0, 255)
        val b = ((((c and 0xFF) * gain) - 128f) * contrast + 128f).roundToInt().coerceIn(0, 255)
        pixels[rowOffset + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
      }
    }

    return try {
      Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
        it.setPixels(pixels, 0, w, 0, 0, w, h)
      }
    } catch (_: OutOfMemoryError) {
      source
    }
  }

  /**
   * Crops a single photographed book spread into two separate straight JPEG files:
   * - Right region [splitX .. width] -> rightOutputFile (Arabic book first page)
   * - Left region  [0 .. splitX]     -> leftOutputFile  (Arabic book second page)
   */
  fun splitBookSpread(
    sourceFile: File,
    splitFraction: Float,
    flatten: Boolean,
    rightOutputFile: File,
    leftOutputFile: File,
    quality: Int = 93,
  ): Boolean {
    if (!sourceFile.exists()) return false
    val full = decodeSampledBitmap(sourceFile, 2800) ?: return false
    var leftBmp: Bitmap? = null
    var rightBmp: Bitmap? = null
    var leftOut: Bitmap? = null
    var rightOut: Bitmap? = null
    return try {
      val safeFrac = splitFraction.coerceIn(0.15f, 0.85f)
      val splitX = (full.width * safeFrac).roundToInt().coerceIn(32, (full.width - 32).coerceAtLeast(32))
      val rightW = (full.width - splitX).coerceAtLeast(16)

      leftBmp = Bitmap.createBitmap(full, 0, 0, splitX, full.height)
      rightBmp = Bitmap.createBitmap(full, splitX, 0, rightW, full.height)

      leftOut = if (flatten) applyBookFlatten(leftBmp, isRightPage = false) else leftBmp
      rightOut = if (flatten) applyBookFlatten(rightBmp, isRightPage = true) else rightBmp

      rightOutputFile.parentFile?.mkdirs()
      leftOutputFile.parentFile?.mkdirs()

      FileOutputStream(rightOutputFile).use { fos ->
        rightOut.compress(Bitmap.CompressFormat.JPEG, quality, fos)
        fos.flush()
      }
      FileOutputStream(leftOutputFile).use { fos ->
        leftOut.compress(Bitmap.CompressFormat.JPEG, quality, fos)
        fos.flush()
      }
      rightOutputFile.exists() && rightOutputFile.length() > 0L &&
        leftOutputFile.exists() && leftOutputFile.length() > 0L
    } catch (_: OutOfMemoryError) {
      rightOutputFile.delete()
      leftOutputFile.delete()
      false
    } catch (_: Exception) {
      rightOutputFile.delete()
      leftOutputFile.delete()
      false
    } finally {
      if (leftOut != null && leftOut !== leftBmp) leftOut.recycle()
      if (rightOut != null && rightOut !== rightBmp) rightOut.recycle()
      leftBmp?.recycle()
      rightBmp?.recycle()
      full.recycle()
    }
  }

  /**
   * Memory-safe vertical long image stitcher:
   * - Reads bounds of all pages first with inJustDecodeBounds = true.
   * - Steps output width down (1240 -> 1000 -> 800 -> 640) if total height > 30,000 px
   *   or bitmap memory > ~80 MB (or if allocation throws OutOfMemoryError).
   * - Decodes each page one at a time using inSampleSize targeted to the output width,
   *   draws it onto the final Canvas with a 24 px white gap, and recycles it immediately.
   * - Writes atomically to a .tmp file and deletes partial output on error or cancellation.
   */
  fun exportLongImage(
    pageSpecs: List<ExportPageSpec>,
    outputFile: File,
    isCancelled: () -> Boolean,
    onProgress: (currentPage: Int, totalPages: Int) -> Unit,
  ): LongImageBuildOutcome {
    if (pageSpecs.isEmpty()) {
      return LongImageBuildOutcome.Failure(LongImageFailureKind.NO_PAGES)
    }

    val defaultWidth = 1240
    val candidateWidths = intArrayOf(1240, 1000, 800, 640)
    val gapPx = 24
    val maxHeightPx = 30_000
    val maxBitmapBytes = 80L * 1024L * 1024L

    // Step 1: Read rotated bounds without allocating pixels
    val rotatedDims = mutableListOf<Pair<Int, Int>>()
    pageSpecs.forEachIndexed { index, spec ->
      if (isCancelled()) return LongImageBuildOutcome.Failure(LongImageFailureKind.CANCELLED)
      if (!spec.file.exists() || !spec.file.isFile) {
        return LongImageBuildOutcome.Failure(LongImageFailureKind.MISSING_PAGE, index + 1)
      }
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(spec.file.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        return LongImageBuildOutcome.Failure(LongImageFailureKind.MISSING_PAGE, index + 1)
      }
      val normRot = normalizeRotation(spec.rotationDegrees)
      val rw = if (normRot == 90 || normRot == 270) bounds.outHeight else bounds.outWidth
      val rh = if (normRot == 90 || normRot == 270) bounds.outWidth else bounds.outHeight
      rotatedDims.add(rw to rh)
    }

    fun computeLayout(targetW: Int): Pair<List<Int>, Int> {
      val heights =
        rotatedDims.map { (rw, rh) ->
          ((targetW.toLong() * rh.toLong()) / rw.toLong().coerceAtLeast(1L)).toInt().coerceAtLeast(1)
        }
      val totalH = heights.sum() + gapPx * (heights.size - 1).coerceAtLeast(0)
      return heights to totalH
    }

    // Step 2: Pick the largest width within height & memory budgets
    val viableWidths =
      candidateWidths.filter { w ->
        val (_, totalH) = computeLayout(w)
        val estimatedBytes = w.toLong() * totalH.toLong() * 4L
        totalH in 1..maxHeightPx && estimatedBytes <= maxBitmapBytes
      }

    if (viableWidths.isEmpty()) {
      return LongImageBuildOutcome.Failure(LongImageFailureKind.TOO_LARGE)
    }

    outputFile.parentFile?.mkdirs()
    val tmpFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
    var outBitmap: Bitmap? = null
    var chosenWidth = viableWidths.first()
    var chosenHeights: List<Int> = emptyList()
    var chosenTotalHeight = 0

    for (w in viableWidths) {
      if (isCancelled()) return LongImageBuildOutcome.Failure(LongImageFailureKind.CANCELLED)
      val (heights, totalH) = computeLayout(w)
      try {
        outBitmap = Bitmap.createBitmap(w, totalH, Bitmap.Config.ARGB_8888)
        chosenWidth = w
        chosenHeights = heights
        chosenTotalHeight = totalH
        break
      } catch (_: OutOfMemoryError) {
        outBitmap = null
      }
    }

    val canvasBitmap = outBitmap ?: return LongImageBuildOutcome.Failure(LongImageFailureKind.TOO_LARGE)

    return try {
      val canvas = Canvas(canvasBitmap)
      canvas.drawColor(Color.WHITE)
      val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

      var currentY = 0f
      for (index in pageSpecs.indices) {
        if (isCancelled()) {
          tmpFile.delete()
          outputFile.delete()
          return LongImageBuildOutcome.Failure(LongImageFailureKind.CANCELLED)
        }
        onProgress(index + 1, pageSpecs.size)

        val spec = pageSpecs[index]
        val targetH = chosenHeights[index]
        val normRot = normalizeRotation(spec.rotationDegrees)
        val raw =
          decodeSampledForTargetWidth(spec.file, normRot, chosenWidth)
            ?: run {
              tmpFile.delete()
              outputFile.delete()
              return LongImageBuildOutcome.Failure(LongImageFailureKind.MISSING_PAGE, index + 1)
            }

        var processed: Bitmap? = null
        try {
          val transformed = transformBitmap(raw, normRot, spec.filter)
          val note = spec.noteAnnotation
          processed =
            if (note != null && note.text.isNotBlank()) {
              val mutable =
                if (transformed.isMutable) transformed
                else {
                  val copy = transformed.copy(Bitmap.Config.ARGB_8888, true)
                  if (copy != null && copy !== transformed && transformed !== raw) {
                    transformed.recycle()
                  }
                  copy ?: transformed
                }
              PageNoteRenderer.drawNoteOnBitmap(null, mutable, note)
              mutable
            } else {
              transformed
            }
          val destRect = RectF(0f, currentY, chosenWidth.toFloat(), currentY + targetH.toFloat())
          canvas.drawBitmap(processed, null, destRect, drawPaint)
        } finally {
          if (processed != null && processed !== raw) {
            processed.recycle()
          }
          raw.recycle()
        }

        currentY += targetH.toFloat()
        if (index < pageSpecs.lastIndex) {
          currentY += gapPx.toFloat()
        }
      }

      if (isCancelled()) {
        tmpFile.delete()
        outputFile.delete()
        return LongImageBuildOutcome.Failure(LongImageFailureKind.CANCELLED)
      }

      FileOutputStream(tmpFile).use { fos ->
        canvasBitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        fos.flush()
      }

      if (isCancelled() || !tmpFile.exists() || tmpFile.length() == 0L) {
        tmpFile.delete()
        outputFile.delete()
        return LongImageBuildOutcome.Failure(
          if (isCancelled()) LongImageFailureKind.CANCELLED else LongImageFailureKind.WRITE_ERROR
        )
      }

      if (outputFile.exists()) outputFile.delete()
      if (!tmpFile.renameTo(outputFile)) {
        tmpFile.copyTo(outputFile, overwrite = true)
        tmpFile.delete()
      }

      LongImageBuildOutcome.Success(
        LongImageOutput(
          file = outputFile,
          widthPx = chosenWidth,
          heightPx = chosenTotalHeight,
          fileSizeBytes = outputFile.length(),
          reducedWidthFromDefault = chosenWidth < defaultWidth,
        )
      )
    } catch (_: OutOfMemoryError) {
      tmpFile.delete()
      outputFile.delete()
      LongImageBuildOutcome.Failure(LongImageFailureKind.TOO_LARGE)
    } catch (_: Exception) {
      tmpFile.delete()
      outputFile.delete()
      LongImageBuildOutcome.Failure(
        if (isCancelled()) LongImageFailureKind.CANCELLED else LongImageFailureKind.WRITE_ERROR
      )
    } finally {
      canvasBitmap.recycle()
    }
  }

  private fun decodeSampledForTargetWidth(
    file: File,
    normalizedRotation: Int,
    targetWidth: Int,
  ): Bitmap? {
    return try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

      val rotatedWidth = if (normalizedRotation == 90 || normalizedRotation == 270) bounds.outHeight else bounds.outWidth
      var sampleSize = 1
      while (rotatedWidth / (sampleSize * 2) >= targetWidth) {
        sampleSize *= 2
      }
      val opts =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      BitmapFactory.decodeFile(file.absolutePath, opts)
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Exception) {
      null
    }
  }

  fun normalizeRotation(degrees: Int): Int {
    val mod = degrees % 360
    return if (mod < 0) mod + 360 else mod
  }

  private fun decodeSampledBitmapFromUri(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
    return try {
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }
      if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

      var sampleSize = 1
      val largest = max(boundsOptions.outWidth, boundsOptions.outHeight)
      while (largest / sampleSize > maxDimension) {
        sampleSize *= 2
      }

      val decodeOptions =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      val raw =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

      val rawLargest = max(raw.width, raw.height)
      if (rawLargest > maxDimension) {
        val scale = maxDimension.toFloat() / rawLargest.toFloat()
        val w = (raw.width * scale).roundToInt().coerceAtLeast(1)
        val h = (raw.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
        if (scaled !== raw) raw.recycle()
        scaled
      } else {
        raw
      }
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Exception) {
      null
    }
  }

  private fun decodeSampledBitmap(file: File, maxDimension: Int): Bitmap? {
    return try {
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
      if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

      var sampleSize = 1
      val largest = max(boundsOptions.outWidth, boundsOptions.outHeight)
      while (largest / sampleSize > maxDimension) {
        sampleSize *= 2
      }

      val decodeOptions =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
      val rawLargest = max(raw.width, raw.height)
      if (rawLargest > maxDimension) {
        val scale = maxDimension.toFloat() / rawLargest.toFloat()
        val w = (raw.width * scale).roundToInt().coerceAtLeast(1)
        val h = (raw.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
        if (scaled !== raw) raw.recycle()
        scaled
      } else {
        raw
      }
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Exception) {
      null
    }
  }

  private fun transformBitmap(
    source: Bitmap,
    rotationDegrees: Int,
    filter: ScanFilter,
  ): Bitmap {
    if (filter == ScanFilter.WHITEBOARD) {
      val rotatedBitmap =
        if (rotationDegrees != 0) {
          val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
          Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } else {
          source
        }
      val wb = applyWhiteboardPipeline(rotatedBitmap)
      if (wb.bitmap !== rotatedBitmap && rotatedBitmap !== source) {
        rotatedBitmap.recycle()
      }
      return wb.bitmap
    }

    val colorMatrix = colorMatrixFor(filter)
    if (rotationDegrees == 0 && colorMatrix == null) {
      return source
    }

    val rotatedBitmap =
      if (rotationDegrees != 0) {
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
      } else {
        source
      }

    if (colorMatrix == null) {
      return rotatedBitmap
    }

    val output =
      Bitmap.createBitmap(
        rotatedBitmap.width,
        rotatedBitmap.height,
        Bitmap.Config.ARGB_8888,
      )
    val canvas = Canvas(output)
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(colorMatrix)
      }
    canvas.drawBitmap(rotatedBitmap, 0f, 0f, paint)
    if (rotatedBitmap !== source) {
      rotatedBitmap.recycle()
    }
    return output
  }
}

data class WhiteboardProcessResult(
  val bitmap: Bitmap,
  val improved: Boolean,
)

data class ExportPageSpec(
  val file: File,
  val rotationDegrees: Int,
  val filter: ScanFilter,
  val noteAnnotation: PageNoteAnnotation? = null,
)

enum class LongImageFailureKind {
  NO_PAGES,
  MISSING_PAGE,
  TOO_LARGE,
  CANCELLED,
  WRITE_ERROR,
}

data class LongImageOutput(
  val file: File,
  val widthPx: Int,
  val heightPx: Int,
  val fileSizeBytes: Long,
  val reducedWidthFromDefault: Boolean,
)

sealed interface LongImageBuildOutcome {
  data class Success(val output: LongImageOutput) : LongImageBuildOutcome
  data class Failure(val kind: LongImageFailureKind, val pageNumber: Int = 0) : LongImageBuildOutcome
}
