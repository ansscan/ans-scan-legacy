package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.ImageProcessor
import com.example.model.PageNoteAnnotation
import com.example.model.ScanFilter
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AsyncPageThumbnail(
  file: File,
  rotationDegrees: Int,
  filter: ScanFilter,
  contentDescription: String,
  modifier: Modifier = Modifier,
  maxDimension: Int = 560,
  contentScale: ContentScale = ContentScale.Crop,
  backgroundColor: Color = Color.White,
  showLoadingSpinner: Boolean = false,
  noteAnnotation: PageNoteAnnotation? = null,
) {
  val appContext = LocalContext.current.applicationContext
  val bitmapState by
    produceState<Bitmap?>(
      initialValue = null,
      key1 = file.absolutePath,
      key2 = rotationDegrees,
      key3 = Triple(filter, maxDimension, noteAnnotation),
    ) {
      value =
        withContext(Dispatchers.IO) {
          ImageProcessor.loadProcessedBitmap(
            file = file,
            rotationDegrees = rotationDegrees,
            filter = filter,
            maxDimension = maxDimension,
            useCache = true,
            context = appContext,
            noteAnnotation = noteAnnotation,
          )
        }
    }

  Box(
    modifier = modifier.background(backgroundColor),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = bitmapState
    if (bmp != null && !bmp.isRecycled) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = Modifier.fillMaxSize(),
      )
    } else if (showLoadingSpinner) {
      CircularProgressIndicator(
        modifier = Modifier.size(28.dp),
        strokeWidth = 2.5.dp,
        color = MaterialTheme.colorScheme.primary,
      )
    } else {
      Icon(
        imageVector = Icons.Outlined.Description,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.outline,
        modifier = Modifier.size(28.dp),
      )
    }
  }
}
