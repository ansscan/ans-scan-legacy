package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.MAX_DOCUMENT_PAGES
import com.example.model.PendingShare
import com.example.model.SaveAction
import com.example.model.ScanLaunchMode
import com.example.model.ScannedDocument
import com.example.ui.AppScreen
import com.example.ui.ScannerViewModel
import com.example.ui.components.AboutDialog
import com.example.ui.components.ChooseFolderDialog
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.StorageInfoDialog
import com.example.ui.components.TextInputDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PageViewerScreen
import com.example.ui.screens.ReviewScreen
import com.example.ui.theme.AnsScanTheme
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import java.io.File

private sealed interface ActiveDialog {
  data object CreateFolder : ActiveDialog
  data class RenameFolder(val oldName: String) : ActiveDialog
  data class ConfirmDeleteFolder(val folderName: String) : ActiveDialog
  data class RenameDocument(val doc: ScannedDocument) : ActiveDialog
  data class EditDraftName(val currentName: String) : ActiveDialog
  data class SaveDraftWithName(val action: SaveAction, val initialName: String) : ActiveDialog
  data class MoveDocument(val doc: ScannedDocument) : ActiveDialog
  data class ConfirmDeleteDocument(val doc: ScannedDocument) : ActiveDialog
  data class ConfirmDeletePage(val pageIndex: Int) : ActiveDialog
  data object ConfirmDiscardDraft : ActiveDialog
  data object About : ActiveDialog
  data object StorageInfo : ActiveDialog
  data object ConfirmClearExports : ActiveDialog
}

class MainActivity : ComponentActivity() {
  private val viewModel: ScannerViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AnsScanTheme {
          AnsScanApp(viewModel = viewModel)
        }
      }
    }
  }
}

@Composable
private fun AnsScanApp(viewModel: ScannerViewModel) {
  val context = LocalContext.current
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  var activeDialog by remember { mutableStateOf<ActiveDialog?>(null) }
  var dialogError by remember { mutableStateOf<String?>(null) }
  var pendingScanMode by remember { mutableStateOf(ScanLaunchMode.NEW_DOCUMENT) }

  val shareLabel = stringResource(R.string.share)

  // Listen to Snackbar events (including «مشاركة» action after save/export)
  LaunchedEffect(viewModel) {
    viewModel.snackbarEvents.collect { event ->
      val result =
        snackbarHostState.showSnackbar(
          message = event.message,
          actionLabel = if (event.sharePayload != null) shareLabel else null,
          duration =
            if (event.sharePayload != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
      if (result == SnackbarResult.ActionPerformed && event.sharePayload != null) {
        val launched = launchShareIntent(context, event.sharePayload)
        if (!launched) {
          snackbarHostState.showSnackbar(context.getString(R.string.share_error_no_app))
        }
      }
    }
  }

  val scannerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
      when (result.resultCode) {
        Activity.RESULT_OK -> {
          val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
          val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
          when (pendingScanMode) {
            ScanLaunchMode.NEW_DOCUMENT -> viewModel.onNewScanCompleted(uris)
            ScanLaunchMode.APPEND_TO_DRAFT -> viewModel.onAppendScanCompleted(uris)
          }
        }
        Activity.RESULT_CANCELED -> viewModel.onScanCancelled()
        else -> viewModel.onScanError(null)
      }
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_DOCUMENT_PAGES)
    ) { uris ->
      if (uris.isNotEmpty()) {
        when (pendingScanMode) {
          ScanLaunchMode.NEW_DOCUMENT -> viewModel.onNewScanCompleted(uris)
          ScanLaunchMode.APPEND_TO_DRAFT -> viewModel.onAppendScanCompleted(uris)
        }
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
      }
    if (remaining == 0) {
      viewModel.notifyPageLimitReached()
    } else {
      pendingScanMode = mode
      photoPickerLauncher.launch(
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
      )
    }
  }

  val startScanner: (ScanLaunchMode) -> Unit = { mode ->
    val activity = context as? Activity
    if (activity != null) {
      val pageLimit =
        when (mode) {
          ScanLaunchMode.NEW_DOCUMENT -> MAX_DOCUMENT_PAGES
          ScanLaunchMode.APPEND_TO_DRAFT -> {
            val existing = state.activeDraft?.document?.pageCount ?: 0
            (MAX_DOCUMENT_PAGES - existing).coerceAtLeast(0)
          }
        }
      if (pageLimit == 0) {
        viewModel.notifyPageLimitReached()
      } else {
        pendingScanMode = mode
        val options =
          GmsDocumentScannerOptions.Builder()
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setPageLimit(pageLimit)
            .setGalleryImportAllowed(true)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .build()
        val scanner = GmsDocumentScanning.getClient(options)
        scanner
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
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    when (val screen = state.screen) {
      AppScreen.Home -> {
        HomeScreen(
          state = state,
          snackbarHostState = snackbarHostState,
          pageFileProvider = viewModel::pageFile,
          onSearchChange = viewModel::onSearchQueryChange,
          onSelectFolder = viewModel::selectFolder,
          onCreateFolderClick = {
            dialogError = null
            activeDialog = ActiveDialog.CreateFolder
          },
          onRenameFolderClick = { folder ->
            dialogError = null
            activeDialog = ActiveDialog.RenameFolder(folder)
          },
          onDeleteFolderClick = { folder ->
            activeDialog = ActiveDialog.ConfirmDeleteFolder(folder)
          },
          onScanClick = { startScanner(ScanLaunchMode.NEW_DOCUMENT) },
          onImportImagesClick = { startImageImport(ScanLaunchMode.NEW_DOCUMENT) },
          onDocumentClick = viewModel::openDocument,
          onRenameDocumentClick = { doc ->
            dialogError = null
            activeDialog = ActiveDialog.RenameDocument(doc)
          },
          onMoveDocumentClick = { doc ->
            activeDialog = ActiveDialog.MoveDocument(doc)
          },
          onExportPdfClick = viewModel::exportSavedDocumentPdf,
          onExportJpgClick = viewModel::exportSavedDocumentJpegs,
          onDeleteDocumentClick = { doc ->
            activeDialog = ActiveDialog.ConfirmDeleteDocument(doc)
          },
          onAboutClick = { activeDialog = ActiveDialog.About },
          onStorageInfoClick = {
            viewModel.refreshStorageStats()
            activeDialog = ActiveDialog.StorageInfo
          },
        )
      }

      AppScreen.Review -> {
        val draft = state.activeDraft
        if (draft != null) {
          ReviewScreen(
            draft = draft,
            snackbarHostState = snackbarHostState,
            pageFileProvider = viewModel::pageFile,
            onBackClick = {
              if (draft.isNewDocument && draft.hasUnsavedChanges && draft.document.pages.isNotEmpty()) {
                activeDialog = ActiveDialog.ConfirmDiscardDraft
              } else {
                viewModel.discardActiveDraft()
              }
            },
            onEditNameClick = {
              dialogError = null
              activeDialog = ActiveDialog.EditDraftName(draft.document.name)
            },
            onAddPagesClick = { startScanner(ScanLaunchMode.APPEND_TO_DRAFT) },
            onImportImagesClick = { startImageImport(ScanLaunchMode.APPEND_TO_DRAFT) },
            onApplyDocumentFilter = viewModel::applyFilterToDocument,
            onPageClick = viewModel::openPageViewer,
            onSaveActionClick = { action ->
              dialogError = null
              activeDialog = ActiveDialog.SaveDraftWithName(action, draft.document.name)
            },
          )
        }
      }

      is AppScreen.PageViewer -> {
        val draft = state.activeDraft
        if (draft != null) {
          PageViewerScreen(
            draft = draft,
            pageIndex = screen.pageIndex,
            pageFileProvider = viewModel::pageFile,
            onBackClick = viewModel::closePageViewer,
            onRotateLeft = { viewModel.rotatePage(screen.pageIndex, -90) },
            onRotateRight = { viewModel.rotatePage(screen.pageIndex, 90) },
            onMoveRightInRtl = { viewModel.movePage(screen.pageIndex, -1) },
            onMoveLeftInRtl = { viewModel.movePage(screen.pageIndex, +1) },
            onApplyPageFilter = { filter -> viewModel.applyFilterToPage(screen.pageIndex, filter) },
            onDeletePageRequest = {
              activeDialog = ActiveDialog.ConfirmDeletePage(screen.pageIndex)
            },
          )
        }
      }
    }

    // Subtle blocking overlay during PDF/JPG export or disk copy
    AnimatedVisibility(
      visible = state.isBusy,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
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

  // Modal dialogs
  when (val dialog = activeDialog) {
    ActiveDialog.CreateFolder -> {
      TextInputDialog(
        title = stringResource(R.string.create_folder_title),
        label = stringResource(R.string.folder_name_hint),
        initialValue = "",
        confirmLabel = stringResource(R.string.create),
        errorText = dialogError,
        onDismiss = {
          dialogError = null
          activeDialog = null
        },
        onConfirm = { name ->
          val err = viewModel.createFolder(name)
          if (err == null) {
            dialogError = null
            activeDialog = null
          } else {
            dialogError = err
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
          dialogError = null
          activeDialog = null
        },
        onConfirm = { newName ->
          val err = viewModel.renameFolder(dialog.oldName, newName)
          if (err == null) {
            dialogError = null
            activeDialog = null
          } else {
            dialogError = err
          }
        },
      )
    }

    is ActiveDialog.ConfirmDeleteFolder -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_delete_folder_title),
        message = stringResource(R.string.confirm_delete_folder_message, dialog.folderName),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { activeDialog = null },
        onConfirm = {
          viewModel.deleteFolder(dialog.folderName)
          activeDialog = null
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
          dialogError = null
          activeDialog = null
        },
        onConfirm = { newName ->
          viewModel.renameDocument(dialog.doc.id, newName)
          activeDialog = null
        },
      )
    }

    is ActiveDialog.EditDraftName -> {
      TextInputDialog(
        title = stringResource(R.string.rename_document_title),
        label = stringResource(R.string.document_name_hint),
        initialValue = dialog.currentName,
        confirmLabel = stringResource(R.string.save),
        onDismiss = { activeDialog = null },
        onConfirm = { newName ->
          viewModel.updateDraftName(newName)
          activeDialog = null
        },
      )
    }

    is ActiveDialog.SaveDraftWithName -> {
      val titleRes =
        when (dialog.action) {
          SaveAction.EXPORT_PDF -> R.string.save_pdf_dialog_title
          SaveAction.EXPORT_JPG -> R.string.save_jpg_dialog_title
          SaveAction.LIBRARY_ONLY -> R.string.save_document_dialog_title
        }
      val confirmRes =
        when (dialog.action) {
          SaveAction.EXPORT_PDF -> R.string.save_pdf
          SaveAction.EXPORT_JPG -> R.string.save_jpg
          SaveAction.LIBRARY_ONLY -> R.string.save
        }
      TextInputDialog(
        title = stringResource(titleRes),
        label = stringResource(R.string.document_name_hint),
        initialValue = dialog.initialName,
        confirmLabel = stringResource(confirmRes),
        onDismiss = { activeDialog = null },
        onConfirm = { name ->
          activeDialog = null
          viewModel.commitDraftAndSave(name, dialog.action)
        },
      )
    }

    is ActiveDialog.MoveDocument -> {
      ChooseFolderDialog(
        folders = state.folders,
        currentFolder = dialog.doc.folder,
        onDismiss = { activeDialog = null },
        onSelectFolder = { target ->
          viewModel.moveDocumentToFolder(dialog.doc.id, target)
          activeDialog = null
        },
      )
    }

    is ActiveDialog.ConfirmDeleteDocument -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_delete_document_title),
        message = stringResource(R.string.confirm_delete_document_message, dialog.doc.name),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { activeDialog = null },
        onConfirm = {
          viewModel.deleteDocument(dialog.doc.id)
          activeDialog = null
        },
      )
    }

    is ActiveDialog.ConfirmDeletePage -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_delete_page_title),
        message = stringResource(R.string.confirm_delete_page_message, dialog.pageIndex + 1),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { activeDialog = null },
        onConfirm = {
          viewModel.deletePage(dialog.pageIndex)
          activeDialog = null
        },
      )
    }

    ActiveDialog.ConfirmDiscardDraft -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_discard_scan_title),
        message = stringResource(R.string.confirm_discard_scan_message),
        confirmLabel = stringResource(R.string.discard),
        onDismiss = { activeDialog = null },
        onConfirm = {
          activeDialog = null
          viewModel.discardActiveDraft()
        },
      )
    }

    ActiveDialog.About -> {
      AboutDialog(
        versionName = BuildConfig.VERSION_NAME,
        onDismiss = { activeDialog = null },
      )
    }

    ActiveDialog.StorageInfo -> {
      StorageInfoDialog(
        stats = state.storageStats,
        onDismiss = { activeDialog = null },
        onClearExportsRequest = { activeDialog = ActiveDialog.ConfirmClearExports },
      )
    }

    ActiveDialog.ConfirmClearExports -> {
      ConfirmActionDialog(
        title = stringResource(R.string.confirm_clear_exports_title),
        message = stringResource(R.string.confirm_clear_exports_message),
        confirmLabel = stringResource(R.string.delete),
        onDismiss = { activeDialog = null },
        onConfirm = {
          activeDialog = null
          viewModel.clearExports()
        },
      )
    }

    null -> Unit
  }
}

private fun launchShareIntent(context: android.content.Context, payload: PendingShare): Boolean {
  return try {
    val authority = "${context.packageName}.fileprovider"
    when (payload) {
      is PendingShare.Pdf -> {
        val file = File(payload.filePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent =
          Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, payload.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
        context.startActivity(
          Intent.createChooser(intent, context.getString(R.string.share_pdf_chooser))
        )
        true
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
            Intent(Intent.ACTION_SEND).apply {
              type = "image/jpeg"
              putExtra(Intent.EXTRA_STREAM, uris.first())
              putExtra(Intent.EXTRA_TITLE, payload.displayName)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
              type = "image/jpeg"
              putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
              putExtra(Intent.EXTRA_TITLE, payload.displayName)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          }
        context.startActivity(
          Intent.createChooser(intent, context.getString(R.string.share_jpg_chooser))
        )
        true
      }
    }
  } catch (_: Exception) {
    false
  }
}
