package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ScanFilter
import com.example.model.ScannedDocument
import com.example.model.ScannedPage
import com.example.model.StorageStats
import com.example.util.ArabicUtils
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class LibraryData(
  val documents: List<ScannedDocument> = emptyList(),
  val folders: List<String> = emptyList(),
)

/**
 * Offline-only private storage repository:
 * - Page JPEGs live in filesDir/documents/<docId>/page_<pageId>.jpg
 * - Metadata index lives in filesDir/library_index.json (written atomically)
 * - Exported PDFs and JPG sets live in filesDir/exports/ (shared via FileProvider)
 */
class DocumentRepository(private val context: Context) {
  private val filesRoot: File = context.filesDir
  private val documentsDir: File = File(filesRoot, "documents").apply { mkdirs() }
  private val stagingDir: File = File(filesRoot, "staging").apply { mkdirs() }
  private val exportsDir: File = File(filesRoot, "exports").apply { mkdirs() }
  private val indexFile: File = File(filesRoot, "library_index.json")

  suspend fun loadLibrary(): LibraryData =
    withContext(Dispatchers.IO) {
      if (!indexFile.exists()) {
        return@withContext LibraryData()
      }
      try {
        val raw = indexFile.readText(Charsets.UTF_8)
        val root = JSONObject(raw)

        val foldersArray = root.optJSONArray("folders") ?: JSONArray()
        val folders = mutableListOf<String>()
        for (i in 0 until foldersArray.length()) {
          val name = foldersArray.optString(i).trim()
          if (name.isNotEmpty() && folders.none { it.equals(name, ignoreCase = false) }) {
            folders.add(name)
          }
        }

        val docsArray = root.optJSONArray("documents") ?: JSONArray()
        val docs = mutableListOf<ScannedDocument>()
        for (i in 0 until docsArray.length()) {
          val obj = docsArray.optJSONObject(i) ?: continue
          val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
          val name = obj.optString("name").ifBlank { ArabicUtils.defaultDocumentName(context) }
          val folder = obj.optString("folder").trim().takeIf { it.isNotEmpty() }
          val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
          val filter = ScanFilter.fromKey(obj.optString("filter"))

          val pagesArray = obj.optJSONArray("pages") ?: JSONArray()
          val pages = mutableListOf<ScannedPage>()
          for (p in 0 until pagesArray.length()) {
            val pageObj = pagesArray.optJSONObject(p) ?: continue
            val pageId = pageObj.optString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val fileName = pageObj.optString("fileName").takeIf { it.isNotBlank() } ?: continue
            val rotation = ImageProcessor.normalizeRotation(pageObj.optInt("rotationDegrees", 0))
            val overrideKey =
              if (pageObj.isNull("filterOverride")) null else pageObj.optString("filterOverride")
            val filterOverride =
              overrideKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
            val pageLabel =
              if (pageObj.isNull("label")) null else pageObj.optString("label").takeIf { it.isNotBlank() }
            val pageFile = File(File(documentsDir, id), fileName)
            if (pageFile.exists()) {
              pages.add(
                ScannedPage(
                  id = pageId,
                  fileName = fileName,
                  rotationDegrees = rotation,
                  filterOverride = filterOverride,
                  label = pageLabel,
                )
              )
            }
          }

          if (pages.isNotEmpty()) {
            docs.add(
              ScannedDocument(
                id = id,
                name = name,
                folder = folder?.takeIf { f -> folders.contains(f) },
                createdAt = createdAt,
                filter = filter,
                pages = pages,
              )
            )
          }
        }

        LibraryData(
          documents = docs.sortedByDescending { it.createdAt },
          folders = folders,
        )
      } catch (_: Exception) {
        LibraryData()
      }
    }

  suspend fun saveLibrary(data: LibraryData) =
    withContext(Dispatchers.IO) {
      val root = JSONObject()
      val foldersArray = JSONArray()
      data.folders.forEach { foldersArray.put(it) }
      root.put("folders", foldersArray)

      val docsArray = JSONArray()
      data.documents
        .sortedByDescending { it.createdAt }
        .forEach { doc ->
          val docObj = JSONObject()
          docObj.put("id", doc.id)
          docObj.put("name", doc.name)
          docObj.put("folder", doc.folder ?: JSONObject.NULL)
          docObj.put("createdAt", doc.createdAt)
          docObj.put("pageCount", doc.pageCount)
          docObj.put("filter", doc.filter.name)

          val pagesArray = JSONArray()
          doc.pages.forEach { page ->
            val pageObj = JSONObject()
            pageObj.put("id", page.id)
            pageObj.put("fileName", page.fileName)
            pageObj.put("rotationDegrees", ImageProcessor.normalizeRotation(page.rotationDegrees))
            pageObj.put("filterOverride", page.filterOverride?.name ?: JSONObject.NULL)
            pageObj.put("label", page.label ?: JSONObject.NULL)
            pagesArray.put(pageObj)
          }
          docObj.put("pages", pagesArray)
          docsArray.put(docObj)
        }
      root.put("documents", docsArray)

      val tempFile = File(filesRoot, "library_index.json.tmp")
      FileOutputStream(tempFile).use { fos ->
        fos.write(root.toString(2).toByteArray(Charsets.UTF_8))
        fos.flush()
      }
      if (indexFile.exists()) {
        indexFile.delete()
      }
      tempFile.renameTo(indexFile)
    }

  fun documentDir(docId: String): File = File(documentsDir, docId)

  fun pageFile(docId: String, fileName: String): File {
    val savedFile = File(File(documentsDir, docId), fileName)
    return if (savedFile.exists()) savedFile else File(File(stagingDir, docId), fileName)
  }

  /**
   * Copies ML Kit temporary JPEG URIs into app-private storage so they survive cache cleanup.
   */
  suspend fun importScannedUris(
    targetDocId: String,
    uris: List<Uri>,
    isStagedDraft: Boolean,
  ): List<ScannedPage> =
    withContext(Dispatchers.IO) {
      val targetDir = File(if (isStagedDraft) stagingDir else documentsDir, targetDocId)
      if (!targetDir.exists()) targetDir.mkdirs()

      val imported = mutableListOf<ScannedPage>()
      uris.forEach { uri ->
        val pageId = UUID.randomUUID().toString()
        val fileName = "page_${pageId}.jpg"
        val destFile = File(targetDir, fileName)
        try {
          context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
              input.copyTo(output)
              output.flush()
            }
          }
          if (destFile.exists() && destFile.length() > 0L) {
            imported.add(ScannedPage(id = pageId, fileName = fileName))
          } else {
            destFile.delete()
          }
        } catch (_: Exception) {
          destFile.delete()
        }
      }
      imported
    }

  /**
   * Ensures every active page of the draft is stored in filesDir/documents/<docId>/
   * and removes deleted page files.
   */
  suspend fun commitDocumentFiles(
    doc: ScannedDocument,
    isNewDocument: Boolean,
  ): ScannedDocument =
    withContext(Dispatchers.IO) {
      val finalDir = File(documentsDir, doc.id).apply { mkdirs() }
      val stagedDir = File(stagingDir, doc.id)

      val keptFileNames = mutableSetOf<String>()
      doc.pages.forEach { page ->
        keptFileNames.add(page.fileName)
        val dest = File(finalDir, page.fileName)
        val srcStaged = File(stagedDir, page.fileName)
        if (!dest.exists() && srcStaged.exists()) {
          if (!srcStaged.renameTo(dest)) {
            srcStaged.copyTo(dest, overwrite = true)
            srcStaged.delete()
          }
        }
      }

      // Clean orphaned files in the document folder
      finalDir.listFiles()?.forEach { file ->
        if (file.isFile && file.name !in keptFileNames) {
          ImageProcessor.evictFile(file)
          file.delete()
        }
      }

      if (isNewDocument || stagedDir.exists()) {
        stagedDir.deleteRecursively()
      }

      doc
    }

  suspend fun discardStagedDraft(docId: String) =
    withContext(Dispatchers.IO) {
      val stagedDir = File(stagingDir, docId)
      if (stagedDir.exists()) {
        stagedDir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
        stagedDir.deleteRecursively()
      }
    }

  suspend fun deleteDocumentFiles(docId: String) =
    withContext(Dispatchers.IO) {
      listOf(File(documentsDir, docId), File(stagingDir, docId)).forEach { dir ->
        if (dir.exists()) {
          dir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
          dir.deleteRecursively()
        }
      }
    }

  suspend fun exportDocumentPdf(doc: ScannedDocument): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val pdfFile = uniqueExportFile(exportsDir, baseName, "pdf")
      val specs =
        doc.pages.mapNotNull { page ->
          val file = pageFile(doc.id, page.fileName)
          if (file.exists()) {
            ExportPageSpec(
              file = file,
              rotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(doc.filter),
            )
          } else {
            null
          }
        }
      val ok = ImageProcessor.exportPdf(specs, pdfFile)
      if (ok && pdfFile.exists()) pdfFile else null
    }

  suspend fun composeIdCardToStagedPage(
    targetDocId: String,
    frontUri: Uri,
    backUri: Uri,
    label: String,
  ): ScannedPage? =
    withContext(Dispatchers.IO) {
      val targetDir = File(stagingDir, targetDocId).apply { mkdirs() }
      val pageId = UUID.randomUUID().toString()
      val fileName = "page_${pageId}.jpg"
      val destFile = File(targetDir, fileName)
      val ok = ImageProcessor.composeIdCardPage(context, frontUri, backUri, destFile)
      if (ok) ScannedPage(id = pageId, fileName = fileName, label = label) else null
    }

  suspend fun exportDocumentSeparatePdfs(doc: ScannedDocument): List<File> =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val targetDir = uniqueExportDir(exportsDir, "${baseName}_pages_pdf")
      val specs =
        doc.pages.mapNotNull { page ->
          val file = pageFile(doc.id, page.fileName)
          if (file.exists()) {
            ExportPageSpec(
              file = file,
              rotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(doc.filter),
            )
          } else null
        }
      ImageProcessor.exportSeparatePdfs(specs, targetDir, baseName)
    }

  suspend fun savePdfToDownloads(doc: ScannedDocument): Pair<File, Uri?>? =
    withContext(Dispatchers.IO) {
      val pdfFile = exportDocumentPdf(doc) ?: return@withContext null
      val displayName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val mediaUri = ImageProcessor.savePdfToPublicDownloads(context, pdfFile, displayName)
      pdfFile to mediaUri
    }

  suspend fun exportDocumentJpegs(doc: ScannedDocument): List<File> =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val targetDir = uniqueExportDir(exportsDir, "${baseName}_jpg")
      val specs =
        doc.pages.mapNotNull { page ->
          val file = pageFile(doc.id, page.fileName)
          if (file.exists()) {
            ExportPageSpec(
              file = file,
              rotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(doc.filter),
            )
          } else {
            null
          }
        }
      ImageProcessor.exportJpegs(specs, targetDir, baseName)
    }

  suspend fun computeStorageStats(documents: List<ScannedDocument>): StorageStats =
    withContext(Dispatchers.IO) {
      val libraryBytes = directorySizeBytes(documentsDir) + (if (indexFile.exists()) indexFile.length() else 0L)
      val exportsBytes = directorySizeBytes(exportsDir)
      StorageStats(
        documentCount = documents.size,
        totalPages = documents.sumOf { it.pageCount },
        libraryBytes = libraryBytes,
        exportsBytes = exportsBytes,
      )
    }

  suspend fun clearExports() =
    withContext(Dispatchers.IO) {
      if (exportsDir.exists()) {
        exportsDir.listFiles()?.forEach { child ->
          child.deleteRecursively()
        }
      }
    }

  suspend fun cleanupStaleStaging() =
    withContext(Dispatchers.IO) {
      if (stagingDir.exists()) {
        stagingDir.listFiles()?.forEach { child ->
          child.deleteRecursively()
        }
      }
    }

  private fun directorySizeBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    var total = 0L
    dir.walkTopDown().forEach { file ->
      if (file.isFile) {
        total += file.length()
      }
    }
    return total
  }

  private fun uniqueExportFile(dir: File, baseName: String, ext: String): File {
    var candidate = File(dir, "$baseName.$ext")
    var counter = 2
    while (candidate.exists()) {
      candidate = File(dir, "${baseName}_$counter.$ext")
      counter++
    }
    return candidate
  }

  private fun uniqueExportDir(dir: File, baseName: String): File {
    var candidate = File(dir, baseName)
    var counter = 2
    while (candidate.exists()) {
      candidate = File(dir, "${baseName}_$counter")
      counter++
    }
    return candidate
  }
}
