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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  state: ScannerAppState,
  snackbarHostState: SnackbarHostState,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onSearchChange: (String) -> Unit,
  onSelectFolder: (String?) -> Unit,
  onCreateFolderClick: () -> Unit,
  onRenameFolderClick: (String) -> Unit,
  onDeleteFolderClick: (String) -> Unit,
  onScanClick: () -> Unit,
  onImportImagesClick: () -> Unit,
  onDocumentClick: (ScannedDocument) -> Unit,
  onRenameDocumentClick: (ScannedDocument) -> Unit,
  onMoveDocumentClick: (ScannedDocument) -> Unit,
  onExportPdfClick: (ScannedDocument) -> Unit,
  onExportJpgClick: (ScannedDocument) -> Unit,
  onDeleteDocumentClick: (ScannedDocument) -> Unit,
  onAboutClick: () -> Unit,
  onStorageInfoClick: () -> Unit,
) {
  var showOverflowMenu by remember { mutableStateOf(false) }
  val docs = state.visibleDocuments
  val showFab = !state.isLoadingLibrary && docs.isNotEmpty()

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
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
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.DocumentScanner,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
        },
        actions = {
          Box {
            IconButton(
              onClick = { showOverflowMenu = true },
              modifier = Modifier.testTag("home_overflow_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.more_options),
              )
            }
            DropdownMenu(
              expanded = showOverflowMenu,
              onDismissRequest = { showOverflowMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.storage_info)) },
                leadingIcon = { Icon(Icons.Outlined.Storage, contentDescription = null) },
                onClick = {
                  showOverflowMenu = false
                  onStorageInfoClick()
                },
                modifier = Modifier.testTag("menu_storage_info"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.about_app)) },
                leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                onClick = {
                  showOverflowMenu = false
                  onAboutClick()
                },
                modifier = Modifier.testTag("menu_about_app"),
              )
            }
          }
        },
      )
    },
    floatingActionButton = {
      if (showFab) {
        ExtendedFloatingActionButton(
          onClick = onScanClick,
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          shape = RoundedCornerShape(18.dp),
          icon = {
            Icon(
              imageVector = Icons.Rounded.DocumentScanner,
              contentDescription = null,
              modifier = Modifier.size(24.dp),
            )
          },
          text = {
            Text(
              text = stringResource(R.string.scan_document),
              style = MaterialTheme.typography.titleMedium,
            )
          },
          modifier = Modifier.height(58.dp).testTag("home_scan_fab"),
        )
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
      ) {
        // Search bar
        OutlinedTextField(
          value = state.searchQuery,
          onValueChange = onSearchChange,
          placeholder = {
            Text(
              text = stringResource(R.string.search_placeholder),
              style = MaterialTheme.typography.bodyLarge,
            )
          },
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
                modifier = Modifier.testTag("clear_search_button"),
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
              .testTag("search_input"),
        )

        // Folders row
        FoldersRow(
          folders = state.folders,
          selectedFolder = state.selectedFolder,
          onSelectFolder = onSelectFolder,
          onCreateFolderClick = onCreateFolderClick,
          onRenameFolderClick = onRenameFolderClick,
          onDeleteFolderClick = onDeleteFolderClick,
        )

        if (!state.isLoadingLibrary && docs.isEmpty()) {
          EmptyLibraryState(
            hasSearch = state.searchQuery.isNotBlank(),
            hasFolderFilter = state.selectedFolder != null,
            onScanClick = onScanClick,
            onImportImagesClick = onImportImagesClick,
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("documents_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(items = docs, key = { it.id }) { doc ->
              DocumentCard(
                document = doc,
                pageFileProvider = pageFileProvider,
                onClick = { onDocumentClick(doc) },
                onRenameClick = { onRenameDocumentClick(doc) },
                onMoveClick = { onMoveDocumentClick(doc) },
                onExportPdfClick = { onExportPdfClick(doc) },
                onExportJpgClick = { onExportJpgClick(doc) },
                onDeleteClick = { onDeleteDocumentClick(doc) },
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FoldersRow(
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
          Icon(
            imageVector = Icons.Outlined.FolderOpen,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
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
          shape = RoundedCornerShape(10.dp),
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
              .clip(RoundedCornerShape(10.dp))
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

        DropdownMenu(
          expanded = showFolderMenu,
          onDismissRequest = { showFolderMenu = false },
        ) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.rename)) },
            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
            onClick = {
              showFolderMenu = false
              onRenameFolderClick(folderName)
            },
          )
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(R.string.delete),
                color = MaterialTheme.colorScheme.error,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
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
          Icon(
            imageVector = Icons.Outlined.CreateNewFolder,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
        modifier = Modifier.height(48.dp).testTag("create_folder_chip"),
      )
    }
  }
}

@Composable
private fun DocumentCard(
  document: ScannedDocument,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onClick: () -> Unit,
  onRenameClick: () -> Unit,
  onMoveClick: () -> Unit,
  onExportPdfClick: () -> Unit,
  onExportJpgClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  var showMenu by remember { mutableStateOf(false) }
  val firstPage = document.pages.firstOrNull()

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth().testTag("document_card_${document.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // First-page thumbnail
      Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.width(68.dp).aspectRatio(0.75f),
      ) {
        if (firstPage != null) {
          AsyncPageThumbnail(
            file = pageFileProvider(document.id, firstPage.fileName),
            rotationDegrees = firstPage.rotationDegrees,
            filter = firstPage.effectiveFilter(document.filter),
            contentDescription = stringResource(R.string.document_card_thumbnail),
            maxDimension = 360,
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

      // Details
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
          horizontalArrangement = Arrangement.spacedBy(8.dp),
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
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          if (!document.folder.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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

      // Overflow menu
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
        DropdownMenu(
          expanded = showMenu,
          onDismissRequest = { showMenu = false },
        ) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.save_pdf)) },
            leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
            onClick = {
              showMenu = false
              onExportPdfClick()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.save_jpg)) },
            leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
            onClick = {
              showMenu = false
              onExportJpgClick()
            },
          )
          HorizontalDivider()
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
          HorizontalDivider()
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(R.string.delete),
                color = MaterialTheme.colorScheme.error,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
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

@Composable
private fun EmptyLibraryState(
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
        Modifier.size(88.dp)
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
        modifier = Modifier.size(42.dp),
      )
    }
    Spacer(modifier = Modifier.height(18.dp))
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
      Spacer(modifier = Modifier.height(24.dp))
      Button(
        onClick = onScanClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(54.dp).widthIn(min = 210.dp).testTag("empty_scan_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.DocumentScanner,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.scan_document),
          style = MaterialTheme.typography.titleMedium,
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      FilledTonalButton(
        onClick = onImportImagesClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(52.dp).widthIn(min = 210.dp).testTag("empty_import_images_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.PhotoLibrary,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.import_images),
          style = MaterialTheme.typography.titleMedium,
        )
      }
    }
    Spacer(modifier = Modifier.height(24.dp))
  }
}
