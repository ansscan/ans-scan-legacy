package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.model.DuplicateGroup
import com.example.model.DuplicateMatchType
import com.example.model.DuplicatesScanSummary
import com.example.model.ScannedDocument
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DuplicateDetectionHelper {

  data class PageFingerprint(
    val fileSha256: String?,
    val dHash: Long?,
    val aspectRatio: Float,
    val fileSizeBytes: Long,
  )

  /**
   * Computes SHA-256 and a 64-bit dHash (difference hash) on a downscaled 9x8 luminance matrix.
   */
  fun computePageFingerprint(pageFile: File): PageFingerprint {
    if (!pageFile.exists() || pageFile.length() == 0L) {
      return PageFingerprint(null, null, 1f, 0L)
    }
    val sizeBytes = pageFile.length()
    val sha256 = computeFileSha256(pageFile)
    val (dHash, aspect) = computeDHashAndAspect(pageFile)
    return PageFingerprint(
      fileSha256 = sha256,
      dHash = dHash,
      aspectRatio = aspect,
      fileSizeBytes = sizeBytes,
    )
  }

  fun pagesMatch(p1: PageFingerprint, p2: PageFingerprint): DuplicateMatchType? {
    if (p1.fileSha256 != null && p2.fileSha256 != null && p1.fileSha256 == p2.fileSha256) {
      return DuplicateMatchType.EXACT_FILE
    }
    if (p1.dHash != null && p2.dHash != null) {
      val dist = java.lang.Long.bitCount(p1.dHash xor p2.dHash)
      val aspectDiff = Math.abs(p1.aspectRatio - p2.aspectRatio)
      // dHash difference of 5 or fewer bits out of 64 bits with matching aspect ratio
      if (dist <= 5 && aspectDiff <= 0.06f) {
        return DuplicateMatchType.PERCEPTUAL_IMAGE
      }
    }
    return null
  }

  suspend fun scanDuplicates(
    documents: List<ScannedDocument>,
    pageFileProvider: (docId: String, fileName: String) -> File,
    onProgress: (current: Int, total: Int) -> Unit = { _, _ -> },
  ): DuplicatesScanSummary = withContext(Dispatchers.IO) {
    val candidates = documents.filter { !it.isArchived && it.pages.isNotEmpty() }
    val totalDocs = candidates.size
    if (totalDocs < 2) {
      return@withContext DuplicatesScanSummary(
        groups = emptyList(),
        duplicateItemsCount = 0,
        totalWastedBytes = 0L,
        scannedDocumentsCount = totalDocs,
      )
    }

    // Fingerprint each document's pages
    val docFingerprints = mutableMapOf<String, List<PageFingerprint>>()
    candidates.forEachIndexed { index, doc ->
      val prints = doc.pages.map { page ->
        val file = pageFileProvider(doc.id, page.fileName)
        computePageFingerprint(file)
      }
      docFingerprints[doc.id] = prints
      onProgress(index + 1, totalDocs)
    }

    // Disjoint Set Union (Union-Find) to cluster duplicate documents
    val parent = mutableMapOf<String, String>()
    val matchTypes = mutableMapOf<String, DuplicateMatchType>() // group root -> matchType
    fun find(id: String): String {
      var root = id
      while (parent[root] != null && parent[root] != root) {
        root = parent[root]!!
      }
      var curr = id
      while (curr != root) {
        val nxt = parent[curr] ?: root
        parent[curr] = root
        curr = nxt
      }
      return root
    }
    fun union(id1: String, id2: String, type: DuplicateMatchType) {
      val r1 = find(id1)
      val r2 = find(id2)
      if (r1 != r2) {
        parent[r2] = r1
        val prevType = matchTypes[r1]
        if (prevType == null || prevType == DuplicateMatchType.EXACT_FILE) {
          matchTypes[r1] = type
        }
      }
    }

    for (i in 0 until totalDocs) {
      val docA = candidates[i]
      val fpsA = docFingerprints[docA.id] ?: continue
      for (j in i + 1 until totalDocs) {
        val docB = candidates[j]
        val fpsB = docFingerprints[docB.id] ?: continue
        if (fpsA.size != fpsB.size) continue

        var allExact = true
        var allMatch = true
        for (p in fpsA.indices) {
          val match = pagesMatch(fpsA[p], fpsB[p])
          if (match == null) {
            allMatch = false
            break
          }
          if (match != DuplicateMatchType.EXACT_FILE) {
            allExact = false
          }
        }
        if (allMatch) {
          val pairType = if (allExact) DuplicateMatchType.EXACT_FILE else DuplicateMatchType.PERCEPTUAL_IMAGE
          union(docA.id, docB.id, pairType)
        }
      }
    }

    // Collect clusters
    val clusters = mutableMapOf<String, MutableList<ScannedDocument>>()
    candidates.forEach { doc ->
      val root = find(doc.id)
      clusters.getOrPut(root) { mutableListOf() }.add(doc)
    }

    val groups = mutableListOf<DuplicateGroup>()
    var totalWastedBytes = 0L
    var duplicateItemsCount = 0

    clusters.values.filter { it.size >= 2 }.forEach { docList ->
      // Sort oldest first: the first item is considered the original, the others are duplicates
      docList.sortBy { it.createdAt }
      val original = docList.first()
      val duplicates = docList.drop(1)
      duplicateItemsCount += duplicates.size

      // Calculate wasted bytes of the duplicates
      val wastedForGroup = duplicates.sumOf { doc ->
        val fps = docFingerprints[doc.id]
        fps?.sumOf { it.fileSizeBytes } ?: 0L
      }
      totalWastedBytes += wastedForGroup

      val root = find(original.id)
      val type = matchTypes[root] ?: DuplicateMatchType.EXACT_FILE

      groups.add(
        DuplicateGroup(
          id = UUID.randomUUID().toString(),
          documents = docList,
          matchType = type,
          wastedBytes = wastedForGroup,
        )
      )
    }

    // Sort groups by wasted bytes descending
    groups.sortByDescending { it.wastedBytes }

    DuplicatesScanSummary(
      groups = groups,
      duplicateItemsCount = duplicateItemsCount,
      totalWastedBytes = totalWastedBytes,
      scannedDocumentsCount = totalDocs,
    )
  }

  private fun computeFileSha256(file: File): String? {
    return try {
      val md = MessageDigest.getInstance("SHA-256")
      FileInputStream(file).use { fis ->
        val buffer = ByteArray(8192)
        var read: Int
        while (fis.read(buffer).also { read = it } != -1) {
          md.update(buffer, 0, read)
        }
      }
      md.digest().joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
      null
    }
  }

  private fun computeDHashAndAspect(file: File): Pair<Long?, Float> {
    return try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      val w = bounds.outWidth
      val h = bounds.outHeight
      if (w <= 0 || h <= 0) return null to 1f
      val aspect = w.toFloat() / h.toFloat()

      val sampleSize = calculateInSampleSize(bounds, 18, 16)
      val opts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
      }
      val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null to aspect
      val scaled = Bitmap.createScaledBitmap(bmp, 9, 8, true)
      if (scaled != bmp) bmp.recycle()

      var hash = 0L
      for (y in 0 until 8) {
        for (x in 0 until 8) {
          val p1 = scaled.getPixel(x, y)
          val p2 = scaled.getPixel(x + 1, y)
          val lum1 = (Color.red(p1) * 299 + Color.green(p1) * 587 + Color.blue(p1) * 114) / 1000
          val lum2 = (Color.red(p2) * 299 + Color.green(p2) * 587 + Color.blue(p2) * 114) / 1000
          if (lum1 > lum2) {
            hash = hash or (1L shl (y * 8 + x))
          }
        }
      }
      scaled.recycle()
      hash to aspect
    } catch (_: Exception) {
      null to 1f
    }
  }

  private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
    val height = options.outHeight
    val width = options.outWidth
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
      val halfHeight = height / 2
      val halfWidth = width / 2
      while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
        inSampleSize *= 2
      }
    }
    return inSampleSize.coerceAtLeast(1)
  }
}
