package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookSplitScreen(
  sourceFile: File,
  onCancel: () -> Unit,
  onSaveSplit: (splitFraction: Float, flatten: Boolean) -> Unit,
) {
  BackHandler(onBack = onCancel)

  var splitFraction by remember { mutableFloatStateOf(0.5f) }
  var flattenEnabled by remember { mutableStateOf(false) }

  // Decode a preview-resolution copy of the spread off the main thread
  val spreadBitmap by produceState<Bitmap?>(initialValue = null, sourceFile.absolutePath) {
    value =
      withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        try {
          val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
          BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
          if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
          val maxDim = 1080
          var sample = 1
          val largest = max(bounds.outWidth, bounds.outHeight)
          while (largest / (sample * 2) >= maxDim) {
            sample *= 2
          }
          BitmapFactory.decodeFile(
            sourceFile.absolutePath,
            BitmapFactory.Options().apply {
              inSampleSize = sample
              inPreferredConfig = Bitmap.Config.ARGB_8888
            },
          )
        } catch (_: OutOfMemoryError) {
          null
        } catch (_: Exception) {
          null
        }
      }
  }

  // Real cropped previews of the two resulting pages
  val splitPreviews by produceState<Pair<Bitmap?, Bitmap?>>(
    initialValue = null to null,
    spreadBitmap,
    splitFraction,
    flattenEnabled,
  ) {
    val src = spreadBitmap ?: return@produceState
    value =
      withContext(Dispatchers.Default) {
        try {
          val safeFrac = splitFraction.coerceIn(0.15f, 0.85f)
          val splitX = (src.width * safeFrac).roundToInt().coerceIn(8, (src.width - 8).coerceAtLeast(8))
          val rightW = (src.width - splitX).coerceAtLeast(8)
          val rawLeft = Bitmap.createBitmap(src, 0, 0, splitX, src.height)
          val rawRight = Bitmap.createBitmap(src, splitX, 0, rightW, src.height)
          val leftOut =
            if (flattenEnabled) {
              ImageProcessor.applyBookFlatten(rawLeft, isRightPage = false).also {
                if (it !== rawLeft) rawLeft.recycle()
              }
            } else {
              rawLeft
            }
          val rightOut =
            if (flattenEnabled) {
              ImageProcessor.applyBookFlatten(rawRight, isRightPage = true).also {
                if (it !== rawRight) rawRight.recycle()
              }
            } else {
              rawRight
            }
          rightOut to leftOut
        } catch (_: OutOfMemoryError) {
          null to null
        } catch (_: Exception) {
          null to null
        }
      }
  }

  val density = LocalDensity.current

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
          IconButton(onClick = onCancel, modifier = Modifier.testTag("book_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.MenuBook,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.book_screen_title),
              style = MaterialTheme.typography.titleLarge,
            )
          }
        },
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

          // Flatten toggle (gutter shadow lift + modest contrast only)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text(
                text = stringResource(R.string.book_flatten_toggle),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.book_flatten_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = flattenEnabled,
              onCheckedChange = { flattenEnabled = it },
              colors =
                SwitchDefaults.colors(
                  checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                  checkedTrackColor = MaterialTheme.colorScheme.primary,
                ),
              modifier = Modifier.testTag("book_flatten_switch"),
            )
          }

          Button(
            onClick = { onSaveSplit(splitFraction, flattenEnabled) },
            enabled = spreadBitmap != null,
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("book_save_button"),
          ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.book_save_two_pages),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Spread view with physical left-to-right draggable vertical split line
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF17191C),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().weight(1.15f),
      ) {
        val bmp = spreadBitmap
        if (bmp == null) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        } else {
          BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentAlignment = Alignment.Center,
          ) {
            val containerW = constraints.maxWidth.toFloat()
            val containerH = constraints.maxHeight.toFloat()
            val imgAspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
            val boxAspect = containerW / containerH.coerceAtLeast(1f)
            val renderW = if (imgAspect > boxAspect) containerW else containerH * imgAspect
            val renderH = if (imgAspect > boxAspect) containerW / imgAspect else containerH
            val renderWDp = with(density) { renderW.toDp() }
            val renderHDp = with(density) { renderH.toDp() }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              Box(
                modifier = Modifier.width(renderWDp).height(renderHDp),
              ) {
                Image(
                  bitmap = bmp.asImageBitmap(),
                  contentDescription = stringResource(R.string.book_screen_title),
                  contentScale = ContentScale.FillBounds,
                  modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                )

                // Physical LTR coordinates ensure visual handle position matches dragAmount and crop bounds
                val lineOffsetPx = (renderW * splitFraction).roundToInt()
                val handleWidthPx = with(density) { 48.dp.roundToPx() }
                val lineWidthPx = with(density) { 3.dp.roundToPx() }

                Box(
                  modifier =
                    Modifier.align(Alignment.TopStart)
                      .fillMaxHeight()
                      .offset { IntOffset(x = lineOffsetPx - handleWidthPx / 2, y = 0) }
                      .width(48.dp)
                      .pointerInput(renderW) {
                        detectHorizontalDragGestures { change, dragAmount ->
                          change.consume()
                          val deltaFrac = dragAmount / renderW.coerceAtLeast(1f)
                          splitFraction = (splitFraction + deltaFrac).coerceIn(0.15f, 0.85f)
                        }
                      }
                      .testTag("book_split_handle"),
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier =
                      Modifier.width(with(density) { lineWidthPx.toDp() })
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary),
                  )
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(34.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = stringResource(R.string.book_drag_handle_cd),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Honest grey disclaimer line (no automatic dewarping claim)
      Text(
        text = stringResource(R.string.book_honest_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag("book_honest_note"),
      )

      // Live preview of the two resulting pages (RTL order: Right page first on the right)
      Text(
        text = stringResource(R.string.book_preview_title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        modifier = Modifier.fillMaxWidth().weight(0.72f),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        BookPreviewCard(
          label = stringResource(R.string.book_right_page_label),
          bitmap = splitPreviews.first,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("book_preview_right"),
        )
        BookPreviewCard(
          label = stringResource(R.string.book_left_page_label),
          bitmap = splitPreviews.second,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("book_preview_left"),
        )
      }
    }
  }
}

@Composable
private fun BookPreviewCard(
  label: String,
  bitmap: Bitmap?,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF17191C)),
        contentAlignment = Alignment.Center,
      ) {
        if (bitmap != null && !bitmap.isRecycled) {
          Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = label,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().aspectRatio(
              (bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)).coerceIn(0.4f, 2.5f)
            ),
          )
        }
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
      )
    }
  }
}
