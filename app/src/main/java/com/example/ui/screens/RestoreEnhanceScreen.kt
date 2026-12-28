package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.RestartAlt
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import com.example.model.RestoreEnhanceParams
import com.example.model.ScanFilter
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestoreEnhanceScreen(
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  snackbarHostState: SnackbarHostState,
  onCancel: () -> Unit,
  onApply: (RestoreEnhanceParams) -> Unit,
  onNoChangeNotice: () -> Unit,
) {
  BackHandler(onBack = onCancel)

  var baseBitmap by remember(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    mutableStateOf<Bitmap?>(null)
  }
  var isLoadingBase by remember(pageFile.absolutePath, pageRotationDegrees, effectiveFilter) {
    mutableStateOf(true)
  }
  var params by remember(pageFile.absolutePath) { mutableStateOf(RestoreEnhanceParams.ZERO) }
  var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var previewChanged by remember { mutableStateOf(false) }
  var isPreviewUpdating by remember { mutableStateOf(false) }

  // Load downscaled working copy (~1400 px) off main thread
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
    previewBitmap = loaded
    previewChanged = false
    isLoadingBase = false
  }

  // Debounced real pixel preview on Dispatchers.Default
  LaunchedEffect(baseBitmap, params) {
    val base = baseBitmap ?: return@LaunchedEffect
    if (params.isZero) {
      isPreviewUpdating = false
      previewChanged = false
      val prev = previewBitmap
      previewBitmap = base
      if (prev != null && prev !== base && !prev.isRecycled) {
        prev.recycle()
      }
      return@LaunchedEffect
    }
    isPreviewUpdating = true
    delay(220)
    val result =
      withContext(Dispatchers.Default) {
        ImageProcessor.applyRestoreEnhance(base, params)
      }
    val prev = previewBitmap
    previewBitmap = result.bitmap
    previewChanged = result.changed
    isPreviewUpdating = false
    if (prev != null && prev !== base && prev !== result.bitmap && !prev.isRecycled) {
      prev.recycle()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      val base = baseBitmap
      val prev = previewBitmap
      if (prev != null && prev !== base && !prev.isRecycled) {
        prev.recycle()
      }
      if (base != null && !base.isRecycled) {
        base.recycle()
      }
    }
  }

  val displayBitmap = previewBitmap ?: baseBitmap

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
            modifier = Modifier.testTag("restore_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.restore_screen_title),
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
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onCancel,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("restore_cancel_button"),
            ) {
              Text(stringResource(R.string.cancel))
            }
            Button(
              onClick = {
                if (params.isZero || !previewChanged) {
                  onNoChangeNotice()
                } else {
                  onApply(params)
                }
              },
              enabled = !isLoadingBase && !isPreviewUpdating && baseBitmap != null,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1.3f).height(50.dp).testTag("restore_apply_button"),
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(19.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.restore_apply_button))
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Preview image area
      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (isLoadingBase) {
          CircularProgressIndicator(modifier = Modifier.size(36.dp))
        } else if (displayBitmap != null && !displayBitmap.isRecycled) {
          Image(
            bitmap = displayBitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.restore_screen_title),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().testTag("restore_preview_image"),
          )
        }

        if (isPreviewUpdating && !isLoadingBase) {
          Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.72f),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = stringResource(R.string.restore_preview_updating),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
              )
            }
          }
        }
      }

      // Sliders card
      Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          RestoreSliderRow(
            label = stringResource(R.string.restore_sharpen_label),
            value = params.sharpen,
            onValueChange = { params = params.copy(sharpen = it) },
            tag = "restore_sharpen_slider",
          )
          RestoreSliderRow(
            label = stringResource(R.string.restore_denoise_label),
            value = params.denoise,
            onValueChange = { params = params.copy(denoise = it) },
            tag = "restore_denoise_slider",
          )
          RestoreSliderRow(
            label = stringResource(R.string.restore_contrast_label),
            value = params.contrast,
            onValueChange = { params = params.copy(contrast = it) },
            tag = "restore_contrast_slider",
          )

          Spacer(modifier = Modifier.height(2.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            FilledTonalButton(
              onClick = { params = RestoreEnhanceParams.AUTO_DOCUMENT },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("restore_auto_button"),
            ) {
              Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.restore_auto_button), maxLines = 1)
            }
            OutlinedButton(
              onClick = { params = RestoreEnhanceParams.ZERO },
              enabled = !params.isZero,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("restore_reset_button"),
            ) {
              Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.restore_reset_button), maxLines = 1)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RestoreSliderRow(
  label: String,
  value: Int,
  onValueChange: (Int) -> Unit,
  tag: String,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
      ) {
        Text(
          text = value.toString(),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
    }
    Slider(
      value = value.toFloat(),
      onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 100)) },
      valueRange = 0f..100f,
      colors =
        SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
        ),
      modifier = Modifier.fillMaxWidth().testTag(tag),
    )
  }
}
