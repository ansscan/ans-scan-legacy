package com.example.data

import android.content.Context
import com.example.model.AutoNamingMode
import com.example.model.FolderTemplate
import com.example.model.ScannedDocument
import com.example.util.ArabicUtils
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// -----------------------------------------------------------------------------
// 1) Automatic naming («تسمية تلقائية»)
// -----------------------------------------------------------------------------

class AutoNamingPreferences(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getMode(): AutoNamingMode =
    AutoNamingMode.fromKey(prefs.getString(KEY_MODE, AutoNamingMode.BY_TYPE_AND_DATE.name))

  fun setMode(mode: AutoNamingMode) {
    prefs.edit().putString(KEY_MODE, mode.name).apply()
  }

  fun getDefaultDocType(): String =
    prefs.getString(KEY_DEFAULT_TYPE, DEFAULT_TYPE_FALLBACK)?.trim().takeUnless { it.isNullOrEmpty() }
      ?: DEFAULT_TYPE_FALLBACK

  fun setDefaultDocType(rawType: String) {
    val clean = rawType.trim().ifEmpty { DEFAULT_TYPE_FALLBACK }.take(30)
    prefs.edit().putString(KEY_DEFAULT_TYPE, clean).apply()
  }

  companion object {
    private const val PREFS_NAME = "ans_scan_auto_naming_prefs"
    private const val KEY_MODE = "auto_naming_mode"
    private const val KEY_DEFAULT_TYPE = "default_doc_type"
    const val DEFAULT_TYPE_FALLBACK = "مستند"
    val PRESET_TYPES = listOf("مستند", "فاتورة", "محضر", "إنذار", "خطاب", "إيصال", "روشتة")
  }
}

object AutoNamingHelper {
  private val CONTROL_CHARS_REGEX = Regex("[\\p{Cntrl}]+")
  private val WHITESPACE_REGEX = Regex("\\s+")
  private val INVALID_TITLE_CHARS = Regex("[\\\\/:*?\"<>|]+")

  fun formatIsoDate(epochMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))

  fun firstNonEmptyOcrLine(doc: ScannedDocument): String? {
    for (page in doc.pages) {
      val text = page.extractedText ?: continue
      val firstLine =
        text.lineSequence()
          .map { line ->
            WHITESPACE_REGEX.replace(
              INVALID_TITLE_CHARS.replace(CONTROL_CHARS_REGEX.replace(line, " "), " "),
              " ",
            ).trim()
          }
          .firstOrNull { it.length >= 2 }
      if (firstLine != null) {
        return firstLine.take(48).trim()
      }
    }
    return null
  }

  fun buildTypeDateName(docType: String, epochMillis: Long): String {
    val cleanType = docType.trim().ifEmpty { AutoNamingPreferences.DEFAULT_TYPE_FALLBACK }
    return "$cleanType ${formatIsoDate(epochMillis)}"
  }

  fun buildEntityNumberName(entity: String, number: String, fallbackType: String, epochMillis: Long): String {
    val e = entity.trim()
    val n = number.trim()
    return when {
      e.isNotEmpty() && n.isNotEmpty() -> "$e - $n"
      e.isNotEmpty() -> "$e ${formatIsoDate(epochMillis)}"
      n.isNotEmpty() -> "$fallbackType $n"
      else -> buildTypeDateName(fallbackType, epochMillis)
    }
  }

  /**
   * Computes a proposed document name based on the active [AutoNamingMode].
   * Always deduplicates against [existingNames] by appending ` (٢)`, ` (٣)`, etc.
   */
  fun computeResolvedName(
    doc: ScannedDocument,
    mode: AutoNamingMode,
    defaultDocType: String,
    existingNames: Collection<String>,
    typeHint: String? = null,
    overrideBaseName: String? = null,
  ): String {
    val effectiveType = typeHint?.trim()?.takeIf { it.isNotEmpty() } ?: defaultDocType
    val rawBase =
      when {
        !overrideBaseName.isNullOrBlank() -> overrideBaseName.trim()
        mode == AutoNamingMode.BY_FIRST_OCR_LINE ->
          firstNonEmptyOcrLine(doc) ?: buildTypeDateName(effectiveType, doc.createdAt)
        else -> buildTypeDateName(effectiveType, doc.createdAt)
      }
    return ensureUniqueName(rawBase, existingNames)
  }

  /**
   * Appends Arabic-Indic counter ` (٢)`, ` (٣)` ... if [rawBase] already exists
   * (comparing using [ArabicUtils.normalizeArabic]).
   */
  fun ensureUniqueName(rawBase: String, existingNames: Collection<String>): String {
    val base = rawBase.trim().ifEmpty { AutoNamingPreferences.DEFAULT_TYPE_FALLBACK }
    val normalizedExisting = existingNames.mapTo(HashSet()) { ArabicUtils.normalizeArabic(it) }
    if (ArabicUtils.normalizeArabic(base) !in normalizedExisting) {
      return base
    }
    var n = 2
    while (n < 10_000) {
      val candidate = "$base (${ArabicUtils.toArabicIndicDigits(n)})"
      if (ArabicUtils.normalizeArabic(candidate) !in normalizedExisting) {
        return candidate
      }
      n++
    }
    return "$base (${System.currentTimeMillis() % 1000})"
  }
}

// -----------------------------------------------------------------------------
// 2) Hierarchical folder path helpers (backward-compatible with flat List<String>)
// -----------------------------------------------------------------------------

object FolderPathHelper {
  const val SEP = "/"

  fun sanitizeSegment(raw: String): String =
    raw.replace('/', '-').replace('\\', '-').trim()

  fun parentOf(path: String): String? {
    val idx = path.lastIndexOf(SEP)
    return if (idx <= 0) null else path.substring(0, idx)
  }

  fun leafNameOf(path: String): String {
    val idx = path.lastIndexOf(SEP)
    return if (idx < 0) path else path.substring(idx + 1)
  }

  fun displayBreadcrumb(path: String): String = path.replace(SEP, " / ")

  fun isDescendantOrSelf(candidate: String, root: String): Boolean =
    candidate == root || candidate.startsWith("$root$SEP")

  fun directChildren(folders: List<String>, parent: String?): List<String> =
    if (parent == null) {
      folders.filter { !it.contains(SEP) }
    } else {
      val prefix = "$parent$SEP"
      folders.filter { f ->
        f.startsWith(prefix) && !f.removePrefix(prefix).contains(SEP)
      }
    }

  fun descendantsOf(folders: List<String>, root: String): List<String> {
    val prefix = "$root$SEP"
    return folders.filter { it.startsWith(prefix) }
  }

  fun join(parent: String?, segment: String): String {
    val clean = sanitizeSegment(segment)
    return if (parent.isNullOrBlank()) clean else "$parent$SEP$clean"
  }

  fun normalizeRelativePaths(rawPaths: List<String>): List<String> {
    val result = LinkedHashMap<String, String>()
    for (raw in rawPaths) {
      val segments = raw.split(SEP).map { sanitizeSegment(it) }.filter { it.isNotEmpty() }
      if (segments.isEmpty()) continue
      // Ensure every ancestor prefix exists in order
      val builder = StringBuilder()
      for (i in segments.indices) {
        if (i > 0) builder.append(SEP)
        builder.append(segments[i])
        val path = builder.toString()
        val key = ArabicUtils.normalizeArabic(path)
        result.putIfAbsent(key, path)
      }
    }
    return result.values.toList()
  }

  /**
   * Converts a snapshot of [folders] (or a single [subtreeRoot]) into relative template paths.
   */
  fun extractTemplatePaths(allFolders: List<String>, subtreeRoot: String?): List<String> {
    if (subtreeRoot == null) {
      return normalizeRelativePaths(allFolders)
    }
    val prefix = "$subtreeRoot$SEP"
    val relativeChildren =
      allFolders
        .filter { it.startsWith(prefix) }
        .map { it.removePrefix(prefix) }
    return normalizeRelativePaths(relativeChildren)
  }

  /**
   * Expands a template's [relativePaths] into concrete folder paths under [targetParent].
   * If [targetParent] is null, paths are created at root level.
   */
  fun instantiateTemplatePaths(
    relativePaths: List<String>,
    targetParent: String?,
  ): List<String> {
    val expanded = mutableListOf<String>()
    val cleanParent = targetParent?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanParent != null) {
      expanded.add(cleanParent)
    }
    relativePaths.forEach { rel ->
      val full = join(cleanParent, rel)
      if (full.isNotEmpty()) expanded.add(full)
    }
    return normalizeRelativePaths(expanded)
  }
}

// -----------------------------------------------------------------------------
// 3) Folder Templates persistence («قوالب المجلدات»)
// -----------------------------------------------------------------------------

class FolderTemplateRepository(context: Context) {
  private val rootDir: File = File(context.filesDir, "folder_templates").apply { mkdirs() }
  private val templatesFile: File = File(rootDir, "templates.json")

  suspend fun loadTemplates(): List<FolderTemplate> =
    withContext(Dispatchers.IO) {
      if (!templatesFile.exists()) return@withContext emptyList()
      try {
        val arr = JSONArray(templatesFile.readText(Charsets.UTF_8))
        val items = mutableListOf<FolderTemplate>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
          val name = obj.optString("name").trim().takeIf { it.isNotEmpty() } ?: continue
          val pathsArr = obj.optJSONArray("paths") ?: JSONArray()
          val paths = mutableListOf<String>()
          for (j in 0 until pathsArr.length()) {
            val p = pathsArr.optString(j).trim()
            if (p.isNotEmpty()) paths.add(p)
          }
          val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
          items.add(
            FolderTemplate(
              id = id,
              name = name,
              paths = FolderPathHelper.normalizeRelativePaths(paths),
              createdAt = createdAt,
            )
          )
        }
        items.sortedByDescending { it.createdAt }
      } catch (_: Exception) {
        emptyList()
      }
    }

  suspend fun saveTemplates(templates: List<FolderTemplate>) =
    withContext(Dispatchers.IO) {
      rootDir.mkdirs()
      val arr = JSONArray()
      templates.forEach { tmpl ->
        val pathsArr = JSONArray()
        tmpl.paths.forEach { pathsArr.put(it) }
        arr.put(
          JSONObject()
            .put("id", tmpl.id)
            .put("name", tmpl.name)
            .put("paths", pathsArr)
            .put("createdAt", tmpl.createdAt)
        )
      }
      val tmp = File(rootDir, "${templatesFile.name}.tmp")
      FileOutputStream(tmp).use { fos ->
        fos.write(arr.toString(2).toByteArray(Charsets.UTF_8))
        fos.flush()
      }
      if (templatesFile.exists()) templatesFile.delete()
      tmp.renameTo(templatesFile)
    }

  suspend fun createTemplate(name: String, paths: List<String>): FolderTemplate =
    withContext(Dispatchers.IO) {
      val cleanPaths = FolderPathHelper.normalizeRelativePaths(paths)
      val tmpl =
        FolderTemplate(
          id = UUID.randomUUID().toString(),
          name = name.trim(),
          paths = cleanPaths,
          createdAt = System.currentTimeMillis(),
        )
      val updated = listOf(tmpl) + loadTemplates()
      saveTemplates(updated)
      tmpl
    }

  suspend fun deleteTemplate(templateId: String): List<FolderTemplate> =
    withContext(Dispatchers.IO) {
      val updated = loadTemplates().filterNot { it.id == templateId }
      saveTemplates(updated)
      updated
    }
}
