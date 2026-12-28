package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import com.example.model.CropQuad
import com.example.model.NormalizedPoint
import com.example.model.ScanFilter
import com.example.model.ScannedPage
import java.io.File
import kotlin.math.hypot
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropScreen(
  page: ScannedPage,
  pageFile: File,
  onBackClick: () -> Unit,
  onRestoreOriginalRequest: () -> Unit,
  onApplyCrop: (quad: CropQuad, rotationDegrees: Int) -> Unit,
) {
  BackHandler(onBack = onBackClick)

  var rotationDegrees by remember(page.id) { mutableIntStateOf(page.rotationDegrees) }
  var quad by remember(page.id) { mutableStateOf(CropQuad.FULL_FRAME) }
  var showPreview by remember(page.id) { mutableStateOf(false) }

  // Load source bitmap rotated by current rotationDegrees (unfiltered so edge alignment is clearest)
  val sourceBitmap by
    produceState<Bitmap?>(initialValue = null, key1 = pageFile.absolutePath, key2 = rotationDegrees) {
      value =
        withContext(Dispatchers.IO) {
          ImageProcessor.loadProcessedBitmap(
            file = pageFile,
            rotationDegrees = rotationDegrees,
            filter = ScanFilter.ORIGINAL,
            maxDimension = 1600,
            useCache = true,
          )
        }
    }

  // Compute live real perspective-warped preview bitmap whenever Preview mode is toggled on
  var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var isWarpingPreview by remember { mutableStateOf(false) }
  var previewInvalidQuad by remember { mutableStateOf(false) }

  LaunchedEffect(showPreview, sourceBitmap, quad) {
    if (showPreview) {
      val src = sourceBitmap ?: return@LaunchedEffect
      isWarpingPreview = true
      previewInvalidQuad = false
      val warped =
        withContext(Dispatchers.IO) {
          ImageProcessor.warpPerspective(src, quad, maxOutputDim = 1400)
        }
      previewBitmap = warped
      previewInvalidQuad = warped == null
      isWarpingPreview = false
    } else {
      previewBitmap = null
      previewInvalidQuad = false
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = Color(0xFF0F172A),
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF172033),
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
          ),
        navigationIcon = {
          IconButton(onClick = onBackClick, modifier = Modifier.testTag("crop_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.crop_title),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        actions = {
          if (page.hasOriginalBackup) {
            TextButton(
              onClick = onRestoreOriginalRequest,
              contentPadding = PaddingValues(horizontal = 10.dp),
              modifier = Modifier.testTag("crop_restore_original_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Restore,
                contentDescription = null,
                tint = Color(0xFF93C5FD),
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = stringResource(R.string.crop_restore_original),
                color = Color(0xFF93C5FD),
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        },
      )
    },
    bottomBar = {
      Surface(color = Color(0xFF172033), contentColor = Color.White) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
          HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CropBottomButton(
              icon = {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                  contentDescription = null,
                  modifier = Modifier.size(22.dp),
                )
              },
              label = stringResource(R.string.crop_rotate_90),
              onClick = {
                rotationDegrees = ImageProcessor.normalizeRotation(rotationDegrees + 90)
                quad = CropQuad.FULL_FRAME
                showPreview = false
              },
              tag = "crop_rotate_button",
            )
            CropBottomButton(
              icon = {
                Icon(
                  imageVector = Icons.Outlined.RestartAlt,
                  contentDescription = null,
                  modifier = Modifier.size(22.dp),
                )
              },
              label = stringResource(R.string.crop_reset),
              onClick = {
                quad = CropQuad.FULL_FRAME
                showPreview = false
              },
              tag = "crop_reset_button",
            )
            CropBottomButton(
              icon = {
                Icon(
                  imageVector = if (showPreview) Icons.Outlined.Tune else Icons.Outlined.Preview,
                  contentDescription = null,
                  modifier = Modifier.size(22.dp),
                )
              },
              label =
                stringResource(
                  if (showPreview) R.string.crop_edit_corners else R.string.crop_preview
                ),
              highlighted = showPreview,
              onClick = { showPreview = !showPreview },
              tag = "crop_preview_toggle",
            )
            Button(
              onClick = { onApplyCrop(quad, rotationDegrees) },
              enabled = sourceBitmap != null && !isWarpingPreview && !previewInvalidQuad,
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
              modifier = Modifier.height(48.dp).testTag("crop_done_button"),
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.crop_done),
                style = MaterialTheme.typography.titleSmall,
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(Color(0xFF0F172A)),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text =
          if (previewInvalidQuad) stringResource(R.string.crop_invalid_quad)
          else stringResource(R.string.crop_hint),
        style = MaterialTheme.typography.bodySmall,
        color = if (previewInvalidQuad) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.78f),
        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp, start = 16.dp, end = 16.dp),
      )

      Box(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = sourceBitmap
        if (bmp == null) {
          CircularProgressIndicator(color = Color(0xFF7FA8FF))
        } else if (showPreview) {
          if (isWarpingPreview) {
            CircularProgressIndicator(color = Color(0xFF7FA8FF))
          } else if (previewBitmap != null) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.White,
              shadowElevation = 6.dp,
              modifier = Modifier.fillMaxSize(),
            ) {
              Image(
                bitmap = previewBitmap!!.asImageBitmap(),
                contentDescription = stringResource(R.string.crop_preview),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(6.dp).testTag("crop_preview_image"),
              )
            }
          } else {
            Text(
              text = stringResource(R.string.crop_invalid_quad),
              color = Color(0xFFFF8A80),
              style = MaterialTheme.typography.titleMedium,
            )
          }
        } else {
          // Force LTR inside interactive geometry canvas so corner coordinates align 1:1 with touch pixels
          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            InteractiveQuadCropCanvas(
              bitmap = bmp,
              quad = quad,
              onQuadChange = { quad = it },
              modifier = Modifier.fillMaxSize().testTag("crop_interactive_canvas"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun InteractiveQuadCropCanvas(
  bitmap: Bitmap,
  quad: CropQuad,
  onQuadChange: (CropQuad) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val grabRadiusPx = with(density) { 46.dp.toPx() }
  val handleOuterPx = with(density) { 14.dp.toPx() }
  val handleInnerPx = with(density) { 8.dp.toPx() }
  val lineStrokePx = with(density) { 2.5.dp.toPx() }
  val gridStrokePx = with(density) { 1.dp.toPx() }
  val primaryColor = MaterialTheme.colorScheme.primary

  BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
    val containerW = constraints.maxWidth.toFloat()
    val containerH = constraints.maxHeight.toFloat()
    val bmpW = bitmap.width.toFloat().coerceAtLeast(1f)
    val bmpH = bitmap.height.toFloat().coerceAtLeast(1f)

    val fitScale = min(containerW / bmpW, containerH / bmpH)
    val drawW = bmpW * fitScale
    val drawH = bmpH * fitScale
    val leftOffset = (containerW - drawW) / 2f
    val topOffset = (containerH - drawH) / 2f

    var activeCorner by remember { mutableIntStateOf(-1) }
    var currentQuad by remember { mutableStateOf(quad) }
    LaunchedEffect(quad) { currentQuad = quad }

    fun toScreen(pt: NormalizedPoint): Offset =
      Offset(leftOffset + pt.x * drawW, topOffset + pt.y * drawH)

    fun toNormalized(pos: Offset): NormalizedPoint =
      NormalizedPoint(
        x = ((pos.x - leftOffset) / drawW).coerceIn(0f, 1f),
        y = ((pos.y - topOffset) / drawH).coerceIn(0f, 1f),
      )

    Image(
      bitmap = bitmap.asImageBitmap(),
      contentDescription = null,
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )

    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .pointerInput(drawW, drawH, leftOffset, topOffset) {
            detectDragGestures(
              onDragStart = { startOffset ->
                val corners = currentQuad.asList().map { toScreen(it) }
                var bestIdx = -1
                var bestDist = grabRadiusPx
                corners.forEachIndexed { idx, c ->
                  val d = hypot((startOffset.x - c.x).toDouble(), (startOffset.y - c.y).toDouble()).toFloat()
                  if (d <= bestDist) {
                    bestDist = d
                    bestIdx = idx
                  }
                }
                activeCorner = bestIdx
              },
              onDrag = { change, _ ->
                if (activeCorner in 0..3) {
                  change.consume()
                  val updated = currentQuad.withCorner(activeCorner, toNormalized(change.position))
                  currentQuad = updated
                  onQuadChange(updated)
                }
              },
              onDragEnd = { activeCorner = -1 },
              onDragCancel = { activeCorner = -1 },
            )
          },
    ) {
      val tl = toScreen(currentQuad.topLeft)
      val tr = toScreen(currentQuad.topRight)
      val br = toScreen(currentQuad.bottomRight)
      val bl = toScreen(currentQuad.bottomLeft)

      // Darken area outside the selected quadrilateral using an even-odd cutout
      val scrimPath =
        Path().apply {
          fillType = PathFillType.EvenOdd
          moveTo(leftOffset, topOffset)
          lineTo(leftOffset + drawW, topOffset)
          lineTo(leftOffset + drawW, topOffset + drawH)
          lineTo(leftOffset, topOffset + drawH)
          close()
          moveTo(tl.x, tl.y)
          lineTo(tr.x, tr.y)
          lineTo(br.x, br.y)
          lineTo(bl.x, bl.y)
          close()
        }
      drawPath(scrimPath, color = Color.Black.copy(alpha = 0.52f))

      // Subtle rule-of-thirds perspective guide grid
      for (t in listOf(1f / 3f, 2f / 3f)) {
        val topMid = Offset(tl.x + (tr.x - tl.x) * t, tl.y + (tr.y - tl.y) * t)
        val botMid = Offset(bl.x + (br.x - bl.x) * t, bl.y + (br.y - bl.y) * t)
        drawLine(Color.White.copy(alpha = 0.35f), topMid, botMid, strokeWidth = gridStrokePx)

        val leftMid = Offset(tl.x + (bl.x - tl.x) * t, tl.y + (bl.y - tl.y) * t)
        val rightMid = Offset(tr.x + (br.x - tr.x) * t, tr.y + (br.y - tr.y) * t)
        drawLine(Color.White.copy(alpha = 0.35f), leftMid, rightMid, strokeWidth = gridStrokePx)
      }

      // Quadrilateral border
      val borderPath =
        Path().apply {
          moveTo(tl.x, tl.y)
          lineTo(tr.x, tr.y)
          lineTo(br.x, br.y)
          lineTo(bl.x, bl.y)
          close()
        }
      drawPath(
        path = borderPath,
        color = Color(0xFF60A5FA),
        style = Stroke(width = lineStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )

      // Four draggable corner handles
      listOf(tl, tr, br, bl).forEachIndexed { idx, pt ->
        val isActive = idx == activeCorner
        drawCircle(
          color = Color.White,
          radius = if (isActive) handleOuterPx * 1.25f else handleOuterPx,
          center = pt,
        )
        drawCircle(
          color = if (isActive) primaryColor else Color(0xFF2563EB),
          radius = if (isActive) handleInnerPx * 1.25f else handleInnerPx,
          center = pt,
        )
      }
    }
  }
}

@Composable
private fun CropBottomButton(
  icon: @Composable () -> Unit,
  label: String,
  highlighted: Boolean = false,
  onClick: () -> Unit,
  tag: String,
) {
  val color = if (highlighted) Color(0xFF7FA8FF) else Color.White
  Surface(
    onClick = onClick,
    color = if (highlighted) Color(0xFF24344F) else Color.Transparent,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.testTag(tag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      CompositionLocalProvider(LocalContentColor provides color) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
      )
    }
  }
}
