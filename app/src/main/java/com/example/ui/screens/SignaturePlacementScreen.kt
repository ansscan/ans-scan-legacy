package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ImageProcessor
import com.example.model.ScanFilter
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignaturePlacementScreen(
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  signaturePngFile: File,
  onCancel: () -> Unit,
  onApply: (centerXFraction: Float, centerYFraction: Float, widthFraction: Float, rotationDegrees: Float) -> Unit,
) {
  BackHandler(onBack = onCancel)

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

  val sigBitmap by produceState<Bitmap?>(
    initialValue = null,
    signaturePngFile.absolutePath,
    signaturePngFile.lastModified(),
  ) {
    value =
      withContext(Dispatchers.IO) {
        if (signaturePngFile.exists()) {
          try {
            BitmapFactory.decodeFile(signaturePngFile.absolutePath)
          } catch (_: Exception) {
            null
          }
        } else null
      }
  }

  // Normalized signature transform relative to the fitted page rectangle
  var centerXFraction by remember(signaturePngFile.absolutePath) { mutableFloatStateOf(0.5f) }
  var centerYFraction by remember(signaturePngFile.absolutePath) { mutableFloatStateOf(0.72f) }
  var widthFraction by remember(signaturePngFile.absolutePath) { mutableFloatStateOf(0.38f) }
  var sigRotation by remember(signaturePngFile.absolutePath) { mutableFloatStateOf(0f) }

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
          ),
        navigationIcon = {
          IconButton(onClick = onCancel, modifier = Modifier.testTag("sig_place_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.signature_place_title),
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
          )
        },
      )
    },
    bottomBar = {
      Surface(color = Color(0xFF172033), contentColor = Color.White) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .padding(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = stringResource(R.string.signature_placement_hint),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
          )

          // Precision scale controls («تصغير» / «تكبير»)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = { widthFraction = (widthFraction * 0.85f).coerceIn(0.10f, 1.25f) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("sig_zoom_out_button"),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.signature_zoom_out), color = Color.White)
            }
            OutlinedButton(
              onClick = { widthFraction = (widthFraction * 1.18f).coerceIn(0.10f, 1.25f) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("sig_zoom_in_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.signature_zoom_in), color = Color.White)
            }
          }

          // Cancel / Apply actions («إلغاء» / «تطبيق»)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onCancel,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("sig_place_cancel_button"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.cancel), color = Color.White)
            }
            Button(
              onClick = {
                onApply(centerXFraction, centerYFraction, widthFraction, sigRotation)
              },
              enabled = pageBitmap != null && sigBitmap != null,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(50.dp).testTag("sig_place_apply_button"),
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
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
          .background(Color(0xFF0F172A))
          .clipToBounds()
          .onSizeChanged { containerSize = it }
          .pointerInput(fitRect) {
            if (fitRect.width <= 0f || fitRect.height <= 0f) return@pointerInput
            detectTransformGestures { _, pan, zoom, rotation ->
              val dxFrac = pan.x / fitRect.width
              val dyFrac = pan.y / fitRect.height
              centerXFraction = (centerXFraction + dxFrac).coerceIn(0.02f, 0.98f)
              centerYFraction = (centerYFraction + dyFrac).coerceIn(0.02f, 0.98f)
              widthFraction = (widthFraction * zoom).coerceIn(0.10f, 1.25f)
              sigRotation += rotation
            }
          }
          .testTag("sig_placement_stage"),
      contentAlignment = Alignment.Center,
    ) {
      val page = pageBitmap
      val sig = sigBitmap

      if (page == null || sig == null) {
        CircularProgressIndicator(color = Color.White)
      } else {
        Image(
          bitmap = page.asImageBitmap(),
          contentDescription = null,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )

        if (fitRect.width > 0f && fitRect.height > 0f) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val sigW = (fitRect.width * widthFraction).coerceAtLeast(24f)
            val aspect = sig.height.toFloat() / sig.width.toFloat().coerceAtLeast(1f)
            val sigH = sigW * aspect
            val cx = fitRect.left + (centerXFraction * fitRect.width)
            val cy = fitRect.top + (centerYFraction * fitRect.height)

            val pad = 8.dp.toPx()
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)

            withTransform({
              translate(left = cx, top = cy)
              rotate(degrees = sigRotation, pivot = Offset.Zero)
            }) {
              drawImage(
                image = sig.asImageBitmap(),
                dstOffset = IntOffset((-sigW / 2f).roundToInt(), (-sigH / 2f).roundToInt()),
                dstSize = IntSize(sigW.roundToInt(), sigH.roundToInt()),
              )
              // Thin dashed outline around the signature while placing
              drawRect(
                color = Color(0xFF2563EB),
                topLeft = Offset(-sigW / 2f - pad, -sigH / 2f - pad),
                size = Size(sigW + pad * 2f, sigH + pad * 2f),
                style = Stroke(width = 2.dp.toPx(), pathEffect = dashEffect),
              )
            }
          }
        }
      }
    }
  }
}
