package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SaveAsMode
import com.example.model.ScannedDocument

@Composable
fun SaveAsChooserDialog(
  document: ScannedDocument,
  onDismiss: () -> Unit,
  onSelectMode: (SaveAsMode) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Outlined.FolderOpen,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(stringResource(R.string.save_as_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = document.name,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = stringResource(R.string.save_as_dialog_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))

        SaveAsChoiceCard(
          icon = Icons.Outlined.PictureAsPdf,
          label = stringResource(R.string.save_as_single_pdf),
          onClick = { onSelectMode(SaveAsMode.SINGLE_PDF) },
          tag = "save_as_single_pdf_option",
        )
        SaveAsChoiceCard(
          icon = Icons.Outlined.Image,
          label = stringResource(R.string.save_as_single_jpg),
          onClick = { onSelectMode(SaveAsMode.SINGLE_JPG) },
          tag = "save_as_single_jpg_option",
        )
        SaveAsChoiceCard(
          icon = Icons.Outlined.CreateNewFolder,
          label = stringResource(R.string.save_as_folder_jpgs, document.pageCount),
          onClick = { onSelectMode(SaveAsMode.FOLDER_JPGS) },
          tag = "save_as_folder_jpgs_option",
        )
        SaveAsChoiceCard(
          icon = Icons.Outlined.CreateNewFolder,
          label = stringResource(R.string.save_as_folder_pdfs, document.pageCount),
          onClick = { onSelectMode(SaveAsMode.FOLDER_PDFS) },
          tag = "save_as_folder_pdfs_option",
        )
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.height(48.dp).testTag("save_as_cancel_button"),
      ) {
        Text(stringResource(R.string.cancel))
      }
    },
    modifier = Modifier.testTag("save_as_chooser_dialog"),
  )
}

@Composable
private fun SaveAsChoiceCard(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  tag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().testTag(tag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
    }
  }
}
