package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

sealed interface PrintStartOutcome {
  data object Started : PrintStartOutcome
  data object ServiceUnavailable : PrintStartOutcome
  data object InvalidFile : PrintStartOutcome
}

/**
 * Zero-permission Android PrintManager helper that streams a generated PDF file
 * (including any export overlays and page notes) to the system print service and
 * honors user-selected PageRange subsets via PdfRenderer -> PdfDocument.
 */
object PdfPrintHelper {
  fun startPrint(
    context: Context,
    pdfFile: File,
    jobName: String,
    pageCount: Int = PrintDocumentInfo.PAGE_COUNT_UNKNOWN,
  ): PrintStartOutcome {
    if (!pdfFile.exists() || pdfFile.length() <= 0L) {
      return PrintStartOutcome.InvalidFile
    }
    if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_PRINTING)) {
      return PrintStartOutcome.ServiceUnavailable
    }
    val printManager =
      context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        ?: return PrintStartOutcome.ServiceUnavailable

    val safeJobName = jobName.trim().ifEmpty { "Ans scan" }
    val resolvedTotalPages =
      if (pageCount > 0) pageCount
      else readPdfPageCount(pdfFile).takeIf { it > 0 } ?: PrintDocumentInfo.PAGE_COUNT_UNKNOWN

    val adapter =
      object : PrintDocumentAdapter() {
        override fun onLayout(
          oldAttributes: PrintAttributes?,
          newAttributes: PrintAttributes,
          cancellationSignal: CancellationSignal?,
          callback: LayoutResultCallback,
          extras: Bundle?,
        ) {
          if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
          }
          val info =
            PrintDocumentInfo.Builder(safeJobName)
              .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
              .setPageCount(resolvedTotalPages)
              .build()
          val changed = oldAttributes != newAttributes
          callback.onLayoutFinished(info, changed)
        }

        override fun onWrite(
          pages: Array<out PageRange>,
          destination: ParcelFileDescriptor,
          cancellationSignal: CancellationSignal?,
          callback: WriteResultCallback,
        ) {
          if (cancellationSignal?.isCanceled == true) {
            callback.onWriteCancelled()
            return
          }

          val totalPages = readPdfPageCount(pdfFile).coerceAtLeast(1)
          val selectedIndices = resolveSelectedPageIndices(pages, totalPages)

          if (selectedIndices.isEmpty()) {
            callback.onWriteFinished(emptyArray())
            return
          }

          // If printing all pages in order, stream the original vector-text PDF directly
          if (selectedIndices.size == totalPages && selectedIndices.first() == 0 && selectedIndices.last() == totalPages - 1) {
            try {
              FileInputStream(pdfFile).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output ->
                  val buffer = ByteArray(16 * 1024)
                  while (true) {
                    if (cancellationSignal?.isCanceled == true) {
                      callback.onWriteCancelled()
                      return
                    }
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                  }
                  output.flush()
                }
              }
              callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
              callback.onWriteFailed(e.message)
            }
            return
          }

          // Subset requested by user in the system Print UI: render only selected pages
          var pfd: ParcelFileDescriptor? = null
          var renderer: PdfRenderer? = null
          val outPdf = PdfDocument()
          try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)

            val scale = 2.5f
            for (pageIndex in selectedIndices) {
              if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
              }
              val srcPage = renderer.openPage(pageIndex)
              val ptWidth = srcPage.width.coerceAtLeast(1)
              val ptHeight = srcPage.height.coerceAtLeast(1)
              val renderW = (ptWidth * scale).toInt().coerceAtLeast(1).coerceAtMost(3200)
              val renderH = (ptHeight * scale).toInt().coerceAtLeast(1).coerceAtMost(4500)
              val bitmap = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
              try {
                bitmap.eraseColor(Color.WHITE)
                srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
              } finally {
                srcPage.close()
              }

              val outInfo =
                PdfDocument.PageInfo.Builder(ptWidth, ptHeight, pageIndex + 1).create()
              val outPage = outPdf.startPage(outInfo)
              try {
                val canvas: Canvas = outPage.canvas
                canvas.drawColor(Color.WHITE)
                val destRect = android.graphics.Rect(0, 0, ptWidth, ptHeight)
                canvas.drawBitmap(bitmap, null, destRect, null)
              } finally {
                outPdf.finishPage(outPage)
                bitmap.recycle()
              }
            }

            if (cancellationSignal?.isCanceled == true) {
              callback.onWriteCancelled()
              return
            }

            FileOutputStream(destination.fileDescriptor).use { out ->
              outPdf.writeTo(out)
              out.flush()
            }
            val writtenRanges = coalescePageRanges(selectedIndices)
            callback.onWriteFinished(writtenRanges.toTypedArray())
          } catch (e: Exception) {
            callback.onWriteFailed(e.message)
          } finally {
            try {
              outPdf.close()
            } catch (_: Exception) {}
            try {
              renderer?.close()
            } catch (_: Exception) {}
            try {
              pfd?.close()
            } catch (_: Exception) {}
          }
        }
      }

    return try {
      val attributes =
        PrintAttributes.Builder()
          .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
          .build()
      printManager.print(safeJobName, adapter, attributes)
      PrintStartOutcome.Started
    } catch (_: UnsupportedOperationException) {
      PrintStartOutcome.ServiceUnavailable
    } catch (_: IllegalStateException) {
      PrintStartOutcome.ServiceUnavailable
    } catch (_: Exception) {
      PrintStartOutcome.ServiceUnavailable
    }
  }

  /** Backward-compatible boolean wrapper. */
  fun printPdf(
    context: Context,
    pdfFile: File,
    jobName: String,
    pageCount: Int = PrintDocumentInfo.PAGE_COUNT_UNKNOWN,
  ): Boolean = startPrint(context, pdfFile, jobName, pageCount) is PrintStartOutcome.Started

  private fun readPdfPageCount(pdfFile: File): Int {
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    return try {
      pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
      renderer = PdfRenderer(pfd)
      renderer.pageCount
    } catch (_: Exception) {
      0
    } finally {
      try {
        renderer?.close()
      } catch (_: Exception) {}
      try {
        pfd?.close()
      } catch (_: Exception) {}
    }
  }

  private fun resolveSelectedPageIndices(
    ranges: Array<out PageRange>,
    totalPages: Int,
  ): List<Int> {
    if (totalPages <= 0) return emptyList()
    if (ranges.isEmpty() || ranges.any { it == PageRange.ALL_PAGES }) {
      return (0 until totalPages).toList()
    }
    val selected = sortedSetOf<Int>()
    for (range in ranges) {
      if (range.start < 0 || range.end < 0) continue
      val start = range.start.coerceIn(0, totalPages - 1)
      val end = range.end.coerceIn(0, totalPages - 1)
      if (start <= end) {
        for (i in start..end) {
          selected.add(i)
        }
      }
    }
    return selected.toList()
  }

  private fun coalescePageRanges(sortedIndices: List<Int>): List<PageRange> {
    if (sortedIndices.isEmpty()) return emptyList()
    val result = mutableListOf<PageRange>()
    var rangeStart = sortedIndices.first()
    var prev = rangeStart
    for (idx in sortedIndices.drop(1)) {
      if (idx == prev + 1) {
        prev = idx
      } else {
        result.add(PageRange(rangeStart, prev))
        rangeStart = idx
        prev = idx
      }
    }
    result.add(PageRange(rangeStart, prev))
    return result
  }
}
