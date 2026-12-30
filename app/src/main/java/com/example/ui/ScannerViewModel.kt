package com.example.ui

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AutoNamingHelper
import com.example.data.AutoNamingPreferences
import com.example.data.BackgroundJobCoordinator
import com.example.data.BackupArchiveManager
import com.example.data.BackupCreateOutcome
import com.example.data.BackupFailureReason
import com.example.data.BackupInspectOutcome
import com.example.data.BackupPreferences
import com.example.data.BackupPreviewSummary
import com.example.data.BackupRestoreMode
import com.example.data.BarcodeHistoryRepository
import com.example.data.BgCompletedEntry
import com.example.data.BgCompletedResult
import com.example.data.BgJobOutcome
import com.example.data.BgJobProgress
import com.example.data.BgJobType
import com.example.data.BiometricPreferences
import com.example.data.BiometricUnlockHelper
import com.example.data.CorrespondenceRepository
import com.example.data.DocumentLockHelper
import com.example.data.DocumentRepository
import com.example.data.DuplicateDetectionHelper
import com.example.data.ExportOverlayPreferences
import com.example.data.ExportOverlaySettings
import com.example.data.FlattenOutcome
import com.example.data.FolderPathHelper
import com.example.data.FolderTemplateRepository
import com.example.data.GeminiOcrEngine
import com.example.data.GeminiTranslateEngine
import com.example.data.ImageProcessor
import com.example.data.InspectionDictionaryPreferences
import com.example.data.InspectionDictionaryProcessor
import com.example.data.InspectionTemplateRepository
import com.example.data.LastWorkStore
import com.example.data.LibraryData
import com.example.data.LongImageBuildOutcome
import com.example.data.LongImageFailureKind
import com.example.data.OcrFailureException
import com.example.data.OcrPreferences
import com.example.data.OfficePageText
import com.example.data.OrientationDetector
import com.example.data.OrientationFixOutcome
import com.example.data.OverlayApplyTarget
import com.example.data.PageDewarpEngine
import com.example.data.PageNoteRenderer
import com.example.data.PdfImportErrorKind
import com.example.data.PdfImportOutcome
import com.example.data.PdfInspectOutcome
import com.example.data.PdfPageImporter
import com.example.data.PdfSizeCompressor
import com.example.data.PrintStartOutcome
import com.example.data.ReceiptRepository
import com.example.data.ScanBehaviorPreferences
import com.example.data.SignatureRepository
import com.example.data.SignatureStroke
import com.example.data.SystemSaveHelper
import com.example.data.TableDetectionEngine
import com.example.data.TesseractOcrEngine
import com.example.data.TextStampRepository
import com.example.data.TranslateFailureException
import com.example.data.VersionCompareComputation
import com.example.model.AfterScanAction
import com.example.model.ArchivedFolderEntry
import com.example.model.AutoNamingMode
import com.example.model.BarcodeScanRecord
import com.example.model.BatchApplyOperation
import com.example.model.BatchApplyOutputFile
import com.example.model.BatchApplyProgressState
import com.example.model.BatchApplyResult
import com.example.model.BatchDocFailure
import com.example.model.BatchRotateDirection
import com.example.model.CaseBundleResult
import com.example.model.CompressPdfProgressState
import com.example.model.CompressPdfResult
import com.example.model.CorrespondenceEntry
import com.example.model.CropQuad
import com.example.model.DefaultExportFormat
import com.example.model.DuplicateGroup
import com.example.model.DuplicatesScanSummary
import com.example.model.EraseStroke
import com.example.model.ExportResolution
import com.example.model.FilledInspectionRecord
import com.example.model.FolderTemplate
import com.example.model.HelpTopicId
import com.example.model.InspectionFieldKey
import com.example.model.InspectionTemplate
import com.example.model.UndoActionEntry
import com.example.model.UndoActionKind
import com.example.model.LastWorkAction
import com.example.model.LastWorkRecord
import com.example.model.LongImageExportResult
import com.example.model.MAX_DOCUMENT_PAGES
import com.example.model.MainTab
import com.example.model.MergeItem
import com.example.model.MergeSplitProgressState
import com.example.model.MergeSplitResult
import com.example.model.OcrEngine
import com.example.model.OcrPageResult
import com.example.model.OcrRange
import com.example.model.OcrRunResult
import com.example.model.OfficeExportFormat
import com.example.model.OfficeExportResult
import com.example.model.PageNoteAnnotation
import com.example.model.PageOrientation
import com.example.model.PageRangeSpec
import com.example.model.PendingShare
import com.example.model.ReceiptPlacement
import com.example.model.ReceiptRecord
import com.example.model.RedactionBox
import com.example.model.RestoreEnhanceParams
import com.example.model.SaveAsMode
import com.example.model.SaveAsTreeFile
import com.example.model.SaveAsTreeRequest
import com.example.model.SavedSignature
import com.example.model.SavedTextStamp
import com.example.model.ScanFilter
import com.example.model.ScannedDocument
import com.example.model.SplitMode
import com.example.model.StampCorner
import com.example.model.StampSize
import com.example.model.StorageStats
import com.example.model.TagInfo
import com.example.model.TextStampColor
import com.example.model.TranslatePageResult
import com.example.model.TranslateRunResult
import com.example.model.TranslateTargetLanguage
import com.example.model.TrashedDocument
import com.example.model.ZipExportProgressState
import com.example.model.ZipExportResult
import com.example.util.ArabicUtils
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AppScreen {
  data object MainTabs : AppScreen
  data class DocumentViewer(val pageIndex: Int = 0) : AppScreen
  data class CropPage(val pageIndex: Int) : AppScreen
  data class RestoreEnhance(val pageIndex: Int) : AppScreen
  data class SmartErase(val pageIndex: Int) : AppScreen
  data class Ocr(val pageIndex: Int) : AppScreen
  data class OcrReview(val pageIndex: Int) : AppScreen
  data class Translate(val pageIndex: Int) : AppScreen
  data object InspectionDictionary : AppScreen
  data class SignaturePad(val pageIndex: Int? = null) : AppScreen
  data class SignaturePlacement(val pageIndex: Int, val signature: SavedSignature) : AppScreen
  data class DateStamp(val pageIndex: Int) : AppScreen
  data object QrResult : AppScreen
  data object IdCardComposer : AppScreen
  data class BookSplit(val spreadDocId: String, val spreadFileName: String) : AppScreen
  data object Backup : AppScreen
  data object Trash : AppScreen
  data class Redaction(val pageIndex: Int = 0) : AppScreen
  data class CaseBundle(val preselectedDocIds: List<String> = emptyList()) : AppScreen
  data class ReceiptOfOriginal(val docId: String? = null) : AppScreen
  data class StampLibrary(val pageIndex: Int? = null) : AppScreen
  data class TextStampPlacement(val pageIndex: Int, val stamp: SavedTextStamp) : AppScreen
  data object VersionCompare : AppScreen
  data object CorrespondenceTracker : AppScreen
  data object InspectionTemplates : AppScreen
  data class TemplateFiller(
    val template: InspectionTemplate,
    val existingRecord: FilledInspectionRecord? = null,
  ) : AppScreen
  data object Tags : AppScreen
  data object FolderTemplates : AppScreen
  data object Archive : AppScreen
  data object Duplicates : AppScreen
  data object MergeSplit : AppScreen
  data class PageNote(val pageIndex: Int = 0) : AppScreen
  data object CameraAutoLaunch : AppScreen
  data object Help : AppScreen
  data class Dewarp(val pageIndex: Int) : AppScreen
  data class TableDetect(val pageIndex: Int) : AppScreen
}

data class BackupUiState(
  val isRunning: Boolean = false,
  val statusText: String = "",
  val progress: Float = 0f,
  val errorText: String? = null,
  val pendingRestoreUri: Uri? = null,
  val restorePasswordError: String? = null,
  val previewSummary: BackupPreviewSummary? = null,
  val lastCreatedFilePath: String? = null,
  val lastCreatedDisplayName: String? = null,
  val lastCreatedSizeBytes: Long = 0L,
  val savedToPublicDownloads: Boolean = false,
)

data class FtsOcrProgressState(
  val isRunning: Boolean = false,
  val currentPage: Int = 0,
  val totalPages: Int = 0,
  val statusMessage: String? = null,
)

data class OcrReviewUiState(
  val isRunningOcr: Boolean = false,
  val errorMessage: String? = null,
  val textSyncVersion: Int = 0,
  val statusMessage: String? = null,
)

data class TableDetectUiState(
  val isScanning: Boolean = false,
  val statusText: String = "",
  val result: TableDetectionEngine.TableDetectionResult? = null,
  val editedTable: TableDetectionEngine.DetectedTable? = null,
  val errorMessage: String? = null,
  val isExporting: Boolean = false,
)

data class OcrUiState(
  val selectedEngine: OcrEngine = OcrEngine.ON_DEVICE,
  val selectedRange: OcrRange = OcrRange.CURRENT_PAGE,
  val isRunning: Boolean = false,
  val currentPage: Int = 0,
  val totalPages: Int = 0,
  val result: OcrRunResult? = null,
  val errorMessage: String? = null,
  val statusMessage: String? = null,
)

data class TranslateUiState(
  val targetLanguage: TranslateTargetLanguage = TranslateTargetLanguage.ENGLISH,
  val selectedRange: OcrRange = OcrRange.CURRENT_PAGE,
  val isRunning: Boolean = false,
  val statusText: String = "",
  val currentPage: Int = 0,
  val totalPages: Int = 0,
  val result: TranslateRunResult? = null,
  val errorMessage: String? = null,
)

data class ActiveDraft(
  val document: ScannedDocument,
  val isNewDocument: Boolean,
  val hasUnsavedChanges: Boolean,
  val hasManualName: Boolean = false,
  val typeHint: String? = null,
)

data class SnackbarEvent(
  val message: String,
  val sharePayload: PendingShare? = null,
  val undoEntryId: String? = null,
)

data class SafSaveRequest(
  val sourceFilePath: String,
  val suggestedFileName: String,
  val mimeType: String,
)

data class PrintPdfRequest(
  val filePath: String,
  val jobName: String,
  val pageCount: Int,
)

data class LongImageProgressState(
  val isRunning: Boolean = false,
  val currentPage: Int = 0,
  val totalPages: Int = 0,
)

data class OfficeExportProgressState(
  val isRunning: Boolean = false,
  val format: OfficeExportFormat = OfficeExportFormat.WORD,
  val statusText: String = "",
  val currentPage: Int = 0,
  val totalPages: Int = 0,
)

data class OrientationFixProgressState(
  val isRunning: Boolean = false,
  val step: Int = 0,
  val totalSteps: Int = 4,
)

data class PdfImportPreviewState(
  val uri: Uri,
  val totalPagesInPdf: Int,
  val willImportCount: Int,
  val targetOpenDocument: Boolean,
)

data class PdfImportProgressState(
  val isRunning: Boolean = false,
  val currentPage: Int = 0,
  val totalPages: Int = 0,
)

data class CaseBundleProgressState(
  val isRunning: Boolean = false,
  val currentDoc: Int = 0,
  val totalDocs: Int = 0,
)

data class LockAttemptState(
  val failedAttempts: Int = 0,
  val lockoutUntilEpochMs: Long = 0L,
)

sealed interface LockPromptState {
  data class SetForDocument(val doc: ScannedDocument) : LockPromptState
  data class SetForBatch(val unlockedCount: Int) : LockPromptState
  data class UnlockToOpen(val doc: ScannedDocument, val initialPageIndex: Int = 0) : LockPromptState
  data class RemoveLock(val doc: ScannedDocument) : LockPromptState
  data class ForgotPassword(val doc: ScannedDocument) : LockPromptState
}

data class SpaceWarningInfo(
  val freeBytes: Long,
  val requiredBytes: Long? = null,
  val onContinue: () -> Unit,
)

data class ScannerAppState(
  val currentTab: MainTab = MainTab.HOME,
  val screen: AppScreen = AppScreen.MainTabs,
  val isLoadingLibrary: Boolean = true,
  val isBusy: Boolean = false,
  val documents: List<ScannedDocument> = emptyList(),
  val folders: List<String> = emptyList(),
  val selectedFolder: String? = null,
  val searchQuery: String = "",
  val isTextSearchMode: Boolean = false,
  val ftsOcrProgress: FtsOcrProgressState = FtsOcrProgressState(),
  val selectedDocIds: Set<String> = emptySet(),
  val activeDraft: ActiveDraft? = null,
  val shareSheetDocument: ScannedDocument? = null,
  val overlaySheetDocument: ScannedDocument? = null,
  val overlaySettings: ExportOverlaySettings = ExportOverlaySettings(),
  val idCardFrontUri: Uri? = null,
  val idCardBackUri: Uri? = null,
  val storageStats: StorageStats = StorageStats(),
  val hasGeminiApiKey: Boolean = false,
  val ocrState: OcrUiState = OcrUiState(),
  val reviewState: OcrReviewUiState = OcrReviewUiState(),
  val dictEnabled: Boolean = true,
  val dictTerms: List<String> = emptyList(),
  val translateState: TranslateUiState = TranslateUiState(),
  val savedSignatures: List<SavedSignature> = emptyList(),
  val longImageProgress: LongImageProgressState = LongImageProgressState(),
  val longImageResult: LongImageExportResult? = null,
  val officeExportProgress: OfficeExportProgressState = OfficeExportProgressState(),
  val officeExportResult: OfficeExportResult? = null,
  val sessionUnlockedDocIds: Set<String> = emptySet(),
  val lockPrompt: LockPromptState? = null,
  val lockErrorText: String? = null,
  val lockBusy: Boolean = false,
  val lockAttempts: Map<String, LockAttemptState> = emptyMap(),
  val barcodeHistory: List<BarcodeScanRecord> = emptyList(),
  val activeBarcodeRecord: BarcodeScanRecord? = null,
  val trashedDocuments: List<TrashedDocument> = emptyList(),
  val lastBackupEpochMs: Long = 0L,
  val biometricEnrolled: Boolean = false,
  val biometricEnabled: Boolean = true,
  val backupState: BackupUiState = BackupUiState(),
  val afterScanAction: AfterScanAction = AfterScanAction.OPEN_REVIEW,
  val showReviewBatchBar: Boolean = false,
  val retakePageIndex: Int? = null,
  val isFlatteningPage: Boolean = false,
  val orientationFixProgress: OrientationFixProgressState = OrientationFixProgressState(),
  val pdfImportPreview: PdfImportPreviewState? = null,
  val pdfImportProgress: PdfImportProgressState = PdfImportProgressState(),
  val savedReceipts: List<ReceiptRecord> = emptyList(),
  val savedTextStamps: List<SavedTextStamp> = emptyList(),
  val caseBundleProgress: CaseBundleProgressState = CaseBundleProgressState(),
  val caseBundleResult: CaseBundleResult? = null,
  val correspondenceEntries: List<CorrespondenceEntry> = emptyList(),
  val inspectionTemplates: List<InspectionTemplate> = emptyList(),
  val filledInspectionRecords: List<FilledInspectionRecord> = emptyList(),
  val archivedFolders: List<ArchivedFolderEntry> = emptyList(),
  val selectedTag: String? = null,
  val autoNamingMode: AutoNamingMode = AutoNamingMode.BY_TYPE_AND_DATE,
  val autoNamingDefaultType: String = AutoNamingPreferences.DEFAULT_TYPE_FALLBACK,
  val folderTemplates: List<FolderTemplate> = emptyList(),
  val duplicateSummary: DuplicatesScanSummary = DuplicatesScanSummary(),
  val isScanningDuplicates: Boolean = false,
  val zipExportProgress: ZipExportProgressState = ZipExportProgressState(),
  val zipExportResult: ZipExportResult? = null,
  val latestWorkRecord: LastWorkRecord? = null,
  val recentWorkList: List<LastWorkRecord> = emptyList(),
  val compressTargetDocument: ScannedDocument? = null,
  val compressProgress: CompressPdfProgressState = CompressPdfProgressState(),
  val compressResult: CompressPdfResult? = null,
  val mergeSplitProgress: MergeSplitProgressState = MergeSplitProgressState(),
  val mergeSplitResult: MergeSplitResult? = null,
  val saveAsTargetDocument: ScannedDocument? = null,
  val saveAsTargetPageIndex: Int = 0,
  val openOnCamera: Boolean = false,
  val defaultFolder: String? = null,
  val cameraDeniedReason: String? = null,
  val bgJobProgress: BgJobProgress? = null,
  val isBgProgressDismissedToBackground: Boolean = false,
  val batchApplyProgress: BatchApplyProgressState = BatchApplyProgressState(),
  val batchApplyResult: BatchApplyResult? = null,
  val defaultFilter: ScanFilter? = null,
  val defaultExportResolution: ExportResolution = ExportResolution.HIGH,
  val defaultExportFormat: DefaultExportFormat = DefaultExportFormat.PDF,
  val defaultCompressBytes: Long? = null,
  val defaultPageOrientation: PageOrientation = PageOrientation.PORTRAIT,
  val spaceWarningInfo: SpaceWarningInfo? = null,
  val undoHistory: List<UndoActionEntry> = emptyList(),
  val inspectionMode: Boolean = false,
  val tableDetectState: TableDetectUiState = TableDetectUiState(),
) {
  fun isEffectivelyLocked(doc: ScannedDocument): Boolean =
    doc.isLocked && doc.id !in sessionUnlockedDocIds

  val isSelectionMode: Boolean
    get() = selectedDocIds.isNotEmpty()

  val activeDocuments: List<ScannedDocument>
    get() = documents.filterNot { it.isArchived }

  val archivedStandaloneDocuments: List<ScannedDocument>
    get() =
      documents
        .filter { it.isArchived && it.archivedByFolder == null }
        .sortedByDescending { it.archivedAtEpochMs ?: it.createdAt }

  val archivedBadgeCount: Int
    get() = archivedFolders.size + archivedStandaloneDocuments.size

  val allTags: List<TagInfo>
    get() {
      val counts = LinkedHashMap<String, Pair<String, Int>>()
      activeDocuments.forEach { doc ->
        val seenInDoc = HashSet<String>()
        doc.tags.forEach { tag ->
          val trimmed = tag.trim()
          if (trimmed.isNotEmpty()) {
            val key = ArabicUtils.normalizeArabic(trimmed)
            if (seenInDoc.add(key)) {
              val prev = counts[key]
              if (prev == null) counts[key] = trimmed to 1
              else counts[key] = prev.first to (prev.second + 1)
            }
          }
        }
      }
      return counts.values
        .map { (name, count) -> TagInfo(name = name, documentCount = count) }
        .sortedWith(compareByDescending<TagInfo> { it.documentCount }.thenBy { it.name })
    }

  val recentDocuments: List<ScannedDocument>
    get() {
      val normalizedQuery = ArabicUtils.normalizeArabic(searchQuery)
      return activeDocuments
        .asSequence()
        .filter { doc ->
          if (normalizedQuery.isEmpty()) true
          else ArabicUtils.normalizeArabic(doc.name).contains(normalizedQuery)
        }
        .sortedByDescending { it.createdAt }
        .take(5)
        .toList()
    }

  val visibleDocuments: List<ScannedDocument>
    get() {
      val normalizedQuery = ArabicUtils.normalizeArabic(searchQuery)
      val normalizedTag = selectedTag?.let { ArabicUtils.normalizeArabic(it) }
      return activeDocuments
        .asSequence()
        .filter { doc ->
          selectedFolder == null || doc.folder == selectedFolder
        }
        .filter { doc ->
          if (normalizedTag.isNullOrEmpty()) true
          else doc.tags.any { ArabicUtils.normalizeArabic(it) == normalizedTag }
        }
        .filter { doc ->
          if (normalizedQuery.isEmpty()) true
          else ArabicUtils.normalizeArabic(doc.name).contains(normalizedQuery)
        }
        .sortedByDescending { it.createdAt }
        .toList()
    }

  val latestDocument: ScannedDocument?
    get() = activeDocuments.maxByOrNull { it.createdAt }
}

class ScannerViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val repository = DocumentRepository(appContext)
  private val signatureRepository = SignatureRepository(appContext)
  private val receiptRepository = ReceiptRepository(appContext)
  private val textStampRepository = TextStampRepository(appContext)
  private val correspondenceRepository = CorrespondenceRepository(appContext)
  private val inspectionTemplateRepository = InspectionTemplateRepository(appContext)
  private val folderTemplateRepository = FolderTemplateRepository(appContext)
  private val autoNamingPreferences = AutoNamingPreferences(appContext)
  private val barcodeHistoryRepository = BarcodeHistoryRepository(appContext)
  private val ocrPreferences = OcrPreferences(appContext)
  private val dictionaryPreferences = InspectionDictionaryPreferences(appContext)
  private val overlayPreferences = ExportOverlayPreferences(appContext)
  private val backupPreferences = BackupPreferences(appContext)
  private val biometricPreferences = BiometricPreferences(appContext)
  private val scanBehaviorPreferences = ScanBehaviorPreferences(appContext)
  private val tesseractEngine = TesseractOcrEngine(appContext)
  private var ocrJob: Job? = null
  private var reviewOcrJob: Job? = null
  private var ftsOcrJob: Job? = null
  private var translateJob: Job? = null
  private var longImageJob: Job? = null
  private var officeExportJob: Job? = null
  private var backupJob: Job? = null
  private var orientationFixJob: Job? = null
  private var pdfImportJob: Job? = null
  private var caseBundleJob: Job? = null
  private val longImageCancelled = AtomicBoolean(false)
  private val backupCancelled = AtomicBoolean(false)
  private val orientationFixCancelled = AtomicBoolean(false)
  private val pdfImportCancelled = AtomicBoolean(false)
  private val caseBundleCancelled = AtomicBoolean(false)
  private val lastWorkStore = LastWorkStore(appContext)
  private var zipExportJob: Job? = null
  private val zipExportCancelled = AtomicBoolean(false)
  private var compressPdfJob: Job? = null
  private val compressPdfCancelled = AtomicBoolean(false)
  private var mergeSplitJob: Job? = null
  private val mergeSplitCancelled = AtomicBoolean(false)
  private var pendingOpenDocId: String? = null
  private var pendingOpenBgJobId: String? = null
  private val initialOpenOnCamera = scanBehaviorPreferences.isOpenOnCameraEnabled()
  private val initialDefaultFolder = scanBehaviorPreferences.getDefaultFolder()
  private val initialInspectionMode = scanBehaviorPreferences.isInspectionModeEnabled()
  private val scannerDefaultsPreferences = com.example.data.ScannerDefaultsPreferences(appContext)
  private var tesseractReleaseJob: Job? = null

  private fun scheduleTesseractRelease() {
    tesseractReleaseJob?.cancel()
    tesseractReleaseJob = viewModelScope.launch {
      kotlinx.coroutines.delay(90_000L)
      withContext(Dispatchers.IO) {
        tesseractEngine.release()
      }
    }
  }

  private fun tesseractPrepMessage(engine: TesseractOcrEngine = tesseractEngine): String {
    return if (engine.isModelDataReady()) {
      appContext.getString(R.string.ocr_preparing_engine)
    } else {
      appContext.getString(R.string.ocr_loading_models_line)
    }
  }

  suspend fun prepareTesseractWithNotice(updateStatus: suspend (String) -> Unit = {}) {
    tesseractReleaseJob?.cancel()
    updateStatus(tesseractPrepMessage(tesseractEngine))
    withContext(Dispatchers.IO) {
      tesseractEngine.prepare()
    }
    scheduleTesseractRelease()
  }

  private fun estimateDocExportBytes(doc: ScannedDocument): Long {
    val files = doc.pages.map { repository.pageFile(doc.id, it.fileName) }
    val targetBytes = _state.value.defaultCompressBytes
    return if (targetBytes != null && targetBytes > 0L) {
      com.example.util.DeviceSpaceHelper.estimateCompressRequiredBytes(files, targetBytes)
    } else {
      com.example.util.DeviceSpaceHelper.estimateExportRequiredBytes(files)
    }
  }

  private fun guardExportSpace(requiredBytes: Long, onProceed: () -> Unit) {
    val free = com.example.util.DeviceSpaceHelper.getFreeSpaceBytes(appContext)
    if (free < requiredBytes) {
      val freeMb = com.example.util.DeviceSpaceHelper.formatMb(free)
      val reqMb = com.example.util.DeviceSpaceHelper.formatMb(requiredBytes)
      emitSnackbar(appContext.getString(R.string.export_space_insufficient, freeMb, reqMb))
      return
    }
    if (com.example.util.DeviceSpaceHelper.isLowSpace(free)) {
      _state.update {
        it.copy(
          spaceWarningInfo = SpaceWarningInfo(
            freeBytes = free,
            requiredBytes = requiredBytes,
            onContinue = {
              _state.update { s -> s.copy(spaceWarningInfo = null) }
              onProceed()
            },
          )
        )
      }
      return
    }
    onProceed()
  }

  private suspend fun exportPdfWithSavedDefaults(
    doc: ScannedDocument,
    overlaySettings: ExportOverlaySettings? = activePdfOverlaySettings(),
    isCancelled: () -> Boolean = { false },
  ): File? {
    val st = _state.value
    val resolution = st.defaultExportResolution
    val orientation = st.defaultPageOrientation
    val targetBytes = st.defaultCompressBytes
    if (targetBytes != null && targetBytes > 0L) {
      val outcome =
        repository.compressDocumentPdfToTarget(
          doc = doc,
          targetBytes = targetBytes,
          overlaySettings = overlaySettings,
          orientation = orientation,
          isCancelled = isCancelled,
          onProgress = { _, _, _, _ -> },
        ) ?: return null
      val actualLabel = PdfSizeCompressor.formatSizeLabel(appContext, outcome.actualBytes)
      val targetLabel = PdfSizeCompressor.formatSizeLabel(appContext, outcome.targetBytes)
      val notice =
        if (outcome.reachedTarget) {
          appContext.getString(R.string.saved_defaults_compress_applied, actualLabel, targetLabel)
        } else {
          appContext.getString(R.string.saved_defaults_compress_unreachable, targetLabel, actualLabel)
        }
      emitSnackbar(notice)
      return File(outcome.filePath).takeIf { it.exists() }
    }
    return repository.exportDocumentPdf(
      doc = doc,
      overlaySettings = overlaySettings,
      resolution = resolution,
      orientation = orientation,
    )
  }

  fun checkSpaceBeforeCapture(onProceed: () -> Unit) {
    val free = com.example.util.DeviceSpaceHelper.getFreeSpaceBytes(appContext)
    if (com.example.util.DeviceSpaceHelper.isLowSpace(free)) {
      _state.update {
        it.copy(
          spaceWarningInfo = SpaceWarningInfo(
            freeBytes = free,
            requiredBytes = null,
            onContinue = {
              _state.update { s -> s.copy(spaceWarningInfo = null) }
              onProceed()
            },
          )
        )
      }
    } else {
      onProceed()
    }
  }

  fun checkSpaceBeforeExport(requiredBytes: Long, onProceed: () -> Unit) {
    guardExportSpace(requiredBytes, onProceed)
  }

  fun dismissSpaceWarning() {
    _state.update { it.copy(spaceWarningInfo = null) }
  }

  fun setSavedDefaultFilter(filter: ScanFilter?) {
    scannerDefaultsPreferences.setDefaultFilter(filter)
    _state.update { it.copy(defaultFilter = filter) }
  }

  fun setSavedDefaultExportResolution(resolution: ExportResolution) {
    scannerDefaultsPreferences.setDefaultExportResolution(resolution)
    _state.update { it.copy(defaultExportResolution = resolution) }
  }

  fun setSavedDefaultExportFormat(format: DefaultExportFormat) {
    scannerDefaultsPreferences.setDefaultExportFormat(format)
    _state.update { it.copy(defaultExportFormat = format) }
  }

  fun setSavedDefaultCompressBytes(bytes: Long?) {
    scannerDefaultsPreferences.setDefaultCompressTargetBytes(bytes)
    _state.update { it.copy(defaultCompressBytes = bytes) }
  }

  fun setSavedDefaultPageOrientation(orientation: PageOrientation) {
    scannerDefaultsPreferences.setDefaultPageOrientation(orientation)
    _state.update { it.copy(defaultPageOrientation = orientation) }
  }

  fun resetSavedDefaults() {
    scannerDefaultsPreferences.resetDefaults()
    _state.update {
      it.copy(
        defaultFilter = null,
        defaultExportResolution = ExportResolution.HIGH,
        defaultExportFormat = DefaultExportFormat.PDF,
        defaultCompressBytes = null,
        defaultPageOrientation = PageOrientation.PORTRAIT,
      )
    }
    emitSnackbar(appContext.getString(R.string.saved_defaults_reset_toast))
  }

  private val _state =
    MutableStateFlow(
      ScannerAppState(
        screen = if (initialOpenOnCamera) AppScreen.CameraAutoLaunch else AppScreen.MainTabs,
        hasGeminiApiKey = ocrPreferences.hasApiKey(),
        dictEnabled = dictionaryPreferences.isEnabled(),
        dictTerms = dictionaryPreferences.getTerms(),
        overlaySettings = overlayPreferences.load(),
        lastBackupEpochMs = backupPreferences.getLastBackupEpochMs(),
        biometricEnrolled = BiometricUnlockHelper.isBiometricEnrolled(appContext),
        biometricEnabled = biometricPreferences.isEnabled(),
        afterScanAction = scanBehaviorPreferences.getAfterScanAction(),
        autoNamingMode = autoNamingPreferences.getMode(),
        autoNamingDefaultType = autoNamingPreferences.getDefaultDocType(),
        openOnCamera = initialOpenOnCamera,
        defaultFolder = initialDefaultFolder,
        defaultFilter = scannerDefaultsPreferences.getDefaultFilter(),
        defaultExportResolution = scannerDefaultsPreferences.getDefaultExportResolution(),
        defaultExportFormat = scannerDefaultsPreferences.getDefaultExportFormat(),
        defaultCompressBytes = scannerDefaultsPreferences.getDefaultCompressTargetBytes(),
        defaultPageOrientation = scannerDefaultsPreferences.getDefaultPageOrientation(),
        bgJobProgress = BackgroundJobCoordinator.activeProgress.value,
        inspectionMode = initialInspectionMode,
      )
    )
  val state: StateFlow<ScannerAppState> = _state.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 6)
  val snackbarEvents: SharedFlow<SnackbarEvent> = _snackbarEvents.asSharedFlow()

  private val _directShareEvents = MutableSharedFlow<PendingShare>(extraBufferCapacity = 4)
  val directShareEvents: SharedFlow<PendingShare> = _directShareEvents.asSharedFlow()

  private val _safSaveEvents = MutableSharedFlow<SafSaveRequest>(extraBufferCapacity = 2)
  val safSaveEvents: SharedFlow<SafSaveRequest> = _safSaveEvents.asSharedFlow()

  private val _saveAsSingleEvents = MutableSharedFlow<SafSaveRequest>(extraBufferCapacity = 4)
  val saveAsSingleEvents: SharedFlow<SafSaveRequest> = _saveAsSingleEvents.asSharedFlow()

  private val _saveAsTreeEvents = MutableSharedFlow<SaveAsTreeRequest>(extraBufferCapacity = 4)
  val saveAsTreeEvents: SharedFlow<SaveAsTreeRequest> = _saveAsTreeEvents.asSharedFlow()

  private val _printPdfEvents = MutableSharedFlow<PrintPdfRequest>(extraBufferCapacity = 2)
  val printPdfEvents: SharedFlow<PrintPdfRequest> = _printPdfEvents.asSharedFlow()

  private val _continueScanEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
  val continueScanEvents: SharedFlow<Unit> = _continueScanEvents.asSharedFlow()

  init {
    PageNoteRenderer.init(appContext)
    viewModelScope.launch {
      BackgroundJobCoordinator.activeProgress.collect { prog ->
        syncBgProgressToState(prog)
      }
    }
    viewModelScope.launch {
      BackgroundJobCoordinator.completedEvents.collect { entry ->
        handleBgCompletedEvent(entry)
      }
    }
    viewModelScope.launch {
      repository.cleanupStaleStaging()
      val (keptTrash, purgedCount) = repository.purgeExpiredTrash()
      val library = repository.loadLibrary()
      val sigs = signatureRepository.loadSignatures()
      val sigBytes = signatureRepository.computeSignaturesBytes()
      val receipts = receiptRepository.loadReceipts()
      val textStamps = textStampRepository.loadStamps()
      val correspondence = correspondenceRepository.loadEntries()
      val inspTemplates = inspectionTemplateRepository.loadTemplates()
      val inspRecords = inspectionTemplateRepository.loadRecords()
      val folderTmpls = folderTemplateRepository.loadTemplates()
      val history = barcodeHistoryRepository.loadHistory()
      val rawRecentWork = lastWorkStore.loadRecentWork()
      val activeDocIds = library.documents.filterNot { it.isArchived }.map { it.id }.toSet()
      val validRecentWork = rawRecentWork.filter { it.docId in activeDocIds }
      val savedDefault = scanBehaviorPreferences.getDefaultFolder()
      val sanitizedDefault =
        if (savedDefault != null && savedDefault !in library.folders) {
          scanBehaviorPreferences.setDefaultFolder(null)
          null
        } else {
          savedDefault
        }
      val stats =
        repository.computeStorageStats(
          documents = library.documents,
          signaturesCount = sigs.size,
          signaturesBytes = sigBytes,
          trashCount = keptTrash.size,
        )
      _state.update {
        it.copy(
          isLoadingLibrary = false,
          documents = library.documents,
          folders = library.folders,
          archivedFolders = library.archivedFolders,
          trashedDocuments = keptTrash,
          savedSignatures = sigs,
          savedReceipts = receipts,
          savedTextStamps = textStamps,
          correspondenceEntries = correspondence,
          inspectionTemplates = inspTemplates,
          filledInspectionRecords = inspRecords,
          folderTemplates = folderTmpls,
          barcodeHistory = history,
          storageStats = stats,
          hasGeminiApiKey = ocrPreferences.hasApiKey(),
          lastBackupEpochMs = backupPreferences.getLastBackupEpochMs(),
          biometricEnrolled = BiometricUnlockHelper.isBiometricEnrolled(appContext),
          biometricEnabled = biometricPreferences.isEnabled(),
          recentWorkList = validRecentWork,
          latestWorkRecord = validRecentWork.firstOrNull(),
          defaultFolder = sanitizedDefault,
        )
      }
      if (savedDefault != null && sanitizedDefault == null) {
        emitSnackbar(appContext.getString(R.string.default_folder_deleted_fallback))
      }
      if (purgedCount > 0) {
        emitSnackbar(appContext.getString(R.string.trash_purged_auto_message, purgedCount))
      }
      pendingOpenDocId?.let { pendingId ->
        pendingOpenDocId = null
        openDocumentById(pendingId)
      }
      pendingOpenBgJobId?.let { pendingJobId ->
        pendingOpenBgJobId = null
        openBackgroundJobResult(pendingJobId)
      }
    }
  }

  override fun onCleared() {
    reviewOcrJob?.cancel()
    ftsOcrJob?.cancel()
    translateJob?.cancel()
    backupCancelled.set(true)
    backupJob?.cancel()
    longImageCancelled.set(true)
    longImageJob?.cancel()
    orientationFixCancelled.set(true)
    orientationFixJob?.cancel()
    pdfImportCancelled.set(true)
    pdfImportJob?.cancel()
    caseBundleCancelled.set(true)
    caseBundleJob?.cancel()
    tesseractReleaseJob?.cancel()
    if (BackgroundJobCoordinator.activeProgress.value == null) {
      tesseractEngine.release()
    }
    super.onCleared()
  }

  fun pageFile(docId: String, fileName: String): File = repository.pageFile(docId, fileName)

  fun trashPageFile(docId: String, fileName: String): File = repository.trashPageFile(docId, fileName)

  fun signatureFile(fileName: String): File = signatureRepository.signatureFile(fileName)

  private suspend fun computeFullStorageStats(
    docs: List<ScannedDocument>,
    trashCountOverride: Int? = null,
    sigsCountOverride: Int? = null,
  ): StorageStats {
    val sigBytes = signatureRepository.computeSignaturesBytes()
    return repository.computeStorageStats(
      documents = docs,
      signaturesCount = sigsCountOverride ?: _state.value.savedSignatures.size,
      signaturesBytes = sigBytes,
      trashCount = trashCountOverride ?: _state.value.trashedDocuments.size,
    )
  }

  fun selectTab(tab: MainTab) {
    _state.update {
      it.copy(
        currentTab = tab,
        selectedDocIds = if (tab != MainTab.FILES) emptySet() else it.selectedDocIds,
        biometricEnrolled =
          if (tab == MainTab.ME) BiometricUnlockHelper.isBiometricEnrolled(appContext)
          else it.biometricEnrolled,
      )
    }
    if (tab == MainTab.ME) {
      refreshStorageStats()
    }
  }

  fun onSearchQueryChange(query: String) {
    _state.update { it.copy(searchQuery = query) }
  }

  fun setTextSearchMode(enabled: Boolean) {
    _state.update { it.copy(isTextSearchMode = enabled) }
  }

  fun openFullTextSearchFromTools() {
    _state.update {
      it.copy(
        currentTab = MainTab.FILES,
        screen = AppScreen.MainTabs,
        isTextSearchMode = true,
        selectedDocIds = emptySet(),
      )
    }
  }

  fun selectFolder(folder: String?) {
    _state.update { it.copy(selectedFolder = folder, selectedDocIds = emptySet()) }
  }

  fun refreshStorageStats() {
    viewModelScope.launch {
      val stats = computeFullStorageStats(_state.value.documents)
      _state.update { it.copy(storageStats = stats) }
    }
  }

  fun clearExports() {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      repository.clearExports()
      val stats = computeFullStorageStats(_state.value.documents)
      _state.update { it.copy(isBusy = false, storageStats = stats) }
      emitSnackbar(appContext.getString(R.string.exports_cleared_message))
    }
  }

  // region Multi-select in Files tab

  fun toggleDocumentSelection(docId: String) {
    _state.update { current ->
      val next =
        if (docId in current.selectedDocIds) current.selectedDocIds - docId
        else current.selectedDocIds + docId
      current.copy(selectedDocIds = next)
    }
  }

  fun selectAllVisibleDocuments() {
    _state.update { current ->
      val visibleIds = current.visibleDocuments.map { it.id }.toSet()
      val next =
        if (current.selectedDocIds.containsAll(visibleIds) && visibleIds.isNotEmpty()) emptySet()
        else visibleIds
      current.copy(selectedDocIds = next)
    }
  }

  fun clearSelection() {
    _state.update { it.copy(selectedDocIds = emptySet()) }
  }

  fun batchDeleteSelected() {
    val ids = _state.value.selectedDocIds
    if (ids.isEmpty()) return
    val selectedDocs = _state.value.documents.filter { it.id in ids }
    if (selectedDocs.any { _state.value.isEffectivelyLocked(it) }) {
      emitLockedBlockedMessage()
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val now = System.currentTimeMillis()
      val newlyTrashed = selectedDocs.map { doc -> repository.moveDocumentToTrash(doc, now) }
      val updatedTrash =
        (newlyTrashed + _state.value.trashedDocuments.filterNot { it.document.id in ids })
          .sortedByDescending { it.deletedAtEpochMs }
      repository.saveTrash(updatedTrash)
      val updatedDocs = _state.value.documents.filterNot { it.id in ids }
      repository.saveLibrary(
        LibraryData(
          documents = updatedDocs,
          folders = _state.value.folders,
          archivedFolders = _state.value.archivedFolders,
        )
      )
      val stats = computeFullStorageStats(updatedDocs, trashCountOverride = updatedTrash.size)
      _state.update {
        it.copy(
          isBusy = false,
          documents = updatedDocs,
          trashedDocuments = updatedTrash,
          selectedDocIds = emptySet(),
          sessionUnlockedDocIds = it.sessionUnlockedDocIds - ids,
          storageStats = stats,
        )
      }
      emitSnackbar(appContext.getString(R.string.batch_deleted_message, ids.size))
    }
  }

  fun batchMoveSelectedToFolder(folderName: String?) {
    val ids = _state.value.selectedDocIds
    if (ids.isEmpty()) return
    val selectedDocs = _state.value.documents.filter { it.id in ids }
    if (selectedDocs.any { _state.value.isEffectivelyLocked(it) }) {
      emitLockedBlockedMessage()
      return
    }
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.id in ids) doc.copy(folder = folderName) else doc
      }
    _state.update { it.copy(documents = updatedDocs, selectedDocIds = emptySet()) }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.batch_moved_message, ids.size))
  }

  fun batchShareSelectedPdfs() {
    val ids = _state.value.selectedDocIds
    val docs = _state.value.documents.filter { it.id in ids }
    if (docs.isEmpty()) return
    if (docs.any { _state.value.isEffectivelyLocked(it) }) {
      emitLockedBlockedMessage()
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val pdfOverlay = activePdfOverlaySettings()
      val pdfPaths =
        docs.mapNotNull { doc ->
          repository.exportDocumentPdf(doc, overlaySettings = pdfOverlay)?.absolutePath
        }
      val stats = computeFullStorageStats(_state.value.documents)
      _state.update { it.copy(isBusy = false, storageStats = stats, selectedDocIds = emptySet()) }
      if (pdfPaths.isEmpty()) {
        emitSnackbar(appContext.getString(R.string.batch_share_empty))
      } else if (pdfPaths.size == 1) {
        _directShareEvents.emit(PendingShare.Pdf(pdfPaths.first(), docs.first().name))
      } else {
        _directShareEvents.emit(PendingShare.PdfList(pdfPaths, appContext.getString(R.string.app_name)))
      }
    }
  }

  // endregion

  // region Folder management

  fun createFolder(rawName: String, parentFolder: String? = null): String? {
    val segment = FolderPathHelper.sanitizeSegment(rawName)
    if (segment.isEmpty()) return appContext.getString(R.string.name_cannot_be_empty)
    val fullPath = FolderPathHelper.join(parentFolder, segment)
    val current = _state.value.folders
    if (current.any { ArabicUtils.normalizeArabic(it) == ArabicUtils.normalizeArabic(fullPath) }) {
      return appContext.getString(R.string.folder_already_exists)
    }
    val updatedFolders =
      if (parentFolder != null && current.none { it == parentFolder }) {
        current + parentFolder + fullPath
      } else {
        current + fullPath
      }
    _state.update {
      it.copy(
        folders = updatedFolders,
        selectedFolder = fullPath,
        currentTab = MainTab.FILES,
      )
    }
    persistLibrary()
    return null
  }

  fun renameFolder(oldName: String, rawNewName: String): String? {
    val newLeaf = FolderPathHelper.sanitizeSegment(rawNewName)
    if (newLeaf.isEmpty()) return appContext.getString(R.string.name_cannot_be_empty)
    val parent = FolderPathHelper.parentOf(oldName)
    val newName = FolderPathHelper.join(parent, newLeaf)
    if (oldName == newName) return null
    val current = _state.value.folders
    if (current.any {
        it != oldName && ArabicUtils.normalizeArabic(it) == ArabicUtils.normalizeArabic(newName)
      }
    ) {
      return appContext.getString(R.string.folder_already_exists)
    }
    val oldPrefix = "$oldName${FolderPathHelper.SEP}"
    val updatedFolders =
      current.map { f ->
        when {
          f == oldName -> newName
          f.startsWith(oldPrefix) -> newName + f.removePrefix(oldName)
          else -> f
        }
      }
    val updatedDocs =
      _state.value.documents.map { doc ->
        val folder = doc.folder
        when {
          folder == oldName -> doc.copy(folder = newName)
          folder != null && folder.startsWith(oldPrefix) ->
            doc.copy(folder = newName + folder.removePrefix(oldName))
          else -> doc
        }
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        val folder = draft.document.folder
        when {
          folder == oldName -> draft.copy(document = draft.document.copy(folder = newName))
          folder != null && folder.startsWith(oldPrefix) ->
            draft.copy(document = draft.document.copy(folder = newName + folder.removePrefix(oldName)))
          else -> draft
        }
      }
    val nextSelected =
      _state.value.selectedFolder?.let { sel ->
        when {
          sel == oldName -> newName
          sel.startsWith(oldPrefix) -> newName + sel.removePrefix(oldName)
          else -> sel
        }
      }
    val nextDefault =
      _state.value.defaultFolder?.let { def ->
        when {
          def == oldName -> newName
          def.startsWith(oldPrefix) -> newName + def.removePrefix(oldName)
          else -> def
        }
      }
    if (nextDefault != _state.value.defaultFolder) {
      scanBehaviorPreferences.setDefaultFolder(nextDefault)
    }
    _state.update {
      it.copy(
        folders = updatedFolders,
        documents = updatedDocs,
        selectedFolder = nextSelected,
        defaultFolder = nextDefault,
        activeDraft = updatedDraft,
      )
    }
    persistLibrary()
    return null
  }

  fun deleteFolder(folderName: String) {
    val updatedFolders =
      _state.value.folders.filterNot { FolderPathHelper.isDescendantOrSelf(it, folderName) }
    val updatedDocs =
      _state.value.documents.map { doc ->
        val f = doc.folder
        if (f != null && FolderPathHelper.isDescendantOrSelf(f, folderName)) doc.copy(folder = null)
        else doc
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        val f = draft.document.folder
        if (f != null && FolderPathHelper.isDescendantOrSelf(f, folderName)) {
          draft.copy(document = draft.document.copy(folder = null))
        } else draft
      }
    val nextSelected =
      _state.value.selectedFolder?.takeUnless { FolderPathHelper.isDescendantOrSelf(it, folderName) }
    val currentDefault = _state.value.defaultFolder
    val defaultWasDeleted =
      currentDefault != null && FolderPathHelper.isDescendantOrSelf(currentDefault, folderName)
    val nextDefault = if (defaultWasDeleted) null else currentDefault
    if (defaultWasDeleted) {
      scanBehaviorPreferences.setDefaultFolder(null)
    }
    _state.update {
      it.copy(
        folders = updatedFolders,
        documents = updatedDocs,
        selectedFolder = nextSelected,
        defaultFolder = nextDefault,
        activeDraft = updatedDraft,
      )
    }
    persistLibrary()
    if (defaultWasDeleted) {
      emitSnackbar(appContext.getString(R.string.default_folder_deleted_fallback))
    } else {
      emitSnackbar(appContext.getString(R.string.folder_deleted_message))
    }
  }

  // endregion

  // region Document library actions

  fun openDocument(doc: ScannedDocument, initialPageIndex: Int = 0) {
    if (_state.value.isEffectivelyLocked(doc)) {
      _state.update {
        it.copy(
          lockPrompt = LockPromptState.UnlockToOpen(doc, initialPageIndex),
          lockErrorText = null,
        )
      }
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = doc, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.DocumentViewer(initialPageIndex.coerceIn(0, (doc.pages.size - 1).coerceAtLeast(0))),
        undoHistory = emptyList(),
      )
    }
  }

  fun ensureUnlockedForAction(doc: ScannedDocument): Boolean {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return false
    }
    return true
  }

  fun renameDocument(docId: String, rawNewName: String) {
    val target = _state.value.documents.firstOrNull { it.id == docId }
    if (target != null && _state.value.isEffectivelyLocked(target)) {
      emitLockedBlockedMessage()
      return
    }
    val newName = rawNewName.trim()
    if (newName.isEmpty()) return
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.id == docId) doc.copy(name = newName) else doc
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        if (draft.document.id == docId) {
          draft.copy(document = draft.document.copy(name = newName))
        } else draft
      }
    val updatedShare =
      _state.value.shareSheetDocument?.let { s ->
        if (s.id == docId) s.copy(name = newName) else s
      }
    lastWorkStore.updateDocName(docId, newName)
    val updatedRecentWork = _state.value.recentWorkList.map {
      if (it.docId == docId) it.copy(docName = newName) else it
    }
    _state.update {
      it.copy(
        documents = updatedDocs,
        activeDraft = updatedDraft,
        shareSheetDocument = updatedShare,
        recentWorkList = updatedRecentWork,
        latestWorkRecord = updatedRecentWork.firstOrNull(),
      )
    }
    persistLibrary()
  }

  fun moveDocumentToFolder(docId: String, folderName: String?) {
    val target = _state.value.documents.firstOrNull { it.id == docId }
    if (target != null && _state.value.isEffectivelyLocked(target)) {
      emitLockedBlockedMessage()
      return
    }
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.id == docId) doc.copy(folder = folderName) else doc
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        if (draft.document.id == docId) {
          draft.copy(document = draft.document.copy(folder = folderName))
        } else draft
      }
    _state.update { it.copy(documents = updatedDocs, activeDraft = updatedDraft) }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.document_moved_message))
  }

  fun deleteDocument(docId: String) {
    val target = _state.value.documents.firstOrNull { it.id == docId }
    if (target != null && _state.value.isEffectivelyLocked(target)) {
      emitLockedBlockedMessage()
      return
    }
    deleteDocumentInternal(docId)
  }

  private fun deleteDocumentInternal(docId: String) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val targetDoc = _state.value.documents.firstOrNull { it.id == docId }
      val updatedDocs = _state.value.documents.filterNot { it.id == docId }
      val updatedTrash =
        if (targetDoc != null) {
          val trashed = repository.moveDocumentToTrash(targetDoc)
          val list =
            (listOf(trashed) + _state.value.trashedDocuments.filterNot { it.document.id == docId })
              .sortedByDescending { it.deletedAtEpochMs }
          repository.saveTrash(list)
          list
        } else {
          repository.deleteDocumentFiles(docId)
          _state.value.trashedDocuments
        }
      repository.saveLibrary(
        LibraryData(
          documents = updatedDocs,
          folders = _state.value.folders,
          archivedFolders = _state.value.archivedFolders,
        )
      )
      val stats = computeFullStorageStats(updatedDocs, trashCountOverride = updatedTrash.size)
      val updatedWork = lastWorkStore.removeDoc(docId)
      _state.update { current ->
        current.copy(
          isBusy = false,
          documents = updatedDocs,
          trashedDocuments = updatedTrash,
          selectedDocIds = current.selectedDocIds - docId,
          sessionUnlockedDocIds = current.sessionUnlockedDocIds - docId,
          lockAttempts = current.lockAttempts - docId,
          storageStats = stats,
          shareSheetDocument =
            if (current.shareSheetDocument?.id == docId) null else current.shareSheetDocument,
          activeDraft = if (current.activeDraft?.document?.id == docId) null else current.activeDraft,
          screen = if (current.activeDraft?.document?.id == docId) AppScreen.MainTabs else current.screen,
          recentWorkList = updatedWork,
          latestWorkRecord = updatedWork.firstOrNull(),
        )
      }
      emitSnackbar(appContext.getString(R.string.document_deleted_message))
    }
  }

  // endregion

  // region Share sheet & Export actions

  fun openShareSheet(doc: ScannedDocument) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    _state.update { it.copy(shareSheetDocument = doc) }
  }

  fun openPdfToolsForLatestDocument() {
    val latest = _state.value.latestDocument
    if (latest == null) {
      emitSnackbar(appContext.getString(R.string.no_documents_for_pdf_tools))
    } else {
      openShareSheet(latest)
    }
  }

  fun dismissShareSheet() {
    _state.update { it.copy(shareSheetDocument = null) }
  }

  fun saveActiveDraftAndOpenShareSheet(buildPdfFirst: Boolean = false, overrideName: String? = null) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (draft.document.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.review_no_pages_title))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val committed = persistActiveDraftInternal(draft, overrideName = overrideName)
      if (buildPdfFirst) {
        repository.exportDocumentPdf(committed, overlaySettings = activePdfOverlaySettings())
      }
      val stats = computeFullStorageStats(_state.value.documents)
      _state.update {
        it.copy(
          isBusy = false,
          storageStats = stats,
          shareSheetDocument = committed,
        )
      }
    }
  }

  fun shareDocumentAsPdf(doc: ScannedDocument) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    guardExportSpace(estimateDocExportBytes(doc)) {
      val overlay = activePdfOverlaySettings()
      if (doc.pageCount >= 2) {
        val jobId = "pdf_share_${UUID.randomUUID()}"
        _state.update { it.copy(shareSheetDocument = null) }
        BackgroundJobCoordinator.startJob(
          context = appContext,
          jobId = jobId,
          type = BgJobType.PDF_EXPORT,
          title = appContext.getString(R.string.bg_notif_pdf_title, doc.name),
          initialDetail = doc.name,
          initialTotal = doc.pageCount,
          initialIndeterminate = true,
        ) { _, isCancelled ->
          val pdfFile = exportPdfWithSavedDefaults(doc, overlaySettings = overlay, isCancelled = isCancelled)
          if (isCancelled()) {
            pdfFile?.delete()
            return@startJob BgJobOutcome.Cancelled
          }
          if (pdfFile != null) {
            recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
            BgJobOutcome.Completed(
              result =
                BgCompletedResult.PdfExportDone(
                  docId = doc.id,
                  docName = doc.name,
                  filePath = pdfFile.absolutePath,
                  savedToDownloads = false,
                  pageCount = doc.pageCount,
                  forShareSheet = true,
                ),
              notifTitle = appContext.getString(R.string.bg_notif_pdf_done_title),
              notifBody = appContext.getString(R.string.bg_notif_pdf_done_body, doc.name),
            )
          } else {
            BgJobOutcome.Failed(appContext.getString(R.string.export_error_generic))
          }
        }
        return@guardExportSpace
      }
      viewModelScope.launch {
        _state.update { it.copy(isBusy = true, shareSheetDocument = null) }
        val pdfFile = exportPdfWithSavedDefaults(doc, overlaySettings = overlay)
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (pdfFile != null) {
          recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
          _directShareEvents.emit(PendingShare.Pdf(pdfFile.absolutePath, doc.name))
        } else {
          emitSnackbar(appContext.getString(R.string.export_error_generic))
        }
      }
    }
  }

  fun shareDocumentAsImages(doc: ScannedDocument) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    guardExportSpace(estimateDocExportBytes(doc)) {
      val resolution = _state.value.defaultExportResolution
      viewModelScope.launch {
        _state.update { it.copy(isBusy = true, shareSheetDocument = null) }
        val files = repository.exportDocumentJpegs(doc, resolution = resolution)
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (files.isNotEmpty()) {
          recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
          _directShareEvents.emit(PendingShare.Jpegs(files.map { it.absolutePath }, doc.name))
        } else {
          emitSnackbar(appContext.getString(R.string.export_error_generic))
        }
      }
    }
  }

  fun shareSinglePageAsJpeg(doc: ScannedDocument, pageIndex: Int = 0) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    val pageFiles = doc.pages.getOrNull(pageIndex)?.let { listOf(repository.pageFile(doc.id, it.fileName)) }.orEmpty()
    val required = com.example.util.DeviceSpaceHelper.estimateExportRequiredBytes(pageFiles)
    guardExportSpace(required) {
      val resolution = _state.value.defaultExportResolution
      viewModelScope.launch {
        _state.update { it.copy(isBusy = true, shareSheetDocument = null) }
        val file = repository.exportSinglePageJpeg(doc, pageIndex, resolution = resolution)
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (file != null) {
          recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
          _directShareEvents.emit(
            PendingShare.SingleJpeg(
              filePath = file.absolutePath,
              displayName = doc.name,
              chooserTitleRes = R.string.share_single_page_jpg_chooser,
            )
          )
        } else {
          emitSnackbar(appContext.getString(R.string.export_error_generic))
        }
      }
    }
  }

  fun exportDocumentSeparatePdfsAndShare(doc: ScannedDocument) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    guardExportSpace(estimateDocExportBytes(doc)) {
      val st = _state.value
      val resolution = st.defaultExportResolution
      val orientation = st.defaultPageOrientation
      viewModelScope.launch {
        _state.update { it.copy(isBusy = true, shareSheetDocument = null) }
        val files =
          repository.exportDocumentSeparatePdfs(
            doc = doc,
            overlaySettings = activePdfOverlaySettings(),
            resolution = resolution,
            orientation = orientation,
          )
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (files.isEmpty()) {
          emitSnackbar(appContext.getString(R.string.export_error_generic))
        } else if (files.size == 1) {
          _directShareEvents.emit(PendingShare.Pdf(files.first().absolutePath, doc.name))
        } else {
          emitSnackbar(
            message = appContext.getString(R.string.separate_pdfs_saved_message, files.size),
            sharePayload = PendingShare.PdfList(files.map { it.absolutePath }, doc.name),
          )
          _directShareEvents.emit(PendingShare.PdfList(files.map { it.absolutePath }, doc.name))
        }
      }
    }
  }

  fun saveDocumentPdfToDownloads(doc: ScannedDocument) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    guardExportSpace(estimateDocExportBytes(doc)) {
      val pdfOverlay = activePdfOverlaySettings()
      val st = _state.value
      val resolution = st.defaultExportResolution
      val orientation = st.defaultPageOrientation
      if (doc.pageCount >= 2) {
        val jobId = "pdf_dl_${UUID.randomUUID()}"
        _state.update { it.copy(shareSheetDocument = null) }
        BackgroundJobCoordinator.startJob(
          context = appContext,
          jobId = jobId,
          type = BgJobType.PDF_EXPORT,
          title = appContext.getString(R.string.bg_notif_pdf_title, doc.name),
          initialDetail = doc.name,
          initialTotal = doc.pageCount,
          initialIndeterminate = true,
        ) { _, isCancelled ->
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pdfFile = exportPdfWithSavedDefaults(doc, overlaySettings = pdfOverlay, isCancelled = isCancelled)
            if (isCancelled()) {
              pdfFile?.delete()
              return@startJob BgJobOutcome.Cancelled
            }
            val displayName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
            val mediaUri = pdfFile?.let { ImageProcessor.savePdfToPublicDownloads(appContext, it, displayName) }
            if (pdfFile != null && mediaUri != null) {
              recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
              BgJobOutcome.Completed(
                result =
                  BgCompletedResult.PdfExportDone(
                    docId = doc.id,
                    docName = doc.name,
                    filePath = pdfFile.absolutePath,
                    savedToDownloads = true,
                    pageCount = doc.pageCount,
                    forShareSheet = false,
                  ),
                notifTitle = appContext.getString(R.string.bg_notif_pdf_done_title),
                notifBody = appContext.getString(R.string.bg_notif_pdf_done_body, doc.name),
              )
            } else {
              BgJobOutcome.Failed(appContext.getString(R.string.saved_to_downloads_error))
            }
          } else {
            val pdfFile = exportPdfWithSavedDefaults(doc, overlaySettings = pdfOverlay, isCancelled = isCancelled)
            if (isCancelled()) {
              pdfFile?.delete()
              return@startJob BgJobOutcome.Cancelled
            }
            if (pdfFile != null) {
              BgJobOutcome.Completed(
                result =
                  BgCompletedResult.PdfExportDone(
                    docId = doc.id,
                    docName = doc.name,
                    filePath = pdfFile.absolutePath,
                    savedToDownloads = false,
                    pageCount = doc.pageCount,
                    forShareSheet = false,
                  ),
                notifTitle = appContext.getString(R.string.bg_notif_pdf_done_title),
                notifBody = appContext.getString(R.string.bg_notif_pdf_done_body, doc.name),
              )
            } else {
              BgJobOutcome.Failed(appContext.getString(R.string.saved_to_downloads_error))
            }
          }
        }
        return@guardExportSpace
      }
      viewModelScope.launch {
        _state.update { it.copy(isBusy = true, shareSheetDocument = null) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val pdfFile = exportPdfWithSavedDefaults(doc, overlaySettings = pdfOverlay)
          val displayName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
          val mediaUri = pdfFile?.let { ImageProcessor.savePdfToPublicDownloads(appContext, it, displayName) }
          val stats = computeFullStorageStats(_state.value.documents)
          _state.update { it.copy(isBusy = false, storageStats = stats) }
          if (pdfFile != null && mediaUri != null) {
            recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
            emitSnackbar(
              message = appContext.getString(R.string.saved_to_downloads_success),
              sharePayload = PendingShare.Pdf(pdfFile.absolutePath, doc.name),
            )
          } else {
            emitSnackbar(appContext.getString(R.string.saved_to_downloads_error))
          }
        } else {
          // Android 7-9: avoid broad storage permission via zero-permission SAF CreateDocument
          val pdfFile =
            repository.exportDocumentPdf(
              doc = doc,
              overlaySettings = pdfOverlay,
              resolution = resolution,
              orientation = orientation,
            )
          val stats = computeFullStorageStats(_state.value.documents)
          _state.update { it.copy(isBusy = false, storageStats = stats) }
          if (pdfFile != null) {
            val safeName = ArabicUtils.sanitizeFileName(doc.name, "document") + ".pdf"
            _safSaveEvents.emit(SafSaveRequest(pdfFile.absolutePath, safeName, "application/pdf"))
          } else {
            emitSnackbar(appContext.getString(R.string.saved_to_downloads_error))
          }
        }
      }
    }
  }

  fun onSafSaveResult(success: Boolean, mimeType: String = "application/pdf") {
    val msgRes =
      when (mimeType) {
        "text/plain" -> if (success) R.string.ocr_txt_saved_downloads else R.string.ocr_txt_save_error
        "image/jpeg" -> if (success) R.string.long_image_saved_downloads else R.string.long_image_save_downloads_error
        OfficeExportFormat.WORD.mimeType ->
          if (success) R.string.office_saved_downloads_word else R.string.office_save_downloads_error
        OfficeExportFormat.EXCEL.mimeType ->
          if (success) R.string.office_saved_downloads_excel else R.string.office_save_downloads_error
        BackupArchiveManager.MIME_TYPE ->
          if (success) R.string.backup_saved_saf_success else R.string.backup_saved_saf_cancelled
        "application/zip" ->
          if (success) R.string.export_zip_saved_downloads else R.string.export_zip_error
        else -> if (success) R.string.saved_to_downloads_success else R.string.saved_to_downloads_error
      }
    emitSnackbar(appContext.getString(msgRes))
  }

  // endregion

  // region Scanning & ID Card composer

  fun openIdCardComposer() {
    _state.update {
      it.copy(
        idCardFrontUri = null,
        idCardBackUri = null,
        screen = AppScreen.IdCardComposer,
      )
    }
  }

  fun closeIdCardComposer() {
    _state.update {
      it.copy(
        idCardFrontUri = null,
        idCardBackUri = null,
        screen = AppScreen.MainTabs,
      )
    }
  }

  fun setIdCardFront(uri: Uri) {
    _state.update { it.copy(idCardFrontUri = uri) }
  }

  fun setIdCardBack(uri: Uri) {
    _state.update { it.copy(idCardBackUri = uri) }
  }

  fun composeAndOpenIdCard() {
    val front = _state.value.idCardFrontUri ?: return
    val back = _state.value.idCardBackUri ?: return
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val docId = UUID.randomUUID().toString()
      val label = appContext.getString(R.string.id_card_page_label)
      val composedPage = repository.composeIdCardToStagedPage(docId, front, back, label)
      if (composedPage == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.id_card_compose_error))
        return@launch
      }
      val now = System.currentTimeMillis()
      val docName =
        "${appContext.getString(R.string.id_card_default_name)} - ${ArabicUtils.formatArabicDate(now)}"
      val doc =
        ScannedDocument(
          id = docId,
          name = docName,
          folder = resolveTargetFolderForNewScan(),
          createdAt = now,
          filter = _state.value.defaultFilter ?: ScanFilter.ORIGINAL,
          pages = listOf(composedPage),
        )
      _state.update {
        it.copy(
          isBusy = false,
          idCardFrontUri = null,
          idCardBackUri = null,
          activeDraft =
            ActiveDraft(
              document = doc,
              isNewDocument = true,
              hasUnsavedChanges = true,
              typeHint = appContext.getString(R.string.id_card_default_name),
            ),
          screen = AppScreen.DocumentViewer(0),
        )
      }
    }
  }

  fun onNewScanCompleted(uris: List<Uri>) {
    if (uris.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.scan_no_pages))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val docId = UUID.randomUUID().toString()
      val pages = repository.importScannedUris(docId, uris.take(MAX_DOCUMENT_PAGES), isStagedDraft = true)
      if (pages.isEmpty()) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.scan_no_pages))
        return@launch
      }
      val now = System.currentTimeMillis()
      val draftDoc =
        ScannedDocument(
          id = docId,
          name = ArabicUtils.defaultDocumentName(appContext, now),
          folder = resolveTargetFolderForNewScan(),
          createdAt = now,
          filter = _state.value.defaultFilter ?: ScanFilter.ORIGINAL,
          pages = pages,
        )
      _state.update {
        it.copy(
          isBusy = false,
          activeDraft = ActiveDraft(document = draftDoc, isNewDocument = true, hasUnsavedChanges = true),
          screen = AppScreen.DocumentViewer(0),
          showReviewBatchBar = true,
          undoHistory = emptyList(),
        )
      }
      if (_state.value.afterScanAction == AfterScanAction.CONTINUE_SCANNING && pages.size < MAX_DOCUMENT_PAGES) {
        _continueScanEvents.tryEmit(Unit)
      }
    }
  }

  fun onWhiteboardScanCompleted(uris: List<Uri>) {
    if (uris.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.scan_no_pages))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val docId = UUID.randomUUID().toString()
      val importedPages =
        repository.importScannedUris(docId, uris.take(MAX_DOCUMENT_PAGES), isStagedDraft = true)
      if (importedPages.isEmpty()) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.scan_no_pages))
        return@launch
      }

      // Check each page honestly: only assign ScanFilter.WHITEBOARD if the pipeline actually improved it
      val skippedPageNumbers = mutableListOf<Int>()
      val processedPages =
        withContext(Dispatchers.IO) {
          importedPages.mapIndexed { idx, page ->
            val file = repository.pageFile(docId, page.fileName)
            val improved = ImageProcessor.canWhiteboardImprove(file)
            if (improved) {
              page.copy(filterOverride = ScanFilter.WHITEBOARD)
            } else {
              skippedPageNumbers.add(idx + 1)
              page.copy(filterOverride = ScanFilter.ORIGINAL)
            }
          }
        }

      val now = System.currentTimeMillis()
      val draftDoc =
        ScannedDocument(
          id = docId,
          name = "${appContext.getString(R.string.tool_whiteboard)} - ${ArabicUtils.formatArabicDate(now)}",
          folder = resolveTargetFolderForNewScan(),
          createdAt = now,
          filter = ScanFilter.ORIGINAL,
          pages = processedPages,
        )
      _state.update {
        it.copy(
          isBusy = false,
          activeDraft =
            ActiveDraft(
              document = draftDoc,
              isNewDocument = true,
              hasUnsavedChanges = true,
              typeHint = appContext.getString(R.string.tool_whiteboard),
            ),
          screen = AppScreen.DocumentViewer(0),
        )
      }

      val message =
        when {
          skippedPageNumbers.isEmpty() ->
            appContext.getString(R.string.whiteboard_applied_all, processedPages.size)
          skippedPageNumbers.size == processedPages.size ->
            appContext.getString(R.string.whiteboard_none_improved)
          else ->
            appContext.getString(
              R.string.whiteboard_partial_skipped,
              skippedPageNumbers.joinToString("، "),
            )
        }
      emitSnackbar(message)
    }
  }

  fun onBookSpreadCaptured(uri: Uri) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val docId = UUID.randomUUID().toString()
      val spreadFile = repository.stageBookSpreadUri(docId, uri)
      if (spreadFile == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.book_split_error))
        return@launch
      }
      _state.update {
        it.copy(
          isBusy = false,
          screen = AppScreen.BookSplit(spreadDocId = docId, spreadFileName = spreadFile.name),
        )
      }
    }
  }

  fun cancelBookSplit(spreadDocId: String) {
    viewModelScope.launch {
      repository.discardStagedDraft(spreadDocId)
      _state.update { it.copy(screen = AppScreen.MainTabs) }
    }
  }

  fun saveBookSplit(
    spreadDocId: String,
    spreadFileName: String,
    splitFraction: Float,
    flatten: Boolean,
  ) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val spreadFile = repository.pageFile(spreadDocId, spreadFileName)
      val now = System.currentTimeMillis()
      val docName =
        "${appContext.getString(R.string.book_default_name)} - ${ArabicUtils.formatArabicDate(now)}"
      val rightLabel = "$docName - ${appContext.getString(R.string.book_right_page_label)}"
      val leftLabel = "$docName - ${appContext.getString(R.string.book_left_page_label)}"
      val splitPair =
        repository.stageBookSplitPages(
          docId = spreadDocId,
          spreadFile = spreadFile,
          splitFraction = splitFraction,
          flatten = flatten,
          rightLabel = rightLabel,
          leftLabel = leftLabel,
        )
      if (splitPair == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.book_split_error))
        return@launch
      }
      val (rightPage, leftPage) = splitPair
      // RTL Arabic reading order: right page first, left page second
      val draftDoc =
        ScannedDocument(
          id = spreadDocId,
          name = docName,
          folder = resolveTargetFolderForNewScan(),
          createdAt = now,
          filter = _state.value.defaultFilter ?: ScanFilter.ORIGINAL,
          pages = listOf(rightPage, leftPage),
        )
      _state.update {
        it.copy(
          isBusy = false,
          activeDraft =
            ActiveDraft(
              document = draftDoc,
              isNewDocument = true,
              hasUnsavedChanges = true,
              typeHint = appContext.getString(R.string.book_default_name),
            ),
          screen = AppScreen.DocumentViewer(0),
        )
      }
      emitSnackbar(appContext.getString(R.string.book_split_saved))
    }
  }

  fun onAppendScanCompleted(uris: List<Uri>) {
    val draft = _state.value.activeDraft ?: return
    if (uris.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.scan_no_pages))
      return
    }
    val remaining = (MAX_DOCUMENT_PAGES - draft.document.pageCount).coerceAtLeast(0)
    if (remaining == 0) {
      emitSnackbar(appContext.getString(R.string.document_limit_reached))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val addedPages = repository.importScannedUris(draft.document.id, uris.take(remaining), isStagedDraft = true)
      if (addedPages.isEmpty()) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.scan_no_pages))
        return@launch
      }
      _state.update { current ->
        val currentDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
        val updatedPages = currentDraft.document.pages + addedPages
        val updatedDoc = currentDraft.document.copy(pages = updatedPages)
        current.copy(
          isBusy = false,
          activeDraft = currentDraft.copy(document = updatedDoc, hasUnsavedChanges = true),
          screen = AppScreen.DocumentViewer(updatedPages.lastIndex),
          showReviewBatchBar = true,
        )
      }
      val updatedCount = _state.value.activeDraft?.document?.pageCount ?: 0
      if (_state.value.afterScanAction == AfterScanAction.CONTINUE_SCANNING && updatedCount < MAX_DOCUMENT_PAGES) {
        _continueScanEvents.tryEmit(Unit)
      }
    }
  }

  fun onScanCancelled(wasAutoContinue: Boolean = false) {
    if (wasAutoContinue && _state.value.activeDraft != null) {
      // User finished rapid batch scanning; stay on review screen with captured pages
      _state.update { it.copy(showReviewBatchBar = true) }
      return
    }
    _state.update { current ->
      val fromAuto = current.screen is AppScreen.CameraAutoLaunch
      current.copy(
        retakePageIndex = null,
        screen = if (fromAuto) AppScreen.MainTabs else current.screen,
        currentTab = if (fromAuto) MainTab.HOME else current.currentTab,
      )
    }
    emitSnackbar(appContext.getString(R.string.scan_cancelled))
  }

  fun onScanError(message: String?) {
    _state.update { current ->
      val fromAuto = current.screen is AppScreen.CameraAutoLaunch
      current.copy(
        screen = if (fromAuto) AppScreen.MainTabs else current.screen,
        currentTab = if (fromAuto) MainTab.HOME else current.currentTab,
      )
    }
    val text =
      if (!message.isNullOrBlank()) {
        appContext.getString(R.string.scan_error_format, message)
      } else {
        appContext.getString(R.string.scan_error_generic)
      }
    emitSnackbar(text)
  }

  fun notifyPageLimitReached() {
    emitSnackbar(appContext.getString(R.string.document_limit_reached))
  }

  // endregion

  // region Active Document Viewer editing

  fun selectViewerPage(index: Int) {
    val draft = _state.value.activeDraft ?: return
    if (index in draft.document.pages.indices) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(index)) }
    }
  }

  fun updateDraftName(rawNewName: String) {
    val newName = rawNewName.trim()
    if (newName.isEmpty()) return
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      val updatedDoc = draft.document.copy(name = newName)
      val updatedDocs =
        if (!draft.isNewDocument) {
          current.documents.map { if (it.id == updatedDoc.id) updatedDoc else it }
        } else current.documents
      current.copy(
        documents = updatedDocs,
        activeDraft =
          draft.copy(
            document = updatedDoc,
            hasUnsavedChanges = true,
            hasManualName = true,
          ),
      )
    }
    if (_state.value.activeDraft?.isNewDocument == false) {
      persistLibrary()
    }
  }

  fun applyFilterToDocument(filter: ScanFilter) {
    val currentDraft = _state.value.activeDraft ?: return
    val prevDoc = currentDraft.document
    val filterLabel = appContext.getString(filter.labelRes)
    val entry =
      UndoActionEntry(
        id = UUID.randomUUID().toString(),
        docId = prevDoc.id,
        kind = UndoActionKind.FILTER_DOCUMENT,
        labelText = appContext.getString(R.string.undo_label_filter_doc, filterLabel),
        previousDocument = prevDoc,
        restorePageIndex = currentViewerPageIndex(),
      )
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      val clearedOverrides = draft.document.pages.map { it.copy(filterOverride = null) }
      current.copy(
        activeDraft =
          draft.copy(
            document = draft.document.copy(filter = filter, pages = clearedOverrides),
            hasUnsavedChanges = true,
          ),
        undoHistory = (listOf(entry) + current.undoHistory.filter { it.docId == prevDoc.id }).take(MAX_UNDO_HISTORY),
      )
    }
    emitSnackbar(
      message = appContext.getString(R.string.undo_msg_filter_doc, filterLabel),
      undoEntryId = entry.id,
    )
  }

  fun applyFilterToPage(pageIndex: Int, filter: ScanFilter?) {
    val currentDraft = _state.value.activeDraft ?: return
    if (pageIndex !in currentDraft.document.pages.indices) return
    val prevDoc = currentDraft.document
    val filterLabel =
      if (filter != null) appContext.getString(filter.labelRes)
      else appContext.getString(R.string.saved_defaults_orient_auto)
    val entry =
      UndoActionEntry(
        id = UUID.randomUUID().toString(),
        docId = prevDoc.id,
        kind = UndoActionKind.FILTER_PAGE,
        labelText = appContext.getString(R.string.undo_label_filter_page, pageIndex + 1, filterLabel),
        previousDocument = prevDoc,
        restorePageIndex = pageIndex,
      )
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      if (pageIndex !in draft.document.pages.indices) return@update current
      val pages =
        draft.document.pages.mapIndexed { idx, page ->
          if (idx == pageIndex) page.copy(filterOverride = filter) else page
        }
      current.copy(
        activeDraft =
          draft.copy(
            document = draft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          ),
        undoHistory = (listOf(entry) + current.undoHistory.filter { it.docId == prevDoc.id }).take(MAX_UNDO_HISTORY),
      )
    }
    val msg =
      if (filter != null) appContext.getString(R.string.undo_msg_filter_page, filterLabel, pageIndex + 1)
      else appContext.getString(R.string.undo_msg_filter_page_default, pageIndex + 1)
    emitSnackbar(message = msg, undoEntryId = entry.id)
  }

  fun rotatePage(pageIndex: Int, deltaDegrees: Int) {
    val currentDraft = _state.value.activeDraft ?: return
    if (pageIndex !in currentDraft.document.pages.indices) return
    val prevDoc = currentDraft.document
    val dirLabel =
      appContext.getString(
        if (deltaDegrees >= 0) R.string.undo_label_rotate_right else R.string.undo_label_rotate_left
      )
    val entry =
      UndoActionEntry(
        id = UUID.randomUUID().toString(),
        docId = prevDoc.id,
        kind = UndoActionKind.ROTATE_PAGE,
        labelText = appContext.getString(R.string.undo_label_rotate_page, pageIndex + 1, dirLabel),
        previousDocument = prevDoc,
        restorePageIndex = pageIndex,
      )
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      if (pageIndex !in draft.document.pages.indices) return@update current
      val pages =
        draft.document.pages.mapIndexed { idx, page ->
          if (idx == pageIndex) {
            page.copy(rotationDegrees = com.example.data.ImageProcessor.normalizeRotation(page.rotationDegrees + deltaDegrees))
          } else page
        }
      current.copy(
        activeDraft =
          draft.copy(
            document = draft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          ),
        undoHistory = (listOf(entry) + current.undoHistory.filter { it.docId == prevDoc.id }).take(MAX_UNDO_HISTORY),
      )
    }
    emitSnackbar(
      message = appContext.getString(R.string.undo_msg_rotate_page, pageIndex + 1),
      undoEntryId = entry.id,
    )
  }

  fun movePage(pageIndex: Int, deltaIndex: Int) {
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      val targetIndex = pageIndex + deltaIndex
      if (pageIndex !in draft.document.pages.indices || targetIndex !in draft.document.pages.indices) {
        return@update current
      }
      val mutable = draft.document.pages.toMutableList()
      val item = mutable.removeAt(pageIndex)
      mutable.add(targetIndex, item)
      current.copy(
        screen = AppScreen.DocumentViewer(targetIndex),
        activeDraft =
          draft.copy(
            document = draft.document.copy(pages = mutable),
            hasUnsavedChanges = true,
          ),
      )
    }
  }

  fun openCropScreen(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (pageIndex in draft.document.pages.indices) {
      _state.update { it.copy(screen = AppScreen.CropPage(pageIndex)) }
    }
  }

  fun closeCropScreen(pageIndex: Int) {
    _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
  }

  fun applyPerspectiveCrop(pageIndex: Int, quad: CropQuad, rotationDegrees: Int) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val croppedFileName =
        repository.saveCroppedPage(
          docId = draft.document.id,
          sourceFileName = targetPage.fileName,
          sourceRotationDegrees = rotationDegrees,
          quad = quad,
        )
      if (croppedFileName == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.crop_error_generic))
        return@launch
      }
      _state.update { current ->
        val currentDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
        val pages =
          currentDraft.document.pages.mapIndexed { idx, p ->
            if (idx == pageIndex) {
              p.copy(
                fileName = croppedFileName,
                rotationDegrees = 0,
                originalFileName = p.originalFileName ?: p.fileName,
                originalRotationDegrees =
                  if (p.hasOriginalBackup) p.originalRotationDegrees else p.rotationDegrees,
                extractedText = null,
              )
            } else p
          }
        current.copy(
          isBusy = false,
          screen = AppScreen.DocumentViewer(pageIndex),
          activeDraft =
            currentDraft.copy(
              document = currentDraft.document.copy(pages = pages),
              hasUnsavedChanges = true,
            ),
        )
      }
      emitSnackbar(appContext.getString(R.string.crop_applied_message))
    }
  }

  fun restoreOriginalPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val backupFileName = targetPage.originalFileName ?: return
    _state.update { current ->
      val currentDraft = current.activeDraft ?: return@update current
      val pages =
        currentDraft.document.pages.mapIndexed { idx, p ->
          if (idx == pageIndex) {
            p.copy(
              fileName = backupFileName,
              rotationDegrees = p.originalRotationDegrees,
              originalFileName = null,
              originalRotationDegrees = 0,
              extractedText = null,
            )
          } else p
        }
      current.copy(
        screen = AppScreen.DocumentViewer(pageIndex),
        activeDraft =
          currentDraft.copy(
            document = currentDraft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          ),
      )
    }
    emitSnackbar(appContext.getString(R.string.crop_restored_message))
  }

  fun deletePage(pageIndex: Int) {
    val currentDraft = _state.value.activeDraft ?: return
    if (pageIndex !in currentDraft.document.pages.indices) return
    val prevDoc = currentDraft.document
    val entry =
      UndoActionEntry(
        id = UUID.randomUUID().toString(),
        docId = prevDoc.id,
        kind = UndoActionKind.DELETE_PAGE,
        labelText = appContext.getString(R.string.undo_label_delete_page, pageIndex + 1),
        previousDocument = prevDoc,
        restorePageIndex = pageIndex,
      )
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      if (pageIndex !in draft.document.pages.indices) return@update current
      val mutable = draft.document.pages.toMutableList()
      mutable.removeAt(pageIndex)
      val nextIndex = pageIndex.coerceAtMost((mutable.size - 1).coerceAtLeast(0))
      current.copy(
        screen = AppScreen.DocumentViewer(nextIndex),
        activeDraft =
          draft.copy(
            document = draft.document.copy(pages = mutable),
            hasUnsavedChanges = true,
          ),
        undoHistory = (listOf(entry) + current.undoHistory.filter { it.docId == prevDoc.id }).take(MAX_UNDO_HISTORY),
      )
    }
    emitSnackbar(
      message = appContext.getString(R.string.undo_msg_delete_page, pageIndex + 1),
      undoEntryId = entry.id,
    )
  }

  fun saveActiveDraftAndExit(overrideName: String? = null) {
    val draft = _state.value.activeDraft ?: return
    viewModelScope.launch {
      if (draft.document.pages.isEmpty()) {
        repository.discardStagedDraft(draft.document.id)
        _state.update {
          it.copy(
            activeDraft = null,
            screen = AppScreen.MainTabs,
            sessionUnlockedDocIds = emptySet(),
            undoHistory = emptyList(),
          )
        }
        return@launch
      }
      _state.update { it.copy(isBusy = true) }
      persistActiveDraftInternal(draft, overrideName = overrideName)
      val stats = computeFullStorageStats(_state.value.documents)
      _state.update {
        it.copy(
          isBusy = false,
          storageStats = stats,
          activeDraft = null,
          screen = AppScreen.MainTabs,
          sessionUnlockedDocIds = emptySet(),
          showReviewBatchBar = false,
          retakePageIndex = null,
          undoHistory = emptyList(),
        )
      }
      emitSnackbar(appContext.getString(R.string.document_saved_message))
    }
  }

  fun discardActiveDraft() {
    val draft = _state.value.activeDraft
    viewModelScope.launch {
      if (draft != null) {
        repository.discardStagedDraft(draft.document.id)
      }
      _state.update {
        it.copy(
          activeDraft = null,
          screen = AppScreen.MainTabs,
          sessionUnlockedDocIds = emptySet(),
          showReviewBatchBar = false,
          retakePageIndex = null,
          undoHistory = emptyList(),
        )
      }
    }
  }

  private suspend fun persistActiveDraftInternal(
    draft: ActiveDraft,
    overrideName: String? = null,
  ): ScannedDocument {
    val currentState = _state.value
    val docToCommit =
      if (draft.isNewDocument) {
        val otherNames =
          currentState.documents
            .filterNot { it.id == draft.document.id }
            .map { it.name }
        val resolvedName =
          when {
            !overrideName.isNullOrBlank() ->
              AutoNamingHelper.ensureUniqueName(overrideName.trim(), otherNames)
            draft.hasManualName ->
              AutoNamingHelper.ensureUniqueName(draft.document.name, otherNames)
            else ->
              AutoNamingHelper.computeResolvedName(
                doc = draft.document,
                mode = currentState.autoNamingMode,
                defaultDocType = currentState.autoNamingDefaultType,
                existingNames = otherNames,
                typeHint = draft.typeHint,
              )
          }
        draft.document.copy(name = resolvedName)
      } else {
        draft.document
      }
    val committed =
      repository.commitDocumentFiles(
        doc = docToCommit,
        isNewDocument = draft.isNewDocument,
      )
    val existing = _state.value.documents
    val updatedDocs =
      if (existing.any { it.id == committed.id }) {
        existing.map { if (it.id == committed.id) committed else it }
      } else {
        listOf(committed) + existing
      }.sortedByDescending { it.createdAt }
    repository.saveLibrary(
      LibraryData(
        documents = updatedDocs,
        folders = _state.value.folders,
        archivedFolders = _state.value.archivedFolders,
      )
    )
    _state.update {
      it.copy(
        documents = updatedDocs,
        activeDraft =
          draft.copy(
            document = committed,
            isNewDocument = false,
            hasUnsavedChanges = false,
            hasManualName = true,
          ),
      )
    }
    val updatedWork =
      lastWorkStore.recordWork(
        docId = committed.id,
        docName = committed.name,
        action = if (draft.isNewDocument) LastWorkAction.SCAN else LastWorkAction.EDIT,
        pageCount = committed.pageCount,
      )
    _state.update {
      it.copy(
        recentWorkList = updatedWork,
        latestWorkRecord = updatedWork.firstOrNull(),
      )
    }
    return committed
  }

  // endregion

  // region OCR & Online API Key settings

  fun saveGeminiApiKey(rawKey: String) {
    val trimmed = rawKey.trim()
    if (trimmed.isEmpty()) return
    ocrPreferences.saveApiKey(trimmed)
    _state.update { it.copy(hasGeminiApiKey = ocrPreferences.hasApiKey()) }
    emitSnackbar(appContext.getString(R.string.online_ocr_key_saved_toast))
  }

  fun deleteGeminiApiKey() {
    ocrPreferences.clearApiKey()
    _state.update { it.copy(hasGeminiApiKey = false) }
    emitSnackbar(appContext.getString(R.string.online_ocr_key_deleted_toast))
  }

  fun openOcrScreen(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (draft.document.pages.isEmpty()) return
    val safeIndex = pageIndex.coerceIn(0, draft.document.pages.lastIndex)
    ocrJob?.cancel()
    _state.update {
      it.copy(
        screen = AppScreen.Ocr(safeIndex),
        hasGeminiApiKey = ocrPreferences.hasApiKey(),
        ocrState = OcrUiState(selectedEngine = draft.document.ocrEngine),
      )
    }
  }

  fun closeOcrScreen(pageIndex: Int) {
    val bgOcrRunning = BackgroundJobCoordinator.activeProgress.value?.type == BgJobType.OCR
    if (bgOcrRunning) {
      _state.update {
        it.copy(
          screen = AppScreen.DocumentViewer(pageIndex),
          isBgProgressDismissedToBackground = true,
        )
      }
      return
    }
    cancelOcrInternal(showToast = false)
    _state.update {
      it.copy(
        screen = AppScreen.DocumentViewer(pageIndex),
        ocrState = it.ocrState.copy(isRunning = false),
      )
    }
  }

  fun continueOcrInBackground(pageIndex: Int) {
    _state.update {
      it.copy(
        screen = AppScreen.DocumentViewer(pageIndex),
        isBgProgressDismissedToBackground = true,
      )
    }
    emitSnackbar(appContext.getString(R.string.bg_ocr_started_background))
  }

  fun openKeySettingsFromOcr() {
    val bgOcrRunning = BackgroundJobCoordinator.activeProgress.value?.type == BgJobType.OCR
    if (!bgOcrRunning) {
      cancelOcrInternal(showToast = false)
    }
    _state.update {
      it.copy(
        currentTab = MainTab.ME,
        screen = AppScreen.MainTabs,
        isBgProgressDismissedToBackground = bgOcrRunning,
        ocrState = if (bgOcrRunning) it.ocrState else it.ocrState.copy(isRunning = false),
      )
    }
    refreshStorageStats()
  }

  fun setOcrEngine(engine: OcrEngine) {
    _state.update { current ->
      val draft = current.activeDraft
      val updatedDraft =
        draft?.copy(
          document = draft.document.copy(ocrEngine = engine),
          hasUnsavedChanges = if (draft.isNewDocument) draft.hasUnsavedChanges else draft.hasUnsavedChanges,
        )
      val updatedDocs =
        if (draft != null && !draft.isNewDocument) {
          current.documents.map { if (it.id == draft.document.id) it.copy(ocrEngine = engine) else it }
        } else {
          current.documents
        }
      current.copy(
        documents = updatedDocs,
        activeDraft = updatedDraft,
        ocrState = current.ocrState.copy(selectedEngine = engine, errorMessage = null),
      )
    }
    if (_state.value.activeDraft?.isNewDocument == false) {
      persistLibrary()
    }
  }

  fun setOcrRange(range: OcrRange) {
    _state.update {
      it.copy(ocrState = it.ocrState.copy(selectedRange = range, errorMessage = null))
    }
  }

  fun startOcr(currentPageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val doc = draft.document
    if (doc.pages.isEmpty()) return

    val ocrCfg = _state.value.ocrState
    val engine = ocrCfg.selectedEngine
    val apiKey = if (engine == OcrEngine.ONLINE) ocrPreferences.getApiKey().orEmpty() else ""
    if (engine == OcrEngine.ONLINE && apiKey.isEmpty()) {
      _state.update {
        it.copy(
          hasGeminiApiKey = false,
          ocrState =
            it.ocrState.copy(
              errorMessage = appContext.getString(R.string.ocr_online_key_missing),
            ),
        )
      }
      return
    }

    val targetIndices =
      if (ocrCfg.selectedRange == OcrRange.CURRENT_PAGE) {
        listOf(currentPageIndex.coerceIn(0, doc.pages.lastIndex))
      } else {
        doc.pages.indices.toList()
      }

    val bgEngine = if (engine == OcrEngine.ON_DEVICE) TesseractOcrEngine(appContext) else null
    val jobId = "ocr_${UUID.randomUUID()}"
    val notifTitle = appContext.getString(R.string.bg_notif_ocr_title, doc.name)
    val initialDetail =
      if (engine == OcrEngine.ON_DEVICE) tesseractPrepMessage(bgEngine!!)
      else appContext.getString(R.string.ocr_progress_format, 1, targetIndices.size)

    _state.update {
      it.copy(
        isBgProgressDismissedToBackground = false,
        ocrState =
          it.ocrState.copy(
            isRunning = true,
            currentPage = if (engine == OcrEngine.ON_DEVICE) 0 else 1,
            totalPages = targetIndices.size,
            result = null,
            errorMessage = null,
            statusMessage = if (engine == OcrEngine.ON_DEVICE) initialDetail else null,
          ),
      )
    }

    BackgroundJobCoordinator.startJob(
      context = appContext,
      jobId = jobId,
      type = BgJobType.OCR,
      title = notifTitle,
      initialDetail = initialDetail,
      initialTotal = targetIndices.size,
      initialIndeterminate = engine == OcrEngine.ON_DEVICE,
      onCancelHook = { bgEngine?.cancel() },
    ) { reporter, isCancelled ->
      val startTime = System.currentTimeMillis()
      val pageResults = mutableListOf<OcrPageResult>()
      try {
        if (bgEngine != null) {
          bgEngine.prepare()
        }

        targetIndices.forEachIndexed { pos, idx ->
          if (isCancelled()) return@startJob BgJobOutcome.Cancelled
          val page = doc.pages[idx]
          val file = repository.pageFile(doc.id, page.fileName)
          val detail = appContext.getString(R.string.ocr_progress_format, pos + 1, targetIndices.size)
          reporter.update(detail, pos + 1, targetIndices.size, false)
          _state.update {
            it.copy(
              ocrState = it.ocrState.copy(currentPage = pos + 1, totalPages = targetIndices.size),
            )
          }
          val bitmap =
            ImageProcessor.loadProcessedBitmap(
              file = file,
              rotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(doc.filter),
              maxDimension = 2200,
              useCache = false,
            ) ?: throw OcrFailureException(appContext.getString(R.string.ocr_error_bitmap_load))

          val pageResult =
            try {
              when (engine) {
                OcrEngine.ON_DEVICE -> {
                  val processed = runOnDeviceOcrWithDictionary(bitmap, bgEngine!!)
                  OcrPageResult(
                    pageNumber = idx + 1,
                    text = processed.text,
                    lowConfidenceWords = processed.lowConfidenceWords,
                    meanConfidence = processed.meanConfidence,
                    correctedCount = processed.correctedCount,
                  )
                }
                OcrEngine.ONLINE -> {
                  val onlineText = GeminiOcrEngine.extractText(appContext, apiKey, bitmap).trim()
                  OcrPageResult(pageNumber = idx + 1, text = onlineText)
                }
              }
            } finally {
              bitmap.recycle()
            }
          if (isCancelled()) return@startJob BgJobOutcome.Cancelled
          pageResults.add(pageResult)
        }

        val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
        val totalCorrected = pageResults.sumOf { it.correctedCount }
        val resultByPageNumber = pageResults.associateBy { it.pageNumber }
        val runResult =
          OcrRunResult(
            engine = engine,
            pages = pageResults,
            elapsedMillis = elapsed,
            totalCorrectedCount = totalCorrected,
          )

        // Update state AND persist to disk directly even if user left OcrScreen
        var shouldSaveRepo = false
        _state.update { current ->
          val currentDraft = current.activeDraft
          val updatedDraft =
            if (currentDraft != null && currentDraft.document.id == doc.id) {
              val updatedPages =
                currentDraft.document.pages.mapIndexed { idx, p ->
                  val fresh = resultByPageNumber[idx + 1]
                  if (fresh != null) {
                    p.copy(
                      extractedText = fresh.text.trim().takeIf { it.isNotBlank() },
                      ocrSource = engine,
                      lowConfidenceWords =
                        if (engine == OcrEngine.ON_DEVICE) fresh.lowConfidenceWords else emptyList(),
                      ocrMeanConfidence =
                        if (engine == OcrEngine.ON_DEVICE) fresh.meanConfidence else null,
                    )
                  } else p
                }
              currentDraft.copy(document = currentDraft.document.copy(pages = updatedPages))
            } else currentDraft

          val updatedDocs =
            current.documents.map { d ->
              if (d.id == doc.id) {
                shouldSaveRepo = true
                d.copy(
                  pages =
                    d.pages.mapIndexed { idx, p ->
                      val fresh = resultByPageNumber[idx + 1]
                      if (fresh != null) {
                        p.copy(
                          extractedText = fresh.text.trim().takeIf { it.isNotBlank() },
                          ocrSource = engine,
                          lowConfidenceWords =
                            if (engine == OcrEngine.ON_DEVICE) fresh.lowConfidenceWords else emptyList(),
                          ocrMeanConfidence =
                            if (engine == OcrEngine.ON_DEVICE) fresh.meanConfidence else null,
                        )
                      } else p
                    }
                )
              } else d
            }

          current.copy(
            documents = updatedDocs,
            activeDraft = updatedDraft,
          )
        }

        if (shouldSaveRepo) {
          val lib = repository.loadLibrary()
          val refreshedDocs =
            lib.documents.map { d ->
              if (d.id == doc.id) {
                d.copy(
                  pages =
                    d.pages.mapIndexed { idx, p ->
                      val fresh = resultByPageNumber[idx + 1]
                      if (fresh != null) {
                        p.copy(
                          extractedText = fresh.text.trim().takeIf { it.isNotBlank() },
                          ocrSource = engine,
                          lowConfidenceWords =
                            if (engine == OcrEngine.ON_DEVICE) fresh.lowConfidenceWords else emptyList(),
                          ocrMeanConfidence =
                            if (engine == OcrEngine.ON_DEVICE) fresh.meanConfidence else null,
                        )
                      } else p
                    }
                )
              } else d
            }
          repository.saveLibrary(lib.copy(documents = refreshedDocs))
          recordLastWork(doc.id, doc.name, LastWorkAction.OCR, doc.pageCount)
        }

        BgJobOutcome.Completed(
          result = BgCompletedResult.OcrDone(doc.id, currentPageIndex, runResult),
          notifTitle = appContext.getString(R.string.bg_notif_ocr_done_title),
          notifBody = appContext.getString(R.string.bg_notif_ocr_done_body, doc.name),
        )
      } catch (_: CancellationException) {
        BgJobOutcome.Cancelled
      } catch (e: OcrFailureException) {
        BgJobOutcome.Failed(e.userMessage)
      } catch (_: Throwable) {
        BgJobOutcome.Failed(appContext.getString(R.string.ocr_error_generic))
      } finally {
        bgEngine?.release()
      }
    }
  }

  fun cancelOcr() {
    cancelOcrInternal(showToast = true)
  }

  private fun cancelOcrInternal(showToast: Boolean) {
    val active = BackgroundJobCoordinator.activeProgress.value
    val wasRunning = active?.type == BgJobType.OCR || _state.value.ocrState.isRunning
    if (active?.type == BgJobType.OCR) {
      BackgroundJobCoordinator.cancelActiveJob(appContext)
    } else {
      tesseractEngine.cancel()
      ocrJob?.cancel()
      ocrJob = null
    }
    if (wasRunning) {
      _state.update { it.copy(ocrState = it.ocrState.copy(isRunning = false)) }
      if (showToast) {
        emitSnackbar(appContext.getString(R.string.ocr_cancelled_message))
      }
    }
  }

  fun shareOcrPlainText(text: String) {
    if (text.isBlank()) return
    val docName = _state.value.activeDraft?.document?.name ?: appContext.getString(R.string.app_name)
    viewModelScope.launch {
      _directShareEvents.emit(PendingShare.PlainText(text = text, displayName = docName))
    }
  }

  fun saveOcrTextFile(text: String) {
    if (text.isBlank()) return
    val docName = _state.value.activeDraft?.document?.name ?: appContext.getString(R.string.app_name)
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val txtFile = repository.saveOcrTextFile(docName, text)
      val stats = computeFullStorageStats(_state.value.documents)
      _state.update { it.copy(isBusy = false, storageStats = stats) }
      if (txtFile != null) {
        emitSnackbar(
          message = appContext.getString(R.string.ocr_txt_saved_message),
          sharePayload = PendingShare.TextFile(txtFile.absolutePath, docName),
        )
      } else {
        emitSnackbar(appContext.getString(R.string.ocr_txt_save_error))
      }
    }
  }

  fun saveOcrTextToDownloads(text: String) {
    if (text.isBlank()) return
    val docName = _state.value.activeDraft?.document?.name ?: appContext.getString(R.string.app_name)
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val result = repository.saveTextToDownloads(docName, text)
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (result != null && result.second != null) {
          emitSnackbar(
            message = appContext.getString(R.string.ocr_txt_saved_downloads),
            sharePayload = PendingShare.TextFile(result.first.absolutePath, docName),
          )
        } else {
          emitSnackbar(appContext.getString(R.string.ocr_txt_save_error))
        }
      } else {
        val txtFile = repository.saveOcrTextFile(docName, text)
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (txtFile != null) {
          val safeName = ArabicUtils.sanitizeFileName(docName, "document") + "_text.txt"
          _safSaveEvents.emit(SafSaveRequest(txtFile.absolutePath, safeName, "text/plain"))
        } else {
          emitSnackbar(appContext.getString(R.string.ocr_txt_save_error))
        }
      }
    }
  }

  fun notifyTextCopied() {
    emitSnackbar(appContext.getString(R.string.ocr_copied_message))
  }

  // endregion

  // region Signatures (draw, save up to 10, place, bake, undo)

  fun openSignaturePadFromLibrary() {
    _state.update { it.copy(screen = AppScreen.SignaturePad(pageIndex = null)) }
  }

  fun openSignaturePadForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (pageIndex in draft.document.pages.indices) {
      _state.update { it.copy(screen = AppScreen.SignaturePad(pageIndex = pageIndex)) }
    }
  }

  fun openSignaturePadForLatestDocument() {
    val latest = _state.value.latestDocument ?: return
    if (_state.value.isEffectivelyLocked(latest)) {
      emitLockedBlockedMessage()
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = latest, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.SignaturePad(pageIndex = 0),
      )
    }
  }

  fun closeSignaturePad(pageIndex: Int?) {
    if (pageIndex != null && _state.value.activeDraft != null) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
    } else {
      _state.update { it.copy(screen = AppScreen.MainTabs) }
      refreshStorageStats()
    }
  }

  fun saveSignatureAndMaybePlace(
    pageIndex: Int?,
    strokes: List<SignatureStroke>,
    canvasWidthPx: Int,
    canvasHeightPx: Int,
  ) {
    if (strokes.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.signature_draw_empty_error))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val saved = signatureRepository.saveSignatureFromStrokes(strokes, canvasWidthPx, canvasHeightPx)
      val updatedList = signatureRepository.loadSignatures()
      val sigBytes = signatureRepository.computeSignaturesBytes()
      val stats = repository.computeStorageStats(_state.value.documents, updatedList.size, sigBytes)
      if (saved == null) {
        _state.update { it.copy(isBusy = false, savedSignatures = updatedList, storageStats = stats) }
        emitSnackbar(appContext.getString(R.string.signature_save_error))
        return@launch
      }
      _state.update { current ->
        val nextScreen =
          if (pageIndex != null && current.activeDraft != null) {
            AppScreen.SignaturePlacement(pageIndex, saved)
          } else {
            current.screen
          }
        current.copy(
          isBusy = false,
          savedSignatures = updatedList,
          storageStats = stats,
          screen = nextScreen,
        )
      }
      emitSnackbar(appContext.getString(R.string.signature_saved_message))
    }
  }

  fun selectSavedSignature(pageIndex: Int?, signature: SavedSignature) {
    val active = _state.value.activeDraft
    if (pageIndex != null && active != null && pageIndex in active.document.pages.indices) {
      if (_state.value.isEffectivelyLocked(active.document)) {
        emitLockedBlockedMessage()
        return
      }
      _state.update { it.copy(screen = AppScreen.SignaturePlacement(pageIndex, signature)) }
      return
    }
    val latest = _state.value.latestDocument
    if (latest != null && latest.pages.isNotEmpty()) {
      if (_state.value.isEffectivelyLocked(latest)) {
        emitLockedBlockedMessage()
        return
      }
      _state.update {
        it.copy(
          activeDraft = ActiveDraft(document = latest, isNewDocument = false, hasUnsavedChanges = false),
          screen = AppScreen.SignaturePlacement(0, signature),
        )
      }
    }
  }

  fun deleteSavedSignature(signatureId: String) {
    viewModelScope.launch {
      val updatedList = signatureRepository.deleteSignature(signatureId)
      val sigBytes = signatureRepository.computeSignaturesBytes()
      val stats = repository.computeStorageStats(_state.value.documents, updatedList.size, sigBytes)
      _state.update { it.copy(savedSignatures = updatedList, storageStats = stats) }
      emitSnackbar(appContext.getString(R.string.signature_deleted_message))
    }
  }

  fun cancelSignaturePlacement(pageIndex: Int) {
    _state.update { it.copy(screen = AppScreen.SignaturePad(pageIndex = pageIndex)) }
  }

  fun applySignatureToPage(
    pageIndex: Int,
    signature: SavedSignature,
    centerXFraction: Float,
    centerYFraction: Float,
    widthFraction: Float,
    signatureRotationDegrees: Float,
  ) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val sigFile = signatureRepository.signatureFile(signature.fileName)
    if (!sigFile.exists()) {
      emitSnackbar(appContext.getString(R.string.signature_apply_error))
      return
    }

    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val signedFileName =
        repository.saveSignedPage(
          docId = draft.document.id,
          sourceFileName = targetPage.fileName,
          sourceRotationDegrees = targetPage.rotationDegrees,
          effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
          signaturePngFile = sigFile,
          centerXFraction = centerXFraction,
          centerYFraction = centerYFraction,
          widthFraction = widthFraction,
          signatureRotationDegrees = signatureRotationDegrees,
        )
      if (signedFileName == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.signature_apply_error))
        return@launch
      }

      _state.update { current ->
        val currentDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
        val pages =
          currentDraft.document.pages.mapIndexed { idx, p ->
            if (idx == pageIndex) {
              p.copy(
                fileName = signedFileName,
                rotationDegrees = 0,
                filterOverride = ScanFilter.ORIGINAL,
                preSignatureFileName = p.preSignatureFileName ?: p.fileName,
                preSignatureRotationDegrees =
                  if (p.hasPreSignatureBackup) p.preSignatureRotationDegrees else p.rotationDegrees,
                preSignatureFilterOverride =
                  if (p.hasPreSignatureBackup) p.preSignatureFilterOverride else p.filterOverride,
                isSigned = true,
                signatureCount = p.signatureCount + 1,
              )
            } else p
          }
        current.copy(
          isBusy = false,
          screen = AppScreen.DocumentViewer(pageIndex),
          activeDraft =
            currentDraft.copy(
              document = currentDraft.document.copy(pages = pages),
              hasUnsavedChanges = true,
            ),
        )
      }
      emitSnackbar(appContext.getString(R.string.signature_applied_message))
    }
  }

  fun undoSignatureOnPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val backupFileName = targetPage.preSignatureFileName ?: return
    _state.update { current ->
      val currentDraft = current.activeDraft ?: return@update current
      val pages =
        currentDraft.document.pages.mapIndexed { idx, p ->
          if (idx == pageIndex) {
            p.copy(
              fileName = backupFileName,
              rotationDegrees = p.preSignatureRotationDegrees,
              filterOverride = p.preSignatureFilterOverride,
              preSignatureFileName = null,
              preSignatureRotationDegrees = 0,
              preSignatureFilterOverride = null,
              isSigned = false,
              signatureCount = 0,
            )
          } else p
        }
      current.copy(
        screen = AppScreen.DocumentViewer(pageIndex),
        activeDraft =
          currentDraft.copy(
            document = currentDraft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          ),
      )
    }
    emitSnackbar(appContext.getString(R.string.signature_restored_message))
  }

  // endregion

  // region Long Image export (memory-safe vertical JPEG)

  fun exportActiveDraftAsLongImage() {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (draft.document.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.long_image_error_no_pages))
      return
    }
    viewModelScope.launch {
      val committed = persistActiveDraftInternal(draft)
      exportDocumentLongImage(committed)
    }
  }

  fun exportDocumentLongImage(doc: ScannedDocument) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    if (doc.pages.isEmpty()) {
      _state.update { it.copy(shareSheetDocument = null) }
      emitSnackbar(appContext.getString(R.string.long_image_error_no_pages))
      return
    }
    guardExportSpace(estimateDocExportBytes(doc)) {
      longImageCancelled.set(false)
      longImageJob?.cancel()
      val longLabel = appContext.getString(R.string.long_image_file_label)

    longImageJob =
      viewModelScope.launch {
        _state.update {
          it.copy(
            shareSheetDocument = null,
            longImageResult = null,
            longImageProgress =
              LongImageProgressState(
                isRunning = true,
                currentPage = 1,
                totalPages = doc.pages.size,
              ),
          )
        }

        val outcome =
          repository.exportDocumentLongImage(
            doc = doc,
            longImageLabel = longLabel,
            isCancelled = { longImageCancelled.get() },
            onProgress = { current, total ->
              _state.update {
                it.copy(
                  longImageProgress =
                    LongImageProgressState(
                      isRunning = true,
                      currentPage = current,
                      totalPages = total,
                    ),
                )
              }
            },
          )

        val stats = computeFullStorageStats(_state.value.documents)
        when (outcome) {
          is LongImageBuildOutcome.Success -> {
            val out = outcome.output
            _state.update {
              it.copy(
                storageStats = stats,
                longImageProgress = LongImageProgressState(),
                longImageResult =
                  LongImageExportResult(
                    filePath = out.file.absolutePath,
                    displayName = out.file.name,
                    widthPx = out.widthPx,
                    heightPx = out.heightPx,
                    fileSizeBytes = out.fileSizeBytes,
                    reducedWidthFromDefault = out.reducedWidthFromDefault,
                  ),
              )
            }
          }
          is LongImageBuildOutcome.Failure -> {
            _state.update {
              it.copy(
                storageStats = stats,
                longImageProgress = LongImageProgressState(),
              )
            }
            val msg =
              when (outcome.kind) {
                LongImageFailureKind.NO_PAGES -> appContext.getString(R.string.long_image_error_no_pages)
                LongImageFailureKind.MISSING_PAGE ->
                  appContext.getString(R.string.long_image_error_missing_page, outcome.pageNumber)
                LongImageFailureKind.TOO_LARGE -> appContext.getString(R.string.long_image_error_too_large)
                LongImageFailureKind.CANCELLED -> appContext.getString(R.string.long_image_cancelled)
                LongImageFailureKind.WRITE_ERROR -> appContext.getString(R.string.long_image_error_generic)
              }
            emitSnackbar(msg)
          }
        }
      }
    }
  }

  fun cancelLongImageExport() {
    longImageCancelled.set(true)
  }

  fun dismissLongImageResult() {
    _state.update { it.copy(longImageResult = null) }
  }

  fun shareLongImageResult(result: LongImageExportResult) {
    viewModelScope.launch {
      _directShareEvents.emit(PendingShare.SingleJpeg(result.filePath, result.displayName))
    }
  }

  fun saveLongImageToDownloads(result: LongImageExportResult) {
    val file = File(result.filePath)
    if (!file.exists()) {
      emitSnackbar(appContext.getString(R.string.long_image_save_downloads_error))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val uri = repository.saveImageToDownloads(file, result.displayName)
        _state.update { it.copy(isBusy = false) }
        if (uri != null) {
          emitSnackbar(
            message = appContext.getString(R.string.long_image_saved_downloads),
            sharePayload = PendingShare.SingleJpeg(result.filePath, result.displayName),
          )
        } else {
          emitSnackbar(appContext.getString(R.string.long_image_save_downloads_error))
        }
      } else {
        _state.update { it.copy(isBusy = false) }
        _safSaveEvents.emit(SafSaveRequest(result.filePath, result.displayName, "image/jpeg"))
      }
    }
  }

  // endregion

  // region Offline Office Export (.docx Word & .xlsx Excel)

  fun exportActiveDraftToOffice(format: OfficeExportFormat) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (draft.document.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.office_export_empty_text))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val committed = persistActiveDraftInternal(draft)
      _state.update { it.copy(isBusy = false) }
      exportDocumentToOffice(committed, format)
    }
  }

  fun exportDocumentToOffice(doc: ScannedDocument, format: OfficeExportFormat) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    if (doc.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.office_export_empty_text))
      return
    }
    guardExportSpace(estimateDocExportBytes(doc)) {
      val formatShortLabel =
      when (format) {
        OfficeExportFormat.WORD -> "Word"
        OfficeExportFormat.WORD_IMAGES -> appContext.getString(R.string.export_to_word_images)
        OfficeExportFormat.EXCEL -> "Excel"
      }
    val notifTitle = appContext.getString(R.string.bg_notif_office_title, formatShortLabel, doc.name)
    val jobId = "office_${UUID.randomUUID()}"
    val bgEngine = if (format != OfficeExportFormat.WORD_IMAGES) TesseractOcrEngine(appContext) else null

    _state.update {
      it.copy(
        shareSheetDocument = null,
        officeExportResult = null,
        isBgProgressDismissedToBackground = false,
        officeExportProgress =
          OfficeExportProgressState(
            isRunning = true,
            format = format,
            statusText = appContext.getString(R.string.office_export_writing),
            currentPage = 0,
            totalPages = doc.pages.size,
          ),
      )
    }

    BackgroundJobCoordinator.startJob(
      context = appContext,
      jobId = jobId,
      type = BgJobType.OFFICE_EXPORT,
      title = notifTitle,
      initialDetail = appContext.getString(R.string.office_export_writing),
      initialTotal = doc.pages.size,
      initialIndeterminate = false,
      onCancelHook = { bgEngine?.cancel() },
    ) { reporter, isCancelled ->
      if (format == OfficeExportFormat.WORD_IMAGES) {
        try {
          val outputFile =
            repository.exportWordImagesFile(
              doc = doc,
              isCancelled = isCancelled,
              onProgress = { current, total ->
                val detail = appContext.getString(R.string.office_export_page_image_progress, current, total)
                reporter.update(detail, current, total, false)
                _state.update { st ->
                  st.copy(
                    officeExportProgress =
                      st.officeExportProgress.copy(
                        statusText = detail,
                        currentPage = current,
                        totalPages = total,
                      )
                  )
                }
              },
            )
          if (isCancelled()) return@startJob BgJobOutcome.Cancelled
          if (outputFile != null) {
            recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
            val officeResult =
              OfficeExportResult(
                format = OfficeExportFormat.WORD_IMAGES,
                filePath = outputFile.absolutePath,
                displayName = outputFile.name,
                fileSizeBytes = outputFile.length(),
                ocrProcessedPages = emptyList(),
                totalPages = doc.pages.size,
              )
            BgJobOutcome.Completed(
              result = BgCompletedResult.OfficeDone(doc.id, officeResult),
              notifTitle = appContext.getString(R.string.bg_notif_office_done_title, formatShortLabel),
              notifBody = appContext.getString(R.string.bg_notif_office_done_body, doc.name),
            )
          } else {
            BgJobOutcome.Failed(appContext.getString(R.string.office_export_error))
          }
        } catch (_: CancellationException) {
          BgJobOutcome.Cancelled
        } catch (_: Throwable) {
          BgJobOutcome.Failed(appContext.getString(R.string.office_export_error))
        }
      } else {
        val freshTextsByIndex = mutableMapOf<Int, String>()
        val freshMetaByIndex = mutableMapOf<Int, ProcessedOnDeviceOcr>()
        val ocrProcessedPages = mutableListOf<Int>()
        val pageTexts = mutableListOf<OfficePageText>()

        try {
          val missingIndices =
            doc.pages.mapIndexedNotNull { idx, page ->
              if (page.extractedText.isNullOrBlank()) idx else null
            }

          if (missingIndices.isNotEmpty()) {
            val prepText = tesseractPrepMessage(bgEngine!!)
            reporter.update(prepText, 0, missingIndices.size, true)
            _state.update {
              it.copy(
                officeExportProgress =
                  it.officeExportProgress.copy(
                    statusText = prepText,
                    currentPage = 0,
                    totalPages = missingIndices.size,
                  ),
              )
            }
            bgEngine!!.prepare()

            missingIndices.forEachIndexed { pos, idx ->
              if (isCancelled()) return@startJob BgJobOutcome.Cancelled
              val page = doc.pages[idx]
              val pageNum = idx + 1
              val stepText =
                appContext.getString(R.string.office_export_ocr_page_format, pageNum, doc.pages.size)
              reporter.update(stepText, pos + 1, missingIndices.size, false)
              _state.update {
                it.copy(
                  officeExportProgress =
                    it.officeExportProgress.copy(
                      statusText = stepText,
                      currentPage = pos + 1,
                      totalPages = missingIndices.size,
                    ),
                )
              }
              val file = repository.pageFile(doc.id, page.fileName)
              val bitmap =
                ImageProcessor.loadProcessedBitmap(
                  file = file,
                  rotationDegrees = page.rotationDegrees,
                  filter = page.effectiveFilter(doc.filter),
                  maxDimension = 2200,
                  useCache = false,
                ) ?: throw OcrFailureException(appContext.getString(R.string.ocr_error_bitmap_load))
              val processed =
                try {
                  runOnDeviceOcrWithDictionary(bitmap, bgEngine)
                } finally {
                  bitmap.recycle()
                }
              if (isCancelled()) return@startJob BgJobOutcome.Cancelled
              freshTextsByIndex[idx] = processed.text
              freshMetaByIndex[idx] = processed
              ocrProcessedPages.add(pageNum)
            }
          }

          if (freshTextsByIndex.isNotEmpty()) {
            var shouldSaveRepo = false
            _state.update { current ->
              val updatedDoc =
                doc.copy(
                  pages =
                    doc.pages.mapIndexed { idx, p ->
                      val fresh = freshMetaByIndex[idx]
                      if (fresh != null) {
                        p.copy(
                          extractedText = fresh.text.takeIf { it.isNotBlank() },
                          ocrSource = OcrEngine.ON_DEVICE,
                          lowConfidenceWords = fresh.lowConfidenceWords,
                          ocrMeanConfidence = fresh.meanConfidence,
                        )
                      } else p
                    }
                )
              val updatedDocs =
                current.documents.map {
                  if (it.id == doc.id) {
                    shouldSaveRepo = true
                    updatedDoc
                  } else it
                }
              val updatedDraft =
                current.activeDraft?.let { d ->
                  if (d.document.id == doc.id) d.copy(document = updatedDoc) else d
                }
              current.copy(documents = updatedDocs, activeDraft = updatedDraft)
            }
            if (shouldSaveRepo) {
              val lib = repository.loadLibrary()
              val updatedLibDocs =
                lib.documents.map { d ->
                  if (d.id == doc.id) {
                    d.copy(
                      pages =
                        d.pages.mapIndexed { idx, p ->
                          val fresh = freshMetaByIndex[idx]
                          if (fresh != null) {
                            p.copy(
                              extractedText = fresh.text.takeIf { it.isNotBlank() },
                              ocrSource = OcrEngine.ON_DEVICE,
                              lowConfidenceWords = fresh.lowConfidenceWords,
                              ocrMeanConfidence = fresh.meanConfidence,
                            )
                          } else p
                        }
                    )
                  } else d
                }
              repository.saveLibrary(lib.copy(documents = updatedLibDocs))
            }
          }

          doc.pages.forEachIndexed { idx, page ->
            val body = (freshTextsByIndex[idx] ?: page.extractedText.orEmpty()).trim()
            pageTexts.add(OfficePageText(pageNumber = idx + 1, text = body))
          }

          if (pageTexts.all { it.text.isBlank() }) {
            return@startJob BgJobOutcome.Failed(appContext.getString(R.string.office_export_empty_text))
          }

          val writeText = appContext.getString(R.string.office_export_writing)
          reporter.update(writeText, 0, 0, true)
          _state.update {
            it.copy(
              officeExportProgress =
                it.officeExportProgress.copy(
                  statusText = writeText,
                  currentPage = 0,
                  totalPages = 0,
                ),
            )
          }

          val outputFile =
            repository.exportOfficeFile(
              doc = doc,
              format = format,
              pagesText = pageTexts,
              pageHeadingFormatter = { num -> appContext.getString(R.string.ocr_page_heading, num) },
              sheetName = appContext.getString(R.string.office_excel_sheet_name),
              pageColHeader = appContext.getString(R.string.office_excel_col_page),
              textColHeader = appContext.getString(R.string.office_excel_col_text),
            )
          if (outputFile != null) {
            recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
            val officeResult =
              OfficeExportResult(
                format = format,
                filePath = outputFile.absolutePath,
                displayName = outputFile.name,
                fileSizeBytes = outputFile.length(),
                ocrProcessedPages = ocrProcessedPages,
                totalPages = doc.pages.size,
              )
            BgJobOutcome.Completed(
              result = BgCompletedResult.OfficeDone(doc.id, officeResult),
              notifTitle = appContext.getString(R.string.bg_notif_office_done_title, formatShortLabel),
              notifBody = appContext.getString(R.string.bg_notif_office_done_body, doc.name),
            )
          } else {
            BgJobOutcome.Failed(appContext.getString(R.string.office_export_error))
          }
        } catch (_: CancellationException) {
          BgJobOutcome.Cancelled
        } catch (e: OcrFailureException) {
          BgJobOutcome.Failed(e.userMessage)
        } catch (_: Throwable) {
          BgJobOutcome.Failed(appContext.getString(R.string.office_export_error))
        } finally {
          bgEngine?.release()
        }
      }
    }
    }
  }

  fun cancelOfficeExport() {
    val active = BackgroundJobCoordinator.activeProgress.value
    val wasRunning = active?.type == BgJobType.OFFICE_EXPORT || _state.value.officeExportProgress.isRunning
    if (active?.type == BgJobType.OFFICE_EXPORT) {
      BackgroundJobCoordinator.cancelActiveJob(appContext)
    } else {
      tesseractEngine.cancel()
      officeExportJob?.cancel()
      officeExportJob = null
    }
    if (wasRunning) {
      _state.update { it.copy(officeExportProgress = OfficeExportProgressState()) }
      emitSnackbar(appContext.getString(R.string.office_export_cancelled))
    }
  }

  fun dismissOfficeExportResult() {
    _state.update { it.copy(officeExportResult = null) }
  }

  fun shareOfficeExportResult(result: OfficeExportResult) {
    viewModelScope.launch {
      _directShareEvents.emit(
        PendingShare.OfficeDocument(
          filePath = result.filePath,
          displayName = result.displayName,
          mimeType = result.format.mimeType,
        )
      )
    }
  }

  fun saveOfficeExportToDownloads(result: OfficeExportResult) {
    val file = File(result.filePath)
    if (!file.exists()) {
      emitSnackbar(appContext.getString(R.string.office_save_downloads_error))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val uri = repository.saveOfficeFileToDownloads(file, result.displayName, result.format)
        _state.update { it.copy(isBusy = false) }
        if (uri != null) {
          val okRes =
            if (result.format == OfficeExportFormat.WORD) R.string.office_saved_downloads_word
            else R.string.office_saved_downloads_excel
          emitSnackbar(
            message = appContext.getString(okRes),
            sharePayload =
              PendingShare.OfficeDocument(
                filePath = result.filePath,
                displayName = result.displayName,
                mimeType = result.format.mimeType,
              ),
          )
        } else {
          emitSnackbar(appContext.getString(R.string.office_save_downloads_error))
        }
      } else {
        _state.update { it.copy(isBusy = false) }
        _safSaveEvents.emit(
          SafSaveRequest(
            sourceFilePath = result.filePath,
            suggestedFileName = result.displayName,
            mimeType = result.format.mimeType,
          )
        )
      }
    }
  }

  // endregion

  // region Document Password Lock (salted PBKDF2-HMAC-SHA256, in-app lock only)

  fun requestLockOrUnlockDocument(doc: ScannedDocument) {
    val latestDoc = _state.value.documents.firstOrNull { it.id == doc.id } ?: doc
    _state.update {
      it.copy(
        lockErrorText = null,
        lockPrompt =
          if (latestDoc.isLocked) LockPromptState.RemoveLock(latestDoc)
          else LockPromptState.SetForDocument(latestDoc),
      )
    }
  }

  fun requestBatchLockSelected() {
    val ids = _state.value.selectedDocIds
    val selectedDocs = _state.value.documents.filter { it.id in ids }
    if (selectedDocs.isEmpty()) return
    val unlockedDocs = selectedDocs.filterNot { it.isLocked }
    if (unlockedDocs.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.batch_all_already_locked))
      return
    }
    _state.update {
      it.copy(
        lockErrorText = null,
        lockPrompt = LockPromptState.SetForBatch(unlockedCount = unlockedDocs.size),
      )
    }
  }

  fun clearLockError() {
    _state.update { it.copy(lockErrorText = null) }
  }

  fun dismissLockPrompt() {
    if (_state.value.lockBusy) return
    _state.update { it.copy(lockPrompt = null, lockErrorText = null) }
  }

  fun openForgotPasswordDialog(doc: ScannedDocument) {
    _state.update {
      it.copy(
        lockErrorText = null,
        lockPrompt = LockPromptState.ForgotPassword(doc),
      )
    }
  }

  fun confirmForgotPasswordDelete(doc: ScannedDocument) {
    _state.update { it.copy(lockPrompt = null, lockErrorText = null) }
    deleteDocumentInternal(doc.id)
  }

  fun applyPasswordLockToDocument(doc: ScannedDocument, password: String) {
    if (_state.value.lockBusy) return
    val fromViewer = _state.value.activeDraft?.document?.id == doc.id
    viewModelScope.launch {
      _state.update { it.copy(lockBusy = true, lockErrorText = null) }
      val newLock = withContext(Dispatchers.Default) { DocumentLockHelper.createLock(password) }
      val currentState = _state.value
      val existsInLibrary = currentState.documents.any { it.id == doc.id }
      val updatedDocs =
        if (existsInLibrary) {
          currentState.documents.map { if (it.id == doc.id) it.copy(lock = newLock) else it }
        } else {
          currentState.documents
        }
      val updatedDraft =
        currentState.activeDraft?.let { draft ->
          if (draft.document.id == doc.id) {
            draft.copy(document = draft.document.copy(lock = newLock), hasUnsavedChanges = if (draft.isNewDocument) true else draft.hasUnsavedChanges)
          } else draft
        }
      val updatedShare =
        currentState.shareSheetDocument?.let { s ->
          if (s.id == doc.id) s.copy(lock = newLock) else s
        }
      val nextUnlocked =
        if (fromViewer) currentState.sessionUnlockedDocIds + doc.id
        else currentState.sessionUnlockedDocIds - doc.id

      if (existsInLibrary) {
        repository.saveLibrary(
          LibraryData(
            documents = updatedDocs,
            folders = currentState.folders,
            archivedFolders = currentState.archivedFolders,
          )
        )
      }
      _state.update {
        it.copy(
          documents = updatedDocs,
          activeDraft = updatedDraft,
          shareSheetDocument = updatedShare,
          sessionUnlockedDocIds = nextUnlocked,
          lockAttempts = it.lockAttempts - doc.id,
          lockBusy = false,
          lockPrompt = null,
          lockErrorText = null,
        )
      }
      emitSnackbar(appContext.getString(R.string.document_locked_success))
    }
  }

  fun applyPasswordLockToBatch(password: String) {
    if (_state.value.lockBusy) return
    val ids = _state.value.selectedDocIds
    val snapshotDocs = _state.value.documents
    val targetDocs = snapshotDocs.filter { it.id in ids }
    if (targetDocs.isEmpty()) {
      _state.update { it.copy(lockPrompt = null) }
      return
    }
    val unlockedTargets = targetDocs.filterNot { it.isLocked }
    val skippedCount = targetDocs.size - unlockedTargets.size
    if (unlockedTargets.isEmpty()) {
      _state.update { it.copy(lockPrompt = null, selectedDocIds = emptySet()) }
      emitSnackbar(appContext.getString(R.string.batch_all_already_locked))
      return
    }

    viewModelScope.launch {
      _state.update { it.copy(lockBusy = true, lockErrorText = null) }
      val newLocksByDocId =
        withContext(Dispatchers.Default) {
          unlockedTargets.associate { it.id to DocumentLockHelper.createLock(password) }
        }
      val updatedDocs =
        _state.value.documents.map { doc ->
          val lock = newLocksByDocId[doc.id]
          if (lock != null) doc.copy(lock = lock) else doc
        }
      repository.saveLibrary(
        LibraryData(
          documents = updatedDocs,
          folders = _state.value.folders,
          archivedFolders = _state.value.archivedFolders,
        )
      )
      _state.update { current ->
        current.copy(
          documents = updatedDocs,
          selectedDocIds = emptySet(),
          sessionUnlockedDocIds = current.sessionUnlockedDocIds - newLocksByDocId.keys,
          lockAttempts = current.lockAttempts - newLocksByDocId.keys,
          lockBusy = false,
          lockPrompt = null,
          lockErrorText = null,
        )
      }
      val lockedCount = newLocksByDocId.size
      val message =
        if (skippedCount > 0) {
          appContext.getString(R.string.batch_locked_with_skipped, lockedCount, skippedCount)
        } else {
          appContext.resources.getQuantityString(R.plurals.batch_locked_count, lockedCount, lockedCount)
        }
      emitSnackbar(message)
    }
  }

  fun verifyAndUnlockDocument(doc: ScannedDocument, initialPageIndex: Int, password: String) {
    if (_state.value.lockBusy) return
    val lock = doc.lock ?: return
    val now = System.currentTimeMillis()
    val currentAttempt = _state.value.lockAttempts[doc.id] ?: LockAttemptState()
    if (now < currentAttempt.lockoutUntilEpochMs) return

    viewModelScope.launch {
      _state.update { it.copy(lockBusy = true, lockErrorText = null) }
      val matches = withContext(Dispatchers.Default) { DocumentLockHelper.verifyPassword(password, lock) }
      if (matches) {
        _state.update { current ->
          val latestDoc = current.documents.firstOrNull { it.id == doc.id } ?: doc
          current.copy(
            lockBusy = false,
            lockPrompt = null,
            lockErrorText = null,
            lockAttempts = current.lockAttempts - doc.id,
            sessionUnlockedDocIds = current.sessionUnlockedDocIds + doc.id,
            activeDraft = ActiveDraft(document = latestDoc, isNewDocument = false, hasUnsavedChanges = false),
            screen = AppScreen.DocumentViewer(
              initialPageIndex.coerceIn(0, (latestDoc.pages.size - 1).coerceAtLeast(0))
            ),
          )
        }
      } else {
        val nextCount = currentAttempt.failedAttempts + 1
        val nextAttempt =
          if (nextCount >= DocumentLockHelper.MAX_FAILED_ATTEMPTS) {
            LockAttemptState(
              failedAttempts = 0,
              lockoutUntilEpochMs = System.currentTimeMillis() + DocumentLockHelper.LOCKOUT_DURATION_MS,
            )
          } else {
            LockAttemptState(failedAttempts = nextCount, lockoutUntilEpochMs = 0L)
          }
        _state.update { current ->
          current.copy(
            lockBusy = false,
            lockAttempts = current.lockAttempts + (doc.id to nextAttempt),
            lockErrorText = appContext.getString(R.string.unlock_wrong_password),
          )
        }
      }
    }
  }

  fun verifyAndRemoveLock(doc: ScannedDocument, password: String) {
    if (_state.value.lockBusy) return
    val lock = doc.lock ?: return
    val now = System.currentTimeMillis()
    val currentAttempt = _state.value.lockAttempts[doc.id] ?: LockAttemptState()
    if (now < currentAttempt.lockoutUntilEpochMs) return

    viewModelScope.launch {
      _state.update { it.copy(lockBusy = true, lockErrorText = null) }
      val matches = withContext(Dispatchers.Default) { DocumentLockHelper.verifyPassword(password, lock) }
      if (matches) {
        val currentState = _state.value
        val existsInLibrary = currentState.documents.any { it.id == doc.id }
        val updatedDocs =
          currentState.documents.map { if (it.id == doc.id) it.copy(lock = null) else it }
        val updatedDraft =
          currentState.activeDraft?.let { draft ->
            if (draft.document.id == doc.id) {
              draft.copy(document = draft.document.copy(lock = null))
            } else draft
          }
        val updatedShare =
          currentState.shareSheetDocument?.let { s ->
            if (s.id == doc.id) s.copy(lock = null) else s
          }
        if (existsInLibrary) {
          repository.saveLibrary(
            LibraryData(
              documents = updatedDocs,
              folders = currentState.folders,
              archivedFolders = currentState.archivedFolders,
            )
          )
        }
        _state.update { current ->
          current.copy(
            documents = updatedDocs,
            activeDraft = updatedDraft,
            shareSheetDocument = updatedShare,
            sessionUnlockedDocIds = current.sessionUnlockedDocIds - doc.id,
            lockAttempts = current.lockAttempts - doc.id,
            lockBusy = false,
            lockPrompt = null,
            lockErrorText = null,
          )
        }
        emitSnackbar(appContext.getString(R.string.document_unlocked_removed))
      } else {
        val nextCount = currentAttempt.failedAttempts + 1
        val nextAttempt =
          if (nextCount >= DocumentLockHelper.MAX_FAILED_ATTEMPTS) {
            LockAttemptState(
              failedAttempts = 0,
              lockoutUntilEpochMs = System.currentTimeMillis() + DocumentLockHelper.LOCKOUT_DURATION_MS,
            )
          } else {
            LockAttemptState(failedAttempts = nextCount, lockoutUntilEpochMs = 0L)
          }
        _state.update { current ->
          current.copy(
            lockBusy = false,
            lockAttempts = current.lockAttempts + (doc.id to nextAttempt),
            lockErrorText = appContext.getString(R.string.unlock_wrong_password),
          )
        }
      }
    }
  }

  private fun emitLockedBlockedMessage() {
    emitSnackbar(appContext.getString(R.string.doc_locked_blocked_action))
  }

  // endregion

  // region QR & Barcode Scanner (offline Play services scanner + last-20 local history)

  fun onBarcodeScanned(rawValue: String, formatLabel: String) {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.qr_empty_result))
      return
    }
    viewModelScope.launch {
      val updatedHistory = barcodeHistoryRepository.addScan(value = trimmed, formatLabel = formatLabel)
      val newest = updatedHistory.firstOrNull()
      _state.update {
        it.copy(
          barcodeHistory = updatedHistory,
          activeBarcodeRecord = newest,
          screen = AppScreen.QrResult,
        )
      }
    }
  }

  fun selectBarcodeHistoryItem(record: BarcodeScanRecord) {
    _state.update { it.copy(activeBarcodeRecord = record) }
  }

  fun closeQrResult() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun clearBarcodeHistory() {
    viewModelScope.launch {
      barcodeHistoryRepository.clearHistory()
      _state.update { it.copy(barcodeHistory = emptyList(), activeBarcodeRecord = null) }
      emitSnackbar(appContext.getString(R.string.qr_history_cleared))
    }
  }

  fun shareBarcodeValue(value: String) {
    if (value.isBlank()) return
    viewModelScope.launch {
      _directShareEvents.emit(
        PendingShare.PlainText(
          text = value,
          displayName = appContext.getString(R.string.qr_share_chooser),
        )
      )
    }
  }

  fun notifyQrCopied() {
    emitSnackbar(appContext.getString(R.string.qr_copied))
  }

  fun onQrCancelled() {
    emitSnackbar(appContext.getString(R.string.qr_cancelled))
  }

  fun onQrUnavailable() {
    emitSnackbar(appContext.getString(R.string.qr_unavailable))
  }

  fun notifyQrEmptyResult() {
    emitSnackbar(appContext.getString(R.string.qr_empty_result))
  }

  fun notifyQrOpenUrlError() {
    emitSnackbar(appContext.getString(R.string.qr_open_url_error))
  }

  // endregion

  // region Date Stamp (composite date/time + optional note chip, with undo backup)

  fun openDateStampForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (pageIndex in draft.document.pages.indices) {
      _state.update { it.copy(screen = AppScreen.DateStamp(pageIndex)) }
    }
  }

  fun openDateStampForLatestDocument() {
    val latest = _state.value.latestDocument
    if (latest == null || latest.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.stamp_no_document))
      return
    }
    if (_state.value.isEffectivelyLocked(latest)) {
      emitLockedBlockedMessage()
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = latest, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.DateStamp(0),
      )
    }
  }

  fun closeDateStamp(pageIndex: Int) {
    if (_state.value.activeDraft != null) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
    } else {
      _state.update { it.copy(screen = AppScreen.MainTabs) }
    }
  }

  fun applyDateStampToPage(
    pageIndex: Int,
    stampText: String,
    corner: StampCorner,
    size: StampSize,
  ) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val stampedFileName =
        repository.saveDateStampedPage(
          docId = draft.document.id,
          sourceFileName = targetPage.fileName,
          sourceRotationDegrees = targetPage.rotationDegrees,
          effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
          stampText = stampText,
          corner = corner,
          size = size,
        )
      if (stampedFileName == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.stamp_apply_error))
        return@launch
      }
      _state.update { current ->
        val currentDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
        val pages =
          currentDraft.document.pages.mapIndexed { idx, p ->
            if (idx == pageIndex) {
              p.copy(
                fileName = stampedFileName,
                rotationDegrees = 0,
                filterOverride = ScanFilter.ORIGINAL,
                preStampFileName = p.preStampFileName ?: p.fileName,
                preStampRotationDegrees =
                  if (p.hasPreStampBackup) p.preStampRotationDegrees else p.rotationDegrees,
                preStampFilterOverride =
                  if (p.hasPreStampBackup) p.preStampFilterOverride else p.filterOverride,
                isDateStamped = true,
              )
            } else p
          }
        current.copy(
          isBusy = false,
          screen = AppScreen.DocumentViewer(pageIndex),
          activeDraft =
            currentDraft.copy(
              document = currentDraft.document.copy(pages = pages),
              hasUnsavedChanges = true,
            ),
        )
      }
      emitSnackbar(appContext.getString(R.string.stamp_applied_message))
    }
  }

  fun undoDateStampOnPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val backupFileName = targetPage.preStampFileName ?: return
    _state.update { current ->
      val currentDraft = current.activeDraft ?: return@update current
      val pages =
        currentDraft.document.pages.mapIndexed { idx, p ->
          if (idx == pageIndex) {
            p.copy(
              fileName = backupFileName,
              rotationDegrees = p.preStampRotationDegrees,
              filterOverride = p.preStampFilterOverride,
              preStampFileName = null,
              preStampRotationDegrees = 0,
              preStampFilterOverride = null,
              isDateStamped = false,
            )
          } else p
        }
      current.copy(
        screen = AppScreen.DocumentViewer(pageIndex),
        activeDraft =
          currentDraft.copy(
            document = currentDraft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          ),
      )
    }
    emitSnackbar(appContext.getString(R.string.stamp_restored_message))
  }

  // endregion

  // region Export Overlays («ترقيم وختم الصفحات») & Printing

  private fun activePdfOverlaySettings(): ExportOverlaySettings? =
    _state.value.overlaySettings.takeIf {
      it.applyTarget == OverlayApplyTarget.PDF_ONLY && it.hasAnyOverlay
    }

  fun openOverlaySheet(doc: ScannedDocument) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    if (doc.pages.isEmpty()) return
    _state.update {
      it.copy(
        shareSheetDocument = null,
        overlaySheetDocument = doc,
        overlaySettings = overlayPreferences.load(),
      )
    }
  }

  fun dismissOverlaySheet() {
    _state.update { it.copy(overlaySheetDocument = null) }
  }

  fun applyOverlaySettings(
    doc: ScannedDocument,
    settings: ExportOverlaySettings,
    exportPdfAfter: Boolean = false,
    printAfter: Boolean = false,
  ) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    overlayPreferences.save(settings)

    if (settings.applyTarget == OverlayApplyTarget.PDF_ONLY) {
      _state.update {
        it.copy(
          overlaySettings = settings,
          overlaySheetDocument = null,
        )
      }
      if (exportPdfAfter || printAfter) {
        viewModelScope.launch {
          _state.update { it.copy(isBusy = true) }
          val effectiveDoc =
            if (_state.value.activeDraft?.document?.id == doc.id && _state.value.activeDraft?.isNewDocument == true) {
              persistActiveDraftInternal(_state.value.activeDraft!!)
            } else {
              doc
            }
          val pdfOverlay = settings.takeIf { it.hasAnyOverlay }
          val pdfFile = repository.exportDocumentPdf(effectiveDoc, overlaySettings = pdfOverlay)
          val stats = computeFullStorageStats(_state.value.documents)
          _state.update { it.copy(isBusy = false, storageStats = stats) }
          if (pdfFile != null) {
            if (printAfter) {
              _printPdfEvents.emit(PrintPdfRequest(pdfFile.absolutePath, effectiveDoc.name, effectiveDoc.pageCount))
            } else {
              _directShareEvents.emit(PendingShare.Pdf(pdfFile.absolutePath, effectiveDoc.name))
            }
          } else {
            emitSnackbar(appContext.getString(R.string.export_error_generic))
          }
        }
      } else {
        emitSnackbar(appContext.getString(R.string.overlay_saved_pdf_only_msg))
      }
      return
    }

    // IMAGES_TOO path
    if (!settings.hasAnyOverlay) {
      if (exportPdfAfter || printAfter) {
        _state.update { it.copy(overlaySettings = settings, overlaySheetDocument = null) }
        viewModelScope.launch {
          _state.update { it.copy(isBusy = true) }
          val pdfFile = repository.exportDocumentPdf(doc, overlaySettings = null)
          val stats = computeFullStorageStats(_state.value.documents)
          _state.update { it.copy(isBusy = false, storageStats = stats) }
          if (pdfFile != null) {
            if (printAfter) {
              _printPdfEvents.emit(PrintPdfRequest(pdfFile.absolutePath, doc.name, doc.pageCount))
            } else {
              _directShareEvents.emit(PendingShare.Pdf(pdfFile.absolutePath, doc.name))
            }
          } else {
            emitSnackbar(appContext.getString(R.string.export_error_generic))
          }
        }
      } else {
        _state.update { it.copy(overlaySettings = settings) }
        emitSnackbar(appContext.getString(R.string.overlay_empty_burn_warning))
      }
      return
    }

    viewModelScope.launch {
      _state.update {
        it.copy(
          isBusy = true,
          overlaySettings = settings,
          overlaySheetDocument = null,
        )
      }
      val totalPages = doc.pages.size
      val updatedPages = mutableListOf<com.example.model.ScannedPage>()
      var anyFailure = false
      for ((idx, p) in doc.pages.withIndex()) {
        // Burn from the pre-overlay backup when re-applying so text never stacks twice.
        val srcFileName = if (p.hasPreOverlayBackup) p.preOverlayFileName!! else p.fileName
        val srcRotation = if (p.hasPreOverlayBackup) p.preOverlayRotationDegrees else p.rotationDegrees
        val srcFilter =
          if (p.hasPreOverlayBackup) (p.preOverlayFilterOverride ?: doc.filter)
          else p.effectiveFilter(doc.filter)

        val burnedFileName =
          repository.saveOverlayBurnedPage(
            docId = doc.id,
            sourceFileName = srcFileName,
            sourceRotationDegrees = srcRotation,
            effectiveFilter = srcFilter,
            pageNumber = idx + 1,
            totalPages = totalPages,
            settings = settings,
          )
        if (burnedFileName == null) {
          anyFailure = true
          break
        }
        updatedPages.add(
          p.copy(
            fileName = burnedFileName,
            rotationDegrees = 0,
            filterOverride = ScanFilter.ORIGINAL,
            preOverlayFileName = srcFileName,
            preOverlayRotationDegrees = srcRotation,
            preOverlayFilterOverride =
              if (p.hasPreOverlayBackup) p.preOverlayFilterOverride else p.filterOverride,
            hasExportOverlay = true,
          )
        )
      }

      if (anyFailure) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.overlay_apply_images_error))
        return@launch
      }

      val updatedDoc = doc.copy(pages = updatedPages)
      val existsInLibrary = _state.value.documents.any { it.id == doc.id }
      val committedDoc =
        if (existsInLibrary) {
          val committed = repository.commitDocumentFiles(updatedDoc, isNewDocument = false)
          val nextDocs =
            _state.value.documents.map { if (it.id == committed.id) committed else it }
          repository.saveLibrary(
            LibraryData(
              documents = nextDocs,
              folders = _state.value.folders,
              archivedFolders = _state.value.archivedFolders,
            )
          )
          _state.update { current ->
            current.copy(
              documents = nextDocs,
              activeDraft =
                current.activeDraft?.let { d ->
                  if (d.document.id == committed.id) {
                    d.copy(document = committed, isNewDocument = false, hasUnsavedChanges = false)
                  } else d
                },
            )
          }
          committed
        } else {
          _state.update { current ->
            current.copy(
              activeDraft =
                current.activeDraft?.let { d ->
                  if (d.document.id == updatedDoc.id) {
                    d.copy(document = updatedDoc, hasUnsavedChanges = true)
                  } else d
                },
            )
          }
          updatedDoc
        }

      if (exportPdfAfter || printAfter) {
        // Pages now have hasExportOverlay = true; pass null so PDF never double-stamps them.
        val pdfFile = repository.exportDocumentPdf(committedDoc, overlaySettings = null)
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (pdfFile != null) {
          if (printAfter) {
            _printPdfEvents.emit(PrintPdfRequest(pdfFile.absolutePath, committedDoc.name, committedDoc.pageCount))
          } else {
            _directShareEvents.emit(PendingShare.Pdf(pdfFile.absolutePath, committedDoc.name))
          }
        } else {
          emitSnackbar(appContext.getString(R.string.export_error_generic))
        }
      } else {
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        emitSnackbar(appContext.getString(R.string.overlay_applied_images_msg, totalPages))
      }
    }
  }

  fun undoOverlaysOnActiveDraft() {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (draft.document.pages.none { it.hasExportOverlay && it.hasPreOverlayBackup }) return
    val restoredPages =
      draft.document.pages.map { p ->
        if (p.hasExportOverlay && p.hasPreOverlayBackup) {
          p.copy(
            fileName = p.preOverlayFileName!!,
            rotationDegrees = p.preOverlayRotationDegrees,
            filterOverride = p.preOverlayFilterOverride,
            preOverlayFileName = null,
            preOverlayRotationDegrees = 0,
            preOverlayFilterOverride = null,
            hasExportOverlay = false,
          )
        } else p
      }
    val updatedDoc = draft.document.copy(pages = restoredPages)
    val updatedDocs =
      if (!draft.isNewDocument) {
        _state.value.documents.map { if (it.id == updatedDoc.id) updatedDoc else it }
      } else _state.value.documents
    _state.update { current ->
      current.copy(
        documents = updatedDocs,
        activeDraft =
          draft.copy(
            document = updatedDoc,
            hasUnsavedChanges = if (draft.isNewDocument) true else false,
          ),
      )
    }
    if (!draft.isNewDocument) {
      persistLibrary()
    }
    emitSnackbar(appContext.getString(R.string.overlay_restored_msg))
  }

  fun printDocument(doc: ScannedDocument) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    if (doc.pages.isEmpty()) return
    guardExportSpace(estimateDocExportBytes(doc)) {
      val st = _state.value
      val resolution = st.defaultExportResolution
      val orientation = st.defaultPageOrientation
      viewModelScope.launch {
        _state.update { it.copy(isBusy = true, shareSheetDocument = null) }
        val effectiveDoc =
          if (_state.value.activeDraft?.document?.id == doc.id && _state.value.activeDraft?.isNewDocument == true) {
            persistActiveDraftInternal(_state.value.activeDraft!!)
          } else {
            doc
          }
        val pdfFile =
          repository.exportDocumentPdf(
            doc = effectiveDoc,
            overlaySettings = activePdfOverlaySettings(),
            resolution = resolution,
            orientation = orientation,
          )
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (pdfFile != null) {
          _printPdfEvents.emit(PrintPdfRequest(pdfFile.absolutePath, effectiveDoc.name, effectiveDoc.pageCount))
        } else {
          emitSnackbar(appContext.getString(R.string.export_error_generic))
        }
      }
    }
  }

  fun notifyPrintFailed() {
    emitSnackbar(appContext.getString(R.string.print_error_generic))
  }

  fun notifyPrintOutcome(outcome: PrintStartOutcome) {
    when (outcome) {
      PrintStartOutcome.Started -> Unit
      PrintStartOutcome.ServiceUnavailable ->
        emitSnackbar(appContext.getString(R.string.print_service_unavailable))
      PrintStartOutcome.InvalidFile ->
        emitSnackbar(appContext.getString(R.string.print_error_generic))
    }
  }

  // endregion

  // region Restore & Enhance («استعادة وتحسين»)

  fun openRestoreEnhanceForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (pageIndex in draft.document.pages.indices) {
      _state.update { it.copy(screen = AppScreen.RestoreEnhance(pageIndex)) }
    }
  }

  fun openRestoreEnhanceForLatestDocument() {
    val latest = _state.value.latestDocument
    if (latest == null || latest.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.restore_no_document))
      return
    }
    if (_state.value.isEffectivelyLocked(latest)) {
      emitLockedBlockedMessage()
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = latest, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.RestoreEnhance(0),
      )
    }
  }

  fun closeRestoreEnhance(pageIndex: Int) {
    if (_state.value.activeDraft != null) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
    } else {
      _state.update { it.copy(screen = AppScreen.MainTabs) }
    }
  }

  fun notifyRestoreNoChange() {
    emitSnackbar(appContext.getString(R.string.restore_no_change_notice))
  }

  fun applyRestoreEnhanceToPage(pageIndex: Int, params: RestoreEnhanceParams) {
    if (params.isZero) {
      emitSnackbar(appContext.getString(R.string.restore_no_change_notice))
      return
    }
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val (status, fileName) =
        repository.saveRestoredPage(
          docId = draft.document.id,
          sourceFileName = targetPage.fileName,
          sourceRotationDegrees = targetPage.rotationDegrees,
          effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
          params = params,
        )
      when (status) {
        1 -> {
          val newName = fileName ?: run {
            _state.update { it.copy(isBusy = false) }
            emitSnackbar(appContext.getString(R.string.restore_apply_error))
            return@launch
          }
          _state.update { current ->
            val currentDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
            val pages =
              currentDraft.document.pages.mapIndexed { idx, p ->
                if (idx == pageIndex) {
                  p.copy(
                    fileName = newName,
                    rotationDegrees = 0,
                    filterOverride = ScanFilter.ORIGINAL,
                    preRestoreFileName = p.preRestoreFileName ?: p.fileName,
                    preRestoreRotationDegrees =
                      if (p.hasPreRestoreBackup) p.preRestoreRotationDegrees else p.rotationDegrees,
                    preRestoreFilterOverride =
                      if (p.hasPreRestoreBackup) p.preRestoreFilterOverride else p.filterOverride,
                    isRestored = true,
                    extractedText = null,
                  )
                } else p
              }
            current.copy(
              isBusy = false,
              screen = AppScreen.DocumentViewer(pageIndex),
              activeDraft =
                currentDraft.copy(
                  document = currentDraft.document.copy(pages = pages),
                  hasUnsavedChanges = true,
                ),
            )
          }
          emitSnackbar(appContext.getString(R.string.restore_applied_message))
        }
        0 -> {
          _state.update { it.copy(isBusy = false) }
          emitSnackbar(appContext.getString(R.string.restore_identical_notice))
        }
        else -> {
          _state.update { it.copy(isBusy = false) }
          emitSnackbar(appContext.getString(R.string.restore_apply_error))
        }
      }
    }
  }

  fun undoRestoreOnPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val backupFileName = targetPage.preRestoreFileName ?: return
    _state.update { current ->
      val currentDraft = current.activeDraft ?: return@update current
      val pages =
        currentDraft.document.pages.mapIndexed { idx, p ->
          if (idx == pageIndex) {
            p.copy(
              fileName = backupFileName,
              rotationDegrees = p.preRestoreRotationDegrees,
              filterOverride = p.preRestoreFilterOverride,
              preRestoreFileName = null,
              preRestoreRotationDegrees = 0,
              preRestoreFilterOverride = null,
              isRestored = false,
              extractedText = null,
            )
          } else p
        }
      current.copy(
        screen = AppScreen.DocumentViewer(pageIndex),
        activeDraft =
          currentDraft.copy(
            document = currentDraft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          ),
      )
    }
    emitSnackbar(appContext.getString(R.string.restore_restored_message))
  }

  // endregion

  // region Smart Erase («مسح ذكي»)

  fun openSmartEraseForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (pageIndex in draft.document.pages.indices) {
      _state.update { it.copy(screen = AppScreen.SmartErase(pageIndex)) }
    }
  }

  fun closeSmartErase(pageIndex: Int) {
    if (_state.value.activeDraft != null) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
    } else {
      _state.update { it.copy(screen = AppScreen.MainTabs) }
    }
  }

  fun notifySmartEraseMessage(message: String) {
    emitSnackbar(message)
  }

  fun applySmartEraseToPage(pageIndex: Int, strokes: List<EraseStroke>) {
    if (strokes.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.erase_empty_mask_error))
      return
    }
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val (status, fileName) =
        repository.saveSmartErasedPage(
          docId = draft.document.id,
          sourceFileName = targetPage.fileName,
          sourceRotationDegrees = targetPage.rotationDegrees,
          effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
          strokes = strokes,
        )
      when (status) {
        1 -> {
          val newName = fileName ?: run {
            _state.update { it.copy(isBusy = false) }
            emitSnackbar(appContext.getString(R.string.erase_apply_error))
            return@launch
          }
          val prevDoc = _state.value.activeDraft?.document
          val undoEntry =
            prevDoc?.let { doc ->
              UndoActionEntry(
                id = UUID.randomUUID().toString(),
                docId = doc.id,
                kind = UndoActionKind.SMART_ERASE,
                labelText = appContext.getString(R.string.undo_label_smart_erase, pageIndex + 1),
                previousDocument = doc,
                restorePageIndex = pageIndex,
              )
            }
          _state.update { current ->
            val currentDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
            val pages =
              currentDraft.document.pages.mapIndexed { idx, p ->
                if (idx == pageIndex) {
                  p.copy(
                    fileName = newName,
                    rotationDegrees = 0,
                    filterOverride = ScanFilter.ORIGINAL,
                    preEraseFileName = p.preEraseFileName ?: p.fileName,
                    preEraseRotationDegrees =
                      if (p.hasPreEraseBackup) p.preEraseRotationDegrees else p.rotationDegrees,
                    preEraseFilterOverride =
                      if (p.hasPreEraseBackup) p.preEraseFilterOverride else p.filterOverride,
                    isSmartErased = true,
                    extractedText = null,
                  )
                } else p
              }
            val nextHistory =
              if (undoEntry != null) {
                (listOf(undoEntry) + current.undoHistory.filter { it.docId == undoEntry.docId }).take(MAX_UNDO_HISTORY)
              } else {
                current.undoHistory
              }
            current.copy(
              isBusy = false,
              screen = AppScreen.DocumentViewer(pageIndex),
              activeDraft =
                currentDraft.copy(
                  document = currentDraft.document.copy(pages = pages),
                  hasUnsavedChanges = true,
                ),
              undoHistory = nextHistory,
            )
          }
          emitSnackbar(
            message = appContext.getString(R.string.undo_msg_smart_erase, pageIndex + 1),
            undoEntryId = undoEntry?.id,
          )
        }
        0 -> {
          _state.update { it.copy(isBusy = false) }
          emitSnackbar(appContext.getString(R.string.erase_no_change_error))
        }
        else -> {
          _state.update { it.copy(isBusy = false) }
          emitSnackbar(appContext.getString(R.string.erase_apply_error))
        }
      }
    }
  }

  fun undoSmartEraseOnPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val backupFileName = targetPage.preEraseFileName ?: return
    _state.update { current ->
      val currentDraft = current.activeDraft ?: return@update current
      val pages =
        currentDraft.document.pages.mapIndexed { idx, p ->
          if (idx == pageIndex) {
            p.copy(
              fileName = backupFileName,
              rotationDegrees = p.preEraseRotationDegrees,
              filterOverride = p.preEraseFilterOverride,
              preEraseFileName = null,
              preEraseRotationDegrees = 0,
              preEraseFilterOverride = null,
              isSmartErased = false,
              extractedText = null,
            )
          } else p
        }
      current.copy(
        screen = AppScreen.DocumentViewer(pageIndex),
        activeDraft =
          currentDraft.copy(
            document = currentDraft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          ),
      )
    }
    emitSnackbar(appContext.getString(R.string.erase_restored_message))
  }

  // endregion

  // region Translate (optional, uses existing Gemini API key in OcrPreferences)

  fun openTranslateForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (draft.document.pages.isEmpty()) return
    val safeIndex = pageIndex.coerceIn(0, draft.document.pages.lastIndex)
    translateJob?.cancel()
    _state.update {
      it.copy(
        hasGeminiApiKey = ocrPreferences.hasApiKey(),
        screen = AppScreen.Translate(safeIndex),
        translateState = TranslateUiState(targetLanguage = it.translateState.targetLanguage),
      )
    }
  }

  fun openTranslateForLatestDocument() {
    val latest = _state.value.latestDocument
    if (latest == null || latest.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.translate_no_document))
      return
    }
    if (_state.value.isEffectivelyLocked(latest)) {
      emitLockedBlockedMessage()
      return
    }
    translateJob?.cancel()
    _state.update {
      it.copy(
        hasGeminiApiKey = ocrPreferences.hasApiKey(),
        activeDraft = ActiveDraft(document = latest, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.Translate(0),
        translateState = TranslateUiState(targetLanguage = it.translateState.targetLanguage),
      )
    }
  }

  fun closeTranslate(pageIndex: Int) {
    cancelTranslateInternal(showToast = false)
    if (_state.value.activeDraft != null) {
      _state.update {
        it.copy(
          screen = AppScreen.DocumentViewer(pageIndex),
          translateState = it.translateState.copy(isRunning = false),
        )
      }
    } else {
      _state.update {
        it.copy(
          screen = AppScreen.MainTabs,
          translateState = it.translateState.copy(isRunning = false),
        )
      }
    }
  }

  fun openKeySettingsFromTranslate() {
    cancelTranslateInternal(showToast = false)
    _state.update {
      it.copy(
        currentTab = MainTab.ME,
        screen = AppScreen.MainTabs,
        translateState = it.translateState.copy(isRunning = false),
      )
    }
    refreshStorageStats()
  }

  fun setTranslateTargetLanguage(lang: TranslateTargetLanguage) {
    _state.update {
      it.copy(translateState = it.translateState.copy(targetLanguage = lang, errorMessage = null))
    }
  }

  fun setTranslateRange(range: OcrRange) {
    _state.update {
      it.copy(translateState = it.translateState.copy(selectedRange = range, errorMessage = null))
    }
  }

  fun startTranslate(currentPageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val doc = draft.document
    if (doc.pages.isEmpty()) return

    val apiKey = ocrPreferences.getApiKey().orEmpty()
    if (apiKey.isBlank()) {
      _state.update {
        it.copy(
          hasGeminiApiKey = false,
          translateState =
            it.translateState.copy(
              errorMessage = appContext.getString(R.string.translate_needs_key_dialog_message),
            ),
        )
      }
      return
    }

    val cfg = _state.value.translateState
    val targetLang = cfg.targetLanguage
    val targetIndices =
      if (cfg.selectedRange == OcrRange.CURRENT_PAGE) {
        listOf(currentPageIndex.coerceIn(0, doc.pages.lastIndex))
      } else {
        doc.pages.indices.toList()
      }

    translateJob?.cancel()
    translateJob =
      viewModelScope.launch {
        val startTime = System.currentTimeMillis()
        val freshTextsByIndex = mutableMapOf<Int, String>()
        val freshMetaByIndex = mutableMapOf<Int, ProcessedOnDeviceOcr>()
        val ocrProcessedPages = mutableListOf<Int>()

        _state.update {
          it.copy(
            translateState =
              it.translateState.copy(
                isRunning = true,
                statusText = tesseractPrepMessage(tesseractEngine),
                currentPage = 0,
                totalPages = targetIndices.size,
                result = null,
                errorMessage = null,
              ),
          )
        }

        try {
          val missingIndices = targetIndices.filter { idx -> doc.pages[idx].extractedText.isNullOrBlank() }

          if (missingIndices.isNotEmpty()) {
            tesseractReleaseJob?.cancel()
            withContext(Dispatchers.IO) {
              tesseractEngine.prepare()
              missingIndices.forEachIndexed { pos, idx ->
                ensureActive()
                val page = doc.pages[idx]
                val pageNum = idx + 1
                _state.update {
                  it.copy(
                    translateState =
                      it.translateState.copy(
                        statusText =
                          appContext.getString(
                            R.string.translate_ocr_progress_format,
                            pageNum,
                            doc.pages.size,
                          ),
                        currentPage = pos + 1,
                        totalPages = missingIndices.size,
                      ),
                  )
                }
                val file = repository.pageFile(doc.id, page.fileName)
                val bitmap =
                  ImageProcessor.loadProcessedBitmap(
                    file = file,
                    rotationDegrees = page.rotationDegrees,
                    filter = page.effectiveFilter(doc.filter),
                    maxDimension = 2200,
                    useCache = false,
                  ) ?: throw OcrFailureException(appContext.getString(R.string.ocr_error_bitmap_load))
                val processed =
                  try {
                    runOnDeviceOcrWithDictionary(bitmap)
                  } finally {
                    bitmap.recycle()
                  }
                ensureActive()
                freshTextsByIndex[idx] = processed.text
                freshMetaByIndex[idx] = processed
                ocrProcessedPages.add(pageNum)
              }
            }
          }

          // Cache newly extracted OCR text back onto the pages
          if (freshTextsByIndex.isNotEmpty()) {
            _state.update { current ->
              val currentDraft = current.activeDraft
              val updatedDoc =
                doc.copy(
                  pages =
                    doc.pages.mapIndexed { idx, p ->
                      val fresh = freshMetaByIndex[idx]
                      if (fresh != null) {
                        p.copy(
                          extractedText = fresh.text.takeIf { it.isNotBlank() },
                          ocrSource = OcrEngine.ON_DEVICE,
                          lowConfidenceWords = fresh.lowConfidenceWords,
                          ocrMeanConfidence = fresh.meanConfidence,
                        )
                      } else p
                    }
                )
              val updatedDocs =
                current.documents.map { if (it.id == doc.id) updatedDoc else it }
              val updatedDraft =
                if (currentDraft != null && currentDraft.document.id == doc.id) {
                  currentDraft.copy(document = updatedDoc)
                } else currentDraft
              current.copy(documents = updatedDocs, activeDraft = updatedDraft)
            }
            if (_state.value.documents.any { it.id == doc.id }) {
              persistLibrary()
            }
          }

          val sourcePages =
            targetIndices.map { idx ->
              val body = (freshTextsByIndex[idx] ?: doc.pages[idx].extractedText.orEmpty()).trim()
              idx to body
            }

          if (sourcePages.all { it.second.isBlank() }) {
            _state.update {
              it.copy(
                translateState =
                  it.translateState.copy(
                    isRunning = false,
                    errorMessage = appContext.getString(R.string.translate_empty_text),
                  ),
              )
            }
            return@launch
          }

          val translatedResults = mutableListOf<TranslatePageResult>()
          withContext(Dispatchers.IO) {
            sourcePages.forEachIndexed { pos, (idx, originalText) ->
              ensureActive()
              _state.update {
                it.copy(
                  translateState =
                    it.translateState.copy(
                      statusText =
                        appContext.getString(
                          R.string.translate_running_progress_format,
                          pos + 1,
                          sourcePages.size,
                        ),
                      currentPage = pos + 1,
                      totalPages = sourcePages.size,
                    ),
                )
              }
              val translated =
                if (originalText.isBlank()) {
                  ""
                } else {
                  GeminiTranslateEngine.translateText(
                    context = appContext,
                    apiKey = apiKey,
                    sourceText = originalText,
                    targetLanguage = targetLang,
                  )
                }
              ensureActive()
              translatedResults.add(
                TranslatePageResult(
                  pageNumber = idx + 1,
                  originalText = originalText,
                  translatedText = translated,
                )
              )
            }
          }

          val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
          _state.update {
            it.copy(
              translateState =
                it.translateState.copy(
                  isRunning = false,
                  result =
                    TranslateRunResult(
                      targetLanguage = targetLang,
                      pages = translatedResults,
                      ocrProcessedPages = ocrProcessedPages,
                      elapsedMillis = elapsed,
                    ),
                ),
            )
          }
        } catch (_: CancellationException) {
          _state.update { it.copy(translateState = it.translateState.copy(isRunning = false)) }
        } catch (e: OcrFailureException) {
          _state.update {
            it.copy(
              translateState =
                it.translateState.copy(isRunning = false, errorMessage = e.userMessage),
            )
          }
        } catch (e: TranslateFailureException) {
          _state.update {
            it.copy(
              translateState =
                it.translateState.copy(isRunning = false, errorMessage = e.userMessage),
            )
          }
        } catch (_: Throwable) {
          _state.update {
            it.copy(
              translateState =
                it.translateState.copy(
                  isRunning = false,
                  errorMessage = appContext.getString(R.string.translate_error_generic),
                ),
            )
          }
        } finally {
          scheduleTesseractRelease()
        }
      }
  }

  fun cancelTranslate() {
    cancelTranslateInternal(showToast = true)
  }

  private fun cancelTranslateInternal(showToast: Boolean) {
    val wasRunning = translateJob?.isActive == true || _state.value.translateState.isRunning
    tesseractEngine.cancel()
    translateJob?.cancel()
    translateJob = null
    if (wasRunning) {
      _state.update { it.copy(translateState = it.translateState.copy(isRunning = false)) }
      if (showToast) {
        emitSnackbar(appContext.getString(R.string.translate_cancelled_message))
      }
    }
  }

  fun shareTranslatedText(text: String) {
    if (text.isBlank()) return
    val docName = _state.value.activeDraft?.document?.name ?: appContext.getString(R.string.app_name)
    viewModelScope.launch {
      _directShareEvents.emit(PendingShare.PlainText(text = text, displayName = docName))
    }
  }

  fun notifyTranslateCopied() {
    emitSnackbar(appContext.getString(R.string.translate_copied_message))
  }

  fun saveTranslatedTextToDownloads(text: String) {
    if (text.isBlank()) return
    val docName = _state.value.activeDraft?.document?.name ?: appContext.getString(R.string.app_name)
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val result = repository.saveTextToDownloads("${docName}_translation", text)
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (result != null && result.second != null) {
          emitSnackbar(
            message = appContext.getString(R.string.translate_txt_saved_downloads),
            sharePayload = PendingShare.TextFile(result.first.absolutePath, docName),
          )
        } else {
          emitSnackbar(appContext.getString(R.string.translate_txt_save_error))
        }
      } else {
        val txtFile = repository.saveOcrTextFile("${docName}_translation", text)
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(isBusy = false, storageStats = stats) }
        if (txtFile != null) {
          val safeName = ArabicUtils.sanitizeFileName(docName, "document") + "_translation.txt"
          _safSaveEvents.emit(SafSaveRequest(txtFile.absolutePath, safeName, "text/plain"))
        } else {
          emitSnackbar(appContext.getString(R.string.translate_txt_save_error))
        }
      }
    }
  }

  // endregion

  // region Phase 1 Part 1: Full-text search OCR, OCR Review («مراجعة النص»), Inspection Dictionary («قاموس التفتيش»)

  private data class ProcessedOnDeviceOcr(
    val text: String,
    val lowConfidenceWords: List<String>,
    val meanConfidence: Int,
    val correctedCount: Int,
  )

  private fun runOnDeviceOcrWithDictionary(
    bitmap: android.graphics.Bitmap,
    engine: TesseractOcrEngine = tesseractEngine,
  ): ProcessedOnDeviceOcr {
    val raw = engine.extractTextWithConfidence(bitmap)
    val enabled = dictionaryPreferences.isEnabled()
    val terms = if (enabled) dictionaryPreferences.getTerms() else emptyList()
    return if (enabled && terms.isNotEmpty() && raw.text.isNotBlank()) {
      val corrected = InspectionDictionaryProcessor.applyCorrections(raw.text, terms)
      ProcessedOnDeviceOcr(
        text = corrected.text.trim(),
        lowConfidenceWords = raw.lowConfidenceWords,
        meanConfidence = raw.meanConfidence,
        correctedCount = corrected.correctedCount,
      )
    } else {
      ProcessedOnDeviceOcr(
        text = raw.text.trim(),
        lowConfidenceWords = raw.lowConfidenceWords,
        meanConfidence = raw.meanConfidence,
        correctedCount = 0,
      )
    }
  }

  fun readUnreadPagesForSearch(unreadRefs: List<Pair<String, Int>>) {
    if (unreadRefs.isEmpty() || _state.value.ftsOcrProgress.isRunning) return
    ftsOcrJob?.cancel()
    ftsOcrJob =
      viewModelScope.launch {
        val prepMsg = tesseractPrepMessage(tesseractEngine)
        tesseractReleaseJob?.cancel()
        _state.update {
          it.copy(
            ftsOcrProgress =
              FtsOcrProgressState(
                isRunning = true,
                currentPage = 0,
                totalPages = unreadRefs.size,
                statusMessage = prepMsg,
              )
          )
        }
        var processedCount = 0
        try {
          withContext(Dispatchers.IO) {
            tesseractEngine.prepare()
            unreadRefs.forEachIndexed { pos, (docId, pageIndex) ->
              ensureActive()
              val doc = _state.value.documents.firstOrNull { it.id == docId } ?: return@forEachIndexed
              if (_state.value.isEffectivelyLocked(doc)) return@forEachIndexed
              val page = doc.pages.getOrNull(pageIndex) ?: return@forEachIndexed

              _state.update {
                it.copy(
                  ftsOcrProgress =
                    FtsOcrProgressState(
                      isRunning = true,
                      currentPage = pos + 1,
                      totalPages = unreadRefs.size,
                    )
                )
              }

              val file = repository.pageFile(doc.id, page.fileName)
              val bitmap =
                ImageProcessor.loadProcessedBitmap(
                  file = file,
                  rotationDegrees = page.rotationDegrees,
                  filter = page.effectiveFilter(doc.filter),
                  maxDimension = 2200,
                  useCache = false,
                ) ?: return@forEachIndexed

              val processed =
                try {
                  runOnDeviceOcrWithDictionary(bitmap)
                } finally {
                  bitmap.recycle()
                }
              ensureActive()
              processedCount++

              _state.update { current ->
                val updatedDocs =
                  current.documents.map { d ->
                    if (d.id != docId) d
                    else {
                      d.copy(
                        pages =
                          d.pages.mapIndexed { idx, p ->
                            if (idx != pageIndex) p
                            else {
                              p.copy(
                                extractedText = processed.text.takeIf { it.isNotBlank() },
                                ocrSource = OcrEngine.ON_DEVICE,
                                lowConfidenceWords = processed.lowConfidenceWords,
                                ocrMeanConfidence = processed.meanConfidence,
                              )
                            }
                          }
                      )
                    }
                  }
                val updatedDraft =
                  current.activeDraft?.let { draft ->
                    if (draft.document.id == docId) {
                      updatedDocs.firstOrNull { it.id == docId }?.let { draft.copy(document = it) }
                        ?: draft
                    } else draft
                  }
                current.copy(documents = updatedDocs, activeDraft = updatedDraft)
              }
            }
          }
          persistLibrary()
          _state.update { it.copy(ftsOcrProgress = FtsOcrProgressState()) }
          emitSnackbar(appContext.getString(R.string.fts_ocr_done_format, processedCount))
        } catch (_: CancellationException) {
          persistLibrary()
          _state.update { it.copy(ftsOcrProgress = FtsOcrProgressState()) }
        } catch (e: OcrFailureException) {
          persistLibrary()
          _state.update { it.copy(ftsOcrProgress = FtsOcrProgressState()) }
          emitSnackbar(e.userMessage)
        } catch (_: Throwable) {
          persistLibrary()
          _state.update { it.copy(ftsOcrProgress = FtsOcrProgressState()) }
          emitSnackbar(appContext.getString(R.string.ocr_error_generic))
        } finally {
          scheduleTesseractRelease()
        }
      }
  }

  fun cancelFtsBatchOcr() {
    val wasRunning = ftsOcrJob?.isActive == true || _state.value.ftsOcrProgress.isRunning
    tesseractEngine.cancel()
    ftsOcrJob?.cancel()
    ftsOcrJob = null
    if (wasRunning) {
      _state.update { it.copy(ftsOcrProgress = FtsOcrProgressState()) }
      emitSnackbar(appContext.getString(R.string.fts_ocr_cancelled))
    }
  }

  fun openOcrReview(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (draft.document.pages.isEmpty()) return
    val safeIndex = pageIndex.coerceIn(0, draft.document.pages.lastIndex)
    val page = draft.document.pages[safeIndex]
    reviewOcrJob?.cancel()
    _state.update {
      it.copy(
        screen = AppScreen.OcrReview(safeIndex),
        reviewState =
          OcrReviewUiState(
            isRunningOcr = false,
            errorMessage = null,
            textSyncVersion = it.reviewState.textSyncVersion + 1,
          ),
      )
    }
    // If page has no text yet, auto-start on-device Tesseract OCR immediately.
    if (page.extractedText.isNullOrBlank()) {
      runOcrForReviewPage(safeIndex)
    }
  }

  fun closeOcrReview(pageIndex: Int) {
    cancelReviewOcrInternal(showToast = false)
    _state.update {
      it.copy(
        screen = AppScreen.DocumentViewer(pageIndex),
        reviewState = it.reviewState.copy(isRunningOcr = false, errorMessage = null),
      )
    }
  }

  fun cancelReviewOcr() {
    cancelReviewOcrInternal(showToast = true)
  }

  private fun cancelReviewOcrInternal(showToast: Boolean) {
    val wasRunning = reviewOcrJob?.isActive == true || _state.value.reviewState.isRunningOcr
    tesseractEngine.cancel()
    reviewOcrJob?.cancel()
    reviewOcrJob = null
    if (wasRunning) {
      _state.update { it.copy(reviewState = it.reviewState.copy(isRunningOcr = false)) }
      if (showToast) {
        emitSnackbar(appContext.getString(R.string.review_ocr_cancelled))
      }
    }
  }

  fun runOcrForReviewPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val doc = draft.document
    val page = doc.pages.getOrNull(pageIndex) ?: return

    reviewOcrJob?.cancel()
    reviewOcrJob =
      viewModelScope.launch {
        val prepMsg = tesseractPrepMessage(tesseractEngine)
        tesseractReleaseJob?.cancel()
        _state.update {
          it.copy(
            reviewState =
              it.reviewState.copy(isRunningOcr = true, errorMessage = null, statusMessage = prepMsg),
          )
        }
        try {
          val processed =
            withContext(Dispatchers.IO) {
              tesseractEngine.prepare()
              val file = repository.pageFile(doc.id, page.fileName)
              val bitmap =
                ImageProcessor.loadProcessedBitmap(
                  file = file,
                  rotationDegrees = page.rotationDegrees,
                  filter = page.effectiveFilter(doc.filter),
                  maxDimension = 2200,
                  useCache = false,
                ) ?: throw OcrFailureException(appContext.getString(R.string.ocr_error_bitmap_load))
              try {
                runOnDeviceOcrWithDictionary(bitmap)
              } finally {
                bitmap.recycle()
              }
            }
          ensureActive()

          _state.update { current ->
            val currentDraft = current.activeDraft ?: return@update current
            val updatedDoc =
              if (currentDraft.document.id == doc.id) {
                currentDraft.document.copy(
                  pages =
                    currentDraft.document.pages.mapIndexed { idx, p ->
                      if (idx != pageIndex) p
                      else {
                        p.copy(
                          previousExtractedText =
                            if (!p.extractedText.isNullOrBlank()) p.extractedText
                            else p.previousExtractedText,
                          extractedText = processed.text.takeIf { it.isNotBlank() },
                          ocrSource = OcrEngine.ON_DEVICE,
                          lowConfidenceWords = processed.lowConfidenceWords,
                          ocrMeanConfidence = processed.meanConfidence,
                        )
                      }
                    }
                )
              } else currentDraft.document
            val updatedDocs =
              if (!currentDraft.isNewDocument) {
                current.documents.map { if (it.id == updatedDoc.id) updatedDoc else it }
              } else current.documents
            current.copy(
              documents = updatedDocs,
              activeDraft = currentDraft.copy(document = updatedDoc),
              reviewState =
                OcrReviewUiState(
                  isRunningOcr = false,
                  errorMessage = null,
                  textSyncVersion = current.reviewState.textSyncVersion + 1,
                ),
            )
          }
          if (_state.value.activeDraft?.isNewDocument == false) {
            persistLibrary()
          }
          if (processed.correctedCount > 0) {
            emitSnackbar(appContext.getString(R.string.dict_corrected_count_format, processed.correctedCount))
          }
        } catch (_: CancellationException) {
          _state.update { it.copy(reviewState = it.reviewState.copy(isRunningOcr = false)) }
        } catch (e: OcrFailureException) {
          _state.update {
            it.copy(
              reviewState = it.reviewState.copy(isRunningOcr = false, errorMessage = e.userMessage),
            )
          }
        } catch (_: Throwable) {
          _state.update {
            it.copy(
              reviewState =
                it.reviewState.copy(
                  isRunningOcr = false,
                  errorMessage = appContext.getString(R.string.ocr_error_generic),
                ),
            )
          }
        } finally {
          scheduleTesseractRelease()
        }
      }
  }

  fun saveOcrReviewEdit(pageIndex: Int, newText: String) {
    val draft = _state.value.activeDraft ?: return
    val currentPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val priorText = currentPage.extractedText.orEmpty()
    val cleanedNew = newText.trim().takeIf { it.isNotBlank() }
    val changed = newText != priorText

    _state.update { current ->
      val currentDraft = current.activeDraft ?: return@update current
      val updatedDoc =
        currentDraft.document.copy(
          pages =
            currentDraft.document.pages.mapIndexed { idx, p ->
              if (idx != pageIndex) p
              else {
                p.copy(
                  previousExtractedText = if (changed) priorText else p.previousExtractedText,
                  extractedText = cleanedNew,
                  lowConfidenceWords = if (changed) emptyList() else p.lowConfidenceWords,
                  ocrMeanConfidence = if (changed) null else p.ocrMeanConfidence,
                )
              }
            }
        )
      val updatedDocs =
        if (!currentDraft.isNewDocument) {
          current.documents.map { if (it.id == updatedDoc.id) updatedDoc else it }
        } else current.documents
      current.copy(
        documents = updatedDocs,
        activeDraft = currentDraft.copy(document = updatedDoc),
        reviewState =
          current.reviewState.copy(
            textSyncVersion = current.reviewState.textSyncVersion + 1,
          ),
      )
    }
    if (_state.value.activeDraft?.isNewDocument == false) {
      persistLibrary()
    }
    emitSnackbar(appContext.getString(R.string.review_saved_toast))
  }

  fun undoOcrReviewEdit(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val page = draft.document.pages.getOrNull(pageIndex) ?: return
    val restored = page.previousExtractedText ?: return

    _state.update { current ->
      val currentDraft = current.activeDraft ?: return@update current
      val updatedDoc =
        currentDraft.document.copy(
          pages =
            currentDraft.document.pages.mapIndexed { idx, p ->
              if (idx != pageIndex) p
              else {
                p.copy(
                  extractedText = restored.takeIf { it.isNotBlank() },
                  previousExtractedText = null,
                  lowConfidenceWords = emptyList(),
                  ocrMeanConfidence = null,
                )
              }
            }
        )
      val updatedDocs =
        if (!currentDraft.isNewDocument) {
          current.documents.map { if (it.id == updatedDoc.id) updatedDoc else it }
        } else current.documents
      current.copy(
        documents = updatedDocs,
        activeDraft = currentDraft.copy(document = updatedDoc),
        reviewState =
          current.reviewState.copy(
            textSyncVersion = current.reviewState.textSyncVersion + 1,
          ),
      )
    }
    if (_state.value.activeDraft?.isNewDocument == false) {
      persistLibrary()
    }
    emitSnackbar(appContext.getString(R.string.review_undone_toast))
  }

  fun openInspectionDictionary() {
    _state.update {
      it.copy(
        screen = AppScreen.InspectionDictionary,
        dictEnabled = dictionaryPreferences.isEnabled(),
        dictTerms = dictionaryPreferences.getTerms(),
      )
    }
  }

  fun closeInspectionDictionary() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun setDictionaryEnabled(enabled: Boolean) {
    dictionaryPreferences.setEnabled(enabled)
    _state.update { it.copy(dictEnabled = enabled) }
  }

  fun addDictionaryTerm(rawTerm: String): Boolean {
    val added = dictionaryPreferences.addTerm(rawTerm)
    if (added) {
      _state.update { it.copy(dictTerms = dictionaryPreferences.getTerms()) }
    }
    return added
  }

  fun removeDictionaryTerm(term: String) {
    dictionaryPreferences.removeTerm(term)
    _state.update { it.copy(dictTerms = dictionaryPreferences.getTerms()) }
  }

  // endregion

  // region Biometric unlock («قفل بالبصمة»)

  fun setBiometricUnlockEnabled(enabled: Boolean) {
    biometricPreferences.setEnabled(enabled)
    _state.update { it.copy(biometricEnabled = enabled) }
  }

  fun unlockDocumentWithBiometric(doc: ScannedDocument, initialPageIndex: Int) {
    val now = System.currentTimeMillis()
    val currentAttempt = _state.value.lockAttempts[doc.id] ?: LockAttemptState()
    if (now < currentAttempt.lockoutUntilEpochMs) return
    _state.update { current ->
      val latestDoc = current.documents.firstOrNull { it.id == doc.id } ?: doc
      current.copy(
        lockBusy = false,
        lockPrompt = null,
        lockErrorText = null,
        lockAttempts = current.lockAttempts - doc.id,
        sessionUnlockedDocIds = current.sessionUnlockedDocIds + doc.id,
        activeDraft = ActiveDraft(document = latestDoc, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.DocumentViewer(
          initialPageIndex.coerceIn(0, (latestDoc.pages.size - 1).coerceAtLeast(0))
        ),
      )
    }
  }

  // endregion

  // region 30-Day Trash («سلة المحذوفات»)

  fun openTrashScreen() {
    _state.update { it.copy(selectedDocIds = emptySet(), screen = AppScreen.Trash) }
  }

  fun closeTrashScreen() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun restoreTrashedDocument(docId: String) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val restoredDoc = repository.restoreDocumentFromTrash(docId)
      if (restoredDoc != null) {
        val currentState = _state.value
        val updatedFolders =
          if (!restoredDoc.folder.isNullOrBlank() && currentState.folders.none { it == restoredDoc.folder }) {
            currentState.folders + restoredDoc.folder
          } else {
            currentState.folders
          }
        val updatedDocs =
          (listOf(restoredDoc) + currentState.documents.filterNot { it.id == docId })
            .sortedByDescending { it.createdAt }
        val updatedTrash = currentState.trashedDocuments.filterNot { it.document.id == docId }
        repository.saveLibrary(
          LibraryData(
            documents = updatedDocs,
            folders = updatedFolders,
            archivedFolders = currentState.archivedFolders,
          )
        )
        val stats = computeFullStorageStats(updatedDocs, trashCountOverride = updatedTrash.size)
        _state.update {
          it.copy(
            isBusy = false,
            documents = updatedDocs,
            folders = updatedFolders,
            trashedDocuments = updatedTrash,
            // Restored locked documents stay locked until authenticated again.
            sessionUnlockedDocIds = it.sessionUnlockedDocIds - docId,
            storageStats = stats,
          )
        }
        emitSnackbar(appContext.getString(R.string.trash_restored_message))
      } else {
        _state.update { it.copy(isBusy = false) }
      }
    }
  }

  fun permanentlyDeleteTrashedDocument(docId: String) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      repository.permanentlyDeleteFromTrash(docId)
      val updatedTrash = _state.value.trashedDocuments.filterNot { it.document.id == docId }
      val stats = computeFullStorageStats(_state.value.documents, trashCountOverride = updatedTrash.size)
      _state.update {
        it.copy(
          isBusy = false,
          trashedDocuments = updatedTrash,
          storageStats = stats,
        )
      }
      emitSnackbar(appContext.getString(R.string.trash_permanent_deleted_message))
    }
  }

  // endregion

  // region Encrypted Backup & Restore («نسخة احتياطية»)

  fun openBackupScreen() {
    _state.update {
      it.copy(
        backupState = it.backupState.copy(errorText = null, restorePasswordError = null),
        screen = AppScreen.Backup,
      )
    }
  }

  fun closeBackupScreen() {
    val staging = _state.value.backupState.previewSummary?.stagingDirPath
    BackupArchiveManager.discardStaging(staging)
    _state.update {
      it.copy(
        backupState = BackupUiState(),
        screen = AppScreen.MainTabs,
      )
    }
  }

  fun createEncryptedBackup(password: String) {
    if (_state.value.backupState.isRunning) return
    backupCancelled.set(false)
    val snapshot = _state.value
    backupJob =
      viewModelScope.launch {
        _state.update {
          it.copy(
            backupState = BackupUiState(
              isRunning = true,
              statusText = appContext.getString(R.string.backup_progress_creating),
              progress = 0.02f,
            )
          )
        }
        val outcome =
          BackupArchiveManager.createEncryptedBackup(
            context = appContext,
            password = password,
            dictEnabled = snapshot.dictEnabled,
            dictTerms = snapshot.dictTerms,
            isCancelled = { backupCancelled.get() },
            onProgress = { fraction ->
              _state.update { current ->
                current.copy(backupState = current.backupState.copy(progress = fraction))
              }
            },
          )
        when (outcome) {
          is BackupCreateOutcome.Success -> {
            backupPreferences.setLastBackupEpochMs(outcome.createdAtEpochMs)
            val stats = computeFullStorageStats(_state.value.documents)
            _state.update {
              it.copy(
                lastBackupEpochMs = outcome.createdAtEpochMs,
                storageStats = stats,
                backupState = BackupUiState(
                  lastCreatedFilePath = outcome.file.absolutePath,
                  lastCreatedDisplayName = outcome.displayName,
                  lastCreatedSizeBytes = outcome.fileSizeBytes,
                  savedToPublicDownloads = outcome.downloadsUri != null,
                ),
              )
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
              _safSaveEvents.emit(
                SafSaveRequest(
                  sourceFilePath = outcome.file.absolutePath,
                  suggestedFileName = outcome.displayName,
                  mimeType = BackupArchiveManager.MIME_TYPE,
                )
              )
            }
            emitSnackbar(
              message = appContext.getString(R.string.backup_success_title),
              sharePayload = PendingShare.BackupArchive(outcome.file.absolutePath, outcome.displayName),
            )
          }
          is BackupCreateOutcome.Failure -> {
            val msgRes =
              when (outcome.reason) {
                BackupFailureReason.CANCELLED -> R.string.backup_cancelled_message
                BackupFailureReason.EMPTY_LIBRARY -> R.string.backup_error_empty_library
                BackupFailureReason.WRONG_FILE_FORMAT -> R.string.backup_error_wrong_format
                BackupFailureReason.WRONG_PASSWORD_OR_CORRUPT -> R.string.backup_error_wrong_password
                BackupFailureReason.IO_ERROR -> R.string.backup_error_io
              }
            _state.update {
              it.copy(
                backupState = BackupUiState(
                  errorText =
                    if (outcome.reason == BackupFailureReason.CANCELLED) null
                    else appContext.getString(msgRes)
                )
              )
            }
            if (outcome.reason == BackupFailureReason.CANCELLED) {
              emitSnackbar(appContext.getString(msgRes))
            }
          }
        }
      }
  }

  fun onBackupFileSelected(uri: Uri) {
    val prevStaging = _state.value.backupState.previewSummary?.stagingDirPath
    BackupArchiveManager.discardStaging(prevStaging)
    _state.update {
      it.copy(
        backupState = it.backupState.copy(
          pendingRestoreUri = uri,
          restorePasswordError = null,
          errorText = null,
          previewSummary = null,
        )
      )
    }
  }

  fun dismissRestorePasswordPrompt() {
    _state.update {
      it.copy(
        backupState = it.backupState.copy(
          pendingRestoreUri = null,
          restorePasswordError = null,
        )
      )
    }
  }

  fun inspectSelectedBackup(password: String) {
    val uri = _state.value.backupState.pendingRestoreUri ?: return
    if (_state.value.backupState.isRunning) return
    backupCancelled.set(false)
    backupJob =
      viewModelScope.launch {
        _state.update {
          it.copy(
            backupState = it.backupState.copy(
              isRunning = true,
              statusText = appContext.getString(R.string.backup_progress_inspecting),
              progress = 0.04f,
              restorePasswordError = null,
              errorText = null,
            )
          )
        }
        val outcome =
          BackupArchiveManager.inspectEncryptedBackup(
            context = appContext,
            sourceUri = uri,
            password = password,
            isCancelled = { backupCancelled.get() },
            onProgress = { fraction ->
              _state.update { current ->
                current.copy(backupState = current.backupState.copy(progress = fraction))
              }
            },
          )
        when (outcome) {
          is BackupInspectOutcome.Success -> {
            _state.update {
              it.copy(
                backupState = it.backupState.copy(
                  isRunning = false,
                  progress = 0f,
                  statusText = "",
                  pendingRestoreUri = null,
                  restorePasswordError = null,
                  previewSummary = outcome.summary,
                )
              )
            }
          }
          is BackupInspectOutcome.Failure -> {
            val msgRes =
              when (outcome.reason) {
                BackupFailureReason.CANCELLED -> R.string.backup_cancelled_message
                BackupFailureReason.WRONG_FILE_FORMAT -> R.string.backup_error_wrong_format
                BackupFailureReason.WRONG_PASSWORD_OR_CORRUPT -> R.string.backup_error_wrong_password
                BackupFailureReason.IO_ERROR -> R.string.backup_error_io
                BackupFailureReason.EMPTY_LIBRARY -> R.string.backup_error_empty_library
              }
            val msg = appContext.getString(msgRes)
            _state.update {
              it.copy(
                backupState = it.backupState.copy(
                  isRunning = false,
                  progress = 0f,
                  statusText = "",
                  pendingRestoreUri =
                    if (outcome.reason == BackupFailureReason.WRONG_PASSWORD_OR_CORRUPT) uri
                    else null,
                  restorePasswordError =
                    if (outcome.reason == BackupFailureReason.WRONG_PASSWORD_OR_CORRUPT) msg
                    else null,
                  errorText =
                    if (
                      outcome.reason == BackupFailureReason.CANCELLED ||
                        outcome.reason == BackupFailureReason.WRONG_PASSWORD_OR_CORRUPT
                    ) null
                    else msg,
                )
              )
            }
            if (outcome.reason == BackupFailureReason.CANCELLED) {
              emitSnackbar(msg)
            }
          }
        }
      }
  }

  fun applyBackupRestore(mode: BackupRestoreMode) {
    val summary = _state.value.backupState.previewSummary ?: return
    if (_state.value.backupState.isRunning) return
    viewModelScope.launch {
      _state.update {
        it.copy(
          backupState = it.backupState.copy(
            isRunning = true,
            statusText = appContext.getString(R.string.backup_progress_restoring),
            progress = 0.5f,
            errorText = null,
          )
        )
      }
      val ok =
        BackupArchiveManager.applyRestoreFromStaging(
          context = appContext,
          stagingDirPath = summary.stagingDirPath,
          mode = mode,
          dictionaryPreferences = dictionaryPreferences,
        )
      if (ok) {
        val library = repository.loadLibrary()
        val trash = repository.loadTrash()
        val sigs = signatureRepository.loadSignatures()
        val sigBytes = signatureRepository.computeSignaturesBytes()
        val stats =
          repository.computeStorageStats(
            documents = library.documents,
            signaturesCount = sigs.size,
            signaturesBytes = sigBytes,
            trashCount = trash.size,
          )
        _state.update {
          it.copy(
            documents = library.documents,
            folders = library.folders,
            archivedFolders = library.archivedFolders,
            trashedDocuments = trash,
            savedSignatures = sigs,
            dictEnabled = dictionaryPreferences.isEnabled(),
            dictTerms = dictionaryPreferences.getTerms(),
            storageStats = stats,
            selectedDocIds = emptySet(),
            sessionUnlockedDocIds =
              if (mode == BackupRestoreMode.REPLACE_ALL) emptySet()
              else it.sessionUnlockedDocIds,
            backupState = BackupUiState(),
          )
        }
        emitSnackbar(
          appContext.getString(
            if (mode == BackupRestoreMode.MERGE) R.string.backup_merge_done
            else R.string.backup_replace_done
          )
        )
      } else {
        _state.update {
          it.copy(
            backupState = BackupUiState(
              errorText = appContext.getString(R.string.backup_restore_failed)
            )
          )
        }
      }
    }
  }

  fun dismissBackupPreview() {
    val staging = _state.value.backupState.previewSummary?.stagingDirPath
    BackupArchiveManager.discardStaging(staging)
    _state.update {
      it.copy(backupState = it.backupState.copy(previewSummary = null))
    }
  }

  fun cancelBackupOperation() {
    backupCancelled.set(true)
    backupJob?.cancel()
  }

  fun dismissBackupError() {
    _state.update { it.copy(backupState = it.backupState.copy(errorText = null)) }
  }

  fun shareCreatedBackup(filePath: String, displayName: String) {
    viewModelScope.launch {
      _directShareEvents.emit(PendingShare.BackupArchive(filePath, displayName))
    }
  }

  // endregion

  // region Capture Improvements (Flattening, Glare Retake, Auto-Orientation, PDF Import, Rapid Batch)

  fun setAfterScanAction(action: AfterScanAction) {
    scanBehaviorPreferences.setAfterScanAction(action)
    _state.update { it.copy(afterScanAction = action) }
  }

  fun prepareRetakePage(pageIndex: Int) {
    _state.update { it.copy(retakePageIndex = pageIndex) }
  }

  fun onRetakePageScanCompleted(uris: List<Uri>) {
    val draft = _state.value.activeDraft
    val idx = _state.value.retakePageIndex
    _state.update { it.copy(retakePageIndex = null) }
    if (draft == null || idx == null || idx !in draft.document.pages.indices) {
      if (uris.isNotEmpty()) onAppendScanCompleted(uris)
      return
    }
    if (uris.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.scan_no_pages))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val imported =
        repository.importScannedUris(
          targetDocId = draft.document.id,
          uris = listOf(uris.first()),
          isStagedDraft = true,
        )
      val replacement = imported.firstOrNull()
      if (replacement == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.scan_error_generic))
        return@launch
      }
      _state.update { current ->
        val curDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
        if (idx !in curDraft.document.pages.indices) return@update current.copy(isBusy = false)
        val mutable = curDraft.document.pages.toMutableList()
        val oldLabel = mutable[idx].label
        mutable[idx] = replacement.copy(label = oldLabel)
        current.copy(
          isBusy = false,
          activeDraft = curDraft.copy(
            document = curDraft.document.copy(pages = mutable),
            hasUnsavedChanges = true,
          ),
          screen = AppScreen.DocumentViewer(idx),
        )
      }
      emitSnackbar(appContext.getString(R.string.glare_retake_replaced))
    }
  }

  fun openFlattenForLatestDocument() {
    val latestDoc = _state.value.documents.maxByOrNull { it.createdAt }
    if (latestDoc == null || latestDoc.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.flatten_no_document))
      return
    }
    if (_state.value.isEffectivelyLocked(latestDoc)) {
      emitSnackbar(appContext.getString(R.string.doc_locked_blocked_action))
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = latestDoc, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.DocumentViewer(0),
      )
    }
    flattenPage(0)
  }

  fun flattenPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val page = draft.document.pages.getOrNull(pageIndex) ?: return
    if (_state.value.isFlatteningPage) return

    viewModelScope.launch {
      _state.update { it.copy(isFlatteningPage = true) }
      val effectiveFilter = page.effectiveFilter(draft.document.filter)
      val (outcome, newFileName) =
        repository.saveFlattenedPage(
          docId = draft.document.id,
          sourceFileName = page.fileName,
          sourceRotationDegrees = page.rotationDegrees,
          effectiveFilter = effectiveFilter,
        )
      when (outcome) {
        FlattenOutcome.AlreadyEven -> {
          _state.update { it.copy(isFlatteningPage = false) }
          emitSnackbar(appContext.getString(R.string.flatten_already_even))
        }
        FlattenOutcome.Error -> {
          _state.update { it.copy(isFlatteningPage = false) }
          emitSnackbar(appContext.getString(R.string.flatten_error))
        }
        FlattenOutcome.Success -> {
          if (newFileName == null) {
            _state.update { it.copy(isFlatteningPage = false) }
            emitSnackbar(appContext.getString(R.string.flatten_error))
            return@launch
          }
          _state.update { current ->
            val curDraft = current.activeDraft ?: return@update current.copy(isFlatteningPage = false)
            if (pageIndex !in curDraft.document.pages.indices) {
              return@update current.copy(isFlatteningPage = false)
            }
            val mutable = curDraft.document.pages.toMutableList()
            val target = mutable[pageIndex]
            mutable[pageIndex] =
              target.copy(
                fileName = newFileName,
                rotationDegrees = 0,
                filterOverride = ScanFilter.ORIGINAL,
                preFlattenFileName = if (target.hasPreFlattenBackup) target.preFlattenFileName else target.fileName,
                preFlattenRotationDegrees = if (target.hasPreFlattenBackup) target.preFlattenRotationDegrees else target.rotationDegrees,
                preFlattenFilterOverride = if (target.hasPreFlattenBackup) target.preFlattenFilterOverride else target.filterOverride,
                isFlattened = true,
              )
            current.copy(
              isFlatteningPage = false,
              activeDraft = curDraft.copy(
                document = curDraft.document.copy(pages = mutable),
                hasUnsavedChanges = true,
              ),
            )
          }
          emitSnackbar(appContext.getString(R.string.flatten_applied_message))
        }
      }
    }
  }

  fun undoFlattenPage(pageIndex: Int) {
    _state.update { current ->
      val curDraft = current.activeDraft ?: return@update current
      val page = curDraft.document.pages.getOrNull(pageIndex) ?: return@update current
      val backupName = page.preFlattenFileName ?: return@update current
      val mutable = curDraft.document.pages.toMutableList()
      mutable[pageIndex] =
        page.copy(
          fileName = backupName,
          rotationDegrees = page.preFlattenRotationDegrees,
          filterOverride = page.preFlattenFilterOverride,
          preFlattenFileName = null,
          preFlattenRotationDegrees = 0,
          preFlattenFilterOverride = null,
          isFlattened = false,
        )
      current.copy(
        activeDraft = curDraft.copy(
          document = curDraft.document.copy(pages = mutable),
          hasUnsavedChanges = true,
        ),
      )
    }
    emitSnackbar(appContext.getString(R.string.flatten_restored_message))
  }

  fun autoFixPageOrientation(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val page = draft.document.pages.getOrNull(pageIndex) ?: return
    if (_state.value.orientationFixProgress.isRunning) return

    orientationFixCancelled.set(false)
    orientationFixJob?.cancel()
    orientationFixJob =
      viewModelScope.launch {
        _state.update {
          it.copy(orientationFixProgress = OrientationFixProgressState(isRunning = true, step = 1, totalSteps = 4))
        }
        val file = repository.pageFile(draft.document.id, page.fileName)
        tesseractReleaseJob?.cancel()
        val outcome =
          withContext(Dispatchers.Default) {
            try {
              tesseractEngine.prepare()
            } catch (_: Exception) {
              return@withContext OrientationFixOutcome.Error
            }
            OrientationDetector.detectBestRotation(
              file = file,
              currentRotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(draft.document.filter),
              engine = tesseractEngine,
              isCancelled = { orientationFixCancelled.get() },
              onProgress = { step, total ->
                _state.update { st ->
                  st.copy(
                    orientationFixProgress = OrientationFixProgressState(
                      isRunning = true,
                      step = step,
                      totalSteps = total,
                    )
                  )
                }
              },
            )
          }
        scheduleTesseractRelease()
        _state.update { it.copy(orientationFixProgress = OrientationFixProgressState()) }
        when (outcome) {
          is OrientationFixOutcome.Cancelled ->
            emitSnackbar(appContext.getString(R.string.auto_rotate_cancelled))
          is OrientationFixOutcome.Error ->
            emitSnackbar(appContext.getString(R.string.auto_rotate_error))
          is OrientationFixOutcome.AlreadyCorrect ->
            emitSnackbar(appContext.getString(R.string.auto_rotate_already_correct))
          is OrientationFixOutcome.RotateTo -> {
            _state.update { current ->
              val curDraft = current.activeDraft ?: return@update current
              if (pageIndex !in curDraft.document.pages.indices) return@update current
              val mutable = curDraft.document.pages.toMutableList()
              val target = mutable[pageIndex]
              mutable[pageIndex] =
                target.copy(
                  preAutoRotateDegrees = target.rotationDegrees,
                  rotationDegrees = outcome.newAbsoluteRotation,
                )
              current.copy(
                activeDraft = curDraft.copy(
                  document = curDraft.document.copy(pages = mutable),
                  hasUnsavedChanges = true,
                ),
              )
            }
            emitSnackbar(appContext.getString(R.string.auto_rotate_applied))
          }
        }
      }
  }

  fun cancelOrientationFix() {
    orientationFixCancelled.set(true)
    tesseractEngine.cancel()
    orientationFixJob?.cancel()
    _state.update { it.copy(orientationFixProgress = OrientationFixProgressState()) }
  }

  fun undoAutoRotatePage(pageIndex: Int) {
    _state.update { current ->
      val curDraft = current.activeDraft ?: return@update current
      val page = curDraft.document.pages.getOrNull(pageIndex) ?: return@update current
      val prevDegrees = page.preAutoRotateDegrees ?: return@update current
      val mutable = curDraft.document.pages.toMutableList()
      mutable[pageIndex] =
        page.copy(
          rotationDegrees = prevDegrees,
          preAutoRotateDegrees = null,
        )
      current.copy(
        activeDraft = curDraft.copy(
          document = curDraft.document.copy(pages = mutable),
          hasUnsavedChanges = true,
        ),
      )
    }
    emitSnackbar(appContext.getString(R.string.auto_rotate_restored))
  }

  fun onPdfPickedForImport(uri: Uri, targetOpenDocument: Boolean) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val outcome =
        withContext(Dispatchers.IO) {
          PdfPageImporter.inspectPdfPageCount(appContext, uri)
        }
      _state.update { it.copy(isBusy = false) }
      when (outcome) {
        is PdfInspectOutcome.Failure -> {
          val msgRes =
            if (outcome.kind == PdfImportErrorKind.PASSWORD_PROTECTED) {
              R.string.pdf_import_error_password
            } else {
              R.string.pdf_import_error_unreadable
            }
          emitSnackbar(appContext.getString(msgRes))
        }
        is PdfInspectOutcome.Success -> {
          val existingCount =
            if (targetOpenDocument) _state.value.activeDraft?.document?.pageCount ?: 0 else 0
          val remaining = (MAX_DOCUMENT_PAGES - existingCount).coerceAtLeast(0)
          if (remaining == 0) {
            emitSnackbar(appContext.getString(R.string.pdf_import_error_limit, MAX_DOCUMENT_PAGES))
            return@launch
          }
          val willImport = minOf(outcome.pageCount, remaining)
          _state.update {
            it.copy(
              pdfImportPreview =
                PdfImportPreviewState(
                  uri = uri,
                  totalPagesInPdf = outcome.pageCount,
                  willImportCount = willImport,
                  targetOpenDocument = targetOpenDocument,
                )
            )
          }
        }
      }
    }
  }

  fun dismissPdfImportPreview() {
    _state.update { it.copy(pdfImportPreview = null) }
  }

  fun confirmPdfImport() {
    val preview = _state.value.pdfImportPreview ?: return
    _state.update { it.copy(pdfImportPreview = null) }
    pdfImportCancelled.set(false)
    pdfImportJob?.cancel()

    val existingDraft = if (preview.targetOpenDocument) _state.value.activeDraft else null
    val docId = existingDraft?.document?.id ?: UUID.randomUUID().toString()
    val isAppending = existingDraft != null

    pdfImportJob =
      viewModelScope.launch {
        _state.update {
          it.copy(
            pdfImportProgress =
              PdfImportProgressState(
                isRunning = true,
                currentPage = 1,
                totalPages = preview.willImportCount,
              )
          )
        }
        val outcome =
          repository.importPdfPagesToDoc(
            targetDocId = docId,
            uri = preview.uri,
            isStagedDraft = true,
            maxPagesToImport = preview.willImportCount,
            isCancelled = { pdfImportCancelled.get() },
            onProgress = { cur, total ->
              _state.update { st ->
                st.copy(
                  pdfImportProgress =
                    PdfImportProgressState(isRunning = true, currentPage = cur, totalPages = total)
                )
              }
            },
          )
        _state.update { it.copy(pdfImportProgress = PdfImportProgressState()) }

        when (outcome) {
          is PdfImportOutcome.Cancelled -> {
            if (!isAppending) {
              repository.discardStagedDraft(docId)
            }
            emitSnackbar(appContext.getString(R.string.pdf_import_cancelled))
          }
          is PdfImportOutcome.Failure -> {
            if (!isAppending) {
              repository.discardStagedDraft(docId)
            }
            val msgRes =
              if (outcome.kind == PdfImportErrorKind.PASSWORD_PROTECTED) {
                R.string.pdf_import_error_password
              } else {
                R.string.pdf_import_error_unreadable
              }
            emitSnackbar(appContext.getString(msgRes))
          }
          is PdfImportOutcome.Success -> {
            if (outcome.pages.isEmpty()) {
              emitSnackbar(appContext.getString(R.string.pdf_import_error_unreadable))
              return@launch
            }
            if (isAppending && existingDraft != null) {
              _state.update { current ->
                val curDraft = current.activeDraft ?: return@update current
                val updatedPages = curDraft.document.pages + outcome.pages
                current.copy(
                  activeDraft = curDraft.copy(
                    document = curDraft.document.copy(pages = updatedPages),
                    hasUnsavedChanges = true,
                  ),
                  screen = AppScreen.DocumentViewer(updatedPages.lastIndex),
                )
              }
            } else {
              val now = System.currentTimeMillis()
              val docName =
                "${appContext.getString(R.string.pdf_import_default_name)} - ${ArabicUtils.formatArabicDate(now)}"
              val newDoc =
                ScannedDocument(
                  id = docId,
                  name = docName,
                  folder = resolveTargetFolderForNewScan(),
                  createdAt = now,
                  filter = _state.value.defaultFilter ?: ScanFilter.ORIGINAL,
                  pages = outcome.pages,
                )
              _state.update {
                it.copy(
                  activeDraft =
                    ActiveDraft(
                      document = newDoc,
                      isNewDocument = true,
                      hasUnsavedChanges = true,
                      typeHint = appContext.getString(R.string.pdf_import_default_name),
                    ),
                  screen = AppScreen.DocumentViewer(0),
                  showReviewBatchBar = false,
                )
              }
            }
            emitSnackbar(appContext.getString(R.string.pdf_import_success, outcome.pages.size))
          }
        }
      }
  }

  fun cancelPdfImport() {
    pdfImportCancelled.set(true)
    pdfImportJob?.cancel()
  }

  // endregion

  // region Official-paper inspector tools (Redaction, Case Bundle, Receipt, Text Stamps)

  fun receiptSignatureFile(fileName: String): File = receiptRepository.signatureFile(fileName)

  // ---- 1) Redaction («تظليل البيانات») ----

  fun openRedactionForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (draft.document.pages.isEmpty()) return
    val safe = pageIndex.coerceIn(0, draft.document.pages.lastIndex)
    _state.update { it.copy(screen = AppScreen.Redaction(safe)) }
  }

  fun openRedactionForLatestDocument() {
    val doc = _state.value.documents.firstOrNull { !_state.value.isEffectivelyLocked(it) && it.pages.isNotEmpty() }
    if (doc == null) {
      emitSnackbar(appContext.getString(R.string.redaction_no_document))
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = doc, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.Redaction(0),
      )
    }
  }

  fun saveRedactedCopy(pageIndex: Int, boxes: List<RedactionBox>) {
    val draft = _state.value.activeDraft ?: return
    val page = draft.document.pages.getOrNull(pageIndex) ?: return
    if (boxes.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.redaction_no_boxes_error))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val newDocId = UUID.randomUUID().toString()
      val redactedPage =
        repository.saveRedactedPageToNewDoc(
          newDocId = newDocId,
          sourceDocId = draft.document.id,
          sourceFileName = page.fileName,
          sourceRotationDegrees = page.rotationDegrees,
          effectiveFilter = page.effectiveFilter(draft.document.filter),
          boxes = boxes,
        )
      if (redactedPage == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.redaction_save_error))
        return@launch
      }
      val newDocName =
        "${draft.document.name} - ${appContext.getString(R.string.redaction_copy_suffix)}"
      val newDoc =
        ScannedDocument(
          id = newDocId,
          name = newDocName,
          folder = draft.document.folder,
          createdAt = System.currentTimeMillis(),
          filter = ScanFilter.ORIGINAL,
          pages = listOf(redactedPage),
        )
      val updatedDocs = listOf(newDoc) + _state.value.documents
      _state.update {
        it.copy(
          isBusy = false,
          documents = updatedDocs,
          activeDraft = ActiveDraft(document = newDoc, isNewDocument = false, hasUnsavedChanges = false),
          screen = AppScreen.DocumentViewer(0),
        )
      }
      persistLibrary()
      emitSnackbar(appContext.getString(R.string.redaction_saved_copy_success))
    }
  }

  fun exportRedactedPdf(pageIndex: Int, boxes: List<RedactionBox>) {
    val draft = _state.value.activeDraft ?: return
    val page = draft.document.pages.getOrNull(pageIndex) ?: return
    if (boxes.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.redaction_no_boxes_error))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val baseName = "${draft.document.name} - ${appContext.getString(R.string.redaction_copy_suffix)}"
      val pdfFile =
        repository.exportRedactedSinglePdf(
          displayBaseName = baseName,
          sourceDocId = draft.document.id,
          sourceFileName = page.fileName,
          sourceRotationDegrees = page.rotationDegrees,
          effectiveFilter = page.effectiveFilter(draft.document.filter),
          boxes = boxes,
        )
      _state.update { it.copy(isBusy = false) }
      if (pdfFile == null) {
        emitSnackbar(appContext.getString(R.string.redaction_save_error))
      } else {
        val share = PendingShare.Pdf(pdfFile.absolutePath, baseName)
        emitSnackbar(appContext.getString(R.string.redaction_pdf_saved_success), share)
      }
    }
  }

  // ---- 2) Case Bundle («ملف القضية») ----

  fun openCaseBundle(preselectedIds: List<String> = emptyList()) {
    val unlocked = _state.value.documents.filter { !_state.value.isEffectivelyLocked(it) && it.pages.isNotEmpty() }
    if (unlocked.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.case_bundle_no_unlocked_docs))
      return
    }
    val validPre = preselectedIds.filter { id -> unlocked.any { it.id == id } }
    _state.update {
      it.copy(
        selectedDocIds = emptySet(),
        screen = AppScreen.CaseBundle(preselectedDocIds = validPre),
      )
    }
  }

  fun buildCaseBundle(bundleTitle: String, dateLine: String, orderedDocs: List<ScannedDocument>) {
    if (orderedDocs.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.case_bundle_empty_selection))
      return
    }
    caseBundleCancelled.set(false)
    caseBundleJob?.cancel()
    caseBundleJob =
      viewModelScope.launch {
        _state.update {
          it.copy(caseBundleProgress = CaseBundleProgressState(isRunning = true, currentDoc = 1, totalDocs = orderedDocs.size))
        }
        val title = bundleTitle.trim().ifEmpty { appContext.getString(R.string.case_bundle_default_name) }
        val date = dateLine.trim().ifEmpty { ArabicUtils.formatArabicDate(System.currentTimeMillis()) }
        val result =
          repository.exportCaseBundlePdf(
            bundleTitle = title,
            dateLine = date,
            documents = orderedDocs,
            isCancelled = { caseBundleCancelled.get() },
            onProgress = { cur, total ->
              _state.update { st ->
                st.copy(caseBundleProgress = CaseBundleProgressState(isRunning = true, currentDoc = cur, totalDocs = total))
              }
            },
          )
        _state.update {
          it.copy(
            caseBundleProgress = CaseBundleProgressState(),
            caseBundleResult = result,
          )
        }
        if (result == null && !caseBundleCancelled.get()) {
          emitSnackbar(appContext.getString(R.string.case_bundle_export_error))
        }
      }
  }

  fun cancelCaseBundle() {
    caseBundleCancelled.set(true)
    caseBundleJob?.cancel()
    _state.update { it.copy(caseBundleProgress = CaseBundleProgressState()) }
  }

  fun dismissCaseBundleResult() {
    _state.update { it.copy(caseBundleResult = null) }
  }

  fun shareCaseBundleResult(result: CaseBundleResult) {
    viewModelScope.launch {
      _directShareEvents.emit(PendingShare.Pdf(result.filePath, result.displayName))
    }
  }

  fun saveCaseBundleToDownloads(result: CaseBundleResult) {
    viewModelScope.launch {
      val src = File(result.filePath)
      val savedUri =
        withContext(Dispatchers.IO) {
          ImageProcessor.savePdfToPublicDownloads(appContext, src, result.displayName)
        }
      if (savedUri != null) {
        emitSnackbar(appContext.getString(R.string.case_bundle_saved_downloads))
      } else {
        _safSaveEvents.tryEmit(SafSaveRequest(result.filePath, "${result.displayName}.pdf", "application/pdf"))
      }
    }
  }

  // ---- 3) Receipt of Original («استلمت الأصل») ----

  fun openReceiptForActiveDraft() {
    val docId = _state.value.activeDraft?.document?.id
    _state.update { it.copy(screen = AppScreen.ReceiptOfOriginal(docId = docId)) }
  }

  fun openReceiptStandalone() {
    val draftId = _state.value.activeDraft?.document?.id
    _state.update { it.copy(screen = AppScreen.ReceiptOfOriginal(docId = draftId)) }
  }

  fun saveReceiptAsNewDocument(
    sourceDocId: String?,
    placement: ReceiptPlacement,
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: android.graphics.Bitmap?,
  ) {
    if (receiverName.isBlank()) {
      emitSnackbar(appContext.getString(R.string.receipt_validation_name))
      return
    }
    if (docDescription.isBlank()) {
      emitSnackbar(appContext.getString(R.string.receipt_validation_desc))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      // Save reusable receipt copy in app-private storage
      receiptRepository.saveReceipt(
        receiverName = receiverName,
        receiverTitle = receiverTitle,
        dateText = dateText,
        docDescription = docDescription,
        pageCountText = pageCountText,
        signatureBitmap = signatureBitmap,
      )
      val updatedReceipts = receiptRepository.loadReceipts()

      val sourceDoc =
        sourceDocId?.let { id ->
          _state.value.activeDraft?.document?.takeIf { it.id == id }
            ?: _state.value.documents.firstOrNull { it.id == id }
        }
      val newDocId = UUID.randomUUID().toString()
      val pages =
        repository.saveReceiptCopyDocument(
          newDocId = newDocId,
          sourceDoc = sourceDoc,
          receiptFirst = placement == ReceiptPlacement.FIRST_PAGE,
          receiverName = receiverName,
          receiverTitle = receiverTitle,
          dateText = dateText,
          docDescription = docDescription,
          pageCountText = pageCountText,
          signatureBitmap = signatureBitmap,
          receiptLabel = appContext.getString(R.string.receipt_page_label),
        )
      if (pages.isNullOrEmpty()) {
        _state.update { it.copy(isBusy = false, savedReceipts = updatedReceipts) }
        emitSnackbar(appContext.getString(R.string.receipt_error))
        return@launch
      }
      val docName =
        if (sourceDoc != null) "${sourceDoc.name} - ${appContext.getString(R.string.receipt_copy_suffix)}"
        else "${appContext.getString(R.string.tool_receipt)} - $dateText"
      val newDoc =
        ScannedDocument(
          id = newDocId,
          name = docName,
          folder = sourceDoc?.folder,
          createdAt = System.currentTimeMillis(),
          filter = ScanFilter.ORIGINAL,
          pages = pages,
        )
      val updatedDocs = listOf(newDoc) + _state.value.documents
      _state.update {
        it.copy(
          isBusy = false,
          documents = updatedDocs,
          savedReceipts = updatedReceipts,
          activeDraft = ActiveDraft(document = newDoc, isNewDocument = false, hasUnsavedChanges = false),
          screen = AppScreen.DocumentViewer(if (placement == ReceiptPlacement.FIRST_PAGE) 0 else pages.lastIndex),
        )
      }
      persistLibrary()
      emitSnackbar(appContext.getString(R.string.receipt_saved_copy_success))
    }
  }

  fun exportReceiptPdf(
    sourceDocId: String?,
    placement: ReceiptPlacement,
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: android.graphics.Bitmap?,
  ) {
    if (receiverName.isBlank()) {
      emitSnackbar(appContext.getString(R.string.receipt_validation_name))
      return
    }
    if (docDescription.isBlank()) {
      emitSnackbar(appContext.getString(R.string.receipt_validation_desc))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      receiptRepository.saveReceipt(
        receiverName = receiverName,
        receiverTitle = receiverTitle,
        dateText = dateText,
        docDescription = docDescription,
        pageCountText = pageCountText,
        signatureBitmap = signatureBitmap,
      )
      val updatedReceipts = receiptRepository.loadReceipts()
      val sourceDoc =
        sourceDocId?.let { id ->
          _state.value.activeDraft?.document?.takeIf { it.id == id }
            ?: _state.value.documents.firstOrNull { it.id == id }
        }
      val newDocId = UUID.randomUUID().toString()
      val pages =
        repository.saveReceiptCopyDocument(
          newDocId = newDocId,
          sourceDoc = sourceDoc,
          receiptFirst = placement == ReceiptPlacement.FIRST_PAGE,
          receiverName = receiverName,
          receiverTitle = receiverTitle,
          dateText = dateText,
          docDescription = docDescription,
          pageCountText = pageCountText,
          signatureBitmap = signatureBitmap,
          receiptLabel = appContext.getString(R.string.receipt_page_label),
        )
      if (pages.isNullOrEmpty()) {
        _state.update { it.copy(isBusy = false, savedReceipts = updatedReceipts) }
        emitSnackbar(appContext.getString(R.string.receipt_error))
        return@launch
      }
      val docName =
        if (sourceDoc != null) "${sourceDoc.name} - ${appContext.getString(R.string.receipt_copy_suffix)}"
        else "${appContext.getString(R.string.tool_receipt)} - $dateText"
      val newDoc =
        ScannedDocument(
          id = newDocId,
          name = docName,
          folder = sourceDoc?.folder,
          createdAt = System.currentTimeMillis(),
          filter = ScanFilter.ORIGINAL,
          pages = pages,
        )
      val pdfFile = repository.exportDocumentPdf(newDoc)
      val updatedDocs = listOf(newDoc) + _state.value.documents
      _state.update {
        it.copy(
          isBusy = false,
          documents = updatedDocs,
          savedReceipts = updatedReceipts,
        )
      }
      persistLibrary()
      if (pdfFile != null) {
        emitSnackbar(
          appContext.getString(R.string.receipt_pdf_success),
          PendingShare.Pdf(pdfFile.absolutePath, docName),
        )
      } else {
        emitSnackbar(appContext.getString(R.string.receipt_error))
      }
    }
  }

  fun exportReceiptImage(
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: android.graphics.Bitmap?,
  ) {
    if (receiverName.isBlank()) {
      emitSnackbar(appContext.getString(R.string.receipt_validation_name))
      return
    }
    if (docDescription.isBlank()) {
      emitSnackbar(appContext.getString(R.string.receipt_validation_desc))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      receiptRepository.saveReceipt(
        receiverName = receiverName,
        receiverTitle = receiverTitle,
        dateText = dateText,
        docDescription = docDescription,
        pageCountText = pageCountText,
        signatureBitmap = signatureBitmap,
      )
      val updatedReceipts = receiptRepository.loadReceipts()
      val baseName = "${appContext.getString(R.string.tool_receipt)} - $dateText"
      val res =
        repository.exportReceiptImageToDownloads(
          displayBaseName = baseName,
          receiverName = receiverName,
          receiverTitle = receiverTitle,
          dateText = dateText,
          docDescription = docDescription,
          pageCountText = pageCountText,
          signatureBitmap = signatureBitmap,
        )
      _state.update { it.copy(isBusy = false, savedReceipts = updatedReceipts) }
      if (res == null) {
        emitSnackbar(appContext.getString(R.string.receipt_error))
      } else {
        val (file, mediaUri) = res
        if (mediaUri != null) {
          emitSnackbar(
            appContext.getString(R.string.receipt_image_success),
            PendingShare.SingleJpeg(file.absolutePath, baseName),
          )
        } else {
          _safSaveEvents.tryEmit(SafSaveRequest(file.absolutePath, "${file.name}", "image/jpeg"))
        }
      }
    }
  }

  fun deleteSavedReceipt(receiptId: String) {
    viewModelScope.launch {
      val updated = receiptRepository.deleteReceipt(receiptId)
      _state.update { it.copy(savedReceipts = updated) }
      emitSnackbar(appContext.getString(R.string.receipt_deleted_message))
    }
  }

  // ---- 4) Text Stamp Library («مكتبة الأختام») ----

  fun openStampLibraryForPage(pageIndex: Int) {
    _state.update { it.copy(screen = AppScreen.StampLibrary(pageIndex = pageIndex)) }
  }

  fun openStampLibraryFromHome() {
    val draft = _state.value.activeDraft
    if (draft != null && draft.document.pages.isNotEmpty()) {
      _state.update { it.copy(screen = AppScreen.StampLibrary(pageIndex = 0)) }
      return
    }
    val latestDoc = _state.value.documents.firstOrNull { !_state.value.isEffectivelyLocked(it) && it.pages.isNotEmpty() }
    if (latestDoc != null) {
      _state.update {
        it.copy(
          activeDraft = ActiveDraft(document = latestDoc, isNewDocument = false, hasUnsavedChanges = false),
          screen = AppScreen.StampLibrary(pageIndex = 0),
        )
      }
    } else {
      _state.update { it.copy(screen = AppScreen.StampLibrary(pageIndex = null)) }
    }
  }

  fun createTextStamp(name: String, text: String, color: TextStampColor) {
    if (name.isBlank() || text.isBlank()) {
      emitSnackbar(appContext.getString(R.string.stamp_lib_validation_error))
      return
    }
    viewModelScope.launch {
      val updated = textStampRepository.createStamp(name, text, color)
      _state.update { it.copy(savedTextStamps = updated) }
      emitSnackbar(appContext.getString(R.string.stamp_lib_saved_message))
    }
  }

  fun deleteTextStamp(stampId: String) {
    viewModelScope.launch {
      val updated = textStampRepository.deleteStamp(stampId)
      _state.update { it.copy(savedTextStamps = updated) }
      emitSnackbar(appContext.getString(R.string.stamp_lib_deleted_message))
    }
  }

  fun openTextStampPlacement(pageIndex: Int, stamp: SavedTextStamp) {
    val draft = _state.value.activeDraft ?: return
    val safeIdx = pageIndex.coerceIn(0, (draft.document.pages.size - 1).coerceAtLeast(0))
    _state.update { it.copy(screen = AppScreen.TextStampPlacement(pageIndex = safeIdx, stamp = stamp)) }
  }

  fun applyTextStampToPage(
    pageIndex: Int,
    stamp: SavedTextStamp,
    centerXFraction: Float,
    centerYFraction: Float,
    widthFraction: Float,
    rotationDegrees: Float,
  ) {
    val draft = _state.value.activeDraft ?: return
    val page = draft.document.pages.getOrNull(pageIndex) ?: return
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val newFileName =
        repository.saveTextStampedPage(
          docId = draft.document.id,
          sourceFileName = page.fileName,
          sourceRotationDegrees = page.rotationDegrees,
          effectiveFilter = page.effectiveFilter(draft.document.filter),
          stamp = stamp,
          centerXFraction = centerXFraction,
          centerYFraction = centerYFraction,
          widthFraction = widthFraction,
          stampRotationDegrees = rotationDegrees,
        )
      if (newFileName == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.stamp_lib_apply_error))
        return@launch
      }
      _state.update { current ->
        val curDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
        if (pageIndex !in curDraft.document.pages.indices) return@update current.copy(isBusy = false)
        val mutable = curDraft.document.pages.toMutableList()
        val target = mutable[pageIndex]
        mutable[pageIndex] =
          target.copy(
            fileName = newFileName,
            rotationDegrees = 0,
            filterOverride = ScanFilter.ORIGINAL,
            preTextStampFileName = if (target.hasPreTextStampBackup) target.preTextStampFileName else target.fileName,
            preTextStampRotationDegrees = if (target.hasPreTextStampBackup) target.preTextStampRotationDegrees else target.rotationDegrees,
            preTextStampFilterOverride = if (target.hasPreTextStampBackup) target.preTextStampFilterOverride else target.filterOverride,
            isTextStamped = true,
          )
        current.copy(
          isBusy = false,
          activeDraft = curDraft.copy(
            document = curDraft.document.copy(pages = mutable),
            hasUnsavedChanges = true,
          ),
          screen = AppScreen.DocumentViewer(pageIndex),
        )
      }
      emitSnackbar(appContext.getString(R.string.stamp_lib_applied_message))
    }
  }

  fun undoTextStampOnPage(pageIndex: Int) {
    _state.update { current ->
      val curDraft = current.activeDraft ?: return@update current
      val page = curDraft.document.pages.getOrNull(pageIndex) ?: return@update current
      val backupName = page.preTextStampFileName ?: return@update current
      val mutable = curDraft.document.pages.toMutableList()
      mutable[pageIndex] =
        page.copy(
          fileName = backupName,
          rotationDegrees = page.preTextStampRotationDegrees,
          filterOverride = page.preTextStampFilterOverride,
          preTextStampFileName = null,
          preTextStampRotationDegrees = 0,
          preTextStampFilterOverride = null,
          isTextStamped = false,
        )
      current.copy(
        activeDraft = curDraft.copy(
          document = curDraft.document.copy(pages = mutable),
          hasUnsavedChanges = true,
        ),
      )
    }
    emitSnackbar(appContext.getString(R.string.stamp_lib_restored_message))
  }

  fun closeRedaction(pageIndex: Int) {
    if (_state.value.activeDraft != null) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
    } else {
      _state.update { it.copy(screen = AppScreen.MainTabs) }
    }
  }

  fun closeCaseBundle() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun closeReceiptOfOriginal(sourceDocId: String?) {
    val draft = _state.value.activeDraft
    if (draft != null && sourceDocId != null && draft.document.id == sourceDocId) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(0)) }
    } else {
      _state.update { it.copy(screen = AppScreen.MainTabs) }
    }
  }

  fun closeStampLibrary(pageIndex: Int?) {
    if (pageIndex != null && _state.value.activeDraft != null) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
    } else {
      _state.update { it.copy(screen = AppScreen.MainTabs) }
    }
  }

  fun cancelTextStampPlacement(pageIndex: Int) {
    _state.update { it.copy(screen = AppScreen.StampLibrary(pageIndex = pageIndex)) }
  }

  // ---- 5) Version Compare («مقارنة نسختين») ----

  fun openVersionCompare() {
    _state.update { it.copy(screen = AppScreen.VersionCompare) }
  }

  fun closeVersionCompare() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun saveComparisonAsImage(comp: VersionCompareComputation, showDiffHighlight: Boolean) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val baseName = "${appContext.getString(R.string.tool_compare_versions)} - ${ArabicUtils.formatArabicDate(System.currentTimeMillis())}"
      val res = repository.exportComparisonImage(comp, showDiffHighlight, baseName)
      _state.update { it.copy(isBusy = false) }
      if (res == null) {
        emitSnackbar(appContext.getString(R.string.compare_error_save))
      } else {
        val (file, mediaUri) = res
        if (mediaUri != null) {
          emitSnackbar(
            appContext.getString(R.string.compare_saved_image_success),
            PendingShare.SingleJpeg(file.absolutePath, baseName),
          )
        } else {
          _safSaveEvents.tryEmit(SafSaveRequest(file.absolutePath, file.name, "image/jpeg"))
        }
      }
    }
  }

  fun saveComparisonAsPdf(comp: VersionCompareComputation, showDiffHighlight: Boolean) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val baseName = "${appContext.getString(R.string.tool_compare_versions)} - ${ArabicUtils.formatArabicDate(System.currentTimeMillis())}"
      val pdfFile = repository.exportComparisonPdf(comp, showDiffHighlight, baseName)
      _state.update { it.copy(isBusy = false) }
      if (pdfFile == null) {
        emitSnackbar(appContext.getString(R.string.compare_error_save))
      } else {
        emitSnackbar(
          appContext.getString(R.string.compare_saved_pdf_success),
          PendingShare.Pdf(pdfFile.absolutePath, baseName),
        )
      }
    }
  }

  // ---- 6) Correspondence Tracker («دفتر متابعة») ----

  fun openCorrespondenceTracker() {
    _state.update { it.copy(screen = AppScreen.CorrespondenceTracker) }
  }

  fun closeCorrespondenceTracker() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun saveCorrespondenceEntry(entry: CorrespondenceEntry, isEdit: Boolean) {
    if (entry.number.isBlank() && entry.subject.isBlank()) {
      emitSnackbar(appContext.getString(R.string.corr_validation_required))
      return
    }
    if (entry.entity.isBlank()) {
      emitSnackbar(appContext.getString(R.string.corr_validation_required))
      return
    }
    viewModelScope.launch {
      val updated = correspondenceRepository.upsertEntry(entry)
      _state.update { it.copy(correspondenceEntries = updated) }
      emitSnackbar(
        appContext.getString(if (isEdit) R.string.corr_updated_message else R.string.corr_saved_message)
      )
    }
  }

  fun deleteCorrespondenceEntry(entryId: String) {
    viewModelScope.launch {
      val updated = correspondenceRepository.deleteEntry(entryId)
      _state.update { it.copy(correspondenceEntries = updated) }
      emitSnackbar(appContext.getString(R.string.corr_deleted_message))
    }
  }

  fun exportCorrespondencePdf(entries: List<CorrespondenceEntry>) {
    if (entries.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.corr_export_empty))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val baseName = "${appContext.getString(R.string.corr_pdf_title)} - ${ArabicUtils.formatArabicDate(System.currentTimeMillis())}"
      val file = repository.exportCorrespondencePdf(entries, baseName)
      _state.update { it.copy(isBusy = false) }
      if (file == null) {
        emitSnackbar(appContext.getString(R.string.corr_export_error))
      } else {
        emitSnackbar(
          appContext.getString(R.string.corr_export_pdf_success),
          PendingShare.Pdf(file.absolutePath, baseName),
        )
      }
    }
  }

  fun exportCorrespondenceXlsx(entries: List<CorrespondenceEntry>) {
    if (entries.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.corr_export_empty))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val baseName = "${appContext.getString(R.string.corr_pdf_title)} - ${ArabicUtils.formatArabicDate(System.currentTimeMillis())}"
      val file = repository.exportCorrespondenceXlsx(entries, baseName)
      _state.update { it.copy(isBusy = false) }
      if (file == null) {
        emitSnackbar(appContext.getString(R.string.corr_export_error))
      } else {
        emitSnackbar(
          appContext.getString(R.string.corr_export_xlsx_success),
          PendingShare.OfficeDocument(
            filePath = file.absolutePath,
            displayName = baseName,
            mimeType = OfficeExportFormat.EXCEL.mimeType,
          ),
        )
      }
    }
  }

  // ---- 7) Inspection Report Templates («قوالب المرور») ----

  fun inspectionSignatureFile(fileName: String): File =
    inspectionTemplateRepository.signatureFile(fileName)

  fun openInspectionTemplates() {
    _state.update { it.copy(screen = AppScreen.InspectionTemplates) }
  }

  fun closeInspectionTemplates() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun openTemplateFiller(template: InspectionTemplate, existingRecord: FilledInspectionRecord? = null) {
    _state.update {
      it.copy(screen = AppScreen.TemplateFiller(template = template, existingRecord = existingRecord))
    }
  }

  fun closeTemplateFiller() {
    _state.update { it.copy(screen = AppScreen.InspectionTemplates) }
  }

  fun openSavedInspectionRecord(record: FilledInspectionRecord) {
    val matchTemplate =
      _state.value.inspectionTemplates.firstOrNull { it.id == record.templateId }
        ?: InspectionTemplate(
          id = record.templateId,
          name = record.templateName,
          fields =
            InspectionFieldKey.entries.filter {
              record.fieldValues.containsKey(it.name) ||
                (it == InspectionFieldKey.SIGNATURE && !record.signatureFileName.isNullOrBlank())
            },
          checklistItems = record.checkedItems + record.uncheckedItems,
          isBuiltIn = false,
        )
    openTemplateFiller(matchTemplate, record)
  }

  fun createCustomInspectionTemplate(
    name: String,
    fields: List<InspectionFieldKey>,
    checklistItems: List<String>,
  ) {
    if (name.isBlank() || fields.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.tmpl_custom_validation))
      return
    }
    viewModelScope.launch {
      val updated = inspectionTemplateRepository.createCustomTemplate(name, fields, checklistItems)
      _state.update { it.copy(inspectionTemplates = updated) }
      emitSnackbar(appContext.getString(R.string.tmpl_custom_saved))
    }
  }

  fun deleteCustomInspectionTemplate(templateId: String) {
    viewModelScope.launch {
      val updated = inspectionTemplateRepository.deleteCustomTemplate(templateId)
      _state.update { it.copy(inspectionTemplates = updated) }
      emitSnackbar(appContext.getString(R.string.tmpl_deleted_template))
    }
  }

  fun saveFilledInspectionRecord(
    existingRecordId: String?,
    template: InspectionTemplate,
    fieldValues: Map<String, String>,
    checkedItems: List<String>,
    uncheckedItems: List<String>,
    signatureBitmap: android.graphics.Bitmap?,
    existingSignatureFileName: String?,
  ) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val (_, updated) =
        inspectionTemplateRepository.saveRecord(
          existingRecordId = existingRecordId,
          template = template,
          fieldValues = fieldValues,
          checkedItems = checkedItems,
          uncheckedItems = uncheckedItems,
          signatureBitmap = signatureBitmap,
          existingSignatureFileName = existingSignatureFileName,
        )
      _state.update {
        it.copy(
          isBusy = false,
          filledInspectionRecords = updated,
          screen = AppScreen.InspectionTemplates,
        )
      }
      emitSnackbar(appContext.getString(R.string.tmpl_record_saved))
    }
  }

  fun exportInspectionRecordPdf(
    existingRecordId: String?,
    template: InspectionTemplate,
    fieldValues: Map<String, String>,
    checkedItems: List<String>,
    uncheckedItems: List<String>,
    signatureBitmap: android.graphics.Bitmap?,
    existingSignatureFileName: String?,
    printAfter: Boolean = false,
  ) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val (savedRecord, updated) =
        inspectionTemplateRepository.saveRecord(
          existingRecordId = existingRecordId,
          template = template,
          fieldValues = fieldValues,
          checkedItems = checkedItems,
          uncheckedItems = uncheckedItems,
          signatureBitmap = signatureBitmap,
          existingSignatureFileName = existingSignatureFileName,
        )
      val baseName = "${template.name} - ${fieldValues[InspectionFieldKey.FACILITY_NAME.name].orEmpty().ifBlank { ArabicUtils.formatArabicDate(System.currentTimeMillis()) }}"
      val sigFile = savedRecord.signatureFileName?.let { inspectionTemplateRepository.signatureFile(it) }
      val pdfOut =
        repository.exportInspectionReportPdf(
          record = savedRecord,
          signatureBitmap = signatureBitmap,
          signatureFile = sigFile,
          displayBaseName = baseName,
        )
      _state.update { it.copy(isBusy = false, filledInspectionRecords = updated) }
      if (pdfOut == null) {
        emitSnackbar(appContext.getString(R.string.tmpl_record_error))
      } else {
        val (file, pageCount) = pdfOut
        if (printAfter) {
          _printPdfEvents.tryEmit(PrintPdfRequest(file.absolutePath, baseName, pageCount))
        } else {
          emitSnackbar(
            appContext.getString(R.string.tmpl_record_pdf_success),
            PendingShare.Pdf(file.absolutePath, baseName),
          )
        }
      }
    }
  }

  fun exportExistingRecordPdf(record: FilledInspectionRecord, printAfter: Boolean = false) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val baseName = "${record.templateName} - ${record.fieldValues[InspectionFieldKey.FACILITY_NAME.name].orEmpty().ifBlank { ArabicUtils.formatArabicDate(record.updatedAt) }}"
      val sigFile = record.signatureFileName?.let { inspectionTemplateRepository.signatureFile(it) }
      val pdfOut =
        repository.exportInspectionReportPdf(
          record = record,
          signatureBitmap = null,
          signatureFile = sigFile,
          displayBaseName = baseName,
        )
      _state.update { it.copy(isBusy = false) }
      if (pdfOut == null) {
        emitSnackbar(appContext.getString(R.string.tmpl_record_error))
      } else {
        val (file, pageCount) = pdfOut
        if (printAfter) {
          _printPdfEvents.tryEmit(PrintPdfRequest(file.absolutePath, baseName, pageCount))
        } else {
          emitSnackbar(
            appContext.getString(R.string.tmpl_record_pdf_success),
            PendingShare.Pdf(file.absolutePath, baseName),
          )
        }
      }
    }
  }

  fun deleteInspectionRecord(recordId: String) {
    viewModelScope.launch {
      val updated = inspectionTemplateRepository.deleteRecord(recordId)
      _state.update { it.copy(filledInspectionRecords = updated) }
      emitSnackbar(appContext.getString(R.string.tmpl_record_deleted))
    }
  }

  // endregion

  // region Auto Naming, Tags, Folder Templates, Archive

  fun setAutoNamingMode(mode: AutoNamingMode) {
    autoNamingPreferences.setMode(mode)
    _state.update { it.copy(autoNamingMode = mode) }
  }

  fun setAutoNamingDefaultType(rawType: String) {
    val clean = rawType.trim().ifEmpty { AutoNamingPreferences.DEFAULT_TYPE_FALLBACK }.take(30)
    autoNamingPreferences.setDefaultDocType(clean)
    _state.update { it.copy(autoNamingDefaultType = clean) }
  }

  fun resolvePreviewAutoNameForActiveDraft(): String {
    val currentState = _state.value
    val draft = currentState.activeDraft ?: return ""
    val otherNames = currentState.documents.filterNot { it.id == draft.document.id }.map { it.name }
    return if (draft.hasManualName) {
      draft.document.name
    } else {
      AutoNamingHelper.computeResolvedName(
        doc = draft.document,
        mode = currentState.autoNamingMode,
        defaultDocType = currentState.autoNamingDefaultType,
        existingNames = otherNames,
        typeHint = draft.typeHint,
      )
    }
  }

  fun shouldPromptAskNameOnSave(): Boolean {
    val currentState = _state.value
    val draft = currentState.activeDraft ?: return false
    return draft.isNewDocument &&
      !draft.hasManualName &&
      draft.document.pages.isNotEmpty() &&
      currentState.autoNamingMode == AutoNamingMode.ASK_EVERY_TIME
  }

  fun shouldPromptEntityNumberOnSave(): Boolean {
    val currentState = _state.value
    val draft = currentState.activeDraft ?: return false
    return draft.isNewDocument &&
      !draft.hasManualName &&
      draft.document.pages.isNotEmpty() &&
      currentState.autoNamingMode == AutoNamingMode.BY_ENTITY_AND_NUMBER
  }

  fun resolveEntityNumberName(entity: String, number: String): String {
    val currentState = _state.value
    val draft = currentState.activeDraft ?: return ""
    val otherNames = currentState.documents.filterNot { it.id == draft.document.id }.map { it.name }
    val raw =
      AutoNamingHelper.buildEntityNumberName(
        entity = entity,
        number = number,
        fallbackType = draft.typeHint ?: currentState.autoNamingDefaultType,
        epochMillis = draft.document.createdAt,
      )
    return AutoNamingHelper.ensureUniqueName(raw, otherNames)
  }

  // ---- Tags ----

  fun openTagsScreen() {
    _state.update { it.copy(screen = AppScreen.Tags, selectedDocIds = emptySet()) }
  }

  fun closeTagsScreen() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun selectTagFilter(tag: String?) {
    _state.update { it.copy(selectedTag = tag, selectedDocIds = emptySet()) }
  }

  fun openTagFilterFromManager(tag: String) {
    _state.update {
      it.copy(
        screen = AppScreen.MainTabs,
        currentTab = MainTab.FILES,
        selectedTag = tag,
        isTextSearchMode = false,
        selectedDocIds = emptySet(),
      )
    }
  }

  fun updateDocumentTags(docId: String, rawTags: List<String>) {
    val target = _state.value.documents.firstOrNull { it.id == docId } ?: _state.value.activeDraft?.document
    if (target != null && _state.value.isEffectivelyLocked(target)) {
      emitLockedBlockedMessage()
      return
    }
    val deduped =
      buildList {
        val seen = HashSet<String>()
        rawTags.forEach { t ->
          val clean = t.trim()
          if (clean.isNotEmpty() && seen.add(ArabicUtils.normalizeArabic(clean))) {
            add(clean)
          }
        }
      }
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.id == docId) doc.copy(tags = deduped) else doc
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        if (draft.document.id == docId) {
          draft.copy(document = draft.document.copy(tags = deduped), hasUnsavedChanges = true)
        } else draft
      }
    val activeTagStillExists =
      _state.value.selectedTag?.let { sel ->
        val normSel = ArabicUtils.normalizeArabic(sel)
        updatedDocs.any { !it.isArchived && it.tags.any { ArabicUtils.normalizeArabic(it) == normSel } }
      } ?: false
    _state.update {
      it.copy(
        documents = updatedDocs,
        activeDraft = updatedDraft,
        selectedTag = if (activeTagStillExists) it.selectedTag else null,
      )
    }
    if (_state.value.documents.any { it.id == docId }) {
      persistLibrary()
    }
    emitSnackbar(appContext.getString(R.string.tags_saved_message))
  }

  fun renameTagEverywhere(oldTag: String, rawNewTag: String): String? {
    val newTag = rawNewTag.trim()
    if (newTag.isEmpty()) return appContext.getString(R.string.name_cannot_be_empty)
    val oldNorm = ArabicUtils.normalizeArabic(oldTag)
    val newNorm = ArabicUtils.normalizeArabic(newTag)
    if (oldNorm == newNorm && oldTag == newTag) return null
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.tags.none { ArabicUtils.normalizeArabic(it) == oldNorm }) {
          doc
        } else {
          val seen = HashSet<String>()
          val nextTags =
            buildList {
              doc.tags.forEach { t ->
                val replacement = if (ArabicUtils.normalizeArabic(t) == oldNorm) newTag else t
                if (seen.add(ArabicUtils.normalizeArabic(replacement))) {
                  add(replacement)
                }
              }
            }
          doc.copy(tags = nextTags)
        }
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        if (draft.document.tags.none { ArabicUtils.normalizeArabic(it) == oldNorm }) draft
        else {
          val seen = HashSet<String>()
          val nextTags =
            buildList {
              draft.document.tags.forEach { t ->
                val replacement = if (ArabicUtils.normalizeArabic(t) == oldNorm) newTag else t
                if (seen.add(ArabicUtils.normalizeArabic(replacement))) add(replacement)
              }
            }
          draft.copy(document = draft.document.copy(tags = nextTags))
        }
      }
    val nextSelectedTag =
      _state.value.selectedTag?.let { sel ->
        if (ArabicUtils.normalizeArabic(sel) == oldNorm) newTag else sel
      }
    _state.update {
      it.copy(
        documents = updatedDocs,
        activeDraft = updatedDraft,
        selectedTag = nextSelectedTag,
      )
    }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.tags_renamed_message))
    return null
  }

  fun deleteTagEverywhere(tag: String) {
    val norm = ArabicUtils.normalizeArabic(tag)
    val updatedDocs =
      _state.value.documents.map { doc ->
        val filtered = doc.tags.filterNot { ArabicUtils.normalizeArabic(it) == norm }
        if (filtered.size == doc.tags.size) doc else doc.copy(tags = filtered)
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        val filtered = draft.document.tags.filterNot { ArabicUtils.normalizeArabic(it) == norm }
        if (filtered.size == draft.document.tags.size) draft
        else draft.copy(document = draft.document.copy(tags = filtered))
      }
    val nextSelectedTag =
      _state.value.selectedTag?.takeUnless { ArabicUtils.normalizeArabic(it) == norm }
    _state.update {
      it.copy(
        documents = updatedDocs,
        activeDraft = updatedDraft,
        selectedTag = nextSelectedTag,
      )
    }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.tags_deleted_message))
  }

  // ---- Folder Templates ----

  fun openFolderTemplatesScreen() {
    _state.update { it.copy(screen = AppScreen.FolderTemplates, selectedDocIds = emptySet()) }
  }

  fun closeFolderTemplatesScreen() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun saveCurrentFoldersAsTemplate(rawName: String, subtreeRoot: String?): String? {
    val name = rawName.trim()
    if (name.isEmpty()) return appContext.getString(R.string.name_cannot_be_empty)
    val paths = FolderPathHelper.extractTemplatePaths(_state.value.folders, subtreeRoot)
    if (paths.isEmpty()) return appContext.getString(R.string.folder_tmpl_no_folders_error)
    viewModelScope.launch {
      folderTemplateRepository.createTemplate(name, paths)
      val updated = folderTemplateRepository.loadTemplates()
      _state.update { it.copy(folderTemplates = updated) }
      emitSnackbar(appContext.getString(R.string.folder_tmpl_saved))
    }
    return null
  }

  fun createManualFolderTemplate(rawName: String, rawPathsMultiline: String): String? {
    val name = rawName.trim()
    val rawLines =
      rawPathsMultiline.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    val normalized = FolderPathHelper.normalizeRelativePaths(rawLines)
    if (name.isEmpty() || normalized.isEmpty()) {
      return appContext.getString(R.string.folder_tmpl_validation)
    }
    viewModelScope.launch {
      folderTemplateRepository.createTemplate(name, normalized)
      val updated = folderTemplateRepository.loadTemplates()
      _state.update { it.copy(folderTemplates = updated) }
      emitSnackbar(appContext.getString(R.string.folder_tmpl_saved))
    }
    return null
  }

  fun deleteFolderTemplate(templateId: String) {
    viewModelScope.launch {
      val updated = folderTemplateRepository.deleteTemplate(templateId)
      _state.update { it.copy(folderTemplates = updated) }
      emitSnackbar(appContext.getString(R.string.folder_tmpl_deleted))
    }
  }

  fun applyFolderTemplate(
    template: FolderTemplate,
    newRootName: String?,
    existingParentFolder: String?,
  ): String? {
    val currentFolders = _state.value.folders
    val targetParent =
      when {
        !existingParentFolder.isNullOrBlank() -> existingParentFolder.trim()
        !newRootName.isNullOrBlank() -> FolderPathHelper.sanitizeSegment(newRootName)
        else -> null
      }
    val expanded = FolderPathHelper.instantiateTemplatePaths(template.paths, targetParent)
    val existingNorms = currentFolders.mapTo(HashSet()) { ArabicUtils.normalizeArabic(it) }
    val toAdd = expanded.filter { ArabicUtils.normalizeArabic(it) !in existingNorms }
    if (toAdd.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.folder_tmpl_applied_none))
      return null
    }
    val updatedFolders = currentFolders + toAdd
    val selectTarget =
      if (!targetParent.isNullOrBlank()) targetParent else toAdd.firstOrNull()
    _state.update {
      it.copy(
        folders = updatedFolders,
        selectedFolder = selectTarget,
        currentTab = MainTab.FILES,
        screen = AppScreen.MainTabs,
      )
    }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.folder_tmpl_applied_format, toAdd.size))
    return null
  }

  // ---- Archive («الأرشيف») ----

  fun openArchiveScreen() {
    _state.update { it.copy(screen = AppScreen.Archive, selectedDocIds = emptySet()) }
  }

  fun closeArchiveScreen() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun archiveDocument(docId: String) {
    val target = _state.value.documents.firstOrNull { it.id == docId } ?: return
    if (_state.value.isEffectivelyLocked(target)) {
      emitLockedBlockedMessage()
      return
    }
    val now = System.currentTimeMillis()
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.id == docId) {
          doc.copy(isArchived = true, archivedAtEpochMs = now, archivedByFolder = null)
        } else doc
      }
    val updatedWork = lastWorkStore.removeDoc(docId)
    _state.update { current ->
      current.copy(
        documents = updatedDocs,
        selectedDocIds = current.selectedDocIds - docId,
        shareSheetDocument =
          if (current.shareSheetDocument?.id == docId) null else current.shareSheetDocument,
        activeDraft = if (current.activeDraft?.document?.id == docId) null else current.activeDraft,
        screen = if (current.activeDraft?.document?.id == docId) AppScreen.MainTabs else current.screen,
        recentWorkList = updatedWork,
        latestWorkRecord = updatedWork.firstOrNull(),
      )
    }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.archive_doc_done))
  }

  fun batchArchiveSelected() {
    val ids = _state.value.selectedDocIds
    if (ids.isEmpty()) return
    val selectedDocs = _state.value.documents.filter { it.id in ids }
    if (selectedDocs.any { _state.value.isEffectivelyLocked(it) }) {
      emitLockedBlockedMessage()
      return
    }
    val now = System.currentTimeMillis()
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.id in ids) {
          doc.copy(isArchived = true, archivedAtEpochMs = now, archivedByFolder = null)
        } else doc
      }
    _state.update { it.copy(documents = updatedDocs, selectedDocIds = emptySet()) }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.archive_batch_done, ids.size))
  }

  fun archiveFolder(folderPath: String) {
    val currentState = _state.value
    val docsInSubtree =
      currentState.documents.filter { doc ->
        !doc.isArchived &&
          doc.folder != null &&
          FolderPathHelper.isDescendantOrSelf(doc.folder, folderPath)
      }
    if (docsInSubtree.any { currentState.isEffectivelyLocked(it) }) {
      emitSnackbar(appContext.getString(R.string.folder_archived_locked_blocked))
      return
    }
    val now = System.currentTimeMillis()
    val subPaths = FolderPathHelper.descendantsOf(currentState.folders, folderPath)
    val updatedFolders =
      currentState.folders.filterNot { FolderPathHelper.isDescendantOrSelf(it, folderPath) }
    val entry =
      ArchivedFolderEntry(path = folderPath, subPaths = subPaths, archivedAtEpochMs = now)
    val updatedArchivedFolders =
      (listOf(entry) + currentState.archivedFolders.filterNot { it.path == folderPath })
        .sortedByDescending { it.archivedAtEpochMs }
    val updatedDocs =
      currentState.documents.map { doc ->
        val f = doc.folder
        if (!doc.isArchived && f != null && FolderPathHelper.isDescendantOrSelf(f, folderPath)) {
          doc.copy(isArchived = true, archivedAtEpochMs = now, archivedByFolder = folderPath)
        } else {
          doc
        }
      }
    val nextSelectedFolder =
      currentState.selectedFolder?.takeUnless { FolderPathHelper.isDescendantOrSelf(it, folderPath) }
    val currentDefault = currentState.defaultFolder
    val defaultWasArchived =
      currentDefault != null && FolderPathHelper.isDescendantOrSelf(currentDefault, folderPath)
    val nextDefaultFolder = if (defaultWasArchived) null else currentDefault
    if (defaultWasArchived) {
      scanBehaviorPreferences.setDefaultFolder(null)
    }
    _state.update {
      it.copy(
        folders = updatedFolders,
        archivedFolders = updatedArchivedFolders,
        documents = updatedDocs,
        selectedFolder = nextSelectedFolder,
        defaultFolder = nextDefaultFolder,
        selectedDocIds = emptySet(),
      )
    }
    persistLibrary()
    if (defaultWasArchived) {
      emitSnackbar(appContext.getString(R.string.default_folder_deleted_fallback))
    } else {
      emitSnackbar(
        appContext.getString(
          R.string.archive_folder_done,
          FolderPathHelper.displayBreadcrumb(folderPath),
        )
      )
    }
  }

  fun restoreDocumentFromArchive(docId: String) {
    val currentState = _state.value
    val target = currentState.documents.firstOrNull { it.id == docId } ?: return
    val updatedDocs =
      currentState.documents.map { doc ->
        if (doc.id == docId) {
          doc.copy(isArchived = false, archivedAtEpochMs = null, archivedByFolder = null)
        } else doc
      }
    // Restore original folder entry if it no longer exists in active folders
    val folderToEnsure = target.folder?.takeIf { it.isNotBlank() }
    val updatedFolders =
      if (folderToEnsure != null && currentState.folders.none { it == folderToEnsure }) {
        val ancestors = FolderPathHelper.normalizeRelativePaths(listOf(folderToEnsure))
        (currentState.folders + ancestors).distinct()
      } else {
        currentState.folders
      }
    _state.update { it.copy(documents = updatedDocs, folders = updatedFolders) }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.archive_doc_restored))
  }

  fun restoreFolderFromArchive(folderPath: String) {
    val currentState = _state.value
    val entry = currentState.archivedFolders.firstOrNull { it.path == folderPath } ?: return
    val remainingArchived = currentState.archivedFolders.filterNot { it.path == folderPath }
    val pathsToRestore = FolderPathHelper.normalizeRelativePaths(entry.allPaths)
    val updatedFolders = (currentState.folders + pathsToRestore).distinct()
    val updatedDocs =
      currentState.documents.map { doc ->
        if (doc.isArchived && doc.archivedByFolder == folderPath) {
          doc.copy(isArchived = false, archivedAtEpochMs = null, archivedByFolder = null)
        } else doc
      }
    _state.update {
      it.copy(
        folders = updatedFolders,
        archivedFolders = remainingArchived,
        documents = updatedDocs,
      )
    }
    persistLibrary()
    emitSnackbar(
      appContext.getString(
        R.string.archive_folder_restored,
        FolderPathHelper.displayBreadcrumb(folderPath),
      )
    )
  }

  // endregion

  private fun persistLibrary() {
    val snapshot = _state.value
    viewModelScope.launch {
      repository.saveLibrary(
        LibraryData(
          documents = snapshot.documents,
          folders = snapshot.folders,
          archivedFolders = snapshot.archivedFolders,
        )
      )
      val stats = computeFullStorageStats(snapshot.documents)
      _state.update { it.copy(storageStats = stats) }
    }
  }

  private fun emitSnackbar(
    message: String,
    sharePayload: PendingShare? = null,
    undoEntryId: String? = null,
  ) {
    _snackbarEvents.tryEmit(SnackbarEvent(message, sharePayload, undoEntryId))
  }

  // ---- 1) Duplicates («كشف المكرر») ----

  fun openDuplicatesScreen() {
    _state.update { it.copy(screen = AppScreen.Duplicates) }
    scanDuplicates()
  }

  fun closeDuplicatesScreen() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun scanDuplicates() {
    viewModelScope.launch {
      _state.update { it.copy(isScanningDuplicates = true) }
      val docs = _state.value.activeDocuments
      val summary = DuplicateDetectionHelper.scanDuplicates(
        documents = docs,
        pageFileProvider = ::pageFile,
      )
      _state.update {
        it.copy(
          duplicateSummary = summary,
          isScanningDuplicates = false,
        )
      }
    }
  }

  fun deleteDuplicateCopy(docId: String) {
    val target = _state.value.documents.firstOrNull { it.id == docId } ?: return
    if (_state.value.isEffectivelyLocked(target)) {
      emitLockedBlockedMessage()
      return
    }
    deleteDocumentInternal(docId)
    _state.update { current ->
      val currentSummary = current.duplicateSummary
      val updatedGroups = currentSummary.groups.mapNotNull { grp ->
        val remaining = grp.documents.filterNot { it.id == docId }
        if (remaining.size < 2) null else {
          val wasted = remaining.drop(1).sumOf { d ->
            d.pages.sumOf { p -> pageFile(d.id, p.fileName).length() }
          }
          grp.copy(documents = remaining, wastedBytes = wasted)
        }
      }
      val newCount = updatedGroups.sumOf { it.documents.size - 1 }
      val newBytes = updatedGroups.sumOf { it.wastedBytes }
      current.copy(
        duplicateSummary = currentSummary.copy(
          groups = updatedGroups,
          duplicateItemsCount = newCount,
          totalWastedBytes = newBytes,
        )
      )
    }
    emitSnackbar(appContext.getString(R.string.duplicates_deleted_snackbar))
  }

  fun keepOnlyOneDuplicate(group: DuplicateGroup) {
    if (group.documents.size < 2) return
    val toDelete = group.documents.drop(1)
    if (toDelete.any { _state.value.isEffectivelyLocked(it) }) {
      emitLockedBlockedMessage()
      return
    }
    toDelete.forEach { doc ->
      deleteDocumentInternal(doc.id)
    }
    _state.update { current ->
      val currentSummary = current.duplicateSummary
      val updatedGroups = currentSummary.groups.filterNot { it.id == group.id }
      val newCount = updatedGroups.sumOf { it.documents.size - 1 }
      val newBytes = updatedGroups.sumOf { it.wastedBytes }
      current.copy(
        duplicateSummary = currentSummary.copy(
          groups = updatedGroups,
          duplicateItemsCount = newCount,
          totalWastedBytes = newBytes,
        )
      )
    }
    emitSnackbar(appContext.getString(R.string.duplicates_kept_one_snackbar))
  }

  // ---- 2) Folder as ZIP («مجلد كـZIP») ----

  fun countLockedInFolder(folderPath: String): Int =
    _state.value.activeDocuments.count { doc ->
      val f = doc.folder
      f != null && FolderPathHelper.isDescendantOrSelf(f, folderPath) && _state.value.isEffectivelyLocked(doc)
    }

  fun countDocsInFolder(folderPath: String): Int =
    _state.value.activeDocuments.count { doc ->
      val f = doc.folder
      f != null && FolderPathHelper.isDescendantOrSelf(f, folderPath)
    }

  fun countLockedInSelection(): Int {
    val ids = _state.value.selectedDocIds
    return _state.value.activeDocuments.count { it.id in ids && _state.value.isEffectivelyLocked(it) }
  }

  fun exportFolderAsZip(folderPath: String, skipLocked: Boolean = false) {
    val docsInFolder = _state.value.activeDocuments.filter { doc ->
      val f = doc.folder
      f != null && FolderPathHelper.isDescendantOrSelf(f, folderPath)
    }
    if (docsInFolder.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.export_zip_empty_folder))
      return
    }
    val lockedDocs = docsInFolder.filter { _state.value.isEffectivelyLocked(it) }
    val targetDocs = docsInFolder.filterNot { _state.value.isEffectivelyLocked(it) }
    if (targetDocs.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.export_zip_all_locked_error))
      return
    }
    if (lockedDocs.isNotEmpty() && !skipLocked) {
      return
    }
    val archiveName = FolderPathHelper.leafNameOf(folderPath)
    startZipExportInternal(
      archiveName = archiveName,
      documents = targetDocs,
      rootFolderPrefix = folderPath,
      skippedLocked = lockedDocs.size,
    )
  }

  fun exportSelectedAsZip(skipLocked: Boolean = false) {
    val ids = _state.value.selectedDocIds
    if (ids.isEmpty()) return
    val selectedDocs = _state.value.activeDocuments.filter { it.id in ids }
    val lockedDocs = selectedDocs.filter { _state.value.isEffectivelyLocked(it) }
    val targetDocs = selectedDocs.filterNot { _state.value.isEffectivelyLocked(it) }
    if (targetDocs.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.export_zip_all_locked_error))
      return
    }
    if (lockedDocs.isNotEmpty() && !skipLocked) {
      return
    }
    startZipExportInternal(
      archiveName = "Ans_scan_selection",
      documents = targetDocs,
      rootFolderPrefix = null,
      skippedLocked = lockedDocs.size,
    )
  }

  private fun startZipExportInternal(
    archiveName: String,
    documents: List<ScannedDocument>,
    rootFolderPrefix: String?,
    skippedLocked: Int,
  ) {
    val allFiles = documents.flatMap { doc -> doc.pages.map { repository.pageFile(doc.id, it.fileName) } }
    val required = com.example.util.DeviceSpaceHelper.estimateExportRequiredBytes(allFiles)
    guardExportSpace(required) {
      val jobId = "zip_${UUID.randomUUID()}"
      val firstDocName = documents.firstOrNull()?.name.orEmpty()
      val initDetail = appContext.getString(R.string.export_zip_progress_doc, 1, documents.size, firstDocName)

      _state.update {
        it.copy(
          isBgProgressDismissedToBackground = false,
          zipExportResult = null,
          zipExportProgress = ZipExportProgressState(
            isRunning = true,
            currentDoc = 1,
            totalDocs = documents.size,
            currentDocName = firstDocName,
          )
        )
      }

      BackgroundJobCoordinator.startJob(
        context = appContext,
        jobId = jobId,
        type = BgJobType.ZIP_EXPORT,
        title = appContext.getString(R.string.bg_notif_zip_title),
        initialDetail = initDetail,
        initialTotal = documents.size,
        initialIndeterminate = false,
      ) { reporter, isCancelled ->
        val rawResult = repository.exportZipArchive(
          archiveName = archiveName,
          documents = documents,
          rootFolderPrefix = rootFolderPrefix,
          skippedLockedCount = skippedLocked,
          isCancelled = isCancelled,
          onProgress = { cur, total, docName ->
            val detail = appContext.getString(R.string.export_zip_progress_doc, cur, total, docName)
            reporter.update(detail, cur, total, false)
            _state.update { st ->
              st.copy(
                zipExportProgress = ZipExportProgressState(
                  isRunning = true,
                  currentDoc = cur,
                  totalDocs = total,
                  currentDocName = docName,
                )
              )
            }
          },
        )
        if (isCancelled()) return@startJob BgJobOutcome.Cancelled
        if (rawResult != null) {
          val zipFile = File(rawResult.filePath)
          val downloadUri =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              ImageProcessor.saveZipToPublicDownloads(appContext, zipFile, rawResult.displayName)
            } else {
              null
            }
          val finalResult = rawResult.copy(savedToDownloads = downloadUri != null)
          documents.firstOrNull()?.let { d ->
            recordLastWork(d.id, d.name, LastWorkAction.EXPORT, d.pageCount)
          }
          BgJobOutcome.Completed(
            result = BgCompletedResult.ZipDone(finalResult),
            notifTitle = appContext.getString(R.string.bg_notif_zip_done_title),
            notifBody = appContext.getString(R.string.bg_notif_zip_done_body, finalResult.displayName),
          )
        } else {
          BgJobOutcome.Failed(appContext.getString(R.string.export_zip_error))
        }
      }
    }
  }

  fun cancelZipExport() {
    val active = BackgroundJobCoordinator.activeProgress.value
    if (active?.type == BgJobType.ZIP_EXPORT) {
      BackgroundJobCoordinator.cancelActiveJob(appContext)
    }
    zipExportCancelled.set(true)
    zipExportJob?.cancel()
    _state.update { it.copy(zipExportProgress = ZipExportProgressState()) }
  }

  fun dismissZipResult() {
    _state.update { it.copy(zipExportResult = null) }
  }

  fun shareZipResult(result: ZipExportResult) {
    viewModelScope.launch {
      _directShareEvents.emit(PendingShare.ZipArchive(result.filePath, result.displayName))
    }
  }

  // ---- 3) Last Work («آخر شغل») ----

  fun recordLastWork(docId: String, docName: String, action: LastWorkAction, pageCount: Int) {
    val updated = lastWorkStore.recordWork(docId, docName, action, pageCount)
    val activeDocIds = _state.value.activeDocuments.map { it.id }.toSet()
    val valid = updated.filter { it.docId in activeDocIds }
    _state.update {
      it.copy(
        recentWorkList = valid,
        latestWorkRecord = valid.firstOrNull(),
      )
    }
  }

  fun openDocumentById(docId: String) {
    if (_state.value.isLoadingLibrary) {
      pendingOpenDocId = docId
      if (_state.value.screen is AppScreen.CameraAutoLaunch) {
        _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
      }
      return
    }
    val target = _state.value.activeDocuments.firstOrNull { it.id == docId }
    if (target != null) {
      openDocument(target)
    } else {
      val isArchived = _state.value.documents.any { it.id == docId && it.isArchived }
      if (isArchived) {
        openArchiveScreen()
      } else if (_state.value.screen is AppScreen.CameraAutoLaunch) {
        _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
      }
    }
  }

  // ---- Batch: Compress to Target Size («ضغط لحجم معين») ----

  fun openCompressToSizeDialog(doc: ScannedDocument) {
    if (!ensureUnlockedForAction(doc)) return
    if (doc.pages.isEmpty()) return
    _state.update { it.copy(shareSheetDocument = null, compressTargetDocument = doc) }
  }

  fun dismissCompressToSizeDialog() {
    _state.update { it.copy(compressTargetDocument = null) }
  }

  fun startCompressPdfToTarget(doc: ScannedDocument, targetBytes: Long) {
    if (!ensureUnlockedForAction(doc)) return
    if (doc.pages.isEmpty()) return
    val docFiles = doc.pages.map { repository.pageFile(doc.id, it.fileName) }
    val required = com.example.util.DeviceSpaceHelper.estimateCompressRequiredBytes(docFiles, targetBytes)
    guardExportSpace(required) {
      val pdfOverlay = activePdfOverlaySettings()
      val orientation = _state.value.defaultPageOrientation
      viewModelScope.launch {
      val effectiveDoc =
        if (_state.value.activeDraft?.document?.id == doc.id && _state.value.activeDraft?.isNewDocument == true) {
          persistActiveDraftInternal(_state.value.activeDraft!!)
        } else {
          doc
        }

      val jobId = "compress_${UUID.randomUUID()}"
      val initDetail =
        appContext.getString(R.string.compress_size_progress_pass, 1, 4, 1, effectiveDoc.pages.size)

      _state.update {
        it.copy(
          compressTargetDocument = null,
          compressResult = null,
          isBgProgressDismissedToBackground = false,
          compressProgress =
            CompressPdfProgressState(
              isRunning = true,
              pass = 1,
              maxPasses = 4,
              currentPage = 1,
              totalPages = effectiveDoc.pages.size,
            ),
        )
      }

      BackgroundJobCoordinator.startJob(
        context = appContext,
        jobId = jobId,
        type = BgJobType.COMPRESS_PDF,
        title = appContext.getString(R.string.bg_notif_compress_title, effectiveDoc.name),
        initialDetail = initDetail,
        initialTotal = 4 * effectiveDoc.pages.size.coerceAtLeast(1),
        initialIndeterminate = false,
      ) { reporter, isCancelled ->
        val result =
          repository.compressDocumentPdfToTarget(
            doc = effectiveDoc,
            targetBytes = targetBytes,
            overlaySettings = pdfOverlay,
            orientation = orientation,
            isCancelled = isCancelled,
            onProgress = { pass, maxPasses, currentPage, totalPages ->
              val detail =
                appContext.getString(
                  R.string.compress_size_progress_pass,
                  pass.coerceAtLeast(1),
                  maxPasses.coerceAtLeast(1),
                  currentPage.coerceAtLeast(1),
                  totalPages.coerceAtLeast(1),
                )
              val doneUnits = ((pass - 1).coerceAtLeast(0) * totalPages) + currentPage
              val totalUnits = maxPasses.coerceAtLeast(1) * totalPages.coerceAtLeast(1)
              reporter.update(detail, doneUnits, totalUnits, false)
              _state.update { st ->
                st.copy(
                  compressProgress =
                    CompressPdfProgressState(
                      isRunning = true,
                      pass = pass,
                      maxPasses = maxPasses,
                      currentPage = currentPage,
                      totalPages = totalPages,
                    )
                )
              }
            },
          )
        if (isCancelled()) return@startJob BgJobOutcome.Cancelled
        if (result != null) {
          BgJobOutcome.Completed(
            result = BgCompletedResult.CompressDone(effectiveDoc.id, result),
            notifTitle = appContext.getString(R.string.bg_notif_compress_done_title),
            notifBody = appContext.getString(R.string.bg_notif_compress_done_body, effectiveDoc.name),
          )
        } else {
          BgJobOutcome.Failed(appContext.getString(R.string.compress_size_error))
        }
      }
    }
    }
  }

  fun cancelCompressPdf() {
    val active = BackgroundJobCoordinator.activeProgress.value
    if (active?.type == BgJobType.COMPRESS_PDF) {
      BackgroundJobCoordinator.cancelActiveJob(appContext)
    }
    compressPdfCancelled.set(true)
    compressPdfJob?.cancel()
    _state.update { it.copy(compressProgress = CompressPdfProgressState()) }
  }

  fun saveCompressedPdfToDownloads(result: CompressPdfResult) {
    viewModelScope.launch {
      val file = File(result.filePath)
      if (!file.exists()) {
        emitSnackbar(appContext.getString(R.string.saved_to_downloads_error))
        return@launch
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val uri =
          withContext(Dispatchers.IO) {
            ImageProcessor.savePdfToPublicDownloads(appContext, file, result.displayName)
          }
        if (uri != null) {
          recordLastWork(result.docId, result.docName, LastWorkAction.EXPORT, result.pageCount)
          val sizeLabel = PdfSizeCompressor.formatSizeLabel(appContext, result.actualBytes)
          _state.update { st ->
            st.copy(
              compressResult =
                if (st.compressResult?.filePath == result.filePath) {
                  result.copy(savedToDownloads = true)
                } else st.compressResult
            )
          }
          emitSnackbar(appContext.getString(R.string.compress_size_saved_downloads, sizeLabel))
        } else {
          emitSnackbar(appContext.getString(R.string.saved_to_downloads_error))
        }
      } else {
        _safSaveEvents.emit(
          SafSaveRequest(result.filePath, "${result.displayName}.pdf", "application/pdf")
        )
      }
    }
  }

  fun shareCompressedPdf(result: CompressPdfResult) {
    viewModelScope.launch {
      recordLastWork(result.docId, result.docName, LastWorkAction.EXPORT, result.pageCount)
      _directShareEvents.emit(PendingShare.Pdf(result.filePath, result.displayName))
    }
  }

  fun dismissCompressResult(deleteFile: Boolean = false) {
    val current = _state.value.compressResult
    _state.update { it.copy(compressResult = null) }
    if (deleteFile && current != null) {
      viewModelScope.launch {
        withContext(Dispatchers.IO) { File(current.filePath).delete() }
        val stats = computeFullStorageStats(_state.value.documents)
        _state.update { it.copy(storageStats = stats) }
      }
    }
  }

  // ---- Batch: Merge & Split («دمج وتقسيم») ----

  fun openMergeSplitScreen() {
    _state.update { it.copy(screen = AppScreen.MergeSplit) }
  }

  fun closeMergeSplitScreen() {
    _state.update { it.copy(screen = AppScreen.MainTabs, mergeSplitResult = null) }
  }

  fun runMergePdf(items: List<MergeItem>, outputName: String) {
    if (items.isEmpty()) return
    val unlockedById =
      _state.value.activeDocuments
        .filterNot { _state.value.isEffectivelyLocked(it) }
        .associateBy { it.id }

    mergeSplitCancelled.set(false)
    mergeSplitJob?.cancel()
    mergeSplitJob = viewModelScope.launch {
      _state.update {
        it.copy(
          mergeSplitResult = null,
          mergeSplitProgress = MergeSplitProgressState(isRunning = true, isMerge = true, currentStep = 1, totalSteps = 1),
        )
      }
      val rawResult =
        repository.mergePdfItems(
          items = items,
          outputBaseName = outputName,
          documentsById = unlockedById,
          overlaySettings = activePdfOverlaySettings(),
          isCancelled = { mergeSplitCancelled.get() },
          onProgress = { step, total ->
            _state.update { st ->
              st.copy(mergeSplitProgress = MergeSplitProgressState(isRunning = true, isMerge = true, currentStep = step, totalSteps = total))
            }
          },
        )
      val finalResult =
        if (rawResult != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val allSaved =
            withContext(Dispatchers.IO) {
              rawResult.outputFiles.all { entry ->
                ImageProcessor.savePdfToPublicDownloads(appContext, File(entry.filePath), entry.displayName) != null
              }
            }
          rawResult.copy(savedToDownloads = allSaved)
        } else {
          rawResult
        }
      val stats = computeFullStorageStats(_state.value.documents)
      _state.update {
        it.copy(
          mergeSplitProgress = MergeSplitProgressState(),
          mergeSplitResult = finalResult,
          storageStats = stats,
        )
      }
      if (finalResult != null) {
        if (!finalResult.savedToDownloads && finalResult.outputFiles.size == 1) {
          val first = finalResult.outputFiles.first()
          _safSaveEvents.tryEmit(SafSaveRequest(first.filePath, "${first.displayName}.pdf", "application/pdf"))
        }
        items.firstOrNull()?.let { firstItem ->
          recordLastWork(firstItem.docId, firstItem.docName, LastWorkAction.EXPORT, finalResult.totalPages)
        }
      } else if (!mergeSplitCancelled.get()) {
        emitSnackbar(appContext.getString(R.string.merge_split_error))
      }
    }
  }

  fun runSplitPdf(doc: ScannedDocument, mode: SplitMode, ranges: List<PageRangeSpec>) {
    if (!ensureUnlockedForAction(doc)) return
    mergeSplitCancelled.set(false)
    mergeSplitJob?.cancel()
    mergeSplitJob = viewModelScope.launch {
      val totalSteps = if (mode == SplitMode.EACH_PAGE_ALONE) doc.pageCount else ranges.size
      _state.update {
        it.copy(
          mergeSplitResult = null,
          mergeSplitProgress =
            MergeSplitProgressState(
              isRunning = true,
              isMerge = false,
              currentStep = 1,
              totalSteps = totalSteps.coerceAtLeast(1),
            ),
        )
      }
      val rawResult =
        repository.splitDocumentPdfs(
          doc = doc,
          mode = mode,
          ranges = ranges,
          overlaySettings = activePdfOverlaySettings(),
          isCancelled = { mergeSplitCancelled.get() },
          onProgress = { step, total ->
            _state.update { st ->
              st.copy(mergeSplitProgress = MergeSplitProgressState(isRunning = true, isMerge = false, currentStep = step, totalSteps = total))
            }
          },
        )
      val finalResult =
        if (rawResult != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val allSaved =
            withContext(Dispatchers.IO) {
              rawResult.outputFiles.all { entry ->
                ImageProcessor.savePdfToPublicDownloads(appContext, File(entry.filePath), entry.displayName) != null
              }
            }
          rawResult.copy(savedToDownloads = allSaved)
        } else {
          rawResult
        }
      val stats = computeFullStorageStats(_state.value.documents)
      _state.update {
        it.copy(
          mergeSplitProgress = MergeSplitProgressState(),
          mergeSplitResult = finalResult,
          storageStats = stats,
        )
      }
      if (finalResult != null) {
        if (!finalResult.savedToDownloads && finalResult.outputFiles.size == 1) {
          val first = finalResult.outputFiles.first()
          _safSaveEvents.tryEmit(SafSaveRequest(first.filePath, "${first.displayName}.pdf", "application/pdf"))
        }
        recordLastWork(doc.id, doc.name, LastWorkAction.EXPORT, doc.pageCount)
      } else if (!mergeSplitCancelled.get()) {
        emitSnackbar(appContext.getString(R.string.merge_split_error))
      }
    }
  }

  fun cancelMergeSplit() {
    mergeSplitCancelled.set(true)
    mergeSplitJob?.cancel()
    _state.update { it.copy(mergeSplitProgress = MergeSplitProgressState()) }
  }

  fun shareMergeSplitResult(result: MergeSplitResult) {
    viewModelScope.launch {
      if (result.outputFiles.size == 1) {
        val single = result.outputFiles.first()
        _directShareEvents.emit(PendingShare.Pdf(single.filePath, single.displayName))
      } else if (result.outputFiles.size > 1) {
        _directShareEvents.emit(
          PendingShare.PdfList(
            paths = result.outputFiles.map { it.filePath },
            displayName = result.outputFiles.first().displayName,
          )
        )
      }
    }
  }

  fun dismissMergeSplitResult() {
    _state.update { it.copy(mergeSplitResult = null) }
  }

  // ---- Batch: Note on Page («ملاحظة على الصفحة») ----

  fun openPageNoteForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (draft.document.pages.isEmpty()) return
    val safe = pageIndex.coerceIn(0, draft.document.pages.lastIndex)
    _state.update { it.copy(screen = AppScreen.PageNote(safe)) }
  }

  fun openPageNoteForLatestDocument() {
    val doc =
      _state.value.activeDocuments.firstOrNull { !_state.value.isEffectivelyLocked(it) && it.pages.isNotEmpty() }
    if (doc == null) {
      emitSnackbar(appContext.getString(R.string.redaction_no_document))
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = doc, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.PageNote(0),
      )
    }
  }

  fun closePageNote(pageIndex: Int) {
    _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
  }

  fun savePageNote(pageIndex: Int, note: PageNoteAnnotation) {
    applyPageNoteChange(pageIndex, note, R.string.page_note_saved_snackbar)
  }

  fun removePageNote(pageIndex: Int) {
    applyPageNoteChange(pageIndex, null, R.string.page_note_removed_snackbar)
  }

  private fun applyPageNoteChange(
    pageIndex: Int,
    note: PageNoteAnnotation?,
    snackbarRes: Int,
  ) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val prevDoc = draft.document
    val undoEntry =
      UndoActionEntry(
        id = UUID.randomUUID().toString(),
        docId = prevDoc.id,
        kind = UndoActionKind.PAGE_NOTE,
        labelText =
          appContext.getString(
            if (note != null) R.string.undo_label_note_saved else R.string.undo_label_note_removed,
            pageIndex + 1,
          ),
        previousDocument = prevDoc,
        restorePageIndex = pageIndex,
      )
    ImageProcessor.evictFile(pageFile(draft.document.id, targetPage.fileName))

    var shouldPersist = false
    _state.update { current ->
      val curDraft = current.activeDraft ?: return@update current
      val updatedPages =
        curDraft.document.pages.mapIndexed { idx, p ->
          if (idx == pageIndex) p.copy(noteAnnotation = note) else p
        }
      val updatedDoc = curDraft.document.copy(pages = updatedPages)
      val updatedDocs =
        if (!curDraft.isNewDocument) {
          shouldPersist = true
          current.documents.map { if (it.id == updatedDoc.id) updatedDoc else it }
        } else {
          current.documents
        }
      current.copy(
        documents = updatedDocs,
        activeDraft =
          curDraft.copy(
            document = updatedDoc,
            hasUnsavedChanges = if (curDraft.isNewDocument) true else curDraft.hasUnsavedChanges,
          ),
        screen = AppScreen.DocumentViewer(pageIndex),
        undoHistory = (listOf(undoEntry) + current.undoHistory.filter { it.docId == prevDoc.id }).take(MAX_UNDO_HISTORY),
      )
    }

    if (shouldPersist) {
      persistLibrary()
    }
    recordLastWork(draft.document.id, draft.document.name, LastWorkAction.EDIT, draft.document.pageCount)
    emitSnackbar(
      message =
        appContext.getString(
          if (note != null) R.string.undo_msg_page_note_saved else R.string.undo_msg_page_note_removed,
          pageIndex + 1,
        ),
      undoEntryId = undoEntry.id,
    )
  }

  // ---- Batch: Save via System Picker («احفظ في…»: CreateDocument & OpenDocumentTree) ----

  fun openSaveAsDialog(doc: ScannedDocument, pageIndex: Int = 0) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    if (doc.pages.isEmpty()) return
    _state.update {
      it.copy(
        shareSheetDocument = null,
        saveAsTargetDocument = doc,
        saveAsTargetPageIndex = pageIndex.coerceIn(0, doc.pages.lastIndex),
      )
    }
  }

  fun openSaveAsDialogForActiveDraft(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (draft.document.pages.isEmpty()) return
    viewModelScope.launch {
      val committed =
        if (draft.isNewDocument) persistActiveDraftInternal(draft)
        else draft.document
      openSaveAsDialog(committed, pageIndex)
    }
  }

  fun dismissSaveAsDialog() {
    _state.update { it.copy(saveAsTargetDocument = null) }
  }

  fun executeSaveAs(doc: ScannedDocument, pageIndex: Int, mode: SaveAsMode) {
    if (_state.value.isEffectivelyLocked(doc)) {
      emitLockedBlockedMessage()
      return
    }
    val required =
      if (mode == SaveAsMode.SINGLE_JPG) {
        val singleFile = doc.pages.getOrNull(pageIndex)?.let { listOf(repository.pageFile(doc.id, it.fileName)) }.orEmpty()
        com.example.util.DeviceSpaceHelper.estimateExportRequiredBytes(singleFile)
      } else {
        estimateDocExportBytes(doc)
      }
    guardExportSpace(required) {
      val st = _state.value
      val resolution = st.defaultExportResolution
      val orientation = st.defaultPageOrientation
      _state.update { it.copy(saveAsTargetDocument = null, isBusy = true) }
      viewModelScope.launch {
        val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
        when (mode) {
          SaveAsMode.SINGLE_PDF -> {
            val pdfFile = exportPdfWithSavedDefaults(doc, overlaySettings = activePdfOverlaySettings())
            val stats = computeFullStorageStats(_state.value.documents)
            _state.update { it.copy(isBusy = false, storageStats = stats) }
            if (pdfFile != null) {
              _saveAsSingleEvents.emit(
                SafSaveRequest(
                  sourceFilePath = pdfFile.absolutePath,
                  suggestedFileName = "$baseName.pdf",
                  mimeType = "application/pdf",
                )
              )
            } else {
              emitSnackbar(appContext.getString(R.string.export_error_generic))
            }
          }
          SaveAsMode.SINGLE_JPG -> {
            val jpgFile = repository.exportSinglePageJpeg(doc, pageIndex, resolution = resolution)
            val stats = computeFullStorageStats(_state.value.documents)
            _state.update { it.copy(isBusy = false, storageStats = stats) }
            if (jpgFile != null) {
              _saveAsSingleEvents.emit(
                SafSaveRequest(
                  sourceFilePath = jpgFile.absolutePath,
                  suggestedFileName = jpgFile.name,
                  mimeType = "image/jpeg",
                )
              )
            } else {
              emitSnackbar(appContext.getString(R.string.export_error_generic))
            }
          }
          SaveAsMode.FOLDER_JPGS -> {
            val jpgs = repository.exportDocumentJpegs(doc, resolution = resolution)
            val stats = computeFullStorageStats(_state.value.documents)
            _state.update { it.copy(isBusy = false, storageStats = stats) }
            if (jpgs.isNotEmpty()) {
              _saveAsTreeEvents.emit(
                SaveAsTreeRequest(
                  files = jpgs.map { SaveAsTreeFile(it.absolutePath, it.name, "image/jpeg") },
                  summaryName = doc.name,
                )
              )
            } else {
              emitSnackbar(appContext.getString(R.string.export_error_generic))
            }
          }
          SaveAsMode.FOLDER_PDFS -> {
            val pdfs =
              repository.exportDocumentSeparatePdfs(
                doc = doc,
                overlaySettings = activePdfOverlaySettings(),
                resolution = resolution,
                orientation = orientation,
              )
            val stats = computeFullStorageStats(_state.value.documents)
            _state.update { it.copy(isBusy = false, storageStats = stats) }
            if (pdfs.isNotEmpty()) {
              _saveAsTreeEvents.emit(
                SaveAsTreeRequest(
                  files = pdfs.map { SaveAsTreeFile(it.absolutePath, it.name, "application/pdf") },
                  summaryName = doc.name,
                )
              )
            } else {
              emitSnackbar(appContext.getString(R.string.export_error_generic))
            }
          }
        }
      }
    }
  }

  fun saveOfficeExportWithSystemPicker(result: OfficeExportResult) {
    val file = File(result.filePath)
    if (!file.exists()) {
      emitSnackbar(appContext.getString(R.string.save_as_error))
      return
    }
    viewModelScope.launch {
      _saveAsSingleEvents.emit(
        SafSaveRequest(
          sourceFilePath = result.filePath,
          suggestedFileName = result.displayName,
          mimeType = result.format.mimeType,
        )
      )
    }
  }

  fun onSaveAsSinglePickerResult(destUri: Uri?, request: SafSaveRequest?) {
    if (destUri == null || request == null) {
      emitSnackbar(appContext.getString(R.string.save_as_cancelled))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val outcome =
        SystemSaveHelper.copyFileToDocumentUri(
          context = appContext,
          sourceFilePath = request.sourceFilePath,
          destUri = destUri,
          fallbackName = request.suggestedFileName,
        )
      _state.update { it.copy(isBusy = false) }
      if (outcome.success) {
        emitSnackbar(
          appContext.getString(
            R.string.save_as_single_success,
            outcome.displayName,
            outcome.locationLabel,
          )
        )
      } else {
        emitSnackbar(appContext.getString(R.string.save_as_error))
      }
    }
  }

  fun onSaveAsTreePickerResult(treeUri: Uri?, request: SaveAsTreeRequest?) {
    if (treeUri == null || request == null) {
      emitSnackbar(appContext.getString(R.string.save_as_cancelled))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val outcome =
        SystemSaveHelper.writeFilesToTreeUri(
          context = appContext,
          treeUri = treeUri,
          files = request.files,
        )
      _state.update { it.copy(isBusy = false) }
      when {
        outcome.writtenCount == 0 -> emitSnackbar(appContext.getString(R.string.save_as_error))
        outcome.writtenCount < outcome.totalCount ->
          emitSnackbar(
            appContext.getString(
              R.string.save_as_folder_partial,
              outcome.writtenCount,
              outcome.totalCount,
              outcome.folderLabel,
            )
          )
        else ->
          emitSnackbar(
            appContext.getString(
              R.string.save_as_folder_success,
              outcome.writtenCount,
              outcome.folderLabel,
            )
          )
      }
    }
  }

  // ---- Batch: Open on Camera, Default Folder, Background Processing, Apply to a Batch ----

  fun setOpenOnCamera(enabled: Boolean) {
    scanBehaviorPreferences.setOpenOnCameraEnabled(enabled)
    _state.update { it.copy(openOnCamera = enabled) }
  }

  fun returnHomeFromCameraAutoLaunch() {
    _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
  }

  fun onAutoCameraPermissionDenied() {
    val reason = appContext.getString(R.string.open_camera_permission_denied_reason)
    _state.update {
      it.copy(
        screen = AppScreen.MainTabs,
        currentTab = MainTab.HOME,
        cameraDeniedReason = reason,
      )
    }
    emitSnackbar(reason)
  }

  fun dismissCameraDeniedBanner() {
    _state.update { it.copy(cameraDeniedReason = null) }
  }

  fun notifyCameraSettingNoPermission() {
    emitSnackbar(appContext.getString(R.string.open_camera_enabled_no_permission))
  }

  fun setDefaultFolder(folderPath: String?) {
    val cleaned = folderPath?.takeIf { it in _state.value.folders }
    scanBehaviorPreferences.setDefaultFolder(cleaned)
    _state.update { it.copy(defaultFolder = cleaned) }
    val display =
      if (cleaned == null) appContext.getString(R.string.default_folder_root_label)
      else FolderPathHelper.displayBreadcrumb(cleaned)
    emitSnackbar(appContext.getString(R.string.default_folder_updated_snackbar, display))
  }

  private fun resolveTargetFolderForNewScan(): String? {
    val current = _state.value
    if (current.currentTab == MainTab.FILES && current.selectedFolder != null) {
      if (current.selectedFolder in current.folders) {
        return current.selectedFolder
      }
    }
    val def = current.defaultFolder ?: return null
    if (def in current.folders) {
      return def
    }
    scanBehaviorPreferences.setDefaultFolder(null)
    _state.update { it.copy(defaultFolder = null) }
    emitSnackbar(appContext.getString(R.string.default_folder_deleted_fallback))
    return null
  }

  fun dismissSlowProgressToBackground() {
    _state.update { it.copy(isBgProgressDismissedToBackground = true) }
  }

  fun cancelActiveBackgroundJob() {
    val activeType = BackgroundJobCoordinator.activeProgress.value?.type
    BackgroundJobCoordinator.cancelActiveJob(appContext)
    _state.update {
      it.copy(
        bgJobProgress = null,
        isBgProgressDismissedToBackground = false,
        ocrState = it.ocrState.copy(isRunning = false),
        officeExportProgress = OfficeExportProgressState(),
        compressProgress = CompressPdfProgressState(),
        zipExportProgress = ZipExportProgressState(),
        batchApplyProgress = BatchApplyProgressState(),
      )
    }
    val msgRes =
      when (activeType) {
        BgJobType.OCR -> R.string.ocr_cancelled_message
        BgJobType.OFFICE_EXPORT -> R.string.office_export_cancelled
        else -> R.string.bg_notif_cancelled
      }
    emitSnackbar(appContext.getString(msgRes))
  }

  fun openBackgroundJobResult(jobId: String) {
    if (_state.value.isLoadingLibrary) {
      pendingOpenBgJobId = jobId
      if (_state.value.screen is AppScreen.CameraAutoLaunch) {
        _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
      }
      return
    }
    val entry = BackgroundJobCoordinator.getCompletedResult(jobId) ?: return
    if (entry.errorMessage != null) {
      _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
      emitSnackbar(entry.errorMessage)
      return
    }
    when (val res = entry.result) {
      is BgCompletedResult.OcrDone -> {
        val targetDoc = _state.value.documents.firstOrNull { it.id == res.docId }
        val active = _state.value.activeDraft
        val resolvedDoc = targetDoc ?: active?.document?.takeIf { it.id == res.docId }
        if (resolvedDoc != null) {
          _state.update {
            it.copy(
              activeDraft = ActiveDraft(resolvedDoc, isNewDocument = targetDoc == null, hasUnsavedChanges = false),
              screen = AppScreen.Ocr(res.pageIndex.coerceIn(0, (resolvedDoc.pages.size - 1).coerceAtLeast(0))),
              ocrState = it.ocrState.copy(isRunning = false, result = res.runResult, errorMessage = null),
            )
          }
        }
      }
      is BgCompletedResult.OfficeDone -> {
        _state.update {
          it.copy(
            screen = if (it.screen is AppScreen.CameraAutoLaunch) AppScreen.MainTabs else it.screen,
            officeExportProgress = OfficeExportProgressState(),
            officeExportResult = res.result,
          )
        }
      }
      is BgCompletedResult.CompressDone -> {
        _state.update {
          it.copy(
            screen = if (it.screen is AppScreen.CameraAutoLaunch) AppScreen.MainTabs else it.screen,
            compressProgress = CompressPdfProgressState(),
            compressResult = res.result,
          )
        }
      }
      is BgCompletedResult.ZipDone -> {
        _state.update {
          it.copy(
            screen = if (it.screen is AppScreen.CameraAutoLaunch) AppScreen.MainTabs else it.screen,
            zipExportProgress = ZipExportProgressState(),
            zipExportResult = res.result,
          )
        }
      }
      is BgCompletedResult.PdfExportDone -> {
        val doc = _state.value.activeDocuments.firstOrNull { it.id == res.docId }
        if (doc != null) {
          openDocument(doc)
        } else if (_state.value.screen is AppScreen.CameraAutoLaunch) {
          _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
        }
        val f = File(res.filePath)
        if (f.exists()) {
          _directShareEvents.tryEmit(PendingShare.Pdf(res.filePath, res.docName))
        }
      }
      is BgCompletedResult.BatchApplyDone -> {
        _state.update {
          it.copy(
            screen = if (it.screen is AppScreen.CameraAutoLaunch) AppScreen.MainTabs else it.screen,
            batchApplyProgress = BatchApplyProgressState(),
            batchApplyResult = res.result,
          )
        }
      }
      null -> Unit
    }
  }

  private fun syncBgProgressToState(prog: BgJobProgress?) {
    if (prog == null) {
      _state.update {
        it.copy(
          bgJobProgress = null,
          isBgProgressDismissedToBackground = false,
          ocrState = it.ocrState.copy(isRunning = false),
          officeExportProgress = OfficeExportProgressState(),
          compressProgress = CompressPdfProgressState(),
          zipExportProgress = ZipExportProgressState(),
          batchApplyProgress = BatchApplyProgressState(),
        )
      }
      return
    }
    _state.update { current ->
      val isNewJob = current.bgJobProgress?.jobId != prog.jobId
      current.copy(
        bgJobProgress = prog,
        isBgProgressDismissedToBackground = if (isNewJob) false else current.isBgProgressDismissedToBackground,
      )
    }
  }

  private suspend fun handleBgCompletedEvent(entry: BgCompletedEntry) {
    val stats = computeFullStorageStats(_state.value.documents)
    if (entry.wasCancelled) {
      _state.update {
        it.copy(
          storageStats = stats,
          bgJobProgress = null,
          ocrState = it.ocrState.copy(isRunning = false),
          officeExportProgress = OfficeExportProgressState(),
          compressProgress = CompressPdfProgressState(),
          zipExportProgress = ZipExportProgressState(),
          batchApplyProgress = BatchApplyProgressState(),
        )
      }
      return
    }
    if (entry.errorMessage != null) {
      _state.update {
        it.copy(
          storageStats = stats,
          bgJobProgress = null,
          ocrState =
            if (entry.type == BgJobType.OCR) it.ocrState.copy(isRunning = false, errorMessage = entry.errorMessage)
            else it.ocrState,
          officeExportProgress = OfficeExportProgressState(),
          compressProgress = CompressPdfProgressState(),
          zipExportProgress = ZipExportProgressState(),
          batchApplyProgress = BatchApplyProgressState(),
        )
      }
      if (entry.type != BgJobType.OCR) {
        emitSnackbar(entry.errorMessage)
      }
      return
    }

    when (val res = entry.result) {
      is BgCompletedResult.OcrDone -> {
        _state.update {
          it.copy(
            storageStats = stats,
            ocrState =
              it.ocrState.copy(
                isRunning = false,
                result = res.runResult,
                errorMessage = null,
              ),
          )
        }
      }
      is BgCompletedResult.OfficeDone -> {
        _state.update {
          it.copy(
            storageStats = stats,
            officeExportProgress = OfficeExportProgressState(),
            officeExportResult = res.result,
          )
        }
      }
      is BgCompletedResult.CompressDone -> {
        _state.update {
          it.copy(
            storageStats = stats,
            compressProgress = CompressPdfProgressState(),
            compressResult = res.result,
          )
        }
      }
      is BgCompletedResult.ZipDone -> {
        _state.update {
          it.copy(
            storageStats = stats,
            zipExportProgress = ZipExportProgressState(),
            zipExportResult = res.result,
          )
        }
        if (!res.result.savedToDownloads) {
          _safSaveEvents.tryEmit(
            SafSaveRequest(res.result.filePath, "${res.result.displayName}.zip", "application/zip")
          )
        }
      }
      is BgCompletedResult.PdfExportDone -> {
        _state.update { it.copy(storageStats = stats, isBusy = false) }
        if (res.forShareSheet) {
          _directShareEvents.tryEmit(PendingShare.Pdf(res.filePath, res.docName))
        } else if (res.savedToDownloads) {
          emitSnackbar(
            message = appContext.getString(R.string.saved_to_downloads_success),
            sharePayload = PendingShare.Pdf(res.filePath, res.docName),
          )
        } else {
          val safeName = ArabicUtils.sanitizeFileName(res.docName, "document") + ".pdf"
          _safSaveEvents.tryEmit(SafSaveRequest(res.filePath, safeName, "application/pdf"))
        }
      }
      is BgCompletedResult.BatchApplyDone -> {
        val refreshedLib = withContext(Dispatchers.IO) { repository.loadLibrary() }
        val newStats = computeFullStorageStats(refreshedLib.documents)
        _state.update { cur ->
          val updatedDraft =
            cur.activeDraft?.let { draft ->
              val updatedDoc = refreshedLib.documents.firstOrNull { it.id == draft.document.id }
              if (updatedDoc != null && !draft.isNewDocument) draft.copy(document = updatedDoc) else draft
            }
          cur.copy(
            documents = refreshedLib.documents,
            activeDraft = updatedDraft,
            storageStats = newStats,
            batchApplyProgress = BatchApplyProgressState(),
            batchApplyResult = res.result,
          )
        }
      }
      null -> Unit
    }
  }

  // ---- 4) Apply to a Batch («طبّق على الكل») ----

  fun startBatchApply(operation: BatchApplyOperation) {
    val current = _state.value
    val selectedIds = current.selectedDocIds.toList()
    if (selectedIds.isEmpty()) return
    val selectedDocs = current.activeDocuments.filter { it.id in selectedIds }
    if (selectedDocs.isEmpty()) return

    val unlockedSnapshot = current.sessionUnlockedDocIds.toSet()
    val pdfOverlay = activePdfOverlaySettings()
    val operationLabel =
      when (operation) {
        is BatchApplyOperation.ApplyFilter ->
          appContext.getString(
            R.string.batch_apply_op_filter_label,
            appContext.getString(operation.filter.labelRes),
          )
        is BatchApplyOperation.RotatePages ->
          appContext.getString(
            R.string.batch_apply_op_rotate_label,
            appContext.getString(operation.direction.labelRes),
          )
        is BatchApplyOperation.CompressToSize ->
          appContext.getString(
            R.string.batch_apply_op_compress_label,
            PdfSizeCompressor.formatSizeLabel(appContext, operation.targetBytes),
          )
      }

    val totalCount = selectedDocs.size
    val jobId = "batch_${UUID.randomUUID()}"
    val initDetail = appContext.getString(R.string.batch_apply_progress_count, 0, totalCount)

    _state.update {
      it.copy(
        selectedDocIds = emptySet(),
        batchApplyResult = null,
        isBgProgressDismissedToBackground = false,
        batchApplyProgress =
          BatchApplyProgressState(
            isRunning = true,
            doneCount = 0,
            totalCount = totalCount,
            currentDocName = selectedDocs.first().name,
          ),
      )
    }

    BackgroundJobCoordinator.startJob(
      context = appContext,
      jobId = jobId,
      type = BgJobType.BATCH_APPLY,
      title = appContext.getString(R.string.bg_notif_batch_title, totalCount),
      initialDetail = initDetail,
      initialTotal = totalCount,
      initialIndeterminate = false,
    ) { reporter, isCancelled ->
      var successCount = 0
      val failures = mutableListOf<BatchDocFailure>()
      val outputFiles = mutableListOf<BatchApplyOutputFile>()
      val modifiedDocsById = LinkedHashMap<String, ScannedDocument>()

      selectedDocs.forEachIndexed { idx, doc ->
        if (isCancelled()) {
          if (modifiedDocsById.isNotEmpty()) {
            persistBatchModifiedDocs(modifiedDocsById)
          }
          return@startJob BgJobOutcome.Cancelled
        }

        val stepNum = idx + 1
        val progressDetail = "${doc.name} (${appContext.getString(R.string.batch_apply_progress_count, stepNum, totalCount)})"
        reporter.update(progressDetail, stepNum, totalCount, false)
        _state.update {
          it.copy(
            batchApplyProgress =
              BatchApplyProgressState(
                isRunning = true,
                doneCount = stepNum - 1,
                totalCount = totalCount,
                currentDocName = doc.name,
              )
          )
        }

        val isLocked = doc.isLocked && doc.id !in unlockedSnapshot
        if (isLocked) {
          failures.add(BatchDocFailure(doc.id, doc.name, appContext.getString(R.string.batch_fail_locked)))
          return@forEachIndexed
        }
        if (doc.pages.isEmpty()) {
          failures.add(BatchDocFailure(doc.id, doc.name, appContext.getString(R.string.batch_fail_no_pages)))
          return@forEachIndexed
        }
        val missingPage =
          doc.pages.any { p ->
            val f = repository.pageFile(doc.id, p.fileName)
            !f.exists() || !f.isFile || f.length() <= 0L
          }
        if (missingPage) {
          failures.add(BatchDocFailure(doc.id, doc.name, appContext.getString(R.string.batch_fail_missing_files)))
          return@forEachIndexed
        }

        when (operation) {
          is BatchApplyOperation.ApplyFilter -> {
            val allReadable =
              doc.pages.all { p ->
                val f = repository.pageFile(doc.id, p.fileName)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, opts)
                opts.outWidth > 0 && opts.outHeight > 0
              }
            if (!allReadable) {
              failures.add(BatchDocFailure(doc.id, doc.name, appContext.getString(R.string.batch_fail_corrupt_image)))
            } else {
              val updatedDoc =
                doc.copy(
                  filter = operation.filter,
                  pages = doc.pages.map { it.copy(filterOverride = null) },
                )
              modifiedDocsById[doc.id] = updatedDoc
              successCount++
            }
          }

          is BatchApplyOperation.RotatePages -> {
            val allReadable =
              doc.pages.all { p ->
                val f = repository.pageFile(doc.id, p.fileName)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, opts)
                opts.outWidth > 0 && opts.outHeight > 0
              }
            if (!allReadable) {
              failures.add(BatchDocFailure(doc.id, doc.name, appContext.getString(R.string.batch_fail_corrupt_image)))
            } else {
              val delta = operation.direction.deltaDegrees
              val updatedDoc =
                doc.copy(
                  pages =
                    doc.pages.map { p ->
                      p.copy(rotationDegrees = ImageProcessor.normalizeRotation(p.rotationDegrees + delta))
                    }
                )
              modifiedDocsById[doc.id] = updatedDoc
              successCount++
            }
          }

          is BatchApplyOperation.CompressToSize -> {
            val comp =
              repository.compressDocumentPdfToTarget(
                doc = doc,
                targetBytes = operation.targetBytes,
                overlaySettings = pdfOverlay,
                isCancelled = isCancelled,
                onProgress = { _, _, _, _ -> },
              )
            if (isCancelled()) {
              if (comp != null) File(comp.filePath).delete()
              return@startJob BgJobOutcome.Cancelled
            }
            if (comp == null) {
              failures.add(
                BatchDocFailure(doc.id, doc.name, appContext.getString(R.string.batch_fail_compress_failed))
              )
            } else if (!comp.reachedTarget) {
              val targetLabel = PdfSizeCompressor.formatSizeLabel(appContext, comp.targetBytes)
              val actualLabel = PdfSizeCompressor.formatSizeLabel(appContext, comp.actualBytes)
              File(comp.filePath).delete()
              failures.add(
                BatchDocFailure(
                  doc.id,
                  doc.name,
                  appContext.getString(R.string.batch_fail_compress_target_unreachable, targetLabel, actualLabel),
                )
              )
            } else {
              successCount++
              outputFiles.add(
                BatchApplyOutputFile(
                  docId = doc.id,
                  docName = doc.name,
                  filePath = comp.filePath,
                  displayName = comp.displayName,
                  sizeBytes = comp.actualBytes,
                )
              )
            }
          }
        }
      }

      if (modifiedDocsById.isNotEmpty()) {
        persistBatchModifiedDocs(modifiedDocsById)
      }

      selectedDocs.firstOrNull()?.let { d ->
        if (successCount > 0) {
          recordLastWork(
            d.id,
            d.name,
            if (operation is BatchApplyOperation.CompressToSize) LastWorkAction.EXPORT else LastWorkAction.EDIT,
            d.pageCount,
          )
        }
      }

      val result =
        BatchApplyResult(
          successCount = successCount,
          totalCount = totalCount,
          operationLabel = operationLabel,
          failures = failures,
          outputFiles = outputFiles,
        )

      BgJobOutcome.Completed(
        result = BgCompletedResult.BatchApplyDone(result),
        notifTitle = appContext.getString(R.string.bg_notif_batch_done_title),
        notifBody = appContext.getString(R.string.bg_notif_batch_done_body, successCount, totalCount),
      )
    }
  }

  private suspend fun persistBatchModifiedDocs(modifiedById: Map<String, ScannedDocument>) {
    val lib = repository.loadLibrary()
    val updatedDocs = lib.documents.map { modifiedById[it.id] ?: it }
    repository.saveLibrary(lib.copy(documents = updatedDocs))
    _state.update { cur ->
      val nextDocs = cur.documents.map { modifiedById[it.id] ?: it }
      val nextDraft =
        cur.activeDraft?.let { d ->
          val updated = modifiedById[d.document.id]
          if (updated != null && !d.isNewDocument) d.copy(document = updated) else d
        }
      cur.copy(documents = nextDocs, activeDraft = nextDraft)
    }
  }

  fun cancelBatchApply() {
    val active = BackgroundJobCoordinator.activeProgress.value
    if (active?.type == BgJobType.BATCH_APPLY) {
      BackgroundJobCoordinator.cancelActiveJob(appContext)
    }
    _state.update { it.copy(batchApplyProgress = BatchApplyProgressState()) }
  }

  fun dismissBatchApplyResult() {
    _state.update { it.copy(batchApplyResult = null) }
  }

  fun saveAllBatchCompressedToDownloads(result: BatchApplyResult) {
    if (result.outputFiles.isEmpty()) return
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        var saved = 0
        withContext(Dispatchers.IO) {
          result.outputFiles.forEach { out ->
            val f = File(out.filePath)
            if (f.exists()) {
              val uri = ImageProcessor.savePdfToPublicDownloads(appContext, f, out.displayName)
              if (uri != null) saved++
            }
          }
        }
        _state.update { cur ->
          cur.copy(
            isBusy = false,
            batchApplyResult = cur.batchApplyResult?.copy(savedToDownloadsCount = saved),
          )
        }
        emitSnackbar(
          appContext.getString(R.string.batch_apply_saved_downloads_count, saved, result.outputFiles.size)
        )
      } else {
        _state.update { it.copy(isBusy = false) }
        val files =
          result.outputFiles.mapNotNull { out ->
            val f = File(out.filePath)
            if (f.exists()) SaveAsTreeFile(out.filePath, "${out.displayName}.pdf", "application/pdf")
            else null
          }
        if (files.isNotEmpty()) {
          _saveAsTreeEvents.emit(SaveAsTreeRequest(files, result.operationLabel))
        }
      }
    }
  }

  fun shareAllBatchCompressedPdfs(result: BatchApplyResult) {
    val paths = result.outputFiles.map { it.filePath }.filter { File(it).exists() }
    if (paths.isEmpty()) return
    viewModelScope.launch {
      if (paths.size == 1) {
        _directShareEvents.emit(PendingShare.Pdf(paths.first(), result.outputFiles.first().docName))
      } else {
        _directShareEvents.emit(PendingShare.PdfList(paths, result.operationLabel))
      }
    }
  }

  // ---- Usability batch: Help screen, Real Undo History, Inspection Mode ----

  private val MAX_UNDO_HISTORY = 5

  private fun currentViewerPageIndex(): Int {
    val s = _state.value.screen
    return if (s is AppScreen.DocumentViewer) s.pageIndex else 0
  }

  fun isUndoEntryReversible(entry: UndoActionEntry): Boolean {
    if (!entry.isReversible) return false
    val active = _state.value.activeDraft ?: return false
    if (active.document.id != entry.docId) return false
    return entry.previousDocument.pages.all { page ->
      pageFile(entry.docId, page.fileName).exists()
    }
  }

  fun reversibleUndoHistoryForActiveDraft(): List<UndoActionEntry> {
    val activeDocId = _state.value.activeDraft?.document?.id ?: return emptyList()
    return _state.value.undoHistory
      .filter { it.docId == activeDocId && isUndoEntryReversible(it) }
      .take(MAX_UNDO_HISTORY)
  }

  fun undoDraftAction(entryId: String) {
    val currentState = _state.value
    val activeDraft = currentState.activeDraft ?: return
    val idx = currentState.undoHistory.indexOfFirst { it.id == entryId && it.docId == activeDraft.document.id }
    if (idx < 0) return
    val entry = currentState.undoHistory[idx]
    if (!isUndoEntryReversible(entry)) {
      _state.update { it.copy(undoHistory = it.undoHistory.filterNot { item -> item.id == entryId }) }
      emitSnackbar(appContext.getString(R.string.undo_unavailable_snackbar))
      return
    }

    val restoredDoc = entry.previousDocument
    // Evict cached bitmaps for affected files so thumbnails and viewer refresh immediately
    (activeDraft.document.pages + restoredDoc.pages).forEach { p ->
      ImageProcessor.evictFile(pageFile(restoredDoc.id, p.fileName))
    }

    val shouldPersist = !activeDraft.isNewDocument
    val targetPageIndex = entry.restorePageIndex.coerceIn(0, (restoredDoc.pages.size - 1).coerceAtLeast(0))
    val remainingHistory = currentState.undoHistory.drop(idx + 1).filter { it.docId == restoredDoc.id }

    _state.update { cur ->
      val curDraft = cur.activeDraft ?: return@update cur
      if (curDraft.document.id != restoredDoc.id) return@update cur
      val updatedDocs =
        if (shouldPersist) cur.documents.map { if (it.id == restoredDoc.id) restoredDoc else it }
        else cur.documents
      cur.copy(
        documents = updatedDocs,
        activeDraft =
          curDraft.copy(
            document = restoredDoc,
            hasUnsavedChanges = true,
          ),
        screen = AppScreen.DocumentViewer(targetPageIndex),
        undoHistory = remainingHistory,
      )
    }

    if (shouldPersist) {
      persistLibrary()
    }
    emitSnackbar(appContext.getString(R.string.undo_done_snackbar))
  }

  fun setInspectionModeEnabled(enabled: Boolean) {
    scanBehaviorPreferences.setInspectionModeEnabled(enabled)
    _state.update { it.copy(inspectionMode = enabled) }
  }

  fun openSettingsTabFromIndicator() {
    _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.ME) }
  }

  fun openHelpScreen() {
    _state.update { it.copy(screen = AppScreen.Help) }
  }

  fun closeHelpScreen() {
    _state.update { it.copy(screen = AppScreen.MainTabs) }
  }

  fun tryHelpTopic(topic: HelpTopicId, onStartScan: () -> Unit) {
    val latestUnlocked =
      _state.value.activeDocuments
        .filterNot { _state.value.isEffectivelyLocked(it) || it.pages.isEmpty() }
        .maxByOrNull { it.createdAt }
    when (topic) {
      HelpTopicId.SCAN -> {
        _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
        onStartScan()
      }
      HelpTopicId.FILTERS -> {
        if (latestUnlocked != null) {
          openDocument(latestUnlocked, 0)
        } else {
          _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
          emitSnackbar(appContext.getString(R.string.help_no_doc_yet_toast))
        }
      }
      HelpTopicId.OCR -> {
        if (latestUnlocked != null) {
          openDocument(latestUnlocked, 0)
          openOcrScreen(0)
        } else {
          _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
          emitSnackbar(appContext.getString(R.string.help_no_doc_yet_toast))
        }
      }
      HelpTopicId.EXPORT -> {
        if (latestUnlocked != null) {
          _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
          openShareSheet(latestUnlocked)
        } else {
          _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
          emitSnackbar(appContext.getString(R.string.help_no_doc_yet_toast))
        }
      }
      HelpTopicId.CASE_BUNDLE -> openCaseBundle()
      HelpTopicId.CORRESPONDENCE -> openCorrespondenceTracker()
      HelpTopicId.INSPECTION_TEMPLATES -> openInspectionTemplates()
      HelpTopicId.STAMPS -> openStampLibraryFromHome()
      HelpTopicId.DUPLICATES -> openDuplicatesScreen()
      HelpTopicId.ZIP -> {
        _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.FILES) }
        emitSnackbar(appContext.getString(R.string.help_zip_hint_toast))
      }
      HelpTopicId.COMPRESS -> {
        if (latestUnlocked != null) {
          _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
          openCompressToSizeDialog(latestUnlocked)
        } else {
          _state.update { it.copy(screen = AppScreen.MainTabs, currentTab = MainTab.HOME) }
          emitSnackbar(appContext.getString(R.string.help_no_doc_yet_toast))
        }
      }
    }
  }

  // region Real Page Dewarp («تصحيح انحناء الورق»)

  fun openDewarpForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (pageIndex in draft.document.pages.indices) {
      _state.update { it.copy(screen = AppScreen.Dewarp(pageIndex)) }
    }
  }

  fun openDewarpForLatestDocument() {
    val latest =
      _state.value.activeDocuments
        .sortedByDescending { it.createdAt }
        .firstOrNull { !it.isLocked || it.id in _state.value.sessionUnlockedDocIds }
    if (latest == null || latest.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.dewarp_no_document))
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = latest, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.Dewarp(0),
      )
    }
  }

  fun closeDewarp(pageIndex: Int) {
    if (_state.value.activeDraft != null) {
      _state.update { it.copy(screen = AppScreen.DocumentViewer(pageIndex)) }
    } else {
      _state.update { it.copy(screen = AppScreen.MainTabs) }
    }
  }

  fun notifyDewarpZeroStrength() {
    emitSnackbar(appContext.getString(R.string.dewarp_zero_strength_notice))
  }

  fun applyDewarpToPage(
    pageIndex: Int,
    curve: PageDewarpEngine.DewarpCurve,
    strength: Float,
  ) {
    if (strength <= 0.01f) {
      emitSnackbar(appContext.getString(R.string.dewarp_zero_strength_notice))
      return
    }
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val (status, fileName) =
        repository.saveDewarpedPage(
          docId = draft.document.id,
          sourceFileName = targetPage.fileName,
          sourceRotationDegrees = targetPage.rotationDegrees,
          effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
          curve = curve,
          strength = strength,
        )
      if (status != 1 || fileName == null) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.dewarp_apply_error))
        return@launch
      }
      val prevDoc = _state.value.activeDraft?.document
      val undoEntry =
        prevDoc?.let { doc ->
          UndoActionEntry(
            id = UUID.randomUUID().toString(),
            docId = doc.id,
            kind = UndoActionKind.DEWARP,
            labelText = appContext.getString(R.string.undo_label_dewarp, pageIndex + 1),
            previousDocument = doc,
            restorePageIndex = pageIndex,
          )
        }
      _state.update { current ->
        val currentDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
        val pages =
          currentDraft.document.pages.mapIndexed { idx, p ->
            if (idx == pageIndex) {
              p.copy(
                fileName = fileName,
                rotationDegrees = 0,
                filterOverride = ScanFilter.ORIGINAL,
                preDewarpFileName = p.preDewarpFileName ?: p.fileName,
                preDewarpRotationDegrees =
                  if (p.hasPreDewarpBackup) p.preDewarpRotationDegrees else p.rotationDegrees,
                preDewarpFilterOverride =
                  if (p.hasPreDewarpBackup) p.preDewarpFilterOverride else p.filterOverride,
                isDewarped = true,
                extractedText = null,
              )
            } else {
              p
            }
          }
        val nextHistory =
          if (undoEntry != null) {
            (listOf(undoEntry) + current.undoHistory.filter { it.docId == undoEntry.docId }).take(MAX_UNDO_HISTORY)
          } else {
            current.undoHistory
          }
        val updatedDoc = currentDraft.document.copy(pages = pages)
        val updatedDocs =
          if (!currentDraft.isNewDocument) {
            current.documents.map { if (it.id == updatedDoc.id) updatedDoc else it }
          } else {
            current.documents
          }
        current.copy(
          isBusy = false,
          documents = updatedDocs,
          screen = AppScreen.DocumentViewer(pageIndex),
          activeDraft = currentDraft.copy(document = updatedDoc, hasUnsavedChanges = true),
          undoHistory = nextHistory,
        )
      }
      if (!draft.isNewDocument) {
        persistLibrary()
      }
      emitSnackbar(
        message = appContext.getString(R.string.undo_msg_dewarp, pageIndex + 1),
        undoEntryId = undoEntry?.id,
      )
    }
  }

  fun undoDewarpOnPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    val backupFileName = targetPage.preDewarpFileName ?: return
    _state.update { current ->
      val currentDraft = current.activeDraft ?: return@update current
      val pages =
        currentDraft.document.pages.mapIndexed { idx, p ->
          if (idx == pageIndex) {
            p.copy(
              fileName = backupFileName,
              rotationDegrees = p.preDewarpRotationDegrees,
              filterOverride = p.preDewarpFilterOverride,
              preDewarpFileName = null,
              preDewarpRotationDegrees = 0,
              preDewarpFilterOverride = null,
              isDewarped = false,
              extractedText = null,
            )
          } else {
            p
          }
        }
      val updatedDoc = currentDraft.document.copy(pages = pages)
      val updatedDocs =
        if (!currentDraft.isNewDocument) {
          current.documents.map { if (it.id == updatedDoc.id) updatedDoc else it }
        } else {
          current.documents
        }
      current.copy(
        documents = updatedDocs,
        screen = AppScreen.DocumentViewer(pageIndex),
        activeDraft = currentDraft.copy(document = updatedDoc, hasUnsavedChanges = true),
      )
    }
    if (!draft.isNewDocument) {
      persistLibrary()
    }
    emitSnackbar(appContext.getString(R.string.dewarp_restored_message))
  }

  // endregion

  // region Real OCR Table Detection («كشف الجداول»)

  private var tableDetectJob: Job? = null

  fun openTableDetectForPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    if (_state.value.isEffectivelyLocked(draft.document)) {
      emitLockedBlockedMessage()
      return
    }
    if (pageIndex !in draft.document.pages.indices) return
    _state.update {
      it.copy(
        screen = AppScreen.TableDetect(pageIndex),
        tableDetectState = TableDetectUiState(isScanning = true, statusText = tesseractPrepMessage()),
      )
    }
    runTableDetectionOnPage(pageIndex)
  }

  fun openTableDetectForLatestDocument() {
    val latest =
      _state.value.activeDocuments
        .sortedByDescending { it.createdAt }
        .firstOrNull { !it.isLocked || it.id in _state.value.sessionUnlockedDocIds }
    if (latest == null || latest.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.table_detect_no_document))
      return
    }
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = latest, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.TableDetect(0),
        tableDetectState = TableDetectUiState(isScanning = true, statusText = tesseractPrepMessage()),
      )
    }
    runTableDetectionOnPage(0)
  }

  fun closeTableDetect(pageIndex: Int) {
    tableDetectJob?.cancel()
    tableDetectJob = null
    if (_state.value.activeDraft != null) {
      _state.update {
        it.copy(
          screen = AppScreen.DocumentViewer(pageIndex),
          tableDetectState = TableDetectUiState(),
        )
      }
    } else {
      _state.update {
        it.copy(
          screen = AppScreen.MainTabs,
          tableDetectState = TableDetectUiState(),
        )
      }
    }
  }

  fun runTableDetectionOnPage(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val targetPage = draft.document.pages.getOrNull(pageIndex) ?: return
    tableDetectJob?.cancel()
    tableDetectJob =
      viewModelScope.launch {
        _state.update {
          it.copy(
            tableDetectState =
              TableDetectUiState(
                isScanning = true,
                statusText = tesseractPrepMessage(),
              ),
          )
        }
        try {
          prepareTesseractWithNotice { status ->
            _state.update { cur ->
              cur.copy(tableDetectState = cur.tableDetectState.copy(statusText = status))
            }
          }
          _state.update { cur ->
            cur.copy(
              tableDetectState =
                cur.tableDetectState.copy(
                  statusText = appContext.getString(R.string.table_detect_scanning),
                ),
            )
          }
          val file = pageFile(draft.document.id, targetPage.fileName)
          val effectiveFilter = targetPage.effectiveFilter(draft.document.filter)
          val detectionResult =
            withContext(Dispatchers.IO) {
              val bitmap =
                ImageProcessor.loadProcessedBitmap(
                  file = file,
                  rotationDegrees = targetPage.rotationDegrees,
                  filter = effectiveFilter,
                  maxDimension = 1800,
                ) ?: return@withContext null
              try {
                val wordBoxResult = tesseractEngine.extractWordsWithBoxes(bitmap)
                TableDetectionEngine.detectTable(wordBoxResult)
              } finally {
                bitmap.recycle()
              }
            }
          scheduleTesseractRelease()
          if (detectionResult == null) {
            _state.update { cur ->
              cur.copy(
                tableDetectState =
                  TableDetectUiState(
                    isScanning = false,
                    errorMessage = appContext.getString(R.string.ocr_error_generic),
                  ),
              )
            }
            return@launch
          }
          val foundTable =
            (detectionResult as? TableDetectionEngine.TableDetectionResult.Found)?.table
          _state.update { cur ->
            cur.copy(
              tableDetectState =
                TableDetectUiState(
                  isScanning = false,
                  result = detectionResult,
                  editedTable = foundTable,
                ),
            )
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: OcrFailureException) {
          _state.update { cur ->
            cur.copy(
              tableDetectState =
                TableDetectUiState(
                  isScanning = false,
                  errorMessage = e.userMessage,
                ),
            )
          }
        } catch (_: Throwable) {
          _state.update { cur ->
            cur.copy(
              tableDetectState =
                TableDetectUiState(
                  isScanning = false,
                  errorMessage = appContext.getString(R.string.ocr_error_generic),
                ),
            )
          }
        }
      }
  }

  fun updateDetectedTableCell(row: Int, col: Int, value: String) {
    _state.update { cur ->
      val currentTable = cur.tableDetectState.editedTable ?: return@update cur
      cur.copy(
        tableDetectState =
          cur.tableDetectState.copy(
            editedTable = currentTable.updateCell(row, col, value),
          ),
      )
    }
  }

  fun exportDetectedTableXlsx() {
    val draft = _state.value.activeDraft ?: return
    val table = _state.value.tableDetectState.editedTable ?: return
    viewModelScope.launch {
      _state.update { cur ->
        cur.copy(tableDetectState = cur.tableDetectState.copy(isExporting = true))
      }
      val sheetName = appContext.getString(R.string.table_detect_sheet_name)
      val file = repository.exportDetectedTableXlsx(draft.document.name, table, sheetName)
      if (file == null) {
        _state.update { cur ->
          cur.copy(tableDetectState = cur.tableDetectState.copy(isExporting = false))
        }
        emitSnackbar(appContext.getString(R.string.table_detect_export_error))
        return@launch
      }
      val displayName = file.nameWithoutExtension
      repository.saveOfficeFileToDownloads(file, displayName, OfficeExportFormat.EXCEL)
      _state.update { cur ->
        cur.copy(tableDetectState = cur.tableDetectState.copy(isExporting = false))
      }
      emitSnackbar(
        message = appContext.getString(R.string.table_detect_xlsx_saved, file.name),
        sharePayload =
          PendingShare.OfficeDocument(
            filePath = file.absolutePath,
            displayName = displayName,
            mimeType = OfficeExportFormat.EXCEL.mimeType,
          ),
      )
    }
  }

  fun exportDetectedTablePdf(pageIndex: Int) {
    val draft = _state.value.activeDraft ?: return
    val table = _state.value.tableDetectState.editedTable ?: return
    viewModelScope.launch {
      _state.update { cur ->
        cur.copy(tableDetectState = cur.tableDetectState.copy(isExporting = true))
      }
      val title =
        appContext.getString(
          R.string.table_detect_pdf_title_format,
          draft.document.name,
          pageIndex + 1,
        )
      val file = repository.exportDetectedTablePdf(draft.document.name, table, title)
      if (file == null) {
        _state.update { cur ->
          cur.copy(tableDetectState = cur.tableDetectState.copy(isExporting = false))
        }
        emitSnackbar(appContext.getString(R.string.table_detect_export_error))
        return@launch
      }
      val displayName = file.nameWithoutExtension
      withContext(Dispatchers.IO) {
        ImageProcessor.savePdfToPublicDownloads(appContext, file, displayName)
      }
      _state.update { cur ->
        cur.copy(tableDetectState = cur.tableDetectState.copy(isExporting = false))
      }
      emitSnackbar(
        message = appContext.getString(R.string.table_detect_pdf_saved, file.name),
        sharePayload = PendingShare.Pdf(filePath = file.absolutePath, displayName = displayName),
      )
    }
  }

  // endregion
}
