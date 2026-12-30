package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DuplicateGroup
import com.example.model.DuplicatesScanSummary
import com.example.model.ScannedDocument
import com.example.ui.components.AsyncPageThumbnail
import com.example.util.ArabicUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(
  summary: DuplicatesScanSummary,
  isScanning: Boolean,
  sessionUnlockedDocIds: Set<String>,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onBackClick: () -> Unit,
  onRescanClick: () -> Unit,
  onDeleteCopy: (docId: String) -> Unit,
  onKeepOnlyOne: (DuplicateGroup) -> Unit,
  onOpenDocument: (docId: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBackClick)

  val context = LocalContext.current
  var pendingDeleteDoc by remember { mutableStateOf<ScannedDocument?>(null) }
  var pendingKeepOneGroup by remember { mutableStateOf<DuplicateGroup?>(null) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.duplicates_screen_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("duplicates_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        actions = {
          IconButton(
            onClick = onRescanClick,
            enabled = !isScanning,
            modifier = Modifier.testTag("duplicates_rescan_button"),
          ) {
            if (isScanning) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
              )
            } else {
              Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.duplicates_rescan_button),
              )
            }
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
          ),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(horizontal = 16.dp),
      ) {
        if (isScanning) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .padding(vertical = 16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(16.dp)
                .testTag("duplicates_scanning_card"),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.duplicates_scanning),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        } else if (summary.groups.isNotEmpty()) {
          val wastedFormatted = ArabicUtils.formatFileSize(context, summary.totalWastedBytes)
          Card(
            shape = RoundedCornerShape(16.dp),
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
              ),
            modifier =
              Modifier.fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("duplicates_summary_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                modifier = Modifier.size(44.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    stringResource(
                      R.string.duplicates_summary_line,
                      summary.duplicateItemsCount,
                      wastedFormatted,
                    ),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        if (!isScanning && summary.groups.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp).testTag("duplicates_empty_state"),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                modifier = Modifier.size(80.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(18.dp))
              Text(
                text = stringResource(R.string.duplicates_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = stringResource(R.string.duplicates_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(20.dp))
              OutlinedButton(
                onClick = onRescanClick,
                modifier = Modifier.height(48.dp).testTag("duplicates_empty_rescan_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.duplicates_rescan_button))
              }
            }
          }
        } else if (!isScanning) {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("duplicates_list"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            items(summary.groups, key = { it.id }) { group ->
              DuplicateGroupCard(
                group = group,
                sessionUnlockedDocIds = sessionUnlockedDocIds,
                pageFileProvider = pageFileProvider,
                onKeepOnlyOneClick = { pendingKeepOneGroup = group },
                onDeleteCopyClick = { doc -> pendingDeleteDoc = doc },
                onOpenDocClick = { doc -> onOpenDocument(doc.id) },
              )
            }
            item {
              Spacer(modifier = Modifier.height(24.dp))
            }
          }
        }
      }
    }
  }

  pendingDeleteDoc?.let { doc ->
    AlertDialog(
      onDismissRequest = { pendingDeleteDoc = null },
      title = {
        Text(
          text = stringResource(R.string.duplicates_delete_copy_title),
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(
          text = stringResource(R.string.duplicates_delete_copy_message, doc.name),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteCopy(doc.id)
            pendingDeleteDoc = null
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.height(48.dp).testTag("confirm_delete_duplicate_button"),
        ) {
          Text(text = stringResource(R.string.delete))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingDeleteDoc = null },
          modifier = Modifier.height(48.dp).testTag("cancel_delete_duplicate_button"),
        ) {
          Text(text = stringResource(R.string.cancel))
        }
      },
    )
  }

  pendingKeepOneGroup?.let { group ->
    val originalDoc = group.documents.firstOrNull()
    val removableCount = (group.documents.size - 1).coerceAtLeast(1)
    AlertDialog(
      onDismissRequest = { pendingKeepOneGroup = null },
      title = {
        Text(
          text = stringResource(R.string.duplicates_keep_one_confirm_title),
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(
          text =
            stringResource(
              R.string.duplicates_keep_one_confirm_message,
              originalDoc?.name.orEmpty(),
              removableCount,
            ),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onKeepOnlyOne(group)
            pendingKeepOneGroup = null
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.height(48.dp).testTag("confirm_keep_one_button"),
        ) {
          Text(text = stringResource(R.string.duplicates_keep_one_action))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingKeepOneGroup = null },
          modifier = Modifier.height(48.dp).testTag("cancel_keep_one_button"),
        ) {
          Text(text = stringResource(R.string.cancel))
        }
      },
    )
  }
}

@Composable
private fun DuplicateGroupCard(
  group: DuplicateGroup,
  sessionUnlockedDocIds: Set<String>,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onKeepOnlyOneClick: () -> Unit,
  onDeleteCopyClick: (ScannedDocument) -> Unit,
  onOpenDocClick: (ScannedDocument) -> Unit,
  modifier: Modifier = Modifier,
) {
  val originalId = group.documents.firstOrNull()?.id
  Card(
    shape = RoundedCornerShape(16.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
      ),
    modifier = modifier.fillMaxWidth().testTag("duplicate_group_${group.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.duplicates_group_title, group.documents.size),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = stringResource(group.matchType.labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        Spacer(modifier = Modifier.width(8.dp))

        OutlinedButton(
          onClick = onKeepOnlyOneClick,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.height(48.dp).testTag("keep_one_button_${group.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.CleaningServices,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.duplicates_keep_one_button),
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        group.documents.forEach { doc ->
          val isOriginal = (doc.id == originalId)
          val isLocked = doc.isLocked && doc.id !in sessionUnlockedDocIds
          DuplicateDocRow(
            doc = doc,
            isOriginal = isOriginal,
            isEffectivelyLocked = isLocked,
            pageFileProvider = pageFileProvider,
            onRowClick = { onOpenDocClick(doc) },
            onDeleteClick = { onDeleteCopyClick(doc) },
          )
        }
      }
    }
  }
}

@Composable
private fun DuplicateDocRow(
  doc: ScannedDocument,
  isOriginal: Boolean,
  isEffectivelyLocked: Boolean,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onRowClick: () -> Unit,
  onDeleteClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val docSizeBytes =
    remember(doc.id, doc.pages) {
      doc.pages.sumOf { p -> pageFileProvider(doc.id, p.fileName).length() }
    }
  val firstPage = doc.pages.firstOrNull()

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onRowClick)
        .testTag("duplicate_doc_row_${doc.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(54.dp, 68.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
      ) {
        if (isEffectivelyLocked) {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = stringResource(R.string.locked_badge_cd),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp),
          )
        } else if (firstPage != null) {
          AsyncPageThumbnail(
            file = pageFileProvider(doc.id, firstPage.fileName),
            rotationDegrees = firstPage.rotationDegrees,
            filter = firstPage.effectiveFilter(doc.filter),
            contentDescription = doc.name,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Outlined.Description,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp),
          )
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = doc.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false),
          )
          Spacer(modifier = Modifier.width(6.dp))
          if (isOriginal) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            ) {
              Text(
                text = stringResource(R.string.duplicates_original_badge),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          } else {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
            ) {
              Text(
                text = stringResource(R.string.duplicates_copy_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = ArabicUtils.formatArabicDate(doc.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "•",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = ArabicUtils.formatFileSize(context, docSizeBytes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      IconButton(
        onClick = onDeleteClick,
        modifier = Modifier.testTag("delete_duplicate_button_${doc.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = stringResource(R.string.delete),
          tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
        )
      }
    }
  }
}
