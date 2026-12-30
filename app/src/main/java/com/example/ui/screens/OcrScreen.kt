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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.OcrEngine
import com.example.model.OcrRange
import com.example.ui.OcrUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScreen(
  documentName: String,
  pageIndex: Int,
  totalDocumentPages: Int,
  ocrState: OcrUiState,
  hasGeminiApiKey: Boolean,
  snackbarHostState: SnackbarHostState,
  onBackClick: () -> Unit,
  onEngineSelected: (OcrEngine) -> Unit,
  onRangeSelected: (OcrRange) -> Unit,
  onStartOcr: () -> Unit,
  onCancelOcr: () -> Unit,
  onContinueInBackground: () -> Unit = {},
  onOpenKeySettings: () -> Unit,
  onCopyText: (String) -> Unit,
  onShareText: (String) -> Unit,
  onSaveTextFile: (String) -> Unit,
  onSaveTextToDownloads: (String) -> Unit,
  onReviewText: (Int) -> Unit,
  onDetectTableClick: (Int) -> Unit = {},
) {
  BackHandler(onBack = onBackClick)

  val missingOnlineKey = ocrState.selectedEngine == OcrEngine.ONLINE && !hasGeminiApiKey
  val scrollState = rememberScrollState()

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("ocr_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Column {
            Text(
              text = stringResource(R.string.ocr_title),
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = documentName,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 760.dp)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("ocr_screen_content"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Configuration Card (Engine + Range + Start button)
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          tonalElevation = 1.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.ocr_engine_label),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )

            SingleChoiceSegmentedButtonRow(
              modifier = Modifier.fillMaxWidth().testTag("ocr_engine_selector"),
            ) {
              OcrEngine.entries.forEachIndexed { index, engine ->
                val selected = ocrState.selectedEngine == engine
                SegmentedButton(
                  selected = selected,
                  onClick = { onEngineSelected(engine) },
                  enabled = !ocrState.isRunning,
                  shape = SegmentedButtonDefaults.itemShape(index = index, count = OcrEngine.entries.size),
                  icon = {
                    Icon(
                      imageVector =
                        if (engine == OcrEngine.ON_DEVICE) Icons.Outlined.CloudOff
                        else Icons.Outlined.CloudQueue,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                  },
                  modifier = Modifier.testTag("ocr_engine_${engine.name.lowercase()}"),
                ) {
                  Text(
                    text = stringResource(engine.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }

            if (ocrState.selectedEngine == OcrEngine.ON_DEVICE) {
              Text(
                text = stringResource(R.string.ocr_models_idle_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("ocr_models_idle_note"),
              )
            }

            Text(
              text = stringResource(R.string.ocr_range_label),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )

            SingleChoiceSegmentedButtonRow(
              modifier = Modifier.fillMaxWidth().testTag("ocr_range_selector"),
            ) {
              OcrRange.entries.forEachIndexed { index, range ->
                val selected = ocrState.selectedRange == range
                val label =
                  if (range == OcrRange.CURRENT_PAGE) {
                    "${stringResource(range.labelRes)} (${pageIndex + 1})"
                  } else {
                    "${stringResource(range.labelRes)} ($totalDocumentPages)"
                  }
                SegmentedButton(
                  selected = selected,
                  onClick = { onRangeSelected(range) },
                  enabled = !ocrState.isRunning,
                  shape = SegmentedButtonDefaults.itemShape(index = index, count = OcrRange.entries.size),
                  modifier = Modifier.testTag("ocr_range_${range.name.lowercase()}"),
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }

            if (missingOnlineKey) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("ocr_missing_key_banner"),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Key,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.size(20.dp),
                    )
                    Text(
                      text = stringResource(R.string.ocr_online_key_missing),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                  TextButton(
                    onClick = onOpenKeySettings,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.align(Alignment.End).testTag("ocr_go_to_key_settings_button"),
                  ) {
                    Text(
                      text = stringResource(R.string.ocr_go_to_key_settings),
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }

            if (!ocrState.isRunning) {
              Button(
                onClick = onStartOcr,
                enabled = totalDocumentPages > 0 && !missingOnlineKey,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("ocr_start_button"),
              ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.ocr_start_button),
                  style = MaterialTheme.typography.titleMedium,
                )
              }
            }
          }
        }

        // Running Progress Card
        if (ocrState.isRunning) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth().testTag("ocr_progress_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              val statusText =
                if (ocrState.currentPage <= 0) {
                  ocrState.statusMessage ?: stringResource(R.string.ocr_preparing_engine)
                } else {
                  stringResource(R.string.ocr_progress_format, ocrState.currentPage, ocrState.totalPages)
                }
              Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )

              if (ocrState.currentPage > 0 && ocrState.totalPages > 0) {
                val progress =
                  (ocrState.currentPage.toFloat() / ocrState.totalPages.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                  progress = { progress },
                  modifier = Modifier.fillMaxWidth().height(8.dp),
                )
              } else {
                LinearProgressIndicator(
                  modifier = Modifier.fillMaxWidth().height(8.dp),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                FilledTonalButton(
                  onClick = onContinueInBackground,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1.2f).height(48.dp).testTag("ocr_background_button"),
                ) {
                  Text(stringResource(R.string.bg_continue_in_background), maxLines = 1)
                }
                OutlinedButton(
                  onClick = onCancelOcr,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(0.8f).height(48.dp).testTag("ocr_cancel_button"),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.cancel), maxLines = 1)
                }
              }
            }
          }
        }

        // Error Card
        ocrState.errorMessage?.let { errorMsg ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("ocr_error_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = errorMsg,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        // Result Card
        ocrState.result?.let { result ->
          val pageHeadingTemplate = stringResource(R.string.ocr_page_heading)
          val plainText =
            result.toPlainText { pageNum ->
              String.format(Locale.getDefault(), pageHeadingTemplate, pageNum)
            }
          val secondsText = String.format(Locale.US, "%.1f", result.elapsedMillis / 1000.0)
          val engineName = stringResource(result.engine.labelRes)

          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().testTag("ocr_result_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              // Metadata line showing engine used + elapsed seconds
              Text(
                text = stringResource(R.string.ocr_meta_format, engineName, secondsText),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("ocr_result_meta"),
              )

              if (result.totalCorrectedCount > 0) {
                Text(
                  text = stringResource(R.string.dict_corrected_count_format, result.totalCorrectedCount),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.testTag("ocr_dict_corrected_line"),
                )
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

              if (result.isEmpty) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.TextSnippet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(44.dp),
                  )
                  Text(
                    text = stringResource(R.string.ocr_empty_result),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("ocr_empty_result_text"),
                  )
                }
              } else {
                // Selectable extracted text box
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  SelectionContainer {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      result.pages.forEach { page ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                          if (result.pages.size > 1) {
                            Text(
                              text = stringResource(R.string.ocr_page_heading, page.pageNumber),
                              style = MaterialTheme.typography.labelMedium,
                              fontWeight = FontWeight.Bold,
                              color = MaterialTheme.colorScheme.primary,
                            )
                          }
                          Text(
                            text =
                              if (page.text.isBlank()) stringResource(R.string.ocr_empty_result)
                              else page.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color =
                              if (page.text.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                              else MaterialTheme.colorScheme.onSurface,
                          )
                        }
                      }
                    }
                  }
                }

                // Actions: Copy & Share
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Button(
                    onClick = { onCopyText(plainText) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ocr_copy_button"),
                  ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ocr_copy), maxLines = 1)
                  }
                  FilledTonalButton(
                    onClick = { onShareText(plainText) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ocr_share_button"),
                  ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.share), maxLines = 1)
                  }
                }

                // Review & edit OCR text
                val targetReviewPageIndex =
                  result.pages.firstOrNull()?.let { (it.pageNumber - 1).coerceAtLeast(0) } ?: pageIndex
                FilledTonalButton(
                  onClick = { onReviewText(targetReviewPageIndex) },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ocr_review_text_button"),
                ) {
                  Icon(Icons.Outlined.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.ocr_review_text_button))
                }
                OutlinedButton(
                  onClick = { onDetectTableClick(targetReviewPageIndex) },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ocr_detect_table_button"),
                ) {
                  Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.table_detect_ocr_button))
                }

                // Save as .txt (exports + share snackbar) & Save to Downloads
                OutlinedButton(
                  onClick = { onSaveTextFile(plainText) },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ocr_save_txt_button"),
                ) {
                  Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.ocr_save_txt))
                }
                OutlinedButton(
                  onClick = { onSaveTextToDownloads(plainText) },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ocr_save_downloads_button"),
                ) {
                  Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.save_to_downloads))
                }
              }
            }
          }
        }
      }
    }
  }
}
