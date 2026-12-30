package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DocumentTextSearchResult
import com.example.data.FolderPathHelper
import com.example.data.FullTextSearchHelper
import com.example.data.PageTextHit
import com.example.model.ScannedDocument
import com.example.model.TagInfo
import com.example.ui.FtsOcrProgressState
import com.example.ui.ScannerAppState
import com.example.ui.components.AsyncPageThumbnail
import com.example.util.ArabicUtils
import java.io.File

@Composable
fun FilesTab(
  state: ScannerAppState,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onSearchChange: (String) -> Unit,
  onToggleTextSearchMode: (Boolean) -> Unit,
  onReadUnreadPagesClick: (List<Pair<String, Int>>) -> Unit,
  onCancelFtsOcrClick: () -> Unit,
  onSelectFolder: (String?) -> Unit,
  onCreateFolderClick: () -> Unit,
  onCreateSubfolderClick: (String) -> Unit,
  onApplyTemplateInFolderClick: (String) -> Unit,
  onSaveFolderSubtreeTemplateClick: (String) -> Unit,
  onRenameFolderClick: (String) -> Unit,
  onArchiveFolderClick: (String) -> Unit,
  onExportFolderZipClick: (String) -> Unit,
  onDeleteFolderClick: (String) -> Unit,
  onSelectTagFilter: (String?) -> Unit,
  onOpenTagsManagerClick: () -> Unit,
  onScanClick: () -> Unit,
  onImportImagesClick: () -> Unit,
  onDocumentClick: (ScannedDocument) -> Unit,
  onOpenDocumentAtPage: (ScannedDocument, Int) -> Unit,
  onToggleSelection: (String) -> Unit,
  onRenameDocumentClick: (ScannedDocument) -> Unit,
  onTagsDocumentClick: (ScannedDocument) -> Unit,
  onMoveDocumentClick: (ScannedDocument) -> Unit,
  onArchiveDocumentClick: (ScannedDocument) -> Unit,
  onShareDocumentClick: (ScannedDocument) -> Unit,
  onLockToggleDocumentClick: (ScannedDocument) -> Unit,
  onDeleteDocumentClick: (ScannedDocument) -> Unit,
  archivedCount: Int,
  onOpenArchiveClick: () -> Unit,
  trashCount: Int,
  onOpenTrashClick: () -> Unit,
) {
  val docs = state.visibleDocuments
  val activeDocs = state.activeDocuments
  val selectionMode = state.isSelectionMode
  val isTextMode = state.isTextSearchMode

  val ftsSummary =
    remember(activeDocs, state.sessionUnlockedDocIds, state.searchQuery, isTextMode) {
      if (isTextMode) {
        FullTextSearchHelper.searchLibrary(
          documents = activeDocs,
          sessionUnlockedDocIds = state.sessionUnlockedDocIds,
          rawQuery = state.searchQuery,
        )
      } else {
        null
      }
    }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
      // Search bar + «في النص» toggle
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = state.searchQuery,
          onValueChange = onSearchChange,
          placeholder = {
            Text(
              stringResource(
                if (isTextMode) R.string.search_in_text_placeholder
                else R.string.search_placeholder
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = if (isTextMode) Icons.Outlined.FindInPage else Icons.Rounded.Search,
              contentDescription = null,
              tint =
                if (isTextMode) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
          trailingIcon = {
            if (state.searchQuery.isNotEmpty()) {
              IconButton(
                onClick = { onSearchChange("") },
                modifier = Modifier.testTag("files_clear_search_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.clear_search),
                )
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            ),
          modifier = Modifier.weight(1f).testTag("files_search_input"),
        )

        FilterChip(
          selected = isTextMode,
          onClick = { onToggleTextSearchMode(!isTextMode) },
          label = {
            Text(
              text = stringResource(R.string.search_in_text_toggle),
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
            )
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          modifier = Modifier.height(48.dp).testTag("files_search_in_text_toggle"),
        )
      }

      if (isTextMode && ftsSummary != null) {
        FullTextSearchContent(
          hasAnyDocuments = activeDocs.isNotEmpty(),
          query = state.searchQuery,
          summary = ftsSummary,
          ocrProgress = state.ftsOcrProgress,
          onReadUnreadClick = { onReadUnreadPagesClick(ftsSummary.unreadPageRefs) },
          onCancelOcrClick = onCancelFtsOcrClick,
          onHitClick = onOpenDocumentAtPage,
          onScanClick = onScanClick,
        )
      } else {
        // Nested folders row
        FilesFoldersRow(
          folders = state.folders,
          activeDocuments = activeDocs,
          selectedFolder = state.selectedFolder,
          onSelectFolder = onSelectFolder,
          onCreateFolderClick = onCreateFolderClick,
          onCreateSubfolderClick = onCreateSubfolderClick,
          onApplyTemplateInFolderClick = onApplyTemplateInFolderClick,
          onSaveFolderSubtreeTemplateClick = onSaveFolderSubtreeTemplateClick,
          onRenameFolderClick = onRenameFolderClick,
          onArchiveFolderClick = onArchiveFolderClick,
          onExportFolderZipClick = onExportFolderZipClick,
          onDeleteFolderClick = onDeleteFolderClick,
        )

        // Tag filter row
        FilesTagFilterRow(
          tags = state.allTags,
          selectedTag = state.selectedTag,
          onSelectTag = onSelectTagFilter,
          onOpenTagsManagerClick = onOpenTagsManagerClick,
        )

        if (!state.isLoadingLibrary && docs.isEmpty()) {
          Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
              FilesEmptyState(
                hasSearch = state.searchQuery.isNotBlank(),
                hasFolderFilter = state.selectedFolder != null,
                hasTagFilter = state.selectedTag != null,
                onScanClick = onScanClick,
                onImportImagesClick = onImportImagesClick,
              )
            }
            if (state.searchQuery.isBlank() && state.selectedFolder == null && state.selectedTag == null) {
              Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                ArchiveEntryCard(
                  archivedCount = archivedCount,
                  onClick = onOpenArchiveClick,
                )
                TrashEntryCard(
                  trashCount = trashCount,
                  onClick = onOpenTrashClick,
                )
              }
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("documents_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(items = docs, key = { it.id }) { doc ->
              val selected = doc.id in state.selectedDocIds
              DocumentListCard(
                document = doc,
                selectionMode = selectionMode,
                isSelected = selected,
                pageFileProvider = pageFileProvider,
                onClick = {
                  if (selectionMode) onToggleSelection(doc.id) else onDocumentClick(doc)
                },
                onLongClick = { onToggleSelection(doc.id) },
                onRenameClick = { onRenameDocumentClick(doc) },
                onTagsClick = { onTagsDocumentClick(doc) },
                onMoveClick = { onMoveDocumentClick(doc) },
                onArchiveClick = { onArchiveDocumentClick(doc) },
                onShareClick = { onShareDocumentClick(doc) },
                onLockToggleClick = { onLockToggleDocumentClick(doc) },
                onDeleteClick = { onDeleteDocumentClick(doc) },
              )
            }

            item(key = "__archive_entry__") {
              Spacer(modifier = Modifier.height(6.dp))
              ArchiveEntryCard(
                archivedCount = archivedCount,
                onClick = onOpenArchiveClick,
              )
            }

            item(key = "__trash_entry__") {
              TrashEntryCard(
                trashCount = trashCount,
                onClick = onOpenTrashClick,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FullTextSearchContent(
  hasAnyDocuments: Boolean,
  query: String,
  summary: com.example.data.FullTextSearchSummary,
  ocrProgress: FtsOcrProgressState,
  onReadUnreadClick: () -> Unit,
  onCancelOcrClick: () -> Unit,
  onHitClick: (ScannedDocument, Int) -> Unit,
  onScanClick: () -> Unit,
) {
  val highlightBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
  val highlightFg = MaterialTheme.colorScheme.primary

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("fts_results_list"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (summary.skippedLockedCount > 0) {
      item(key = "__locked_banner__") {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth().testTag("fts_skipped_locked_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.fts_skipped_locked_format, summary.skippedLockedCount),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (ocrProgress.isRunning) {
      item(key = "__ocr_progress__") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth().testTag("fts_ocr_progress_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text =
                if (ocrProgress.currentPage <= 0) {
                  ocrProgress.statusMessage ?: stringResource(R.string.ocr_preparing_engine)
                } else {
                  stringResource(
                    R.string.fts_ocr_progress_format,
                    ocrProgress.currentPage,
                    ocrProgress.totalPages,
                  )
                },
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (ocrProgress.currentPage > 0 && ocrProgress.totalPages > 0) {
              LinearProgressIndicator(
                progress = {
                  (ocrProgress.currentPage.toFloat() / ocrProgress.totalPages.toFloat()).coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth().height(8.dp),
              )
            } else {
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(8.dp))
            }
            OutlinedButton(
              onClick = onCancelOcrClick,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fts_ocr_cancel_button"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.cancel))
            }
          }
        }
      }
    } else if (summary.unreadPagesCount > 0) {
      item(key = "__unread_banner__") {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth().testTag("fts_unread_pages_banner"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.fts_unread_pages_format, summary.unreadPagesCount),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
              onClick = onReadUnreadClick,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(48.dp).testTag("fts_read_unread_button"),
            ) {
              Text(stringResource(R.string.fts_read_unread_button), maxLines = 1)
            }
          }
        }
      }
    }

    when {
      !hasAnyDocuments -> {
        item(key = "__empty_no_docs__") {
          FtsEmptyStateBlock(
            icon = Icons.Rounded.DocumentScanner,
            title = stringResource(R.string.fts_empty_no_docs_title),
            subtitle = stringResource(R.string.fts_empty_no_docs_subtitle),
            showScanButton = true,
            onScanClick = onScanClick,
            tag = "fts_empty_no_docs",
          )
        }
      }

      query.isBlank() -> {
        item(key = "__empty_no_query__") {
          FtsEmptyStateBlock(
            icon = Icons.Outlined.FindInPage,
            title = stringResource(R.string.fts_empty_no_query_title),
            subtitle = stringResource(R.string.fts_empty_no_query_subtitle),
            showScanButton = false,
            onScanClick = onScanClick,
            tag = "fts_empty_no_query",
          )
        }
      }

      summary.groups.isEmpty() -> {
        item(key = "__empty_no_results__") {
          FtsEmptyStateBlock(
            icon = Icons.Outlined.SearchOff,
            title = stringResource(R.string.fts_empty_no_results_title),
            subtitle = stringResource(R.string.fts_empty_no_results_subtitle),
            showScanButton = false,
            onScanClick = onScanClick,
            tag = "fts_empty_no_results",
          )
        }
      }

      else -> {
        items(items = summary.groups, key = { it.document.id }) { group ->
          FtsDocumentGroupCard(
            group = group,
            highlightBg = highlightBg,
            highlightFg = highlightFg,
            onHitClick = onHitClick,
          )
        }
      }
    }
  }
}

@Composable
private fun FtsDocumentGroupCard(
  group: DocumentTextSearchResult,
  highlightBg: Color,
  highlightFg: Color,
  onHitClick: (ScannedDocument, Int) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
    modifier = Modifier.fillMaxWidth().testTag("fts_group_${group.document.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Description,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = group.document.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      group.hits.forEachIndexed { idx, hit ->
        if (idx > 0) {
          HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
            modifier = Modifier.padding(horizontal = 14.dp),
          )
        }
        FtsHitRow(
          docId = group.document.id,
          hit = hit,
          highlightBg = highlightBg,
          highlightFg = highlightFg,
          onClick = { onHitClick(group.document, hit.pageIndex) },
        )
      }
    }
  }
}

@Composable
private fun FtsHitRow(
  docId: String,
  hit: PageTextHit,
  highlightBg: Color,
  highlightFg: Color,
  onClick: () -> Unit,
) {
  val annotated =
    remember(hit.snippet, hit.matchedRanges, highlightBg, highlightFg) {
      buildAnnotatedString {
        append(hit.snippet)
        hit.matchedRanges.forEach { range ->
          val start = range.first.coerceIn(0, hit.snippet.length)
          val end = (range.last + 1).coerceIn(start, hit.snippet.length)
          if (end > start) {
            addStyle(
              style =
                SpanStyle(
                  color = highlightFg,
                  background = highlightBg,
                  fontWeight = FontWeight.Bold,
                ),
              start = start,
              end = end,
            )
          }
        }
      }
    }

  Surface(
    onClick = onClick,
    color = Color.Transparent,
    modifier =
      Modifier.fillMaxWidth()
        .testTag("fts_hit_${docId}_p${hit.pageIndex}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
      ) {
        Text(
          text = stringResource(R.string.fts_page_label_format, hit.pageNumber),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
      Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun FtsEmptyStateBlock(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  showScanButton: Boolean,
  onScanClick: () -> Unit,
  tag: String,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 28.dp, vertical = 48.dp)
        .testTag(tag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier.size(78.dp)
          .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(36.dp),
      )
    }
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (showScanButton) {
      Spacer(modifier = Modifier.height(18.dp))
      Button(
        onClick = onScanClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(50.dp).widthIn(min = 200.dp).testTag("fts_empty_scan_button"),
      ) {
        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.scan_document))
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilesFoldersRow(
  folders: List<String>,
  activeDocuments: List<ScannedDocument>,
  selectedFolder: String?,
  onSelectFolder: (String?) -> Unit,
  onCreateFolderClick: () -> Unit,
  onCreateSubfolderClick: (String) -> Unit,
  onApplyTemplateInFolderClick: (String) -> Unit,
  onSaveFolderSubtreeTemplateClick: (String) -> Unit,
  onRenameFolderClick: (String) -> Unit,
  onArchiveFolderClick: (String) -> Unit,
  onExportFolderZipClick: (String) -> Unit,
  onDeleteFolderClick: (String) -> Unit,
) {
  val childFolders =
    remember(folders, selectedFolder) {
      FolderPathHelper.directChildren(folders, selectedFolder)
    }

  LazyRow(
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp).testTag("folders_row"),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (selectedFolder == null) {
      item(key = "__all__") {
        FilterChip(
          selected = true,
          onClick = { onSelectFolder(null) },
          label = { Text(stringResource(R.string.all_documents)) },
          leadingIcon = {
            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
            ),
          modifier = Modifier.height(48.dp).testTag("folder_chip_all"),
        )
      }
    } else {
      item(key = "__up__") {
        val parent = FolderPathHelper.parentOf(selectedFolder)
        FilterChip(
          selected = false,
          onClick = { onSelectFolder(parent) },
          label = { Text(stringResource(R.string.folder_up_parent)) },
          leadingIcon = {
            Icon(
              Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          modifier = Modifier.height(48.dp).testTag("folder_chip_up_parent"),
        )
      }

      item(key = "__current_folder__") {
        val activeCount =
          remember(activeDocuments, selectedFolder) {
            activeDocuments.count { doc ->
              val f = doc.folder
              f != null && FolderPathHelper.isDescendantOrSelf(f, selectedFolder)
            }
          }
        FolderChipItem(
          folderPath = selectedFolder,
          displayLabel = FolderPathHelper.displayBreadcrumb(selectedFolder),
          activeDocCount = activeCount,
          isSelected = true,
          onSelect = { onSelectFolder(selectedFolder) },
          onRenameClick = { onRenameFolderClick(selectedFolder) },
          onCreateSubfolderClick = { onCreateSubfolderClick(selectedFolder) },
          onApplyTemplateClick = { onApplyTemplateInFolderClick(selectedFolder) },
          onSaveSubtreeTemplateClick = { onSaveFolderSubtreeTemplateClick(selectedFolder) },
          onArchiveClick = { onArchiveFolderClick(selectedFolder) },
          onExportZipClick = { onExportFolderZipClick(selectedFolder) },
          onDeleteClick = { onDeleteFolderClick(selectedFolder) },
        )
      }
    }

    items(items = childFolders, key = { it }) { folderPath ->
      val activeCount =
        remember(activeDocuments, folderPath) {
          activeDocuments.count { doc ->
            val f = doc.folder
            f != null && FolderPathHelper.isDescendantOrSelf(f, folderPath)
          }
        }
      FolderChipItem(
        folderPath = folderPath,
        displayLabel = FolderPathHelper.leafNameOf(folderPath),
        activeDocCount = activeCount,
        isSelected = false,
        onSelect = { onSelectFolder(folderPath) },
        onRenameClick = { onRenameFolderClick(folderPath) },
        onCreateSubfolderClick = { onCreateSubfolderClick(folderPath) },
        onApplyTemplateClick = { onApplyTemplateInFolderClick(folderPath) },
        onSaveSubtreeTemplateClick = { onSaveFolderSubtreeTemplateClick(folderPath) },
        onArchiveClick = { onArchiveFolderClick(folderPath) },
        onExportZipClick = { onExportFolderZipClick(folderPath) },
        onDeleteClick = { onDeleteFolderClick(folderPath) },
      )
    }

    if (selectedFolder != null) {
      item(key = "__add_sub__") {
        FilterChip(
          selected = false,
          onClick = { onCreateSubfolderClick(selectedFolder) },
          label = { Text(stringResource(R.string.folder_create_subfolder)) },
          leadingIcon = {
            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
          },
          modifier = Modifier.height(48.dp).testTag("create_subfolder_chip"),
        )
      }
    } else {
      item(key = "__add__") {
        FilterChip(
          selected = false,
          onClick = onCreateFolderClick,
          label = { Text(stringResource(R.string.new_folder)) },
          leadingIcon = {
            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
          },
          modifier = Modifier.height(48.dp).testTag("create_folder_chip"),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderChipItem(
  folderPath: String,
  displayLabel: String,
  activeDocCount: Int,
  isSelected: Boolean,
  onSelect: () -> Unit,
  onRenameClick: () -> Unit,
  onCreateSubfolderClick: () -> Unit,
  onApplyTemplateClick: () -> Unit,
  onSaveSubtreeTemplateClick: () -> Unit,
  onArchiveClick: () -> Unit,
  onExportZipClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  var showFolderMenu by remember { mutableStateOf(false) }
  val leafName = FolderPathHelper.leafNameOf(folderPath)

  Box {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color =
        if (isSelected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
      border =
        BorderStroke(
          1.dp,
          if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        ),
      modifier =
        Modifier.height(48.dp)
          .clip(RoundedCornerShape(12.dp))
          .combinedClickable(
            onClick = onSelect,
            onLongClick = { showFolderMenu = true },
          )
          .testTag("folder_chip_$folderPath"),
    ) {
      Row(
        modifier = Modifier.padding(start = 12.dp, end = if (isSelected) 2.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Folder,
          contentDescription = null,
          tint =
            if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = if (activeDocCount > 0) "$displayLabel ($activeDocCount)" else displayLabel,
          style = MaterialTheme.typography.labelLarge,
          color =
            if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (isSelected) {
          IconButton(
            onClick = { showFolderMenu = true },
            modifier = Modifier.testTag("folder_options_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = stringResource(R.string.folder_options),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    DropdownMenu(expanded = showFolderMenu, onDismissRequest = { showFolderMenu = false }) {
      DropdownMenuItem(
        text = { Text(stringResource(R.string.rename)) },
        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
        onClick = {
          showFolderMenu = false
          onRenameClick()
        },
        modifier = Modifier.testTag("folder_menu_rename"),
      )
      DropdownMenuItem(
        text = { Text(stringResource(R.string.folder_create_subfolder)) },
        leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null) },
        onClick = {
          showFolderMenu = false
          onCreateSubfolderClick()
        },
        modifier = Modifier.testTag("folder_menu_subfolder"),
      )
      DropdownMenuItem(
        text = { Text(stringResource(R.string.folder_tmpl_apply_inside_action)) },
        leadingIcon = { Icon(Icons.Outlined.FolderCopy, contentDescription = null) },
        onClick = {
          showFolderMenu = false
          onApplyTemplateClick()
        },
        modifier = Modifier.testTag("folder_menu_apply_template"),
      )
      DropdownMenuItem(
        text = { Text(stringResource(R.string.folder_tmpl_save_subtree, leafName)) },
        leadingIcon = { Icon(Icons.Outlined.FolderCopy, contentDescription = null) },
        onClick = {
          showFolderMenu = false
          onSaveSubtreeTemplateClick()
        },
        modifier = Modifier.testTag("folder_menu_save_template"),
      )
      DropdownMenuItem(
        text = { Text(stringResource(R.string.export_zip_action)) },
        leadingIcon = { Icon(Icons.Outlined.FolderZip, contentDescription = null) },
        onClick = {
          showFolderMenu = false
          onExportZipClick()
        },
        modifier = Modifier.testTag("folder_menu_export_zip"),
      )
      DropdownMenuItem(
        text = { Text(stringResource(R.string.archive_action)) },
        leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
        onClick = {
          showFolderMenu = false
          onArchiveClick()
        },
        modifier = Modifier.testTag("folder_menu_archive"),
      )
      HorizontalDivider()
      DropdownMenuItem(
        text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
        leadingIcon = {
          Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        },
        onClick = {
          showFolderMenu = false
          onDeleteClick()
        },
        modifier = Modifier.testTag("folder_menu_delete"),
      )
    }
  }
}

@Composable
private fun FilesTagFilterRow(
  tags: List<TagInfo>,
  selectedTag: String?,
  onSelectTag: (String?) -> Unit,
  onOpenTagsManagerClick: () -> Unit,
) {
  LazyRow(
    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).testTag("tags_filter_row"),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item(key = "__manage_tags__") {
      FilterChip(
        selected = false,
        onClick = onOpenTagsManagerClick,
        label = { Text(stringResource(R.string.tags_action)) },
        leadingIcon = {
          Icon(Icons.Outlined.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        modifier = Modifier.height(48.dp).testTag("files_manage_tags_chip"),
      )
    }
    if (selectedTag != null) {
      item(key = "__clear_tag__") {
        FilterChip(
          selected = false,
          onClick = { onSelectTag(null) },
          label = { Text(stringResource(R.string.tags_filter_clear)) },
          leadingIcon = {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          modifier = Modifier.height(48.dp).testTag("tag_filter_all"),
        )
      }
    }
    items(items = tags, key = { it.name }) { tag ->
      val isSelected =
        selectedTag != null &&
          ArabicUtils.normalizeArabic(selectedTag) == ArabicUtils.normalizeArabic(tag.name)
      FilterChip(
        selected = isSelected,
        onClick = { onSelectTag(if (isSelected) null else tag.name) },
        label = { Text("${tag.name} (${tag.documentCount})", maxLines = 1) },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        modifier = Modifier.height(48.dp).testTag("tag_filter_chip_${tag.name}"),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun DocumentListCard(
  document: ScannedDocument,
  selectionMode: Boolean,
  isSelected: Boolean,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onRenameClick: () -> Unit,
  onTagsClick: () -> Unit,
  onMoveClick: () -> Unit,
  onArchiveClick: () -> Unit,
  onShareClick: () -> Unit,
  onLockToggleClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  var showMenu by remember { mutableStateOf(false) }
  val firstPage = document.pages.firstOrNull()
  val hasIdCard = document.pages.any { !it.label.isNullOrBlank() }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color =
      if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
      else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (isSelected) 1.5.dp else 1.dp,
        color =
          if (isSelected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.42f),
      ),
    tonalElevation = 0.dp,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .testTag("document_card_${document.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (selectionMode) {
        Checkbox(
          checked = isSelected,
          onCheckedChange = { onClick() },
          modifier = Modifier.testTag("doc_checkbox_${document.id}"),
        )
      }

      // First-page thumbnail (never render pages while document is locked)
      Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.width(64.dp).aspectRatio(0.75f),
      ) {
        if (document.isLocked) {
          Column(
            modifier =
              Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag("doc_locked_placeholder_${document.id}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Lock,
              contentDescription = stringResource(R.string.locked_badge_cd),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.doc_locked_label),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        } else if (firstPage != null) {
          AsyncPageThumbnail(
            file = pageFileProvider(document.id, firstPage.fileName),
            rotationDegrees = firstPage.rotationDegrees,
            filter = firstPage.effectiveFilter(document.filter),
            contentDescription = stringResource(R.string.document_card_thumbnail),
            maxDimension = 320,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Description,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Metadata
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = document.name,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = ArabicUtils.formatArabicDate(document.createdAt),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
          ) {
            Text(
              text = pluralStringResource(R.plurals.pages_count, document.pageCount, document.pageCount),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
          if (document.isLocked) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.testTag("doc_lock_badge_${document.id}"),
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Outlined.Lock,
                  contentDescription = stringResource(R.string.locked_badge_cd),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(13.dp),
                )
              }
            }
          }
          if (hasIdCard) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.secondary)
                Text(
                  text = stringResource(R.string.id_card_page_label),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
            }
          }
          if (!document.folder.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Folder,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = FolderPathHelper.displayBreadcrumb(document.folder),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
        if (document.tags.isNotEmpty()) {
          val shownTags = document.tags.take(3)
          val extraCount = (document.tags.size - shownTags.size).coerceAtLeast(0)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 2.dp),
          ) {
            shownTags.forEach { tag ->
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
              ) {
                Text(
                  text = tag,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
            if (extraCount > 0) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = "+$extraCount",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
        }
      }

      if (!selectionMode) {
        Box {
          IconButton(
            onClick = { showMenu = true },
            modifier = Modifier.testTag("doc_menu_${document.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = stringResource(R.string.more_options),
            )
          }
          DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.share)) },
              leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
              onClick = {
                showMenu = false
                onShareClick()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.rename)) },
              leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
              onClick = {
                showMenu = false
                onRenameClick()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.tags_action)) },
              leadingIcon = { Icon(Icons.Outlined.LocalOffer, contentDescription = null) },
              onClick = {
                showMenu = false
                onTagsClick()
              },
              modifier = Modifier.testTag("doc_menu_tags_${document.id}"),
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.move_to_folder)) },
              leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null) },
              onClick = {
                showMenu = false
                onMoveClick()
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.archive_action)) },
              leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
              onClick = {
                showMenu = false
                onArchiveClick()
              },
              modifier = Modifier.testTag("doc_menu_archive_${document.id}"),
            )
            DropdownMenuItem(
              text = {
                Text(
                  stringResource(
                    if (document.isLocked) R.string.remove_lock_action else R.string.lock_document_action
                  )
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = if (document.isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                  contentDescription = null,
                )
              },
              onClick = {
                showMenu = false
                onLockToggleClick()
              },
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
              leadingIcon = {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
              },
              onClick = {
                showMenu = false
                onDeleteClick()
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FilesEmptyState(
  hasSearch: Boolean,
  hasFolderFilter: Boolean,
  hasTagFilter: Boolean,
  onScanClick: () -> Unit,
  onImportImagesClick: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier.size(84.dp)
          .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector =
          when {
            hasSearch -> Icons.Outlined.SearchOff
            hasTagFilter -> Icons.Outlined.LocalOffer
            hasFolderFilter -> Icons.Outlined.FolderOpen
            else -> Icons.Rounded.DocumentScanner
          },
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(40.dp),
      )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text =
        stringResource(
          when {
            hasSearch || hasTagFilter -> R.string.empty_search_title
            hasFolderFilter -> R.string.empty_folder_title
            else -> R.string.empty_library_title
          }
        ),
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text =
        stringResource(
          when {
            hasSearch || hasTagFilter -> R.string.empty_search_subtitle
            hasFolderFilter -> R.string.empty_folder_subtitle
            else -> R.string.empty_library_subtitle
          }
        ),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (!hasSearch && !hasTagFilter) {
      Spacer(modifier = Modifier.height(22.dp))
      Button(
        onClick = onScanClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(52.dp).widthIn(min = 210.dp).testTag("empty_scan_button"),
      ) {
        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.scan_document), style = MaterialTheme.typography.titleMedium)
      }
      Spacer(modifier = Modifier.height(10.dp))
      FilledTonalButton(
        onClick = onImportImagesClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(50.dp).widthIn(min = 210.dp).testTag("empty_import_images_button"),
      ) {
        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.import_images), style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}

@Composable
private fun ArchiveEntryCard(
  archivedCount: Int,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
    modifier = Modifier.fillMaxWidth().testTag("files_archive_entry_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.Archive,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = stringResource(R.string.archive_title),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(R.string.archive_entry_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (archivedCount > 0) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.testTag("files_archive_count_badge"),
        ) {
          Text(
            text = archivedCount.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
          )
        }
      }
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun TrashEntryCard(
  trashCount: Int,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
    modifier = Modifier.fillMaxWidth().testTag("files_trash_entry_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.DeleteOutline,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = stringResource(R.string.trash_title),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = stringResource(R.string.trash_entry_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (trashCount > 0) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.testTag("files_trash_count_badge"),
        ) {
          Text(
            text = trashCount.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
          )
        }
      }
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
