package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.OcrEngine
import com.example.model.ScanFilter
import com.example.ui.OcrReviewUiState
import com.example.ui.components.AsyncPageThumbnail
import java.io.File

private val WORD_TOKEN_REGEX = Regex("[\\p{L}\\p{N}]+")

private class LowConfidenceUnderlineTransformation(
  lowConfidenceWords: Set<String>,
  private val warningColor: Color,
) : VisualTransformation {
  private val normalizedWords =
    lowConfidenceWords
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .toSet()

  override fun filter(text: AnnotatedString): TransformedText {
    if (normalizedWords.isEmpty() || text.text.isEmpty()) {
      return TransformedText(text, OffsetMapping.Identity)
    }
    val raw = text.text
    val annotated = buildAnnotatedString {
      append(raw)
      for (match in WORD_TOKEN_REGEX.findAll(raw)) {
        val word = match.value
        if (word in normalizedWords) {
          addStyle(
            style =
              SpanStyle(
                color = warningColor,
                textDecoration = TextDecoration.Underline,
                fontWeight = FontWeight.SemiBold,
              ),
            start = match.range.first,
            end = match.range.last + 1,
          )
        }
      }
    }
    return TransformedText(annotated, OffsetMapping.Identity)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrReviewScreen(
  documentName: String,
  pageIndex: Int,
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  savedText: String?,
  hasPreviousSavedText: Boolean,
  ocrSource: OcrEngine?,
  lowConfidenceWords: List<String>,
  meanConfidence: Int?,
  reviewState: OcrReviewUiState,
  snackbarHostState: SnackbarHostState,
  onBackClick: () -> Unit,
  onCancelOcr: () -> Unit,
  onSaveCorrection: (String) -> Unit,
  onUndoCorrection: () -> Unit,
  onRequestReread: () -> Unit,
  onCopyText: (String) -> Unit,
  onShareText: (String) -> Unit,
) {
  BackHandler {
    if (reviewState.isRunningOcr) onCancelOcr()
    onBackClick()
  }

  var editedText by remember(reviewState.textSyncVersion) {
    mutableStateOf(savedText.orEmpty())
  }
  val hasUnsavedEdits = editedText != savedText.orEmpty()

  var scale by remember(pageFile.absolutePath, pageRotationDegrees) { mutableFloatStateOf(1f) }
  var offset by remember(pageFile.absolutePath, pageRotationDegrees) { mutableStateOf(Offset.Zero) }

  // Reset editedText when savedText changes due to fresh OCR or undo.
  LaunchedEffect(savedText, reviewState.textSyncVersion) {
    editedText = savedText.orEmpty()
  }

  val warningColor = Color(0xFFFBBF24)
  val showUnderlines =
    ocrSource == OcrEngine.ON_DEVICE && lowConfidenceWords.isNotEmpty() && !hasUnsavedEdits
  val visualTransformation =
    remember(showUnderlines, lowConfidenceWords, warningColor) {
      if (showUnderlines) {
        LowConfidenceUnderlineTransformation(lowConfidenceWords.toSet(), warningColor)
      } else {
        VisualTransformation.None
      }
    }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        navigationIcon = {
          IconButton(
            onClick = {
              if (reviewState.isRunningOcr) onCancelOcr()
              onBackClick()
            },
            modifier = Modifier.testTag("review_back_button"),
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
              text = stringResource(R.string.review_text_title),
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.review_page_subtitle_format, documentName, pageIndex + 1),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        actions = {
          IconButton(
            onClick = onRequestReread,
            enabled = !reviewState.isRunningOcr,
            modifier = Modifier.testTag("review_reread_top_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.review_reread_button),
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
        modifier = Modifier.fillMaxSize().widthIn(max = 820.dp),
      ) {
        // Top half: Zoomable & pannable page image
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .weight(0.44f)
              .background(Color(0xFF0B0C0E))
              .clipToBounds()
              .pointerInput(pageFile.absolutePath, pageRotationDegrees) {
                detectTransformGestures { _, pan, zoom, _ ->
                  val newScale = (scale * zoom).coerceIn(1f, 5f)
                  scale = newScale
                  offset = if (newScale <= 1.01f) Offset.Zero else offset + pan
                }
              }
              .pointerInput(pageFile.absolutePath, pageRotationDegrees) {
                detectTapGestures(
                  onDoubleTap = {
                    if (scale > 1.2f) {
                      scale = 1f
                      offset = Offset.Zero
                    } else {
                      scale = 2.5f
                    }
                  }
                )
              }
              .testTag("review_page_image_viewport"),
          contentAlignment = Alignment.Center,
        ) {
          AsyncPageThumbnail(
            file = pageFile,
            rotationDegrees = pageRotationDegrees,
            filter = effectiveFilter,
            contentDescription = stringResource(R.string.page_number_label, pageIndex + 1),
            maxDimension = 1800,
            contentScale = ContentScale.Fit,
            modifier =
              Modifier.fillMaxSize()
                .graphicsLayer {
                  scaleX = scale
                  scaleY = scale
                  translationX = offset.x
                  translationY = offset.y
                },
          )
        }

        // Bottom half: confidence banner / OCR progress + editable RTL text field + actions
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .weight(0.56f)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (reviewState.isRunningOcr) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
              modifier = Modifier.fillMaxWidth().testTag("review_ocr_progress_card"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text(
                  text = reviewState.statusMessage ?: stringResource(R.string.review_empty_running_label),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(8.dp))
                OutlinedButton(
                  onClick = onCancelOcr,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("review_ocr_cancel_button"),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.cancel))
                }
              }
            }
          } else {
            // Error notice if OCR failed
            reviewState.errorMessage?.let { err ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("review_error_banner"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }

            // Honest confidence banner
            when (ocrSource) {
              OcrEngine.ON_DEVICE -> {
                if (lowConfidenceWords.isNotEmpty()) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x22FBBF24),
                    border = BorderStroke(1.dp, Color(0x55FBBF24)),
                    modifier = Modifier.fillMaxWidth().testTag("review_confidence_legend"),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                      verticalAlignment = Alignment.Top,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = warningColor,
                        modifier = Modifier.size(18.dp),
                      )
                      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          text = stringResource(R.string.review_confidence_legend),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                        meanConfidence?.takeIf { it > 0 }?.let { mean ->
                          Text(
                            text = stringResource(R.string.review_mean_confidence_format, mean),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                    }
                  }
                } else if (meanConfidence != null && meanConfidence > 0) {
                  Text(
                    text = stringResource(R.string.review_mean_confidence_format, meanConfidence),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("review_mean_confidence_text"),
                  )
                }
              }

              OcrEngine.ONLINE -> {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.testTag("review_no_confidence_gemini"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = stringResource(R.string.review_no_confidence_gemini),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              null -> {
                if (!savedText.isNullOrBlank()) {
                  Text(
                    text = stringResource(R.string.review_confidence_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("review_no_confidence_unknown"),
                  )
                }
              }
            }

            // Editable RTL text field
            OutlinedTextField(
              value = editedText,
              onValueChange = { editedText = it },
              label = { Text(stringResource(R.string.review_text_field_label)) },
              placeholder = { Text(stringResource(R.string.review_text_field_placeholder)) },
              textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
              visualTransformation = visualTransformation,
              minLines = 6,
              shape = RoundedCornerShape(16.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = MaterialTheme.colorScheme.surface,
                  unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                ),
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 160.dp)
                  .testTag("review_text_input"),
            )

            // Primary Save + Undo actions
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = { onSaveCorrection(editedText) },
                enabled = hasUnsavedEdits,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("review_save_button"),
              ) {
                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.review_save_button), maxLines = 1)
              }

              OutlinedButton(
                onClick = onUndoCorrection,
                enabled = hasPreviousSavedText,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("review_undo_button"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.review_undo_button), maxLines = 1)
              }
            }

            // Copy + Share
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              FilledTonalButton(
                onClick = { onCopyText(editedText) },
                enabled = editedText.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("review_copy_button"),
              ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.ocr_copy), maxLines = 1)
              }

              FilledTonalButton(
                onClick = { onShareText(editedText) },
                enabled = editedText.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("review_share_button"),
              ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.share), maxLines = 1)
              }
            }

            // Re-read page button
            OutlinedButton(
              onClick = onRequestReread,
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("review_reread_button"),
            ) {
              Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.review_reread_button))
            }
          }
        }
      }
    }
  }
}
