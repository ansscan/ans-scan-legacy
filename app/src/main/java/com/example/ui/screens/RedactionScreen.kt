package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import com.example.model.RedactionBox
import com.example.model.ScanFilter
import java.io.File
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class DragMode { NONE, DRAW_NEW, MOVE_SELECTED, RESIZE_BR, RESIZE_TL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedactionScreen(
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  onBack: () -> Unit,
  onSaveCopy: (List<RedactionBox>) -> Unit,
  onExportPdf: (List<RedactionBox>) -> Unit,
) {
  BackHandler(onBack = onBack)

  val pageBitmap by produceState<Bitmap?>(
    initialValue = null,
    pageFile.absolutePath,
    pageFile.lastModified(),
    pageRotationDegrees,
    effectiveFilter,
  ) {
    value =
      withContext(Dispatchers.IO) {
        ImageProcessor.loadProcessedBitmap(
          file = pageFile,
          rotationDegrees = pageRotationDegrees,
          filter = effectiveFilter,
          maxDimension = 1800,
          useCache = false,
        )
      }
  }

  val boxes = remember { mutableStateListOf<RedactionBox>() }
  var selectedBoxId by remember { mutableStateOf<String?>(null) }
  var draftBox by remember { mutableStateOf<RedactionBox?>(null) }
  var dragMode by remember { mutableStateOf(DragMode.NONE) }
  var dragStartPoint by remember { mutableStateOf(Offset.Zero) }
  var containerSize by remember { mutableStateOf(IntSize.Zero) }

  val fitRect =
    remember(pageBitmap, containerSize) {
      val bmp = pageBitmap
      if (bmp == null || containerSize.width <= 0 || containerSize.height <= 0) {
        Rect.Zero
      } else {
        val cw = containerSize.width.toFloat()
        val ch = containerSize.height.toFloat()
        val scale = min(cw / bmp.width.toFloat(), ch / bmp.height.toFloat())
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val left = (cw - dw) / 2f
        val top = (ch - dh) / 2f
        Rect(left, top, left + dw, top + dh)
      }
    }

  fun toNorm(pt: Offset): Offset {
    if (fitRect.width <= 0f || fitRect.height <= 0f) return Offset.Zero
    return Offset(
      x = ((pt.x - fitRect.left) / fitRect.width).coerceIn(0f, 1f),
      y = ((pt.y - fitRect.top) / fitRect.height).coerceIn(0f, 1f),
    )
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
          IconButton(onClick = onBack, modifier = Modifier.testTag("redaction_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
          }
        },
        title = {
          Column {
            Text(stringResource(R.string.redaction_screen_title), style = MaterialTheme.typography.titleLarge)
            if (boxes.isNotEmpty()) {
              Text(
                text = stringResource(R.string.redaction_boxes_count, boxes.size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        },
        actions = {
          IconButton(
            onClick = {
              if (boxes.isNotEmpty()) {
                val removed = boxes.removeAt(boxes.lastIndex)
                if (selectedBoxId == removed.id) selectedBoxId = null
              }
            },
            enabled = boxes.isNotEmpty(),
            modifier = Modifier.testTag("redaction_undo_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.redaction_undo_box))
          }
          if (boxes.isNotEmpty()) {
            TextButton(
              onClick = {
                boxes.clear()
                selectedBoxId = null
              },
              modifier = Modifier.testTag("redaction_clear_all_button"),
            ) {
              Text(stringResource(R.string.redaction_clear_all))
            }
          }
        },
      )
    },
    bottomBar = {
      Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.redaction_honest_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
          )
          if (selectedBoxId != null) {
            OutlinedButton(
              onClick = {
                boxes.removeAll { it.id == selectedBoxId }
                selectedBoxId = null
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("redaction_delete_selected_button"),
            ) {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.redaction_delete_box))
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            FilledTonalButton(
              onClick = { onExportPdf(boxes.toList()) },
              enabled = boxes.isNotEmpty(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("redaction_export_pdf_button"),
            ) {
              Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.redaction_export_pdf_button), maxLines = 1)
            }
            Button(
              onClick = { onSaveCopy(boxes.toList()) },
              enabled = boxes.isNotEmpty(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("redaction_save_copy_button"),
            ) {
              Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.redaction_save_copy_button), maxLines = 1)
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      Surface(color = Color(0xFF1A1D21), modifier = Modifier.fillMaxWidth()) {
        Text(
          text = stringResource(R.string.redaction_hint),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        )
      }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .padding(12.dp)
            .clipToBounds()
            .onSizeChanged { containerSize = it }
            .pointerInput(fitRect) {
              if (fitRect.width <= 0f || fitRect.height <= 0f) return@pointerInput
              detectTapGestures { pos ->
                val n = toNorm(pos)
                val hit =
                  boxes.lastOrNull { b ->
                    n.x in b.left..b.right && n.y in b.top..b.bottom
                  }
                selectedBoxId = hit?.id
              }
            }
            .pointerInput(fitRect) {
              if (fitRect.width <= 0f || fitRect.height <= 0f) return@pointerInput
              detectDragGestures(
                onDragStart = { startPos ->
                  val n = toNorm(startPos)
                  dragStartPoint = n
                  val sel = boxes.firstOrNull { it.id == selectedBoxId }
                  val handleRadiusPx = 30.dp.toPx()
                  if (sel != null) {
                    val brPx = Offset(fitRect.left + sel.right * fitRect.width, fitRect.top + sel.bottom * fitRect.height)
                    val tlPx = Offset(fitRect.left + sel.left * fitRect.width, fitRect.top + sel.top * fitRect.height)
                    when {
                      hypot(startPos.x - brPx.x, startPos.y - brPx.y) <= handleRadiusPx -> {
                        dragMode = DragMode.RESIZE_BR
                        return@detectDragGestures
                      }
                      hypot(startPos.x - tlPx.x, startPos.y - tlPx.y) <= handleRadiusPx -> {
                        dragMode = DragMode.RESIZE_TL
                        return@detectDragGestures
                      }
                      n.x in sel.left..sel.right && n.y in sel.top..sel.bottom -> {
                        dragMode = DragMode.MOVE_SELECTED
                        return@detectDragGestures
                      }
                    }
                  }
                  val hit = boxes.lastOrNull { b -> n.x in b.left..b.right && n.y in b.top..b.bottom }
                  if (hit != null) {
                    selectedBoxId = hit.id
                    dragMode = DragMode.MOVE_SELECTED
                  } else {
                    selectedBoxId = null
                    dragMode = DragMode.DRAW_NEW
                    draftBox = RedactionBox(id = UUID.randomUUID().toString(), left = n.x, top = n.y, right = n.x, bottom = n.y)
                  }
                },
                onDrag = { change, dragAmount ->
                  change.consume()
                  val curNorm = toNorm(change.position)
                  val dx = dragAmount.x / fitRect.width
                  val dy = dragAmount.y / fitRect.height
                  when (dragMode) {
                    DragMode.DRAW_NEW -> {
                      val base = draftBox ?: return@detectDragGestures
                      draftBox = base.copy(right = curNorm.x, bottom = curNorm.y)
                    }
                    DragMode.MOVE_SELECTED -> {
                      val idx = boxes.indexOfFirst { it.id == selectedBoxId }
                      if (idx >= 0) {
                        val b = boxes[idx]
                        val w = b.width
                        val h = b.height
                        val nl = (b.left + dx).coerceIn(0f, 1f - w)
                        val nt = (b.top + dy).coerceIn(0f, 1f - h)
                        boxes[idx] = b.copy(left = nl, top = nt, right = nl + w, bottom = nt + h)
                      }
                    }
                    DragMode.RESIZE_BR -> {
                      val idx = boxes.indexOfFirst { it.id == selectedBoxId }
                      if (idx >= 0) {
                        val b = boxes[idx]
                        boxes[idx] =
                          b.copy(
                            right = curNorm.x.coerceIn(b.left + 0.03f, 1f),
                            bottom = curNorm.y.coerceIn(b.top + 0.02f, 1f),
                          )
                      }
                    }
                    DragMode.RESIZE_TL -> {
                      val idx = boxes.indexOfFirst { it.id == selectedBoxId }
                      if (idx >= 0) {
                        val b = boxes[idx]
                        boxes[idx] =
                          b.copy(
                            left = curNorm.x.coerceIn(0f, b.right - 0.03f),
                            top = curNorm.y.coerceIn(0f, b.bottom - 0.02f),
                          )
                      }
                    }
                    DragMode.NONE -> Unit
                  }
                },
                onDragEnd = {
                  if (dragMode == DragMode.DRAW_NEW) {
                    val finished = draftBox?.normalized()
                    if (finished != null && finished.width >= 0.025f && finished.height >= 0.018f) {
                      boxes.add(finished)
                      selectedBoxId = finished.id
                    }
                    draftBox = null
                  }
                  dragMode = DragMode.NONE
                },
                onDragCancel = {
                  draftBox = null
                  dragMode = DragMode.NONE
                },
              )
            }
            .testTag("redaction_canvas_stage"),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = pageBitmap
        if (bmp == null) {
          CircularProgressIndicator()
        } else {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
          )
          if (fitRect.width > 0f && fitRect.height > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val accent = Color(0xFF19C396)
              val drawList = if (draftBox != null) boxes + listOfNotNull(draftBox?.normalized()) else boxes
              drawList.forEach { box ->
                val l = fitRect.left + box.left * fitRect.width
                val t = fitRect.top + box.top * fitRect.height
                val w = (box.right - box.left) * fitRect.width
                val h = (box.bottom - box.top) * fitRect.height
                drawRect(color = Color.Black, topLeft = Offset(l, t), size = Size(w, h))
                if (box.id == selectedBoxId) {
                  drawRect(
                    color = accent,
                    topLeft = Offset(l, t),
                    size = Size(w, h),
                    style = Stroke(width = 2.5.dp.toPx()),
                  )
                  val hr = 9.dp.toPx()
                  drawCircle(color = accent, radius = hr, center = Offset(l, t))
                  drawCircle(color = accent, radius = hr, center = Offset(l + w, t + h))
                }
              }
            }
          }
        }
      }
    }
  }
}
