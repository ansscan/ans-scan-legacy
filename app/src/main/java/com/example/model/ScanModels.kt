package com.example.model

import androidx.annotation.StringRes
import com.example.R

const val MAX_DOCUMENT_PAGES = 50

enum class MainTab(@param:StringRes val labelRes: Int) {
  HOME(R.string.nav_home),
  FILES(R.string.nav_files),
  TOOLS(R.string.nav_tools),
  ME(R.string.nav_me),
}

enum class OcrEngine(@param:StringRes val labelRes: Int) {
  ON_DEVICE(R.string.ocr_engine_offline),
  ONLINE(R.string.ocr_engine_online);

  companion object {
    fun fromKey(key: String?): OcrEngine =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: ON_DEVICE
  }
}

enum class OcrRange(@param:StringRes val labelRes: Int) {
  CURRENT_PAGE(R.string.ocr_range_current),
  ALL_PAGES(R.string.ocr_range_all),
}

data class OcrPageResult(
  val pageNumber: Int,
  val text: String,
  val lowConfidenceWords: List<String> = emptyList(),
  val meanConfidence: Int? = null,
  val correctedCount: Int = 0,
)

data class OcrRunResult(
  val engine: OcrEngine,
  val pages: List<OcrPageResult>,
  val elapsedMillis: Long,
  val totalCorrectedCount: Int = 0,
) {
  val isEmpty: Boolean
    get() = pages.all { it.text.isBlank() }

  fun toPlainText(pageHeadingFormatter: (Int) -> String): String {
    if (pages.isEmpty()) return ""
    if (pages.size == 1) return pages.first().text.trim()
    return pages.joinToString(separator = "\n\n") { page ->
      val body = page.text.trim()
      if (body.isEmpty()) "${pageHeadingFormatter(page.pageNumber)}\n—"
      else "${pageHeadingFormatter(page.pageNumber)}\n$body"
    }
  }
}

enum class ScanFilter(@param:StringRes val labelRes: Int) {
  ORIGINAL(R.string.filter_original),
  AUTO(R.string.filter_auto),
  BRIGHTEN(R.string.filter_brighten),
  ENHANCE(R.string.filter_enhance),
  COLOR_SCAN(R.string.filter_color_scan),
  GRAYSCALE(R.string.filter_grayscale),
  BLACK_AND_WHITE(R.string.filter_bw),
  WHITEBOARD(R.string.filter_whiteboard);

  companion object {
    fun fromKey(key: String?): ScanFilter =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: ORIGINAL
  }
}

enum class ExportResolution(
  @param:StringRes val labelRes: Int,
  val pdfMaxDimension: Int,
  val jpgMaxDimension: Int,
  val jpgQuality: Int,
) {
  LOW(R.string.saved_defaults_res_low, pdfMaxDimension = 1280, jpgMaxDimension = 1440, jpgQuality = 75),
  STANDARD(R.string.saved_defaults_res_standard, pdfMaxDimension = 1650, jpgMaxDimension = 1920, jpgQuality = 85),
  HIGH(R.string.saved_defaults_res_high, pdfMaxDimension = 2048, jpgMaxDimension = 2400, jpgQuality = 92);

  companion object {
    fun fromKey(key: String?): ExportResolution =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: HIGH
  }
}

enum class DefaultExportFormat(@param:StringRes val labelRes: Int) {
  PDF(R.string.saved_defaults_format_pdf),
  JPG(R.string.saved_defaults_format_jpg);

  companion object {
    fun fromKey(key: String?): DefaultExportFormat =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: PDF
  }
}

enum class PageOrientation(@param:StringRes val labelRes: Int) {
  AUTO(R.string.saved_defaults_orient_auto),
  PORTRAIT(R.string.saved_defaults_orient_portrait),
  LANDSCAPE(R.string.saved_defaults_orient_landscape);

  companion object {
    fun fromKey(key: String?): PageOrientation =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: PORTRAIT
  }
}

enum class StampCorner(@param:StringRes val labelRes: Int) {
  TOP_RIGHT(R.string.stamp_corner_top_right),
  TOP_LEFT(R.string.stamp_corner_top_left),
  BOTTOM_RIGHT(R.string.stamp_corner_bottom_right),
  BOTTOM_LEFT(R.string.stamp_corner_bottom_left),
}

enum class StampSize(@param:StringRes val labelRes: Int, val textSizeFractionOfWidth: Float) {
  SMALL(R.string.stamp_size_small, 0.022f),
  MEDIUM(R.string.stamp_size_medium, 0.030f),
  LARGE(R.string.stamp_size_large, 0.040f),
}

data class BarcodeScanRecord(
  val id: String,
  val value: String,
  val formatLabel: String,
  val scannedAt: Long,
)

enum class SignaturePenColor(
  @param:StringRes val labelRes: Int,
  val argb: Int,
) {
  BLACK(R.string.signature_color_black, 0xFF111827.toInt()),
  BLUE(R.string.signature_color_blue, 0xFF1D4ED8.toInt()),
}

enum class SignatureThickness(
  @param:StringRes val labelRes: Int,
  val strokeWidthDp: Float,
) {
  THIN(R.string.signature_thickness_thin, 2.5f),
  MEDIUM(R.string.signature_thickness_medium, 5f),
  THICK(R.string.signature_thickness_thick, 8.5f),
}

data class SavedSignature(
  val id: String,
  val fileName: String,
  val createdAt: Long,
)

data class ScannedPage(
  val id: String,
  val fileName: String,
  val rotationDegrees: Int = 0,
  val filterOverride: ScanFilter? = null,
  val label: String? = null,
  val originalFileName: String? = null,
  val originalRotationDegrees: Int = 0,
  val preSignatureFileName: String? = null,
  val preSignatureRotationDegrees: Int = 0,
  val preSignatureFilterOverride: ScanFilter? = null,
  val isSigned: Boolean = false,
  val signatureCount: Int = 0,
  val preStampFileName: String? = null,
  val preStampRotationDegrees: Int = 0,
  val preStampFilterOverride: ScanFilter? = null,
  val isDateStamped: Boolean = false,
  val extractedText: String? = null,
  val previousExtractedText: String? = null,
  val ocrSource: OcrEngine? = null,
  val lowConfidenceWords: List<String> = emptyList(),
  val ocrMeanConfidence: Int? = null,
  val preRestoreFileName: String? = null,
  val preRestoreRotationDegrees: Int = 0,
  val preRestoreFilterOverride: ScanFilter? = null,
  val isRestored: Boolean = false,
  val preEraseFileName: String? = null,
  val preEraseRotationDegrees: Int = 0,
  val preEraseFilterOverride: ScanFilter? = null,
  val isSmartErased: Boolean = false,
  val preOverlayFileName: String? = null,
  val preOverlayRotationDegrees: Int = 0,
  val preOverlayFilterOverride: ScanFilter? = null,
  val hasExportOverlay: Boolean = false,
  val preFlattenFileName: String? = null,
  val preFlattenRotationDegrees: Int = 0,
  val preFlattenFilterOverride: ScanFilter? = null,
  val isFlattened: Boolean = false,
  val hasGlareWarning: Boolean = false,
  val preAutoRotateDegrees: Int? = null,
  val preTextStampFileName: String? = null,
  val preTextStampRotationDegrees: Int = 0,
  val preTextStampFilterOverride: ScanFilter? = null,
  val isTextStamped: Boolean = false,
  val noteAnnotation: PageNoteAnnotation? = null,
  val preDewarpFileName: String? = null,
  val preDewarpRotationDegrees: Int = 0,
  val preDewarpFilterOverride: ScanFilter? = null,
  val isDewarped: Boolean = false,
) {
  val hasPreviousExtractedText: Boolean
    get() = previousExtractedText != null

  val hasPreOverlayBackup: Boolean
    get() = !preOverlayFileName.isNullOrBlank()

  val hasOriginalBackup: Boolean
    get() = !originalFileName.isNullOrBlank()

  val hasPreSignatureBackup: Boolean
    get() = !preSignatureFileName.isNullOrBlank()

  val hasPreStampBackup: Boolean
    get() = !preStampFileName.isNullOrBlank()

  val hasPreRestoreBackup: Boolean
    get() = !preRestoreFileName.isNullOrBlank()

  val hasPreEraseBackup: Boolean
    get() = !preEraseFileName.isNullOrBlank()

  val hasPreFlattenBackup: Boolean
    get() = !preFlattenFileName.isNullOrBlank()

  val hasAutoRotateUndo: Boolean
    get() = preAutoRotateDegrees != null

  val hasPreTextStampBackup: Boolean
    get() = !preTextStampFileName.isNullOrBlank()

  val hasPreDewarpBackup: Boolean
    get() = !preDewarpFileName.isNullOrBlank()

  fun effectiveFilter(documentFilter: ScanFilter): ScanFilter = filterOverride ?: documentFilter
}

data class DocumentLock(
  val saltBase64: String,
  val hashBase64: String,
  val iterations: Int = 120_000,
)

data class ScannedDocument(
  val id: String,
  val name: String,
  val folder: String?,
  val createdAt: Long,
  val filter: ScanFilter = ScanFilter.ORIGINAL,
  val ocrEngine: OcrEngine = OcrEngine.ON_DEVICE,
  val pages: List<ScannedPage> = emptyList(),
  val lock: DocumentLock? = null,
  val tags: List<String> = emptyList(),
  val isArchived: Boolean = false,
  val archivedAtEpochMs: Long? = null,
  val archivedByFolder: String? = null,
) {
  val pageCount: Int
    get() = pages.size

  val isLocked: Boolean
    get() = lock != null
}

data class TrashedDocument(
  val document: ScannedDocument,
  val deletedAtEpochMs: Long,
) {
  val daysRemaining: Int
    get() {
      val elapsed = (System.currentTimeMillis() - deletedAtEpochMs).coerceAtLeast(0L)
      val remainingMs = (TRASH_RETENTION_MS - elapsed).coerceAtLeast(0L)
      return ((remainingMs + DAY_MS - 1L) / DAY_MS).toInt().coerceIn(0, TRASH_RETENTION_DAYS)
    }

  companion object {
    const val TRASH_RETENTION_DAYS = 30
    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val TRASH_RETENTION_MS = TRASH_RETENTION_DAYS * DAY_MS
  }
}

data class StorageStats(
  val documentCount: Int = 0,
  val totalPages: Int = 0,
  val libraryBytes: Long = 0L,
  val trashCount: Int = 0,
  val trashBytes: Long = 0L,
  val archivedCount: Int = 0,
  val signaturesCount: Int = 0,
  val signaturesBytes: Long = 0L,
  val exportsBytes: Long = 0L,
) {
  val totalBytes: Long
    get() = libraryBytes + trashBytes + signaturesBytes + exportsBytes
}

sealed interface PendingShare {
  val filePaths: List<String>

  data class Pdf(val filePath: String, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = listOf(filePath)
  }

  data class PdfList(val paths: List<String>, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = paths
  }

  data class Jpegs(val paths: List<String>, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = paths
  }

  data class SingleJpeg(
    val filePath: String,
    val displayName: String,
    val chooserTitleRes: Int? = null,
  ) : PendingShare {
    override val filePaths: List<String>
      get() = listOf(filePath)
  }

  data class TextFile(val filePath: String, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = listOf(filePath)
  }

  data class PlainText(val text: String, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = emptyList()
  }

  data class OfficeDocument(
    val filePath: String,
    val displayName: String,
    val mimeType: String,
  ) : PendingShare {
    override val filePaths: List<String>
      get() = listOf(filePath)
  }

  data class BackupArchive(val filePath: String, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = listOf(filePath)
  }

  data class ZipArchive(val filePath: String, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = listOf(filePath)
  }
}

enum class OfficeExportFormat(
  val extension: String,
  val mimeType: String,
) {
  WORD(
    extension = "docx",
    mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
  ),
  WORD_IMAGES(
    extension = "docx",
    mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
  ),
  EXCEL(
    extension = "xlsx",
    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
  ),
}

enum class SaveAsMode {
  SINGLE_PDF,
  SINGLE_JPG,
  FOLDER_JPGS,
  FOLDER_PDFS,
}

data class SaveAsTreeFile(
  val sourceFilePath: String,
  val fileName: String,
  val mimeType: String,
)

data class SaveAsTreeRequest(
  val files: List<SaveAsTreeFile>,
  val summaryName: String,
)

data class OfficeExportResult(
  val format: OfficeExportFormat,
  val filePath: String,
  val displayName: String,
  val fileSizeBytes: Long,
  val ocrProcessedPages: List<Int>,
  val totalPages: Int,
)

data class LongImageExportResult(
  val filePath: String,
  val displayName: String,
  val widthPx: Int,
  val heightPx: Int,
  val fileSizeBytes: Long,
  val reducedWidthFromDefault: Boolean,
)

enum class SaveAction {
  LIBRARY_ONLY,
  EXPORT_PDF,
  EXPORT_JPG,
  OPEN_SHARE_SHEET,
}

enum class IdCardSide {
  FRONT,
  BACK,
}

enum class ScanLaunchMode {
  NEW_DOCUMENT,
  APPEND_TO_DRAFT,
  ID_CARD_FRONT,
  ID_CARD_BACK,
  WHITEBOARD,
  BOOK_SPREAD,
  RETAKE_PAGE,
}

enum class AfterScanAction(@param:StringRes val labelRes: Int) {
  OPEN_REVIEW(R.string.after_scan_open_review),
  CONTINUE_SCANNING(R.string.after_scan_continue_scanning);

  companion object {
    fun fromKey(key: String?): AfterScanAction =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: OPEN_REVIEW
  }
}

/**
 * Normalized quadrilateral corners in [0f..1f] image coordinate space:
 * top-left, top-right, bottom-right, bottom-left.
 */
data class NormalizedPoint(val x: Float, val y: Float)

data class CropQuad(
  val topLeft: NormalizedPoint = NormalizedPoint(0.05f, 0.05f),
  val topRight: NormalizedPoint = NormalizedPoint(0.95f, 0.05f),
  val bottomRight: NormalizedPoint = NormalizedPoint(0.95f, 0.95f),
  val bottomLeft: NormalizedPoint = NormalizedPoint(0.05f, 0.95f),
) {
  fun asList(): List<NormalizedPoint> = listOf(topLeft, topRight, bottomRight, bottomLeft)

  fun withCorner(index: Int, point: NormalizedPoint): CropQuad {
    val clamped = NormalizedPoint(point.x.coerceIn(0f, 1f), point.y.coerceIn(0f, 1f))
    return when (index) {
      0 -> copy(topLeft = clamped)
      1 -> copy(topRight = clamped)
      2 -> copy(bottomRight = clamped)
      3 -> copy(bottomLeft = clamped)
      else -> this
    }
  }

  companion object {
    val FULL_FRAME =
      CropQuad(
        topLeft = NormalizedPoint(0.03f, 0.03f),
        topRight = NormalizedPoint(0.97f, 0.03f),
        bottomRight = NormalizedPoint(0.97f, 0.97f),
        bottomLeft = NormalizedPoint(0.03f, 0.97f),
      )
  }
}

data class RestoreEnhanceParams(
  val sharpen: Int = 0,
  val denoise: Int = 0,
  val contrast: Int = 0,
) {
  val isZero: Boolean
    get() = sharpen <= 0 && denoise <= 0 && contrast <= 0

  companion object {
    val ZERO = RestoreEnhanceParams(sharpen = 0, denoise = 0, contrast = 0)
    val AUTO_DOCUMENT = RestoreEnhanceParams(sharpen = 40, denoise = 25, contrast = 35)
  }
}

data class EraseStroke(
  val points: List<NormalizedPoint>,
  val brushWidthFraction: Float,
)

enum class TranslateTargetLanguage(
  @param:StringRes val labelRes: Int,
  val apiLanguageName: String,
  val isRtl: Boolean,
) {
  ARABIC(R.string.translate_lang_arabic, "Arabic", true),
  ENGLISH(R.string.translate_lang_english, "English", false),
}

data class TranslatePageResult(
  val pageNumber: Int,
  val originalText: String,
  val translatedText: String,
)

data class TranslateRunResult(
  val targetLanguage: TranslateTargetLanguage,
  val pages: List<TranslatePageResult>,
  val ocrProcessedPages: List<Int>,
  val elapsedMillis: Long,
) {
  val isEmpty: Boolean
    get() = pages.all { it.translatedText.isBlank() }

  fun toOriginalPlainText(pageHeadingFormatter: (Int) -> String): String {
    if (pages.isEmpty()) return ""
    if (pages.size == 1) return pages.first().originalText.trim()
    return pages.joinToString(separator = "\n\n") { p ->
      val body = p.originalText.trim()
      if (body.isEmpty()) "${pageHeadingFormatter(p.pageNumber)}\n—"
      else "${pageHeadingFormatter(p.pageNumber)}\n$body"
    }
  }

  fun toTranslatedPlainText(pageHeadingFormatter: (Int) -> String): String {
    if (pages.isEmpty()) return ""
    if (pages.size == 1) return pages.first().translatedText.trim()
    return pages.joinToString(separator = "\n\n") { p ->
      val body = p.translatedText.trim()
      if (body.isEmpty()) "${pageHeadingFormatter(p.pageNumber)}\n—"
      else "${pageHeadingFormatter(p.pageNumber)}\n$body"
    }
  }
}

// -----------------------------------------------------------------------------
// Official-paper inspector tools (Redaction, Case Bundle, Receipt, Text Stamps)
// -----------------------------------------------------------------------------

data class RedactionBox(
  val id: String,
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
) {
  fun normalized(): RedactionBox {
    val l = left.coerceIn(0f, 1f)
    val r = right.coerceIn(0f, 1f)
    val t = top.coerceIn(0f, 1f)
    val b = bottom.coerceIn(0f, 1f)
    return copy(
      left = minOf(l, r),
      right = maxOf(l, r),
      top = minOf(t, b),
      bottom = maxOf(t, b),
    )
  }

  val width: Float get() = (right - left).coerceAtLeast(0f)
  val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

data class CaseBundleResult(
  val filePath: String,
  val displayName: String,
  val itemCount: Int,
  val indexPageCount: Int,
  val totalPages: Int,
  val fileSizeBytes: Long,
)

enum class ReceiptPlacement(@param:StringRes val labelRes: Int) {
  FIRST_PAGE(R.string.receipt_place_first),
  LAST_PAGE(R.string.receipt_place_last),
}

data class ReceiptRecord(
  val id: String,
  val receiverName: String,
  val receiverTitle: String,
  val dateText: String,
  val docDescription: String,
  val pageCountText: String,
  val signatureFileName: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

enum class TextStampColor(
  @param:StringRes val labelRes: Int,
  val argb: Int,
) {
  RED(R.string.stamp_color_red, 0xFFB91C1C.toInt()),
  BLUE(R.string.stamp_color_blue, 0xFF1D4ED8.toInt()),
  BLACK(R.string.stamp_color_black, 0xFF111827.toInt()),
  GREEN(R.string.stamp_color_green, 0xFF047857.toInt()),
}

data class SavedTextStamp(
  val id: String,
  val name: String,
  val text: String,
  val color: TextStampColor = TextStampColor.RED,
  val createdAt: Long = System.currentTimeMillis(),
)

// ---- Batch: Version Compare, Correspondence Tracker, Inspection Templates ----

sealed interface CompareSource {
  data class LibraryPage(
    val docId: String,
    val docName: String,
    val pageIndex: Int,
    val fileName: String,
    val rotationDegrees: Int,
    val effectiveFilter: ScanFilter,
  ) : CompareSource

  data class GalleryImage(
    val uriString: String,
    val displayName: String,
  ) : CompareSource
}

enum class CompareViewMode(@param:StringRes val labelRes: Int) {
  SIDE_BY_SIDE(R.string.compare_mode_side_by_side),
  SLIDER(R.string.compare_mode_slider),
}

enum class CorrespondenceType(@param:StringRes val labelRes: Int) {
  OUTGOING(R.string.corr_type_outgoing),
  INCOMING(R.string.corr_type_incoming),
}

enum class CorrespondenceStatus(@param:StringRes val labelRes: Int) {
  AWAITING_REPLY(R.string.corr_status_awaiting),
  REPLIED(R.string.corr_status_replied),
  CLOSED(R.string.corr_status_closed),
}

data class CorrespondenceEntry(
  val id: String,
  val type: CorrespondenceType,
  val number: String,
  val dateEpochMs: Long,
  val entity: String,
  val subject: String,
  val attachments: String = "",
  val status: CorrespondenceStatus = CorrespondenceStatus.AWAITING_REPLY,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

enum class InspectionFieldKey(@param:StringRes val labelRes: Int) {
  FACILITY_NAME(R.string.tmpl_field_facility_name),
  ADDRESS(R.string.tmpl_field_address),
  LICENSE_NUMBER(R.string.tmpl_field_license_number),
  DATE(R.string.tmpl_field_date),
  INSPECTOR_NAME(R.string.tmpl_field_inspector_name),
  NOTES(R.string.tmpl_field_notes),
  DECISION(R.string.tmpl_field_decision),
  SIGNATURE(R.string.tmpl_field_signature),
}

data class InspectionTemplate(
  val id: String,
  val name: String,
  val fields: List<InspectionFieldKey>,
  val checklistItems: List<String>,
  val isBuiltIn: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

data class FilledInspectionRecord(
  val id: String,
  val templateId: String,
  val templateName: String,
  val fieldValues: Map<String, String>,
  val checkedItems: List<String>,
  val uncheckedItems: List<String>,
  val signatureFileName: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

// ---- Batch: Auto Naming, Tags, Folder Templates, Archive ----

enum class AutoNamingMode(@param:StringRes val labelRes: Int) {
  BY_TYPE_AND_DATE(R.string.auto_name_mode_type_date),
  BY_FIRST_OCR_LINE(R.string.auto_name_mode_ocr_line),
  BY_ENTITY_AND_NUMBER(R.string.auto_name_mode_entity_number),
  ASK_EVERY_TIME(R.string.auto_name_mode_ask);

  companion object {
    fun fromKey(key: String?): AutoNamingMode =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: BY_TYPE_AND_DATE
  }
}

data class TagInfo(
  val name: String,
  val documentCount: Int,
)

data class FolderTemplate(
  val id: String,
  val name: String,
  val paths: List<String>,
  val createdAt: Long = System.currentTimeMillis(),
)

data class ArchivedFolderEntry(
  val path: String,
  val subPaths: List<String> = emptyList(),
  val archivedAtEpochMs: Long = System.currentTimeMillis(),
) {
  val allPaths: List<String>
    get() = (listOf(path) + subPaths).distinct()
}

// ---- Duplicates («المكرر») ----

enum class DuplicateMatchType(@param:StringRes val labelRes: Int) {
  EXACT_FILE(R.string.duplicates_match_exact),
  PERCEPTUAL_IMAGE(R.string.duplicates_match_perceptual);
}

data class DuplicateGroup(
  val id: String,
  val documents: List<ScannedDocument>,
  val matchType: DuplicateMatchType,
  val wastedBytes: Long,
)

data class DuplicatesScanSummary(
  val groups: List<DuplicateGroup> = emptyList(),
  val duplicateItemsCount: Int = 0,
  val totalWastedBytes: Long = 0L,
  val scannedDocumentsCount: Int = 0,
)

// ---- Folder as ZIP («مجلد كـZIP») ----

data class ZipExportProgressState(
  val isRunning: Boolean = false,
  val currentDoc: Int = 0,
  val totalDocs: Int = 0,
  val currentDocName: String = "",
)

data class ZipExportResult(
  val filePath: String,
  val displayName: String,
  val docCount: Int,
  val fileSizeBytes: Long,
  val skippedLockedCount: Int = 0,
  val savedToDownloads: Boolean = false,
)

// ---- Last Work («آخر شغل») ----

enum class LastWorkAction(@param:StringRes val labelRes: Int) {
  SCAN(R.string.last_work_action_scan),
  EDIT(R.string.last_work_action_edit),
  OCR(R.string.last_work_action_ocr),
  EXPORT(R.string.last_work_action_export);
}

data class LastWorkRecord(
  val docId: String,
  val docName: String,
  val action: LastWorkAction,
  val timestampEpochMs: Long = System.currentTimeMillis(),
  val pageCount: Int = 1,
)

// ---- Note on Page («ملاحظة على الصفحة») ----

enum class NoteFontSize(
  @param:StringRes val labelRes: Int,
  val widthFractionScale: Float,
) {
  SMALL(R.string.page_note_size_small, 0.026f),
  MEDIUM(R.string.page_note_size_medium, 0.036f),
  LARGE(R.string.page_note_size_large, 0.048f);

  companion object {
    fun fromKey(key: String?): NoteFontSize =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: MEDIUM
  }
}

data class PageNoteAnnotation(
  val text: String,
  val centerXFraction: Float = 0.5f,
  val centerYFraction: Float = 0.16f,
  val fontSize: NoteFontSize = NoteFontSize.MEDIUM,
  val hasLightBackground: Boolean = true,
) {
  fun cacheKey(): String =
    "${text.hashCode()}_${(centerXFraction * 1000).toInt()}_${(centerYFraction * 1000).toInt()}_${fontSize.name}_$hasLightBackground"
}

// ---- Compress to Target Size («ضغط لحجم معين») ----

data class CompressPdfProgressState(
  val isRunning: Boolean = false,
  val pass: Int = 0,
  val maxPasses: Int = 4,
  val currentPage: Int = 0,
  val totalPages: Int = 0,
)

data class CompressPdfResult(
  val docId: String,
  val docName: String,
  val targetBytes: Long,
  val actualBytes: Long,
  val filePath: String,
  val displayName: String,
  val reachedTarget: Boolean,
  val pageCount: Int,
  val savedToDownloads: Boolean = false,
)

// ---- Merge & Split («دمج وتقسيم») ----

data class MergeItem(
  val id: String,
  val docId: String,
  val docName: String,
  val pageIndices: List<Int>,
  val isWholeDoc: Boolean,
) {
  val totalPages: Int get() = pageIndices.size
}

enum class SplitMode(@param:StringRes val labelRes: Int) {
  BY_RANGES(R.string.merge_split_mode_ranges),
  EACH_PAGE_ALONE(R.string.merge_split_mode_each_page),
}

data class PageRangeSpec(
  val startPage: Int, // 1-based inclusive
  val endPage: Int,   // 1-based inclusive
) {
  val pageCount: Int get() = (endPage - startPage + 1).coerceAtLeast(0)
}

data class MergeSplitProgressState(
  val isRunning: Boolean = false,
  val isMerge: Boolean = true,
  val currentStep: Int = 0,
  val totalSteps: Int = 0,
)

data class SplitOutputEntry(
  val filePath: String,
  val displayName: String,
  val pageCount: Int,
  val sizeBytes: Long,
)

data class MergeSplitResult(
  val isMerge: Boolean,
  val outputFiles: List<SplitOutputEntry>,
  val totalPages: Int,
  val totalBytes: Long,
  val savedToDownloads: Boolean = false,
)

// ---- Batch Apply («طبّق على الكل») ----

enum class BatchApplyCategory(@param:StringRes val labelRes: Int) {
  FILTER(R.string.batch_apply_cat_filter),
  ROTATE(R.string.batch_apply_cat_rotate),
  COMPRESS(R.string.batch_apply_cat_compress),
}

enum class BatchRotateDirection(
  @param:StringRes val labelRes: Int,
  val deltaDegrees: Int,
) {
  RIGHT_90(R.string.batch_apply_rotate_right_90, 90),
  LEFT_90(R.string.batch_apply_rotate_left_90, -90),
  FLIP_180(R.string.batch_apply_rotate_180, 180),
}

sealed interface BatchApplyOperation {
  data class ApplyFilter(val filter: ScanFilter) : BatchApplyOperation
  data class RotatePages(val direction: BatchRotateDirection) : BatchApplyOperation
  data class CompressToSize(val targetBytes: Long) : BatchApplyOperation
}

data class BatchDocFailure(
  val docId: String,
  val docName: String,
  val reason: String,
)

data class BatchApplyProgressState(
  val isRunning: Boolean = false,
  val doneCount: Int = 0,
  val totalCount: Int = 0,
  val currentDocName: String = "",
  val dismissedToBackground: Boolean = false,
)

data class BatchApplyOutputFile(
  val docId: String,
  val docName: String,
  val filePath: String,
  val displayName: String,
  val sizeBytes: Long,
)

data class BatchApplyResult(
  val successCount: Int,
  val totalCount: Int,
  val operationLabel: String,
  val failures: List<BatchDocFailure>,
  val outputFiles: List<BatchApplyOutputFile> = emptyList(),
  val savedToDownloadsCount: Int = 0,
)

