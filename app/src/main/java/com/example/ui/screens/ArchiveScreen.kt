package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FolderPathHelper
import com.example.model.ArchivedFolderEntry
import com.example.model.ScannedDocument
import com.example.ui.components.AsyncPageThumbnail
import com.example.util.ArabicUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(
  archivedFolders: List<ArchivedFolderEntry>,
  allDocuments: List<ScannedDocument>,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onBackClick: () -> Unit,
  onRestoreFolder: (String) -> Unit,
  onRestoreDocument: (String) -> Unit,
) {
  BackHandler { onBackClick() }

  val standaloneArchivedDocs =
    allDocuments
      .filter { it.isArchived && it.archivedByFolder == null }
      .sortedByDescending { it.archivedAtEpochMs ?: it.createdAt }
  val totalBadge = archivedFolders.size + standaloneArchivedDocs.size

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(stringResource(R.string.archive_title))
            if (totalBadge > 0) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Text(
                  text = totalBadge.toString(),
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("archive_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
        Text(
          text = stringResource(R.string.archive_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (archivedFolders.isEmpty() && standaloneArchivedDocs.isEmpty()) {
          Column(
            modifier =
              Modifier.fillMaxSize().padding(horizontal = 32.dp).testTag("archive_empty_state"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Box(
              modifier =
                Modifier.size(80.dp)
                  .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.Archive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(38.dp),
              )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = stringResource(R.string.archive_empty_title),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.archive_empty_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("archive_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (archivedFolders.isNotEmpty()) {
              item(key = "__hdr_folders__") {
                Text(
                  text = stringResource(R.string.archive_folders_section),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              items(items = archivedFolders, key = { "folder_${it.path}" }) { entry ->
                val docsCount =
                  allDocuments.count { it.isArchived && it.archivedByFolder == entry.path }
                Surface(
                  shape = RoundedCornerShape(20.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
                  modifier = Modifier.fillMaxWidth().testTag("archive_folder_card_${entry.path}"),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Box(
                        modifier =
                          Modifier.size(46.dp)
                            .background(
                              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                              RoundedCornerShape(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Folder,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                        )
                      }
                      Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                      ) {
                        Text(
                          text = FolderPathHelper.displayBreadcrumb(entry.path),
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = stringResource(
                            R.string.archive_date_format,
                            ArabicUtils.formatArabicDate(entry.archivedAtEpochMs),
                          ),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                          text = stringResource(R.string.archive_folder_docs_count, docsCount),
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                    FilledTonalButton(
                      onClick = { onRestoreFolder(entry.path) },
                      shape = RoundedCornerShape(12.dp),
                      modifier =
                        Modifier.fillMaxWidth().height(48.dp)
                          .testTag("archive_restore_folder_${entry.path}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Unarchive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(stringResource(R.string.archive_restore_action))
                    }
                  }
                }
              }
            }

            if (standaloneArchivedDocs.isNotEmpty()) {
              item(key = "__hdr_docs__") {
                Text(
                  text = stringResource(R.string.archive_docs_section),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(top = if (archivedFolders.isNotEmpty()) 6.dp else 0.dp),
                )
              }
              items(items = standaloneArchivedDocs, key = { "doc_${it.id}" }) { doc ->
                val firstPage = doc.pages.firstOrNull()
                Surface(
                  shape = RoundedCornerShape(20.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
                  modifier = Modifier.fillMaxWidth().testTag("archive_doc_card_${doc.id}"),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.width(60.dp).aspectRatio(0.75f),
                      ) {
                        if (doc.isLocked) {
                          Column(
                            modifier =
                              Modifier.fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("archive_locked_placeholder_${doc.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                          ) {
                            Icon(
                              imageVector = Icons.Outlined.Lock,
                              contentDescription = stringResource(R.string.locked_badge_cd),
                              tint = MaterialTheme.colorScheme.onSurfaceVariant,
                              modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                              text = stringResource(R.string.doc_locked_label),
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                              maxLines = 1,
                            )
                          }
                        } else if (firstPage != null) {
                          AsyncPageThumbnail(
                            file = pageFileProvider(doc.id, firstPage.fileName),
                            rotationDegrees = firstPage.rotationDegrees,
                            filter = firstPage.effectiveFilter(doc.filter),
                            contentDescription = stringResource(R.string.document_card_thumbnail),
                            maxDimension = 260,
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
                      Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Text(
                          text = doc.name,
                          style = MaterialTheme.typography.titleMedium,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                        )
                        doc.archivedAtEpochMs?.let { ts ->
                          Text(
                            text = stringResource(
                              R.string.archive_date_format,
                              ArabicUtils.formatArabicDate(ts),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                          ) {
                            Text(
                              text = pluralStringResource(R.plurals.pages_count, doc.pageCount, doc.pageCount),
                              style = MaterialTheme.typography.labelSmall,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                          }
                          if (!doc.folder.isNullOrBlank()) {
                            Surface(
                              shape = RoundedCornerShape(8.dp),
                              color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                              Text(
                                text = FolderPathHelper.displayBreadcrumb(doc.folder),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                              )
                            }
                          }
                        }
                      }
                    }

                    FilledTonalButton(
                      onClick = { onRestoreDocument(doc.id) },
                      shape = RoundedCornerShape(12.dp),
                      modifier =
                        Modifier.fillMaxWidth().height(48.dp)
                          .testTag("archive_restore_doc_${doc.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Unarchive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(stringResource(R.string.archive_restore_action))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
