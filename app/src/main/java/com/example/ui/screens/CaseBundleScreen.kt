package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ScannedDocument
import com.example.util.ArabicUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaseBundleScreen(
  unlockedDocuments: List<ScannedDocument>,
  preselectedIds: List<String>,
  onBack: () -> Unit,
  onExportBundle: (title: String, dateLine: String, orderedDocs: List<ScannedDocument>) -> Unit,
) {
  BackHandler(onBack = onBack)

  val defaultTitle = stringResource(R.string.case_bundle_default_name)
  val defaultDate = remember { ArabicUtils.formatArabicDate(System.currentTimeMillis()) }

  var bundleTitle by remember { mutableStateOf(defaultTitle) }
  var dateLine by remember { mutableStateOf(defaultDate) }

  // Maintain selected documents in explicit order for the generated index page
  val selectedOrderedIds =
    remember(preselectedIds) {
      mutableStateListOf<String>().apply {
        addAll(preselectedIds.filter { id -> unlockedDocuments.any { it.id == id } })
      }
    }

  val selectedDocs =
    selectedOrderedIds.mapNotNull { id -> unlockedDocuments.firstOrNull { it.id == id } }
  val unselectedDocs = unlockedDocuments.filter { doc -> doc.id !in selectedOrderedIds }
  val totalContentPages = selectedDocs.sumOf { it.pageCount }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
          ),
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("case_bundle_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
          }
        },
        title = { Text(stringResource(R.string.case_bundle_screen_title)) },
      )
    },
    bottomBar = {
      Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (selectedDocs.isNotEmpty()) {
            Text(
              text = stringResource(R.string.case_bundle_selected_summary, selectedDocs.size, totalContentPages),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Button(
            onClick = { onExportBundle(bundleTitle, dateLine, selectedDocs) },
            enabled = selectedDocs.isNotEmpty(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("case_bundle_export_button"),
          ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.case_bundle_export_button))
          }
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("case_bundle_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedTextField(
                value = bundleTitle,
                onValueChange = { bundleTitle = it },
                label = { Text(stringResource(R.string.case_bundle_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("case_bundle_name_input"),
              )
              OutlinedTextField(
                value = dateLine,
                onValueChange = { dateLine = it },
                label = { Text(stringResource(R.string.case_bundle_date_label)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("case_bundle_date_input"),
              )
            }
          }
        }

        item {
          Text(
            text = stringResource(R.string.case_bundle_pick_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        // Selected docs (with reorder controls)
        itemsIndexed(selectedDocs, key = { _, d -> "sel_${d.id}" }) { idx, doc ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("case_bundle_selected_${doc.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = true,
                onCheckedChange = { selectedOrderedIds.remove(doc.id) },
                modifier = Modifier.testTag("case_bundle_check_${doc.id}"),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${ArabicUtils.toArabicIndicDigits(idx + 1)}. ${doc.name}",
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = pluralStringResource(R.plurals.pages_count, doc.pageCount, doc.pageCount),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = {
                  if (idx > 0) {
                    val moved = selectedOrderedIds.removeAt(idx)
                    selectedOrderedIds.add(idx - 1, moved)
                  }
                },
                enabled = idx > 0,
                modifier = Modifier.testTag("case_bundle_up_${doc.id}"),
              ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.case_bundle_move_up))
              }
              IconButton(
                onClick = {
                  if (idx < selectedOrderedIds.lastIndex) {
                    val moved = selectedOrderedIds.removeAt(idx)
                    selectedOrderedIds.add(idx + 1, moved)
                  }
                },
                enabled = idx < selectedOrderedIds.lastIndex,
                modifier = Modifier.testTag("case_bundle_down_${doc.id}"),
              ) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.case_bundle_move_down))
              }
            }
          }
        }

        // Unselected unlocked docs
        itemsIndexed(unselectedDocs, key = { _, d -> "unsel_${d.id}" }) { _, doc ->
          Surface(
            onClick = { selectedOrderedIds.add(doc.id) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("case_bundle_doc_${doc.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = false,
                onCheckedChange = { if (it) selectedOrderedIds.add(doc.id) },
                modifier = Modifier.testTag("case_bundle_check_${doc.id}"),
              )
              Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = doc.name,
                  style = MaterialTheme.typography.bodyLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = pluralStringResource(R.plurals.pages_count, doc.pageCount, doc.pageCount),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}
