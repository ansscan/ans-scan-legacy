package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ScanFilter
import com.example.ui.ActiveDraft
import com.example.ui.components.AsyncPageThumbnail
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageViewerScreen(
  draft: ActiveDraft,
  pageIndex: Int,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onBackClick: () -> Unit,
  onRotateLeft: () -> Unit,
  onRotateRight: () -> Unit,
  onMoveRightInRtl: () -> Unit,
  onMoveLeftInRtl: () -> Unit,
  onApplyPageFilter: (ScanFilter?) -> Unit,
  onDeletePageRequest: () -> Unit,
) {
  BackHandler(onBack = onBackClick)

  val doc = draft.document
  val safeIndex = pageIndex.coerceIn(0, (doc.pages.size - 1).coerceAtLeast(0))
  val page = doc.pages.getOrNull(safeIndex) ?: return
  val effectiveFilter = page.effectiveFilter(doc.filter)

  // In RTL layout, index 0 sits on the RIGHT edge, index N-1 on the LEFT edge:
  // Moving visually RIGHT -> earlier index (safeIndex - 1)
  // Moving visually LEFT  -> later index (safeIndex + 1)
  val canMoveRight = safeIndex > 0
  val canMoveLeft = safeIndex < doc.pages.lastIndex

  var scale by remember(page.id, page.rotationDegrees) { mutableFloatStateOf(1f) }
  var offset by remember(page.id, page.rotationDegrees) { mutableStateOf(Offset.Zero) }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = Color(0xFF0F172A),
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
          ),
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("viewer_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.page_viewer_title, safeIndex + 1, doc.pageCount),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        actions = {
          IconButton(
            onClick = onDeletePageRequest,
            modifier = Modifier.testTag("viewer_delete_page_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = stringResource(R.string.delete_page),
              tint = Color(0xFFFF8A80),
            )
          }
        },
      )
    },
    bottomBar = {
      Surface(
        color = Color(0xFF172033),
        contentColor = Color.White,
      ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
          // Per-page filter row
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.filter_page_scope),
              style = MaterialTheme.typography.labelMedium,
              color = Color.White.copy(alpha = 0.78f),
            )
            if (page.filterOverride != null) {
              TextButton(
                onClick = { onApplyPageFilter(null) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
              ) {
                Text(
                  text = stringResource(R.string.filter_reset_to_doc),
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF7FA8FF),
                )
              }
            }
          }

          LazyRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("page_filters_row"),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(items = ScanFilter.entries, key = { it.name }) { filter ->
              val selected = effectiveFilter == filter
              FilterChip(
                selected = selected,
                onClick = { onApplyPageFilter(filter) },
                label = { Text(stringResource(filter.labelRes)) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    containerColor = Color(0xFF243047),
                    labelColor = Color.White.copy(alpha = 0.9f),
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = Color.White,
                  ),
                modifier = Modifier.height(48.dp).testTag("page_filter_${filter.name}"),
              )
            }
          }

          HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

          // Edit controls: Move Right, Rotate Right, Rotate Left, Move Left
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ViewerActionButton(
              icon = {
                Icon(
                  imageVector = Icons.Rounded.KeyboardArrowRight,
                  contentDescription = stringResource(R.string.move_page_right),
                  modifier = Modifier.size(26.dp),
                )
              },
              label = stringResource(R.string.move_page_right),
              enabled = canMoveRight,
              onClick = onMoveRightInRtl,
              tag = "viewer_move_right_button",
            )
            ViewerActionButton(
              icon = {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                  contentDescription = stringResource(R.string.rotate_right),
                  modifier = Modifier.size(24.dp),
                )
              },
              label = stringResource(R.string.rotate_right),
              enabled = true,
              onClick = onRotateRight,
              tag = "viewer_rotate_right_button",
            )
            ViewerActionButton(
              icon = {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.RotateLeft,
                  contentDescription = stringResource(R.string.rotate_left),
                  modifier = Modifier.size(24.dp),
                )
              },
              label = stringResource(R.string.rotate_left),
              enabled = true,
              onClick = onRotateLeft,
              tag = "viewer_rotate_left_button",
            )
            ViewerActionButton(
              icon = {
                Icon(
                  imageVector = Icons.Rounded.KeyboardArrowLeft,
                  contentDescription = stringResource(R.string.move_page_left),
                  modifier = Modifier.size(26.dp),
                )
              },
              label = stringResource(R.string.move_page_left),
              enabled = canMoveLeft,
              onClick = onMoveLeftInRtl,
              tag = "viewer_move_left_button",
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(Color(0xFF0F172A))
          .clipToBounds()
          .pointerInput(page.id, page.rotationDegrees) {
            detectTransformGestures { _, pan, zoom, _ ->
              val nextScale = (scale * zoom).coerceIn(1f, 4f)
              scale = nextScale
              offset =
                if (nextScale > 1f) {
                  Offset(offset.x + pan.x, offset.y + pan.y)
                } else {
                  Offset.Zero
                }
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      AsyncPageThumbnail(
        file = pageFileProvider(doc.id, page.fileName),
        rotationDegrees = page.rotationDegrees,
        filter = effectiveFilter,
        contentDescription = stringResource(R.string.page_thumbnail_desc, safeIndex + 1),
        maxDimension = 1800,
        contentScale = ContentScale.Fit,
        backgroundColor = Color(0xFF0F172A),
        showLoadingSpinner = true,
        modifier =
          Modifier.fillMaxSize()
            .padding(16.dp)
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              translationX = offset.x
              translationY = offset.y
            },
      )
    }
  }
}

@Composable
private fun ViewerActionButton(
  icon: @Composable () -> Unit,
  label: String,
  enabled: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  val contentColor = if (enabled) Color.White else Color.White.copy(alpha = 0.32f)
  Surface(
    onClick = onClick,
    enabled = enabled,
    color = Color.Transparent,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.testTag(tag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
        androidx.compose.runtime.CompositionLocalProvider(
          androidx.compose.material3.LocalContentColor provides contentColor
        ) {
          icon()
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        maxLines = 1,
      )
    }
  }
}
