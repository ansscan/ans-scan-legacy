package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ArchivedFolderEntry
import com.example.model.CaseBundleResult
import com.example.model.CompressPdfResult
import com.example.model.CorrespondenceEntry
import com.example.model.CropQuad
import com.example.model.DocumentLock
import com.example.model.EraseStroke
import com.example.model.ExportResolution
import com.example.model.FilledInspectionRecord
import com.example.model.MergeItem
import com.example.model.MergeSplitResult
import com.example.model.NoteFontSize
import com.example.model.OcrEngine
import com.example.model.OfficeExportFormat
import com.example.model.PageNoteAnnotation
import com.example.model.PageOrientation
import com.example.model.PageRangeSpec
import com.example.model.RedactionBox
import com.example.model.RestoreEnhanceParams
import com.example.model.SavedTextStamp
import com.example.model.ScanFilter
import com.example.model.ScannedDocument
import com.example.model.ScannedPage
import com.example.model.SplitMode
import com.example.model.StampCorner
import com.example.model.StampSize
import com.example.model.StorageStats
import com.example.model.TrashedDocument
import com.example.model.ZipExportResult
import com.example.util.ArabicUtils
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class LibraryData(
  val documents: List<ScannedDocument> = emptyList(),
  val folders: List<String> = emptyList(),
  val archivedFolders: List<ArchivedFolderEntry> = emptyList(),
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
  private val trashDir: File = File(filesRoot, "trash").apply { mkdirs() }
  private val stagingDir: File = File(filesRoot, "staging").apply { mkdirs() }
  private val exportsDir: File = File(filesRoot, "exports").apply { mkdirs() }
  private val indexFile: File = File(filesRoot, "library_index.json")
  private val trashIndexFile: File = File(filesRoot, "trash_index.json")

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

        val archivedFoldersArray = root.optJSONArray("archivedFolders") ?: JSONArray()
        val archivedFolders = mutableListOf<ArchivedFolderEntry>()
        for (i in 0 until archivedFoldersArray.length()) {
          val aObj = archivedFoldersArray.optJSONObject(i) ?: continue
          val path = aObj.optString("path").trim().takeIf { it.isNotEmpty() } ?: continue
          val subArr = aObj.optJSONArray("subPaths") ?: JSONArray()
          val subPaths = mutableListOf<String>()
          for (j in 0 until subArr.length()) {
            val sp = subArr.optString(j).trim()
            if (sp.isNotEmpty()) subPaths.add(sp)
          }
          val archivedAt = aObj.optLong("archivedAtEpochMs", System.currentTimeMillis())
          if (archivedFolders.none { it.path == path }) {
            archivedFolders.add(
              ArchivedFolderEntry(path = path, subPaths = subPaths, archivedAtEpochMs = archivedAt)
            )
          }
        }

        val allKnownFolders =
          (folders + archivedFolders.flatMap { it.allPaths }).distinct()

        val docsArray = root.optJSONArray("documents") ?: JSONArray()
        val docs = mutableListOf<ScannedDocument>()
        for (i in 0 until docsArray.length()) {
          val obj = docsArray.optJSONObject(i) ?: continue
          val parsed = documentFromJson(obj, documentsDir, validFolders = allKnownFolders)
          if (parsed != null) docs.add(parsed)
        }

        LibraryData(
          documents = docs.sortedByDescending { it.createdAt },
          folders = folders,
          archivedFolders = archivedFolders.sortedByDescending { it.archivedAtEpochMs },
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

      val archivedFoldersArray = JSONArray()
      data.archivedFolders.forEach { entry ->
        val subArr = JSONArray()
        entry.subPaths.forEach { subArr.put(it) }
        archivedFoldersArray.put(
          JSONObject()
            .put("path", entry.path)
            .put("subPaths", subArr)
            .put("archivedAtEpochMs", entry.archivedAtEpochMs)
        )
      }
      root.put("archivedFolders", archivedFoldersArray)

      val docsArray = JSONArray()
      data.documents
        .sortedByDescending { it.createdAt }
        .forEach { doc -> docsArray.put(documentToJson(doc)) }
      root.put("documents", docsArray)

      atomicWriteJson(indexFile, root.toString(2))
    }

  private fun documentFromJson(
    obj: JSONObject,
    baseDir: File,
    validFolders: List<String>?,
  ): ScannedDocument? {
    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
    val name = obj.optString("name").ifBlank { ArabicUtils.defaultDocumentName(context) }
    val folder = obj.optString("folder").trim().takeIf { it.isNotEmpty() }
    val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
    val filter = ScanFilter.fromKey(obj.optString("filter"))
    val ocrEngine = OcrEngine.fromKey(obj.optString("ocrEngine"))
    val lockSalt = if (obj.isNull("lockSalt")) null else obj.optString("lockSalt").takeIf { it.isNotBlank() }
    val lockHash = if (obj.isNull("lockHash")) null else obj.optString("lockHash").takeIf { it.isNotBlank() }
    val lockIterations = obj.optInt("lockIterations", DocumentLockHelper.ITERATIONS)
    val docLock =
      if (lockSalt != null && lockHash != null && lockIterations > 0) {
        DocumentLock(
          saltBase64 = lockSalt,
          hashBase64 = lockHash,
          iterations = lockIterations,
        )
      } else null
    val tagsArray = obj.optJSONArray("tags")
    val tags =
      if (tagsArray != null) {
        buildList {
          for (t in 0 until tagsArray.length()) {
            val tag = tagsArray.optString(t).trim()
            if (tag.isNotEmpty() && none { ArabicUtils.normalizeArabic(it) == ArabicUtils.normalizeArabic(tag) }) {
              add(tag)
            }
          }
        }
      } else {
        emptyList()
      }
    val isArchived = obj.optBoolean("isArchived", false)
    val archivedAtEpochMs =
      if (!obj.has("archivedAtEpochMs") || obj.isNull("archivedAtEpochMs")) null
      else obj.optLong("archivedAtEpochMs").takeIf { it > 0L }
    val archivedByFolder =
      if (!obj.has("archivedByFolder") || obj.isNull("archivedByFolder")) null
      else obj.optString("archivedByFolder").trim().takeIf { it.isNotEmpty() }

    val docFolder = File(baseDir, id)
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
      val originalFileName =
        if (pageObj.isNull("originalFileName")) null
        else pageObj.optString("originalFileName").takeIf { it.isNotBlank() }
      val originalRotation =
        ImageProcessor.normalizeRotation(pageObj.optInt("originalRotationDegrees", 0))
      val preSigFileName =
        if (pageObj.isNull("preSignatureFileName")) null
        else pageObj.optString("preSignatureFileName").takeIf { it.isNotBlank() }
      val preSigRotation =
        ImageProcessor.normalizeRotation(pageObj.optInt("preSignatureRotationDegrees", 0))
      val preSigFilterKey =
        if (pageObj.isNull("preSignatureFilterOverride")) null
        else pageObj.optString("preSignatureFilterOverride")
      val preSigFilter =
        preSigFilterKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
      val isSigned = pageObj.optBoolean("isSigned", false)
      val signatureCount = pageObj.optInt("signatureCount", if (isSigned) 1 else 0)
      val preStampFileName =
        if (pageObj.isNull("preStampFileName")) null
        else pageObj.optString("preStampFileName").takeIf { it.isNotBlank() }
      val preStampRotation =
        ImageProcessor.normalizeRotation(pageObj.optInt("preStampRotationDegrees", 0))
      val preStampFilterKey =
        if (pageObj.isNull("preStampFilterOverride")) null
        else pageObj.optString("preStampFilterOverride")
      val preStampFilter =
        preStampFilterKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
      val isDateStamped = pageObj.optBoolean("isDateStamped", false)
      val extractedText =
        if (pageObj.isNull("extractedText")) null
        else pageObj.optString("extractedText").takeIf { it.isNotBlank() }
      val previousExtractedText =
        if (!pageObj.has("previousExtractedText") || pageObj.isNull("previousExtractedText")) null
        else pageObj.optString("previousExtractedText")
      val ocrSourceKey =
        if (!pageObj.has("ocrSource") || pageObj.isNull("ocrSource")) null
        else pageObj.optString("ocrSource")
      val ocrSource =
        ocrSourceKey?.takeIf { it.isNotBlank() }?.let { OcrEngine.fromKey(it) }
      val lowConfArray = pageObj.optJSONArray("lowConfidenceWords")
      val lowConfidenceWords =
        if (lowConfArray != null) {
          buildList {
            for (w in 0 until lowConfArray.length()) {
              val word = lowConfArray.optString(w).trim()
              if (word.isNotEmpty()) add(word)
            }
          }
        } else {
          emptyList()
        }
      val ocrMeanConfidence =
        if (!pageObj.has("ocrMeanConfidence") || pageObj.isNull("ocrMeanConfidence")) null
        else pageObj.optInt("ocrMeanConfidence")
      val preRestoreFileName =
        if (pageObj.isNull("preRestoreFileName")) null
        else pageObj.optString("preRestoreFileName").takeIf { it.isNotBlank() }
      val preRestoreRotation =
        ImageProcessor.normalizeRotation(pageObj.optInt("preRestoreRotationDegrees", 0))
      val preRestoreFilterKey =
        if (pageObj.isNull("preRestoreFilterOverride")) null
        else pageObj.optString("preRestoreFilterOverride")
      val preRestoreFilter =
        preRestoreFilterKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
      val isRestored = pageObj.optBoolean("isRestored", false)
      val preEraseFileName =
        if (pageObj.isNull("preEraseFileName")) null
        else pageObj.optString("preEraseFileName").takeIf { it.isNotBlank() }
      val preEraseRotation =
        ImageProcessor.normalizeRotation(pageObj.optInt("preEraseRotationDegrees", 0))
      val preEraseFilterKey =
        if (pageObj.isNull("preEraseFilterOverride")) null
        else pageObj.optString("preEraseFilterOverride")
      val preEraseFilter =
        preEraseFilterKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
      val isSmartErased = pageObj.optBoolean("isSmartErased", false)
      val preOverlayFileName =
        if (pageObj.isNull("preOverlayFileName")) null
        else pageObj.optString("preOverlayFileName").takeIf { it.isNotBlank() }
      val preOverlayRotation =
        ImageProcessor.normalizeRotation(pageObj.optInt("preOverlayRotationDegrees", 0))
      val preOverlayFilterKey =
        if (pageObj.isNull("preOverlayFilterOverride")) null
        else pageObj.optString("preOverlayFilterOverride")
      val preOverlayFilter =
        preOverlayFilterKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
      val hasExportOverlay = pageObj.optBoolean("hasExportOverlay", false)
      val preFlattenFileName =
        if (pageObj.isNull("preFlattenFileName")) null
        else pageObj.optString("preFlattenFileName").takeIf { it.isNotBlank() }
      val preFlattenRotation =
        ImageProcessor.normalizeRotation(pageObj.optInt("preFlattenRotationDegrees", 0))
      val preFlattenFilterKey =
        if (pageObj.isNull("preFlattenFilterOverride")) null
        else pageObj.optString("preFlattenFilterOverride")
      val preFlattenFilter =
        preFlattenFilterKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
      val isFlattened = pageObj.optBoolean("isFlattened", false)
      val hasGlareWarning = pageObj.optBoolean("hasGlareWarning", false)
      val preAutoRotateDegrees =
        if (!pageObj.has("preAutoRotateDegrees") || pageObj.isNull("preAutoRotateDegrees")) null
        else ImageProcessor.normalizeRotation(pageObj.optInt("preAutoRotateDegrees", 0))
      val preTextStampFileName =
        if (pageObj.isNull("preTextStampFileName")) null
        else pageObj.optString("preTextStampFileName").takeIf { it.isNotBlank() }
      val preTextStampRotation =
        ImageProcessor.normalizeRotation(pageObj.optInt("preTextStampRotationDegrees", 0))
      val preTextStampFilterKey =
        if (pageObj.isNull("preTextStampFilterOverride")) null
        else pageObj.optString("preTextStampFilterOverride")
      val preTextStampFilter =
        preTextStampFilterKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
      val isTextStamped = pageObj.optBoolean("isTextStamped", false)
      val preDewarpFileName =
        if (pageObj.isNull("preDewarpFileName")) null
        else pageObj.optString("preDewarpFileName").takeIf { it.isNotBlank() }
      val preDewarpRotation = pageObj.optInt("preDewarpRotationDegrees", 0)
      val preDewarpFilterKey =
        if (pageObj.isNull("preDewarpFilterOverride")) null
        else pageObj.optString("preDewarpFilterOverride")
      val preDewarpFilter =
        preDewarpFilterKey?.takeIf { it.isNotBlank() }?.let { ScanFilter.fromKey(it) }
      val isDewarped = pageObj.optBoolean("isDewarped", false)
      val noteObj = pageObj.optJSONObject("noteAnnotation")
      val noteAnnotation =
        if (noteObj != null) {
          val noteText = noteObj.optString("text", "").trim()
          if (noteText.isNotEmpty()) {
            PageNoteAnnotation(
              text = noteText,
              centerXFraction = noteObj.optDouble("centerXFraction", 0.5).toFloat().coerceIn(0.05f, 0.95f),
              centerYFraction = noteObj.optDouble("centerYFraction", 0.16).toFloat().coerceIn(0.05f, 0.95f),
              fontSize = NoteFontSize.fromKey(noteObj.optString("fontSize")),
              hasLightBackground = noteObj.optBoolean("hasLightBackground", true),
            )
          } else null
        } else null

      if (File(docFolder, fileName).exists()) {
        val validBackup = originalFileName?.takeIf { File(docFolder, it).exists() }
        val validPreSigBackup = preSigFileName?.takeIf { File(docFolder, it).exists() }
        val validPreStampBackup = preStampFileName?.takeIf { File(docFolder, it).exists() }
        val validPreRestoreBackup = preRestoreFileName?.takeIf { File(docFolder, it).exists() }
        val validPreEraseBackup = preEraseFileName?.takeIf { File(docFolder, it).exists() }
        val validPreOverlayBackup = preOverlayFileName?.takeIf { File(docFolder, it).exists() }
        val validPreFlattenBackup = preFlattenFileName?.takeIf { File(docFolder, it).exists() }
        val validPreTextStampBackup = preTextStampFileName?.takeIf { File(docFolder, it).exists() }
        val validPreDewarpBackup = preDewarpFileName?.takeIf { File(docFolder, it).exists() }
        pages.add(
          ScannedPage(
            id = pageId,
            fileName = fileName,
            rotationDegrees = rotation,
            filterOverride = filterOverride,
            label = pageLabel,
            originalFileName = validBackup,
            originalRotationDegrees = if (validBackup != null) originalRotation else 0,
            preSignatureFileName = validPreSigBackup,
            preSignatureRotationDegrees = if (validPreSigBackup != null) preSigRotation else 0,
            preSignatureFilterOverride = if (validPreSigBackup != null) preSigFilter else null,
            isSigned = isSigned,
            signatureCount = signatureCount,
            preStampFileName = validPreStampBackup,
            preStampRotationDegrees = if (validPreStampBackup != null) preStampRotation else 0,
            preStampFilterOverride = if (validPreStampBackup != null) preStampFilter else null,
            isDateStamped = isDateStamped,
            extractedText = extractedText,
            previousExtractedText = previousExtractedText,
            ocrSource = ocrSource,
            lowConfidenceWords = lowConfidenceWords,
            ocrMeanConfidence = ocrMeanConfidence,
            preRestoreFileName = validPreRestoreBackup,
            preRestoreRotationDegrees = if (validPreRestoreBackup != null) preRestoreRotation else 0,
            preRestoreFilterOverride = if (validPreRestoreBackup != null) preRestoreFilter else null,
            isRestored = isRestored,
            preEraseFileName = validPreEraseBackup,
            preEraseRotationDegrees = if (validPreEraseBackup != null) preEraseRotation else 0,
            preEraseFilterOverride = if (validPreEraseBackup != null) preEraseFilter else null,
            isSmartErased = isSmartErased,
            preOverlayFileName = validPreOverlayBackup,
            preOverlayRotationDegrees = if (validPreOverlayBackup != null) preOverlayRotation else 0,
            preOverlayFilterOverride = if (validPreOverlayBackup != null) preOverlayFilter else null,
            hasExportOverlay = hasExportOverlay,
            preFlattenFileName = validPreFlattenBackup,
            preFlattenRotationDegrees = if (validPreFlattenBackup != null) preFlattenRotation else 0,
            preFlattenFilterOverride = if (validPreFlattenBackup != null) preFlattenFilter else null,
            isFlattened = isFlattened,
            hasGlareWarning = hasGlareWarning,
            preAutoRotateDegrees = preAutoRotateDegrees,
            preTextStampFileName = validPreTextStampBackup,
            preTextStampRotationDegrees = if (validPreTextStampBackup != null) preTextStampRotation else 0,
            preTextStampFilterOverride = if (validPreTextStampBackup != null) preTextStampFilter else null,
            isTextStamped = isTextStamped,
            noteAnnotation = noteAnnotation,
            preDewarpFileName = validPreDewarpBackup,
            preDewarpRotationDegrees = if (validPreDewarpBackup != null) preDewarpRotation else 0,
            preDewarpFilterOverride = if (validPreDewarpBackup != null) preDewarpFilter else null,
            isDewarped = isDewarped,
          )
        )
      }
    }

    if (pages.isEmpty()) return null
    val resolvedFolder =
      if (validFolders == null) folder else folder?.takeIf { f -> validFolders.contains(f) }
    return ScannedDocument(
      id = id,
      name = name,
      folder = resolvedFolder,
      createdAt = createdAt,
      filter = filter,
      ocrEngine = ocrEngine,
      pages = pages,
      lock = docLock,
      tags = tags,
      isArchived = isArchived,
      archivedAtEpochMs = archivedAtEpochMs,
      archivedByFolder = archivedByFolder,
    )
  }

  private fun documentToJson(doc: ScannedDocument): JSONObject {
    val docObj = JSONObject()
    docObj.put("id", doc.id)
    docObj.put("name", doc.name)
    docObj.put("folder", doc.folder ?: JSONObject.NULL)
    docObj.put("createdAt", doc.createdAt)
    docObj.put("pageCount", doc.pageCount)
    docObj.put("filter", doc.filter.name)
    docObj.put("ocrEngine", doc.ocrEngine.name)
    val tagsArr = JSONArray()
    doc.tags.forEach { tagsArr.put(it) }
    docObj.put("tags", tagsArr)
    docObj.put("isArchived", doc.isArchived)
    docObj.put("archivedAtEpochMs", doc.archivedAtEpochMs ?: JSONObject.NULL)
    docObj.put("archivedByFolder", doc.archivedByFolder ?: JSONObject.NULL)
    doc.lock?.let { lock ->
      docObj.put("lockSalt", lock.saltBase64)
      docObj.put("lockHash", lock.hashBase64)
      docObj.put("lockIterations", lock.iterations)
    }

    val pagesArray = JSONArray()
    doc.pages.forEach { page ->
      val pageObj = JSONObject()
      pageObj.put("id", page.id)
      pageObj.put("fileName", page.fileName)
      pageObj.put("rotationDegrees", ImageProcessor.normalizeRotation(page.rotationDegrees))
      pageObj.put("filterOverride", page.filterOverride?.name ?: JSONObject.NULL)
      pageObj.put("label", page.label ?: JSONObject.NULL)
      pageObj.put("originalFileName", page.originalFileName ?: JSONObject.NULL)
      pageObj.put("originalRotationDegrees", ImageProcessor.normalizeRotation(page.originalRotationDegrees))
      pageObj.put("preSignatureFileName", page.preSignatureFileName ?: JSONObject.NULL)
      pageObj.put("preSignatureRotationDegrees", ImageProcessor.normalizeRotation(page.preSignatureRotationDegrees))
      pageObj.put("preSignatureFilterOverride", page.preSignatureFilterOverride?.name ?: JSONObject.NULL)
      pageObj.put("isSigned", page.isSigned)
      pageObj.put("signatureCount", page.signatureCount)
      pageObj.put("preStampFileName", page.preStampFileName ?: JSONObject.NULL)
      pageObj.put("preStampRotationDegrees", ImageProcessor.normalizeRotation(page.preStampRotationDegrees))
      pageObj.put("preStampFilterOverride", page.preStampFilterOverride?.name ?: JSONObject.NULL)
      pageObj.put("isDateStamped", page.isDateStamped)
      pageObj.put("extractedText", page.extractedText ?: JSONObject.NULL)
      pageObj.put("previousExtractedText", page.previousExtractedText ?: JSONObject.NULL)
      pageObj.put("ocrSource", page.ocrSource?.name ?: JSONObject.NULL)
      val lowConfJson = JSONArray()
      page.lowConfidenceWords.forEach { lowConfJson.put(it) }
      pageObj.put("lowConfidenceWords", lowConfJson)
      pageObj.put("ocrMeanConfidence", page.ocrMeanConfidence ?: JSONObject.NULL)
      pageObj.put("preRestoreFileName", page.preRestoreFileName ?: JSONObject.NULL)
      pageObj.put("preRestoreRotationDegrees", ImageProcessor.normalizeRotation(page.preRestoreRotationDegrees))
      pageObj.put("preRestoreFilterOverride", page.preRestoreFilterOverride?.name ?: JSONObject.NULL)
      pageObj.put("isRestored", page.isRestored)
      pageObj.put("preEraseFileName", page.preEraseFileName ?: JSONObject.NULL)
      pageObj.put("preEraseRotationDegrees", ImageProcessor.normalizeRotation(page.preEraseRotationDegrees))
      pageObj.put("preEraseFilterOverride", page.preEraseFilterOverride?.name ?: JSONObject.NULL)
      pageObj.put("isSmartErased", page.isSmartErased)
      pageObj.put("preOverlayFileName", page.preOverlayFileName ?: JSONObject.NULL)
      pageObj.put("preOverlayRotationDegrees", ImageProcessor.normalizeRotation(page.preOverlayRotationDegrees))
      pageObj.put("preOverlayFilterOverride", page.preOverlayFilterOverride?.name ?: JSONObject.NULL)
      pageObj.put("hasExportOverlay", page.hasExportOverlay)
      pageObj.put("preFlattenFileName", page.preFlattenFileName ?: JSONObject.NULL)
      pageObj.put("preFlattenRotationDegrees", ImageProcessor.normalizeRotation(page.preFlattenRotationDegrees))
      pageObj.put("preFlattenFilterOverride", page.preFlattenFilterOverride?.name ?: JSONObject.NULL)
      pageObj.put("isFlattened", page.isFlattened)
      pageObj.put("hasGlareWarning", page.hasGlareWarning)
      pageObj.put("preAutoRotateDegrees", page.preAutoRotateDegrees ?: JSONObject.NULL)
      pageObj.put("preTextStampFileName", page.preTextStampFileName ?: JSONObject.NULL)
      pageObj.put("preTextStampRotationDegrees", ImageProcessor.normalizeRotation(page.preTextStampRotationDegrees))
      pageObj.put("preTextStampFilterOverride", page.preTextStampFilterOverride?.name ?: JSONObject.NULL)
      pageObj.put("isTextStamped", page.isTextStamped)
      pageObj.put("preDewarpFileName", page.preDewarpFileName ?: JSONObject.NULL)
      pageObj.put("preDewarpRotationDegrees", ImageProcessor.normalizeRotation(page.preDewarpRotationDegrees))
      pageObj.put("preDewarpFilterOverride", page.preDewarpFilterOverride?.name ?: JSONObject.NULL)
      pageObj.put("isDewarped", page.isDewarped)
      val note = page.noteAnnotation?.takeIf { it.text.isNotBlank() }
      if (note != null) {
        pageObj.put(
          "noteAnnotation",
          JSONObject()
            .put("text", note.text)
            .put("centerXFraction", note.centerXFraction.toDouble())
            .put("centerYFraction", note.centerYFraction.toDouble())
            .put("fontSize", note.fontSize.name)
            .put("hasLightBackground", note.hasLightBackground),
        )
      } else {
        pageObj.put("noteAnnotation", JSONObject.NULL)
      }
      pagesArray.put(pageObj)
    }
    docObj.put("pages", pagesArray)
    return docObj
  }

  private fun atomicWriteJson(target: File, jsonText: String) {
    val tempFile = File(target.parentFile, "${target.name}.tmp")
    FileOutputStream(tempFile).use { fos ->
      fos.write(jsonText.toByteArray(Charsets.UTF_8))
      fos.flush()
    }
    if (target.exists()) {
      target.delete()
    }
    tempFile.renameTo(target)
  }

  // ---- 30-Day Trash ----

  suspend fun loadTrash(): List<TrashedDocument> =
    withContext(Dispatchers.IO) {
      if (!trashIndexFile.exists()) return@withContext emptyList()
      try {
        val arr = JSONArray(trashIndexFile.readText(Charsets.UTF_8))
        val items = mutableListOf<TrashedDocument>()
        for (i in 0 until arr.length()) {
          val entry = arr.optJSONObject(i) ?: continue
          val deletedAt = entry.optLong("deletedAtEpochMs", System.currentTimeMillis())
          val docObj = entry.optJSONObject("document") ?: continue
          val doc = documentFromJson(docObj, trashDir, validFolders = null) ?: continue
          items.add(TrashedDocument(document = doc, deletedAtEpochMs = deletedAt))
        }
        items.sortedByDescending { it.deletedAtEpochMs }
      } catch (_: Exception) {
        emptyList()
      }
    }

  suspend fun saveTrash(items: List<TrashedDocument>) =
    withContext(Dispatchers.IO) {
      val arr = JSONArray()
      items.sortedByDescending { it.deletedAtEpochMs }.forEach { item ->
        arr.put(
          JSONObject()
            .put("deletedAtEpochMs", item.deletedAtEpochMs)
            .put("document", documentToJson(item.document))
        )
      }
      atomicWriteJson(trashIndexFile, arr.toString(2))
    }

  suspend fun moveDocumentToTrash(
    doc: ScannedDocument,
    nowMs: Long = System.currentTimeMillis(),
  ): TrashedDocument =
    withContext(Dispatchers.IO) {
      val srcDir = File(documentsDir, doc.id)
      val stagedDir = File(stagingDir, doc.id)
      val destDir = File(trashDir, doc.id)
      if (destDir.exists()) {
        destDir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
        destDir.deleteRecursively()
      }
      trashDir.mkdirs()
      if (srcDir.exists()) {
        srcDir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
        if (!srcDir.renameTo(destDir)) {
          srcDir.copyRecursively(destDir, overwrite = true)
          srcDir.deleteRecursively()
        }
      }
      if (stagedDir.exists()) {
        stagedDir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
        stagedDir.deleteRecursively()
      }
      TrashedDocument(document = doc, deletedAtEpochMs = nowMs)
    }

  suspend fun restoreDocumentFromTrash(docId: String): ScannedDocument? =
    withContext(Dispatchers.IO) {
      val currentTrash = loadTrash()
      val entry = currentTrash.firstOrNull { it.document.id == docId } ?: return@withContext null
      val srcDir = File(trashDir, docId)
      val destDir = File(documentsDir, docId)
      if (srcDir.exists()) {
        documentsDir.mkdirs()
        if (destDir.exists()) {
          destDir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
          destDir.deleteRecursively()
        }
        srcDir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
        if (!srcDir.renameTo(destDir)) {
          srcDir.copyRecursively(destDir, overwrite = true)
          srcDir.deleteRecursively()
        }
      }
      saveTrash(currentTrash.filterNot { it.document.id == docId })
      entry.document
    }

  suspend fun permanentlyDeleteFromTrash(docId: String) =
    withContext(Dispatchers.IO) {
      val dir = File(trashDir, docId)
      if (dir.exists()) {
        dir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
        dir.deleteRecursively()
      }
      val remaining = loadTrash().filterNot { it.document.id == docId }
      saveTrash(remaining)
    }

  suspend fun purgeExpiredTrash(nowMs: Long = System.currentTimeMillis()): Pair<List<TrashedDocument>, Int> =
    withContext(Dispatchers.IO) {
      val current = loadTrash()
      if (current.isEmpty()) return@withContext emptyList<TrashedDocument>() to 0
      val (expired, kept) =
        current.partition { nowMs - it.deletedAtEpochMs >= TrashedDocument.TRASH_RETENTION_MS }
      if (expired.isNotEmpty()) {
        expired.forEach { item ->
          val dir = File(trashDir, item.document.id)
          if (dir.exists()) {
            dir.listFiles()?.forEach { ImageProcessor.evictFile(it) }
            dir.deleteRecursively()
          }
        }
        saveTrash(kept)
      }
      kept to expired.size
    }

  fun trashPageFile(docId: String, fileName: String): File = File(File(trashDir, docId), fileName)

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
            val glareDetected = GlareDetector.hasGlare(destFile, 0)
            imported.add(ScannedPage(id = pageId, fileName = fileName, hasGlareWarning = glareDetected))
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
        page.originalFileName?.let { keptFileNames.add(it) }
        page.preSignatureFileName?.let { keptFileNames.add(it) }
        page.preStampFileName?.let { keptFileNames.add(it) }
        page.preRestoreFileName?.let { keptFileNames.add(it) }
        page.preEraseFileName?.let { keptFileNames.add(it) }
        page.preOverlayFileName?.let { keptFileNames.add(it) }
        page.preFlattenFileName?.let { keptFileNames.add(it) }
        page.preTextStampFileName?.let { keptFileNames.add(it) }

        listOfNotNull(
          page.fileName,
          page.originalFileName,
          page.preSignatureFileName,
          page.preStampFileName,
          page.preRestoreFileName,
          page.preEraseFileName,
          page.preOverlayFileName,
          page.preFlattenFileName,
          page.preTextStampFileName,
        ).forEach { fName ->
          val dest = File(finalDir, fName)
          val srcStaged = File(stagedDir, fName)
          if (!dest.exists() && srcStaged.exists()) {
            if (!srcStaged.renameTo(dest)) {
              srcStaged.copyTo(dest, overwrite = true)
              srcStaged.delete()
            }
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

  suspend fun exportDocumentPdf(
    doc: ScannedDocument,
    overlaySettings: ExportOverlaySettings? = null,
    resolution: ExportResolution = ExportResolution.HIGH,
    orientation: PageOrientation = PageOrientation.PORTRAIT,
  ): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val pdfFile = uniqueExportFile(exportsDir, baseName, "pdf")
      val specs = mutableListOf<ExportPageSpec>()
      val skipIndices = mutableSetOf<Int>()
      doc.pages.forEach { page ->
        val file = pageFile(doc.id, page.fileName)
        if (file.exists()) {
          if (page.hasExportOverlay) skipIndices.add(specs.size)
          specs.add(
            ExportPageSpec(
              file = file,
              rotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(doc.filter),
              noteAnnotation = page.noteAnnotation,
            )
          )
        }
      }
      val ok =
        ImageProcessor.exportPdf(
          pageSpecs = specs,
          outputFile = pdfFile,
          context = context,
          overlaySettings = overlaySettings,
          skipOverlayIndices = skipIndices,
          maxDimension = resolution.pdfMaxDimension,
          orientation = orientation,
        )
      if (ok && pdfFile.exists()) pdfFile else null
    }

  suspend fun saveCroppedPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    quad: CropQuad,
  ): String? =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists()) return@withContext null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val croppedFileName = "cropped_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, croppedFileName)
      val ok = ImageProcessor.savePerspectiveCrop(srcFile, sourceRotationDegrees, quad, outFile)
      if (ok) croppedFileName else null
    }

  suspend fun saveSignedPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    signaturePngFile: File,
    centerXFraction: Float,
    centerYFraction: Float,
    widthFraction: Float,
    signatureRotationDegrees: Float,
  ): String? =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists() || !signaturePngFile.exists()) return@withContext null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val signedFileName = "signed_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, signedFileName)
      val ok =
        ImageProcessor.compositeSignatureOntoPage(
          sourcePageFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          signaturePngFile = signaturePngFile,
          centerXFraction = centerXFraction,
          centerYFraction = centerYFraction,
          widthFraction = widthFraction,
          signatureRotationDegrees = signatureRotationDegrees,
          outputFile = outFile,
        )
      if (ok) signedFileName else null
    }

  suspend fun saveDateStampedPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    stampText: String,
    corner: StampCorner,
    size: StampSize,
  ): String? =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists()) return@withContext null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val stampedFileName = "stamped_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, stampedFileName)
      val ok =
        ImageProcessor.compositeDateStampOntoPage(
          context = context,
          sourcePageFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          stampText = stampText,
          corner = corner,
          size = size,
          outputFile = outFile,
        )
      if (ok) stampedFileName else null
    }

  suspend fun saveOverlayBurnedPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    pageNumber: Int,
    totalPages: Int,
    settings: ExportOverlaySettings,
  ): String? =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists()) return@withContext null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val overlayFileName = "overlay_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, overlayFileName)
      val ok =
        ExportOverlayEngine.burnOverlaysOntoPageFile(
          context = context,
          sourcePageFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          pageNumber = pageNumber,
          totalPages = totalPages,
          settings = settings,
          outputFile = outFile,
        )
      if (ok) overlayFileName else null
    }

  /**
   * Returns pair(status, fileName): status 1=saved, 0=unchanged (no file written), -1=error.
   */
  suspend fun saveRestoredPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    params: RestoreEnhanceParams,
  ): Pair<Int, String?> =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists()) return@withContext -1 to null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val outName = "restored_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, outName)
      val status =
        ImageProcessor.saveRestoredPage(
          sourcePageFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          params = params,
          outputFile = outFile,
        )
      status to (if (status == 1) outName else null)
    }

  /**
   * Returns pair(status, fileName): status 1=saved, 0=unchanged (no file written), -1=error.
   */
  suspend fun saveSmartErasedPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    strokes: List<EraseStroke>,
  ): Pair<Int, String?> =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists()) return@withContext -1 to null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val outName = "erased_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, outName)
      val status =
        ImageProcessor.saveSmartErasedPage(
          sourcePageFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          strokes = strokes,
          outputFile = outFile,
        )
      status to (if (status == 1) outName else null)
    }

  suspend fun saveDewarpedPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    curve: PageDewarpEngine.DewarpCurve,
    strength: Float,
  ): Pair<Int, String?> =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists()) return@withContext -1 to null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val outName = "dewarped_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, outName)
      val status =
        PageDewarpEngine.dewarpToFile(
          sourceFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          curve = curve,
          strength = strength,
          outputFile = outFile,
        )
      status to (if (status == 1) outName else null)
    }

  suspend fun exportDetectedTableXlsx(
    docName: String,
    table: TableDetectionEngine.DetectedTable,
    sheetName: String,
  ): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(docName, "table")
      val outFile = uniqueExportFile(exportsDir, "${baseName}_جدول", "xlsx")
      val ok = TableDetectionEngine.writeTableXlsx(table, sheetName, outFile)
      if (ok && outFile.exists() && outFile.length() > 0L) outFile else null
    }

  suspend fun exportDetectedTablePdf(
    docName: String,
    table: TableDetectionEngine.DetectedTable,
    title: String,
  ): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(docName, "table")
      val outFile = uniqueExportFile(exportsDir, "${baseName}_جدول", "pdf")
      val ok = TableDetectionEngine.writeTablePdf(context, title, table, outFile)
      if (ok && outFile.exists() && outFile.length() > 0L) outFile else null
    }

  suspend fun saveFlattenedPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
  ): Pair<FlattenOutcome, String?> =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists()) return@withContext FlattenOutcome.Error to null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val outName = "flattened_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, outName)
      val outcome =
        IlluminationFlattener.flattenToFile(
          sourceFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          outputFile = outFile,
        )
      outcome to (if (outcome == FlattenOutcome.Success) outName else null)
    }

  suspend fun importPdfPagesToDoc(
    targetDocId: String,
    uri: Uri,
    isStagedDraft: Boolean,
    maxPagesToImport: Int,
    isCancelled: () -> Boolean,
    onProgress: (current: Int, total: Int) -> Unit,
  ): PdfImportOutcome =
    withContext(Dispatchers.IO) {
      val targetDir = File(if (isStagedDraft) stagingDir else documentsDir, targetDocId)
      PdfPageImporter.importPagesToDir(
        context = context,
        uri = uri,
        outputDir = targetDir,
        maxPagesToImport = maxPagesToImport,
        isCancelled = isCancelled,
        onProgress = onProgress,
      )
    }

  suspend fun saveRedactedPageToNewDoc(
    newDocId: String,
    sourceDocId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    boxes: List<RedactionBox>,
  ): ScannedPage? =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(sourceDocId, sourceFileName)
      val targetDir = File(documentsDir, newDocId).apply { mkdirs() }
      val pageId = UUID.randomUUID().toString()
      val outName = "page_${pageId}.jpg"
      val outFile = File(targetDir, outName)
      val ok =
        RedactionProcessor.burnRedactionBoxesToFile(
          sourceFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          boxes = boxes,
          outputFile = outFile,
        )
      if (ok) ScannedPage(id = pageId, fileName = outName) else null
    }

  suspend fun exportRedactedSinglePdf(
    displayBaseName: String,
    sourceDocId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    boxes: List<RedactionBox>,
  ): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val tempRedacted = File(exportsDir, "tmp_redacted_${UUID.randomUUID()}.jpg")
      val ok =
        RedactionProcessor.burnRedactionBoxesToFile(
          sourceFile = pageFile(sourceDocId, sourceFileName),
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          boxes = boxes,
          outputFile = tempRedacted,
        )
      if (!ok) {
        tempRedacted.delete()
        return@withContext null
      }
      val safeName = ArabicUtils.sanitizeFileName(displayBaseName, "redacted")
      val pdfFile = uniqueExportFile(exportsDir, safeName, "pdf")
      val pdfOk =
        ImageProcessor.exportPdf(
          pageSpecs = listOf(ExportPageSpec(tempRedacted, 0, ScanFilter.ORIGINAL)),
          outputFile = pdfFile,
          context = context,
        )
      tempRedacted.delete()
      if (pdfOk && pdfFile.exists() && pdfFile.length() > 0L) pdfFile else null
    }

  suspend fun exportCaseBundlePdf(
    bundleTitle: String,
    dateLine: String,
    documents: List<ScannedDocument>,
    isCancelled: () -> Boolean,
    onProgress: (docIdx: Int, totalDocs: Int) -> Unit,
  ): CaseBundleResult? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val safeName = ArabicUtils.sanitizeFileName("$bundleTitle - $dateLine", "case_bundle")
      val pdfFile = uniqueExportFile(exportsDir, safeName, "pdf")
      CaseBundleGenerator.buildCaseBundlePdf(
        context = context,
        bundleTitle = bundleTitle,
        dateLine = dateLine,
        documents = documents,
        pageFileProvider = ::pageFile,
        outputFile = pdfFile,
        isCancelled = isCancelled,
        onProgress = onProgress,
      )
    }

  suspend fun saveReceiptPageFile(
    targetDir: File,
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: android.graphics.Bitmap?,
    label: String,
  ): ScannedPage? =
    withContext(Dispatchers.IO) {
      targetDir.mkdirs()
      val pageId = UUID.randomUUID().toString()
      val fileName = "page_${pageId}.jpg"
      val outFile = File(targetDir, fileName)
      val ok =
        ReceiptPageRenderer.renderToFile(
          context = context,
          receiverName = receiverName,
          receiverTitle = receiverTitle,
          dateText = dateText,
          docDescription = docDescription,
          pageCountText = pageCountText,
          signatureBitmap = signatureBitmap,
          outputFile = outFile,
        )
      if (ok) ScannedPage(id = pageId, fileName = fileName, label = label) else null
    }

  suspend fun saveReceiptCopyDocument(
    newDocId: String,
    sourceDoc: ScannedDocument?,
    receiptFirst: Boolean,
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: android.graphics.Bitmap?,
    receiptLabel: String,
  ): List<ScannedPage>? =
    withContext(Dispatchers.IO) {
      val targetDir = File(documentsDir, newDocId).apply { mkdirs() }
      val receiptPage =
        saveReceiptPageFile(
          targetDir = targetDir,
          receiverName = receiverName,
          receiverTitle = receiverTitle,
          dateText = dateText,
          docDescription = docDescription,
          pageCountText = pageCountText,
          signatureBitmap = signatureBitmap,
          label = receiptLabel,
        ) ?: return@withContext null

      val copiedSourcePages = mutableListOf<ScannedPage>()
      sourceDoc?.pages?.forEach { sp ->
        val src = pageFile(sourceDoc.id, sp.fileName)
        if (!src.exists()) return@forEach
        val newPageId = UUID.randomUUID().toString()
        val newName = "page_${newPageId}.jpg"
        val dest = File(targetDir, newName)
        src.copyTo(dest, overwrite = true)
        copiedSourcePages.add(
          ScannedPage(
            id = newPageId,
            fileName = newName,
            rotationDegrees = sp.rotationDegrees,
            filterOverride = sp.effectiveFilter(sourceDoc.filter),
            label = sp.label,
            extractedText = sp.extractedText,
          )
        )
      }

      if (receiptFirst) listOf(receiptPage) + copiedSourcePages else copiedSourcePages + receiptPage
    }

  suspend fun exportReceiptImageToDownloads(
    displayBaseName: String,
    receiverName: String,
    receiverTitle: String,
    dateText: String,
    docDescription: String,
    pageCountText: String,
    signatureBitmap: android.graphics.Bitmap?,
  ): Pair<File, Uri?>? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val safeName = ArabicUtils.sanitizeFileName(displayBaseName, "receipt")
      val outFile = uniqueExportFile(exportsDir, safeName, "jpg")
      val ok =
        ReceiptPageRenderer.renderToFile(
          context = context,
          receiverName = receiverName,
          receiverTitle = receiverTitle,
          dateText = dateText,
          docDescription = docDescription,
          pageCountText = pageCountText,
          signatureBitmap = signatureBitmap,
          outputFile = outFile,
        )
      if (!ok) {
        outFile.delete()
        return@withContext null
      }
      val uri =
        ImageProcessor.saveFileToPublicDownloads(
          context = context,
          sourceFile = outFile,
          displayName = safeName,
          extension = "jpg",
          mimeType = "image/jpeg",
        )
      outFile to uri
    }

  suspend fun saveTextStampedPage(
    docId: String,
    sourceFileName: String,
    sourceRotationDegrees: Int,
    effectiveFilter: ScanFilter,
    stamp: SavedTextStamp,
    centerXFraction: Float,
    centerYFraction: Float,
    widthFraction: Float,
    stampRotationDegrees: Float,
  ): String? =
    withContext(Dispatchers.IO) {
      val srcFile = pageFile(docId, sourceFileName)
      if (!srcFile.exists()) return@withContext null
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val outName = "textstamp_${UUID.randomUUID()}.jpg"
      val outFile = File(targetDir, outName)
      val ok =
        TextStampRenderer.burnStampOntoPage(
          context = context,
          sourcePageFile = srcFile,
          rotationDegrees = sourceRotationDegrees,
          filter = effectiveFilter,
          stamp = stamp,
          centerXFraction = centerXFraction,
          centerYFraction = centerYFraction,
          widthFraction = widthFraction,
          stampRotationDegrees = stampRotationDegrees,
          outputFile = outFile,
        )
      if (ok) outName else null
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

  suspend fun stageBookSpreadUri(targetDocId: String, uri: Uri): File? =
    withContext(Dispatchers.IO) {
      val targetDir = File(stagingDir, targetDocId).apply { mkdirs() }
      val destFile = File(targetDir, "spread.jpg")
      try {
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(destFile).use { output ->
            input.copyTo(output)
            output.flush()
          }
        }
        if (destFile.exists() && destFile.length() > 0L) destFile else {
          destFile.delete()
          null
        }
      } catch (_: Exception) {
        destFile.delete()
        null
      }
    }

  suspend fun stageBookSplitPages(
    docId: String,
    spreadFile: File,
    splitFraction: Float,
    flatten: Boolean,
    rightLabel: String,
    leftLabel: String,
  ): Pair<ScannedPage, ScannedPage>? =
    withContext(Dispatchers.IO) {
      val targetDir = File(stagingDir, docId).apply { mkdirs() }
      val rightId = UUID.randomUUID().toString()
      val leftId = UUID.randomUUID().toString()
      val rightFileName = "page_${rightId}.jpg"
      val leftFileName = "page_${leftId}.jpg"
      val rightFile = File(targetDir, rightFileName)
      val leftFile = File(targetDir, leftFileName)
      val ok =
        ImageProcessor.splitBookSpread(
          sourceFile = spreadFile,
          splitFraction = splitFraction,
          flatten = flatten,
          rightOutputFile = rightFile,
          leftOutputFile = leftFile,
        )
      if (!ok) {
        rightFile.delete()
        leftFile.delete()
        return@withContext null
      }
      spreadFile.delete()
      ScannedPage(id = rightId, fileName = rightFileName, label = rightLabel) to
        ScannedPage(id = leftId, fileName = leftFileName, label = leftLabel)
    }

  suspend fun exportOfficeFile(
    doc: ScannedDocument,
    format: OfficeExportFormat,
    pagesText: List<OfficePageText>,
    pageHeadingFormatter: (Int) -> String,
    sheetName: String,
    pageColHeader: String,
    textColHeader: String,
  ): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val outputFile = uniqueExportFile(exportsDir, baseName, format.extension)
      val ok =
        when (format) {
          OfficeExportFormat.WORD ->
            OfficeExportGenerator.writeDocx(
              documentTitle = doc.name,
              pages = pagesText,
              pageHeadingFormatter = pageHeadingFormatter,
              outputFile = outputFile,
            )
          OfficeExportFormat.WORD_IMAGES -> false
          OfficeExportFormat.EXCEL ->
            OfficeExportGenerator.writeXlsx(
              pages = pagesText,
              sheetName = sheetName,
              pageColumnHeader = pageColHeader,
              textColumnHeader = textColHeader,
              outputFile = outputFile,
            )
        }
      if (ok && outputFile.exists() && outputFile.length() > 0L) outputFile else null
    }

  suspend fun exportWordImagesFile(
    doc: ScannedDocument,
    isCancelled: () -> Boolean,
    onProgress: (currentPage: Int, totalPages: Int) -> Unit,
  ): File? =
    withContext(Dispatchers.IO) {
      if (doc.pages.isEmpty()) return@withContext null
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val outputFile = uniqueExportFile(exportsDir, "${baseName}_صور", "docx")
      val imagePages = mutableListOf<OfficePageImage>()

      doc.pages.forEachIndexed { idx, page ->
        if (isCancelled()) {
          outputFile.delete()
          return@withContext null
        }
        onProgress(idx + 1, doc.pages.size)
        val file = pageFile(doc.id, page.fileName)
        if (!file.exists()) return@forEachIndexed
        val bitmap =
          ImageProcessor.loadProcessedBitmap(
            file = file,
            rotationDegrees = page.rotationDegrees,
            filter = page.effectiveFilter(doc.filter),
            maxDimension = 1654,
            useCache = false,
            noteAnnotation = page.noteAnnotation,
          ) ?: return@forEachIndexed
        try {
          val baos = java.io.ByteArrayOutputStream()
          bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 84, baos)
          imagePages.add(
            OfficePageImage(
              pageNumber = idx + 1,
              jpegBytes = baos.toByteArray(),
              widthPx = bitmap.width,
              heightPx = bitmap.height,
            )
          )
        } finally {
          bitmap.recycle()
        }
      }

      if (imagePages.isEmpty() || isCancelled()) {
        outputFile.delete()
        return@withContext null
      }

      val ok = OfficeExportGenerator.writeImageDocx(pages = imagePages, outputFile = outputFile)
      if (ok && outputFile.exists() && outputFile.length() > 0L) outputFile else {
        outputFile.delete()
        null
      }
    }

  suspend fun saveOfficeFileToDownloads(
    sourceFile: File,
    displayName: String,
    format: OfficeExportFormat,
  ): Uri? =
    withContext(Dispatchers.IO) {
      ImageProcessor.saveFileToPublicDownloads(
        context = context,
        sourceFile = sourceFile,
        displayName = displayName,
        extension = format.extension,
        mimeType = format.mimeType,
      )
    }

  suspend fun exportDocumentSeparatePdfs(
    doc: ScannedDocument,
    overlaySettings: ExportOverlaySettings? = null,
    resolution: ExportResolution = ExportResolution.HIGH,
    orientation: PageOrientation = PageOrientation.PORTRAIT,
  ): List<File> =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val targetDir = uniqueExportDir(exportsDir, "${baseName}_pages_pdf")
      val specs = mutableListOf<ExportPageSpec>()
      val skipIndices = mutableSetOf<Int>()
      doc.pages.forEach { page ->
        val file = pageFile(doc.id, page.fileName)
        if (file.exists()) {
          if (page.hasExportOverlay) skipIndices.add(specs.size)
          specs.add(
            ExportPageSpec(
              file = file,
              rotationDegrees = page.rotationDegrees,
              filter = page.effectiveFilter(doc.filter),
              noteAnnotation = page.noteAnnotation,
            )
          )
        }
      }
      ImageProcessor.exportSeparatePdfs(
        pageSpecs = specs,
        outputDir = targetDir,
        baseFileName = baseName,
        context = context,
        overlaySettings = overlaySettings,
        skipOverlayIndices = skipIndices,
        maxDimension = resolution.pdfMaxDimension,
        orientation = orientation,
      )
    }

  suspend fun savePdfToDownloads(
    doc: ScannedDocument,
    overlaySettings: ExportOverlaySettings? = null,
    resolution: ExportResolution = ExportResolution.HIGH,
    orientation: PageOrientation = PageOrientation.PORTRAIT,
  ): Pair<File, Uri?>? =
    withContext(Dispatchers.IO) {
      val pdfFile =
        exportDocumentPdf(
          doc = doc,
          overlaySettings = overlaySettings,
          resolution = resolution,
          orientation = orientation,
        ) ?: return@withContext null
      val displayName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val mediaUri = ImageProcessor.savePdfToPublicDownloads(context, pdfFile, displayName)
      pdfFile to mediaUri
    }

  suspend fun saveOcrTextFile(docName: String, content: String): File? =
    withContext(Dispatchers.IO) {
      try {
        exportsDir.mkdirs()
        val baseName = ArabicUtils.sanitizeFileName(docName, "document") + "_text"
        val txtFile = uniqueExportFile(exportsDir, baseName, "txt")
        txtFile.writeText(content, Charsets.UTF_8)
        if (txtFile.exists() && txtFile.length() > 0L) txtFile else null
      } catch (_: Exception) {
        null
      }
    }

  suspend fun saveTextToDownloads(docName: String, content: String): Pair<File, Uri?>? =
    withContext(Dispatchers.IO) {
      val txtFile = saveOcrTextFile(docName, content) ?: return@withContext null
      val displayName = ArabicUtils.sanitizeFileName(docName, "document") + "_text"
      val mediaUri = ImageProcessor.saveTextToPublicDownloads(context, txtFile, displayName)
      txtFile to mediaUri
    }

  suspend fun exportDocumentLongImage(
    doc: ScannedDocument,
    longImageLabel: String,
    isCancelled: () -> Boolean,
    onProgress: (currentPage: Int, totalPages: Int) -> Unit,
  ): LongImageBuildOutcome =
    withContext(Dispatchers.IO) {
      if (doc.pages.isEmpty()) {
        return@withContext LongImageBuildOutcome.Failure(LongImageFailureKind.NO_PAGES)
      }
      exportsDir.mkdirs()
      val safeDocName = ArabicUtils.sanitizeFileName(doc.name, "document")
      val datePart = ArabicUtils.formatArabicDate(System.currentTimeMillis())
      val rawFileBase = ArabicUtils.sanitizeFileName("$safeDocName - $longImageLabel $datePart", "long_image")
      val outputFile = uniqueExportFile(exportsDir, rawFileBase, "jpg")

      val specs =
        doc.pages.map { page ->
          ExportPageSpec(
            file = pageFile(doc.id, page.fileName),
            rotationDegrees = page.rotationDegrees,
            filter = page.effectiveFilter(doc.filter),
            noteAnnotation = page.noteAnnotation,
          )
        }

      ImageProcessor.exportLongImage(
        pageSpecs = specs,
        outputFile = outputFile,
        isCancelled = isCancelled,
        onProgress = onProgress,
      )
    }

  suspend fun saveImageToDownloads(sourceFile: File, displayName: String): Uri? =
    withContext(Dispatchers.IO) {
      ImageProcessor.saveImageToPublicDownloads(context, sourceFile, displayName)
    }

  suspend fun exportDocumentJpegs(
    doc: ScannedDocument,
    resolution: ExportResolution = ExportResolution.HIGH,
  ): List<File> =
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
              noteAnnotation = page.noteAnnotation,
            )
          } else {
            null
          }
        }
      ImageProcessor.exportJpegs(
        pageSpecs = specs,
        outputDir = targetDir,
        baseFileName = baseName,
        quality = resolution.jpgQuality,
        maxDimension = resolution.jpgMaxDimension,
      )
    }

  suspend fun exportSinglePageJpeg(
    doc: ScannedDocument,
    pageIndex: Int,
    resolution: ExportResolution = ExportResolution.HIGH,
  ): File? =
    withContext(Dispatchers.IO) {
      if (doc.pages.isEmpty()) return@withContext null
      val safeIdx = pageIndex.coerceIn(0, doc.pages.lastIndex)
      val page = doc.pages[safeIdx]
      val srcFile = pageFile(doc.id, page.fileName)
      if (!srcFile.exists()) return@withContext null
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val targetDir = uniqueExportDir(exportsDir, "${baseName}_page_jpg")
      val spec =
        ExportPageSpec(
          file = srcFile,
          rotationDegrees = page.rotationDegrees,
          filter = page.effectiveFilter(doc.filter),
          noteAnnotation = page.noteAnnotation,
        )
      ImageProcessor.exportJpegs(
        pageSpecs = listOf(spec),
        outputDir = targetDir,
        baseFileName = "${baseName}_p${safeIdx + 1}",
        quality = resolution.jpgQuality,
        maxDimension = resolution.jpgMaxDimension,
      ).firstOrNull()
    }

  suspend fun computeStorageStats(
    documents: List<ScannedDocument>,
    signaturesCount: Int = 0,
    signaturesBytes: Long = 0L,
    trashCount: Int = 0,
  ): StorageStats =
    withContext(Dispatchers.IO) {
      val libraryBytes = directorySizeBytes(documentsDir) + (if (indexFile.exists()) indexFile.length() else 0L)
      val trashBytes = directorySizeBytes(trashDir) + (if (trashIndexFile.exists()) trashIndexFile.length() else 0L)
      val exportsBytes = directorySizeBytes(exportsDir)
      val activeDocs = documents.filterNot { it.isArchived }
      val archivedCount = documents.count { it.isArchived }
      StorageStats(
        documentCount = activeDocs.size,
        totalPages = activeDocs.sumOf { it.pageCount },
        libraryBytes = libraryBytes,
        signaturesCount = signaturesCount,
        signaturesBytes = signaturesBytes,
        exportsBytes = exportsBytes,
        trashCount = trashCount,
        trashBytes = trashBytes,
        archivedCount = archivedCount,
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

  suspend fun exportComparisonImage(
    comp: VersionCompareComputation,
    showDiffHighlight: Boolean,
    displayBaseName: String,
  ): Pair<File, Uri?>? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val safeName = ArabicUtils.sanitizeFileName(displayBaseName, "compare")
      val outFile = uniqueExportFile(exportsDir, safeName, "jpg")
      val ok =
        VersionCompareEngine.renderComparisonImageToFile(
          context = context,
          comp = comp,
          showDiffHighlight = showDiffHighlight,
          outputFile = outFile,
        )
      if (!ok) {
        outFile.delete()
        return@withContext null
      }
      val uri =
        ImageProcessor.saveFileToPublicDownloads(
          context = context,
          sourceFile = outFile,
          displayName = safeName,
          extension = "jpg",
          mimeType = "image/jpeg",
        )
      outFile to uri
    }

  suspend fun exportComparisonPdf(
    comp: VersionCompareComputation,
    showDiffHighlight: Boolean,
    displayBaseName: String,
  ): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val safeName = ArabicUtils.sanitizeFileName(displayBaseName, "compare")
      val outFile = uniqueExportFile(exportsDir, safeName, "pdf")
      val ok =
        VersionCompareEngine.renderComparisonPdfToFile(
          context = context,
          comp = comp,
          showDiffHighlight = showDiffHighlight,
          outputFile = outFile,
        )
      if (ok) outFile else {
        outFile.delete()
        null
      }
    }

  suspend fun exportCorrespondencePdf(
    entries: List<CorrespondenceEntry>,
    displayBaseName: String,
  ): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val safeName = ArabicUtils.sanitizeFileName(displayBaseName, "correspondence")
      val outFile = uniqueExportFile(exportsDir, safeName, "pdf")
      val ok = CorrespondenceExporter.exportPdf(context, entries, outFile)
      if (ok) outFile else {
        outFile.delete()
        null
      }
    }

  suspend fun exportCorrespondenceXlsx(
    entries: List<CorrespondenceEntry>,
    displayBaseName: String,
  ): File? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val safeName = ArabicUtils.sanitizeFileName(displayBaseName, "correspondence")
      val outFile = uniqueExportFile(exportsDir, safeName, "xlsx")
      val ok = CorrespondenceExporter.exportXlsx(context, entries, outFile)
      if (ok) outFile else {
        outFile.delete()
        null
      }
    }

  suspend fun exportInspectionReportPdf(
    record: FilledInspectionRecord,
    signatureBitmap: android.graphics.Bitmap?,
    signatureFile: File?,
    displayBaseName: String,
  ): Pair<File, Int>? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val safeName = ArabicUtils.sanitizeFileName(displayBaseName, "report")
      val outFile = uniqueExportFile(exportsDir, safeName, "pdf")
      val (ok, pageCount) =
        InspectionReportPdfGenerator.exportReportPdf(
          context = context,
          record = record,
          signatureBitmap = signatureBitmap,
          signatureFile = signatureFile,
          outputFile = outFile,
        )
      if (ok && pageCount > 0) outFile to pageCount else {
        outFile.delete()
        null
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

  suspend fun exportZipArchive(
    archiveName: String,
    documents: List<ScannedDocument>,
    rootFolderPrefix: String? = null,
    skippedLockedCount: Int = 0,
    isCancelled: () -> Boolean = { false },
    onProgress: (current: Int, total: Int, docName: String) -> Unit = { _, _, _ -> },
  ): ZipExportResult? =
    withContext(Dispatchers.IO) {
      if (documents.isEmpty()) return@withContext null
      exportsDir.mkdirs()
      val safeArchiveName = ArabicUtils.sanitizeFileName(archiveName, "archive")
      val zipFile = uniqueExportFile(exportsDir, safeArchiveName, "zip")
      val usedEntryPaths = mutableSetOf<String>()

      try {
        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zipOut ->
          documents.forEachIndexed { index, doc ->
            if (isCancelled()) {
              zipFile.delete()
              return@withContext null
            }
            onProgress(index + 1, documents.size, doc.name)

            val tempPdf = exportDocumentPdf(doc) ?: return@forEachIndexed

            val folderSegment =
              if (!doc.folder.isNullOrBlank()) {
                val clean = doc.folder.trim()
                if (!rootFolderPrefix.isNullOrBlank()) {
                  val prefix = rootFolderPrefix.trim()
                  if (clean.equals(prefix, ignoreCase = true)) {
                    ""
                  } else if (clean.startsWith("$prefix/")) {
                    clean.removePrefix("$prefix/").trim()
                  } else {
                    clean
                  }
                } else {
                  clean
                }
              } else {
                ""
              }

            val docBaseName = ArabicUtils.sanitizeFileName(doc.name, "doc_${doc.id.take(6)}")
            var entryName = if (folderSegment.isNotEmpty()) "$folderSegment/$docBaseName.pdf" else "$docBaseName.pdf"
            var dedupeCounter = 2
            while (usedEntryPaths.contains(entryName)) {
              entryName =
                if (folderSegment.isNotEmpty()) {
                  "$folderSegment/${docBaseName}_($dedupeCounter).pdf"
                } else {
                  "${docBaseName}_($dedupeCounter).pdf"
                }
              dedupeCounter++
            }
            usedEntryPaths.add(entryName)

            zipOut.putNextEntry(ZipEntry(entryName))
            FileInputStream(tempPdf).use { input ->
              input.copyTo(zipOut)
            }
            zipOut.closeEntry()
          }
        }

        if (zipFile.exists() && zipFile.length() > 0L) {
          ZipExportResult(
            filePath = zipFile.absolutePath,
            displayName = safeArchiveName,
            docCount = documents.size,
            fileSizeBytes = zipFile.length(),
            skippedLockedCount = skippedLockedCount,
          )
        } else {
          zipFile.delete()
          null
        }
      } catch (_: Exception) {
        zipFile.delete()
        null
      }
    }

  suspend fun compressDocumentPdfToTarget(
    doc: ScannedDocument,
    targetBytes: Long,
    overlaySettings: ExportOverlaySettings? = null,
    orientation: PageOrientation = PageOrientation.PORTRAIT,
    isCancelled: () -> Boolean,
    onProgress: (pass: Int, maxPasses: Int, currentPage: Int, totalPages: Int) -> Unit,
  ): CompressPdfResult? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val tempDir = File(exportsDir, "_compress_tmp_${UUID.randomUUID()}").apply { mkdirs() }
      try {
        val baseName = ArabicUtils.sanitizeFileName("${doc.name}_مضغوط", "compressed_${doc.id.take(6)}")
        val outFile = uniqueExportFile(exportsDir, baseName, "pdf")
        val specs = mutableListOf<ExportPageSpec>()
        val skipIndices = mutableSetOf<Int>()
        doc.pages.forEach { page ->
          val file = pageFile(doc.id, page.fileName)
          if (file.exists()) {
            if (page.hasExportOverlay) skipIndices.add(specs.size)
            specs.add(
              ExportPageSpec(
                file = file,
                rotationDegrees = page.rotationDegrees,
                filter = page.effectiveFilter(doc.filter),
                noteAnnotation = page.noteAnnotation,
              )
            )
          }
        }
        val outcome =
          PdfSizeCompressor.compressToTargetSize(
            pageSpecs = specs,
            targetBytes = targetBytes,
            outputFile = outFile,
            tempDir = tempDir,
            context = context,
            overlaySettings = overlaySettings,
            skipOverlayIndices = skipIndices,
            orientation = orientation,
            isCancelled = isCancelled,
            onProgress = onProgress,
          ) ?: return@withContext null

        CompressPdfResult(
          docId = doc.id,
          docName = doc.name,
          targetBytes = outcome.targetBytes,
          actualBytes = outcome.actualBytes,
          filePath = outcome.outputFile.absolutePath,
          displayName = outcome.outputFile.nameWithoutExtension,
          reachedTarget = outcome.reachedTarget,
          pageCount = specs.size,
        )
      } finally {
        tempDir.deleteRecursively()
      }
    }

  suspend fun mergePdfItems(
    items: List<MergeItem>,
    outputBaseName: String,
    documentsById: Map<String, ScannedDocument>,
    overlaySettings: ExportOverlaySettings? = null,
    isCancelled: () -> Boolean,
    onProgress: (step: Int, totalSteps: Int) -> Unit,
  ): MergeSplitResult? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val safeBase = ArabicUtils.sanitizeFileName(outputBaseName, "merged_document")
      val outFile = uniqueExportFile(exportsDir, safeBase, "pdf")
      val entry =
        MergeSplitEngine.mergeItemsToPdf(
          items = items,
          documentsById = documentsById,
          pageFileProvider = ::pageFile,
          outputFile = outFile,
          context = context,
          overlaySettings = overlaySettings,
          isCancelled = isCancelled,
          onProgress = onProgress,
        ) ?: return@withContext null
      MergeSplitResult(
        isMerge = true,
        outputFiles = listOf(entry),
        totalPages = entry.pageCount,
        totalBytes = entry.sizeBytes,
      )
    }

  suspend fun splitDocumentPdfs(
    doc: ScannedDocument,
    mode: SplitMode,
    ranges: List<PageRangeSpec>,
    overlaySettings: ExportOverlaySettings? = null,
    isCancelled: () -> Boolean,
    onProgress: (step: Int, totalSteps: Int) -> Unit,
  ): MergeSplitResult? =
    withContext(Dispatchers.IO) {
      exportsDir.mkdirs()
      val baseName = ArabicUtils.sanitizeFileName(doc.name, "document_${doc.id.take(6)}")
      val targetDir = uniqueExportDir(exportsDir, "${baseName}_split")
      val entries =
        MergeSplitEngine.splitDocumentToPdfs(
          doc = doc,
          mode = mode,
          ranges = ranges,
          pageFileProvider = ::pageFile,
          outputDir = targetDir,
          context = context,
          overlaySettings = overlaySettings,
          isCancelled = isCancelled,
          onProgress = onProgress,
        )
      if (entries.isEmpty()) return@withContext null
      MergeSplitResult(
        isMerge = false,
        outputFiles = entries,
        totalPages = entries.sumOf { it.pageCount },
        totalBytes = entries.sumOf { it.sizeBytes },
      )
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
