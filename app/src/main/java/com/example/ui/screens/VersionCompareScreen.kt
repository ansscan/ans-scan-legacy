package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VersionCompareComputation
import com.example.data.VersionCompareEngine
import com.example.model.CompareSource
import com.example.model.CompareViewMode
import com.example.model.ScannedDocument
import com.example.util.ArabicUtils
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionCompareScreen(
  unlockedDocuments: List<ScannedDocument>,
  pageFileProvider: (docId: String, fileName: String) -> File,
  onBack: () -> Unit,
  onSaveImage: (VersionCompareComputation, Boolean) -> Unit,
  onSavePdf: (VersionCompareComputation, Boolean) -> Unit,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current

  var sourceA by remember { mutableStateOf<CompareSource?>(null) }
  var sourceB by remember { mutableStateOf<CompareSource?>(null) }
  var pickingTarget by remember { mutableStateOf<Int?>(null) } // 0 = A, 1 = B
  var showLibraryPickerFor by remember { mutableStateOf<Int?>(null) }
  var pickedDocForPage by remember { mutableStateOf<ScannedDocument?>(null) }

  var viewMode by remember { mutableStateOf(CompareViewMode.SIDE_BY_SIDE) }
  var showDiffHighlight by remember { mutableStateOf(true) }
  var sliderPos by remember { mutableFloatStateOf(0.5f) }

  var isComparing by remember { mutableStateOf(false) }
  var loadError by remember { mutableStateOf(false) }
  var computation by remember { mutableStateOf<VersionCompareComputation?>(null) }

  val galleryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      val target = pickingTarget
      pickingTarget = null
      if (uri != null && target != null) {
        val label =
          if (target == 0) context.getString(R.string.compare_version_a_label)
          else context.getString(R.string.compare_version_b_label)
        val src = CompareSource.GalleryImage(uriString = uri.toString(), displayName = label)
        if (target == 0) sourceA = src else sourceB = src
      }
    }

  // Safely recycle bitmaps whenever computation changes or screen exits
  DisposableEffect(Unit) {
    onDispose {
      computation?.recycleAll()
      computation = null
    }
  }

  LaunchedEffect(sourceA, sourceB) {
    val a = sourceA
    val b = sourceB
    if (a == null || b == null) return@LaunchedEffect
    isComparing = true
    loadError = false
    val result =
      withContext(Dispatchers.IO) {
        VersionCompareEngine.computeComparison(
          context = context,
          sourceA = a,
          sourceB = b,
          pageFileProvider = pageFileProvider,
        )
      }
    val old = computation
    computation = result
    old?.recycleAll()
    isComparing = false
    loadError = result == null
    if (result != null && result.isExactIdentical) {
      showDiffHighlight = false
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
          IconButton(onClick = onBack, modifier = Modifier.testTag("compare_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.compare_screen_title),
            style = MaterialTheme.typography.titleLarge,
          )
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 760.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("compare_screen_content"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Pickers for Version A & Version B
        SourcePickerCard(
          title = stringResource(R.string.compare_version_a_label),
          source = sourceA,
          tagPrefix = "compare_a",
          onPickLibrary = {
            pickedDocForPage = null
            showLibraryPickerFor = 0
          },
          onPickGallery = {
            pickingTarget = 0
            galleryLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
        )
        SourcePickerCard(
          title = stringResource(R.string.compare_version_b_label),
          source = sourceB,
          tagPrefix = "compare_b",
          onPickLibrary = {
            pickedDocForPage = null
            showLibraryPickerFor = 1
          },
          onPickGallery = {
            pickingTarget = 1
            galleryLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
        )

        if (isComparing) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().testTag("compare_loading_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
              Spacer(Modifier.width(12.dp))
              Text(stringResource(R.string.compare_running))
            }
          }
        } else if (loadError) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF3A1D1D),
            modifier = Modifier.fillMaxWidth().testTag("compare_error_card"),
          ) {
            Text(
              text = stringResource(R.string.compare_error_load),
              color = Color(0xFFFCA5A5),
              modifier = Modifier.padding(16.dp),
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }

        val comp = computation
        if (comp == null && !isComparing && !loadError) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Compare,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = stringResource(R.string.compare_pick_both_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }

        if (comp != null) {
          // Result summary banner (plain honest wording)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color =
              if (comp.isExactIdentical) Color(0x2619C396) else Color(0x26EF4444),
            border =
              BorderStroke(
                1.dp,
                if (comp.isExactIdentical) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                else Color(0x88EF4444),
              ),
            modifier = Modifier.fillMaxWidth().testTag("compare_result_banner"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector =
                    if (comp.isExactIdentical) Icons.Outlined.CheckCircle
                    else Icons.Outlined.WarningAmber,
                  contentDescription = null,
                  tint =
                    if (comp.isExactIdentical) MaterialTheme.colorScheme.primary
                    else Color(0xFFF87171),
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text =
                    if (comp.isExactIdentical) {
                      stringResource(R.string.compare_identical_exact)
                    } else {
                      val pctStr =
                        ArabicUtils.toArabicIndicDigits(
                          String.format(Locale.US, "%.2f", comp.diffPercent)
                        )
                      stringResource(R.string.compare_diff_percent_line, pctStr)
                    },
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              if (!comp.sameOriginalDimensions) {
                Text(
                  text = stringResource(R.string.compare_diff_resized_note),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          // Mode switch & highlight toggle
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CompareViewMode.entries.forEach { mode ->
              FilterChip(
                selected = viewMode == mode,
                onClick = { viewMode = mode },
                label = { Text(stringResource(mode.labelRes)) },
                modifier = Modifier.testTag("compare_mode_${mode.name.lowercase()}"),
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.compare_show_diff_toggle),
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                if (!comp.isExactIdentical && showDiffHighlight) {
                  Text(
                    text = stringResource(R.string.compare_diff_overlay_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Switch(
                checked = showDiffHighlight && !comp.isExactIdentical,
                onCheckedChange = { showDiffHighlight = it },
                enabled = !comp.isExactIdentical,
                modifier = Modifier.testTag("compare_diff_toggle"),
              )
            }
          }

          // Live comparison viewport
          val bmpA = remember(comp) { comp.bitmapA.asImageBitmap() }
          val bmpB = remember(comp) { comp.bitmapB.asImageBitmap() }
          val bmpOverlay = remember(comp) { comp.diffOverlay.asImageBitmap() }
          val aspect =
            (comp.bitmapA.width.toFloat() / comp.bitmapA.height.coerceAtLeast(1).toFloat())
              .coerceIn(0.45f, 1.8f)

          if (viewMode == CompareViewMode.SIDE_BY_SIDE) {
            Row(
              modifier = Modifier.fillMaxWidth().testTag("compare_side_by_side_view"),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = stringResource(R.string.compare_version_a_label),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                Image(
                  bitmap = bmpA,
                  contentDescription = comp.labelA,
                  contentScale = ContentScale.Fit,
                  modifier =
                    Modifier.fillMaxWidth()
                      .aspectRatio(aspect)
                      .clip(RoundedCornerShape(12.dp))
                      .background(Color.White),
                )
              }
              Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = stringResource(R.string.compare_version_b_label),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .aspectRatio(aspect)
                      .clip(RoundedCornerShape(12.dp))
                      .background(Color.White),
                ) {
                  Image(
                    bitmap = bmpB,
                    contentDescription = comp.labelB,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                  )
                  if (showDiffHighlight && !comp.isExactIdentical) {
                    Image(
                      bitmap = bmpOverlay,
                      contentDescription = stringResource(R.string.compare_show_diff_toggle),
                      contentScale = ContentScale.Fit,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                }
              }
            }
          } else {
            Column(
              modifier = Modifier.fillMaxWidth().testTag("compare_slider_view"),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White),
              ) {
                Image(
                  bitmap = bmpA,
                  contentDescription = comp.labelA,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize(),
                )
                Image(
                  bitmap = bmpB,
                  contentDescription = comp.labelB,
                  contentScale = ContentScale.Fit,
                  modifier =
                    Modifier.fillMaxSize().drawWithContent {
                      val splitX = size.width * sliderPos
                      clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                        this@drawWithContent.drawContent()
                      }
                      drawLine(
                        color = Color(0xFF19C396),
                        start = androidx.compose.ui.geometry.Offset(splitX, 0f),
                        end = androidx.compose.ui.geometry.Offset(splitX, size.height),
                        strokeWidth = 4f,
                      )
                    },
                )
                if (showDiffHighlight && !comp.isExactIdentical) {
                  Image(
                    bitmap = bmpOverlay,
                    contentDescription = stringResource(R.string.compare_show_diff_toggle),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
              }
              Text(
                text = stringResource(R.string.compare_slider_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
              )
              Slider(
                value = sliderPos,
                onValueChange = { sliderPos = it },
                modifier = Modifier.fillMaxWidth().testTag("compare_overlay_slider"),
              )
            }
          }

          // Save comparison buttons («احفظ المقارنة»)
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onSaveImage(comp, showDiffHighlight && !comp.isExactIdentical) },
              modifier = Modifier.weight(1f).height(50.dp).testTag("compare_save_image_button"),
            ) {
              Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.compare_save_image), maxLines = 1)
            }
            FilledTonalButton(
              onClick = { onSavePdf(comp, showDiffHighlight && !comp.isExactIdentical) },
              modifier = Modifier.weight(1f).height(50.dp).testTag("compare_save_pdf_button"),
            ) {
              Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.compare_save_pdf), maxLines = 1)
            }
          }
        }

        Spacer(Modifier.height(16.dp))
      }
    }
  }

  // Library Document/Page picker dialog
  val activeTarget = showLibraryPickerFor
  if (activeTarget != null) {
    val selectedDoc = pickedDocForPage
    AlertDialog(
      onDismissRequest = {
        pickedDocForPage = null
        showLibraryPickerFor = null
      },
      title = {
        Text(
          if (selectedDoc == null) stringResource(R.string.compare_pick_doc_title)
          else stringResource(R.string.compare_pick_page_title, selectedDoc.name)
        )
      },
      text = {
        if (selectedDoc == null) {
          if (unlockedDocuments.isEmpty()) {
            Text(stringResource(R.string.compare_no_unlocked_docs))
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().height(300.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(unlockedDocuments, key = { it.id }) { doc ->
                Surface(
                  onClick = {
                    if (doc.pages.size == 1) {
                      val p = doc.pages.first()
                      val chosen =
                        CompareSource.LibraryPage(
                          docId = doc.id,
                          docName = doc.name,
                          pageIndex = 0,
                          fileName = p.fileName,
                          rotationDegrees = p.rotationDegrees,
                          effectiveFilter = p.effectiveFilter(doc.filter),
                        )
                      if (activeTarget == 0) sourceA = chosen else sourceB = chosen
                      showLibraryPickerFor = null
                    } else {
                      pickedDocForPage = doc
                    }
                  },
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(Icons.Outlined.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                      Text(doc.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                      Text(
                        text = pluralStringResource(R.plurals.pages_count, doc.pageCount, doc.pageCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().height(280.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(selectedDoc.pages.indices.toList(), key = { it }) { pageIdx ->
              val p = selectedDoc.pages[pageIdx]
              Surface(
                onClick = {
                  val chosen =
                    CompareSource.LibraryPage(
                      docId = selectedDoc.id,
                      docName = selectedDoc.name,
                      pageIndex = pageIdx,
                      fileName = p.fileName,
                      rotationDegrees = p.rotationDegrees,
                      effectiveFilter = p.effectiveFilter(selectedDoc.filter),
                    )
                  if (activeTarget == 0) sourceA = chosen else sourceB = chosen
                  pickedDocForPage = null
                  showLibraryPickerFor = null
                },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = stringResource(R.string.compare_page_item_label, pageIdx + 1),
                  modifier = Modifier.padding(14.dp),
                  fontWeight = FontWeight.Medium,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        if (selectedDoc != null) {
          TextButton(onClick = { pickedDocForPage = null }) {
            Text(stringResource(R.string.navigate_back))
          }
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            pickedDocForPage = null
            showLibraryPickerFor = null
          }
        ) {
          Text(stringResource(R.string.cancel))
        }
      },
      modifier = Modifier.testTag("compare_library_picker_dialog"),
    )
  }
}

@Composable
private fun SourcePickerCard(
  title: String,
  source: CompareSource?,
  tagPrefix: String,
  onPickLibrary: () -> Unit,
  onPickGallery: () -> Unit,
) {
  val summary =
    when (source) {
      is CompareSource.LibraryPage ->
        "${source.docName} — ${stringResource(R.string.compare_page_item_label, source.pageIndex + 1)}"
      is CompareSource.GalleryImage -> source.displayName
      null -> stringResource(R.string.compare_not_selected)
    }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = summary,
          style = MaterialTheme.typography.bodySmall,
          color =
            if (source != null) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(start = 12.dp),
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onPickLibrary,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("${tagPrefix}_pick_library"),
        ) {
          Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.compare_pick_library), maxLines = 1)
        }
        OutlinedButton(
          onClick = onPickGallery,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("${tagPrefix}_pick_gallery"),
        ) {
          Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.compare_pick_gallery), maxLines = 1)
        }
      }
    }
  }
}
