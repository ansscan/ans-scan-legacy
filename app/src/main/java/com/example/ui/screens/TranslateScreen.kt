package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.OcrRange
import com.example.model.TranslateTargetLanguage
import com.example.ui.TranslateUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateScreen(
  documentName: String,
  pageIndex: Int,
  totalDocumentPages: Int,
  translateState: TranslateUiState,
  snackbarHostState: SnackbarHostState,
  onBackClick: () -> Unit,
  onTargetLanguageSelected: (TranslateTargetLanguage) -> Unit,
  onRangeSelected: (OcrRange) -> Unit,
  onStartTranslate: () -> Unit,
  onCancelTranslate: () -> Unit,
  onCopyText: (String) -> Unit,
  onShareText: (String) -> Unit,
  onSaveTextToDownloads: (String) -> Unit,
) {
  BackHandler(onBack = {
    if (translateState.isRunning) onCancelTranslate()
    onBackClick()
  })

  var selectedResultTab by remember(translateState.result) { mutableIntStateOf(0) }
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
            onClick = {
              if (translateState.isRunning) onCancelTranslate()
              onBackClick()
            },
            modifier = Modifier.testTag("translate_back_button"),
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
              text = stringResource(R.string.translate_screen_title),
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
            .testTag("translate_screen_content"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Configuration Card (Target Language + Scope + Start)
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.translate_target_lang_label),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )

            SingleChoiceSegmentedButtonRow(
              modifier = Modifier.fillMaxWidth().testTag("translate_lang_selector"),
            ) {
              TranslateTargetLanguage.entries.forEachIndexed { index, lang ->
                SegmentedButton(
                  selected = translateState.targetLanguage == lang,
                  onClick = { onTargetLanguageSelected(lang) },
                  enabled = !translateState.isRunning,
                  shape =
                    SegmentedButtonDefaults.itemShape(
                      index = index,
                      count = TranslateTargetLanguage.entries.size,
                    ),
                  modifier = Modifier.testTag("translate_lang_${lang.name.lowercase()}"),
                ) {
                  Text(
                    text = stringResource(lang.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                  )
                }
              }
            }

            Text(
              text = stringResource(R.string.translate_scope_label),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )

            SingleChoiceSegmentedButtonRow(
              modifier = Modifier.fillMaxWidth().testTag("translate_range_selector"),
            ) {
              OcrRange.entries.forEachIndexed { index, range ->
                val label =
                  if (range == OcrRange.CURRENT_PAGE) {
                    "${stringResource(range.labelRes)} (${pageIndex + 1})"
                  } else {
                    "${stringResource(range.labelRes)} ($totalDocumentPages)"
                  }
                SegmentedButton(
                  selected = translateState.selectedRange == range,
                  onClick = { onRangeSelected(range) },
                  enabled = !translateState.isRunning,
                  shape = SegmentedButtonDefaults.itemShape(index = index, count = OcrRange.entries.size),
                  modifier = Modifier.testTag("translate_range_${range.name.lowercase()}"),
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

            if (!translateState.isRunning) {
              Button(
                onClick = onStartTranslate,
                enabled = totalDocumentPages > 0,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("translate_start_button"),
              ) {
                Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.translate_start_button),
                  style = MaterialTheme.typography.titleMedium,
                )
              }
            }
          }
        }

        // Running Progress Card
        if (translateState.isRunning) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth().testTag("translate_progress_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = translateState.statusText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )

              if (translateState.currentPage > 0 && translateState.totalPages > 0) {
                val progress =
                  (translateState.currentPage.toFloat() / translateState.totalPages.toFloat())
                    .coerceIn(0f, 1f)
                LinearProgressIndicator(
                  progress = { progress },
                  modifier = Modifier.fillMaxWidth().height(8.dp),
                )
              } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(8.dp))
              }

              OutlinedButton(
                onClick = onCancelTranslate,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("translate_cancel_button"),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.cancel))
              }
            }
          }
        }

        // Error Card
        translateState.errorMessage?.let { errorMsg ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("translate_error_card"),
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

        // Result Card with Tabs («الترجمة» / «النص الأصلي»)
        translateState.result?.let { result ->
          val pageHeadingTemplate = stringResource(R.string.ocr_page_heading)
          val translatedPlainText =
            result.toTranslatedPlainText { pageNum ->
              String.format(Locale.getDefault(), pageHeadingTemplate, pageNum)
            }
          val originalPlainText =
            result.toOriginalPlainText { pageNum ->
              String.format(Locale.getDefault(), pageHeadingTemplate, pageNum)
            }
          val activeText = if (selectedResultTab == 0) translatedPlainText else originalPlainText
          val activeDir =
            if (selectedResultTab == 0 && !result.targetLanguage.isRtl) LayoutDirection.Ltr
            else LayoutDirection.Rtl

          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth().testTag("translate_result_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              TabRow(
                selectedTabIndex = selectedResultTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
              ) {
                Tab(
                  selected = selectedResultTab == 0,
                  onClick = { selectedResultTab = 0 },
                  text = { Text(stringResource(R.string.translate_tab_translated)) },
                  modifier = Modifier.testTag("translate_tab_translated"),
                )
                Tab(
                  selected = selectedResultTab == 1,
                  onClick = { selectedResultTab = 1 },
                  text = { Text(stringResource(R.string.translate_tab_original)) },
                  modifier = Modifier.testTag("translate_tab_original"),
                )
              }

              if (result.ocrProcessedPages.isNotEmpty()) {
                Text(
                  text =
                    stringResource(
                      R.string.translate_ocr_note_format,
                      result.ocrProcessedPages.joinToString("، "),
                    ),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                CompositionLocalProvider(LocalLayoutDirection provides activeDir) {
                  SelectionContainer {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      result.pages.forEach { page ->
                        val body = if (selectedResultTab == 0) page.translatedText else page.originalText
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
                            text = if (body.isBlank()) "—" else body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                          )
                        }
                      }
                    }
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = { onCopyText(activeText) },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("translate_copy_button"),
                ) {
                  Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.translate_copy), maxLines = 1)
                }
                FilledTonalButton(
                  onClick = { onShareText(activeText) },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("translate_share_button"),
                ) {
                  Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.share), maxLines = 1)
                }
              }

              OutlinedButton(
                onClick = { onSaveTextToDownloads(activeText) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("translate_save_txt_button"),
              ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.translate_save_txt))
              }
            }
          }
        }
      }
    }
  }
}
