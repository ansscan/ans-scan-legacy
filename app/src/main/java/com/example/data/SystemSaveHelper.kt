package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.R
import com.example.model.SaveAsTreeFile
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SingleSafWriteOutcome(
  val success: Boolean,
  val displayName: String,
  val locationLabel: String,
)

data class FolderTreeWriteOutcome(
  val writtenCount: Int,
  val totalCount: Int,
  val folderLabel: String,
)

/**
 * Pure Android-SDK helper for writing single files via ACTION_CREATE_DOCUMENT URIs
 * and multi-file folder exports via ACTION_OPEN_DOCUMENT_TREE URIs using DocumentsContract.
 */
object SystemSaveHelper {

  suspend fun copyFileToDocumentUri(
    context: Context,
    sourceFilePath: String,
    destUri: Uri,
    fallbackName: String,
  ): SingleSafWriteOutcome =
    withContext(Dispatchers.IO) {
      val src = File(sourceFilePath)
      if (!src.exists() || src.length() <= 0L) {
        return@withContext SingleSafWriteOutcome(
          success = false,
          displayName = fallbackName,
          locationLabel = context.getString(R.string.save_as_location_chosen_fallback),
        )
      }
      val ok =
        try {
          context.contentResolver.openOutputStream(destUri)?.use { out ->
            FileInputStream(src).use { input ->
              input.copyTo(out)
              out.flush()
            }
            true
          } ?: false
        } catch (_: Exception) {
          false
        }
      val displayName = queryDisplayName(context, destUri) ?: fallbackName
      val locationLabel = describeDocumentLocation(context, destUri, isTree = false)
      SingleSafWriteOutcome(
        success = ok,
        displayName = displayName,
        locationLabel = locationLabel,
      )
    }

  suspend fun writeFilesToTreeUri(
    context: Context,
    treeUri: Uri,
    files: List<SaveAsTreeFile>,
  ): FolderTreeWriteOutcome =
    withContext(Dispatchers.IO) {
      val folderLabel = describeDocumentLocation(context, treeUri, isTree = true)
      if (files.isEmpty()) {
        return@withContext FolderTreeWriteOutcome(0, 0, folderLabel)
      }
      val resolver = context.contentResolver
      val parentUri =
        try {
          val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
          DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        } catch (_: Exception) {
          return@withContext FolderTreeWriteOutcome(0, files.size, folderLabel)
        }

      var written = 0
      files.forEach { item ->
        val src = File(item.sourceFilePath)
        if (!src.exists() || src.length() <= 0L) return@forEach
        val createdUri =
          try {
            DocumentsContract.createDocument(resolver, parentUri, item.mimeType, item.fileName)
          } catch (_: Exception) {
            null
          } ?: return@forEach

        val copied =
          try {
            resolver.openOutputStream(createdUri)?.use { out ->
              FileInputStream(src).use { input ->
                input.copyTo(out)
                out.flush()
              }
              true
            } ?: false
          } catch (_: Exception) {
            false
          }
        if (copied) {
          written++
        } else {
          try {
            DocumentsContract.deleteDocument(resolver, createdUri)
          } catch (_: Exception) {}
        }
      }

      FolderTreeWriteOutcome(
        writtenCount = written,
        totalCount = files.size,
        folderLabel = folderLabel,
      )
    }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
      context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
          } else null
        }
    } catch (_: Exception) {
      null
    }
  }

  private fun describeDocumentLocation(context: Context, uri: Uri, isTree: Boolean): String {
    val rawDocId =
      try {
        if (isTree) DocumentsContract.getTreeDocumentId(uri)
        else DocumentsContract.getDocumentId(uri)
      } catch (_: Exception) {
        uri.lastPathSegment
      }.orEmpty()

    if (rawDocId.contains(':')) {
      val volume = rawDocId.substringBefore(':')
      val relPath = rawDocId.substringAfter(':').trim('/')
      val folderPath =
        if (isTree) relPath
        else relPath.substringBeforeLast('/', missingDelimiterValue = "")
      val volumeLabel =
        if (volume.equals("primary", ignoreCase = true)) {
          context.getString(R.string.save_as_internal_storage)
        } else {
          volume
        }
      val cleanFolder = folderPath.replace("/", " / ")
      return if (cleanFolder.isNotBlank()) "$volumeLabel / $cleanFolder" else volumeLabel
    }

    if (rawDocId.isNotBlank() && !rawDocId.all { it.isDigit() }) {
      val dirPart =
        if (isTree) rawDocId.trim('/')
        else rawDocId.substringBeforeLast('/', missingDelimiterValue = "").trim('/')
      if (dirPart.isNotBlank()) return dirPart.replace("/", " / ")
    }

    return context.getString(R.string.save_as_location_chosen_fallback)
  }
}
