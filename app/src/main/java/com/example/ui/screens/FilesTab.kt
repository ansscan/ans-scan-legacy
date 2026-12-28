package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ScannedDocument
import com.example.ui.ScannerAppState
import com.example.ui.components.AsyncPageThumbnail
import com.example.util.ArabicUtils
import java.io.File

@Composable
fun FilesTab(
  state: ScannerAppState,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onSearchChange: (String) -> Unit,
  onSelectFolder: (String?) -> Unit,
  onCreateFolderClick: () -> Unit,
  onRenameFolderClick: (String) -> Unit,
  onDeleteFolderClick: (String) -> Unit,
  onScanClick: () -> Unit,
  onImportImagesClick: () -> Unit,
  onDocumentClick: (ScannedDocument) -> Unit,
  onToggleSelection: (String) -> Unit,
  onRenameDocumentClick: (ScannedDocument) -> Unit,
  onMoveDocumentClick: (ScannedDocument) -> Unit,
  onShareDocumentClick: (ScannedDocument) -> Unit,
  onLockToggleDocumentClick: (ScannedDocument) -> Unit,
  onDeleteDocumentClick: (ScannedDocument) -> Unit,
) {
  val docs = state.visibleDocuments
  val selectionMode = state.isSelectionMode

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
      // Search bar
      OutlinedTextField(
        value = state.searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text(stringResource(R.string.search_placeholder)) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("files_search_input"),
      )

      // Folders row
      FilesFoldersRow(
        folders = state.folders,
        selectedFolder = state.selectedFolder,
        onSelectFolder = onSelectFolder,
        onCreateFolderClick = onCreateFolderClick,
        onRenameFolderClick = onRenameFolderClick,
        onDeleteFolderClick = onDeleteFolderClick,
      )

      if (!state.isLoadingLibrary && docs.isEmpty()) {
        FilesEmptyState(
          hasSearch = state.searchQuery.isNotBlank(),
          hasFolderFilter = state.selectedFolder != null,
          onScanClick = onScanClick,
          onImportImagesClick = onImportImagesClick,
        )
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
              onMoveClick = { onMoveDocumentClick(doc) },
              onShareClick = { onShareDocumentClick(doc) },
              onLockToggleClick = { onLockToggleDocumentClick(doc) },
              onDeleteClick = { onDeleteDocumentClick(doc) },
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilesFoldersRow(
  folders: List<String>,
  selectedFolder: String?,
  onSelectFolder: (String?) -> Unit,
  onCreateFolderClick: () -> Unit,
  onRenameFolderClick: (String) -> Unit,
  onDeleteFolderClick: (String) -> Unit,
) {
  LazyRow(
    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("folders_row"),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item(key = "__all__") {
      FilterChip(
        selected = selectedFolder == null,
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

    items(items = folders, key = { it }) { folderName ->
      var showFolderMenu by remember { mutableStateOf(false) }
      val isSelected = selectedFolder == folderName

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
                onClick = { onSelectFolder(folderName) },
                onLongClick = { showFolderMenu = true },
              ),
        ) {
          Row(
            modifier = Modifier.padding(start = 12.dp, end = if (isSelected) 2.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Folder,
              contentDescription = null,
              tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = folderName,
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
              onRenameFolderClick(folderName)
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            onClick = {
              showFolderMenu = false
              onDeleteFolderClick(folderName)
            },
          )
        }
      }
    }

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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DocumentListCard(
  document: ScannedDocument,
  selectionMode: Boolean,
  isSelected: Boolean,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onRenameClick: () -> Unit,
  onMoveClick: () -> Unit,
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
                  text = document.folder,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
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
              text = { Text(stringResource(R.string.move_to_folder)) },
              leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null) },
              onClick = {
                showMenu = false
                onMoveClick()
              },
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
            hasSearch -> R.string.empty_search_title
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
            hasSearch -> R.string.empty_search_subtitle
            hasFolderFilter -> R.string.empty_folder_subtitle
            else -> R.string.empty_library_subtitle
          }
        ),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (!hasSearch) {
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
