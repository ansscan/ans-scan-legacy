package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExportOverlayEngine
import com.example.data.ExportOverlaySettings
import com.example.data.OverlayApplyTarget
import com.example.data.OverlayFooterPosition
import com.example.data.OverlayTextSize
import com.example.model.ScannedDocument
import com.example.util.ArabicUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportOverlaySheet(
  document: ScannedDocument,
  initialSettings: ExportOverlaySettings,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onDismiss: () -> Unit,
  onApply: (ExportOverlaySettings) -> Unit,
  onExportPdfWithOverlays: (ExportOverlaySettings) -> Unit,
  onPrintWithOverlays: (ExportOverlaySettings) -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var settings by remember(document.id, initialSettings) { mutableStateOf(initialSettings) }

  var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var isRenderingPreview by remember { mutableStateOf(false) }

  val firstPage = document.pages.firstOrNull()
  val firstPageFile =
    remember(document.id, firstPage?.fileName) {
      firstPage?.let { pageFileProvider(document.id, it.fileName) }
    }

  LaunchedEffect(settings, firstPageFile, document.pageCount) {
    val srcFile = firstPageFile ?: return@LaunchedEffect
    val page = firstPage ?: return@LaunchedEffect
    if (!srcFile.exists()) return@LaunchedEffect
    isRenderingPreview = true
    delay(120)
    val bmp =
      withContext(Dispatchers.IO) {
        ExportOverlayEngine.renderPreviewBitmap(
          context = context,
          sourcePageFile = srcFile,
          rotationDegrees = page.rotationDegrees,
          filter = page.effectiveFilter(document.filter),
          totalPages = document.pageCount.coerceAtLeast(1),
          settings = settings,
          previewWidthPx = 640,
        )
      }
    previewBitmap = bmp
    isRenderingPreview = false
  }

  val totalPagesArabic = remember(document.pageCount) {
    ArabicUtils.toArabicIndicDigits(document.pageCount.coerceAtLeast(1))
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .testTag("export_overlay_sheet"),
    ) {
      // Sheet header
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.overlay_action_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = document.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (settings.hasAnyOverlay) {
          TextButton(
            onClick = {
              settings = ExportOverlaySettings(applyTarget = settings.applyTarget)
            },
            modifier = Modifier.testTag("overlay_clear_all_button"),
          ) {
            Text(stringResource(R.string.overlay_clear_all_button))
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("overlay_close_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.close),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

      Column(
        modifier =
          Modifier.weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Live preview card (page 1, A4 ratio)
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.overlay_preview_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isRenderingPreview) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(14.dp),
                  strokeWidth = 2.dp,
                )
                Text(
                  text = stringResource(R.string.overlay_preview_updating),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier =
              Modifier.width(196.dp)
                .aspectRatio(595f / 842f)
                .testTag("overlay_live_preview"),
          ) {
            val bmp = previewBitmap
            if (bmp != null) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = stringResource(R.string.overlay_preview_label),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.White),
              )
            } else {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator(
                  modifier = Modifier.size(24.dp),
                  strokeWidth = 2.5.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        // Section 1: Page numbering & extra footer
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = stringResource(R.string.overlay_page_number_toggle, totalPagesArabic),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              Switch(
                checked = settings.pageNumberEnabled,
                onCheckedChange = { settings = settings.copy(pageNumberEnabled = it) },
                colors =
                  SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                modifier = Modifier.testTag("overlay_page_number_switch"),
              )
            }

            if (settings.hasFooterContent) {
              Text(
                text = stringResource(R.string.overlay_position_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                OverlayFooterPosition.entries.forEachIndexed { idx, pos ->
                  SegmentedButton(
                    selected = settings.footerPosition == pos,
                    onClick = { settings = settings.copy(footerPosition = pos) },
                    shape =
                      SegmentedButtonDefaults.itemShape(
                        index = idx,
                        count = OverlayFooterPosition.entries.size,
                      ),
                    modifier = Modifier.testTag("overlay_pos_${pos.name.lowercase()}"),
                  ) {
                    Text(
                      text = stringResource(pos.labelRes),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      style = MaterialTheme.typography.labelMedium,
                    )
                  }
                }
              }

              Text(
                text = stringResource(R.string.overlay_size_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                OverlayTextSize.entries.forEachIndexed { idx, size ->
                  SegmentedButton(
                    selected = settings.textSize == size,
                    onClick = { settings = settings.copy(textSize = size) },
                    shape =
                      SegmentedButtonDefaults.itemShape(
                        index = idx,
                        count = OverlayTextSize.entries.size,
                      ),
                    modifier = Modifier.testTag("overlay_size_${size.name.lowercase()}"),
                  ) {
                    Text(
                      text = stringResource(size.labelRes),
                      maxLines = 1,
                      style = MaterialTheme.typography.labelMedium,
                    )
                  }
                }
              }
            }

            OutlinedTextField(
              value = settings.extraFooterText,
              onValueChange = { settings = settings.copy(extraFooterText = it) },
              label = { Text(stringResource(R.string.overlay_extra_footer_label)) },
              placeholder = { Text(stringResource(R.string.overlay_extra_footer_hint)) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("overlay_extra_footer_input"),
            )
          }
        }

        // Section 2: Letterhead (2 lines + scope toggle)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.overlay_letterhead_section),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedTextField(
              value = settings.letterheadLine1,
              onValueChange = { settings = settings.copy(letterheadLine1 = it) },
              label = { Text(stringResource(R.string.overlay_letterhead_line1_label)) },
              placeholder = { Text(stringResource(R.string.overlay_letterhead_line1_hint)) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("overlay_letterhead_line1_input"),
            )
            OutlinedTextField(
              value = settings.letterheadLine2,
              onValueChange = { settings = settings.copy(letterheadLine2 = it) },
              label = { Text(stringResource(R.string.overlay_letterhead_line2_label)) },
              placeholder = { Text(stringResource(R.string.overlay_letterhead_line2_hint)) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("overlay_letterhead_line2_input"),
            )
            if (settings.hasLetterheadContent) {
              Text(
                text = stringResource(R.string.overlay_letterhead_scope_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                  selected = settings.letterheadFirstPageOnly,
                  onClick = { settings = settings.copy(letterheadFirstPageOnly = true) },
                  shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                  modifier = Modifier.testTag("overlay_letterhead_first_only"),
                ) {
                  Text(
                    text = stringResource(R.string.overlay_letterhead_first_only),
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium,
                  )
                }
                SegmentedButton(
                  selected = !settings.letterheadFirstPageOnly,
                  onClick = { settings = settings.copy(letterheadFirstPageOnly = false) },
                  shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                  modifier = Modifier.testTag("overlay_letterhead_all_pages"),
                ) {
                  Text(
                    text = stringResource(R.string.overlay_letterhead_all_pages),
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium,
                  )
                }
              }
            }
          }
        }

        // Section 3: Traceable diagonal watermark
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = settings.watermarkText,
              onValueChange = { settings = settings.copy(watermarkText = it) },
              label = { Text(stringResource(R.string.overlay_watermark_label)) },
              placeholder = { Text(stringResource(R.string.overlay_watermark_hint)) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("overlay_watermark_input"),
            )
          }
        }

        // Section 4: Target selector (PDF only vs images too)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = stringResource(R.string.overlay_target_label),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              OverlayApplyTarget.entries.forEachIndexed { idx, target ->
                SegmentedButton(
                  selected = settings.applyTarget == target,
                  onClick = { settings = settings.copy(applyTarget = target) },
                  shape =
                    SegmentedButtonDefaults.itemShape(
                      index = idx,
                      count = OverlayApplyTarget.entries.size,
                    ),
                  modifier = Modifier.testTag("overlay_target_${target.name.lowercase()}"),
                ) {
                  Text(
                    text = stringResource(target.labelRes),
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium,
                  )
                }
              }
            }
            Text(
              text =
                stringResource(
                  if (settings.applyTarget == OverlayApplyTarget.PDF_ONLY) {
                    R.string.overlay_target_pdf_hint
                  } else {
                    R.string.overlay_target_images_hint
                  }
                ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

      // Sticky bottom action buttons
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = { onApply(settings) },
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("overlay_save_apply_button"),
        ) {
          Text(
            text = stringResource(R.string.overlay_save_apply_button),
            fontWeight = FontWeight.Bold,
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = { onExportPdfWithOverlays(settings) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("overlay_export_pdf_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.PictureAsPdf,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.overlay_export_pdf_button),
              maxLines = 1,
            )
          }
          OutlinedButton(
            onClick = { onPrintWithOverlays(settings) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("overlay_print_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Print,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.print_action),
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}
