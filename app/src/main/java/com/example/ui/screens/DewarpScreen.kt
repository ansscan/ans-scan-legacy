package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoFixOff
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import com.example.data.PageDewarpEngine
import com.example.model.ScanFilter
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DewarpScreen(
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  snackbarHostState: SnackbarHostState,
  isBusy: Boolean,
  onCancel: () -> Unit,
  onApplyDewarp: (PageDewarpEngine.DewarpCurve, Float) -> Unit,
  onZeroStrengthNotice: () -> Unit,
) {
  BackHandler(onBack = onCancel)

  var baseBitmap by remember(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    mutableStateOf<Bitmap?>(null)
  }
  var estimateResult by remember(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    mutableStateOf<PageDewarpEngine.DewarpEstimateResult?>(null)
  }
  var isAnalyzing by remember(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    mutableStateOf(true)
  }
  var previewAfter by remember { mutableStateOf(true) }
  var showDetectedLines by remember { mutableStateOf(true) }
  var strength by remember { mutableFloatStateOf(1.0f) }
  var dewarpedPreview by remember { mutableStateOf<Bitmap?>(null) }
  var isUpdatingPreview by remember { mutableStateOf(false) }

  // Load downscaled working image and run real text-line curvature analysis
  LaunchedEffect(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    isAnalyzing = true
    estimateResult = null
    val loaded =
      withContext(Dispatchers.IO) {
        ImageProcessor.loadProcessedBitmap(
          file = pageFile,
          rotationDegrees = pageRotationDegrees,
          filter = effectiveFilter,
          maxDimension = 1350,
          useCache = false,
        )
      }
    baseBitmap = loaded
    if (loaded != null) {
      val est =
        withContext(Dispatchers.Default) {
          PageDewarpEngine.estimateCurve(loaded)
        }
      estimateResult = est
    } else {
      estimateResult = PageDewarpEngine.DewarpEstimateResult.Unreliable(
        PageDewarpEngine.UnreliableReason.IMAGE_TOO_SMALL
      )
    }
    isAnalyzing = false
  }

  val activeCurve = (estimateResult as? PageDewarpEngine.DewarpEstimateResult.CurveReady)?.curve

  // Debounced bilinear preview update when strength changes
  LaunchedEffect(baseBitmap, activeCurve, strength) {
    val base = baseBitmap ?: return@LaunchedEffect
    val curve = activeCurve ?: return@LaunchedEffect
    if (strength <= 0.01f) {
      val old = dewarpedPreview
      dewarpedPreview = base
      isUpdatingPreview = false
      if (old != null && old !== base && !old.isRecycled) old.recycle()
      return@LaunchedEffect
    }
    isUpdatingPreview = true
    delay(180)
    val result =
      withContext(Dispatchers.Default) {
        PageDewarpEngine.applyDewarp(base, curve, strength)
      }
    val old = dewarpedPreview
    dewarpedPreview = result
    isUpdatingPreview = false
    if (old != null && old !== base && old !== result && !old.isRecycled) old.recycle()
  }

  DisposableEffect(Unit) {
    onDispose {
      val base = baseBitmap
      val prev = dewarpedPreview
      if (prev != null && prev !== base && !prev.isRecycled) prev.recycle()
      if (base != null && !base.isRecycled) base.recycle()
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
            modifier = Modifier.testTag("dewarp_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.tool_dewarp_title),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
      )
    },
    bottomBar = {
      Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(50.dp).testTag("dewarp_cancel_button"),
          ) {
            Text(stringResource(if (activeCurve != null) R.string.cancel else R.string.close))
          }
          if (activeCurve != null) {
            Button(
              onClick = {
                if (strength <= 0.01f) {
                  onZeroStrengthNotice()
                } else {
                  onApplyDewarp(activeCurve, strength)
                }
              },
              enabled = !isBusy && !isAnalyzing,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1.4f).height(50.dp).testTag("dewarp_apply_button"),
            ) {
              if (isBusy) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              } else {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              }
              Spacer(Modifier.width(6.dp))
              Text(stringResource(if (isBusy) R.string.dewarp_applying else R.string.dewarp_apply_button))
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (isAnalyzing) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth().testTag("dewarp_analyzing_card"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            CircularProgressIndicator()
            Text(
              text = stringResource(R.string.dewarp_analyzing),
              style = MaterialTheme.typography.titleMedium,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        when (val est = estimateResult) {
          is PageDewarpEngine.DewarpEstimateResult.CurveReady -> {
            val curve = est.curve
            val pctStr = String.format(Locale.US, "%.1f", curve.maxDeflectionFraction * 100f)

            // Meta pill
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              modifier = Modifier.fillMaxWidth().testTag("dewarp_meta_banner"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Straighten,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = stringResource(R.string.dewarp_meta_format, curve.detectedLineCount, pctStr),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }

            // Before / After toggle
            SingleChoiceSegmentedButtonRow(
              modifier = Modifier.fillMaxWidth().testTag("dewarp_compare_toggle"),
            ) {
              SegmentedButton(
                selected = !previewAfter,
                onClick = { previewAfter = false },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("dewarp_before_button"),
              ) {
                Text(stringResource(R.string.dewarp_preview_before))
              }
              SegmentedButton(
                selected = previewAfter,
                onClick = { previewAfter = true },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("dewarp_after_button"),
              ) {
                Text(stringResource(R.string.dewarp_preview_after))
              }
            }

            // Image preview box with optional detected text-line baseline overlay on "قبل"
            val shown = if (previewAfter) (dewarpedPreview ?: baseBitmap) else baseBitmap
            val aspect =
              if (shown != null && shown.height > 0) {
                (shown.width.toFloat() / shown.height.toFloat()).coerceIn(0.55f, 1.8f)
              } else 0.75f

            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color(0xFF141619),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth().aspectRatio(aspect),
            ) {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (shown != null) {
                  Image(
                    bitmap = shown.asImageBitmap(),
                    contentDescription = stringResource(R.string.tool_dewarp_title),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().testTag("dewarp_preview_image"),
                  )
                  if (!previewAfter && showDetectedLines) {
                    val accent = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                      curve.sampledPolylines.forEach { pts ->
                        if (pts.size < 2) return@forEach
                        val path = Path()
                        pts.forEachIndexed { idx, (nx, ny) ->
                          val p = Offset(nx * size.width, ny * size.height)
                          if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                        }
                        drawPath(path, color = accent.copy(alpha = 0.85f), style = Stroke(width = 3f))
                      }
                    }
                  }
                }
                if (isUpdatingPreview && previewAfter) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                  ) {
                    Box(modifier = Modifier.padding(14.dp)) {
                      CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    }
                  }
                }
              }
            }

            if (!previewAfter) {
              FilterChip(
                selected = showDetectedLines,
                onClick = { showDetectedLines = !showDetectedLines },
                label = { Text(stringResource(R.string.dewarp_show_lines_label)) },
                modifier = Modifier.height(48.dp).testTag("dewarp_show_lines_chip"),
              )
            }

            // Strength slider
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = stringResource(R.string.dewarp_strength_label, (strength * 100f).roundToInt()),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.testTag("dewarp_strength_value"),
                )
                Slider(
                  value = strength,
                  onValueChange = { strength = it },
                  valueRange = 0f..1.5f,
                  modifier = Modifier.fillMaxWidth().testTag("dewarp_strength_slider"),
                )
              }
            }
          }

          PageDewarpEngine.DewarpEstimateResult.AlreadyFlat -> {
            HonestDewarpStatusCard(
              title = stringResource(R.string.dewarp_already_flat_title),
              description = stringResource(R.string.dewarp_already_flat_desc),
              tag = "dewarp_already_flat_card",
            )
          }

          is PageDewarpEngine.DewarpEstimateResult.Unreliable -> {
            val descRes =
              when (est.reasonCode) {
                PageDewarpEngine.UnreliableReason.IMAGE_TOO_SMALL -> R.string.dewarp_unreliable_desc_small
                PageDewarpEngine.UnreliableReason.TOO_FEW_TEXT_LINES -> R.string.dewarp_unreliable_desc_lines
                PageDewarpEngine.UnreliableReason.NOISY_CURVATURE -> R.string.dewarp_unreliable_desc_noisy
              }
            HonestDewarpStatusCard(
              title = stringResource(R.string.dewarp_unreliable_title),
              description = stringResource(descRes),
              tag = "dewarp_unreliable_card",
            )
          }

          null -> Unit
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun HonestDewarpStatusCard(
  title: String,
  description: String,
  tag: String,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag(tag),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.AutoFixOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}
