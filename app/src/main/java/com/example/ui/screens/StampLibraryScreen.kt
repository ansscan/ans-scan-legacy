package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import com.example.data.TextStampRenderer
import com.example.model.SavedTextStamp
import com.example.model.ScanFilter
import com.example.model.TextStampColor
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampLibraryScreen(
  stamps: List<SavedTextStamp>,
  hasTargetPage: Boolean,
  onBack: () -> Unit,
  onCreateStamp: (name: String, text: String, color: TextStampColor) -> Unit,
  onDeleteStamp: (String) -> Unit,
  onUseStamp: (SavedTextStamp) -> Unit,
) {
  BackHandler(onBack = onBack)
  var showCreateDialog by remember { mutableStateOf(false) }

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
          IconButton(onClick = onBack, modifier = Modifier.testTag("stamp_lib_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
          }
        },
        title = { Text(stringResource(R.string.stamp_lib_screen_title)) },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showCreateDialog = true },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("stamp_lib_create_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.stamp_lib_create_button))
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("stamp_lib_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (!hasTargetPage) {
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = stringResource(R.string.stamp_lib_no_doc_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
        if (stamps.isEmpty()) {
          item {
            Text(
              text = stringResource(R.string.stamp_lib_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 24.dp),
            )
          }
        } else {
          items(stamps, key = { it.id }) { stamp ->
            val inkColor = Color(stamp.color.argb)
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
              modifier = Modifier.fillMaxWidth().testTag("stamp_lib_card_${stamp.id}"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = stamp.name,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                // Crisp official double-bordered preview chip
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .background(Color(0xFFFAFAFA), RoundedCornerShape(12.dp))
                      .padding(vertical = 12.dp, horizontal = 14.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier =
                      Modifier.border(2.5.dp, inkColor, RoundedCornerShape(8.dp))
                        .padding(3.dp)
                        .border(1.dp, inkColor, RoundedCornerShape(6.dp))
                        .background(inkColor.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                  ) {
                    Text(
                      text = stamp.text,
                      color = inkColor,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      textAlign = TextAlign.Center,
                    )
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (hasTargetPage) {
                    Button(
                      onClick = { onUseStamp(stamp) },
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(1f).height(48.dp).testTag("stamp_lib_use_${stamp.id}"),
                    ) {
                      Text(stringResource(R.string.stamp_lib_use_button), maxLines = 1)
                    }
                  }
                  OutlinedButton(
                    onClick = { onDeleteStamp(stamp.id) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("stamp_lib_delete_${stamp.id}"),
                  ) {
                    Icon(
                      Icons.Outlined.DeleteOutline,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                      stringResource(R.string.stamp_lib_delete_button),
                      color = MaterialTheme.colorScheme.error,
                      maxLines = 1,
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

  if (showCreateDialog) {
    var name by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(TextStampColor.RED) }

    AlertDialog(
      onDismissRequest = { showCreateDialog = false },
      title = { Text(stringResource(R.string.stamp_lib_dialog_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.stamp_lib_name_label)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("stamp_create_name_input"),
          )
          OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.stamp_lib_text_label)) },
            maxLines = 2,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("stamp_create_text_input"),
          )
          Text(
            text = stringResource(R.string.stamp_lib_color_label),
            style = MaterialTheme.typography.labelLarge,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            TextStampColor.entries.forEach { colorOpt ->
              FilterChip(
                selected = selectedColor == colorOpt,
                onClick = { selectedColor = colorOpt },
                label = { Text(stringResource(colorOpt.labelRes), maxLines = 1) },
                modifier = Modifier.weight(1f).testTag("stamp_create_color_${colorOpt.name.lowercase()}"),
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (name.isNotBlank() && text.isNotBlank()) {
              onCreateStamp(name, text, selectedColor)
              showCreateDialog = false
            }
          },
          modifier = Modifier.testTag("stamp_create_save_button"),
        ) {
          Text(stringResource(R.string.stamp_lib_save_button))
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDialog = false }, modifier = Modifier.testTag("stamp_create_cancel_button")) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextStampPlacementScreen(
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  stamp: SavedTextStamp,
  onCancel: () -> Unit,
  onApply: (centerXFraction: Float, centerYFraction: Float, widthFraction: Float, rotationDegrees: Float) -> Unit,
) {
  BackHandler(onBack = onCancel)
  val context = LocalContext.current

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

  val stampBitmap by produceState<Bitmap?>(initialValue = null, stamp.id, stamp.text, stamp.color) {
    value =
      withContext(Dispatchers.Default) {
        TextStampRenderer.renderStampBitmap(context, stamp)
      }
  }

  var centerXFraction by remember(stamp.id) { mutableFloatStateOf(0.5f) }
  var centerYFraction by remember(stamp.id) { mutableFloatStateOf(0.5f) }
  var widthFraction by remember(stamp.id) { mutableFloatStateOf(0.42f) }
  var stampRotation by remember(stamp.id) { mutableFloatStateOf(-8f) }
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
        Rect((cw - dw) / 2f, (ch - dh) / 2f, (cw + dw) / 2f, (ch + dh) / 2f)
      }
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
          IconButton(onClick = onCancel, modifier = Modifier.testTag("text_stamp_place_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
          }
        },
        title = { Text(stringResource(R.string.stamp_lib_place_title)) },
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
            text = stringResource(R.string.stamp_lib_placement_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalButton(
              onClick = { widthFraction = (widthFraction * 0.85f).coerceIn(0.16f, 0.92f) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("text_stamp_zoom_out_button"),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.signature_zoom_out), modifier = Modifier.size(18.dp))
            }
            FilledTonalButton(
              onClick = { widthFraction = (widthFraction * 1.18f).coerceIn(0.16f, 0.92f) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("text_stamp_zoom_in_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.signature_zoom_in), modifier = Modifier.size(18.dp))
            }
            FilledTonalButton(
              onClick = { stampRotation -= 10f },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("text_stamp_rotate_left_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.RotateLeft, contentDescription = stringResource(R.string.stamp_lib_rotate_left), modifier = Modifier.size(18.dp))
            }
            FilledTonalButton(
              onClick = { stampRotation += 10f },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("text_stamp_rotate_right_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = stringResource(R.string.stamp_lib_rotate_right), modifier = Modifier.size(18.dp))
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onCancel,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("text_stamp_place_cancel_button"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.cancel))
            }
            Button(
              onClick = { onApply(centerXFraction, centerYFraction, widthFraction, stampRotation) },
              enabled = pageBitmap != null && stampBitmap != null,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("text_stamp_place_apply_button"),
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.signature_apply))
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(14.dp)
          .clipToBounds()
          .onSizeChanged { containerSize = it }
          .pointerInput(fitRect) {
            if (fitRect.width <= 0f || fitRect.height <= 0f) return@pointerInput
            detectTransformGestures { _, pan, zoom, rotation ->
              centerXFraction = (centerXFraction + pan.x / fitRect.width).coerceIn(0.05f, 0.95f)
              centerYFraction = (centerYFraction + pan.y / fitRect.height).coerceIn(0.05f, 0.95f)
              widthFraction = (widthFraction * zoom).coerceIn(0.16f, 0.92f)
              stampRotation += rotation
            }
          }
          .testTag("text_stamp_placement_stage"),
      contentAlignment = Alignment.Center,
    ) {
      val page = pageBitmap
      val st = stampBitmap
      if (page == null || st == null) {
        CircularProgressIndicator()
      } else {
        Image(
          bitmap = page.asImageBitmap(),
          contentDescription = null,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
        if (fitRect.width > 0f && fitRect.height > 0f) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val drawW = (fitRect.width * widthFraction).coerceAtLeast(36f)
            val aspect = st.height.toFloat() / st.width.toFloat().coerceAtLeast(1f)
            val drawH = drawW * aspect
            val cx = fitRect.left + centerXFraction * fitRect.width
            val cy = fitRect.top + centerYFraction * fitRect.height
            withTransform({
              translate(left = cx, top = cy)
              rotate(degrees = stampRotation, pivot = Offset.Zero)
            }) {
              drawImage(
                image = st.asImageBitmap(),
                dstOffset = IntOffset((-drawW / 2f).roundToInt(), (-drawH / 2f).roundToInt()),
                dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
              )
            }
          }
        }
      }
    }
  }
}
