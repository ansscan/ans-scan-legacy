package com.example.model

import androidx.annotation.StringRes
import com.example.R

const val MAX_DOCUMENT_PAGES = 50

enum class MainTab(@param:StringRes val labelRes: Int) {
  HOME(R.string.nav_home),
  FILES(R.string.nav_files),
  TOOLS(R.string.nav_tools),
  ME(R.string.nav_me),
}

enum class ScanFilter(@param:StringRes val labelRes: Int) {
  ORIGINAL(R.string.filter_original),
  AUTO(R.string.filter_auto),
  GRAYSCALE(R.string.filter_grayscale),
  BLACK_AND_WHITE(R.string.filter_bw);

  companion object {
    fun fromKey(key: String?): ScanFilter =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: ORIGINAL
  }
}

data class ScannedPage(
  val id: String,
  val fileName: String,
  val rotationDegrees: Int = 0,
  val filterOverride: ScanFilter? = null,
  val label: String? = null,
) {
  fun effectiveFilter(documentFilter: ScanFilter): ScanFilter = filterOverride ?: documentFilter
}

data class ScannedDocument(
  val id: String,
  val name: String,
  val folder: String?,
  val createdAt: Long,
  val filter: ScanFilter = ScanFilter.ORIGINAL,
  val pages: List<ScannedPage> = emptyList(),
) {
  val pageCount: Int
    get() = pages.size
}

data class StorageStats(
  val documentCount: Int = 0,
  val totalPages: Int = 0,
  val libraryBytes: Long = 0L,
  val exportsBytes: Long = 0L,
) {
  val totalBytes: Long
    get() = libraryBytes + exportsBytes
}

sealed interface PendingShare {
  val filePaths: List<String>

  data class Pdf(val filePath: String, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = listOf(filePath)
  }

  data class PdfList(val paths: List<String>, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = paths
  }

  data class Jpegs(val paths: List<String>, val displayName: String) : PendingShare {
    override val filePaths: List<String>
      get() = paths
  }
}

enum class SaveAction {
  LIBRARY_ONLY,
  EXPORT_PDF,
  EXPORT_JPG,
  OPEN_SHARE_SHEET,
}

enum class IdCardSide {
  FRONT,
  BACK,
}

enum class ScanLaunchMode {
  NEW_DOCUMENT,
  APPEND_TO_DRAFT,
  ID_CARD_FRONT,
  ID_CARD_BACK,
}
