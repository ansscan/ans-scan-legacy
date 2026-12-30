package com.example.data

import android.content.Context
import com.example.R
import com.example.model.MergeItem
import com.example.model.PageRangeSpec
import com.example.model.ScannedDocument
import com.example.model.SplitMode
import com.example.model.SplitOutputEntry
import com.example.util.ArabicUtils
import java.io.File

/**
 * Handles PDF merging from mixed documents/pages and PDF splitting by page ranges or per-page,
 * leaving all source documents untouched.
 */
object MergeSplitEngine {

  sealed interface RangeParseResult {
    data class Valid(val ranges: List<PageRangeSpec>) : RangeParseResult
    data class Invalid(val errorMessage: String) : RangeParseResult
  }

  fun parsePageRanges(
    rawInput: String,
    maxPages: Int,
    context: Context,
  ): RangeParseResult {
    val latinized =
      ArabicUtils.normalizeDigits(rawInput)
        .replace('،', ',')
        .replace('؛', ',')
        .replace(';', ',')
        .replace('\n', ',')
        .replace('–', '-')
        .replace('—', '-')
        .trim()

    if (latinized.isEmpty()) {
      return RangeParseResult.Invalid(context.getString(R.string.split_ranges_error_empty))
    }

    val tokens = latinized.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (tokens.isEmpty()) {
      return RangeParseResult.Invalid(context.getString(R.string.split_ranges_error_empty))
    }

    val ranges = mutableListOf<PageRangeSpec>()
    for (token in tokens) {
      val cleanToken = token.replace("\\s+".toRegex(), "")
      if (!cleanToken.contains('-')) {
        val single = cleanToken.toIntOrNull()
        if (single == null) {
          return RangeParseResult.Invalid(
            context.getString(R.string.split_ranges_error_syntax, token)
          )
        }
        if (single < 1 || single > maxPages) {
          return RangeParseResult.Invalid(
            context.getString(R.string.split_ranges_error_bounds, maxPages, token)
          )
        }
        ranges.add(PageRangeSpec(single, single))
      } else {
        val parts = cleanToken.split('-')
        if (parts.size != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
          return RangeParseResult.Invalid(
            context.getString(R.string.split_ranges_error_syntax, token)
          )
        }
        val start = parts[0].toIntOrNull()
        val end = parts[1].toIntOrNull()
        if (start == null || end == null) {
          return RangeParseResult.Invalid(
            context.getString(R.string.split_ranges_error_syntax, token)
          )
        }
        if (start < 1 || start > maxPages || end < 1 || end > maxPages) {
          return RangeParseResult.Invalid(
            context.getString(R.string.split_ranges_error_bounds, maxPages, token)
          )
        }
        if (start > end) {
          return RangeParseResult.Invalid(
            context.getString(R.string.split_ranges_error_order, token)
          )
        }
        ranges.add(PageRangeSpec(start, end))
      }
    }

    return RangeParseResult.Valid(ranges)
  }

  fun previewOutputNameForRange(docName: String, range: PageRangeSpec): String {
    val base = ArabicUtils.sanitizeFileName(docName, "document")
    return if (range.startPage == range.endPage) {
      val p = range.startPage.toString().padStart(2, '0')
      "${base}_صفحة_${p}.pdf"
    } else {
      "${base}_${range.startPage}-${range.endPage}.pdf"
    }
  }

  fun mergeItemsToPdf(
    items: List<MergeItem>,
    documentsById: Map<String, ScannedDocument>,
    pageFileProvider: (docId: String, fileName: String) -> File,
    outputFile: File,
    context: Context,
    overlaySettings: ExportOverlaySettings? = null,
    isCancelled: () -> Boolean,
    onProgress: (step: Int, totalSteps: Int) -> Unit,
  ): SplitOutputEntry? {
    val specs = mutableListOf<ExportPageSpec>()
    val skipOverlayIndices = mutableSetOf<Int>()

    for (item in items) {
      val doc = documentsById[item.docId] ?: continue
      for (pageIdx in item.pageIndices) {
        val page = doc.pages.getOrNull(pageIdx) ?: continue
        val file = pageFileProvider(doc.id, page.fileName)
        if (file.exists()) {
          if (page.hasExportOverlay) skipOverlayIndices.add(specs.size)
          specs.add(
            ExportPageSpec(
              file = file,
              rotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(doc.filter),
              noteAnnotation = page.noteAnnotation,
            )
          )
        }
      }
    }

    if (specs.isEmpty() || isCancelled()) return null
    onProgress(1, 1)

    val ok =
      ImageProcessor.exportPdf(
        pageSpecs = specs,
        outputFile = outputFile,
        context = context,
        overlaySettings = overlaySettings,
        skipOverlayIndices = skipOverlayIndices,
      )
    if (!ok || isCancelled() || !outputFile.exists() || outputFile.length() <= 0L) {
      outputFile.delete()
      return null
    }
    val displayName = outputFile.nameWithoutExtension
    return SplitOutputEntry(
      filePath = outputFile.absolutePath,
      displayName = displayName,
      pageCount = specs.size,
      sizeBytes = outputFile.length(),
    )
  }

  fun splitDocumentToPdfs(
    doc: ScannedDocument,
    mode: SplitMode,
    ranges: List<PageRangeSpec>,
    pageFileProvider: (docId: String, fileName: String) -> File,
    outputDir: File,
    context: Context,
    overlaySettings: ExportOverlaySettings? = null,
    isCancelled: () -> Boolean,
    onProgress: (step: Int, totalSteps: Int) -> Unit,
  ): List<SplitOutputEntry> {
    if (doc.pages.isEmpty()) return emptyList()
    val effectiveRanges =
      when (mode) {
        SplitMode.EACH_PAGE_ALONE -> (1..doc.pages.size).map { PageRangeSpec(it, it) }
        SplitMode.BY_RANGES -> ranges
      }
    if (effectiveRanges.isEmpty()) return emptyList()

    if (outputDir.exists()) outputDir.deleteRecursively()
    outputDir.mkdirs()

    val safeBase = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
    val results = mutableListOf<SplitOutputEntry>()

    effectiveRanges.forEachIndexed { index, range ->
      if (isCancelled()) {
        outputDir.deleteRecursively()
        return emptyList()
      }
      onProgress(index + 1, effectiveRanges.size)

      val specs = mutableListOf<ExportPageSpec>()
      val skipIndices = mutableSetOf<Int>()
      for (pageNumber in range.startPage..range.endPage) {
        val page = doc.pages.getOrNull(pageNumber - 1) ?: continue
        val file = pageFileProvider(doc.id, page.fileName)
        if (file.exists()) {
          if (page.hasExportOverlay) skipIndices.add(specs.size)
          specs.add(
            ExportPageSpec(
              file = file,
              rotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(doc.filter),
              noteAnnotation = page.noteAnnotation,
            )
          )
        }
      }
      if (specs.isEmpty()) return@forEachIndexed

      val suffix =
        if (range.startPage == range.endPage) {
          "صفحة_${range.startPage.toString().padStart(2, '0')}"
        } else {
          "${range.startPage}-${range.endPage}"
        }
      val candidateName = "${safeBase}_$suffix"
      var outFile = File(outputDir, "$candidateName.pdf")
      var counter = 2
      while (outFile.exists()) {
        outFile = File(outputDir, "${candidateName}_$counter.pdf")
        counter++
      }

      val ok =
        ImageProcessor.exportPdf(
          pageSpecs = specs,
          outputFile = outFile,
          context = context,
          overlaySettings = overlaySettings,
          skipOverlayIndices = skipIndices,
          totalPagesOverride = specs.size,
          startPageNumber = 1,
        )
      if (!ok || !outFile.exists() || outFile.length() <= 0L) {
        outputDir.deleteRecursively()
        return emptyList()
      }
      results.add(
        SplitOutputEntry(
          filePath = outFile.absolutePath,
          displayName = outFile.nameWithoutExtension,
          pageCount = specs.size,
          sizeBytes = outFile.length(),
        )
      )
    }

    return results
  }
}
