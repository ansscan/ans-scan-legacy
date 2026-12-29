package com.example.data

import android.content.Context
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

/**
 * Zero-permission Android PrintManager helper that streams a generated PDF file
 * (already rendered with any active export overlays) straight to the system print UI.
 */
object PdfPrintHelper {
  fun printPdf(
    context: Context,
    pdfFile: File,
    jobName: String,
    pageCount: Int = PrintDocumentInfo.PAGE_COUNT_UNKNOWN,
  ): Boolean {
    if (!pdfFile.exists() || pdfFile.length() <= 0L) return false
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
    val safePageCount = if (pageCount > 0) pageCount else PrintDocumentInfo.PAGE_COUNT_UNKNOWN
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
            PrintDocumentInfo.Builder(pdfFile.name)
              .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
              .setPageCount(safePageCount)
              .build()
          callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
          pages: Array<out PageRange>,
          destination: ParcelFileDescriptor,
          cancellationSignal: CancellationSignal?,
          callback: WriteResultCallback,
        ) {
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
        }
      }

    return try {
      val attributes =
        PrintAttributes.Builder()
          .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
          .build()
      printManager.print(jobName, adapter, attributes)
      true
    } catch (_: Exception) {
      false
    }
  }
}
