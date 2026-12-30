package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import com.example.model.NoteFontSize
import com.example.model.PageNoteAnnotation
import com.example.model.ScanFilter
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageNoteScreen(
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  initialNote: PageNoteAnnotation?,
  snackbarHostState: SnackbarHostState,
  onCancel: () -> Unit,
  onSaveNote: (PageNoteAnnotation) -> Unit,
  onRemoveNote: () -> Unit,
) {
  BackHandler(onBack = onCancel)

  val coroutineScope = rememberCoroutineScope()
  val emptyErrorText = stringResource(R.string.page_note_empty_error)
  val cairoFont = remember { FontFamily(Font(R.font.cairo)) }
  val density = LocalDensity.current

  // Load underlying page WITHOUT existing note so user drags live note preview cleanly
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
          noteAnnotation = null,
        )
      }
  }

  var noteText by remember(initialNote) { mutableStateOf(initialNote?.text ?: "") }
  var centerXFraction by remember(initialNote) { mutableFloatStateOf(initialNote?.centerXFraction ?: 0.5f) }
  var centerYFraction by remember(initialNote) { mutableFloatStateOf(initialNote?.centerYFraction ?: 0.16f) }
  var selectedFontSize by remember(initialNote) { mutableStateOf(initialNote?.fontSize ?: NoteFontSize.MEDIUM) }
  var hasLightBackground by remember(initialNote) { mutableStateOf(initialNote?.hasLightBackground ?: true) }

  val hasUnsavedChanges =
    noteText.trim() != (initialNote?.text ?: "").trim() ||
      selectedFontSize != (initialNote?.fontSize ?: NoteFontSize.MEDIUM) ||
      hasLightBackground != (initialNote?.hasLightBackground ?: true) ||
      kotlin.math.abs(centerXFraction - (initialNote?.centerXFraction ?: 0.5f)) > 0.005f ||
      kotlin.math.abs(centerYFraction - (initialNote?.centerYFraction ?: 0.16f)) > 0.005f

  var containerSize by remember { mutableStateOf(IntSize.Zero) }
  var overlayBoxSize by remember { mutableStateOf(IntSize.Zero) }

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
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface,
          ),
        navigationIcon = {
          IconButton(onClick = onCancel, modifier = Modifier.testTag("page_note_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
          }
        },
        title = { Text(stringResource(R.string.page_note_screen_title)) },
        actions = {
          IconButton(
            onClick = {
              noteText = initialNote?.text ?: ""
              centerXFraction = initialNote?.centerXFraction ?: 0.5f
              centerYFraction = initialNote?.centerYFraction ?: 0.16f
              selectedFontSize = initialNote?.fontSize ?: NoteFontSize.MEDIUM
              hasLightBackground = initialNote?.hasLightBackground ?: true
            },
            enabled = hasUnsavedChanges,
            modifier = Modifier.testTag("page_note_undo_button"),
          ) {
            Icon(
              Icons.AutoMirrored.Rounded.Undo,
              contentDescription = stringResource(R.string.page_note_undo_button),
            )
          }
          if (initialNote != null) {
            IconButton(
              onClick = onRemoveNote,
              modifier = Modifier.testTag("page_note_clear_top_button"),
            ) {
              Icon(
                Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.page_note_clear_button),
                tint = MaterialTheme.colorScheme.error,
              )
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
          OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text(stringResource(R.string.page_note_input_label)) },
            placeholder = { Text(stringResource(R.string.page_note_input_placeholder)) },
            maxLines = 3,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("page_note_text_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            NoteFontSize.entries.forEach { sizeOption ->
              FilterChip(
                selected = selectedFontSize == sizeOption,
                onClick = { selectedFontSize = sizeOption },
                label = { Text(stringResource(sizeOption.labelRes), maxLines = 1) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("page_note_size_${sizeOption.name.lowercase()}"),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = hasLightBackground,
              onClick = { hasLightBackground = true },
              label = { Text(stringResource(R.string.page_note_style_boxed), maxLines = 1) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("page_note_style_boxed"),
            )
            FilterChip(
              selected = !hasLightBackground,
              onClick = { hasLightBackground = false },
              label = { Text(stringResource(R.string.page_note_style_bare), maxLines = 1) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("page_note_style_bare"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (initialNote != null) {
              OutlinedButton(
                onClick = onRemoveNote,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.9f).height(48.dp).testTag("page_note_clear_button"),
              ) {
                Text(stringResource(R.string.page_note_clear_button), maxLines = 1)
              }
            } else {
              OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.9f).height(48.dp).testTag("page_note_cancel_button"),
              ) {
                Text(stringResource(R.string.cancel), maxLines = 1)
              }
            }
            Button(
              onClick = {
                val trimmed = noteText.trim()
                if (trimmed.isEmpty()) {
                  coroutineScope.launch { snackbarHostState.showSnackbar(emptyErrorText) }
                } else {
                  onSaveNote(
                    PageNoteAnnotation(
                      text = trimmed,
                      centerXFraction = centerXFraction,
                      centerYFraction = centerYFraction,
                      fontSize = selectedFontSize,
                      hasLightBackground = hasLightBackground,
                    )
                  )
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1.2f).height(48.dp).testTag("page_note_save_button"),
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.page_note_save_button), maxLines = 1)
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background),
    ) {
      Text(
        text = stringResource(R.string.page_note_hint),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      )

      // Live page preview + draggable note overlay (LTR physical coordinate space to match bitmap)
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .padding(10.dp)
              .onSizeChanged { containerSize = it },
          contentAlignment = Alignment.Center,
        ) {
          val bmp = pageBitmap
          if (bmp != null && !bmp.isRecycled) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = null,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            CircularProgressIndicator()
          }

          val displayNote = noteText.trim().ifEmpty { stringResource(R.string.page_note_input_placeholder) }
          if (fitRect.width > 10f && fitRect.height > 10f) {
            val fontSizeSp = with(density) { (fitRect.width * selectedFontSize.widthFractionScale).coerceAtLeast(13f).toSp() }
            val maxBoxWidthDp = with(density) { (fitRect.width * 0.72f).toDp() }
            val rawX = fitRect.left + centerXFraction * fitRect.width - overlayBoxSize.width / 2f
            val rawY = fitRect.top + centerYFraction * fitRect.height - overlayBoxSize.height / 2f
            val clampedX = rawX.coerceIn(fitRect.left, (fitRect.right - overlayBoxSize.width).coerceAtLeast(fitRect.left))
            val clampedY = rawY.coerceIn(fitRect.top, (fitRect.bottom - overlayBoxSize.height).coerceAtLeast(fitRect.top))

            val padX = with(density) { ((fitRect.width * selectedFontSize.widthFractionScale) * if (hasLightBackground) 0.55f else 0.2f).toDp() }
            val padY = with(density) { ((fitRect.width * selectedFontSize.widthFractionScale) * if (hasLightBackground) 0.35f else 0.12f).toDp() }

            Box(
              modifier =
                Modifier.align(Alignment.TopStart)
                  .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                  .onSizeChanged { overlayBoxSize = it }
                  .widthIn(max = maxBoxWidthDp)
                  .then(
                    if (hasLightBackground) {
                      Modifier
                        .background(Color(0xECFFFCF0), RoundedCornerShape(8.dp))
                        .border(BorderStroke(1.dp, Color(0xBE94A3B8)), RoundedCornerShape(8.dp))
                    } else {
                      Modifier
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)), RoundedCornerShape(6.dp))
                    }
                  )
                  .pointerInput(fitRect) {
                    detectDragGestures { change, dragAmount ->
                      change.consume()
                      if (fitRect.width > 1f && fitRect.height > 1f) {
                        centerXFraction = (centerXFraction + dragAmount.x / fitRect.width).coerceIn(0.05f, 0.95f)
                        centerYFraction = (centerYFraction + dragAmount.y / fitRect.height).coerceIn(0.05f, 0.95f)
                      }
                    }
                  }
                  .padding(horizontal = padX.coerceAtLeast(4.dp), vertical = padY.coerceAtLeast(2.dp))
                  .testTag("page_note_draggable_box"),
            ) {
              CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                  text = displayNote,
                  style =
                    TextStyle(
                      fontFamily = cairoFont,
                      fontSize = fontSizeSp,
                      color = Color(0xFF111827).copy(alpha = if (noteText.isBlank()) 0.55f else 1f),
                      shadow =
                        if (!hasLightBackground) Shadow(color = Color.White, blurRadius = 6f)
                        else null,
                    ),
                )
              }
            }
          }
        }
      }
    }
  }
}
