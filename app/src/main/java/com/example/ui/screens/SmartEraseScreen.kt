package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.AutoFixOff
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import com.example.model.EraseStroke
import com.example.model.NormalizedPoint
import com.example.model.ScanFilter
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartEraseScreen(
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  snackbarHostState: SnackbarHostState,
  onCancel: () -> Unit,
  onApplyStrokes: (List<EraseStroke>) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  BackHandler(onBack = onCancel)

  val scope = rememberCoroutineScope()
  val emptyMaskError = stringResource(R.string.erase_empty_mask_error)
  val noChangeError = stringResource(R.string.erase_no_change_error)

  var baseBitmap by remember(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    mutableStateOf<Bitmap?>(null)
  }
  var isLoadingBase by remember(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    mutableStateOf(true)
  }
  var strokes by remember(pageFile.absolutePath) { mutableStateOf<List<EraseStroke>>(emptyList()) }
  var activePoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
  var brushWidthFraction by remember { mutableFloatStateOf(0.055f) }
  var erasedPreview by remember { mutableStateOf<Bitmap?>(null) }
  var isProcessing by remember { mutableStateOf(false) }

  val latestBrushWidth by rememberUpdatedState(brushWidthFraction)
  val latestIsPreview by rememberUpdatedState(erasedPreview != null)
  val latestIsProcessing by rememberUpdatedState(isProcessing)

  LaunchedEffect(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    isLoadingBase = true
    val loaded =
      withContext(Dispatchers.IO) {
        ImageProcessor.loadProcessedBitmap(
          file = pageFile,
          rotationDegrees = pageRotationDegrees,
          filter = effectiveFilter,
          maxDimension = 1400,
          useCache = false,
        )
      }
    baseBitmap = loaded
    isLoadingBase = false
  }

  DisposableEffect(Unit) {
    onDispose {
      val prev = erasedPreview
      if (prev != null && prev !== baseBitmap && !prev.isRecycled) {
        prev.recycle()
      }
      val base = baseBitmap
      if (base != null && !base.isRecycled) {
        base.recycle()
      }
    }
  }

  val clearPreviewBitmap: () -> Unit = {
    val prev = erasedPreview
    erasedPreview = null
    if (prev != null && prev !== baseBitmap && !prev.isRecycled) {
      prev.recycle()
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
            onClick = onCancel,
            modifier = Modifier.testTag("erase_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.erase_screen_title),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (erasedPreview == null) {
            // Paint controls: Brush size slider + Undo + Clear
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.erase_brush_size_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${(brushWidthFraction * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = brushWidthFraction,
              onValueChange = { brushWidthFraction = it },
              valueRange = 0.02f..0.14f,
              enabled = !isProcessing,
              colors =
                SliderDefaults.colors(
                  thumbColor = MaterialTheme.colorScheme.primary,
                  activeTrackColor = MaterialTheme.colorScheme.primary,
                ),
              modifier = Modifier.fillMaxWidth().testTag("erase_brush_slider"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  if (strokes.isNotEmpty()) strokes = strokes.dropLast(1)
                },
                enabled = strokes.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("erase_undo_button"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.erase_undo_stroke), maxLines = 1)
              }
              OutlinedButton(
                onClick = {
                  strokes = emptyList()
                  activePoints = emptyList()
                },
                enabled = strokes.isNotEmpty() && !isProcessing,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("erase_clear_button"),
              ) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.erase_clear_all), maxLines = 1)
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onCancel,
                enabled = !isProcessing,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(50.dp).testTag("erase_cancel_button"),
              ) {
                Text(stringResource(R.string.cancel))
              }
              Button(
                onClick = {
                  val base = baseBitmap ?: return@Button
                  if (strokes.isEmpty()) {
                    onShowMessage(emptyMaskError)
                    return@Button
                  }
                  isProcessing = true
                  scope.launch {
                    val result =
                      withContext(Dispatchers.Default) {
                        ImageProcessor.applySmartErase(base, strokes)
                      }
                    isProcessing = false
                    if (!result.changed) {
                      onShowMessage(noChangeError)
                    } else {
                      clearPreviewBitmap()
                      erasedPreview = result.bitmap
                    }
                  }
                },
                enabled = !isLoadingBase && !isProcessing && baseBitmap != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.3f).height(50.dp).testTag("erase_remove_button"),
              ) {
                Icon(Icons.Outlined.AutoFixOff, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.erase_remove_button))
              }
            }
          } else {
            // Preview mode controls: Edit again or Apply
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              FilledTonalButton(
                onClick = { clearPreviewBitmap() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(50.dp).testTag("erase_edit_again_button"),
              ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.erase_edit_again))
              }
              Button(
                onClick = { onApplyStrokes(strokes) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.3f).height(50.dp).testTag("erase_apply_button"),
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.erase_apply_button))
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Canvas area — forced LTR so touch coordinates align 1:1 with normalized bitmap coords
      BoxWithConstraints(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
      ) {
        val base = baseBitmap
        val displayBmp = erasedPreview ?: base
        if (isLoadingBase || base == null || displayBmp == null || displayBmp.isRecycled) {
          CircularProgressIndicator(modifier = Modifier.size(36.dp))
        } else {
          val imgAspect = (base.width.toFloat() / base.height.toFloat().coerceAtLeast(1f)).coerceAtLeast(0.1f)
          val maxW = maxWidth
          val maxH = maxHeight
          val boxAspect = if (maxH.value > 0f) maxW.value / maxH.value else 1f
          val fittedWidth = if (imgAspect > boxAspect) maxW else maxH * imgAspect
          val fittedHeight = if (imgAspect > boxAspect) maxW / imgAspect else maxH

          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
              modifier = Modifier.width(fittedWidth).height(fittedHeight),
            ) {
              Image(
                bitmap = displayBmp.asImageBitmap(),
                contentDescription = stringResource(R.string.erase_screen_title),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
              )

              if (erasedPreview == null) {
                val maskColor = Color(0x8819C396)
                Canvas(
                  modifier =
                    Modifier.fillMaxSize()
                      .testTag("erase_canvas")
                      .pointerInput(base.width, base.height) {
                        awaitEachGesture {
                          if (latestIsPreview || latestIsProcessing) return@awaitEachGesture
                          val down = awaitFirstDown(requireUnconsumed = false)
                          val wPx = size.width.toFloat().coerceAtLeast(1f)
                          val hPx = size.height.toFloat().coerceAtLeast(1f)
                          val points = mutableListOf(
                            NormalizedPoint(
                              x = (down.position.x / wPx).coerceIn(0f, 1f),
                              y = (down.position.y / hPx).coerceIn(0f, 1f),
                            )
                          )
                          activePoints = points.toList()
                          down.consume()

                          while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                              change.consume()
                              break
                            }
                            val nx = (change.position.x / wPx).coerceIn(0f, 1f)
                            val ny = (change.position.y / hPx).coerceIn(0f, 1f)
                            val last = points.last()
                            if (kotlin.math.abs(nx - last.x) > 0.002f || kotlin.math.abs(ny - last.y) > 0.002f) {
                              points.add(NormalizedPoint(nx, ny))
                              activePoints = points.toList()
                            }
                            change.consume()
                          }

                          if (points.isNotEmpty()) {
                            strokes = strokes + EraseStroke(points = points.toList(), brushWidthFraction = latestBrushWidth)
                          }
                          activePoints = emptyList()
                        }
                      },
                ) {
                  val refDim = min(size.width, size.height)
                  strokes.forEach { stroke ->
                    val widthPx = (stroke.brushWidthFraction * refDim).coerceAtLeast(4f)
                    if (stroke.points.size == 1) {
                      val p = stroke.points.first()
                      drawCircle(
                        color = maskColor,
                        radius = widthPx / 2f,
                        center = Offset(p.x * size.width, p.y * size.height),
                      )
                    } else if (stroke.points.size > 1) {
                      val path = Path()
                      stroke.points.forEachIndexed { idx, p ->
                        val px = p.x * size.width
                        val py = p.y * size.height
                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                      }
                      drawPath(
                        path = path,
                        color = maskColor,
                        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                      )
                    }
                  }

                  if (activePoints.isNotEmpty()) {
                    val widthPx = (brushWidthFraction * refDim).coerceAtLeast(4f)
                    if (activePoints.size == 1) {
                      val p = activePoints.first()
                      drawCircle(
                        color = maskColor,
                        radius = widthPx / 2f,
                        center = Offset(p.x * size.width, p.y * size.height),
                      )
                    } else {
                      val path = Path()
                      activePoints.forEachIndexed { idx, p ->
                        val px = p.x * size.width
                        val py = p.y * size.height
                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                      }
                      drawPath(
                        path = path,
                        color = maskColor,
                        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                      )
                    }
                  }
                }
              }

              if (isProcessing) {
                Box(
                  modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                  ) {
                    Column(
                      modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                      Text(
                        text = stringResource(R.string.erase_processing_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Honest wording banner under canvas
      Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = stringResource(R.string.erase_honest_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }
  }
}
