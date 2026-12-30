package com.example.data

import android.content.Context
import com.example.model.DefaultExportFormat
import com.example.model.ExportResolution
import com.example.model.PageOrientation
import com.example.model.ScanFilter

class ScannerDefaultsPreferences(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getDefaultFilter(): ScanFilter? {
    val key = prefs.getString(KEY_DEFAULT_FILTER, null) ?: return null
    return ScanFilter.fromKey(key)
  }

  fun setDefaultFilter(filter: ScanFilter?) {
    prefs.edit().apply {
      if (filter == null) remove(KEY_DEFAULT_FILTER)
      else putString(KEY_DEFAULT_FILTER, filter.name)
    }.apply()
  }

  fun getDefaultExportResolution(): ExportResolution {
    val key = prefs.getString(KEY_DEFAULT_EXPORT_RESOLUTION, null)
    return ExportResolution.fromKey(key)
  }

  fun setDefaultExportResolution(resolution: ExportResolution) {
    prefs.edit().putString(KEY_DEFAULT_EXPORT_RESOLUTION, resolution.name).apply()
  }

  fun getDefaultExportFormat(): DefaultExportFormat {
    val key = prefs.getString(KEY_DEFAULT_EXPORT_FORMAT, null)
    return DefaultExportFormat.fromKey(key)
  }

  fun setDefaultExportFormat(format: DefaultExportFormat) {
    prefs.edit().putString(KEY_DEFAULT_EXPORT_FORMAT, format.name).apply()
  }

  fun getDefaultCompressTargetBytes(): Long? {
    val b = prefs.getLong(KEY_DEFAULT_COMPRESS_BYTES, -1L)
    return if (b > 0L) b else null
  }

  fun setDefaultCompressTargetBytes(bytes: Long?) {
    prefs.edit().apply {
      if (bytes == null || bytes <= 0L) remove(KEY_DEFAULT_COMPRESS_BYTES)
      else putLong(KEY_DEFAULT_COMPRESS_BYTES, bytes)
    }.apply()
  }

  fun getDefaultPageOrientation(): PageOrientation {
    val key = prefs.getString(KEY_DEFAULT_PAGE_ORIENTATION, null)
    return PageOrientation.fromKey(key)
  }

  fun setDefaultPageOrientation(orientation: PageOrientation) {
    prefs.edit().putString(KEY_DEFAULT_PAGE_ORIENTATION, orientation.name).apply()
  }

  fun hasAnyCustomDefault(): Boolean =
    prefs.contains(KEY_DEFAULT_FILTER) ||
      (prefs.contains(KEY_DEFAULT_EXPORT_RESOLUTION) && getDefaultExportResolution() != ExportResolution.HIGH) ||
      (prefs.contains(KEY_DEFAULT_EXPORT_FORMAT) && getDefaultExportFormat() != DefaultExportFormat.PDF) ||
      prefs.contains(KEY_DEFAULT_COMPRESS_BYTES) ||
      (prefs.contains(KEY_DEFAULT_PAGE_ORIENTATION) && getDefaultPageOrientation() != PageOrientation.PORTRAIT)

  fun resetDefaults() {
    prefs.edit().clear().apply()
  }

  companion object {
    private const val PREFS_NAME = "ans_scan_defaults_prefs"
    private const val KEY_DEFAULT_FILTER = "default_filter"
    private const val KEY_DEFAULT_EXPORT_RESOLUTION = "default_export_resolution"
    private const val KEY_DEFAULT_EXPORT_FORMAT = "default_export_format"
    private const val KEY_DEFAULT_COMPRESS_BYTES = "default_compress_bytes"
    private const val KEY_DEFAULT_PAGE_ORIENTATION = "default_page_orientation"
  }
}
