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
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HelpTopicId
import com.example.util.ArabicUtils

private data class HelpTopicVisual(
  val icon: ImageVector,
  val tint: Color,
  val bg: Color,
)

private fun topicVisual(topic: HelpTopicId): HelpTopicVisual =
  when (topic) {
    HelpTopicId.SCAN -> HelpTopicVisual(Icons.Rounded.DocumentScanner, Color(0xFF19C396), Color(0x2819C396))
    HelpTopicId.FILTERS -> HelpTopicVisual(Icons.Outlined.AutoFixHigh, Color(0xFF60A5FA), Color(0x2460A5FA))
    HelpTopicId.OCR -> HelpTopicVisual(Icons.Outlined.TextSnippet, Color(0xFF34D399), Color(0x2434D399))
    HelpTopicId.EXPORT -> HelpTopicVisual(Icons.Outlined.PictureAsPdf, Color(0xFFF87171), Color(0x24F87171))
    HelpTopicId.CASE_BUNDLE -> HelpTopicVisual(Icons.Outlined.LibraryBooks, Color(0xFF2DD4BF), Color(0x242DD4BF))
    HelpTopicId.CORRESPONDENCE -> HelpTopicVisual(Icons.Outlined.MailOutline, Color(0xFFFBBF24), Color(0x24FBBF24))
    HelpTopicId.INSPECTION_TEMPLATES -> HelpTopicVisual(Icons.Outlined.Assignment, Color(0xFF38BDF8), Color(0x2438BDF8))
    HelpTopicId.STAMPS -> HelpTopicVisual(Icons.Outlined.Approval, Color(0xFFF472B6), Color(0x24F472B6))
    HelpTopicId.DUPLICATES -> HelpTopicVisual(Icons.Outlined.ContentCopy, Color(0xFFFB923C), Color(0x24FB923C))
    HelpTopicId.ZIP -> HelpTopicVisual(Icons.Outlined.FolderZip, Color(0xFFA78BFA), Color(0x24A78BFA))
    HelpTopicId.COMPRESS -> HelpTopicVisual(Icons.Outlined.Compress, Color(0xFF5EEAD4), Color(0x245EEAD4))
  }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
  snackbarHostState: SnackbarHostState,
  inspectionMode: Boolean,
  onBackClick: () -> Unit,
  onTryTopicClick: (HelpTopicId) -> Unit,
) {
  BackHandler(onBack = onBackClick)

  val context = LocalContext.current
  var query by remember { mutableStateOf("") }

  val normalizedQuery = remember(query) { ArabicUtils.normalizeArabic(query.trim()) }
  val allTopics = remember { HelpTopicId.entries }
  val filteredTopics =
    remember(normalizedQuery) {
      if (normalizedQuery.isEmpty()) {
        allTopics
      } else {
        allTopics.filter { topic ->
          val haystack =
            ArabicUtils.normalizeArabic(
              "${context.getString(topic.titleRes)} " +
                "${context.getString(topic.descRes)} " +
                context.getString(topic.keywordsRes)
            )
          haystack.contains(normalizedQuery)
        }
      }
    }

  val minButtonHeight = if (inspectionMode) 56.dp else 48.dp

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
          ),
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.testTag("help_back_button"),
          ) {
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
              imageVector = Icons.Outlined.HelpOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text = stringResource(R.string.help_screen_title),
              style = MaterialTheme.typography.titleLarge,
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).testTag("help_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "help_search") {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
              Text(
                text = stringResource(R.string.help_search_placeholder),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
            trailingIcon = {
              if (query.isNotEmpty()) {
                IconButton(
                  onClick = { query = "" },
                  modifier = Modifier.testTag("help_clear_search_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.clear_search),
                  )
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                focusedBorderColor = MaterialTheme.colorScheme.primary,
              ),
            modifier = Modifier.fillMaxWidth().testTag("help_search_input"),
          )
        }

        if (filteredTopics.isEmpty()) {
          item(key = "help_empty") {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().testTag("help_empty_state"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.SearchOff,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(40.dp),
                )
                Text(
                  text = stringResource(R.string.help_empty_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                )
                Text(
                  text = stringResource(R.string.help_empty_subtitle),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        } else {
          items(items = filteredTopics, key = { it.name }) { topic ->
            val visual = topicVisual(topic)
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
              modifier = Modifier.fillMaxWidth().testTag("help_card_${topic.name.lowercase()}"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier = Modifier.size(44.dp).background(visual.bg, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = visual.icon,
                      contentDescription = null,
                      tint = visual.tint,
                      modifier = Modifier.size(24.dp),
                    )
                  }
                  Text(
                    text = stringResource(topic.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                  )
                }
                Text(
                  text = stringResource(topic.descRes),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                ) {
                  Button(
                    onClick = { onTryTopicClick(topic) },
                    shape = RoundedCornerShape(14.dp),
                    modifier =
                      Modifier.height(minButtonHeight)
                        .testTag("help_try_${topic.name.lowercase()}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.PlayArrow,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = stringResource(R.string.help_try_button),
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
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
}
