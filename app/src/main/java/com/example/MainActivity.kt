package com.example

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.IdCardSide
import com.example.model.MAX_DOCUMENT_PAGES
import com.example.model.MainTab
import com.example.model.OfficeExportFormat
import com.example.model.PendingShare
import com.example.model.SavedSignature
import com.example.model.ScanLaunchMode
import com.example.model.ScannedDocument
import com.example.data.BackgroundProcessingService
import com.example.data.BackupArchiveManager
import com.example.data.BgJobType
import com.example.data.BiometricUnlockHelper
import com.example.data.FolderPathHelper
import com.example.data.PdfPrintHelper
import com.example.model.FolderTemplate
import com.example.model.SaveAsTreeRequest
import com.example.model.TrashedDocument
import com.example.ui.AppScreen
import com.example.ui.LockAttemptState
import com.example.ui.LockPromptState
import com.example.ui.SafSaveRequest
import com.example.ui.ScannerAppState
import com.example.ui.ScannerViewModel
import com.example.ui.components.BackgroundJobBanner
import com.example.ui.components.BatchApplyOptionsDialog
import com.example.ui.components.BatchApplyProgressDialog
import com.example.ui.components.BatchApplyResultDialog
import com.example.ui.components.ChooseFolderDialog
import com.example.ui.components.CompressProgressDialog
import com.example.ui.components.CompressResultDialog
import com.example.ui.components.CompressTargetSizeDialog
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DocumentTagsDialog
import com.example.ui.components.EntityNumberNameDialog
import com.example.ui.components.ExportOverlaySheet
import com.example.ui.components.ForgotPasswordDialog
import com.example.ui.components.LongImageProgressDialog
import com.example.ui.components.LongImageResultSheet
import com.example.ui.components.OfficeExportProgressDialog
import com.example.ui.components.OfficeExportResultSheet
import com.example.ui.components.PasswordVerifyDialog
import com.example.ui.components.SaveAsChooserDialog
import com.example.ui.components.SetDocumentLockDialog
import com.example.ui.components.ShareExportSheet
import com.example.ui.components.SpaceWarningDialog
import com.example.ui.components.TextInputDialog
import com.example.ui.components.ZipLockedSkipDialog
import com.example.ui.components.ZipProgressDialog
import com.example.ui.components.ZipResultDialog
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.BookSplitScreen
import com.example.ui.screens.CameraAutoLaunchScreen
import com.example.ui.screens.CaseBundleScreen
import com.example.ui.screens.CorrespondenceScreen
import com.example.ui.screens.CropScreen
import com.example.ui.screens.DateStampScreen
import com.example.ui.screens.DewarpScreen
import com.example.ui.screens.DocumentViewerScreen
import com.example.ui.screens.DuplicatesScreen
import com.example.ui.screens.FilesTab
import com.example.ui.screens.FolderTemplatesScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HomeDashboardTab
import com.example.ui.screens.IdCardScreen
import com.example.ui.screens.InspectionDictionaryScreen
import com.example.ui.screens.InspectionTemplatesScreen
import com.example.ui.screens.MeTab
import com.example.ui.screens.MergeSplitScreen
import com.example.ui.screens.OcrReviewScreen
import com.example.ui.screens.OcrScreen
import com.example.ui.screens.PageNoteScreen
import com.example.ui.screens.QrResultScreen
import com.example.ui.screens.ReceiptOfOriginalScreen
import com.example.ui.screens.RedactionScreen
import com.example.ui.screens.RestoreEnhanceScreen
import com.example.ui.screens.SignaturePadScreen
import com.example.ui.screens.SignaturePlacementScreen
import com.example.ui.screens.SmartEraseScreen
import com.example.ui.screens.StampLibraryScreen
import com.example.ui.screens.TableDetectScreen
import com.example.ui.screens.TagsScreen
import com.example.ui.screens.TemplateFillerScreen
import com.example.ui.screens.TextStampPlacementScreen
import com.example.ui.screens.ToolsTab
import com.example.ui.screens.TranslateScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VersionCompareScreen
import com.example.ui.screens.isSafeHttpUrl
import com.example.ui.theme.AnsScanTheme
import com.example.widget.LastWorkWidgetProvider
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import java.io.File
import java.io.FileInputStream

private sealed interface ActiveDialog {
  data object CreateFolder : ActiveDialog
  data class RenameFolder(val oldName: String) : ActiveDialog
  data class ConfirmDeleteFolder(val folderName: String) : ActiveDialog
  data class RenameDocument(val doc: ScannedDocument) : ActiveDialog
  data class EditDraftName(val currentName: String) : ActiveDialog
  data class MoveDocument(val doc: ScannedDocument) : ActiveDialog
  data object BatchMoveSelected : ActiveDialog
  data object ConfirmBatchDelete : ActiveDialog
  data class ConfirmDeleteDocument(val doc: ScannedDocument) : ActiveDialog
  data class ConfirmDeletePage(val pageIndex: Int) : ActiveDialog
  data class ConfirmRestoreOriginal(val pageIndex: Int) : ActiveDialog
  data object ConfirmDiscardDraft : ActiveDialog
  data object ConfirmClearExports : ActiveDialog
  data object ConfirmDeleteApiKey : ActiveDialog
  data class ConfirmUndoSignature(val pageIndex: Int) : ActiveDialog
  data class ConfirmDeleteSignature(val signature: SavedSignature) : ActiveDialog
  data class ConfirmUndoDateStamp(val pageIndex: Int) : ActiveDialog
  data object ConfirmUndoOverlays : ActiveDialog
  data class ConfirmUndoRestore(val pageIndex: Int) : ActiveDialog
  data class ConfirmUndoErase(val pageIndex: Int) : ActiveDialog
  data object TranslateNeedsKey : ActiveDialog
  data object ConfirmClearBarcodeHistory : ActiveDialog
  data object WhiteboardInstruction : ActiveDialog
  data class ConfirmRereadReviewPage(val pageIndex: Int) : ActiveDialog
  data class ConfirmPermanentDeleteTrash(val item: TrashedDocument) : ActiveDialog
  data class CreateSubfolder(val parent: String) : ActiveDialog
  data class ConfirmArchiveFolder(val folderPath: String) : ActiveDialog
  data class EditDocumentTags(val doc: ScannedDocument) : ActiveDialog
  data class SaveFolderSubtreeTemplate(val folderPath: String) : ActiveDialog
  data class ApplyTemplateInFolder(val parentFolder: String) : ActiveDialog
  data class AskNameBeforeSave(val defaultName: String, val shareAfter: Boolean, val buildPdfFirst: Boolean) : ActiveDialog
  data class EntityNumberBeforeSave(val fallbackPreview: String, val shareAfter: Boolean, val buildPdfFirst: Boolean) : ActiveDialog
  data class ConfirmZipLockedFolder(val folderPath: String, val lockedCount: Int) : ActiveDialog
  data class ConfirmZipLockedSelection(val lockedCount: Int) : ActiveDialog
  data object ChooseDefaultFolder : ActiveDialog
  data object BatchApplyOptions : ActiveDialog
}

class MainActivity : ComponentActivity() {
  private val viewModel: ScannerViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#121315")),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#1E2023")),
    )
    handleLaunchIntent(intent)
    setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AnsScanTheme {
          AnsScanApp(viewModel = viewModel)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleLaunchIntent(intent)
  }

  private fun handleLaunchIntent(intent: Intent?) {
    val docId = intent?.getStringExtra(LastWorkWidgetProvider.EXTRA_OPEN_DOC_ID)
    if (!docId.isNullOrBlank()) {
      intent.removeExtra(LastWorkWidgetProvider.EXTRA_OPEN_DOC_ID)
      viewModel.openDocumentById(docId)
    }
    val bgJobId = intent?.getStringExtra(BackgroundProcessingService.EXTRA_OPEN_BG_JOB_ID)
    if (!bgJobId.isNullOrBlank()) {
      intent.removeExtra(BackgroundProcessingService.EXTRA_OPEN_BG_JOB_ID)
      viewModel.openBackgroundJobResult(bgJobId)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnsScanApp(viewModel: ScannerViewModel) {
  val context = LocalContext.current
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  var activeDialog by remember { mutableStateOf<ActiveDialog?>(null) }
  var dialogError by remember { mutableStateOf<String?>(null) }
  var pendingScanMode by remember { mutableStateOf(ScanLaunchMode.NEW_DOCUMENT) }
  var pendingScanWasAutoContinue by remember { mutableStateOf(false) }
  var pendingPdfTargetOpenDoc by remember { mutableStateOf(false) }
  var pendingIdCardPickSide by remember { mutableStateOf(IdCardSide.FRONT) }
  var pendingSafRequest by remember { mutableStateOf<SafSaveRequest?>(null) }
  var pendingSaveAsSingleRequest by remember { mutableStateOf<SafSaveRequest?>(null) }
  var pendingSaveAsTreeRequest by remember { mutableStateOf<SaveAsTreeRequest?>(null) }
  var pendingCameraPermPurpose by remember { mutableStateOf<String?>(null) }
  var autoLaunchTriggered by remember { mutableStateOf(false) }
  var askedNotificationPerm by remember { mutableStateOf(false) }

  val shareLabel = stringResource(R.string.share)
  val undoLabel = stringResource(R.string.undo_action)

  // Snackbar events (including «مشاركة» and «تراجع» actions)
  LaunchedEffect(viewModel) {
    viewModel.snackbarEvents.collect { event ->
      val actionLabel =
        when {
          event.undoEntryId != null -> undoLabel
          event.sharePayload != null -> shareLabel
          else -> null
        }
      val result =
        snackbarHostState.showSnackbar(
          message = event.message,
          actionLabel = actionLabel,
          duration =
            if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
      if (result == SnackbarResult.ActionPerformed) {
        if (event.undoEntryId != null) {
          viewModel.undoDraftAction(event.undoEntryId)
        } else if (event.sharePayload != null) {
          val launched = launchShareIntent(context, event.sharePayload)
          if (!launched) {
            snackbarHostState.showSnackbar(context.getString(R.string.share_error_no_app))
          }
        }
      }
    }
  }

  // Immediate share events triggered from the Share sheet or batch share
  LaunchedEffect(viewModel) {
    viewModel.directShareEvents.collect { payload ->
      val launched = launchShareIntent(context, payload)
      if (!launched) {
        snackbarHostState.showSnackbar(context.getString(R.string.share_error_no_app))
      }
    }
  }

  // Android 7-9 SAF fallback (zero storage permission needed)
  val handleSafResult: (Uri?, String) -> Unit = { destUri, mimeType ->
    val req = pendingSafRequest
    pendingSafRequest = null
    if (destUri != null && req != null) {
      val ok =
        try {
          val src = File(req.sourceFilePath)
          context.contentResolver.openOutputStream(destUri)?.use { out ->
            FileInputStream(src).use { input ->
              input.copyTo(out)
              out.flush()
            }
          }
          true
        } catch (_: Exception) {
          false
        }
      viewModel.onSafSaveResult(ok, mimeType = mimeType)
    }
  }

  val safPdfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
      handleSafResult(destUri, "application/pdf")
    }

  val safTxtLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { destUri ->
      handleSafResult(destUri, "text/plain")
    }

  val safImageLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { destUri ->
      handleSafResult(destUri, "image/jpeg")
    }

  val safDocxLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument(OfficeExportFormat.WORD.mimeType)
    ) { destUri ->
      handleSafResult(destUri, OfficeExportFormat.WORD.mimeType)
    }

  val safXlsxLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument(OfficeExportFormat.EXCEL.mimeType)
    ) { destUri ->
      handleSafResult(destUri, OfficeExportFormat.EXCEL.mimeType)
    }

  val safBackupLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument(BackupArchiveManager.MIME_TYPE)
    ) { destUri ->
      handleSafResult(destUri, BackupArchiveManager.MIME_TYPE)
    }

  val safZipLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri ->
      handleSafResult(destUri, "application/zip")
    }

  val openBackupPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
      if (uri != null) {
        viewModel.onBackupFileSelected(uri)
      }
    }

  LaunchedEffect(viewModel) {
    viewModel.safSaveEvents.collect { request ->
      pendingSafRequest = request
      when (request.mimeType) {
        "text/plain" -> safTxtLauncher.launch(request.suggestedFileName)
        "image/jpeg" -> safImageLauncher.launch(request.suggestedFileName)
        OfficeExportFormat.WORD.mimeType -> safDocxLauncher.launch(request.suggestedFileName)
        OfficeExportFormat.EXCEL.mimeType -> safXlsxLauncher.launch(request.suggestedFileName)
        BackupArchiveManager.MIME_TYPE -> safBackupLauncher.launch(request.suggestedFileName)
        "application/zip" -> safZipLauncher.launch(request.suggestedFileName)
        else -> safPdfLauncher.launch(request.suggestedFileName)
      }
    }
  }

  val saveAsPdfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
      val req = pendingSaveAsSingleRequest
      pendingSaveAsSingleRequest = null
      viewModel.onSaveAsSinglePickerResult(destUri, req)
    }

  val saveAsJpgLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { destUri ->
      val req = pendingSaveAsSingleRequest
      pendingSaveAsSingleRequest = null
      viewModel.onSaveAsSinglePickerResult(destUri, req)
    }

  val saveAsDocxLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument(OfficeExportFormat.WORD.mimeType)
    ) { destUri ->
      val req = pendingSaveAsSingleRequest
      pendingSaveAsSingleRequest = null
      viewModel.onSaveAsSinglePickerResult(destUri, req)
    }

  val saveAsXlsxLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument(OfficeExportFormat.EXCEL.mimeType)
    ) { destUri ->
      val req = pendingSaveAsSingleRequest
      pendingSaveAsSingleRequest = null
      viewModel.onSaveAsSinglePickerResult(destUri, req)
    }

  val saveAsFolderTreeLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
      val req = pendingSaveAsTreeRequest
      pendingSaveAsTreeRequest = null
      viewModel.onSaveAsTreePickerResult(treeUri, req)
    }

  LaunchedEffect(viewModel) {
    viewModel.saveAsSingleEvents.collect { request ->
      pendingSaveAsSingleRequest = request
      when (request.mimeType) {
        "image/jpeg" -> saveAsJpgLauncher.launch(request.suggestedFileName)
        OfficeExportFormat.WORD.mimeType -> saveAsDocxLauncher.launch(request.suggestedFileName)
        OfficeExportFormat.EXCEL.mimeType -> saveAsXlsxLauncher.launch(request.suggestedFileName)
        else -> saveAsPdfLauncher.launch(request.suggestedFileName)
      }
    }
  }

  LaunchedEffect(viewModel) {
    viewModel.saveAsTreeEvents.collect { request ->
      pendingSaveAsTreeRequest = request
      saveAsFolderTreeLauncher.launch(null)
    }
  }

  LaunchedEffect(viewModel) {
    viewModel.printPdfEvents.collect { req ->
      val outcome =
        PdfPrintHelper.startPrint(
          context = context,
          pdfFile = File(req.filePath),
          jobName = req.jobName,
          pageCount = req.pageCount,
        )
      viewModel.notifyPrintOutcome(outcome)
    }
  }

  // System file picker for importing an existing PDF as pages (zero extra permissions)
  val pdfImportPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
      if (uri != null) {
        viewModel.onPdfPickedForImport(uri, targetOpenDocument = pendingPdfTargetOpenDoc)
      }
    }

  val startPdfImportPicker: (Boolean) -> Unit = { targetOpenDoc ->
    pendingPdfTargetOpenDoc = targetOpenDoc
    pdfImportPickerLauncher.launch(arrayOf("application/pdf"))
  }

  // ML Kit Document Scanner launcher
  val scannerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
      val wasAuto = pendingScanWasAutoContinue
      pendingScanWasAutoContinue = false
      when (result.resultCode) {
        Activity.RESULT_OK -> {
          val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
          val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
          when (pendingScanMode) {
            ScanLaunchMode.NEW_DOCUMENT -> viewModel.onNewScanCompleted(uris)
            ScanLaunchMode.APPEND_TO_DRAFT -> viewModel.onAppendScanCompleted(uris)
            ScanLaunchMode.ID_CARD_FRONT -> uris.firstOrNull()?.let(viewModel::setIdCardFront)
            ScanLaunchMode.ID_CARD_BACK -> uris.firstOrNull()?.let(viewModel::setIdCardBack)
            ScanLaunchMode.WHITEBOARD -> viewModel.onWhiteboardScanCompleted(uris)
            ScanLaunchMode.BOOK_SPREAD -> uris.firstOrNull()?.let(viewModel::onBookSpreadCaptured)
            ScanLaunchMode.RETAKE_PAGE -> viewModel.onRetakePageScanCompleted(uris)
          }
        }
        Activity.RESULT_CANCELED -> viewModel.onScanCancelled(wasAutoContinue = wasAuto)
        else -> viewModel.onScanError(null)
      }
    }

  // Zero-permission Android Photo Picker (multiple images)
  val multiplePhotoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_DOCUMENT_PAGES)
    ) { uris ->
      if (uris.isNotEmpty()) {
        when (pendingScanMode) {
          ScanLaunchMode.NEW_DOCUMENT -> viewModel.onNewScanCompleted(uris)
          ScanLaunchMode.APPEND_TO_DRAFT -> viewModel.onAppendScanCompleted(uris)
          else -> Unit
        }
      }
    }

  // Zero-permission Android Photo Picker (single image for ID card sides)
  val singlePhotoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
      if (uri != null) {
        when (pendingIdCardPickSide) {
          IdCardSide.FRONT -> viewModel.setIdCardFront(uri)
          IdCardSide.BACK -> viewModel.setIdCardBack(uri)
        }
      }
    }

  val startScanner: (ScanLaunchMode) -> Unit = { mode ->
    val activity = context as? Activity
    if (activity != null) {
      val pageLimit =
        when (mode) {
          ScanLaunchMode.NEW_DOCUMENT, ScanLaunchMode.WHITEBOARD -> MAX_DOCUMENT_PAGES
          ScanLaunchMode.APPEND_TO_DRAFT -> {
            val existing = state.activeDraft?.document?.pageCount ?: 0
            (MAX_DOCUMENT_PAGES - existing).coerceAtLeast(0)
          }
          ScanLaunchMode.ID_CARD_FRONT,
          ScanLaunchMode.ID_CARD_BACK,
          ScanLaunchMode.BOOK_SPREAD,
          ScanLaunchMode.RETAKE_PAGE -> 1
        }
      if (pageLimit == 0) {
        viewModel.notifyPageLimitReached()
      } else {
        pendingScanMode = mode
        val launchGmsScanner = {
          val options =
            GmsDocumentScannerOptions.Builder()
              .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
              .setPageLimit(pageLimit)
              .setGalleryImportAllowed(true)
              .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
              .build()
          GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
              try {
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
              } catch (e: Exception) {
                viewModel.onScanError(e.localizedMessage)
              }
            }
            .addOnFailureListener { e ->
              viewModel.onScanError(e.localizedMessage)
            }
        }
        if (pendingScanWasAutoContinue) {
          launchGmsScanner()
        } else {
          viewModel.checkSpaceBeforeCapture { launchGmsScanner() }
        }
      }
    }
  }

  // Rapid batch capture auto-continue («كمّل مسح على طول»)
  LaunchedEffect(viewModel) {
    viewModel.continueScanEvents.collect {
      pendingScanWasAutoContinue = true
      startScanner(ScanLaunchMode.APPEND_TO_DRAFT)
    }
  }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
      val purpose = pendingCameraPermPurpose
      pendingCameraPermPurpose = null
      if (granted) {
        if (purpose == "auto_launch") {
          startScanner(ScanLaunchMode.NEW_DOCUMENT)
        }
      } else {
        if (purpose == "auto_launch") {
          viewModel.onAutoCameraPermissionDenied()
        } else if (purpose == "toggle_setting") {
          viewModel.notifyCameraSettingNoPermission()
        }
      }
    }

  val requestCameraPermission: (String) -> Unit = { purpose ->
    pendingCameraPermPurpose = purpose
    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
  }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
    ) { /* non-blocking: job always runs regardless */ }

  val ensureNotificationPermissionRequested: () -> Unit = {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !askedNotificationPerm &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      askedNotificationPerm = true
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  LaunchedEffect(state.screen) {
    if (state.screen is AppScreen.CameraAutoLaunch) {
      if (!autoLaunchTriggered) {
        autoLaunchTriggered = true
        val hasCameraPerm =
          ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (hasCameraPerm) {
          startScanner(ScanLaunchMode.NEW_DOCUMENT)
        } else {
          requestCameraPermission("auto_launch")
        }
      }
    } else {
      autoLaunchTriggered = false
    }
  }

  val startImageImport: (ScanLaunchMode) -> Unit = { mode ->
    val remaining =
      when (mode) {
        ScanLaunchMode.NEW_DOCUMENT -> MAX_DOCUMENT_PAGES
        ScanLaunchMode.APPEND_TO_DRAFT -> {
          val existing = state.activeDraft?.document?.pageCount ?: 0
          (MAX_DOCUMENT_PAGES - existing).coerceAtLeast(0)
        }
        else -> 1
      }
    if (remaining == 0) {
      viewModel.notifyPageLimitReached()
    } else {
      viewModel.checkSpaceBeforeCapture {
        pendingScanMode = mode
        multiplePhotoPickerLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      }
    }
  }

  val pickIdCardSide: (IdCardSide) -> Unit = { side ->
    pendingIdCardPickSide = side
    singlePhotoPickerLauncher.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    )
  }

  val startQrScanner: () -> Unit = {
    val activity = context as? Activity
    if (activity == null) {
      viewModel.onQrUnavailable()
    } else {
      try {
        val options =
          GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        GmsBarcodeScanning.getClient(activity, options)
          .startScan()
          .addOnSuccessListener { barcode ->
            val raw = barcode.rawValue
            if (raw.isNullOrBlank()) {
              viewModel.notifyQrEmptyResult()
            } else {
              val formatLabel = barcodeFormatLabel(context, barcode.format)
              viewModel.onBarcodeScanned(rawValue = raw, formatLabel = formatLabel)
            }
          }
          .addOnCanceledListener { viewModel.onQrCancelled() }
          .addOnFailureListener { viewModel.onQrUnavailable() }
      } catch (_: Exception) {
        viewModel.onQrUnavailable()
      }
    }
  }

  // Exit selection mode on back press in Files tab
  BackHandler(enabled = state.screen is AppScreen.MainTabs && state.isSelectionMode) {
    viewModel.clearSelection()
  }

  fun triggerSaveDraft(shareAfter: Boolean, buildPdfFirst: Boolean) {
    when {
      viewModel.shouldPromptAskNameOnSave() -> {
        dialogError = null
        activeDialog =
          ActiveDialog.AskNameBeforeSave(
            defaultName = viewModel.resolvePreviewAutoNameForActiveDraft(),
            shareAfter = shareAfter,
            buildPdfFirst = buildPdfFirst,
          )
      }
      viewModel.shouldPromptEntityNumberOnSave() -> {
        dialogError = null
        activeDialog =
          ActiveDialog.EntityNumberBeforeSave(
            fallbackPreview = viewModel.resolvePreviewAutoNameForActiveDraft(),
            shareAfter = shareAfter,
            buildPdfFirst = buildPdfFirst,
          )
      }
      shareAfter -> viewModel.saveActiveDraftAndOpenShareSheet(buildPdfFirst = buildPdfFirst)
      else -> viewModel.saveActiveDraftAndExit()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AnsScanScreenRouter(
      state = state,
      viewModel = viewModel,
      context = context,
      snackbarHostState = snackbarHostState,
      startScanner = startScanner,
      startImageImport = startImageImport,
      startPdfImportPicker = startPdfImportPicker,
      startQrScanner = startQrScanner,
      pickIdCardSide = pickIdCardSide,
      onLaunchBackupPicker = { openBackupPickerLauncher.launch(arrayOf("*/*")) },
      onResetAutoContinue = { pendingScanWasAutoContinue = false },
      onRequestCameraPermission = requestCameraPermission,
      onRequestNotificationPermission = ensureNotificationPermissionRequested,
      onOpenDialog = { dialog ->
        dialogError = null
        activeDialog = dialog
      },
      onTriggerSaveDraft = ::triggerSaveDraft,
    )

    // Subtle blocking overlay during PDF/JPG export, ID card composition, or disk copy
    AnimatedVisibility(visible = state.isBusy, enter = fadeIn(), exit = fadeOut()) {
      Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 6.dp,
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(34.dp), strokeWidth = 3.dp)
            Text(
              text = stringResource(R.string.working_indicator),
              style = MaterialTheme.typography.titleSmall,
            )
          }
        }
      }
    }
  }

  AnsScanOverlayDialogs(
    context = context,
    state = state,
    viewModel = viewModel,
    onRequestNotificationPermission = ensureNotificationPermissionRequested,
  )

  AnsScanActiveDialogHost(
    activeDialog = activeDialog,
    dialogError = dialogError,
    state = state,
    viewModel = viewModel,
    onDismiss = {
      dialogError = null
      activeDialog = null
    },
    onDialogError = { dialogError = it },
    onStartScanner = startScanner,
    onRequestNotificationPermission = ensureNotificationPermissionRequested,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnsScanScreenRouter(
  state: ScannerAppState,
  viewModel: ScannerViewModel,
  context: Context,
  snackbarHostState: SnackbarHostState,
  startScanner: (ScanLaunchMode) -> Unit,
  startImageImport: (ScanLaunchMode) -> Unit,
  startPdfImportPicker: (Boolean) -> Unit,
  startQrScanner: () -> Unit,
  pickIdCardSide: (IdCardSide) -> Unit,
  onLaunchBackupPicker: () -> Unit,
  onResetAutoContinue: () -> Unit,
  onRequestCameraPermission: (String) -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onOpenDialog: (ActiveDialog) -> Unit,
  onTriggerSaveDraft: (shareAfter: Boolean, buildPdfFirst: Boolean) -> Unit,
) {
  val baseDensity = LocalDensity.current
  val effectiveDensity =
    remember(baseDensity, state.inspectionMode) {
      if (state.inspectionMode) {
        Density(
          density = baseDensity.density,
          fontScale = (baseDensity.fontScale * 1.14f).coerceAtMost(1.45f),
        )
      } else {
        baseDensity
      }
    }
  CompositionLocalProvider(LocalDensity provides effectiveDensity) {
  when (val screen = state.screen) {
      AppScreen.CameraAutoLaunch -> {
        CameraAutoLaunchScreen(
          inspectionMode = state.inspectionMode,
          onOpenCameraClick = {
            val hasPerm =
              ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
              startScanner(ScanLaunchMode.NEW_DOCUMENT)
            } else {
              onRequestCameraPermission("auto_launch")
            }
          },
          onQuickScanContinueClick = {
            val hasPerm =
              ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
              viewModel.setAfterScanAction(com.example.model.AfterScanAction.CONTINUE_SCANNING)
              startScanner(ScanLaunchMode.NEW_DOCUMENT)
            } else {
              onRequestCameraPermission("auto_launch")
            }
          },
          onBackHomeClick = viewModel::returnHomeFromCameraAutoLaunch,
        )
      }

      AppScreen.MainTabs -> {
        val inSelection = state.currentTab == MainTab.FILES && state.isSelectionMode
        val showFilesFab =
          state.currentTab == MainTab.FILES &&
            !inSelection &&
            !state.isLoadingLibrary &&
            state.visibleDocuments.isNotEmpty()

        Scaffold(
          modifier = Modifier.fillMaxSize(),
          containerColor = MaterialTheme.colorScheme.background,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          topBar = {
            if (inSelection) {
              TopAppBar(
                colors =
                  TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                navigationIcon = {
                  IconButton(
                    onClick = viewModel::clearSelection,
                    modifier = Modifier.testTag("selection_close_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = stringResource(R.string.clear_selection),
                    )
                  }
                },
                title = {
                  Text(
                    text = stringResource(R.string.selected_count, state.selectedDocIds.size),
                    style = MaterialTheme.typography.titleLarge,
                  )
                },
                actions = {
                  IconButton(
                    onClick = viewModel::selectAllVisibleDocuments,
                    modifier = Modifier.testTag("selection_all_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.SelectAll,
                      contentDescription = stringResource(R.string.select_all),
                    )
                  }
                },
              )
            } else {
              TopAppBar(
                colors =
                  TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                  ),
                title = {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(34.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Rounded.DocumentScanner,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.onPrimary,
                          modifier = Modifier.size(19.dp),
                        )
                      }
                    }
                    Text(
                      text =
                        when (state.currentTab) {
                          MainTab.HOME -> stringResource(R.string.app_name)
                          MainTab.FILES -> stringResource(R.string.nav_files)
                          MainTab.TOOLS -> stringResource(R.string.nav_tools)
                          MainTab.ME -> stringResource(R.string.nav_me)
                        },
                      style =
                        if (state.inspectionMode) MaterialTheme.typography.titleLarge
                        else MaterialTheme.typography.headlineSmall,
                      color = MaterialTheme.colorScheme.onBackground,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                },
                actions = {
                  if (state.inspectionMode) {
                    Surface(
                      onClick = viewModel::openSettingsTabFromIndicator,
                      shape = RoundedCornerShape(999.dp),
                      color = MaterialTheme.colorScheme.primaryContainer,
                      modifier =
                        Modifier.padding(end = 4.dp)
                          .height(48.dp)
                          .testTag("inspection_mode_indicator"),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.TouchApp,
                          contentDescription = stringResource(R.string.inspection_mode_indicator_cd),
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(16.dp),
                        )
                        Text(
                          text = stringResource(R.string.inspection_mode_indicator),
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.onPrimaryContainer,
                          maxLines = 1,
                        )
                      }
                    }
                  }
                  IconButton(
                    onClick = viewModel::openHelpScreen,
                    modifier = Modifier.testTag("top_bar_help_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.HelpOutline,
                      contentDescription = stringResource(R.string.help_screen_title),
                      tint = MaterialTheme.colorScheme.onBackground,
                    )
                  }
                },
              )
            }
          },
          floatingActionButton = {
            if (showFilesFab) {
              ExtendedFloatingActionButton(
                onClick = { startScanner(ScanLaunchMode.NEW_DOCUMENT) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                icon = {
                  Icon(
                    imageVector = Icons.Rounded.DocumentScanner,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                  )
                },
                text = {
                  Text(
                    text = stringResource(R.string.scan_document),
                    style = MaterialTheme.typography.titleMedium,
                  )
                },
                modifier = Modifier.height(56.dp).testTag("files_scan_fab"),
              )
            }
          },
          bottomBar = {
            if (inSelection) {
              BatchSelectionBar(
                onBatchApplyClick = { onOpenDialog(ActiveDialog.BatchApplyOptions) },
                onShareClick = viewModel::batchShareSelectedPdfs,
                onZipExportClick = {
                  onRequestNotificationPermission()
                  val lockedCount = viewModel.countLockedInSelection()
                  val totalCount = state.selectedDocIds.size
                  if (lockedCount > 0 && lockedCount < totalCount) {
                    onOpenDialog(ActiveDialog.ConfirmZipLockedSelection(lockedCount))
                  } else {
                    viewModel.exportSelectedAsZip(skipLocked = false)
                  }
                },
                onCaseBundleClick = { viewModel.openCaseBundle(state.selectedDocIds.toList()) },
                onMoveClick = { onOpenDialog(ActiveDialog.BatchMoveSelected) },
                onArchiveClick = viewModel::batchArchiveSelected,
                onLockClick = viewModel::requestBatchLockSelected,
                onDeleteClick = { onOpenDialog(ActiveDialog.ConfirmBatchDelete) },
              )
            } else {
              AnsBottomNavBar(
                currentTab = state.currentTab,
                onSelectTab = viewModel::selectTab,
                onCenterScanClick = { startScanner(ScanLaunchMode.NEW_DOCUMENT) },
              )
            }
          },
        ) { innerPadding ->
          Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            val activeBg = state.bgJobProgress
            val showBgBanner =
              activeBg != null &&
                (state.isBgProgressDismissedToBackground ||
                  activeBg.type == BgJobType.OCR ||
                  activeBg.type == BgJobType.PDF_EXPORT)
            if (showBgBanner && activeBg != null) {
              BackgroundJobBanner(
                progress = activeBg,
                onCancel = viewModel::cancelActiveBackgroundJob,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
              when (state.currentTab) {
                MainTab.HOME -> {
                  HomeDashboardTab(
                    state = state,
                    pageFileProvider = viewModel::pageFile,
                    onSearchChange = viewModel::onSearchQueryChange,
                    onScanClick = { startScanner(ScanLaunchMode.NEW_DOCUMENT) },
                    onImportImagesClick = { startImageImport(ScanLaunchMode.NEW_DOCUMENT) },
                    onQrScannerClick = startQrScanner,
                    onWhiteboardClick = { onOpenDialog(ActiveDialog.WhiteboardInstruction) },
                    onBookModeClick = { startScanner(ScanLaunchMode.BOOK_SPREAD) },
                    onIdCardClick = viewModel::openIdCardComposer,
                    onSignatureClick = viewModel::openSignaturePadFromLibrary,
                    onDateStampClick = viewModel::openDateStampForLatestDocument,
                    onPdfToolsClick = viewModel::openPdfToolsForLatestDocument,
                    onNewFolderClick = { onOpenDialog(ActiveDialog.CreateFolder) },
                    onRedactionClick = viewModel::openRedactionForLatestDocument,
                    onCaseBundleClick = { viewModel.openCaseBundle() },
                    onReceiptClick = viewModel::openReceiptStandalone,
                    onStampLibraryClick = viewModel::openStampLibraryFromHome,
                    onCompareVersionsClick = viewModel::openVersionCompare,
                    onCorrespondenceClick = viewModel::openCorrespondenceTracker,
                    onInspectionTemplatesClick = viewModel::openInspectionTemplates,
                    onDuplicatesClick = viewModel::openDuplicatesScreen,
                    onMergeSplitClick = viewModel::openMergeSplitScreen,
                    onHelpClick = viewModel::openHelpScreen,
                    onQuickScanContinueClick = {
                      viewModel.setAfterScanAction(com.example.model.AfterScanAction.CONTINUE_SCANNING)
                      startScanner(ScanLaunchMode.NEW_DOCUMENT)
                    },
                    onOpenDocumentByIdClick = viewModel::openDocumentById,
                    onChangeDefaultFolderClick = { onOpenDialog(ActiveDialog.ChooseDefaultFolder) },
                    onOpenAppSettingsClick = { openAppSettings(context) },
                    onDismissCameraDeniedBanner = viewModel::dismissCameraDeniedBanner,
                    onViewAllClick = { viewModel.selectTab(MainTab.FILES) },
                    onDocumentClick = viewModel::openDocument,
                  onRenameDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      onOpenDialog(ActiveDialog.RenameDocument(doc))
                    }
                  },
                  onTagsDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      onOpenDialog(ActiveDialog.EditDocumentTags(doc))
                    }
                  },
                  onMoveDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      onOpenDialog(ActiveDialog.MoveDocument(doc))
                    }
                  },
                  onArchiveDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      viewModel.archiveDocument(doc.id)
                    }
                  },
                  onShareDocumentClick = viewModel::openShareSheet,
                  onLockToggleDocumentClick = viewModel::requestLockOrUnlockDocument,
                  onDeleteDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      onOpenDialog(ActiveDialog.ConfirmDeleteDocument(doc))
                    }
                  },
                )
              }

              MainTab.FILES -> {
                FilesTab(
                  state = state,
                  pageFileProvider = viewModel::pageFile,
                  onSearchChange = viewModel::onSearchQueryChange,
                  onToggleTextSearchMode = viewModel::setTextSearchMode,
                  onReadUnreadPagesClick = viewModel::readUnreadPagesForSearch,
                  onCancelFtsOcrClick = viewModel::cancelFtsBatchOcr,
                  onSelectFolder = viewModel::selectFolder,
                  onCreateFolderClick = { onOpenDialog(ActiveDialog.CreateFolder) },
                  onCreateSubfolderClick = { parent -> onOpenDialog(ActiveDialog.CreateSubfolder(parent)) },
                  onApplyTemplateInFolderClick = { parent ->
                    if (state.folderTemplates.isEmpty()) {
                      viewModel.openFolderTemplatesScreen()
                    } else {
                      onOpenDialog(ActiveDialog.ApplyTemplateInFolder(parent))
                    }
                  },
                  onSaveFolderSubtreeTemplateClick = { folder ->
                    onOpenDialog(ActiveDialog.SaveFolderSubtreeTemplate(folder))
                  },
                  onRenameFolderClick = { folder -> onOpenDialog(ActiveDialog.RenameFolder(folder)) },
                  onArchiveFolderClick = { folder ->
                    onOpenDialog(ActiveDialog.ConfirmArchiveFolder(folder))
                  },
                  onExportFolderZipClick = { folder ->
                    onRequestNotificationPermission()
                    val total = viewModel.countDocsInFolder(folder)
                    val locked = viewModel.countLockedInFolder(folder)
                    if (locked > 0 && locked < total) {
                      onOpenDialog(ActiveDialog.ConfirmZipLockedFolder(folder, locked))
                    } else {
                      viewModel.exportFolderAsZip(folder, skipLocked = false)
                    }
                  },
                  onDeleteFolderClick = { folder ->
                    onOpenDialog(ActiveDialog.ConfirmDeleteFolder(folder))
                  },
                  onSelectTagFilter = viewModel::selectTagFilter,
                  onOpenTagsManagerClick = viewModel::openTagsScreen,
                  onScanClick = { startScanner(ScanLaunchMode.NEW_DOCUMENT) },
                  onImportImagesClick = { startImageImport(ScanLaunchMode.NEW_DOCUMENT) },
                  onDocumentClick = viewModel::openDocument,
                  onOpenDocumentAtPage = { doc, pageIndex -> viewModel.openDocument(doc, pageIndex) },
                  onToggleSelection = viewModel::toggleDocumentSelection,
                  onRenameDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      onOpenDialog(ActiveDialog.RenameDocument(doc))
                    }
                  },
                  onTagsDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      onOpenDialog(ActiveDialog.EditDocumentTags(doc))
                    }
                  },
                  onMoveDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      onOpenDialog(ActiveDialog.MoveDocument(doc))
                    }
                  },
                  onArchiveDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      viewModel.archiveDocument(doc.id)
                    }
                  },
                  onShareDocumentClick = viewModel::openShareSheet,
                  onLockToggleDocumentClick = viewModel::requestLockOrUnlockDocument,
                  onDeleteDocumentClick = { doc ->
                    if (viewModel.ensureUnlockedForAction(doc)) {
                      onOpenDialog(ActiveDialog.ConfirmDeleteDocument(doc))
                    }
                  },
                  archivedCount = state.archivedBadgeCount,
                  onOpenArchiveClick = viewModel::openArchiveScreen,
                  trashCount = state.trashedDocuments.size,
                  onOpenTrashClick = viewModel::openTrashScreen,
                )
              }

              MainTab.TOOLS -> {
                ToolsTab(
                  hasGeminiApiKey = state.hasGeminiApiKey,
                  onScanClick = { startScanner(ScanLaunchMode.NEW_DOCUMENT) },
                  onImportImagesClick = { startImageImport(ScanLaunchMode.NEW_DOCUMENT) },
                  onImportPdfPagesClick = { startPdfImportPicker(false) },
                  onFullTextSearchClick = viewModel::openFullTextSearchFromTools,
                  onQrScannerClick = startQrScanner,
                  onWhiteboardClick = { onOpenDialog(ActiveDialog.WhiteboardInstruction) },
                  onBookModeClick = { startScanner(ScanLaunchMode.BOOK_SPREAD) },
                  onIdCardClick = viewModel::openIdCardComposer,
                  onFlattenIlluminationClick = viewModel::openFlattenForLatestDocument,
                  onRestoreEnhanceClick = viewModel::openRestoreEnhanceForLatestDocument,
                  onTranslateClick = {
                    if (state.hasGeminiApiKey) {
                      viewModel.openTranslateForLatestDocument()
                    } else {
                      onOpenDialog(ActiveDialog.TranslateNeedsKey)
                    }
                  },
                  onSignatureClick = viewModel::openSignaturePadFromLibrary,
                  onDateStampClick = viewModel::openDateStampForLatestDocument,
                  onPdfToolsClick = viewModel::openPdfToolsForLatestDocument,
                  onNewFolderClick = { onOpenDialog(ActiveDialog.CreateFolder) },
                  onRedactionClick = viewModel::openRedactionForLatestDocument,
                  onCaseBundleClick = { viewModel.openCaseBundle() },
                  onReceiptClick = viewModel::openReceiptStandalone,
                  onStampLibraryClick = viewModel::openStampLibraryFromHome,
                  onCompareVersionsClick = viewModel::openVersionCompare,
                  onCorrespondenceClick = viewModel::openCorrespondenceTracker,
                  onInspectionTemplatesClick = viewModel::openInspectionTemplates,
                  onTagsClick = viewModel::openTagsScreen,
                  onFolderTemplatesClick = viewModel::openFolderTemplatesScreen,
                  onDuplicatesClick = viewModel::openDuplicatesScreen,
                  onArchiveClick = viewModel::openArchiveScreen,
                  onMergeSplitClick = viewModel::openMergeSplitScreen,
                  onPageNoteClick = viewModel::openPageNoteForLatestDocument,
                  onDewarpClick = viewModel::openDewarpForLatestDocument,
                  onTableDetectClick = viewModel::openTableDetectForLatestDocument,
                )
              }

              MainTab.ME -> {
                MeTab(
                  versionName = BuildConfig.VERSION_NAME,
                  stats = state.storageStats,
                  hasApiKey = state.hasGeminiApiKey,
                  dictionaryEnabled = state.dictEnabled,
                  dictionaryTermsCount = state.dictTerms.size,
                  lastBackupEpochMs = state.lastBackupEpochMs,
                  biometricEnrolled = state.biometricEnrolled,
                  biometricEnabled = state.biometricEnabled,
                  afterScanAction = state.afterScanAction,
                  openOnCamera = state.openOnCamera,
                  inspectionMode = state.inspectionMode,
                  defaultFolder = state.defaultFolder,
                  autoNamingMode = state.autoNamingMode,
                  autoNamingDefaultType = state.autoNamingDefaultType,
                  onOpenDictionaryClick = viewModel::openInspectionDictionary,
                  onOpenBackupClick = viewModel::openBackupScreen,
                  onOpenHelpClick = viewModel::openHelpScreen,
                  onBiometricToggle = viewModel::setBiometricUnlockEnabled,
                  onAfterScanActionChange = viewModel::setAfterScanAction,
                  onOpenOnCameraToggle = { enabled ->
                    viewModel.setOpenOnCamera(enabled)
                    if (
                      enabled &&
                      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                      onRequestCameraPermission("toggle_setting")
                    }
                  },
                  onInspectionModeToggle = viewModel::setInspectionModeEnabled,
                  onChangeDefaultFolderClick = { onOpenDialog(ActiveDialog.ChooseDefaultFolder) },
                  onAutoNamingModeChange = viewModel::setAutoNamingMode,
                  onAutoNamingDefaultTypeChange = viewModel::setAutoNamingDefaultType,
                  defaultFilter = state.defaultFilter,
                  defaultExportResolution = state.defaultExportResolution,
                  defaultExportFormat = state.defaultExportFormat,
                  defaultCompressBytes = state.defaultCompressBytes,
                  defaultPageOrientation = state.defaultPageOrientation,
                  onDefaultFilterChange = viewModel::setSavedDefaultFilter,
                  onDefaultExportResolutionChange = viewModel::setSavedDefaultExportResolution,
                  onDefaultExportFormatChange = viewModel::setSavedDefaultExportFormat,
                  onDefaultCompressBytesChange = viewModel::setSavedDefaultCompressBytes,
                  onDefaultPageOrientationChange = viewModel::setSavedDefaultPageOrientation,
                  onResetSavedDefaults = viewModel::resetSavedDefaults,
                  onSaveApiKey = viewModel::saveGeminiApiKey,
                  onDeleteApiKeyRequest = { onOpenDialog(ActiveDialog.ConfirmDeleteApiKey) },
                  onOpenAiStudioLink = {
                    val launched =
                      try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))
                        context.startActivity(intent)
                        true
                      } catch (_: Exception) {
                        false
                      }
                    if (!launched) {
                      Toast.makeText(
                        context,
                        context.getString(R.string.open_link_error),
                        Toast.LENGTH_SHORT,
                      ).show()
                    }
                  },
                  onClearExportsRequest = { onOpenDialog(ActiveDialog.ConfirmClearExports) },
                )
              }
            }
          }
          }
        }
      }

      is AppScreen.DocumentViewer -> {
        val draft = state.activeDraft
        if (draft != null) {
          DocumentViewerScreen(
            draft = draft,
            pageIndex = screen.pageIndex,
            snackbarHostState = snackbarHostState,
            pageFileProvider = viewModel::pageFile,
            onBackClick = {
              if (draft.isNewDocument && draft.hasUnsavedChanges && draft.document.pages.isNotEmpty()) {
                onOpenDialog(ActiveDialog.ConfirmDiscardDraft)
              } else if (!draft.isNewDocument && draft.hasUnsavedChanges) {
                viewModel.saveActiveDraftAndExit()
              } else {
                viewModel.discardActiveDraft()
              }
            },
            onRenameClick = {
              onOpenDialog(ActiveDialog.EditDraftName(draft.document.name))
            },
            onAddPagesCameraClick = { startScanner(ScanLaunchMode.APPEND_TO_DRAFT) },
            onImportImagesClick = { startImageImport(ScanLaunchMode.APPEND_TO_DRAFT) },
            onImportPdfPagesClick = { startPdfImportPicker(true) },
            onSelectPage = viewModel::selectViewerPage,
            onApplyDocumentFilter = viewModel::applyFilterToDocument,
            onApplyPageFilter = viewModel::applyFilterToPage,
            onRotateLeft = { idx -> viewModel.rotatePage(idx, -90) },
            onRotateRight = { idx -> viewModel.rotatePage(idx, 90) },
            onMoveRightInRtl = { idx -> viewModel.movePage(idx, -1) },
            onMoveLeftInRtl = { idx -> viewModel.movePage(idx, +1) },
            onCropClick = viewModel::openCropScreen,
            onDeletePageRequest = { idx -> onOpenDialog(ActiveDialog.ConfirmDeletePage(idx)) },
            onDeleteDocumentRequest = {
              onOpenDialog(ActiveDialog.ConfirmDeleteDocument(draft.document))
            },
            onSaveLibraryClick = { onTriggerSaveDraft(false, false) },
            onOcrClick = viewModel::openOcrScreen,
            onReviewTextClick = viewModel::openOcrReview,
            onTranslateClick = { idx ->
              if (state.hasGeminiApiKey) {
                viewModel.openTranslateForPage(idx)
              } else {
                onOpenDialog(ActiveDialog.TranslateNeedsKey)
              }
            },
            onFlattenIlluminationClick = viewModel::flattenPage,
            onUndoFlattenClick = viewModel::undoFlattenPage,
            onAutoFixOrientationClick = viewModel::autoFixPageOrientation,
            onUndoAutoRotateClick = viewModel::undoAutoRotatePage,
            onRetakePageClick = { idx ->
              viewModel.prepareRetakePage(idx)
              startScanner(ScanLaunchMode.RETAKE_PAGE)
            },
            showReviewBatchBar = state.showReviewBatchBar,
            onContinueScanClick = {
              onResetAutoContinue()
              startScanner(ScanLaunchMode.APPEND_TO_DRAFT)
            },
            onRestoreEnhanceClick = viewModel::openRestoreEnhanceForPage,
            onUndoRestoreRequest = { idx -> onOpenDialog(ActiveDialog.ConfirmUndoRestore(idx)) },
            onSmartEraseClick = viewModel::openSmartEraseForPage,
            onUndoEraseRequest = { idx -> onOpenDialog(ActiveDialog.ConfirmUndoErase(idx)) },
            onSignatureClick = viewModel::openSignaturePadForPage,
            onUndoSignatureRequest = { idx -> onOpenDialog(ActiveDialog.ConfirmUndoSignature(idx)) },
            onDateStampClick = viewModel::openDateStampForPage,
            onUndoDateStampRequest = { idx -> onOpenDialog(ActiveDialog.ConfirmUndoDateStamp(idx)) },
            onOverlaySheetClick = { viewModel.openOverlaySheet(draft.document) },
            onUndoOverlaysRequest = { onOpenDialog(ActiveDialog.ConfirmUndoOverlays) },
            onPrintClick = { viewModel.printDocument(draft.document) },
            onSaveAsClick = { viewModel.openSaveAsDialogForActiveDraft(screen.pageIndex) },
            onExportLongImageClick = viewModel::exportActiveDraftAsLongImage,
            onExportToWordClick = {
              onRequestNotificationPermission()
              viewModel.exportActiveDraftToOffice(OfficeExportFormat.WORD)
            },
            onExportToWordImagesClick = {
              onRequestNotificationPermission()
              viewModel.exportActiveDraftToOffice(OfficeExportFormat.WORD_IMAGES)
            },
            onExportToExcelClick = {
              onRequestNotificationPermission()
              viewModel.exportActiveDraftToOffice(OfficeExportFormat.EXCEL)
            },
            onLockToggleClick = { viewModel.requestLockOrUnlockDocument(draft.document) },
            onTagsClick = {
              if (viewModel.ensureUnlockedForAction(draft.document)) {
                onOpenDialog(ActiveDialog.EditDocumentTags(draft.document))
              }
            },
            onArchiveClick = {
              if (viewModel.ensureUnlockedForAction(draft.document)) {
                viewModel.archiveDocument(draft.document.id)
              }
            },
            onRedactionClick = viewModel::openRedactionForPage,
            onReceiptClick = viewModel::openReceiptForActiveDraft,
            onStampLibraryClick = viewModel::openStampLibraryForPage,
            onUndoTextStampClick = viewModel::undoTextStampOnPage,
            onPageNoteClick = viewModel::openPageNoteForPage,
            onCompressToSizeClick = { viewModel.openCompressToSizeDialog(draft.document) },
            onShareClick = { onTriggerSaveDraft(true, false) },
            onSavePdfClick = { onTriggerSaveDraft(true, true) },
            undoHistory =
              remember(state.undoHistory, draft.document.id) {
                viewModel.reversibleUndoHistoryForActiveDraft()
              },
            inspectionMode = state.inspectionMode,
            onUndoActionClick = viewModel::undoDraftAction,
            onOpenSettingsFromIndicator = viewModel::openSettingsTabFromIndicator,
            onDewarpClick = viewModel::openDewarpForPage,
            onUndoDewarpClick = viewModel::undoDewarpOnPage,
            onTableDetectClick = viewModel::openTableDetectForPage,
          )
        }
      }

      is AppScreen.CropPage -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          CropScreen(
            page = targetPage,
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            onBackClick = { viewModel.closeCropScreen(screen.pageIndex) },
            onRestoreOriginalRequest = {
              onOpenDialog(ActiveDialog.ConfirmRestoreOriginal(screen.pageIndex))
            },
            onApplyCrop = { quad, rotation ->
              viewModel.applyPerspectiveCrop(screen.pageIndex, quad, rotation)
            },
          )
        }
      }

      is AppScreen.Ocr -> {
        val draft = state.activeDraft
        if (draft != null) {
          OcrScreen(
            documentName = draft.document.name,
            pageIndex = screen.pageIndex,
            totalDocumentPages = draft.document.pageCount,
            ocrState = state.ocrState,
            hasGeminiApiKey = state.hasGeminiApiKey,
            snackbarHostState = snackbarHostState,
            onBackClick = { viewModel.closeOcrScreen(screen.pageIndex) },
            onEngineSelected = viewModel::setOcrEngine,
            onRangeSelected = viewModel::setOcrRange,
            onStartOcr = {
              onRequestNotificationPermission()
              viewModel.startOcr(screen.pageIndex)
            },
            onCancelOcr = viewModel::cancelOcr,
            onContinueInBackground = { viewModel.continueOcrInBackground(screen.pageIndex) },
            onOpenKeySettings = viewModel::openKeySettingsFromOcr,
            onCopyText = { text ->
              val clipboard =
                context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              clipboard?.setPrimaryClip(ClipData.newPlainText(draft.document.name, text))
              viewModel.notifyTextCopied()
            },
            onShareText = viewModel::shareOcrPlainText,
            onSaveTextFile = viewModel::saveOcrTextFile,
            onSaveTextToDownloads = viewModel::saveOcrTextToDownloads,
            onReviewText = viewModel::openOcrReview,
            onDetectTableClick = viewModel::openTableDetectForPage,
          )
        }
      }

      is AppScreen.OcrReview -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          OcrReviewScreen(
            documentName = draft.document.name,
            pageIndex = screen.pageIndex,
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            savedText = targetPage.extractedText,
            hasPreviousSavedText = targetPage.hasPreviousExtractedText,
            ocrSource = targetPage.ocrSource,
            lowConfidenceWords = targetPage.lowConfidenceWords,
            meanConfidence = targetPage.ocrMeanConfidence,
            reviewState = state.reviewState,
            snackbarHostState = snackbarHostState,
            onBackClick = { viewModel.closeOcrReview(screen.pageIndex) },
            onCancelOcr = viewModel::cancelReviewOcr,
            onSaveCorrection = { edited -> viewModel.saveOcrReviewEdit(screen.pageIndex, edited) },
            onUndoCorrection = { viewModel.undoOcrReviewEdit(screen.pageIndex) },
            onRequestReread = {
              onOpenDialog(ActiveDialog.ConfirmRereadReviewPage(screen.pageIndex))
            },
            onCopyText = { text ->
              val clipboard =
                context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              clipboard?.setPrimaryClip(ClipData.newPlainText(draft.document.name, text))
              viewModel.notifyTextCopied()
            },
            onShareText = viewModel::shareOcrPlainText,
          )
        }
      }

      AppScreen.InspectionDictionary -> {
        InspectionDictionaryScreen(
          enabled = state.dictEnabled,
          terms = state.dictTerms,
          snackbarHostState = snackbarHostState,
          onBackClick = viewModel::closeInspectionDictionary,
          onToggleEnabled = viewModel::setDictionaryEnabled,
          onAddTerm = viewModel::addDictionaryTerm,
          onDeleteTerm = viewModel::removeDictionaryTerm,
        )
      }

      is AppScreen.RestoreEnhance -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          RestoreEnhanceScreen(
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            snackbarHostState = snackbarHostState,
            onCancel = { viewModel.closeRestoreEnhance(screen.pageIndex) },
            onApply = { params -> viewModel.applyRestoreEnhanceToPage(screen.pageIndex, params) },
            onNoChangeNotice = viewModel::notifyRestoreNoChange,
          )
        }
      }

      is AppScreen.Dewarp -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          DewarpScreen(
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            snackbarHostState = snackbarHostState,
            isBusy = state.isBusy,
            onCancel = { viewModel.closeDewarp(screen.pageIndex) },
            onApplyDewarp = { curve, strength ->
              viewModel.applyDewarpToPage(screen.pageIndex, curve, strength)
            },
            onZeroStrengthNotice = viewModel::notifyDewarpZeroStrength,
          )
        }
      }

      is AppScreen.TableDetect -> {
        val draft = state.activeDraft
        if (draft != null) {
          TableDetectScreen(
            documentName = draft.document.name,
            pageNumber = screen.pageIndex + 1,
            uiState = state.tableDetectState,
            snackbarHostState = snackbarHostState,
            onBackClick = { viewModel.closeTableDetect(screen.pageIndex) },
            onRetryClick = { viewModel.runTableDetectionOnPage(screen.pageIndex) },
            onUpdateCell = viewModel::updateDetectedTableCell,
            onExportXlsxClick = viewModel::exportDetectedTableXlsx,
            onExportPdfClick = { viewModel.exportDetectedTablePdf(screen.pageIndex) },
          )
        }
      }

      is AppScreen.SmartErase -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          SmartEraseScreen(
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            snackbarHostState = snackbarHostState,
            onCancel = { viewModel.closeSmartErase(screen.pageIndex) },
            onApplyStrokes = { strokes -> viewModel.applySmartEraseToPage(screen.pageIndex, strokes) },
            onShowMessage = viewModel::notifySmartEraseMessage,
          )
        }
      }

      is AppScreen.Translate -> {
        val draft = state.activeDraft
        if (draft != null) {
          TranslateScreen(
            documentName = draft.document.name,
            pageIndex = screen.pageIndex,
            totalDocumentPages = draft.document.pageCount,
            translateState = state.translateState,
            snackbarHostState = snackbarHostState,
            onBackClick = { viewModel.closeTranslate(screen.pageIndex) },
            onTargetLanguageSelected = viewModel::setTranslateTargetLanguage,
            onRangeSelected = viewModel::setTranslateRange,
            onStartTranslate = { viewModel.startTranslate(screen.pageIndex) },
            onCancelTranslate = viewModel::cancelTranslate,
            onCopyText = { text ->
              val clipboard =
                context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              clipboard?.setPrimaryClip(ClipData.newPlainText(draft.document.name, text))
              viewModel.notifyTranslateCopied()
            },
            onShareText = viewModel::shareTranslatedText,
            onSaveTextToDownloads = viewModel::saveTranslatedTextToDownloads,
          )
        }
      }

      is AppScreen.SignaturePad -> {
        val draft = state.activeDraft
        val docTitle = if (screen.pageIndex != null) draft?.document?.name else null
        SignaturePadScreen(
          documentTitle = docTitle,
          canSignLatestDoc = state.latestDocument != null,
          savedSignatures = state.savedSignatures,
          signatureFileProvider = viewModel::signatureFile,
          snackbarHostState = snackbarHostState,
          onBackClick = { viewModel.closeSignaturePad(screen.pageIndex) },
          onSaveStrokes = { strokes, w, h ->
            viewModel.saveSignatureAndMaybePlace(screen.pageIndex, strokes, w, h)
          },
          onSelectSavedSignature = { sig ->
            viewModel.selectSavedSignature(screen.pageIndex, sig)
          },
          onDeleteSignatureRequest = { sig ->
            onOpenDialog(ActiveDialog.ConfirmDeleteSignature(sig))
          },
          onSignLatestDocumentClick = viewModel::openSignaturePadForLatestDocument,
        )
      }

      is AppScreen.SignaturePlacement -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          SignaturePlacementScreen(
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            signaturePngFile = viewModel.signatureFile(screen.signature.fileName),
            onCancel = { viewModel.cancelSignaturePlacement(screen.pageIndex) },
            onApply = { cx, cy, widthFrac, rotation ->
              viewModel.applySignatureToPage(
                pageIndex = screen.pageIndex,
                signature = screen.signature,
                centerXFraction = cx,
                centerYFraction = cy,
                widthFraction = widthFrac,
                signatureRotationDegrees = rotation,
              )
            },
          )
        }
      }

      is AppScreen.DateStamp -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          DateStampScreen(
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            onCancel = { viewModel.closeDateStamp(screen.pageIndex) },
            onApply = { stampText, corner, size ->
              viewModel.applyDateStampToPage(
                pageIndex = screen.pageIndex,
                stampText = stampText,
                corner = corner,
                size = size,
              )
            },
          )
        }
      }

      AppScreen.QrResult -> {
        QrResultScreen(
          activeRecord = state.activeBarcodeRecord,
          history = state.barcodeHistory,
          snackbarHostState = snackbarHostState,
          onBackClick = viewModel::closeQrResult,
          onScanAgainClick = startQrScanner,
          onSelectHistoryItem = viewModel::selectBarcodeHistoryItem,
          onCopyClick = { value ->
            val clipboard =
              context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("QR", value))
            viewModel.notifyQrCopied()
          },
          onOpenBrowserClick = { url ->
            if (!isSafeHttpUrl(url)) {
              viewModel.notifyQrOpenUrlError()
            } else {
              val opened =
                try {
                  context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())))
                  true
                } catch (_: Exception) {
                  false
                }
              if (!opened) viewModel.notifyQrOpenUrlError()
            }
          },
          onShareClick = viewModel::shareBarcodeValue,
          onClearHistoryRequest = { onOpenDialog(ActiveDialog.ConfirmClearBarcodeHistory) },
        )
      }

      AppScreen.IdCardComposer -> {
        IdCardScreen(
          frontUri = state.idCardFrontUri,
          backUri = state.idCardBackUri,
          onBackClick = viewModel::closeIdCardComposer,
          onScanFront = { startScanner(ScanLaunchMode.ID_CARD_FRONT) },
          onPickFront = { pickIdCardSide(IdCardSide.FRONT) },
          onScanBack = { startScanner(ScanLaunchMode.ID_CARD_BACK) },
          onPickBack = { pickIdCardSide(IdCardSide.BACK) },
          onComposeClick = viewModel::composeAndOpenIdCard,
        )
      }

      is AppScreen.BookSplit -> {
        val spreadFile = viewModel.pageFile(screen.spreadDocId, screen.spreadFileName)
        BookSplitScreen(
          sourceFile = spreadFile,
          onCancel = { viewModel.cancelBookSplit(screen.spreadDocId) },
          onSaveSplit = { splitFraction, flatten ->
            viewModel.saveBookSplit(
              spreadDocId = screen.spreadDocId,
              spreadFileName = screen.spreadFileName,
              splitFraction = splitFraction,
              flatten = flatten,
            )
          },
        )
      }

      AppScreen.Backup -> {
        BackupScreen(
          backupState = state.backupState,
          lastBackupEpochMs = state.lastBackupEpochMs,
          onBackClick = viewModel::closeBackupScreen,
          onCreateBackupSubmit = viewModel::createEncryptedBackup,
          onPickRestoreFileClick = onLaunchBackupPicker,
          onSubmitRestorePassword = viewModel::inspectSelectedBackup,
          onDismissRestorePassword = viewModel::dismissRestorePasswordPrompt,
          onApplyRestore = viewModel::applyBackupRestore,
          onDismissPreview = viewModel::dismissBackupPreview,
          onCancelOperation = viewModel::cancelBackupOperation,
          onShareCreatedBackup = viewModel::shareCreatedBackup,
          onDismissError = viewModel::dismissBackupError,
        )
      }

      AppScreen.Trash -> {
        TrashScreen(
          trashedDocuments = state.trashedDocuments,
          trashPageFileProvider = viewModel::trashPageFile,
          onBackClick = viewModel::closeTrashScreen,
          onRestoreClick = { item -> viewModel.restoreTrashedDocument(item.document.id) },
          onPermanentDeleteRequest = { item ->
            onOpenDialog(ActiveDialog.ConfirmPermanentDeleteTrash(item))
          },
        )
      }

      is AppScreen.Redaction -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          RedactionScreen(
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            onBack = { viewModel.closeRedaction(screen.pageIndex) },
            onSaveCopy = { boxes -> viewModel.saveRedactedCopy(screen.pageIndex, boxes) },
            onExportPdf = { boxes -> viewModel.exportRedactedPdf(screen.pageIndex, boxes) },
          )
        }
      }

      is AppScreen.CaseBundle -> {
        val unlockedDocs =
          remember(state.activeDocuments, state.sessionUnlockedDocIds) {
            state.activeDocuments.filter { !state.isEffectivelyLocked(it) && it.pages.isNotEmpty() }
          }
        CaseBundleScreen(
          unlockedDocuments = unlockedDocs,
          preselectedIds = screen.preselectedDocIds,
          onBack = viewModel::closeCaseBundle,
          onExportBundle = viewModel::buildCaseBundle,
        )
      }

      is AppScreen.ReceiptOfOriginal -> {
        val sourceDoc =
          remember(screen.docId, state.activeDraft, state.documents) {
            screen.docId?.let { id ->
              state.activeDraft?.document?.takeIf { it.id == id }
                ?: state.documents.firstOrNull { it.id == id }
            }
          }
        ReceiptOfOriginalScreen(
          sourceDoc = sourceDoc,
          savedReceipts = state.savedReceipts,
          onBack = { viewModel.closeReceiptOfOriginal(screen.docId) },
          onSaveNewDoc = { placement, name, title, date, desc, pageCount, sigBitmap ->
            viewModel.saveReceiptAsNewDocument(
              sourceDocId = screen.docId,
              placement = placement,
              receiverName = name,
              receiverTitle = title,
              dateText = date,
              docDescription = desc,
              pageCountText = pageCount,
              signatureBitmap = sigBitmap,
            )
          },
          onExportPdf = { placement, name, title, date, desc, pageCount, sigBitmap ->
            viewModel.exportReceiptPdf(
              sourceDocId = screen.docId,
              placement = placement,
              receiverName = name,
              receiverTitle = title,
              dateText = date,
              docDescription = desc,
              pageCountText = pageCount,
              signatureBitmap = sigBitmap,
            )
          },
          onExportImage = viewModel::exportReceiptImage,
          onDeleteReceipt = viewModel::deleteSavedReceipt,
        )
      }

      is AppScreen.StampLibrary -> {
        val hasTarget = screen.pageIndex != null && state.activeDraft?.document?.pages?.isNotEmpty() == true
        StampLibraryScreen(
          stamps = state.savedTextStamps,
          hasTargetPage = hasTarget,
          onBack = { viewModel.closeStampLibrary(screen.pageIndex) },
          onCreateStamp = viewModel::createTextStamp,
          onDeleteStamp = viewModel::deleteTextStamp,
          onUseStamp = { stamp ->
            if (hasTarget) {
              viewModel.openTextStampPlacement(screen.pageIndex ?: 0, stamp)
            }
          },
        )
      }

      is AppScreen.TextStampPlacement -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          TextStampPlacementScreen(
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            stamp = screen.stamp,
            onCancel = { viewModel.cancelTextStampPlacement(screen.pageIndex) },
            onApply = { cx, cy, widthFrac, rotation ->
              viewModel.applyTextStampToPage(
                pageIndex = screen.pageIndex,
                stamp = screen.stamp,
                centerXFraction = cx,
                centerYFraction = cy,
                widthFraction = widthFrac,
                rotationDegrees = rotation,
              )
            },
          )
        }
      }

      AppScreen.VersionCompare -> {
        val unlockedDocs =
          remember(state.activeDocuments, state.sessionUnlockedDocIds) {
            state.activeDocuments.filter { !state.isEffectivelyLocked(it) && it.pages.isNotEmpty() }
          }
        VersionCompareScreen(
          unlockedDocuments = unlockedDocs,
          pageFileProvider = viewModel::pageFile,
          onBack = viewModel::closeVersionCompare,
          onSaveImage = viewModel::saveComparisonAsImage,
          onSavePdf = viewModel::saveComparisonAsPdf,
        )
      }

      AppScreen.CorrespondenceTracker -> {
        CorrespondenceScreen(
          entries = state.correspondenceEntries,
          onBack = viewModel::closeCorrespondenceTracker,
          onSaveEntry = viewModel::saveCorrespondenceEntry,
          onDeleteEntry = viewModel::deleteCorrespondenceEntry,
          onExportPdf = viewModel::exportCorrespondencePdf,
          onExportXlsx = viewModel::exportCorrespondenceXlsx,
        )
      }

      AppScreen.InspectionTemplates -> {
        InspectionTemplatesScreen(
          templates = state.inspectionTemplates,
          records = state.filledInspectionRecords,
          onBack = viewModel::closeInspectionTemplates,
          onSelectTemplate = { tmpl -> viewModel.openTemplateFiller(tmpl, null) },
          onCreateCustomTemplate = viewModel::createCustomInspectionTemplate,
          onDeleteCustomTemplate = viewModel::deleteCustomInspectionTemplate,
          onOpenRecord = viewModel::openSavedInspectionRecord,
          onExportRecordPdf = viewModel::exportExistingRecordPdf,
          onDeleteRecord = viewModel::deleteInspectionRecord,
        )
      }

      is AppScreen.TemplateFiller -> {
        TemplateFillerScreen(
          template = screen.template,
          existingRecord = screen.existingRecord,
          onBack = viewModel::closeTemplateFiller,
          onSaveRecord = { values, checked, unchecked, sigBmp ->
            viewModel.saveFilledInspectionRecord(
              existingRecordId = screen.existingRecord?.id,
              template = screen.template,
              fieldValues = values,
              checkedItems = checked,
              uncheckedItems = unchecked,
              signatureBitmap = sigBmp,
              existingSignatureFileName = screen.existingRecord?.signatureFileName,
            )
          },
          onExportPdf = { values, checked, unchecked, sigBmp, printAfter ->
            viewModel.exportInspectionRecordPdf(
              existingRecordId = screen.existingRecord?.id,
              template = screen.template,
              fieldValues = values,
              checkedItems = checked,
              uncheckedItems = unchecked,
              signatureBitmap = sigBmp,
              existingSignatureFileName = screen.existingRecord?.signatureFileName,
              printAfter = printAfter,
            )
          },
        )
      }

      AppScreen.Tags -> {
        TagsScreen(
          tags = state.allTags,
          onBackClick = viewModel::closeTagsScreen,
          onTagFilterClick = viewModel::openTagFilterFromManager,
          onRenameTag = viewModel::renameTagEverywhere,
          onDeleteTag = viewModel::deleteTagEverywhere,
        )
      }

      AppScreen.FolderTemplates -> {
        FolderTemplatesScreen(
          templates = state.folderTemplates,
          currentFolders = state.folders,
          onBackClick = viewModel::closeFolderTemplatesScreen,
          onSaveCurrentStructure = { name -> viewModel.saveCurrentFoldersAsTemplate(name, null) },
          onCreateManualTemplate = viewModel::createManualFolderTemplate,
          onApplyTemplate = { tmpl, rootName, parent ->
            viewModel.applyFolderTemplate(tmpl, rootName, parent)
          },
          onDeleteTemplate = viewModel::deleteFolderTemplate,
        )
      }

      AppScreen.Archive -> {
        ArchiveScreen(
          archivedFolders = state.archivedFolders,
          allDocuments = state.documents,
          pageFileProvider = viewModel::pageFile,
          onBackClick = viewModel::closeArchiveScreen,
          onRestoreFolder = viewModel::restoreFolderFromArchive,
          onRestoreDocument = viewModel::restoreDocumentFromArchive,
        )
      }

      AppScreen.Duplicates -> {
        DuplicatesScreen(
          summary = state.duplicateSummary,
          isScanning = state.isScanningDuplicates,
          sessionUnlockedDocIds = state.sessionUnlockedDocIds,
          pageFileProvider = viewModel::pageFile,
          onBackClick = viewModel::closeDuplicatesScreen,
          onRescanClick = viewModel::scanDuplicates,
          onDeleteCopy = viewModel::deleteDuplicateCopy,
          onKeepOnlyOne = viewModel::keepOnlyOneDuplicate,
          onOpenDocument = viewModel::openDocumentById,
        )
      }

      AppScreen.MergeSplit -> {
        val unlockedDocs =
          remember(state.activeDocuments, state.sessionUnlockedDocIds) {
            state.activeDocuments.filterNot { state.isEffectivelyLocked(it) }
          }
        MergeSplitScreen(
          unlockedDocuments = unlockedDocs,
          pageFileProvider = viewModel::pageFile,
          progress = state.mergeSplitProgress,
          result = state.mergeSplitResult,
          onBack = viewModel::closeMergeSplitScreen,
          onRunMerge = viewModel::runMergePdf,
          onRunSplit = viewModel::runSplitPdf,
          onCancelWork = viewModel::cancelMergeSplit,
          onShareResult = viewModel::shareMergeSplitResult,
          onDismissResult = viewModel::dismissMergeSplitResult,
        )
      }

      is AppScreen.PageNote -> {
        val draft = state.activeDraft
        val targetPage = draft?.document?.pages?.getOrNull(screen.pageIndex)
        if (draft != null && targetPage != null) {
          PageNoteScreen(
            pageFile = viewModel.pageFile(draft.document.id, targetPage.fileName),
            pageRotationDegrees = targetPage.rotationDegrees,
            effectiveFilter = targetPage.effectiveFilter(draft.document.filter),
            initialNote = targetPage.noteAnnotation,
            snackbarHostState = snackbarHostState,
            onCancel = { viewModel.closePageNote(screen.pageIndex) },
            onSaveNote = { note -> viewModel.savePageNote(screen.pageIndex, note) },
            onRemoveNote = { viewModel.removePageNote(screen.pageIndex) },
          )
        }
      }

      AppScreen.Help -> {
        HelpScreen(
          snackbarHostState = snackbarHostState,
          inspectionMode = state.inspectionMode,
          onBackClick = viewModel::closeHelpScreen,
          onTryTopicClick = { topic ->
            viewModel.tryHelpTopic(
              topic = topic,
              onStartScan = { startScanner(ScanLaunchMode.NEW_DOCUMENT) },
            )
          },
        )
      }
    }
  }
}

@Composable
private fun AnsScanOverlayDialogs(
  context: Context,
  state: ScannerAppState,
  viewModel: ScannerViewModel,
  onRequestNotificationPermission: () -> Unit,
) {
  // Share & Export Bottom Sheet
  state.shareSheetDocument?.let { shareDoc ->
    ShareExportSheet(
      document = shareDoc,
      pageFileProvider = viewModel::pageFile,
      onDismiss = viewModel::dismissShareSheet,
      onShareAsPdf = {
        if (shareDoc.pageCount >= 2) onRequestNotificationPermission()
        viewModel.shareDocumentAsPdf(shareDoc)
      },
      onShareAsSingleJpg = { viewModel.shareSinglePageAsJpeg(shareDoc, 0) },
      onShareAsImages = { viewModel.shareDocumentAsImages(shareDoc) },
      onSaveAsClick = { viewModel.openSaveAsDialog(shareDoc, 0) },
      onOpenOverlaySheet = { viewModel.openOverlaySheet(shareDoc) },
      onPrintClick = { viewModel.printDocument(shareDoc) },
      onExportSeparatePdfs = { viewModel.exportDocumentSeparatePdfsAndShare(shareDoc) },
      onSaveToDownloads = {
        if (shareDoc.pageCount >= 2) onRequestNotificationPermission()
        viewModel.saveDocumentPdfToDownloads(shareDoc)
      },
      onExportLongImage = { viewModel.exportDocumentLongImage(shareDoc) },
      onExportToWord = {
        onRequestNotificationPermission()
        viewModel.exportDocumentToOffice(shareDoc, OfficeExportFormat.WORD)
      },
      onExportToWordImages = {
        onRequestNotificationPermission()
        viewModel.exportDocumentToOffice(shareDoc, OfficeExportFormat.WORD_IMAGES)
      },
      onExportToExcel = {
        onRequestNotificationPermission()
        viewModel.exportDocumentToOffice(shareDoc, OfficeExportFormat.EXCEL)
      },
      onCompressToSize = { viewModel.openCompressToSizeDialog(shareDoc) },
      defaultExportFormat = state.defaultExportFormat,
    )
  }

  // System Picker («احفظ في…») choice dialog
  state.saveAsTargetDocument?.let { saveDoc ->
    SaveAsChooserDialog(
      document = saveDoc,
      onDismiss = viewModel::dismissSaveAsDialog,
      onSelectMode = { mode ->
        viewModel.executeSaveAs(saveDoc, state.saveAsTargetPageIndex, mode)
      },
    )
  }

  // Export Overlay Sheet («ترقيم وختم الصفحات»)
  state.overlaySheetDocument?.let { overlayDoc ->
    ExportOverlaySheet(
      document = overlayDoc,
      initialSettings = state.overlaySettings,
      pageFileProvider = viewModel::pageFile,
      onDismiss = viewModel::dismissOverlaySheet,
      onApply = { newSettings ->
        viewModel.applyOverlaySettings(
          doc = overlayDoc,
          settings = newSettings,
          exportPdfAfter = false,
          printAfter = false,
        )
      },
      onExportPdfWithOverlays = { newSettings ->
        viewModel.applyOverlaySettings(
          doc = overlayDoc,
          settings = newSettings,
          exportPdfAfter = true,
          printAfter = false,
        )
      },
      onPrintWithOverlays = { newSettings ->
        viewModel.applyOverlaySettings(
          doc = overlayDoc,
          settings = newSettings,
          exportPdfAfter = false,
          printAfter = true,
        )
      },
    )
  }

  // Long image export progress dialog
  if (state.longImageProgress.isRunning) {
    LongImageProgressDialog(
      currentPage = state.longImageProgress.currentPage,
      totalPages = state.longImageProgress.totalPages,
      onCancel = viewModel::cancelLongImageExport,
    )
  }

  // Illumination flattening busy dialog
  if (state.isFlatteningPage) {
    AlertDialog(
      onDismissRequest = {},
      title = { Text(stringResource(R.string.flatten_progress_title)) },
      text = {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      },
      confirmButton = {},
      modifier = Modifier.testTag("flatten_progress_dialog"),
    )
  }

  // Auto-orientation progress dialog
  if (state.orientationFixProgress.isRunning) {
    AlertDialog(
      onDismissRequest = {},
      title = { Text(stringResource(R.string.auto_rotate_progress_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            stringResource(
              R.string.auto_rotate_progress_format,
              state.orientationFixProgress.step,
              state.orientationFixProgress.totalSteps,
            )
          )
          LinearProgressIndicator(
            progress = {
              state.orientationFixProgress.step.toFloat() /
                state.orientationFixProgress.totalSteps.coerceAtLeast(1).toFloat()
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(
          onClick = viewModel::cancelOrientationFix,
          modifier = Modifier.testTag("auto_rotate_cancel_button"),
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
      modifier = Modifier.testTag("auto_rotate_progress_dialog"),
    )
  }

  // PDF import page count preview dialog (before importing)
  state.pdfImportPreview?.let { preview ->
    AlertDialog(
      onDismissRequest = viewModel::dismissPdfImportPreview,
      title = { Text(stringResource(R.string.pdf_import_preview_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(stringResource(R.string.pdf_import_preview_count, preview.totalPagesInPdf))
          if (preview.willImportCount < preview.totalPagesInPdf) {
            Text(
              text = stringResource(
                R.string.pdf_import_preview_capped,
                preview.willImportCount,
                MAX_DOCUMENT_PAGES,
              ),
              color = MaterialTheme.colorScheme.secondary,
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = viewModel::confirmPdfImport,
          modifier = Modifier.testTag("pdf_import_confirm_button"),
        ) {
          Text(stringResource(R.string.pdf_import_confirm_button, preview.willImportCount))
        }
      },
      dismissButton = {
        TextButton(
          onClick = viewModel::dismissPdfImportPreview,
          modifier = Modifier.testTag("pdf_import_preview_cancel_button"),
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
      modifier = Modifier.testTag("pdf_import_preview_dialog"),
    )
  }

  // PDF import progress dialog with cancel
  if (state.pdfImportProgress.isRunning) {
    AlertDialog(
      onDismissRequest = {},
      title = { Text(stringResource(R.string.pdf_import_progress_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            stringResource(
              R.string.pdf_import_progress_format,
              state.pdfImportProgress.currentPage,
              state.pdfImportProgress.totalPages,
            )
          )
          LinearProgressIndicator(
            progress = {
              state.pdfImportProgress.currentPage.toFloat() /
                state.pdfImportProgress.totalPages.coerceAtLeast(1).toFloat()
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(
          onClick = viewModel::cancelPdfImport,
          modifier = Modifier.testTag("pdf_import_cancel_button"),
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
      modifier = Modifier.testTag("pdf_import_progress_dialog"),
    )
  }

  // Long image export result sheet
  state.longImageResult?.let { longResult ->
    LongImageResultSheet(
      result = longResult,
      onDismiss = viewModel::dismissLongImageResult,
      onShare = { viewModel.shareLongImageResult(longResult) },
      onSaveToDownloads = { viewModel.saveLongImageToDownloads(longResult) },
    )
  }

  // Office export (.docx / .xlsx) progress dialog
  if (state.officeExportProgress.isRunning && !state.isBgProgressDismissedToBackground) {
    OfficeExportProgressDialog(
      format = state.officeExportProgress.format,
      statusText = state.officeExportProgress.statusText,
      currentPage = state.officeExportProgress.currentPage,
      totalPages = state.officeExportProgress.totalPages,
      onContinueInBackground = viewModel::dismissSlowProgressToBackground,
      onCancel = viewModel::cancelOfficeExport,
    )
  }

  // Office export result sheet
  state.officeExportResult?.let { officeResult ->
    OfficeExportResultSheet(
      result = officeResult,
      onDismiss = viewModel::dismissOfficeExportResult,
      onShare = { viewModel.shareOfficeExportResult(officeResult) },
      onSaveToDownloads = { viewModel.saveOfficeExportToDownloads(officeResult) },
      onSaveAs = { viewModel.saveOfficeExportWithSystemPicker(officeResult) },
    )
  }

  // Case bundle progress dialog
  if (state.caseBundleProgress.isRunning) {
    AlertDialog(
      onDismissRequest = {},
      title = { Text(stringResource(R.string.case_bundle_progress_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            stringResource(
              R.string.case_bundle_progress_format,
              state.caseBundleProgress.currentDoc,
              state.caseBundleProgress.totalDocs,
            )
          )
          LinearProgressIndicator(
            progress = {
              state.caseBundleProgress.currentDoc.toFloat() /
                state.caseBundleProgress.totalDocs.coerceAtLeast(1).toFloat()
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(
          onClick = viewModel::cancelCaseBundle,
          modifier = Modifier.testTag("case_bundle_cancel_button"),
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
      modifier = Modifier.testTag("case_bundle_progress_dialog"),
    )
  }

  // Case bundle result dialog
  state.caseBundleResult?.let { bundleResult ->
    AlertDialog(
      onDismissRequest = viewModel::dismissCaseBundleResult,
      title = { Text(stringResource(R.string.case_bundle_result_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = bundleResult.displayName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              stringResource(
                R.string.case_bundle_result_summary,
                bundleResult.itemCount,
                bundleResult.indexPageCount,
                bundleResult.totalPages,
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = { viewModel.shareCaseBundleResult(bundleResult) },
              modifier = Modifier.weight(1f).testTag("case_bundle_share_button"),
            ) {
              Text(stringResource(R.string.share), maxLines = 1)
            }
            TextButton(
              onClick = { viewModel.saveCaseBundleToDownloads(bundleResult) },
              modifier = Modifier.weight(1f).testTag("case_bundle_download_button"),
            ) {
              Text(stringResource(R.string.save_to_downloads), maxLines = 1)
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = viewModel::dismissCaseBundleResult,
          modifier = Modifier.testTag("case_bundle_result_close_button"),
        ) {
          Text(stringResource(R.string.close))
        }
      },
      modifier = Modifier.testTag("case_bundle_result_dialog"),
    )
  }

  // Folder / Selection ZIP export progress and result dialogs
  if (state.zipExportProgress.isRunning && !state.isBgProgressDismissedToBackground) {
    ZipProgressDialog(
      progress = state.zipExportProgress,
      onContinueInBackground = viewModel::dismissSlowProgressToBackground,
      onCancel = viewModel::cancelZipExport,
    )
  }

  state.zipExportResult?.let { zipResult ->
    ZipResultDialog(
      result = zipResult,
      onShare = { viewModel.shareZipResult(zipResult) },
      onDismiss = viewModel::dismissZipResult,
    )
  }

  // Compress PDF to target size dialogs
  state.compressTargetDocument?.let { targetDoc ->
    CompressTargetSizeDialog(
      document = targetDoc,
      defaultTargetBytes = state.defaultCompressBytes,
      onDismiss = viewModel::dismissCompressToSizeDialog,
      onStartCompress = { targetBytes ->
        onRequestNotificationPermission()
        viewModel.startCompressPdfToTarget(targetDoc, targetBytes)
      },
    )
  }

  // Low device storage warning («تحذير المساحة»)
  state.spaceWarningInfo?.let { warning ->
    SpaceWarningDialog(
      freeBytes = warning.freeBytes,
      onDismiss = viewModel::dismissSpaceWarning,
      onContinue = warning.onContinue,
    )
  }

  if (state.compressProgress.isRunning && !state.isBgProgressDismissedToBackground) {
    CompressProgressDialog(
      progress = state.compressProgress,
      onContinueInBackground = viewModel::dismissSlowProgressToBackground,
      onCancel = viewModel::cancelCompressPdf,
    )
  }

  state.compressResult?.let { compressResult ->
    CompressResultDialog(
      result = compressResult,
      onSaveToDownloads = { viewModel.saveCompressedPdfToDownloads(compressResult) },
      onShare = { viewModel.shareCompressedPdf(compressResult) },
      onDismiss = { viewModel.dismissCompressResult(deleteFile = false) },
      onDiscardSmallest = { viewModel.dismissCompressResult(deleteFile = true) },
    )
  }

  // Batch apply progress and result dialogs
  if (state.batchApplyProgress.isRunning && !state.isBgProgressDismissedToBackground) {
    BatchApplyProgressDialog(
      progress = state.batchApplyProgress,
      onContinueInBackground = viewModel::dismissSlowProgressToBackground,
      onCancel = viewModel::cancelBatchApply,
    )
  }

  state.batchApplyResult?.let { batchResult ->
    BatchApplyResultDialog(
      result = batchResult,
      onSaveAllToDownloads = { viewModel.saveAllBatchCompressedToDownloads(batchResult) },
      onShareAll = { viewModel.shareAllBatchCompressedPdfs(batchResult) },
      onDismiss = viewModel::dismissBatchApplyResult,
    )
  }

  // Document Password Lock dialogs
  when (val prompt = state.lockPrompt) {
    is LockPromptState.SetForDocument -> {
      SetDocumentLockDialog(
        title = stringResource(R.string.lock_dialog_title),
        isBusy = state.lockBusy,
        onDismiss = viewModel::dismissLockPrompt,
        onConfirm = { password -> viewModel.applyPasswordLockToDocument(prompt.doc, password) },
      )
    }

    is LockPromptState.SetForBatch -> {
      SetDocumentLockDialog(
        title = stringResource(R.string.lock_batch_dialog_title),
        isBusy = state.lockBusy,
        onDismiss = viewModel::dismissLockPrompt,
        onConfirm = viewModel::applyPasswordLockToBatch,
      )
    }

    is LockPromptState.UnlockToOpen -> {
      val attempts = state.lockAttempts[prompt.doc.id] ?: LockAttemptState()
      val canUseBiometric = state.biometricEnrolled && state.biometricEnabled
      PasswordVerifyDialog(
        title = stringResource(R.string.unlock_dialog_title),
        subtitle = prompt.doc.name,
        confirmLabel = stringResource(R.string.unlock_dialog_button),
        isRemoveMode = false,
        isBusy = state.lockBusy,
        errorText = state.lockErrorText,
        failedAttempts = attempts.failedAttempts,
        lockoutUntilEpochMs = attempts.lockoutUntilEpochMs,
        onClearError = viewModel::clearLockError,
        onSubmit = { password ->
          viewModel.verifyAndUnlockDocument(prompt.doc, prompt.initialPageIndex, password)
        },
        onForgotPasswordClick = { viewModel.openForgotPasswordDialog(prompt.doc) },
        onDismiss = viewModel::dismissLockPrompt,
        showBiometricButton = canUseBiometric,
        onBiometricClick =
          if (canUseBiometric) {
            {
              BiometricUnlockHelper.authenticate(
                context = context,
                title = context.getString(R.string.biometric_prompt_title),
                subtitle = context.getString(R.string.biometric_prompt_subtitle, prompt.doc.name),
                negativeButtonText = context.getString(R.string.biometric_prompt_negative),
                onSuccess = {
                  viewModel.unlockDocumentWithBiometric(prompt.doc, prompt.initialPageIndex)
                },
                onFailure = { msg ->
                  Toast.makeText(
                    context,
                    msg?.takeIf { it.isNotBlank() }
                      ?: context.getString(R.string.biometric_failed_generic),
                    Toast.LENGTH_SHORT,
                  ).show()
                },
              )
            }
          } else null,
      )
    }

    is LockPromptState.RemoveLock -> {
      val attempts = state.lockAttempts[prompt.doc.id] ?: LockAttemptState()
      PasswordVerifyDialog(
        title = stringResource(R.string.remove_lock_dialog_title),
        subtitle = stringResource(R.string.remove_lock_dialog_hint),
        confirmLabel = stringResource(R.string.remove_lock_confirm_button),
        isRemoveMode = true,
        isBusy = state.lockBusy,
        errorText = state.lockErrorText,
        failedAttempts = attempts.failedAttempts,
        lockoutUntilEpochMs = attempts.lockoutUntilEpochMs,
        onClearError = viewModel::clearLockError,
        onSubmit = { password -> viewModel.verifyAndRemoveLock(prompt.doc, password) },
        onForgotPasswordClick = { viewModel.openForgotPasswordDialog(prompt.doc) },
        onDismiss = viewModel::dismissLockPrompt,
      )
    }

    is LockPromptState.ForgotPassword -> {
      ForgotPasswordDialog(
        documentName = prompt.doc.name,
        onDeleteDocument = { viewModel.confirmForgotPasswordDelete(prompt.doc) },
        onDismiss = viewModel::dismissLockPrompt,
      )
    }

    null -> Unit
  }
}

@Composable
private fun AnsScanActiveDialogHost(
  activeDialog: ActiveDialog?,
  dialogError: String?,
  state: ScannerAppState,
  viewModel: ScannerViewModel,
  onDismiss: () -> Unit,
  onDialogError: (String?) -> Unit,
  onStartScanner: (ScanLaunchMode) -> Unit,
  onRequestNotificationPermission: () -> Unit,
) {
  // Dialogs
  when (val dialog = activeDialog) {
    ActiveDialog.CreateFolder -> {
      TextInputDialog(
        title = stringResource(R.string.create_folder_title),
        label = stringResource(R.string.folder_name_hint),
        initialValue = "",
        confirmLabel = stringResource(R.string.create),
        errorText = dialogError,
        onDismiss = {
          onDialogError(null)
          onDismiss()
        },
        onConfirm = { name ->
          val err = viewModel.createFolder(name)
          if (err == null) {
            onDialogError(null)
            onDismiss()
          } else {
            onDialogError(err)
          }
        },
      )
    }

    is ActiveDialog.RenameFolder -> {
      TextInputDialog(
        title = stringResource(R.string.rename_folder_title),
        label = stringResource(R.string.folder_name_hint),
        initialValue = dialog.oldName,
        confirmLabel = stringResource(R.string.save),
        errorText = dialogError,
        onDismiss = {
          onDialogError(null)
          onDismiss()
        },
        onConfirm = { newName ->
          val err = viewModel.renameFolder(dialog.oldName, newName)
          if (err == null) {
            onDialogError(null)
            onDismiss()
          } else {
            onDialogError(err)
          }
        },
      )
    }

    is ActiveDialog.ConfirmDeleteFolder -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_delete_folder_title),
        message = stringResource(R.string.confirm_delete_folder_message, dialog.folderName),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { onDismiss() },
        onConfirm = {
          viewModel.deleteFolder(dialog.folderName)
          onDismiss()
        },
      )
    }

    is ActiveDialog.RenameDocument -> {
      TextInputDialog(
        title = stringResource(R.string.rename_document_title),
        label = stringResource(R.string.document_name_hint),
        initialValue = dialog.doc.name,
        confirmLabel = stringResource(R.string.save),
        errorText = dialogError,
        onDismiss = {
          onDialogError(null)
          onDismiss()
        },
        onConfirm = { newName ->
          viewModel.renameDocument(dialog.doc.id, newName)
          onDismiss()
        },
      )
    }

    is ActiveDialog.EditDraftName -> {
      TextInputDialog(
        title = stringResource(R.string.rename_document_title),
        label = stringResource(R.string.document_name_hint),
        initialValue = dialog.currentName,
        confirmLabel = stringResource(R.string.save),
        onDismiss = { onDismiss() },
        onConfirm = { newName ->
          viewModel.updateDraftName(newName)
          onDismiss()
        },
      )
    }

    is ActiveDialog.MoveDocument -> {
      ChooseFolderDialog(
        folders = state.folders,
        currentFolder = dialog.doc.folder,
        onDismiss = { onDismiss() },
        onSelectFolder = { target ->
          viewModel.moveDocumentToFolder(dialog.doc.id, target)
          onDismiss()
        },
      )
    }

    ActiveDialog.BatchMoveSelected -> {
      ChooseFolderDialog(
        folders = state.folders,
        currentFolder = null,
        onDismiss = { onDismiss() },
        onSelectFolder = { target ->
          viewModel.batchMoveSelectedToFolder(target)
          onDismiss()
        },
      )
    }

    ActiveDialog.ConfirmBatchDelete -> {
      ConfirmActionDialog(
        title = stringResource(R.string.batch_delete_title),
        message = stringResource(R.string.batch_delete_message, state.selectedDocIds.size),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.batchDeleteSelected()
        },
      )
    }

    is ActiveDialog.ConfirmDeleteDocument -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_delete_document_title),
        message = stringResource(R.string.confirm_delete_document_message, dialog.doc.name),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.deleteDocument(dialog.doc.id)
        },
      )
    }

    is ActiveDialog.ConfirmDeletePage -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_delete_page_title),
        message = stringResource(R.string.confirm_delete_page_message, dialog.pageIndex + 1),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.deletePage(dialog.pageIndex)
        },
      )
    }

    is ActiveDialog.ConfirmRestoreOriginal -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_restore_original_title),
        message = stringResource(R.string.confirm_restore_original_message),
        confirmLabel = stringResource(R.string.crop_restore_original),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.restoreOriginalPage(dialog.pageIndex)
        },
      )
    }

    ActiveDialog.ConfirmDiscardDraft -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_discard_scan_title),
        message = stringResource(R.string.confirm_discard_scan_message),
        confirmLabel = stringResource(R.string.discard),
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.discardActiveDraft()
        },
      )
    }

    ActiveDialog.ConfirmClearExports -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_clear_exports_title),
        message = stringResource(R.string.confirm_clear_exports_message),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.clearExports()
        },
      )
    }

    ActiveDialog.ConfirmDeleteApiKey -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_delete_key_title),
        message = stringResource(R.string.confirm_delete_key_message),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.deleteGeminiApiKey()
        },
      )
    }

    is ActiveDialog.ConfirmUndoSignature -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_undo_signature_title),
        message = stringResource(R.string.confirm_undo_signature_message),
        confirmLabel = stringResource(R.string.signature_undo_action),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.undoSignatureOnPage(dialog.pageIndex)
        },
      )
    }

    is ActiveDialog.ConfirmDeleteSignature -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_delete_signature_title),
        message = stringResource(R.string.confirm_delete_signature_message),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.deleteSavedSignature(dialog.signature.id)
        },
      )
    }

    is ActiveDialog.ConfirmUndoDateStamp -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_undo_stamp_title),
        message = stringResource(R.string.confirm_undo_stamp_message),
        confirmLabel = stringResource(R.string.stamp_undo_action),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.undoDateStampOnPage(dialog.pageIndex)
        },
      )
    }

    ActiveDialog.ConfirmUndoOverlays -> {
      ConfirmActionDialog(
        title = stringResource(R.string.overlay_confirm_undo_title),
        message = stringResource(R.string.overlay_confirm_undo_message),
        confirmLabel = stringResource(R.string.overlay_undo_action),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.undoOverlaysOnActiveDraft()
        },
      )
    }

    is ActiveDialog.ConfirmUndoRestore -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_undo_restore_title),
        message = stringResource(R.string.confirm_undo_restore_message),
        confirmLabel = stringResource(R.string.restore_undo_full_action),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.undoRestoreOnPage(dialog.pageIndex)
        },
      )
    }

    is ActiveDialog.ConfirmUndoErase -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_undo_erase_title),
        message = stringResource(R.string.confirm_undo_erase_message),
        confirmLabel = stringResource(R.string.erase_undo_action),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.undoSmartEraseOnPage(dialog.pageIndex)
        },
      )
    }

    ActiveDialog.TranslateNeedsKey -> {
      ConfirmActionDialog(
        title = stringResource(R.string.translate_needs_key_dialog_title),
        message = stringResource(R.string.translate_needs_key_dialog_message),
        confirmLabel = stringResource(R.string.translate_go_to_settings),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.openKeySettingsFromTranslate()
        },
      )
    }

    ActiveDialog.ConfirmClearBarcodeHistory -> {
      ConfirmActionDialog(
        title = stringResource(R.string.qr_clear_history_title),
        message = stringResource(R.string.qr_clear_history_message),
        confirmLabel = stringResource(R.string.qr_clear_history),
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          viewModel.clearBarcodeHistory()
        },
      )
    }

    ActiveDialog.WhiteboardInstruction -> {
      ConfirmActionDialog(
        title = stringResource(R.string.whiteboard_dialog_title),
        message = stringResource(R.string.whiteboard_dialog_message),
        confirmLabel = stringResource(R.string.whiteboard_start_scan),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          onDismiss()
          onStartScanner(ScanLaunchMode.WHITEBOARD)
        },
      )
    }

    is ActiveDialog.ConfirmRereadReviewPage -> {
      ConfirmActionDialog(
        title = stringResource(R.string.review_reread_confirm_title),
        message = stringResource(R.string.review_reread_confirm_message),
        confirmLabel = stringResource(R.string.review_reread_button),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          val idx = dialog.pageIndex
          onDismiss()
          viewModel.runOcrForReviewPage(idx)
        },
      )
    }

    is ActiveDialog.ConfirmPermanentDeleteTrash -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_permanent_delete_title),
        message = stringResource(R.string.confirm_permanent_delete_message, dialog.item.document.name),
        confirmLabel = stringResource(R.string.trash_permanent_delete_button),
        isDestructive = true,
        onDismiss = { onDismiss() },
        onConfirm = {
          val id = dialog.item.document.id
          onDismiss()
          viewModel.permanentlyDeleteTrashedDocument(id)
        },
      )
    }

    is ActiveDialog.CreateSubfolder -> {
      TextInputDialog(
        title = stringResource(R.string.folder_create_subfolder),
        label = stringResource(R.string.folder_name_hint),
        initialValue = "",
        confirmLabel = stringResource(R.string.create),
        errorText = dialogError,
        onDismiss = {
          onDialogError(null)
          onDismiss()
        },
        onConfirm = { name ->
          val err = viewModel.createFolder(name, parentFolder = dialog.parent)
          if (err == null) {
            onDialogError(null)
            onDismiss()
          } else {
            onDialogError(err)
          }
        },
      )
    }

    is ActiveDialog.ConfirmArchiveFolder -> {
      val display = FolderPathHelper.displayBreadcrumb(dialog.folderPath)
      ConfirmActionDialog(
        title = stringResource(R.string.archive_confirm_folder_title),
        message = stringResource(R.string.archive_confirm_folder_message, display),
        confirmLabel = stringResource(R.string.archive_action),
        isDestructive = false,
        onDismiss = { onDismiss() },
        onConfirm = {
          val path = dialog.folderPath
          onDismiss()
          viewModel.archiveFolder(path)
        },
      )
    }

    is ActiveDialog.EditDocumentTags -> {
      DocumentTagsDialog(
        documentName = dialog.doc.name,
        initialTags = dialog.doc.tags,
        allExistingTags = state.allTags.map { it.name },
        onDismiss = { onDismiss() },
        onSave = { tags ->
          val docId = dialog.doc.id
          onDismiss()
          viewModel.updateDocumentTags(docId, tags)
        },
      )
    }

    is ActiveDialog.SaveFolderSubtreeTemplate -> {
      val leaf = FolderPathHelper.leafNameOf(dialog.folderPath)
      TextInputDialog(
        title = stringResource(R.string.folder_tmpl_save_subtree, leaf),
        label = stringResource(R.string.folder_tmpl_name_label),
        initialValue = leaf,
        confirmLabel = stringResource(R.string.save),
        errorText = dialogError,
        onDismiss = {
          onDialogError(null)
          onDismiss()
        },
        onConfirm = { name ->
          val err = viewModel.saveCurrentFoldersAsTemplate(name, subtreeRoot = dialog.folderPath)
          if (err == null) {
            onDialogError(null)
            onDismiss()
          } else {
            onDialogError(err)
          }
        },
      )
    }

    is ActiveDialog.ApplyTemplateInFolder -> {
      AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text(stringResource(R.string.folder_tmpl_apply_inside_action)) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = FolderPathHelper.displayBreadcrumb(dialog.parentFolder),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.folderTemplates.forEach { tmpl: FolderTemplate ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable {
                      val parent = dialog.parentFolder
                      onDismiss()
                      viewModel.applyFolderTemplate(tmpl, null, parent)
                    }
                    .testTag("pick_tmpl_for_folder_${tmpl.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.FolderCopy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = tmpl.name,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = stringResource(R.string.folder_tmpl_count_format, tmpl.paths.size),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        },
        confirmButton = {
          TextButton(onClick = { onDismiss() }) {
            Text(stringResource(R.string.cancel))
          }
        },
        modifier = Modifier.testTag("pick_tmpl_for_folder_dialog"),
      )
    }

    is ActiveDialog.AskNameBeforeSave -> {
      TextInputDialog(
        title = stringResource(R.string.auto_name_ask_title),
        label = stringResource(R.string.document_name_hint),
        initialValue = dialog.defaultName,
        confirmLabel = stringResource(R.string.auto_name_save_button),
        errorText = dialogError,
        onDismiss = {
          onDialogError(null)
          onDismiss()
        },
        onConfirm = { chosen ->
          val clean = chosen.trim().ifEmpty { dialog.defaultName }
          val shareAfter = dialog.shareAfter
          val buildPdfFirst = dialog.buildPdfFirst
          onDialogError(null)
          onDismiss()
          if (shareAfter) {
            viewModel.saveActiveDraftAndOpenShareSheet(buildPdfFirst = buildPdfFirst, overrideName = clean)
          } else {
            viewModel.saveActiveDraftAndExit(overrideName = clean)
          }
        },
      )
    }

    is ActiveDialog.EntityNumberBeforeSave -> {
      EntityNumberNameDialog(
        previewFallback = dialog.fallbackPreview,
        onDismiss = { onDismiss() },
        onConfirm = { entity, number ->
          val resolved = viewModel.resolveEntityNumberName(entity, number)
          val shareAfter = dialog.shareAfter
          val buildPdfFirst = dialog.buildPdfFirst
          onDismiss()
          if (shareAfter) {
            viewModel.saveActiveDraftAndOpenShareSheet(buildPdfFirst = buildPdfFirst, overrideName = resolved)
          } else {
            viewModel.saveActiveDraftAndExit(overrideName = resolved)
          }
        },
      )
    }

    is ActiveDialog.ConfirmZipLockedFolder -> {
      ZipLockedSkipDialog(
        lockedCount = dialog.lockedCount,
        onConfirm = {
          val path = dialog.folderPath
          onDismiss()
          onRequestNotificationPermission()
          viewModel.exportFolderAsZip(path, skipLocked = true)
        },
        onDismiss = { onDismiss() },
      )
    }

    is ActiveDialog.ConfirmZipLockedSelection -> {
      ZipLockedSkipDialog(
        lockedCount = dialog.lockedCount,
        onConfirm = {
          onDismiss()
          onRequestNotificationPermission()
          viewModel.exportSelectedAsZip(skipLocked = true)
        },
        onDismiss = { onDismiss() },
      )
    }

    ActiveDialog.ChooseDefaultFolder -> {
      ChooseFolderDialog(
        folders = state.folders,
        currentFolder = state.defaultFolder,
        titleText = stringResource(R.string.default_folder_dialog_title),
        rootLabelText = stringResource(R.string.default_folder_root_label),
        onDismiss = { onDismiss() },
        onSelectFolder = { target ->
          viewModel.setDefaultFolder(target)
          onDismiss()
        },
      )
    }

    ActiveDialog.BatchApplyOptions -> {
      BatchApplyOptionsDialog(
        selectedCount = state.selectedDocIds.size,
        onDismiss = { onDismiss() },
        onStartOperation = { op ->
          onDismiss()
          onRequestNotificationPermission()
          viewModel.startBatchApply(op)
        },
      )
    }

    null -> Unit
  }
}

@Composable
private fun AnsBottomNavBar(
  currentTab: MainTab,
  onSelectTab: (MainTab) -> Unit,
  onCenterScanClick: () -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxWidth().testTag("main_bottom_nav"),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 8.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        Row(
          modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp),
          horizontalArrangement = Arrangement.SpaceAround,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          AnsBottomNavTabItem(
            tab = MainTab.HOME,
            selected = currentTab == MainTab.HOME,
            onClick = { onSelectTab(MainTab.HOME) },
            modifier = Modifier.weight(1f),
          )
          AnsBottomNavTabItem(
            tab = MainTab.FILES,
            selected = currentTab == MainTab.FILES,
            onClick = { onSelectTab(MainTab.FILES) },
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(68.dp))
          AnsBottomNavTabItem(
            tab = MainTab.TOOLS,
            selected = currentTab == MainTab.TOOLS,
            onClick = { onSelectTab(MainTab.TOOLS) },
            modifier = Modifier.weight(1f),
          )
          AnsBottomNavTabItem(
            tab = MainTab.ME,
            selected = currentTab == MainTab.ME,
            onClick = { onSelectTab(MainTab.ME) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Raised circular center camera button docked between «الملفات» and «الأدوات»
    Surface(
      onClick = onCenterScanClick,
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      shadowElevation = 10.dp,
      border = BorderStroke(3.dp, MaterialTheme.colorScheme.background),
      modifier =
        Modifier.align(Alignment.TopCenter)
          .offset(y = (-22).dp)
          .size(60.dp)
          .testTag("nav_center_scan_button"),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.CameraAlt,
          contentDescription = stringResource(R.string.nav_center_scan_cd),
          modifier = Modifier.size(28.dp),
        )
      }
    }
  }
}

@Composable
private fun AnsBottomNavTabItem(
  tab: MainTab,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val icon =
    when (tab) {
      MainTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
      MainTab.FILES -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
      MainTab.TOOLS -> if (selected) Icons.Rounded.Build else Icons.Outlined.Build
      MainTab.ME -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
    }
  val contentColor =
    if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant

  Surface(
    onClick = onClick,
    color = Color.Transparent,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier.height(54.dp).testTag("nav_tab_${tab.name.lowercase()}"),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier.background(
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            shape = RoundedCornerShape(10.dp),
          ).padding(horizontal = 12.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = stringResource(tab.labelRes),
          tint = contentColor,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = stringResource(tab.labelRes),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private fun barcodeFormatLabel(context: Context, format: Int): String =
  when (format) {
    Barcode.FORMAT_QR_CODE -> "QR Code"
    Barcode.FORMAT_EAN_13 -> "EAN-13"
    Barcode.FORMAT_EAN_8 -> "EAN-8"
    Barcode.FORMAT_UPC_A -> "UPC-A"
    Barcode.FORMAT_UPC_E -> "UPC-E"
    Barcode.FORMAT_CODE_128 -> "Code 128"
    Barcode.FORMAT_CODE_39 -> "Code 39"
    Barcode.FORMAT_CODE_93 -> "Code 93"
    Barcode.FORMAT_CODABAR -> "Codabar"
    Barcode.FORMAT_ITF -> "ITF"
    Barcode.FORMAT_PDF417 -> "PDF417"
    Barcode.FORMAT_AZTEC -> "Aztec"
    Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
    else -> context.getString(R.string.qr_format_unknown)
  }

@Composable
private fun BatchSelectionBar(
  onBatchApplyClick: () -> Unit,
  onShareClick: () -> Unit,
  onZipExportClick: () -> Unit,
  onCaseBundleClick: () -> Unit,
  onMoveClick: () -> Unit,
  onArchiveClick: () -> Unit,
  onLockClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 4.dp,
    shadowElevation = 8.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BatchActionItem(
          icon = Icons.Outlined.Tune,
          label = stringResource(R.string.batch_apply_action),
          tint = MaterialTheme.colorScheme.primary,
          onClick = onBatchApplyClick,
          tag = "batch_apply_all_button",
        )
        BatchActionItem(
          icon = Icons.Outlined.Share,
          label = stringResource(R.string.share),
          tint = MaterialTheme.colorScheme.primary,
          onClick = onShareClick,
          tag = "batch_share_button",
        )
        BatchActionItem(
          icon = Icons.Outlined.FolderZip,
          label = stringResource(R.string.export_zip_action),
          tint = MaterialTheme.colorScheme.primary,
          onClick = onZipExportClick,
          tag = "batch_zip_button",
        )
        BatchActionItem(
          icon = Icons.Outlined.LibraryBooks,
          label = stringResource(R.string.case_bundle_batch_action),
          tint = MaterialTheme.colorScheme.primary,
          onClick = onCaseBundleClick,
          tag = "batch_case_bundle_button",
        )
        BatchActionItem(
          icon = Icons.Outlined.DriveFileMove,
          label = stringResource(R.string.move_to_folder),
          tint = MaterialTheme.colorScheme.onSurface,
          onClick = onMoveClick,
          tag = "batch_move_button",
        )
        BatchActionItem(
          icon = Icons.Outlined.Archive,
          label = stringResource(R.string.archive_action),
          tint = MaterialTheme.colorScheme.onSurface,
          onClick = onArchiveClick,
          tag = "batch_archive_button",
        )
        BatchActionItem(
          icon = Icons.Outlined.Lock,
          label = stringResource(R.string.batch_lock_label),
          tint = MaterialTheme.colorScheme.onSurface,
          onClick = onLockClick,
          tag = "batch_lock_button",
        )
        BatchActionItem(
          icon = Icons.Outlined.DeleteOutline,
          label = stringResource(R.string.delete),
          tint = MaterialTheme.colorScheme.error,
          onClick = onDeleteClick,
          tag = "batch_delete_button",
        )
      }
    }
  }
}

@Composable
private fun BatchActionItem(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit,
  tag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = Color.Transparent,
    modifier = Modifier.testTag(tag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
      Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

private fun launchShareIntent(context: Context, payload: PendingShare): Boolean {
  return try {
    val authority = "${context.packageName}.fileprovider"
    when (payload) {
      is PendingShare.Pdf -> {
        val file = File(payload.filePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = buildSingleSendIntent(context, uri, "application/pdf", payload.displayName)
        tryStartShareChooser(context, intent, R.string.share_pdf_chooser)
      }
      is PendingShare.PdfList -> {
        val uris =
          ArrayList(
            payload.paths.mapNotNull { path ->
              val f = File(path)
              if (f.exists()) FileProvider.getUriForFile(context, authority, f) else null
            }
          )
        if (uris.isEmpty()) return false
        val intent =
          if (uris.size == 1) {
            buildSingleSendIntent(context, uris.first(), "application/pdf", payload.displayName)
          } else {
            buildMultipleSendIntent(context, uris, "application/pdf", payload.displayName)
          }
        tryStartShareChooser(context, intent, R.string.share_separate_pdfs_chooser)
      }
      is PendingShare.Jpegs -> {
        val uris =
          ArrayList(
            payload.paths.mapNotNull { path ->
              val f = File(path)
              if (f.exists()) FileProvider.getUriForFile(context, authority, f) else null
            }
          )
        if (uris.isEmpty()) return false
        val intent =
          if (uris.size == 1) {
            buildSingleSendIntent(context, uris.first(), "image/jpeg", payload.displayName)
          } else {
            buildMultipleSendIntent(context, uris, "image/jpeg", payload.displayName)
          }
        tryStartShareChooser(context, intent, R.string.share_jpg_chooser)
      }
      is PendingShare.SingleJpeg -> {
        val file = File(payload.filePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = buildSingleSendIntent(context, uri, "image/jpeg", payload.displayName)
        tryStartShareChooser(
          context,
          intent,
          payload.chooserTitleRes ?: R.string.share_single_jpg_chooser,
        )
      }
      is PendingShare.TextFile -> {
        val file = File(payload.filePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = buildSingleSendIntent(context, uri, "text/plain", payload.displayName)
        tryStartShareChooser(context, intent, R.string.ocr_share_txt_chooser)
      }
      is PendingShare.PlainText -> {
        val intent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, payload.text)
            putExtra(Intent.EXTRA_SUBJECT, payload.displayName)
          }
        tryStartShareChooser(context, intent, R.string.ocr_share_text_chooser)
      }
      is PendingShare.OfficeDocument -> {
        val file = File(payload.filePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = buildSingleSendIntent(context, uri, payload.mimeType, payload.displayName)
        val chooserRes =
          if (payload.mimeType == OfficeExportFormat.WORD.mimeType) R.string.share_word_chooser
          else R.string.share_excel_chooser
        tryStartShareChooser(context, intent, chooserRes)
      }
      is PendingShare.BackupArchive -> {
        val file = File(payload.filePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent =
          buildSingleSendIntent(context, uri, BackupArchiveManager.MIME_TYPE, payload.displayName)
        tryStartShareChooser(context, intent, R.string.backup_share_chooser)
      }
      is PendingShare.ZipArchive -> {
        val file = File(payload.filePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent =
          buildSingleSendIntent(context, uri, "application/zip", "${payload.displayName}.zip")
        tryStartShareChooser(context, intent, R.string.share_zip_chooser)
      }
    }
  } catch (_: Exception) {
    false
  }
}

private fun buildSingleSendIntent(
  context: Context,
  uri: Uri,
  mimeType: String,
  title: String,
): Intent {
  return Intent(Intent.ACTION_SEND).apply {
    type = mimeType
    putExtra(Intent.EXTRA_STREAM, uri)
    putExtra(Intent.EXTRA_TITLE, title)
    putExtra(Intent.EXTRA_SUBJECT, title)
    clipData = ClipData.newUri(context.contentResolver, title, uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
}

private fun buildMultipleSendIntent(
  context: Context,
  uris: ArrayList<Uri>,
  mimeType: String,
  title: String,
): Intent {
  val clip =
    ClipData.newUri(context.contentResolver, title, uris.first()).apply {
      uris.drop(1).forEach { u -> addItem(ClipData.Item(u)) }
    }
  return Intent(Intent.ACTION_SEND_MULTIPLE).apply {
    type = mimeType
    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    putExtra(Intent.EXTRA_TITLE, title)
    putExtra(Intent.EXTRA_SUBJECT, title)
    clipData = clip
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
}

private fun openAppSettings(context: Context) {
  val intent =
    Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.fromParts("package", context.packageName, null),
    ).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  try {
    context.startActivity(intent)
  } catch (_: Exception) {}
}

private fun tryStartShareChooser(
  context: Context,
  shareIntent: Intent,
  chooserTitleRes: Int,
): Boolean {
  val receivers = context.packageManager.queryIntentActivities(shareIntent, 0)
  if (receivers.isEmpty()) return false
  return try {
    val chooser = Intent.createChooser(shareIntent, context.getString(chooserTitleRes))
    chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(chooser)
    true
  } catch (_: ActivityNotFoundException) {
    false
  }
}
