package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoFixOff
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MAX_DOCUMENT_PAGES
import com.example.model.ScanFilter
import com.example.model.UndoActionEntry
import com.example.ui.ActiveDraft
import com.example.ui.components.AsyncPageThumbnail
import com.example.util.ArabicUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentViewerScreen(
  draft: ActiveDraft,
  pageIndex: Int,
  snackbarHostState: SnackbarHostState,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onBackClick: () -> Unit,
  onRenameClick: () -> Unit,
  onAddPagesCameraClick: () -> Unit,
  onImportImagesClick: () -> Unit,
  onImportPdfPagesClick: () -> Unit,
  onSelectPage: (Int) -> Unit,
  onApplyDocumentFilter: (ScanFilter) -> Unit,
  onApplyPageFilter: (Int, ScanFilter?) -> Unit,
  onRotateLeft: (Int) -> Unit,
  onRotateRight: (Int) -> Unit,
  onMoveRightInRtl: (Int) -> Unit,
  onMoveLeftInRtl: (Int) -> Unit,
  onCropClick: (Int) -> Unit,
  onDeletePageRequest: (Int) -> Unit,
  onDeleteDocumentRequest: () -> Unit,
  onSaveLibraryClick: () -> Unit,
  onOcrClick: (Int) -> Unit,
  onReviewTextClick: (Int) -> Unit,
  onTranslateClick: (Int) -> Unit,
  onFlattenIlluminationClick: (Int) -> Unit,
  onUndoFlattenClick: (Int) -> Unit,
  onAutoFixOrientationClick: (Int) -> Unit,
  onUndoAutoRotateClick: (Int) -> Unit,
  onRetakePageClick: (Int) -> Unit,
  showReviewBatchBar: Boolean,
  onContinueScanClick: () -> Unit,
  onRestoreEnhanceClick: (Int) -> Unit,
  onUndoRestoreRequest: (Int) -> Unit,
  onSmartEraseClick: (Int) -> Unit,
  onUndoEraseRequest: (Int) -> Unit,
  onSignatureClick: (Int) -> Unit,
  onUndoSignatureRequest: (Int) -> Unit,
  onDateStampClick: (Int) -> Unit,
  onUndoDateStampRequest: (Int) -> Unit,
  onOverlaySheetClick: () -> Unit,
  onUndoOverlaysRequest: () -> Unit,
  onPrintClick: () -> Unit,
  onSaveAsClick: () -> Unit,
  onExportLongImageClick: () -> Unit,
  onExportToWordClick: () -> Unit,
  onExportToWordImagesClick: () -> Unit,
  onExportToExcelClick: () -> Unit,
  onLockToggleClick: () -> Unit,
  onTagsClick: () -> Unit,
  onArchiveClick: () -> Unit,
  onRedactionClick: (Int) -> Unit,
  onReceiptClick: () -> Unit,
  onStampLibraryClick: (Int) -> Unit,
  onUndoTextStampClick: (Int) -> Unit,
  onPageNoteClick: (Int) -> Unit,
  onCompressToSizeClick: () -> Unit,
  onShareClick: () -> Unit,
  onSavePdfClick: () -> Unit,
  undoHistory: List<UndoActionEntry> = emptyList(),
  inspectionMode: Boolean = false,
  onUndoActionClick: (String) -> Unit = {},
  onOpenSettingsFromIndicator: () -> Unit = {},
  onDewarpClick: (Int) -> Unit = {},
  onUndoDewarpClick: (Int) -> Unit = {},
  onTableDetectClick: (Int) -> Unit = {},
) {
  BackHandler(onBack = onBackClick)

  val doc = draft.document
  val canAddMore = doc.pageCount < MAX_DOCUMENT_PAGES
  val safeIndex = pageIndex.coerceIn(0, (doc.pages.size - 1).coerceAtLeast(0))
  val currentPage = doc.pages.getOrNull(safeIndex)

  var showThumbnailStrip by remember(doc.id) { mutableStateOf(doc.pages.size > 1) }
  var showEditPanel by remember { mutableStateOf(false) }
  var applyFilterToAll by remember { mutableStateOf(false) }
  var showOverflowMenu by remember { mutableStateOf(false) }
  var showAddSheet by remember { mutableStateOf(false) }
  var showUndoHistoryDialog by remember { mutableStateOf(false) }

  // Reset zoom/pan when changing pages or rotation
  var scale by remember(currentPage?.id, currentPage?.rotationDegrees) { mutableFloatStateOf(1f) }
  var offset by remember(currentPage?.id, currentPage?.rotationDegrees) { mutableStateOf(Offset.Zero) }

  val viewerBg = MaterialTheme.colorScheme.background
  val viewerBar = MaterialTheme.colorScheme.surface
  val viewerPanel = Color(0xFF25282C)
  val viewerStripBg = Color(0xFF17191C)
  val viewerAccent = MaterialTheme.colorScheme.primary
  val viewerText = MaterialTheme.colorScheme.onBackground
  val viewerMuted = MaterialTheme.colorScheme.onSurfaceVariant

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = viewerBg,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = viewerBar,
            titleContentColor = viewerText,
            navigationIconContentColor = viewerText,
            actionIconContentColor = viewerText,
          ),
        navigationIcon = {
          IconButton(onClick = onBackClick, modifier = Modifier.testTag("viewer_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRenameClick)
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .testTag("viewer_title_rename_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (doc.isLocked) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = viewerAccent.copy(alpha = 0.16f),
                modifier = Modifier.testTag("viewer_lock_badge"),
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = stringResource(R.string.locked_badge_cd),
                    tint = viewerAccent,
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            }
            Text(
              text = doc.name,
              style = MaterialTheme.typography.titleMedium,
              color = viewerText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = stringResource(R.string.edit_document_name),
              tint = viewerMuted,
              modifier = Modifier.size(16.dp),
            )
          }
        },
        actions = {
          IconButton(
            onClick = onAddPagesCameraClick,
            enabled = canAddMore,
            modifier = Modifier.testTag("viewer_top_add_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = stringResource(R.string.add_pages),
            )
          }
          IconButton(
            onClick = { showThumbnailStrip = !showThumbnailStrip },
            modifier = Modifier.testTag("viewer_top_grid_toggle"),
          ) {
            Icon(
              imageVector = Icons.Outlined.GridView,
              contentDescription = stringResource(R.string.toggle_thumbnails),
              tint = if (showThumbnailStrip) viewerAccent else viewerText,
            )
          }
          Box {
            IconButton(
              onClick = { showOverflowMenu = true },
              modifier = Modifier.testTag("viewer_overflow_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.more_options),
              )
            }
            DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
              DropdownMenuItem(
                text = {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(stringResource(R.string.viewer_menu_recent_actions))
                    if (undoHistory.isNotEmpty()) {
                      Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                      ) {
                        Text(
                          text = undoHistory.size.toString(),
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                      }
                    }
                  }
                },
                leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                onClick = {
                  showOverflowMenu = false
                  showUndoHistoryDialog = true
                },
                modifier = Modifier.testTag("viewer_menu_recent_actions"),
              )
              HorizontalDivider()
              DropdownMenuItem(
                text = { Text(stringResource(R.string.import_images)) },
                leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                enabled = canAddMore,
                onClick = {
                  showOverflowMenu = false
                  onImportImagesClick()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.add_pages_pdf)) },
                leadingIcon = { Icon(Icons.Outlined.UploadFile, contentDescription = null) },
                enabled = canAddMore,
                onClick = {
                  showOverflowMenu = false
                  onImportPdfPagesClick()
                },
                modifier = Modifier.testTag("viewer_menu_import_pdf"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.viewer_action_ocr)) },
                leadingIcon = { Icon(Icons.Outlined.TextSnippet, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onOcrClick(safeIndex)
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.viewer_menu_review_text)) },
                leadingIcon = { Icon(Icons.Outlined.RateReview, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onReviewTextClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_review_text"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tool_translate)) },
                leadingIcon = { Icon(Icons.Outlined.Translate, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onTranslateClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_translate"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.flatten_action_menu)) },
                leadingIcon = { Icon(Icons.Outlined.WbSunny, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onFlattenIlluminationClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_flatten"),
              )
              if (currentPage != null && currentPage.isFlattened && currentPage.hasPreFlattenBackup) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.flatten_undo_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoFlattenClick(safeIndex)
                  },
                  modifier = Modifier.testTag("viewer_menu_undo_flatten"),
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.auto_rotate_action)) },
                leadingIcon = { Icon(Icons.Rounded.ScreenRotation, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onAutoFixOrientationClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_auto_rotate"),
              )
              if (currentPage != null && currentPage.hasAutoRotateUndo) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.auto_rotate_undo_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoAutoRotateClick(safeIndex)
                  },
                  modifier = Modifier.testTag("viewer_menu_undo_auto_rotate"),
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tool_restore_enhance)) },
                leadingIcon = { Icon(Icons.Outlined.AutoFixHigh, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onRestoreEnhanceClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_restore_enhance"),
              )
              if (currentPage != null && currentPage.isRestored && currentPage.hasPreRestoreBackup) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.restore_undo_full_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoRestoreRequest(safeIndex)
                  },
                  modifier = Modifier.testTag("viewer_menu_undo_restore"),
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.dewarp_menu_action)) },
                leadingIcon = { Icon(Icons.Outlined.Straighten, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onDewarpClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_dewarp"),
              )
              if (currentPage != null && currentPage.isDewarped && currentPage.hasPreDewarpBackup) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.dewarp_undo_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoDewarpClick(safeIndex)
                  },
                  modifier = Modifier.testTag("viewer_menu_undo_dewarp"),
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.table_detect_menu_action)) },
                leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onTableDetectClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_table_detect"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tool_smart_erase)) },
                leadingIcon = { Icon(Icons.Outlined.AutoFixOff, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onSmartEraseClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_smart_erase"),
              )
              if (currentPage != null && currentPage.isSmartErased && currentPage.hasPreEraseBackup) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.erase_undo_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoEraseRequest(safeIndex)
                  },
                  modifier = Modifier.testTag("viewer_menu_undo_erase"),
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tool_signature)) },
                leadingIcon = { Icon(Icons.Outlined.Draw, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onSignatureClick(safeIndex)
                },
              )
              if (currentPage != null && currentPage.isSigned && currentPage.hasPreSignatureBackup) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.signature_undo_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoSignatureRequest(safeIndex)
                  },
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tool_date_stamp)) },
                leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onDateStampClick(safeIndex)
                },
              )
              if (currentPage != null && currentPage.isDateStamped && currentPage.hasPreStampBackup) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.stamp_undo_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoDateStampRequest(safeIndex)
                  },
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tool_redaction)) },
                leadingIcon = { Icon(Icons.Outlined.VisibilityOff, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onRedactionClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_redaction"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tool_receipt)) },
                leadingIcon = { Icon(Icons.Outlined.ReceiptLong, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onReceiptClick()
                },
                modifier = Modifier.testTag("viewer_menu_receipt"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tool_stamp_library)) },
                leadingIcon = { Icon(Icons.Outlined.Approval, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onStampLibraryClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_stamp_library"),
              )
              if (currentPage != null && currentPage.isTextStamped && currentPage.hasPreTextStampBackup) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.stamp_lib_undo_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoTextStampClick(safeIndex)
                  },
                  modifier = Modifier.testTag("viewer_menu_undo_text_stamp"),
                )
              }
              DropdownMenuItem(
                text = {
                  Text(
                    stringResource(
                      if (currentPage?.noteAnnotation != null) R.string.page_note_edit_action
                      else R.string.page_note_action
                    )
                  )
                },
                leadingIcon = { Icon(Icons.Outlined.StickyNote2, contentDescription = null) },
                enabled = currentPage != null,
                onClick = {
                  showOverflowMenu = false
                  onPageNoteClick(safeIndex)
                },
                modifier = Modifier.testTag("viewer_menu_page_note"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.compress_size_action)) },
                leadingIcon = { Icon(Icons.Outlined.Compress, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onCompressToSizeClick()
                },
                modifier = Modifier.testTag("viewer_menu_compress_size"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.overlay_action_title)) },
                leadingIcon = { Icon(Icons.Outlined.FormatListNumbered, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onOverlaySheetClick()
                },
                modifier = Modifier.testTag("viewer_menu_overlay"),
              )
              if (doc.pages.any { it.hasExportOverlay && it.hasPreOverlayBackup }) {
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.overlay_undo_action)) },
                  leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    onUndoOverlaysRequest()
                  },
                  modifier = Modifier.testTag("viewer_menu_undo_overlay"),
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.print_action)) },
                leadingIcon = { Icon(Icons.Outlined.Print, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onPrintClick()
                },
                modifier = Modifier.testTag("viewer_menu_print"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.save_as_action)) },
                leadingIcon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onSaveAsClick()
                },
                modifier = Modifier.testTag("viewer_menu_save_as"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.long_image_action)) },
                leadingIcon = { Icon(Icons.Outlined.ViewAgenda, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onExportLongImageClick()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.export_to_word)) },
                leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onExportToWordClick()
                },
                modifier = Modifier.testTag("viewer_menu_word_text"),
              )
              DropdownMenuItem(
                text = {
                  Column {
                    Text(stringResource(R.string.export_to_word_images))
                    Text(
                      text = stringResource(R.string.viewer_menu_word_images_desc),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                },
                leadingIcon = { Icon(Icons.Outlined.PermMedia, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onExportToWordImagesClick()
                },
                modifier = Modifier.testTag("viewer_menu_word_images"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.export_to_excel)) },
                leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onExportToExcelClick()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.save_to_library)) },
                leadingIcon = { Icon(Icons.Outlined.Save, contentDescription = null) },
                enabled = doc.pages.isNotEmpty(),
                onClick = {
                  showOverflowMenu = false
                  onSaveLibraryClick()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.tags_action)) },
                leadingIcon = { Icon(Icons.Outlined.LocalOffer, contentDescription = null) },
                onClick = {
                  showOverflowMenu = false
                  onTagsClick()
                },
                modifier = Modifier.testTag("viewer_menu_tags"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.archive_action)) },
                leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                enabled = !draft.isNewDocument,
                onClick = {
                  showOverflowMenu = false
                  onArchiveClick()
                },
                modifier = Modifier.testTag("viewer_menu_archive"),
              )
              DropdownMenuItem(
                text = {
                  Text(
                    stringResource(
                      if (doc.isLocked) R.string.remove_lock_action else R.string.lock_document_action
                    )
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = if (doc.isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                    contentDescription = null,
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  onLockToggleClick()
                },
              )
              if (currentPage != null) {
                HorizontalDivider()
                DropdownMenuItem(
                  text = { Text(stringResource(R.string.delete_page), color = MaterialTheme.colorScheme.error) },
                  leadingIcon = {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                  },
                  onClick = {
                    showOverflowMenu = false
                    onDeletePageRequest(safeIndex)
                  },
                )
              }
              DropdownMenuItem(
                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                  Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                onClick = {
                  showOverflowMenu = false
                  onDeleteDocumentRequest()
                },
              )
            }
          }
        },
      )
    },
    bottomBar = {
      Surface(
        color = viewerBar,
        contentColor = viewerText,
      ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
          // Toggleable edit controls panel (filter, rotate, reorder, delete page)
          AnimatedVisibility(
            visible = showEditPanel && currentPage != null,
            enter = expandVertically(),
            exit = shrinkVertically(),
          ) {
            if (currentPage != null) {
              val effectiveFilter = currentPage.effectiveFilter(doc.filter)
              val canMoveRight = safeIndex > 0
              val canMoveLeft = safeIndex < doc.pages.lastIndex

              Column(modifier = Modifier.fillMaxWidth().background(viewerPanel)) {
                // Header row with «تطبيق على الكل» toggle and optional reset link
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier =
                      Modifier.clickable { applyFilterToAll = !applyFilterToAll }
                        .testTag("filter_apply_all_toggle"),
                  ) {
                    Switch(
                      checked = applyFilterToAll,
                      onCheckedChange = { applyFilterToAll = it },
                      colors =
                        SwitchDefaults.colors(
                          checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                          checkedTrackColor = viewerAccent,
                        ),
                    )
                    Text(
                      text = stringResource(R.string.filter_apply_to_all),
                      style = MaterialTheme.typography.labelLarge,
                      color = viewerText,
                    )
                  }
                  if (!applyFilterToAll && currentPage.filterOverride != null) {
                    TextButton(
                      onClick = { onApplyPageFilter(safeIndex, null) },
                      contentPadding = PaddingValues(horizontal = 6.dp),
                    ) {
                      Text(
                        text = stringResource(R.string.filter_reset_to_doc),
                        style = MaterialTheme.typography.labelSmall,
                        color = viewerAccent,
                      )
                    }
                  }
                }

                // Live-preview filter thumbnail strip
                val pageFile = pageFileProvider(doc.id, currentPage.fileName)
                LazyRow(
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.fillMaxWidth().testTag("viewer_filters_row"),
                ) {
                  items(items = ScanFilter.entries, key = { it.name }) { filter ->
                    val isSelected =
                      if (applyFilterToAll) doc.filter == filter else effectiveFilter == filter
                    FilterPreviewThumbnail(
                      file = pageFile,
                      rotationDegrees = currentPage.rotationDegrees,
                      filter = filter,
                      label = stringResource(filter.labelRes),
                      selected = isSelected,
                      onClick = {
                        if (applyFilterToAll) onApplyDocumentFilter(filter)
                        else onApplyPageFilter(safeIndex, filter)
                      },
                      tag = "viewer_filter_${filter.name}",
                    )
                  }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                // Crop / Rotate / Move / Delete row
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                  horizontalArrangement = Arrangement.SpaceEvenly,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  SmallEditControl(
                    icon = { Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(21.dp)) },
                    label = stringResource(R.string.crop_action),
                    enabled = true,
                    tint = viewerAccent,
                    onClick = { onCropClick(safeIndex) },
                    tag = "viewer_crop_button",
                  )
                  SmallEditControl(
                    icon = { Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(22.dp)) },
                    label = stringResource(R.string.move_page_right),
                    enabled = canMoveRight,
                    onClick = { onMoveRightInRtl(safeIndex) },
                    tag = "viewer_move_right",
                  )
                  SmallEditControl(
                    icon = { Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    label = stringResource(R.string.rotate_right),
                    enabled = true,
                    onClick = { onRotateRight(safeIndex) },
                    tag = "viewer_rotate_right",
                  )
                  SmallEditControl(
                    icon = { Icon(Icons.AutoMirrored.Rounded.RotateLeft, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    label = stringResource(R.string.rotate_left),
                    enabled = true,
                    onClick = { onRotateLeft(safeIndex) },
                    tag = "viewer_rotate_left",
                  )
                  SmallEditControl(
                    icon = { Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(22.dp)) },
                    label = stringResource(R.string.move_page_left),
                    enabled = canMoveLeft,
                    onClick = { onMoveLeftInRtl(safeIndex) },
                    tag = "viewer_move_left",
                  )
                  SmallEditControl(
                    icon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    label = stringResource(R.string.delete),
                    enabled = true,
                    tint = Color(0xFFFF8A80),
                    onClick = { onDeletePageRequest(safeIndex) },
                    tag = "viewer_delete_page",
                  )
                }
              }
            }
          }

          // Toggleable thumbnail strip
          AnimatedVisibility(
            visible = showThumbnailStrip && doc.pages.isNotEmpty(),
            enter = expandVertically(),
            exit = shrinkVertically(),
          ) {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth().background(viewerStripBg).testTag("viewer_thumbnail_strip"),
            ) {
              itemsIndexed(
                items = doc.pages,
                key = { _, page -> page.id },
              ) { index, page ->
                val active = index == safeIndex
                Surface(
                  onClick = { onSelectPage(index) },
                  shape = RoundedCornerShape(12.dp),
                  border =
                    BorderStroke(
                      width = if (active) 2.5.dp else 1.dp,
                      color = if (active) viewerAccent else Color.White.copy(alpha = 0.22f),
                    ),
                  modifier = Modifier.width(54.dp).aspectRatio(0.75f).testTag("strip_thumb_${index + 1}"),
                ) {
                  Box(modifier = Modifier.fillMaxSize()) {
                    AsyncPageThumbnail(
                      file = pageFileProvider(doc.id, page.fileName),
                      rotationDegrees = page.rotationDegrees,
                      filter = page.effectiveFilter(doc.filter),
                      contentDescription = stringResource(R.string.page_thumbnail_desc, index + 1),
                      maxDimension = 220,
                      contentScale = ContentScale.Crop,
                      noteAnnotation = page.noteAnnotation,
                      modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                      shape = CircleShape,
                      color = if (active) viewerAccent else Color.Black.copy(alpha = 0.65f),
                      modifier = Modifier.align(Alignment.TopStart).padding(3.dp).size(18.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Text(
                          text = (index + 1).toString(),
                          style = MaterialTheme.typography.labelSmall,
                          color = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
                        )
                      }
                    }
                    if (page.isSigned || page.isDateStamped) {
                      Surface(
                        shape = CircleShape,
                        color = if (page.isSigned) viewerAccent else Color(0xFF0E7A5D),
                        modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp).testTag("thumb_badge_${index + 1}"),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(
                            imageVector = if (page.isSigned) Icons.Outlined.Draw else Icons.Outlined.Schedule,
                            contentDescription =
                              stringResource(
                                if (page.isSigned) R.string.signature_page_signed
                                else R.string.stamp_page_stamped
                              ),
                            tint = Color(0xFF06291F),
                            modifier = Modifier.size(11.dp),
                          )
                        }
                      }
                    }
                    if (page.hasGlareWarning) {
                      Surface(
                        shape = CircleShape,
                        color = Color(0xFFF59E0B),
                        modifier =
                          Modifier.align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(16.dp)
                            .testTag("thumb_glare_badge_${index + 1}"),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = stringResource(R.string.glare_thumb_badge_cd),
                            tint = Color(0xFF1F1600),
                            modifier = Modifier.size(11.dp),
                          )
                        }
                      }
                    }
                    if (!page.label.isNullOrBlank()) {
                      Surface(
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f),
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                      ) {
                        Text(
                          text = page.label,
                          style = MaterialTheme.typography.labelSmall,
                          color = Color.White,
                          textAlign = TextAlign.Center,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.padding(horizontal = 2.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          // Rapid batch scan action bar («كمّل مسح» next to «تم») or Inspection Mode quick «صوّر وكمّل»
          AnimatedVisibility(
            visible = (showReviewBatchBar || inspectionMode) && doc.pages.isNotEmpty(),
            enter = expandVertically(),
            exit = shrinkVertically(),
          ) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .background(Color(0xFF171A1D))
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("viewer_review_batch_bar"),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilledTonalButton(
                onClick = onContinueScanClick,
                enabled = canAddMore,
                modifier =
                  Modifier.weight(1f)
                    .height(if (inspectionMode) 56.dp else 48.dp)
                    .testTag(
                      if (inspectionMode) "viewer_inspection_quick_scan_button"
                      else "viewer_review_continue_scan_button"
                    ),
              ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                  text =
                    stringResource(
                      if (inspectionMode) R.string.inspection_quick_scan_continue
                      else R.string.continue_scan_button
                    ),
                  maxLines = 1,
                )
              }
              if (showReviewBatchBar) {
                Button(
                  onClick = onSaveLibraryClick,
                  modifier =
                    Modifier.weight(1f)
                      .height(if (inspectionMode) 56.dp else 48.dp)
                      .testTag("viewer_review_done_button"),
                ) {
                  Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(stringResource(R.string.review_done_button), maxLines = 1)
                }
              }
            }
          }

          HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

          // Bottom 5-item toolbar: «إضافة», «تحرير», «استخراج النص», «مشاركة», «حفظ PDF»
          val toolbarMinHeight = if (inspectionMode) 58.dp else 48.dp
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            BottomToolbarItem(
              icon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(23.dp)) },
              label = stringResource(R.string.viewer_action_add),
              enabled = canAddMore,
              active = false,
              onClick = { showAddSheet = true },
              tag = "viewer_bar_add",
              modifier = Modifier.weight(1f).heightIn(min = toolbarMinHeight),
            )
            BottomToolbarItem(
              icon = { Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(22.dp)) },
              label = stringResource(R.string.viewer_action_edit),
              enabled = currentPage != null,
              active = showEditPanel,
              onClick = { showEditPanel = !showEditPanel },
              tag = "viewer_bar_edit",
              modifier = Modifier.weight(1f).heightIn(min = toolbarMinHeight),
            )
            BottomToolbarItem(
              icon = { Icon(Icons.Outlined.TextSnippet, contentDescription = null, modifier = Modifier.size(22.dp)) },
              label = stringResource(R.string.viewer_action_ocr),
              enabled = currentPage != null,
              active = false,
              onClick = { onOcrClick(safeIndex) },
              tag = "viewer_bar_ocr",
              modifier = Modifier.weight(1.15f).heightIn(min = toolbarMinHeight),
            )
            BottomToolbarItem(
              icon = { Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(21.dp)) },
              label = stringResource(R.string.viewer_action_share),
              enabled = doc.pages.isNotEmpty(),
              active = false,
              onClick = onShareClick,
              tag = "viewer_bar_share",
              modifier = Modifier.weight(1f).heightIn(min = toolbarMinHeight),
            )
            BottomToolbarItem(
              icon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(22.dp)) },
              label = stringResource(R.string.viewer_action_save_pdf),
              enabled = doc.pages.isNotEmpty(),
              active = false,
              onClick = onSavePdfClick,
              tag = "viewer_bar_save_pdf",
              modifier = Modifier.weight(1f).heightIn(min = toolbarMinHeight),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(viewerBg),
    ) {
      // Compact tappable indicator when Inspection Mode is active
      if (inspectionMode) {
        Surface(
          onClick = onOpenSettingsFromIndicator,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("viewer_inspection_mode_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.TouchApp,
              contentDescription = stringResource(R.string.inspection_mode_indicator_cd),
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.inspection_mode_indicator),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
      // Glare warning banner (warning only — never blocks)
      if (currentPage != null && currentPage.hasGlareWarning) {
        Surface(
          color = Color(0xFF3A2807),
          modifier = Modifier.fillMaxWidth().testTag("viewer_glare_warning_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.WarningAmber,
              contentDescription = null,
              tint = Color(0xFFFBBF24),
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.glare_warning_banner),
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFFFEF3C7),
              modifier = Modifier.weight(1f),
            )
            TextButton(
              onClick = { onRetakePageClick(safeIndex) },
              modifier = Modifier.testTag("viewer_glare_retake_button"),
            ) {
              Text(
                text = stringResource(R.string.glare_retake_button),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFBBF24),
              )
            }
          }
        }
      }

      // Illumination flattening undo banner
      if (currentPage != null && currentPage.isFlattened && currentPage.hasPreFlattenBackup) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
          modifier = Modifier.fillMaxWidth().testTag("viewer_flattened_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.WbSunny,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = stringResource(R.string.flatten_page_badge),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            TextButton(
              onClick = { onUndoFlattenClick(safeIndex) },
              modifier = Modifier.testTag("viewer_undo_flatten_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text(
                text = stringResource(R.string.restore_undo_action),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // Auto-orientation undo banner
      if (currentPage != null && currentPage.hasAutoRotateUndo) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth().testTag("viewer_auto_rotate_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ScreenRotation,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = stringResource(R.string.auto_rotate_badge),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            TextButton(
              onClick = { onUndoAutoRotateClick(safeIndex) },
              modifier = Modifier.testTag("viewer_undo_auto_rotate_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text(
                text = stringResource(R.string.restore_undo_action),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // Small signed status line under the viewer toolbar for signed pages
      if (currentPage != null && currentPage.isSigned) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth().testTag("viewer_signed_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Draw,
                contentDescription = null,
                tint = viewerAccent,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = stringResource(R.string.signature_page_signed),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            if (currentPage.hasPreSignatureBackup) {
              TextButton(
                onClick = { onUndoSignatureRequest(safeIndex) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(48.dp).testTag("viewer_undo_signature_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Undo,
                  contentDescription = null,
                  tint = viewerAccent,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.signature_undo_action),
                  style = MaterialTheme.typography.labelSmall,
                  color = viewerAccent,
                )
              }
            }
          }
        }
      }

      // Small date-stamped status line under the viewer toolbar
      if (currentPage != null && currentPage.isDateStamped) {
        Surface(
          color = viewerPanel,
          modifier = Modifier.fillMaxWidth().testTag("viewer_stamped_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = viewerAccent,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = stringResource(R.string.stamp_page_stamped),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = viewerText,
              )
            }
            if (currentPage.hasPreStampBackup) {
              TextButton(
                onClick = { onUndoDateStampRequest(safeIndex) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(48.dp).testTag("viewer_undo_stamp_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Undo,
                  contentDescription = null,
                  tint = viewerAccent,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.stamp_undo_action),
                  style = MaterialTheme.typography.labelSmall,
                  color = viewerAccent,
                )
              }
            }
          }
        }
      }

      // Small text-stamped status line with undo button
      if (currentPage != null && currentPage.isTextStamped && currentPage.hasPreTextStampBackup) {
        Surface(
          color = viewerPanel,
          modifier = Modifier.fillMaxWidth().testTag("viewer_text_stamp_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Approval,
                contentDescription = null,
                tint = viewerAccent,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = stringResource(R.string.stamp_lib_page_badge),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = viewerText,
              )
            }
            TextButton(
              onClick = { onUndoTextStampClick(safeIndex) },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
              modifier = Modifier.height(48.dp).testTag("viewer_undo_text_stamp_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = null,
                tint = viewerAccent,
                modifier = Modifier.size(15.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = stringResource(R.string.stamp_lib_undo_action),
                style = MaterialTheme.typography.labelSmall,
                color = viewerAccent,
              )
            }
          }
        }
      }

      // Small note-on-page status line with quick edit
      if (currentPage != null && currentPage.noteAnnotation != null) {
        Surface(
          color = viewerPanel,
          modifier = Modifier.fillMaxWidth().testTag("viewer_page_note_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Outlined.StickyNote2,
                contentDescription = null,
                tint = viewerAccent,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = currentPage.noteAnnotation.text,
                style = MaterialTheme.typography.labelMedium,
                color = viewerText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            TextButton(
              onClick = { onPageNoteClick(safeIndex) },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
              modifier = Modifier.height(48.dp).testTag("viewer_edit_page_note_button"),
            ) {
              Text(
                text = stringResource(R.string.page_note_edit_action),
                style = MaterialTheme.typography.labelSmall,
                color = viewerAccent,
              )
            }
          }
        }
      }

      // Small restore/enhance status line with undo button
      if (currentPage != null && currentPage.isRestored) {
        Surface(
          color = viewerPanel,
          modifier = Modifier.fillMaxWidth().testTag("viewer_restored_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.AutoFixHigh,
                contentDescription = null,
                tint = viewerAccent,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = stringResource(R.string.restore_page_restored),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = viewerText,
              )
            }
            if (currentPage.hasPreRestoreBackup) {
              TextButton(
                onClick = { onUndoRestoreRequest(safeIndex) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(48.dp).testTag("viewer_undo_restore_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Undo,
                  contentDescription = null,
                  tint = viewerAccent,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.restore_undo_action),
                  style = MaterialTheme.typography.labelSmall,
                  color = viewerAccent,
                )
              }
            }
          }
        }
      }

      // Small smart-erased status line with undo button
      if (currentPage != null && currentPage.isSmartErased) {
        Surface(
          color = viewerPanel,
          modifier = Modifier.fillMaxWidth().testTag("viewer_erased_indicator"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.AutoFixOff,
                contentDescription = null,
                tint = viewerAccent,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = stringResource(R.string.erase_page_erased),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = viewerText,
              )
            }
            if (currentPage.hasPreEraseBackup) {
              TextButton(
                onClick = { onUndoEraseRequest(safeIndex) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(48.dp).testTag("viewer_undo_erase_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Undo,
                  contentDescription = null,
                  tint = viewerAccent,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.erase_undo_action),
                  style = MaterialTheme.typography.labelSmall,
                  color = viewerAccent,
                )
              }
            }
          }
        }
      }

      Box(
        modifier = Modifier.weight(1f).fillMaxWidth().background(viewerBg),
        contentAlignment = Alignment.Center,
      ) {
      if (currentPage == null) {
        Column(
          modifier = Modifier.padding(32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.AddPhotoAlternate,
            contentDescription = null,
            tint = viewerAccent,
            modifier = Modifier.size(56.dp),
          )
          Text(
            text = stringResource(R.string.review_no_pages_title),
            style = MaterialTheme.typography.headlineSmall,
            color = viewerText,
            textAlign = TextAlign.Center,
          )
          Text(
            text = stringResource(R.string.review_no_pages_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
          )
          Button(onClick = onAddPagesCameraClick, modifier = Modifier.height(50.dp)) {
            Icon(Icons.Rounded.DocumentScanner, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.add_pages_camera))
          }
          FilledTonalButton(onClick = onImportImagesClick, modifier = Modifier.height(50.dp)) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.import_images))
          }
        }
      } else {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .clipToBounds()
              .pointerInput(showEditPanel) {
                detectTapGestures {
                  if (showEditPanel) {
                    showEditPanel = false
                  }
                }
              }
              .pointerInput(currentPage.id, currentPage.rotationDegrees) {
                detectTransformGestures { _, pan, zoom, _ ->
                  val nextScale = (scale * zoom).coerceIn(1f, 4f)
                  scale = nextScale
                  offset =
                    if (nextScale > 1f) Offset(offset.x + pan.x, offset.y + pan.y) else Offset.Zero
                }
              },
          contentAlignment = Alignment.Center,
        ) {
          AsyncPageThumbnail(
            file = pageFileProvider(doc.id, currentPage.fileName),
            rotationDegrees = currentPage.rotationDegrees,
            filter = currentPage.effectiveFilter(doc.filter),
            contentDescription = stringResource(R.string.page_thumbnail_desc, safeIndex + 1),
            maxDimension = 1800,
            contentScale = ContentScale.Fit,
            backgroundColor = viewerBg,
            showLoadingSpinner = true,
            noteAnnotation = currentPage.noteAnnotation,
            modifier =
              Modifier.fillMaxSize()
                .padding(14.dp)
                .graphicsLayer {
                  scaleX = scale
                  scaleY = scale
                  translationX = offset.x
                  translationY = offset.y
                },
          )

          // Page counter pill + optional ID card badge
          Row(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = CircleShape,
              color = Color.Black.copy(alpha = 0.6f),
            ) {
              Text(
                text = stringResource(R.string.page_viewer_title, safeIndex + 1, doc.pageCount),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
              )
            }
            if (!currentPage.label.isNullOrBlank()) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(Icons.Outlined.Badge, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                  Text(
                    text = currentPage.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
      }
    }
  }

  // Add pages picker sheet (camera scan or gallery import)
  if (showAddSheet) {
    ModalBottomSheet(
      onDismissRequest = { showAddSheet = false },
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 18.dp),
      ) {
        Text(
          text = stringResource(R.string.add_pages_sheet_title),
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(58.dp)
              .clickable {
                showAddSheet = false
                onAddPagesCameraClick()
              }
              .padding(horizontal = 20.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(stringResource(R.string.add_pages_camera), style = MaterialTheme.typography.bodyLarge)
        }
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(58.dp)
              .clickable {
                showAddSheet = false
                onImportImagesClick()
              }
              .padding(horizontal = 20.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
          Text(stringResource(R.string.add_pages_gallery), style = MaterialTheme.typography.bodyLarge)
        }
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(58.dp)
              .clickable {
                showAddSheet = false
                onImportPdfPagesClick()
              }
              .padding(horizontal = 20.dp)
              .testTag("viewer_add_sheet_pdf"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(stringResource(R.string.add_pages_pdf), style = MaterialTheme.typography.bodyLarge)
        }
      }
    }
  }

  // «آخر العمليات» dialog showing up to 5 reversible actions
  if (showUndoHistoryDialog) {
    AlertDialog(
      onDismissRequest = { showUndoHistoryDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Outlined.History,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = {
        Text(
          text = stringResource(R.string.undo_history_dialog_title),
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().testTag("viewer_undo_history_dialog"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.undo_history_dialog_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (undoHistory.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              modifier = Modifier.fillMaxWidth().testTag("viewer_undo_history_empty"),
            ) {
              Text(
                text = stringResource(R.string.undo_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
              )
            }
          } else {
            undoHistory.forEachIndexed { idx, entry ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().testTag("viewer_undo_row_$idx"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = entry.labelText,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = ArabicUtils.formatRelativeTime(entry.createdAtMs),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  TextButton(
                    onClick = {
                      showUndoHistoryDialog = false
                      onUndoActionClick(entry.id)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("viewer_undo_item_$idx"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Rounded.Undo,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      text = stringResource(R.string.undo_action),
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = { showUndoHistoryDialog = false },
          modifier = Modifier.heightIn(min = 48.dp).testTag("viewer_undo_history_close_button"),
        ) {
          Text(stringResource(R.string.close))
        }
      },
    )
  }
}

@Composable
private fun BottomToolbarItem(
  icon: @Composable () -> Unit,
  label: String,
  enabled: Boolean,
  active: Boolean,
  onClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier,
) {
  val color =
    when {
      !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
      active -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.onSurface
    }
  Surface(
    onClick = onClick,
    enabled = enabled,
    color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier.testTag(tag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      CompositionLocalProvider(LocalContentColor provides color) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun SmallEditControl(
  icon: @Composable () -> Unit,
  label: String,
  enabled: Boolean,
  tint: Color = Color.White,
  onClick: () -> Unit,
  tag: String,
) {
  val color = if (enabled) tint else Color.White.copy(alpha = 0.3f)
  Surface(
    onClick = onClick,
    enabled = enabled,
    color = Color.Transparent,
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.testTag(tag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      CompositionLocalProvider(LocalContentColor provides color) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun FilterPreviewThumbnail(
  file: File,
  rotationDegrees: Int,
  filter: ScanFilter,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
    modifier =
      Modifier.width(72.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 2.dp)
        .testTag(tag),
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      border =
        BorderStroke(
          width = if (selected) 2.5.dp else 1.dp,
          color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
        ),
      color = Color.White,
      modifier = Modifier.width(64.dp).aspectRatio(0.75f),
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        AsyncPageThumbnail(
          file = file,
          rotationDegrees = rotationDegrees,
          filter = filter,
          contentDescription = label,
          maxDimension = 200,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        if (selected) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(12.dp),
              )
            }
          }
        }
      }
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

