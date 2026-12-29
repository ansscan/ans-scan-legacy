package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ReceiptPlacement
import com.example.model.ReceiptRecord
import com.example.model.ScannedDocument
import com.example.util.ArabicUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptOfOriginalScreen(
  sourceDoc: ScannedDocument?,
  savedReceipts: List<ReceiptRecord>,
  onBack: () -> Unit,
  onSaveNewDoc: (
    placement: ReceiptPlacement,
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: Bitmap?,
  ) -> Unit,
  onExportPdf: (
    placement: ReceiptPlacement,
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: Bitmap?,
  ) -> Unit,
  onExportImage: (
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: Bitmap?,
  ) -> Unit,
  onDeleteReceipt: (String) -> Unit,
) {
  BackHandler(onBack = onBack)

  var receiverName by remember { mutableStateOf("") }
  var receiverTitle by remember { mutableStateOf("") }
  var dateText by remember { mutableStateOf(ArabicUtils.formatArabicDate(System.currentTimeMillis())) }
  var docDescription by remember(sourceDoc?.id) { mutableStateOf(sourceDoc?.name.orEmpty()) }
  var pageCountText by remember(sourceDoc?.id) {
    mutableStateOf(sourceDoc?.pageCount?.takeIf { it > 0 }?.let(ArabicUtils::toArabicIndicDigits).orEmpty())
  }
  var placement by remember { mutableStateOf(ReceiptPlacement.LAST_PAGE) }

  // Finger signature drawing state
  val strokes = remember { mutableStateListOf<List<Offset>>() }
  var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
  var padSize by remember { mutableStateOf(IntSize.Zero) }

  fun renderSignatureBitmap(): Bitmap? {
    if (strokes.isEmpty() || padSize.width <= 0 || padSize.height <= 0) return null
    val bmp = Bitmap.createBitmap(padSize.width, padSize.height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(AndroidColor.TRANSPARENT)
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(17, 24, 39)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 6f
      }
    strokes.forEach { pts ->
      if (pts.isEmpty()) return@forEach
      if (pts.size == 1) {
        paint.style = Paint.Style.FILL
        canvas.drawCircle(pts.first().x, pts.first().y, 3.5f, paint)
        paint.style = Paint.Style.STROKE
      } else {
        val path = AndroidPath()
        path.moveTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
          path.lineTo(pts[i].x, pts[i].y)
        }
        canvas.drawPath(path, paint)
      }
    }
    return bmp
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
          IconButton(onClick = onBack, modifier = Modifier.testTag("receipt_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
          }
        },
        title = { Text(stringResource(R.string.receipt_screen_title)) },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("receipt_form_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (sourceDoc == null) {
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = stringResource(R.string.receipt_no_doc_standalone_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        // Form fields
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
              Text(
                text = stringResource(R.string.receipt_form_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              OutlinedTextField(
                value = receiverName,
                onValueChange = { receiverName = it },
                label = { Text(stringResource(R.string.receipt_receiver_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("receipt_receiver_name_input"),
              )
              OutlinedTextField(
                value = receiverTitle,
                onValueChange = { receiverTitle = it },
                label = { Text(stringResource(R.string.receipt_receiver_title_label)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("receipt_receiver_title_input"),
              )
              OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it },
                label = { Text(stringResource(R.string.receipt_date_label)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("receipt_date_input"),
              )
              OutlinedTextField(
                value = docDescription,
                onValueChange = { docDescription = it },
                label = { Text(stringResource(R.string.receipt_doc_desc_label)) },
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("receipt_doc_desc_input"),
              )
              OutlinedTextField(
                value = pageCountText,
                onValueChange = { pageCountText = it },
                label = { Text(stringResource(R.string.receipt_page_count_label)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("receipt_page_count_input"),
              )

              // Placement choice («الإيصال في الأول» / «الإيصال في الآخر»)
              Text(
                text = stringResource(R.string.receipt_placement_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ReceiptPlacement.entries.forEach { option ->
                  FilterChip(
                    selected = placement == option,
                    onClick = { placement = option },
                    label = { Text(stringResource(option.labelRes), maxLines = 1) },
                    modifier =
                      Modifier.weight(1f).testTag(
                        if (option == ReceiptPlacement.FIRST_PAGE) "receipt_place_first_chip"
                        else "receipt_place_last_chip"
                      ),
                  )
                }
              }

              // Signature pad
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = stringResource(R.string.receipt_signature_label),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                  onClick = { strokes.clear() },
                  enabled = strokes.isNotEmpty(),
                  modifier = Modifier.testTag("receipt_clear_signature_button"),
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(stringResource(R.string.signature_clear))
                }
              }
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    .onSizeChanged { padSize = it }
                    .pointerInput(Unit) {
                      detectDragGestures(
                        onDragStart = { start ->
                          currentStroke = listOf(start)
                        },
                        onDrag = { change, _ ->
                          change.consume()
                          currentStroke = currentStroke + change.position
                        },
                        onDragEnd = {
                          if (currentStroke.isNotEmpty()) strokes.add(currentStroke)
                          currentStroke = emptyList()
                        },
                        onDragCancel = {
                          currentStroke = emptyList()
                        },
                      )
                    }
                    .testTag("receipt_signature_pad"),
                contentAlignment = Alignment.Center,
              ) {
                if (strokes.isEmpty() && currentStroke.isEmpty()) {
                  Text(
                    text = stringResource(R.string.receipt_signature_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9CA3AF),
                  )
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val drawPath: (List<Offset>) -> Unit = { pts ->
                    if (pts.size > 1) {
                      val p = Path()
                      p.moveTo(pts.first().x, pts.first().y)
                      for (i in 1 until pts.size) p.lineTo(pts[i].x, pts[i].y)
                      drawPath(
                        path = p,
                        color = Color(0xFF111827),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                      )
                    } else if (pts.size == 1) {
                      drawCircle(color = Color(0xFF111827), radius = 2.5.dp.toPx(), center = pts.first())
                    }
                  }
                  strokes.forEach(drawPath)
                  if (currentStroke.isNotEmpty()) drawPath(currentStroke)
                }
              }

              Spacer(Modifier.height(4.dp))
              Button(
                onClick = {
                  onSaveNewDoc(
                    placement,
                    receiverName,
                    receiverTitle,
                    dateText,
                    docDescription,
                    pageCountText,
                    renderSignatureBitmap(),
                  )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("receipt_save_doc_button"),
              ) {
                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.receipt_save_new_doc))
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                FilledTonalButton(
                  onClick = {
                    onExportPdf(
                      placement,
                      receiverName,
                      receiverTitle,
                      dateText,
                      docDescription,
                      pageCountText,
                      renderSignatureBitmap(),
                    )
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("receipt_export_pdf_button"),
                ) {
                  Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(stringResource(R.string.receipt_export_pdf), maxLines = 1)
                }
                OutlinedButton(
                  onClick = {
                    onExportImage(
                      receiverName,
                      receiverTitle,
                      dateText,
                      docDescription,
                      pageCountText,
                      renderSignatureBitmap(),
                    )
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).height(48.dp).testTag("receipt_export_image_button"),
                ) {
                  Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(stringResource(R.string.receipt_export_image), maxLines = 1)
                }
              }
            }
          }
        }

        // Saved receipts list for reuse
        item {
          Text(
            text = stringResource(R.string.receipt_saved_list_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 6.dp),
          )
        }
        if (savedReceipts.isEmpty()) {
          item {
            Text(
              text = stringResource(R.string.receipt_saved_empty),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          items(savedReceipts, key = { it.id }) { rec ->
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth().testTag("receipt_saved_item_${rec.id}"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "${rec.receiverName}${if (rec.receiverTitle.isNotBlank()) " — ${rec.receiverTitle}" else ""}",
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = "${rec.docDescription}  •  ${rec.dateText}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  TextButton(
                    onClick = {
                      receiverName = rec.receiverName
                      receiverTitle = rec.receiverTitle
                      dateText = rec.dateText
                      docDescription = rec.docDescription
                      pageCountText = rec.pageCountText
                    },
                    modifier = Modifier.testTag("receipt_reuse_${rec.id}"),
                  ) {
                    Text(stringResource(R.string.receipt_reuse_button))
                  }
                  TextButton(
                    onClick = { onDeleteReceipt(rec.id) },
                    modifier = Modifier.testTag("receipt_delete_${rec.id}"),
                  ) {
                    Icon(
                      Icons.Outlined.DeleteOutline,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      stringResource(R.string.receipt_delete_button),
                      color = MaterialTheme.colorScheme.error,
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
