package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CorrespondenceEntry
import com.example.model.CorrespondenceStatus
import com.example.model.CorrespondenceType
import com.example.util.ArabicUtils
import java.util.Calendar
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorrespondenceScreen(
  entries: List<CorrespondenceEntry>,
  onBack: () -> Unit,
  onSaveEntry: (entry: CorrespondenceEntry, isEdit: Boolean) -> Unit,
  onDeleteEntry: (String) -> Unit,
  onExportPdf: (List<CorrespondenceEntry>) -> Unit,
  onExportXlsx: (List<CorrespondenceEntry>) -> Unit,
) {
  BackHandler(onBack = onBack)

  var searchQuery by remember { mutableStateOf("") }
  var statusFilter by remember { mutableStateOf<CorrespondenceStatus?>(null) }
  var sortNewestFirst by remember { mutableStateOf(true) }
  var showOverflow by remember { mutableStateOf(false) }

  var editingEntry by remember { mutableStateOf<CorrespondenceEntry?>(null) }
  var showEditorDialog by remember { mutableStateOf(false) }
  var pendingDelete by remember { mutableStateOf<CorrespondenceEntry?>(null) }

  val outgoingCount = entries.count { it.type == CorrespondenceType.OUTGOING }
  val incomingCount = entries.count { it.type == CorrespondenceType.INCOMING }
  val awaitingCount = entries.count { it.status == CorrespondenceStatus.AWAITING_REPLY }

  val filteredEntries =
    remember(entries, searchQuery, statusFilter, sortNewestFirst) {
      val q = ArabicUtils.normalizeArabic(searchQuery)
      entries
        .filter { e -> statusFilter == null || e.status == statusFilter }
        .filter { e ->
          if (q.isEmpty()) true
          else {
            ArabicUtils.normalizeArabic(e.number).contains(q) ||
              ArabicUtils.normalizeArabic(e.subject).contains(q) ||
              ArabicUtils.normalizeArabic(e.entity).contains(q)
          }
        }
        .let { list ->
          if (sortNewestFirst) list.sortedByDescending { it.dateEpochMs }
          else list.sortedBy { it.dateEpochMs }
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
            actionIconContentColor = MaterialTheme.colorScheme.onSurface,
          ),
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("corr_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.corr_screen_title),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        actions = {
          Box {
            IconButton(
              onClick = { showOverflow = true },
              modifier = Modifier.testTag("corr_export_menu_button"),
            ) {
              Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more_options))
            }
            DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.corr_export_pdf)) },
                leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                onClick = {
                  showOverflow = false
                  onExportPdf(filteredEntries)
                },
                modifier = Modifier.testTag("corr_export_pdf_item"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.corr_export_xlsx)) },
                leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                onClick = {
                  showOverflow = false
                  onExportXlsx(filteredEntries)
                },
                modifier = Modifier.testTag("corr_export_xlsx_item"),
              )
            }
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingEntry = null
          showEditorDialog = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("corr_add_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.corr_add_button))
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
      ) {
        // Count summary line («صادر: X — وارد: Y — منتظر رد: Z»)
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("corr_summary_card"),
          shape = RoundedCornerShape(16.dp),
        ) {
          Text(
            text =
              stringResource(
                R.string.corr_summary_line,
                ArabicUtils.toArabicIndicDigits(outgoingCount),
                ArabicUtils.toArabicIndicDigits(incomingCount),
                ArabicUtils.toArabicIndicDigits(awaitingCount),
              ),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
          )
        }

        // Search input
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text(stringResource(R.string.corr_search_hint)) },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(
                onClick = { searchQuery = "" },
                modifier = Modifier.testTag("corr_clear_search_button"),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear_search))
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("corr_search_input"),
        )

        // Status filter chips + Sort toggle
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilterChip(
            selected = statusFilter == null,
            onClick = { statusFilter = null },
            label = { Text(stringResource(R.string.corr_filter_all)) },
            modifier = Modifier.testTag("corr_filter_all"),
          )
          CorrespondenceStatus.entries.forEach { st ->
            FilterChip(
              selected = statusFilter == st,
              onClick = { statusFilter = if (statusFilter == st) null else st },
              label = { Text(stringResource(st.labelRes)) },
              modifier = Modifier.testTag("corr_filter_${st.name.lowercase()}"),
            )
          }
          FilterChip(
            selected = !sortNewestFirst,
            onClick = { sortNewestFirst = !sortNewestFirst },
            leadingIcon = {
              Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = {
              Text(
                stringResource(
                  if (sortNewestFirst) R.string.corr_sort_newest else R.string.corr_sort_oldest
                )
              )
            },
            modifier = Modifier.testTag("corr_sort_toggle"),
          )
        }

        // Quick export buttons row
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = { onExportPdf(filteredEntries) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("corr_export_pdf_button"),
          ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.corr_export_pdf), maxLines = 1)
          }
          OutlinedButton(
            onClick = { onExportXlsx(filteredEntries) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("corr_export_xlsx_button"),
          ) {
            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.corr_export_xlsx), maxLines = 1)
          }
        }

        Spacer(Modifier.height(6.dp))

        if (filteredEntries.isEmpty()) {
          Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text =
                  stringResource(
                    if (entries.isEmpty()) R.string.corr_empty_title else R.string.corr_no_results
                  ),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
              )
              if (entries.isEmpty()) {
                Text(
                  text = stringResource(R.string.corr_empty_subtitle),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("corr_entries_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(filteredEntries, key = { it.id }) { entry ->
              CorrespondenceEntryCard(
                entry = entry,
                onEdit = {
                  editingEntry = entry
                  showEditorDialog = true
                },
                onDelete = { pendingDelete = entry },
              )
            }
          }
        }
      }
    }
  }

  if (showEditorDialog) {
    CorrespondenceEditorDialog(
      initial = editingEntry,
      onDismiss = { showEditorDialog = false },
      onConfirm = { saved, isEdit ->
        showEditorDialog = false
        onSaveEntry(saved, isEdit)
      },
    )
  }

  pendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      title = { Text(stringResource(R.string.corr_delete_title)) },
      text = {
        Text(
          stringResource(
            R.string.corr_delete_message,
            target.number.ifBlank { target.subject.ifBlank { target.entity } },
          )
        )
      },
      confirmButton = {
        Button(
          onClick = {
            pendingDelete = null
            onDeleteEntry(target.id)
          },
          modifier = Modifier.testTag("corr_confirm_delete_button"),
        ) {
          Text(stringResource(R.string.delete))
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) {
          Text(stringResource(R.string.cancel))
        }
      },
      modifier = Modifier.testTag("corr_delete_dialog"),
    )
  }
}

@Composable
private fun CorrespondenceEntryCard(
  entry: CorrespondenceEntry,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val statusColor =
    when (entry.status) {
      CorrespondenceStatus.AWAITING_REPLY -> Color(0xFFF59E0B)
      CorrespondenceStatus.REPLIED -> Color(0xFF19C396)
      CorrespondenceStatus.CLOSED -> Color(0xFF9AA0A6)
    }
  val typeColor =
    if (entry.type == CorrespondenceType.OUTGOING) Color(0xFF38BDF8) else Color(0xFFA78BFA)

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth().testTag("corr_entry_card_${entry.id}"),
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          Surface(shape = RoundedCornerShape(8.dp), color = typeColor.copy(alpha = 0.16f)) {
            Text(
              text = stringResource(entry.type.labelRes),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = typeColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.16f)) {
            Text(
              text = stringResource(entry.status.labelRes),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = statusColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
        Text(
          text = ArabicUtils.formatArabicDate(entry.dateEpochMs),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (entry.number.isNotBlank() || entry.entity.isNotBlank()) {
        Text(
          text = listOfNotNull(entry.number.takeIf { it.isNotBlank() }, entry.entity.takeIf { it.isNotBlank() }).joinToString(" • "),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (entry.subject.isNotBlank()) {
        Text(
          text = entry.subject,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (entry.attachments.isNotBlank()) {
        Text(
          text = "${stringResource(R.string.corr_field_attachments)}: ${entry.attachments}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (entry.notes.isNotBlank()) {
        Text(
          text = entry.notes,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        IconButton(onClick = onEdit, modifier = Modifier.testTag("corr_edit_${entry.id}")) {
          Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.corr_edit_title))
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag("corr_delete_${entry.id}")) {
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

@Composable
private fun CorrespondenceEditorDialog(
  initial: CorrespondenceEntry?,
  onDismiss: () -> Unit,
  onConfirm: (CorrespondenceEntry, Boolean) -> Unit,
) {
  val context = LocalContext.current
  val isEdit = initial != null

  var type by remember { mutableStateOf(initial?.type ?: CorrespondenceType.OUTGOING) }
  var number by remember { mutableStateOf(initial?.number.orEmpty()) }
  var dateMs by remember { mutableLongStateOf(initial?.dateEpochMs ?: System.currentTimeMillis()) }
  var entity by remember { mutableStateOf(initial?.entity.orEmpty()) }
  var subject by remember { mutableStateOf(initial?.subject.orEmpty()) }
  var attachments by remember { mutableStateOf(initial?.attachments.orEmpty()) }
  var status by remember { mutableStateOf(initial?.status ?: CorrespondenceStatus.AWAITING_REPLY) }
  var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

  val openDatePicker = {
    val cal = Calendar.getInstance().apply { timeInMillis = dateMs }
    DatePickerDialog(
      context,
      { _, year, month, day ->
        cal.set(year, month, day, 12, 0, 0)
        dateMs = cal.timeInMillis
      },
      cal.get(Calendar.YEAR),
      cal.get(Calendar.MONTH),
      cal.get(Calendar.DAY_OF_MONTH),
    ).show()
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(stringResource(if (isEdit) R.string.corr_edit_title else R.string.corr_add_title))
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(stringResource(R.string.corr_field_type), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CorrespondenceType.entries.forEach { t ->
            FilterChip(
              selected = type == t,
              onClick = { type = t },
              label = { Text(stringResource(t.labelRes)) },
              modifier = Modifier.testTag("corr_editor_type_${t.name.lowercase()}"),
            )
          }
        }

        OutlinedTextField(
          value = number,
          onValueChange = { number = it },
          label = { Text(stringResource(R.string.corr_field_number)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("corr_editor_number"),
        )

        OutlinedButton(
          onClick = openDatePicker,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("corr_editor_date_button"),
        ) {
          Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            "${stringResource(R.string.corr_field_date)}: ${ArabicUtils.formatArabicDate(dateMs)}"
          )
        }

        OutlinedTextField(
          value = entity,
          onValueChange = { entity = it },
          label = { Text(stringResource(R.string.corr_field_entity)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("corr_editor_entity"),
        )
        OutlinedTextField(
          value = subject,
          onValueChange = { subject = it },
          label = { Text(stringResource(R.string.corr_field_subject)) },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("corr_editor_subject"),
        )
        OutlinedTextField(
          value = attachments,
          onValueChange = { attachments = it },
          label = { Text(stringResource(R.string.corr_field_attachments)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("corr_editor_attachments"),
        )

        Text(stringResource(R.string.corr_field_status), style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CorrespondenceStatus.entries.forEach { st ->
            FilterChip(
              selected = status == st,
              onClick = { status = st },
              label = { Text(stringResource(st.labelRes)) },
              modifier = Modifier.testTag("corr_editor_status_${st.name.lowercase()}"),
            )
          }
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text(stringResource(R.string.corr_field_notes)) },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("corr_editor_notes"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val entry =
            CorrespondenceEntry(
              id = initial?.id ?: UUID.randomUUID().toString(),
              type = type,
              number = number.trim(),
              dateEpochMs = dateMs,
              entity = entity.trim(),
              subject = subject.trim(),
              attachments = attachments.trim(),
              status = status,
              notes = notes.trim(),
              createdAt = initial?.createdAt ?: System.currentTimeMillis(),
              updatedAt = System.currentTimeMillis(),
            )
          onConfirm(entry, isEdit)
        },
        modifier = Modifier.testTag("corr_editor_save_button"),
      ) {
        Text(stringResource(R.string.save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("corr_editor_dialog"),
  )
}
