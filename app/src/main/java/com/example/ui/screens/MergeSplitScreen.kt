package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MergeSplitEngine
import com.example.data.PdfSizeCompressor
import com.example.model.MergeItem
import com.example.model.MergeSplitProgressState
import com.example.model.MergeSplitResult
import com.example.model.PageRangeSpec
import com.example.model.ScannedDocument
import com.example.model.SplitMode
import com.example.ui.components.AsyncPageThumbnail
import com.example.util.ArabicUtils
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MergeSplitScreen(
  unlockedDocuments: List<ScannedDocument>,
  pageFileProvider: (docId: String, fileName: String) -> File,
  progress: MergeSplitProgressState,
  result: MergeSplitResult?,
  onBack: () -> Unit,
  onRunMerge: (items: List<MergeItem>, outputName: String) -> Unit,
  onRunSplit: (doc: ScannedDocument, mode: SplitMode, ranges: List<PageRangeSpec>) -> Unit,
  onCancelWork: () -> Unit,
  onShareResult: (MergeSplitResult) -> Unit,
  onDismissResult: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  var activeModeTab by remember { mutableIntStateOf(0) } // 0 = Merge («دمج»), 1 = Split («تقسيم»)

  // Merge state
  val todayStamp = remember { ArabicUtils.formatArabicDate(System.currentTimeMillis()) }
  val defaultMergeName = stringResource(R.string.merge_default_output_name, todayStamp)
  var mergeOutputName by remember { mutableStateOf(defaultMergeName) }
  val mergeItems = remember { mutableStateListOf<MergeItem>() }
  var showPickDocForMerge by remember { mutableStateOf(false) }
  var pickDocSelectPagesMode by remember { mutableStateOf(false) }
  var pagesPickerTargetDoc by remember { mutableStateOf<ScannedDocument?>(null) }

  // Split state
  val multiPageDocs = remember(unlockedDocuments) { unlockedDocuments.filter { it.pageCount >= 2 } }
  var selectedSplitDocId by remember(multiPageDocs) {
    mutableStateOf(multiPageDocs.firstOrNull()?.id)
  }
  val splitDoc = multiPageDocs.firstOrNull { it.id == selectedSplitDocId } ?: multiPageDocs.firstOrNull()
  var showPickSplitDocDialog by remember { mutableStateOf(false) }
  var splitMode by remember { mutableStateOf(SplitMode.BY_RANGES) }
  var splitRangesInput by remember { mutableStateOf("") }

  val docsById = remember(unlockedDocuments) { unlockedDocuments.associateBy { it.id } }
  val mergeTotalPages = mergeItems.sumOf { it.totalPages }

  val rangeParseResult =
    remember(splitDoc?.id, splitDoc?.pageCount, splitMode, splitRangesInput) {
      val doc = splitDoc
      if (doc == null || splitMode == SplitMode.EACH_PAGE_ALONE) {
        null
      } else {
        MergeSplitEngine.parsePageRanges(splitRangesInput, doc.pageCount, context)
      }
    }

  val previewSplitRanges: List<PageRangeSpec> =
    remember(splitDoc?.id, splitDoc?.pageCount, splitMode, rangeParseResult) {
      val doc = splitDoc ?: return@remember emptyList()
      when (splitMode) {
        SplitMode.EACH_PAGE_ALONE -> (1..doc.pageCount).map { PageRangeSpec(it, it) }
        SplitMode.BY_RANGES -> (rangeParseResult as? MergeSplitEngine.RangeParseResult.Valid)?.ranges ?: emptyList()
      }
    }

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
          IconButton(onClick = onBack, modifier = Modifier.testTag("merge_split_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
          }
        },
        title = { Text(stringResource(R.string.merge_split_title)) },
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
          if (activeModeTab == 0) {
            if (mergeItems.isNotEmpty()) {
              Text(
                text = stringResource(R.string.merge_preview_summary, mergeTotalPages),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("merge_preview_summary_text"),
              )
            }
            Button(
              onClick = { onRunMerge(mergeItems.toList(), mergeOutputName.ifBlank { defaultMergeName }) },
              enabled = mergeTotalPages > 0 && !progress.isRunning,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("merge_execute_button"),
            ) {
              Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.merge_action_button))
            }
          } else {
            Button(
              onClick = {
                val doc = splitDoc ?: return@Button
                onRunSplit(doc, splitMode, previewSplitRanges)
              },
              enabled = splitDoc != null && previewSplitRanges.isNotEmpty() && !progress.isRunning,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("split_execute_button"),
            ) {
              Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.split_action_button, previewSplitRanges.size))
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
        // Mode switcher tabs («دمج» | «تقسيم»)
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ModeTabButton(
            title = stringResource(R.string.merge_tab_title),
            selected = activeModeTab == 0,
            onClick = { activeModeTab = 0 },
            tag = "merge_split_tab_merge",
            modifier = Modifier.weight(1f),
          )
          ModeTabButton(
            title = stringResource(R.string.split_tab_title),
            selected = activeModeTab == 1,
            onClick = { activeModeTab = 1 },
            tag = "merge_split_tab_split",
            modifier = Modifier.weight(1f),
          )
        }

        if (activeModeTab == 0) {
          // ---- MERGE TAB ----
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("merge_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            item {
              OutlinedTextField(
                value = mergeOutputName,
                onValueChange = { mergeOutputName = it },
                label = { Text(stringResource(R.string.merge_output_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("merge_output_name_input"),
              )
            }

            if (unlockedDocuments.isEmpty()) {
              item {
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = stringResource(R.string.merge_no_unlocked_docs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(18.dp),
                  )
                }
              }
            } else {
              item {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  FilledTonalButton(
                    onClick = {
                      pickDocSelectPagesMode = false
                      showPickDocForMerge = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("merge_add_doc_button"),
                  ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.merge_add_doc_button), maxLines = 1)
                  }
                  OutlinedButton(
                    onClick = {
                      pickDocSelectPagesMode = true
                      showPickDocForMerge = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("merge_add_pages_button"),
                  ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.merge_add_pages_button), maxLines = 1)
                  }
                }
              }
            }

            if (mergeItems.isEmpty() && unlockedDocuments.isNotEmpty()) {
              item {
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Description,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(34.dp),
                    )
                    Text(
                      text = stringResource(R.string.merge_empty_hint),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }

            itemsIndexed(mergeItems, key = { _, item -> item.id }) { idx, item ->
              val doc = docsById[item.docId]
              val thumbPage = item.pageIndices.firstOrNull()?.let { doc?.pages?.getOrNull(it) }
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("merge_item_card_$idx"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  if (doc != null && thumbPage != null) {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      modifier = Modifier.width(44.dp).aspectRatio(0.75f),
                    ) {
                      AsyncPageThumbnail(
                        file = pageFileProvider(doc.id, thumbPage.fileName),
                        rotationDegrees = thumbPage.rotationDegrees,
                        filter = thumbPage.effectiveFilter(doc.filter),
                        contentDescription = item.docName,
                        maxDimension = 180,
                        noteAnnotation = thumbPage.noteAnnotation,
                        modifier = Modifier.fillMaxSize(),
                      )
                    }
                  }
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = "${ArabicUtils.toArabicIndicDigits(idx + 1)}. ${item.docName}",
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val detailText =
                      if (item.isWholeDoc) {
                        stringResource(R.string.merge_item_whole_doc, item.totalPages)
                      } else {
                        val pageNums = item.pageIndices.joinToString("، ") { (it + 1).toString() }
                        stringResource(R.string.merge_item_selected_pages, pageNums, item.totalPages)
                      }
                    Text(
                      text = detailText,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  IconButton(
                    onClick = {
                      if (idx > 0) {
                        val moved = mergeItems.removeAt(idx)
                        mergeItems.add(idx - 1, moved)
                      }
                    },
                    enabled = idx > 0,
                    modifier = Modifier.testTag("merge_item_up_$idx"),
                  ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.merge_move_up))
                  }
                  IconButton(
                    onClick = {
                      if (idx < mergeItems.lastIndex) {
                        val moved = mergeItems.removeAt(idx)
                        mergeItems.add(idx + 1, moved)
                      }
                    },
                    enabled = idx < mergeItems.lastIndex,
                    modifier = Modifier.testTag("merge_item_down_$idx"),
                  ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.merge_move_down))
                  }
                  IconButton(
                    onClick = { mergeItems.removeAt(idx) },
                    modifier = Modifier.testTag("merge_item_remove_$idx"),
                  ) {
                    Icon(
                      Icons.Rounded.Close,
                      contentDescription = stringResource(R.string.merge_remove_item),
                      tint = MaterialTheme.colorScheme.error,
                    )
                  }
                }
              }
            }
          }
        } else {
          // ---- SPLIT TAB ----
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("split_panel"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (splitDoc == null) {
              item {
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = stringResource(R.string.split_no_multipage_docs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                  )
                }
              }
            } else {
              item {
                Text(
                  text = stringResource(R.string.split_pick_doc_label),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              item {
                val thumbPage = splitDoc.pages.firstOrNull()
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    if (thumbPage != null) {
                      Surface(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.width(48.dp).aspectRatio(0.75f),
                      ) {
                        AsyncPageThumbnail(
                          file = pageFileProvider(splitDoc.id, thumbPage.fileName),
                          rotationDegrees = thumbPage.rotationDegrees,
                          filter = thumbPage.effectiveFilter(splitDoc.filter),
                          contentDescription = splitDoc.name,
                          maxDimension = 180,
                          noteAnnotation = thumbPage.noteAnnotation,
                          modifier = Modifier.fillMaxSize(),
                        )
                      }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = splitDoc.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = pluralStringResource(R.plurals.pages_count, splitDoc.pageCount, splitDoc.pageCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                    if (multiPageDocs.size > 1) {
                      TextButton(
                        onClick = { showPickSplitDocDialog = true },
                        modifier = Modifier.height(48.dp).testTag("split_change_doc_button"),
                      ) {
                        Text(stringResource(R.string.split_change_doc_button))
                      }
                    }
                  }
                }
              }

              item {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .clip(RoundedCornerShape(12.dp))
                          .clickable { splitMode = SplitMode.BY_RANGES }
                          .padding(vertical = 6.dp)
                          .testTag("split_mode_ranges_row"),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      RadioButton(
                        selected = splitMode == SplitMode.BY_RANGES,
                        onClick = { splitMode = SplitMode.BY_RANGES },
                      )
                      Text(
                        text = stringResource(R.string.merge_split_mode_ranges),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                      )
                    }
                    if (splitMode == SplitMode.BY_RANGES) {
                      val errorMsg = (rangeParseResult as? MergeSplitEngine.RangeParseResult.Invalid)?.errorMessage
                      val showError = splitRangesInput.isNotBlank() && errorMsg != null
                      OutlinedTextField(
                        value = splitRangesInput,
                        onValueChange = { splitRangesInput = it },
                        label = { Text(stringResource(R.string.split_ranges_label)) },
                        placeholder = { Text(stringResource(R.string.split_ranges_hint)) },
                        singleLine = true,
                        isError = showError,
                        supportingText = if (showError && errorMsg != null) { { Text(errorMsg) } } else null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("split_ranges_input"),
                      )
                    }

                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .clip(RoundedCornerShape(12.dp))
                          .clickable { splitMode = SplitMode.EACH_PAGE_ALONE }
                          .padding(vertical = 6.dp)
                          .testTag("split_mode_each_page_row"),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      RadioButton(
                        selected = splitMode == SplitMode.EACH_PAGE_ALONE,
                        onClick = { splitMode = SplitMode.EACH_PAGE_ALONE },
                      )
                      Text(
                        text = stringResource(R.string.merge_split_mode_each_page),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                      )
                    }
                  }
                }
              }

              if (previewSplitRanges.isNotEmpty()) {
                item {
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("split_preview_box"),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Text(
                        text = stringResource(R.string.split_preview_header, previewSplitRanges.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      previewSplitRanges.take(8).forEach { range ->
                        val fileName = MergeSplitEngine.previewOutputNameForRange(splitDoc.name, range)
                        Text(
                          text = stringResource(R.string.split_preview_file_line, fileName, range.pageCount),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      if (previewSplitRanges.size > 8) {
                        Text(
                          text = "...",
                          style = MaterialTheme.typography.bodySmall,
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
      }
    }
  }

  // Document picker for Merge
  if (showPickDocForMerge) {
    AlertDialog(
      onDismissRequest = { showPickDocForMerge = false },
      title = { Text(stringResource(R.string.merge_pick_doc_title)) },
      text = {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(340.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(unlockedDocuments, key = { it.id }) { doc ->
            Surface(
              onClick = {
                showPickDocForMerge = false
                if (pickDocSelectPagesMode) {
                  pagesPickerTargetDoc = doc
                } else {
                  mergeItems.add(
                    MergeItem(
                      id = UUID.randomUUID().toString(),
                      docId = doc.id,
                      docName = doc.name,
                      pageIndices = doc.pages.indices.toList(),
                      isWholeDoc = true,
                    )
                  )
                }
              },
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              modifier = Modifier.fillMaxWidth().testTag("merge_pick_doc_${doc.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = doc.name,
                  style = MaterialTheme.typography.bodyLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = pluralStringResource(R.plurals.pages_count, doc.pageCount, doc.pageCount),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showPickDocForMerge = false }) {
          Text(stringResource(R.string.close))
        }
      },
    )
  }

  // Page multi-picker for Merge («أضف صفحات محددة»)
  pagesPickerTargetDoc?.let { targetDoc ->
    val checkedIndices = remember(targetDoc.id) { mutableStateListOf<Int>() }
    AlertDialog(
      onDismissRequest = { pagesPickerTargetDoc = null },
      title = { Text(stringResource(R.string.merge_pick_pages_title, targetDoc.name)) },
      text = {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(360.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(targetDoc.pages, key = { _, p -> p.id }) { pIdx, page ->
            val checked = pIdx in checkedIndices
            Surface(
              onClick = {
                if (checked) checkedIndices.remove(pIdx) else checkedIndices.add(pIdx)
              },
              shape = RoundedCornerShape(12.dp),
              color =
                if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
              modifier = Modifier.fillMaxWidth().testTag("merge_pick_page_${pIdx + 1}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = {
                    if (it) checkedIndices.add(pIdx) else checkedIndices.remove(pIdx)
                  },
                )
                Surface(shape = RoundedCornerShape(8.dp), modifier = Modifier.width(38.dp).aspectRatio(0.75f)) {
                  AsyncPageThumbnail(
                    file = pageFileProvider(targetDoc.id, page.fileName),
                    rotationDegrees = page.rotationDegrees,
                    filter = page.effectiveFilter(targetDoc.filter),
                    contentDescription = stringResource(R.string.page_thumbnail_desc, pIdx + 1),
                    maxDimension = 150,
                    noteAnnotation = page.noteAnnotation,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                Text(
                  text = stringResource(R.string.page_viewer_title, pIdx + 1, targetDoc.pageCount),
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val sorted = checkedIndices.distinct().sorted()
            if (sorted.isNotEmpty()) {
              mergeItems.add(
                MergeItem(
                  id = UUID.randomUUID().toString(),
                  docId = targetDoc.id,
                  docName = targetDoc.name,
                  pageIndices = sorted,
                  isWholeDoc = false,
                )
              )
            }
            pagesPickerTargetDoc = null
          },
          enabled = checkedIndices.isNotEmpty(),
          modifier = Modifier.height(48.dp).testTag("merge_pick_pages_confirm_button"),
        ) {
          Text(stringResource(R.string.merge_pick_pages_confirm, checkedIndices.size))
        }
      },
      dismissButton = {
        TextButton(onClick = { pagesPickerTargetDoc = null }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  // Document picker for Split
  if (showPickSplitDocDialog) {
    AlertDialog(
      onDismissRequest = { showPickSplitDocDialog = false },
      title = { Text(stringResource(R.string.split_choose_doc_button)) },
      text = {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(340.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(multiPageDocs, key = { it.id }) { doc ->
            Surface(
              onClick = {
                selectedSplitDocId = doc.id
                splitRangesInput = ""
                showPickSplitDocDialog = false
              },
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              modifier = Modifier.fillMaxWidth().testTag("split_pick_doc_${doc.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = doc.name,
                  style = MaterialTheme.typography.bodyLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = pluralStringResource(R.plurals.pages_count, doc.pageCount, doc.pageCount),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showPickSplitDocDialog = false }) {
          Text(stringResource(R.string.close))
        }
      },
    )
  }

  // Progress dialog
  if (progress.isRunning) {
    AlertDialog(
      onDismissRequest = {},
      title = {
        Text(
          stringResource(
            if (progress.isMerge) R.string.merge_progress_title else R.string.split_progress_title
          )
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            stringResource(
              R.string.merge_split_progress_step,
              progress.currentStep.coerceAtLeast(1),
              progress.totalSteps.coerceAtLeast(1),
            )
          )
          LinearProgressIndicator(
            progress = {
              (progress.currentStep.toFloat() / progress.totalSteps.coerceAtLeast(1).toFloat())
                .coerceIn(0.05f, 1f)
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(
          onClick = onCancelWork,
          modifier = Modifier.height(48.dp).testTag("merge_split_cancel_button"),
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  // Result dialog
  result?.let { res ->
    val sizeLabel = remember(res.totalBytes) { PdfSizeCompressor.formatSizeLabel(context, res.totalBytes) }
    AlertDialog(
      onDismissRequest = onDismissResult,
      icon = {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = {
        Text(
          stringResource(
            if (res.isMerge) R.string.merge_result_title else R.string.split_result_title
          )
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text =
              if (res.isMerge) {
                stringResource(R.string.merge_result_summary, res.totalPages, sizeLabel)
              } else {
                stringResource(R.string.split_result_summary, res.outputFiles.size, res.totalPages, sizeLabel)
              },
            style = MaterialTheme.typography.bodyMedium,
          )
          res.outputFiles.take(5).forEach { entry ->
            Text(
              text = "• ${entry.displayName}.pdf (${entry.pageCount})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (res.savedToDownloads) {
            Text(
              text = stringResource(R.string.merge_split_saved_downloads),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { onShareResult(res) },
          modifier = Modifier.height(48.dp).testTag("merge_split_result_share_button"),
        ) {
          Text(stringResource(R.string.merge_split_share_all))
        }
      },
      dismissButton = {
        TextButton(
          onClick = onDismissResult,
          modifier = Modifier.height(48.dp).testTag("merge_split_result_close_button"),
        ) {
          Text(stringResource(R.string.close))
        }
      },
      modifier = Modifier.testTag("merge_split_result_dialog"),
    )
  }
}

@Composable
private fun ModeTabButton(
  title: String,
  selected: Boolean,
  onClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
      ),
    modifier = modifier.height(48.dp).testTag(tag),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
