package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SignatureStroke
import com.example.model.SavedSignature
import com.example.model.SignaturePenColor
import com.example.model.SignatureThickness
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignaturePadScreen(
  documentTitle: String?,
  canSignLatestDoc: Boolean,
  savedSignatures: List<SavedSignature>,
  signatureFileProvider: (String) -> File,
  snackbarHostState: SnackbarHostState,
  onBackClick: () -> Unit,
  onSaveStrokes: (strokes: List<SignatureStroke>, widthPx: Int, heightPx: Int) -> Unit,
  onSelectSavedSignature: (SavedSignature) -> Unit,
  onDeleteSignatureRequest: (SavedSignature) -> Unit,
  onSignLatestDocumentClick: (() -> Unit)? = null,
) {
  BackHandler(onBack = onBackClick)

  val density = LocalDensity.current
  var penColor by remember { mutableStateOf(SignaturePenColor.BLACK) }
  var thickness by remember { mutableStateOf(SignatureThickness.MEDIUM) }
  val strokes = remember { mutableStateListOf<SignatureStroke>() }
  val activePoints = remember { mutableStateListOf<Pair<Float, Float>>() }
  var canvasWidthPx by remember { mutableIntStateOf(0) }
  var canvasHeightPx by remember { mutableIntStateOf(0) }

  val currentStrokeWidthPx = with(density) { thickness.strokeWidthDp.dp.toPx() }
  val hasInk = strokes.isNotEmpty() || activePoints.isNotEmpty()

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        navigationIcon = {
          IconButton(onClick = onBackClick, modifier = Modifier.testTag("sig_pad_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Column {
            Text(
              text = stringResource(R.string.signature_screen_title),
              style = MaterialTheme.typography.titleLarge,
            )
            if (!documentTitle.isNullOrBlank()) {
              Text(
                text = documentTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
            }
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Standalone mode banner when opened from Tools without an open page
        if (documentTitle == null) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(R.string.signature_no_doc_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (canSignLatestDoc && onSignLatestDocumentClick != null) {
                OutlinedButton(
                  onClick = onSignLatestDocumentClick,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.height(48.dp).testTag("sig_sign_latest_doc_button"),
                ) {
                  Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.signature_sign_latest_doc))
                }
              }
            }
          }
        }

        // Transparent drawing canvas with subtle checkerboard background
        Surface(
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
          color = Color.Transparent,
          modifier =
            Modifier.fillMaxWidth()
              .height(250.dp)
              .testTag("sig_drawing_pad"),
        ) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .clipToBounds()
                .onSizeChanged { size ->
                  canvasWidthPx = size.width
                  canvasHeightPx = size.height
                }
                .pointerInput(penColor, currentStrokeWidthPx) {
                  detectDragGestures(
                    onDragStart = { start ->
                      activePoints.clear()
                      activePoints.add(start.x to start.y)
                    },
                    onDrag = { change, _ ->
                      change.consume()
                      val p = change.position
                      activePoints.add(p.x to p.y)
                    },
                    onDragEnd = {
                      if (activePoints.isNotEmpty()) {
                        strokes.add(
                          SignatureStroke(
                            points = activePoints.toList(),
                            colorArgb = penColor.argb,
                            strokeWidthPx = currentStrokeWidthPx,
                          )
                        )
                        activePoints.clear()
                      }
                    },
                    onDragCancel = {
                      activePoints.clear()
                    },
                  )
                },
          ) {
            // Checkerboard to clearly represent transparent background
            Canvas(modifier = Modifier.fillMaxSize()) {
              val cell = 16.dp.toPx()
              val light = Color(0xFFF8FAFC)
              val dark = Color(0xFFE2E8F0)
              val cols = (size.width / cell).toInt() + 1
              val rows = (size.height / cell).toInt() + 1
              for (r in 0 until rows) {
                for (c in 0 until cols) {
                  drawRect(
                    color = if ((r + c) % 2 == 0) light else dark,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell),
                  )
                }
              }

              // Subtle baseline guide
              val guideY = size.height * 0.72f
              drawLine(
                color = Color(0xFF94A3B8).copy(alpha = 0.45f),
                start = Offset(24.dp.toPx(), guideY),
                end = Offset(size.width - 24.dp.toPx(), guideY),
                strokeWidth = 1.dp.toPx(),
              )

              // Draw finished strokes
              strokes.forEach { stroke ->
                drawSignatureStroke(stroke)
              }

              // Draw active finger stroke
              if (activePoints.isNotEmpty()) {
                drawSignatureStroke(
                  SignatureStroke(
                    points = activePoints.toList(),
                    colorArgb = penColor.argb,
                    strokeWidthPx = currentStrokeWidthPx,
                  )
                )
              }
            }

            if (!hasInk) {
              Column(
                modifier = Modifier.align(Alignment.Center).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Draw,
                  contentDescription = null,
                  tint = Color(0xFF64748B).copy(alpha = 0.6f),
                  modifier = Modifier.size(32.dp),
                )
                Text(
                  text = stringResource(R.string.signature_draw_hint),
                  style = MaterialTheme.typography.bodyMedium,
                  color = Color(0xFF64748B).copy(alpha = 0.8f),
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        }

        // Pen colors («أسود» / «أزرق») & Thickness («رفيع» / «وسط» / «عريض»)
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = stringResource(R.string.signature_color_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SignaturePenColor.entries.forEach { option ->
                  val selected = penColor == option
                  FilterChip(
                    selected = selected,
                    onClick = { penColor = option },
                    leadingIcon = {
                      Box(
                        modifier =
                          Modifier.size(16.dp)
                            .clip(CircleShape)
                            .background(Color(option.argb))
                            .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                      )
                    },
                    label = { Text(stringResource(option.labelRes)) },
                    modifier = Modifier.testTag("sig_color_${option.name.lowercase()}"),
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = stringResource(R.string.signature_thickness_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SignatureThickness.entries.forEach { option ->
                  FilterChip(
                    selected = thickness == option,
                    onClick = { thickness = option },
                    label = { Text(stringResource(option.labelRes)) },
                    modifier = Modifier.testTag("sig_thickness_${option.name.lowercase()}"),
                  )
                }
              }
            }
          }
        }

        // Undo / Clear / Save buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
            },
            enabled = strokes.isNotEmpty(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("sig_undo_stroke_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.signature_undo_stroke), maxLines = 1)
          }
          OutlinedButton(
            onClick = {
              strokes.clear()
              activePoints.clear()
            },
            enabled = hasInk,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("sig_clear_button"),
          ) {
            Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.signature_clear), maxLines = 1)
          }
        }

        Button(
          onClick = {
            if (strokes.isNotEmpty() && canvasWidthPx > 0 && canvasHeightPx > 0) {
              val snapshot = strokes.toList()
              onSaveStrokes(snapshot, canvasWidthPx, canvasHeightPx)
              strokes.clear()
              activePoints.clear()
            }
          },
          enabled = strokes.isNotEmpty(),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sig_save_button"),
        ) {
          Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.signature_save_button),
            style = MaterialTheme.typography.titleMedium,
          )
        }

        // Saved signatures list (up to 10, most recent first)
        Text(
          text = stringResource(R.string.signature_saved_list_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(top = 6.dp),
        )

        if (savedSignatures.isEmpty()) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stringResource(R.string.signature_saved_list_empty),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(20.dp),
            )
          }
        } else {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            modifier = Modifier.fillMaxWidth().testTag("sig_saved_list"),
          ) {
            items(items = savedSignatures, key = { it.id }) { sig ->
              SavedSignatureCard(
                file = signatureFileProvider(sig.fileName),
                clickableForPlacement = documentTitle != null || canSignLatestDoc,
                onSelect = { onSelectSavedSignature(sig) },
                onDelete = { onDeleteSignatureRequest(sig) },
                tag = "saved_sig_${sig.id}",
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

@Composable
private fun SavedSignatureCard(
  file: File,
  clickableForPlacement: Boolean,
  onSelect: () -> Unit,
  onDelete: () -> Unit,
  tag: String,
) {
  val bitmap by produceState<Bitmap?>(initialValue = null, file.absolutePath, file.lastModified()) {
    value =
      withContext(Dispatchers.IO) {
        if (file.exists()) {
          try {
            BitmapFactory.decodeFile(file.absolutePath)
          } catch (_: Exception) {
            null
          }
        } else null
      }
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFFF8FAFC),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier =
      Modifier.width(156.dp)
        .height(92.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(enabled = clickableForPlacement, onClick = onSelect)
        .testTag(tag),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      bitmap?.let { bmp ->
        Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = stringResource(R.string.signature_item_cd),
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize().padding(12.dp),
        )
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.align(Alignment.TopEnd).testTag("${tag}_delete"),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
          modifier = Modifier.size(28.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = stringResource(R.string.signature_delete_cd),
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSignatureStroke(stroke: SignatureStroke) {
  if (stroke.points.isEmpty()) return
  val color = Color(stroke.colorArgb)
  if (stroke.points.size == 1) {
    val (px, py) = stroke.points.first()
    drawCircle(
      color = color,
      radius = (stroke.strokeWidthPx / 2f).coerceAtLeast(1.5f),
      center = Offset(px, py),
    )
    return
  }

  val path = Path()
  val (x0, y0) = stroke.points.first()
  path.moveTo(x0, y0)
  for (i in 1 until stroke.points.size) {
    val (px, py) = stroke.points[i - 1]
    val (cx, cy) = stroke.points[i]
    val midX = (px + cx) / 2f
    val midY = (py + cy) / 2f
    path.quadraticTo(px, py, midX, midY)
  }
  val (lx, ly) = stroke.points.last()
  path.lineTo(lx, ly)
  drawPath(
    path = path,
    color = color,
    style = Stroke(width = stroke.strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}
