package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FilledInspectionRecord
import com.example.model.InspectionFieldKey
import com.example.model.InspectionTemplate
import com.example.util.ArabicUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectionTemplatesScreen(
  templates: List<InspectionTemplate>,
  records: List<FilledInspectionRecord>,
  onBack: () -> Unit,
  onSelectTemplate: (InspectionTemplate) -> Unit,
  onCreateCustomTemplate: (name: String, fields: List<InspectionFieldKey>, checklist: List<String>) -> Unit,
  onDeleteCustomTemplate: (String) -> Unit,
  onOpenRecord: (FilledInspectionRecord) -> Unit,
  onExportRecordPdf: (FilledInspectionRecord, Boolean) -> Unit,
  onDeleteRecord: (String) -> Unit,
) {
  BackHandler(onBack = onBack)

  var selectedTab by remember { mutableIntStateOf(0) } // 0 = templates, 1 = saved records
  var showCreateDialog by remember { mutableStateOf(false) }
  var pendingDeleteTemplate by remember { mutableStateOf<InspectionTemplate?>(null) }
  var pendingDeleteRecord by remember { mutableStateOf<FilledInspectionRecord?>(null) }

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
          IconButton(onClick = onBack, modifier = Modifier.testTag("tmpl_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.tmpl_screen_title),
            style = MaterialTheme.typography.titleLarge,
          )
        },
      )
    },
    floatingActionButton = {
      if (selectedTab == 0) {
        FloatingActionButton(
          onClick = { showCreateDialog = true },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("tmpl_create_custom_fab"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.tmpl_create_custom_button))
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
        // Tab switcher chips
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            label = { Text(stringResource(R.string.tmpl_tab_templates)) },
            modifier = Modifier.testTag("tmpl_tab_templates"),
          )
          FilterChip(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            label = {
              Text("${stringResource(R.string.tmpl_tab_records)} (${ArabicUtils.toArabicIndicDigits(records.size)})")
            },
            modifier = Modifier.testTag("tmpl_tab_records"),
          )
        }

        if (selectedTab == 0) {
          LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("tmpl_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(templates, key = { it.id }) { tmpl ->
              Surface(
                onClick = { onSelectTemplate(tmpl) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("tmpl_card_${tmpl.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(46.dp)
                        .background(
                          color = if (tmpl.isBuiltIn) Color(0x2619C396) else Color(0x2638BDF8),
                          shape = RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Assignment,
                      contentDescription = null,
                      tint = if (tmpl.isBuiltIn) MaterialTheme.colorScheme.primary else Color(0xFF38BDF8),
                    )
                  }
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = tmpl.name,
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (tmpl.isBuiltIn) Color(0x2219C396) else Color(0x2238BDF8),
                      ) {
                        Text(
                          text =
                            stringResource(
                              if (tmpl.isBuiltIn) R.string.tmpl_builtin_badge else R.string.tmpl_custom_badge
                            ),
                          style = MaterialTheme.typography.labelSmall,
                          color = if (tmpl.isBuiltIn) MaterialTheme.colorScheme.primary else Color(0xFF38BDF8),
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                      }
                      Text(
                        text = stringResource(R.string.tmpl_fields_count, tmpl.fields.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  if (!tmpl.isBuiltIn) {
                    IconButton(
                      onClick = { pendingDeleteTemplate = tmpl },
                      modifier = Modifier.testTag("tmpl_delete_${tmpl.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error,
                      )
                    }
                  }
                }
              }
            }
          }
        } else {
          if (records.isEmpty()) {
            Box(
              modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = stringResource(R.string.tmpl_record_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.weight(1f).fillMaxWidth().testTag("tmpl_records_list"),
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(records, key = { it.id }) { rec ->
                val facility = rec.fieldValues[InspectionFieldKey.FACILITY_NAME.name].orEmpty()
                val dateStr =
                  rec.fieldValues[InspectionFieldKey.DATE.name].orEmpty()
                    .ifBlank { ArabicUtils.formatArabicDate(rec.updatedAt) }
                Surface(
                  shape = RoundedCornerShape(20.dp),
                  color = MaterialTheme.colorScheme.surface,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                  modifier = Modifier.fillMaxWidth().testTag("tmpl_record_card_${rec.id}"),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = rec.templateName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (facility.isNotBlank()) {
                      Text(
                        text = facility,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    if (rec.checkedItems.isNotEmpty()) {
                      Text(
                        text = stringResource(R.string.tmpl_violations_count, rec.checkedItems.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFF87171),
                      )
                    }
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.End,
                    ) {
                      IconButton(
                        onClick = { onOpenRecord(rec) },
                        modifier = Modifier.testTag("tmpl_record_edit_${rec.id}"),
                      ) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.tmpl_fill_button))
                      }
                      IconButton(
                        onClick = { onExportRecordPdf(rec, false) },
                        modifier = Modifier.testTag("tmpl_record_pdf_${rec.id}"),
                      ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = stringResource(R.string.tmpl_export_pdf_button))
                      }
                      IconButton(
                        onClick = { onExportRecordPdf(rec, true) },
                        modifier = Modifier.testTag("tmpl_record_print_${rec.id}"),
                      ) {
                        Icon(Icons.Outlined.Print, contentDescription = stringResource(R.string.tmpl_print_button))
                      }
                      IconButton(
                        onClick = { pendingDeleteRecord = rec },
                        modifier = Modifier.testTag("tmpl_record_delete_${rec.id}"),
                      ) {
                        Icon(
                          Icons.Outlined.DeleteOutline,
                          contentDescription = stringResource(R.string.delete),
                          tint = MaterialTheme.colorScheme.error,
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
  }

  if (showCreateDialog) {
    CreateCustomTemplateDialog(
      onDismiss = { showCreateDialog = false },
      onCreate = { name, fields, checks ->
        showCreateDialog = false
        onCreateCustomTemplate(name, fields, checks)
      },
    )
  }

  pendingDeleteTemplate?.let { tmpl ->
    AlertDialog(
      onDismissRequest = { pendingDeleteTemplate = null },
      title = { Text(stringResource(R.string.tmpl_delete_template_title)) },
      text = { Text(stringResource(R.string.tmpl_delete_template_message, tmpl.name)) },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteTemplate = null
            onDeleteCustomTemplate(tmpl.id)
          },
          modifier = Modifier.testTag("tmpl_confirm_delete_template"),
        ) {
          Text(stringResource(R.string.delete))
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteTemplate = null }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  pendingDeleteRecord?.let { rec ->
    AlertDialog(
      onDismissRequest = { pendingDeleteRecord = null },
      title = { Text(stringResource(R.string.tmpl_delete_record_title)) },
      text = {
        Text(
          stringResource(
            R.string.tmpl_delete_record_message,
            rec.fieldValues[InspectionFieldKey.FACILITY_NAME.name]?.takeIf { it.isNotBlank() } ?: rec.templateName,
          )
        )
      },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteRecord = null
            onDeleteRecord(rec.id)
          },
          modifier = Modifier.testTag("tmpl_confirm_delete_record"),
        ) {
          Text(stringResource(R.string.delete))
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteRecord = null }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

@Composable
private fun CreateCustomTemplateDialog(
  onDismiss: () -> Unit,
  onCreate: (name: String, fields: List<InspectionFieldKey>, checklist: List<String>) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  val selectedFields =
    remember {
      mutableStateMapOf<InspectionFieldKey, Boolean>().apply {
        InspectionFieldKey.entries.forEach { put(it, true) }
      }
    }
  var checklistText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.tmpl_create_custom_title)) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.tmpl_custom_name_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("tmpl_custom_name_input"),
        )
        Text(
          text = stringResource(R.string.tmpl_custom_fields_label),
          style = MaterialTheme.typography.labelLarge,
        )
        InspectionFieldKey.entries.forEach { key ->
          val checked = selectedFields[key] == true
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { selectedFields[key] = !checked }
                .padding(vertical = 2.dp)
                .testTag("tmpl_custom_field_${key.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(checked = checked, onCheckedChange = { selectedFields[key] = it })
            Text(stringResource(key.labelRes), style = MaterialTheme.typography.bodyMedium)
          }
        }
        OutlinedTextField(
          value = checklistText,
          onValueChange = { checklistText = it },
          label = { Text(stringResource(R.string.tmpl_custom_checklist_label)) },
          minLines = 2,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("tmpl_custom_checklist_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val fields = InspectionFieldKey.entries.filter { selectedFields[it] == true }
          val checklist =
            checklistText.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
          onCreate(name.trim(), fields, checklist)
        },
        modifier = Modifier.testTag("tmpl_custom_save_button"),
      ) {
        Text(stringResource(R.string.save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("tmpl_create_custom_dialog"),
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateFillerScreen(
  template: InspectionTemplate,
  existingRecord: FilledInspectionRecord?,
  onBack: () -> Unit,
  onSaveRecord: (
    fieldValues: Map<String, String>,
    checkedItems: List<String>,
    uncheckedItems: List<String>,
    signatureBitmap: Bitmap?,
  ) -> Unit,
  onExportPdf: (
    fieldValues: Map<String, String>,
    checkedItems: List<String>,
    uncheckedItems: List<String>,
    signatureBitmap: Bitmap?,
    printAfter: Boolean,
  ) -> Unit,
) {
  BackHandler(onBack = onBack)

  val defaultDate = remember { ArabicUtils.formatArabicDate(System.currentTimeMillis()) }
  val fieldValues =
    remember(template.id, existingRecord?.id) {
      mutableStateMapOf<InspectionFieldKey, String>().apply {
        template.fields.forEach { key ->
          val initial =
            existingRecord?.fieldValues?.get(key.name)
              ?: if (key == InspectionFieldKey.DATE) defaultDate else ""
          put(key, initial)
        }
      }
    }

  val checkedMap =
    remember(template.id, existingRecord?.id) {
      mutableStateMapOf<String, Boolean>().apply {
        template.checklistItems.forEach { item ->
          put(item, existingRecord?.checkedItems?.contains(item) == true)
        }
      }
    }

  // Signature pad state (optional, only rendered when template includes SIGNATURE)
  val strokes = remember { mutableStateListOf<List<Offset>>() }
  var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
  var padSize by remember { mutableStateOf(IntSize.Zero) }

  val renderSignatureBitmap: () -> Bitmap? = {
    if (strokes.isEmpty() || padSize.width <= 0 || padSize.height <= 0) {
      null
    } else {
      val bmp = Bitmap.createBitmap(padSize.width, padSize.height, Bitmap.Config.ARGB_8888)
      val c = AndroidCanvas(bmp)
      c.drawColor(AndroidColor.TRANSPARENT)
      val p =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF111827.toInt()
          style = Paint.Style.STROKE
          strokeWidth = 6f
          strokeCap = Paint.Cap.ROUND
          strokeJoin = Paint.Join.ROUND
        }
      strokes.forEach { pts ->
        if (pts.size < 2) return@forEach
        val path = AndroidPath()
        path.moveTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
          path.lineTo(pts[i].x, pts[i].y)
        }
        c.drawPath(path, p)
      }
      bmp
    }
  }

  val buildPayload = {
    val map = mutableMapOf<String, String>()
    template.fields.forEach { key ->
      map[key.name] = fieldValues[key].orEmpty()
    }
    val checked = template.checklistItems.filter { checkedMap[it] == true }
    val unchecked = template.checklistItems.filter { checkedMap[it] != true }
    Triple(map, checked, unchecked)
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
          IconButton(onClick = onBack, modifier = Modifier.testTag("tmpl_filler_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = template.name,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
            .testTag("tmpl_filler_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Dynamic text fields
        template.fields.forEach { key ->
          if (key == InspectionFieldKey.SIGNATURE) return@forEach
          val multiline = key == InspectionFieldKey.NOTES || key == InspectionFieldKey.DECISION
          OutlinedTextField(
            value = fieldValues[key].orEmpty(),
            onValueChange = { fieldValues[key] = it },
            label = { Text(stringResource(key.labelRes)) },
            singleLine = !multiline,
            minLines = if (multiline) 2 else 1,
            maxLines = if (multiline) 5 else 1,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("tmpl_input_${key.name.lowercase()}"),
          )
        }

        // Checklist checkboxes
        if (template.checklistItems.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = stringResource(R.string.tmpl_checklist_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp),
              )
              template.checklistItems.forEachIndexed { idx, item ->
                val isChecked = checkedMap[item] == true
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(10.dp))
                      .clickable { checkedMap[item] = !isChecked }
                      .padding(vertical = 2.dp)
                      .testTag("tmpl_check_$idx"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Checkbox(
                    checked = isChecked,
                    onCheckedChange = { checkedMap[item] = it },
                  )
                  Text(
                    text = item,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }

        // Signature pad (if included in template)
        if (template.fields.contains(InspectionFieldKey.SIGNATURE)) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.tmpl_field_signature),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
                TextButton(
                  onClick = {
                    strokes.clear()
                    currentStroke = emptyList()
                  },
                  modifier = Modifier.testTag("tmpl_sig_clear_button"),
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(stringResource(R.string.redaction_clear_all))
                }
              }
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(12.dp))
                    .onSizeChanged { padSize = it }
                    .pointerInput(Unit) {
                      detectDragGestures(
                        onDragStart = { start -> currentStroke = listOf(start) },
                        onDrag = { change, _ ->
                          change.consume()
                          currentStroke = currentStroke + change.position
                        },
                        onDragEnd = {
                          if (currentStroke.size >= 2) strokes.add(currentStroke)
                          currentStroke = emptyList()
                        },
                        onDragCancel = { currentStroke = emptyList() },
                      )
                    }
                    .testTag("tmpl_signature_pad"),
                contentAlignment = Alignment.Center,
              ) {
                if (strokes.isEmpty() && currentStroke.isEmpty()) {
                  Text(
                    text = stringResource(R.string.receipt_signature_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF6B7280),
                  )
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val drawPath: (List<Offset>) -> Unit = { pts ->
                    if (pts.size >= 2) {
                      val p = Path()
                      p.moveTo(pts.first().x, pts.first().y)
                      for (i in 1 until pts.size) p.lineTo(pts[i].x, pts[i].y)
                      drawPath(
                        path = p,
                        color = Color(0xFF111827),
                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                      )
                    }
                  }
                  strokes.forEach(drawPath)
                  drawPath(currentStroke)
                }
              }
            }
          }
        }

        // Actions: Save Record, Export PDF, Print
        Button(
          onClick = {
            val (values, checked, unchecked) = buildPayload()
            onSaveRecord(values, checked, unchecked, renderSignatureBitmap())
          },
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("tmpl_save_record_button"),
        ) {
          Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.tmpl_save_record_button))
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = {
              val (values, checked, unchecked) = buildPayload()
              onExportPdf(values, checked, unchecked, renderSignatureBitmap(), false)
            },
            modifier = Modifier.weight(1f).height(50.dp).testTag("tmpl_export_pdf_button"),
          ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.tmpl_export_pdf_button))
          }
          OutlinedButton(
            onClick = {
              val (values, checked, unchecked) = buildPayload()
              onExportPdf(values, checked, unchecked, renderSignatureBitmap(), true)
            },
            modifier = Modifier.weight(1f).height(50.dp).testTag("tmpl_print_button"),
          ) {
            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.tmpl_print_button))
          }
        }

        Spacer(Modifier.height(20.dp))
      }
    }
  }
}
