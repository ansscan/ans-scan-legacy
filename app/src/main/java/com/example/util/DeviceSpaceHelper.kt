package com.example.util

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.Locale

object DeviceSpaceHelper {
  const val LOW_SPACE_THRESHOLD_BYTES: Long = 500L * 1024L * 1024L // 500 MB
  private const val MIN_EXPORT_BUFFER_BYTES: Long = 2L * 1024L * 1024L // 2 MB

  fun getFreeSpaceBytes(context: Context? = null): Long {
    return try {
      val path = context?.filesDir?.absolutePath ?: Environment.getDataDirectory().absolutePath
      val stat = StatFs(path)
      stat.availableBlocksLong * stat.blockSizeLong
    } catch (_: Exception) {
      Long.MAX_VALUE
    }
  }

  fun isLowSpace(freeBytes: Long): Boolean = freeBytes < LOW_SPACE_THRESHOLD_BYTES

  /**
   * Honest estimate of temporary + final bytes needed for an export based on real page files.
   */
  fun estimateExportRequiredBytes(
    pageFiles: List<File>,
    multiplier: Double = 1.25,
    extraBufferBytes: Long = MIN_EXPORT_BUFFER_BYTES,
  ): Long {
    var totalSourceBytes = 0L
    pageFiles.forEach { file ->
      if (file.exists() && file.isFile) {
        totalSourceBytes += file.length().coerceAtLeast(0L)
      }
    }
    return (totalSourceBytes * multiplier).toLong().coerceAtLeast(0L) + extraBufferBytes
  }

  fun estimateCompressRequiredBytes(
    pageFiles: List<File>,
    targetBytes: Long,
  ): Long {
    val sourceBytes =
      pageFiles.sumOf { file ->
        if (file.exists() && file.isFile) file.length().coerceAtLeast(0L) else 0L
      }
    // Compressor holds candidate pass files alongside the final copy briefly.
    val workingSet = maxOf(targetBytes * 2L, sourceBytes + MIN_EXPORT_BUFFER_BYTES)
    return workingSet.coerceAtLeast(MIN_EXPORT_BUFFER_BYTES)
  }

  fun formatMb(bytes: Long): String {
    val mb = bytes.coerceAtLeast(0L).toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f", mb)
  }
}
