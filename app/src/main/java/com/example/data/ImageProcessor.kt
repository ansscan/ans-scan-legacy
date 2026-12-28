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
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import com.example.model.ScanFilter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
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
        val contrast = 1.24f
        val brightness = -12f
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
    }

  fun loadProcessedBitmap(
    file: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    maxDimension: Int,
    useCache: Boolean = true,
  ): Bitmap? {
    if (!file.exists() || !file.isFile) return null
    val normalizedRotation = normalizeRotation(rotationDegrees)
    val cacheKey = "${file.absolutePath}|${file.lastModified()}|$normalizedRotation|${filter.name}|$maxDimension"
    if (useCache) {
      bitmapCache.get(cacheKey)?.let { cached ->
        if (!cached.isRecycled) return cached
      }
    }

    val decoded = decodeSampledBitmap(file, maxDimension) ?: return null
    val processed = transformBitmap(decoded, normalizedRotation, filter)
    if (processed !== decoded) {
      decoded.recycle()
    }
    if (useCache) {
      bitmapCache.put(cacheKey, processed)
    }
    return processed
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
  ): Boolean {
    if (pageSpecs.isEmpty()) return false
    outputFile.parentFile?.mkdirs()

    val pdfDocument = PdfDocument()
    return try {
      pageSpecs.forEachIndexed { index, spec ->
        val pageBitmap =
          loadProcessedBitmap(
            file = spec.file,
            rotationDegrees = spec.rotationDegrees,
            filter = spec.filter,
            maxDimension = 2048,
            useCache = false,
          ) ?: return@forEachIndexed

        try {
          val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, index + 1).create()
          val page = pdfDocument.startPage(pageInfo)
          val canvas = page.canvas
          canvas.drawColor(Color.WHITE)

          val contentWidth = A4_WIDTH_PT - (A4_MARGIN_PT * 2f)
          val contentHeight = A4_HEIGHT_PT - (A4_MARGIN_PT * 2f)
          val scale =
            min(
              contentWidth / pageBitmap.width.toFloat(),
              contentHeight / pageBitmap.height.toFloat(),
            )
          val drawWidth = pageBitmap.width * scale
          val drawHeight = pageBitmap.height * scale
          val left = (A4_WIDTH_PT - drawWidth) / 2f
          val top = (A4_HEIGHT_PT - drawHeight) / 2f
          val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

          canvas.drawBitmap(pageBitmap, null, RectF(left, top, left + drawWidth, top + drawHeight), paint)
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
  ): List<File> {
    if (pageSpecs.isEmpty()) return emptyList()
    if (outputDir.exists()) outputDir.deleteRecursively()
    outputDir.mkdirs()

    val created = mutableListOf<File>()
    pageSpecs.forEachIndexed { index, spec ->
      val pageNum = (index + 1).toString().padStart(2, '0')
      val outFile = File(outputDir, "${baseFileName}_page_$pageNum.pdf")
      if (exportPdf(listOf(spec), outFile) && outFile.exists()) {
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
          maxDimension = 2400,
          useCache = false,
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

data class ExportPageSpec(
  val file: File,
  val rotationDegrees: Int,
  val filter: ScanFilter,
)
