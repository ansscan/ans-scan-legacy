package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.example.R
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Compresses a list of scanned page specs into a target PDF byte budget using real,
 * measured multi-pass bitmap downscaling + JPEG re-encoding passes, with a strict
 * minimum legibility floor so Arabic text is never destroyed just to force a smaller file.
 */
object PdfSizeCompressor {

  private const val A4_WIDTH_PT = 595
  private const val A4_HEIGHT_PT = 842
  private const val A4_MARGIN_PT = 24f

  private const val MAX_PASSES = 4
  private const val MIN_LEGIBLE_DIMENSION = 680
  private const val MIN_LEGIBLE_JPEG_QUALITY = 28

  data class CompressionOutcome(
    val outputFile: File,
    val targetBytes: Long,
    val actualBytes: Long,
    val reachedTarget: Boolean,
  )

  fun formatSizeLabel(context: Context, bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return if (safe >= 1024L * 1024L) {
      val mb = safe.toDouble() / (1024.0 * 1024.0)
      context.getString(R.string.compress_size_mb_format, mb)
    } else {
      val kb = ((safe + 512L) / 1024L).coerceAtLeast(1L).toInt()
      context.getString(R.string.compress_size_kb_format, kb)
    }
  }

  fun compressToTargetSize(
    pageSpecs: List<ExportPageSpec>,
    targetBytes: Long,
    outputFile: File,
    tempDir: File,
    context: Context,
    overlaySettings: ExportOverlaySettings? = null,
    skipOverlayIndices: Set<Int> = emptySet(),
    orientation: com.example.model.PageOrientation = com.example.model.PageOrientation.PORTRAIT,
    isCancelled: () -> Boolean,
    onProgress: (pass: Int, maxPasses: Int, currentPage: Int, totalPages: Int) -> Unit,
  ): CompressionOutcome? {
    if (pageSpecs.isEmpty() || targetBytes <= 0L) return null
    tempDir.mkdirs()
    outputFile.parentFile?.mkdirs()

    val bytesPerPageBudget = targetBytes / pageSpecs.size.coerceAtLeast(1)
    var currentDim =
      when {
        bytesPerPageBudget >= 420_000L -> 1800
        bytesPerPageBudget >= 220_000L -> 1450
        bytesPerPageBudget >= 110_000L -> 1120
        bytesPerPageBudget >= 60_000L -> 880
        else -> 760
      }
    var currentQuality =
      when {
        bytesPerPageBudget >= 420_000L -> 84
        bytesPerPageBudget >= 220_000L -> 72
        bytesPerPageBudget >= 110_000L -> 58
        bytesPerPageBudget >= 60_000L -> 44
        else -> 36
      }

    var bestFittingFile: File? = null
    var bestFittingBytes = 0L
    var smallestFile: File? = null
    var smallestBytes = Long.MAX_VALUE
    val tempFiles = mutableListOf<File>()

    try {
      for (pass in 1..MAX_PASSES) {
        if (isCancelled()) return null

        val candidateFile = File(tempDir, "compress_pass_${pass}_${System.nanoTime()}.pdf")
        tempFiles.add(candidateFile)

        val built =
          buildCompressedPassPdf(
            pageSpecs = pageSpecs,
            outputFile = candidateFile,
            maxDimension = currentDim,
            jpegQuality = currentQuality,
            context = context,
            overlaySettings = overlaySettings,
            skipOverlayIndices = skipOverlayIndices,
            orientation = orientation,
            isCancelled = isCancelled,
            onPageProgress = { pageIdx ->
              onProgress(pass, MAX_PASSES, pageIdx, pageSpecs.size)
            },
          )

        if (!built || isCancelled() || !candidateFile.exists() || candidateFile.length() <= 0L) {
          return null
        }

        val actualBytes = candidateFile.length()
        if (actualBytes < smallestBytes) {
          smallestBytes = actualBytes
          smallestFile = candidateFile
        }

        if (actualBytes <= targetBytes) {
          bestFittingFile = candidateFile
          bestFittingBytes = actualBytes
          break
        }

        // Already at minimum legible quality & dimension: stop honestly without ruining text
        if (currentDim <= MIN_LEGIBLE_DIMENSION && currentQuality <= MIN_LEGIBLE_JPEG_QUALITY) {
          break
        }

        // Adaptively step down toward the target ratio, floored at legible limits
        val ratio = (targetBytes.toDouble() / actualBytes.toDouble()).coerceIn(0.18, 0.92)
        val dimFactor = (sqrt(ratio) * 0.90).toFloat().coerceIn(0.45f, 0.86f)
        val nextDim = (currentDim * dimFactor).roundToInt().coerceIn(MIN_LEGIBLE_DIMENSION, currentDim - 80)
        val nextQuality =
          if (ratio < 0.55) (currentQuality - 18).coerceAtLeast(MIN_LEGIBLE_JPEG_QUALITY)
          else (currentQuality - 12).coerceAtLeast(MIN_LEGIBLE_JPEG_QUALITY)

        currentDim = nextDim.coerceAtLeast(MIN_LEGIBLE_DIMENSION)
        currentQuality = nextQuality.coerceAtLeast(MIN_LEGIBLE_JPEG_QUALITY)
      }

      if (isCancelled()) return null

      val winnerFile = bestFittingFile ?: smallestFile ?: return null
      val winnerBytes = if (bestFittingFile != null) bestFittingBytes else smallestBytes
      val reached = bestFittingFile != null

      if (outputFile.exists()) outputFile.delete()
      winnerFile.copyTo(outputFile, overwrite = true)

      return if (outputFile.exists() && outputFile.length() > 0L) {
        CompressionOutcome(
          outputFile = outputFile,
          targetBytes = targetBytes,
          actualBytes = outputFile.length().coerceAtLeast(winnerBytes),
          reachedTarget = reached,
        )
      } else {
        null
      }
    } catch (_: Exception) {
      outputFile.delete()
      return null
    } finally {
      tempFiles.forEach { it.delete() }
    }
  }

  private fun buildCompressedPassPdf(
    pageSpecs: List<ExportPageSpec>,
    outputFile: File,
    maxDimension: Int,
    jpegQuality: Int,
    context: Context,
    overlaySettings: ExportOverlaySettings?,
    skipOverlayIndices: Set<Int>,
    orientation: com.example.model.PageOrientation,
    isCancelled: () -> Boolean,
    onPageProgress: (currentPage: Int) -> Unit,
  ): Boolean {
    val pdfDocument = PdfDocument()
    val effectiveTotalPages = pageSpecs.size.coerceAtLeast(1)
    return try {
      pageSpecs.forEachIndexed { index, spec ->
        if (isCancelled()) return false
        onPageProgress(index + 1)

        val baseBitmap =
          ImageProcessor.loadProcessedBitmap(
            file = spec.file,
            rotationDegrees = spec.rotationDegrees,
            filter = spec.filter,
            maxDimension = maxDimension,
            useCache = false,
            context = context,
            noteAnnotation = spec.noteAnnotation,
          ) ?: return@forEachIndexed

        val reencodedBitmap = reencodeBitmapViaJpeg(baseBitmap, jpegQuality)
        if (reencodedBitmap !== baseBitmap && !baseBitmap.isRecycled) {
          baseBitmap.recycle()
        }

        try {
          val pageNumber = index + 1
          val applyOverlay =
            overlaySettings?.hasAnyOverlay == true && index !in skipOverlayIndices

          val isLandscape =
            when (orientation) {
              com.example.model.PageOrientation.LANDSCAPE -> true
              com.example.model.PageOrientation.PORTRAIT -> false
              com.example.model.PageOrientation.AUTO -> reencodedBitmap.width > reencodedBitmap.height
            }
          val pageW = if (isLandscape) A4_HEIGHT_PT else A4_WIDTH_PT
          val pageH = if (isLandscape) A4_WIDTH_PT else A4_HEIGHT_PT

          val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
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
          val contentWidth = (pageW - A4_MARGIN_PT * 2f).coerceAtLeast(20f)
          val contentHeight = (pageH - topInset - bottomInset).coerceAtLeast(20f)
          val scale =
            min(
              contentWidth / reencodedBitmap.width.toFloat(),
              contentHeight / reencodedBitmap.height.toFloat(),
            )
          val drawWidth = reencodedBitmap.width * scale
          val drawHeight = reencodedBitmap.height * scale
          val left = (pageW - drawWidth) / 2f
          val top = topInset + (contentHeight - drawHeight) / 2f
          val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

          canvas.drawBitmap(
            reencodedBitmap,
            null,
            RectF(left, top, left + drawWidth, top + drawHeight),
            paint,
          )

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
          if (!reencodedBitmap.isRecycled) reencodedBitmap.recycle()
        }
      }

      if (isCancelled() || pdfDocument.pages.isEmpty()) {
        outputFile.delete()
        false
      } else {
        FileOutputStream(outputFile).use { fos ->
          pdfDocument.writeTo(fos)
          fos.flush()
        }
        outputFile.exists() && outputFile.length() > 0L
      }
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      false
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      pdfDocument.close()
    }
  }

  /**
   * Passes the bitmap through JPEG compression & RGB_565 decode so high-frequency paper grain
   * is quantized away and alpha overhead is dropped before Skia embeds it into the PDF stream.
   */
  private fun reencodeBitmapViaJpeg(source: Bitmap, quality: Int): Bitmap {
    return try {
      val baos = ByteArrayOutputStream()
      source.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(20, 95), baos)
      val bytes = baos.toByteArray()
      val opts =
        BitmapFactory.Options().apply {
          inPreferredConfig = Bitmap.Config.RGB_565
        }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: source
    } catch (_: OutOfMemoryError) {
      source
    } catch (_: Exception) {
      source
    }
  }
}
