package com.example.data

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
import android.util.LruCache
import com.example.model.ScanFilter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Handles ColorMatrix document filters, EXIF-free rotated bitmap rendering,
 * cached thumbnail generation, A4 PDF creation, and filtered JPEG export.
 * Zero watermarks and strictly offline.
 */
object ImageProcessor {
  // Standard A4 dimensions at 72 points per inch
  private const val A4_WIDTH_PT = 595
  private const val A4_HEIGHT_PT = 842
  private const val A4_MARGIN_PT = 24f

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
        // Gentle clarity boost: slightly lifted whites & deeper ink contrast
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
        // High-contrast document scan B&W curve using pure ColorMatrix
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

  fun clearCache() {
    bitmapCache.evictAll()
  }

  fun evictFile(file: File) {
    val prefix = "${file.absolutePath}|"
    val keysToRemove = bitmapCache.snapshot().keys.filter { it.startsWith(prefix) }
    for (key in keysToRemove) {
      bitmapCache.remove(key)
    }
  }

  /**
   * Builds a clean A4 PDF (595x842 pt) with white margins and zero watermarks.
   * Each page image is rotated and filtered via ColorMatrix before drawing.
   */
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
          val destRect = RectF(left, top, left + drawWidth, top + drawHeight)
          val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

          canvas.drawBitmap(pageBitmap, null, destRect, paint)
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
   * Saves each page as a filtered, rotated JPEG file with zero watermarks.
   */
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

  fun normalizeRotation(degrees: Int): Int {
    val mod = degrees % 360
    return if (mod < 0) mod + 360 else mod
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
