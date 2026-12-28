package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ScanFilter
import com.example.model.StampCorner
import com.example.model.StampSize
import com.example.ui.components.AsyncPageThumbnail
import com.example.util.ArabicUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateStampScreen(
  pageFile: File,
  pageRotationDegrees: Int,
  effectiveFilter: ScanFilter,
  onCancel: () -> Unit,
  onApply: (stampText: String, corner: StampCorner, size: StampSize) -> Unit,
) {
  BackHandler(onBack = onCancel)

  var selectedCorner by remember { mutableStateOf(StampCorner.BOTTOM_LEFT) }
  var selectedSize by remember { mutableStateOf(StampSize.MEDIUM) }
  var customNote by remember { mutableStateOf("") }
  val formattedDateTime = remember { ArabicUtils.formatArabicDateTime(System.currentTimeMillis()) }

  val combinedStampText =
    remember(formattedDateTime, customNote) {
      val trimmed = customNote.trim()
      if (trimmed.isEmpty()) formattedDateTime else "$trimmed — $formattedDateTime"
    }

  val previewFontSize =
    when (selectedSize) {
      StampSize.SMALL -> 10.sp
      StampSize.MEDIUM -> 12.sp
      StampSize.LARGE -> 14.5.sp
    }

  val previewAlignment =
    when (selectedCorner) {
      StampCorner.TOP_RIGHT -> Alignment.TopStart // In RTL, Start is physical Right
      StampCorner.TOP_LEFT -> Alignment.TopEnd    // In RTL, End is physical Left
      StampCorner.BOTTOM_RIGHT -> Alignment.BottomStart
      StampCorner.BOTTOM_LEFT -> Alignment.BottomEnd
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
          IconButton(onClick = onCancel, modifier = Modifier.testTag("stamp_back_button")) {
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
              imageVector = Icons.Outlined.Schedule,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.stamp_screen_title),
              style = MaterialTheme.typography.titleLarge,
            )
          }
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
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          // Corner selector
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(R.string.stamp_corner_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              contentPadding = PaddingValues(vertical = 2.dp),
            ) {
              items(items = StampCorner.entries, key = { it.name }) { corner ->
                FilterChip(
                  selected = selectedCorner == corner,
                  onClick = { selectedCorner = corner },
                  label = { Text(stringResource(corner.labelRes)) },
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                  modifier = Modifier.height(48.dp).testTag("stamp_corner_${corner.name}"),
                )
              }
            }
          }

          // Size selector
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = stringResource(R.string.stamp_size_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StampSize.entries.forEach { size ->
              FilterChip(
                selected = selectedSize == size,
                onClick = { selectedSize = size },
                label = { Text(stringResource(size.labelRes)) },
                shape = RoundedCornerShape(12.dp),
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                modifier = Modifier.height(48.dp).testTag("stamp_size_${size.name}"),
              )
            }
          }

          // Short custom note
          OutlinedTextField(
            value = customNote,
            onValueChange = { if (it.length <= 40) customNote = it },
            label = { Text(stringResource(R.string.stamp_note_label)) },
            placeholder = { Text(stringResource(R.string.stamp_note_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.background,
                unfocusedContainerColor = MaterialTheme.colorScheme.background,
              ),
            modifier = Modifier.fillMaxWidth().testTag("stamp_note_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onApply(combinedStampText, selectedCorner, selectedSize) },
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("stamp_apply_button"),
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.stamp_apply_button),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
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
          .background(MaterialTheme.colorScheme.background)
          .padding(16.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
      ) {
        AsyncPageThumbnail(
          file = pageFile,
          rotationDegrees = pageRotationDegrees,
          filter = effectiveFilter,
          contentDescription = stringResource(R.string.stamp_screen_title),
          maxDimension = 1600,
          contentScale = ContentScale.Fit,
          backgroundColor = Color(0xFF121315),
          showLoadingSpinner = true,
          modifier = Modifier.fillMaxSize(),
        )

        // Live preview chip at chosen corner and size
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xD6121315),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)),
          modifier =
            Modifier.align(previewAlignment)
              .padding(18.dp)
              .testTag("stamp_live_preview_chip"),
        ) {
          Text(
            text = combinedStampText,
            color = Color(0xFFECEDEE),
            fontSize = previewFontSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }
    }
  }
}
