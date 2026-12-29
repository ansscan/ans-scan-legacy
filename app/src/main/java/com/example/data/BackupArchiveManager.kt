package com.example.data

import android.content.Context
import android.net.Uri
import com.example.util.ArabicUtils
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class BackupPreferences(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getLastBackupEpochMs(): Long = prefs.getLong(KEY_LAST_BACKUP_MS, 0L)

  fun setLastBackupEpochMs(epochMs: Long) {
    prefs.edit().putLong(KEY_LAST_BACKUP_MS, epochMs).apply()
  }

  companion object {
    private const val PREFS_NAME = "ans_scan_backup_prefs"
    private const val KEY_LAST_BACKUP_MS = "last_backup_epoch_ms"
  }
}

data class BackupPreviewSummary(
  val stagingDirPath: String,
  val createdAtEpochMs: Long,
  val documentCount: Int,
  val pageCount: Int,
  val trashCount: Int,
  val signaturesCount: Int,
  val dictTermCount: Int,
)

enum class BackupFailureReason {
  WRONG_FILE_FORMAT,
  WRONG_PASSWORD_OR_CORRUPT,
  CANCELLED,
  IO_ERROR,
  EMPTY_LIBRARY,
}

sealed interface BackupCreateOutcome {
  data class Success(
    val file: File,
    val displayName: String,
    val fileSizeBytes: Long,
    val createdAtEpochMs: Long,
    val downloadsUri: Uri?,
  ) : BackupCreateOutcome

  data class Failure(val reason: BackupFailureReason) : BackupCreateOutcome
}

sealed interface BackupInspectOutcome {
  data class Success(val summary: BackupPreviewSummary) : BackupInspectOutcome
  data class Failure(val reason: BackupFailureReason) : BackupInspectOutcome
}

enum class BackupRestoreMode {
  MERGE,
  REPLACE_ALL,
}

/**
 * Encrypted local backup & restore engine for Ans scan:
 * - Header (40 bytes, authenticated as GCM AAD):
 *     [8 bytes magic "ANSBAK01"][16 bytes salt][12 bytes GCM IV][4 bytes big-endian iterations]
 * - Key derivation: PBKDF2WithHmacSHA256 (120,000 iterations, 16-byte random salt, 32-byte key)
 * - Cipher: AES-256-GCM (128-bit auth tag)
 * - Payload: ZIP archive containing library_index.json, documents/, trash_index.json, trash/,
 *   signatures/, inspection_dict.json, and manifest.json.
 * - Never stores, caches, or logs the backup password.
 */
object BackupArchiveManager {
  const val MIN_PASSWORD_LENGTH = 6
  const val FILE_EXTENSION = "ansbak"
  const val MIME_TYPE = "application/octet-stream"

  private val MAGIC_BYTES = "ANSBAK01".toByteArray(Charsets.US_ASCII) // 8 bytes
  private const val SALT_BYTES = 16
  private const val IV_BYTES = 12
  private const val GCM_TAG_BITS = 128
  private const val HEADER_BYTES = 8 + SALT_BYTES + IV_BYTES + 4 // 40 bytes
  private const val MAX_RESTORE_ENTRIES = 10_000
  private const val MAX_RESTORE_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L // 2 GB safety cap
  private const val IO_BUFFER_SIZE = 64 * 1024

  private const val ENTRY_MANIFEST = "manifest.json"
  private const val ENTRY_LIBRARY_INDEX = "library_index.json"
  private const val ENTRY_TRASH_INDEX = "trash_index.json"
  private const val ENTRY_DICT_JSON = "inspection_dict.json"

  suspend fun createEncryptedBackup(
    context: Context,
    password: String,
    dictEnabled: Boolean,
    dictTerms: List<String>,
    isCancelled: () -> Boolean,
    onProgress: (fraction: Float) -> Unit,
  ): BackupCreateOutcome =
    withContext(Dispatchers.IO) {
      val filesRoot = context.filesDir
      val documentsDir = File(filesRoot, "documents")
      val trashDir = File(filesRoot, "trash")
      val signaturesDir = File(filesRoot, "signatures")
      val exportsDir = File(filesRoot, "exports").apply { mkdirs() }
      val stagingDir = File(filesRoot, "staging").apply { mkdirs() }
      val indexFile = File(filesRoot, "library_index.json")
      val trashIndexFile = File(filesRoot, "trash_index.json")

      val now = System.currentTimeMillis()
      val datePart = ArabicUtils.formatArabicDate(now)
      val baseName = ArabicUtils.sanitizeFileName("Ans scan backup - $datePart", "Ans scan backup")
      val outputFile = uniqueFile(exportsDir, baseName, FILE_EXTENSION)
      val tempZipFile = File(stagingDir, "backup_plain_${UUID.randomUUID()}.zip")
      val tempEncFile = File(stagingDir, "backup_enc_${UUID.randomUUID()}.$FILE_EXTENSION")

      val pwChars = password.toCharArray()
      val salt = ByteArray(SALT_BYTES)
      val iv = ByteArray(IV_BYTES)
      var derivedKey: ByteArray? = null

      try {
        // Gather all files to pack for smooth progress reporting.
        val docFiles = collectRelativeFiles(documentsDir, "documents")
        val trashFiles = collectRelativeFiles(trashDir, "trash")
        val sigFiles = collectRelativeFiles(signaturesDir, "signatures")
        val allFiles = docFiles + trashFiles + sigFiles

        val (docCount, pageCount) = countDocsAndPages(indexFile)
        val trashCount = countTrashDocs(trashIndexFile)
        val sigCount = countSignatures(File(signaturesDir, "signatures_index.json"))

        if (docCount == 0 && trashCount == 0 && sigCount == 0 && dictTerms.isEmpty()) {
          return@withContext BackupCreateOutcome.Failure(BackupFailureReason.EMPTY_LIBRARY)
        }

        val totalSteps = (allFiles.size + 4).coerceAtLeast(1)
        var doneSteps = 0

        // 1) Write plaintext ZIP archive into private staging dir.
        ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZipFile), IO_BUFFER_SIZE)).use { zos ->
          if (isCancelled()) throw InterruptedException()

          val manifest =
            JSONObject()
              .put("app", "ans_scan")
              .put("version", 1)
              .put("createdAt", now)
              .put("docCount", docCount)
              .put("pageCount", pageCount)
              .put("trashCount", trashCount)
              .put("signaturesCount", sigCount)
              .put("dictTermCount", dictTerms.size)
          writeStringEntry(zos, ENTRY_MANIFEST, manifest.toString(2))
          doneSteps++
          onProgress((doneSteps.toFloat() / totalSteps) * 0.50f)

          val libraryJson = if (indexFile.exists()) indexFile.readText(Charsets.UTF_8) else JSONObject().toString()
          writeStringEntry(zos, ENTRY_LIBRARY_INDEX, libraryJson)
          doneSteps++

          if (trashIndexFile.exists()) {
            writeStringEntry(zos, ENTRY_TRASH_INDEX, trashIndexFile.readText(Charsets.UTF_8))
          }
          doneSteps++

          val dictArr = JSONArray()
          dictTerms.forEach { dictArr.put(it) }
          val dictObj = JSONObject().put("enabled", dictEnabled).put("terms", dictArr)
          writeStringEntry(zos, ENTRY_DICT_JSON, dictObj.toString(2))
          doneSteps++

          val buffer = ByteArray(IO_BUFFER_SIZE)
          for ((entryName, file) in allFiles) {
            if (isCancelled()) throw InterruptedException()
            zos.putNextEntry(ZipEntry(entryName))
            FileInputStream(file).use { input ->
              while (true) {
                if (isCancelled()) throw InterruptedException()
                val read = input.read(buffer)
                if (read < 0) break
                zos.write(buffer, 0, read)
              }
            }
            zos.closeEntry()
            doneSteps++
            onProgress((doneSteps.toFloat() / totalSteps) * 0.50f)
          }
          zos.flush()
        }

        if (isCancelled()) throw InterruptedException()
        onProgress(0.55f)

        // 2) Derive AES-256 key using PBKDF2WithHmacSHA256.
        val random = SecureRandom()
        random.nextBytes(salt)
        random.nextBytes(iv)
        derivedKey = DocumentLockHelper.deriveKey(pwChars, salt, DocumentLockHelper.ITERATIONS, 32)
        if (isCancelled()) throw InterruptedException()
        onProgress(0.65f)

        // 3) Build 40-byte authenticated header and encrypt ZIP with AES-256-GCM.
        val header = ByteArray(HEADER_BYTES)
        java.io.ByteArrayOutputStream(HEADER_BYTES).use { baos ->
          DataOutputStream(baos).use { dos ->
            dos.write(MAGIC_BYTES)
            dos.write(salt)
            dos.write(iv)
            dos.writeInt(DocumentLockHelper.ITERATIONS)
            dos.flush()
          }
          System.arraycopy(baos.toByteArray(), 0, header, 0, HEADER_BYTES)
        }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
          Cipher.ENCRYPT_MODE,
          SecretKeySpec(derivedKey, "AES"),
          GCMParameterSpec(GCM_TAG_BITS, iv),
        )
        cipher.updateAAD(header)

        val totalZipBytes = tempZipFile.length().coerceAtLeast(1L)
        var encryptedBytes = 0L
        val buffer = ByteArray(IO_BUFFER_SIZE)

        FileOutputStream(tempEncFile).use { fos ->
          BufferedOutputStream(fos, IO_BUFFER_SIZE).use { bos ->
            bos.write(header)
            FileInputStream(tempZipFile).use { fis ->
              while (true) {
                if (isCancelled()) throw InterruptedException()
                val read = fis.read(buffer)
                if (read < 0) break
                val encChunk = cipher.update(buffer, 0, read)
                if (encChunk != null && encChunk.isNotEmpty()) {
                  bos.write(encChunk)
                }
                encryptedBytes += read
                onProgress(0.65f + (encryptedBytes.toFloat() / totalZipBytes) * 0.30f)
              }
            }
            val finalBytes = cipher.doFinal()
            if (finalBytes != null && finalBytes.isNotEmpty()) {
              bos.write(finalBytes)
            }
            bos.flush()
          }
        }

        if (isCancelled()) throw InterruptedException()
        if (!tempEncFile.renameTo(outputFile)) {
          tempEncFile.copyTo(outputFile, overwrite = true)
          tempEncFile.delete()
        }
        onProgress(0.98f)

        val downloadsUri =
          if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            ImageProcessor.saveFileToPublicDownloads(
              context = context,
              sourceFile = outputFile,
              displayName = outputFile.name,
              extension = FILE_EXTENSION,
              mimeType = MIME_TYPE,
            )
          } else null

        onProgress(1f)
        BackupCreateOutcome.Success(
          file = outputFile,
          displayName = outputFile.name,
          fileSizeBytes = outputFile.length(),
          createdAtEpochMs = now,
          downloadsUri = downloadsUri,
        )
      } catch (_: InterruptedException) {
        outputFile.delete()
        tempEncFile.delete()
        BackupCreateOutcome.Failure(BackupFailureReason.CANCELLED)
      } catch (_: Exception) {
        outputFile.delete()
        tempEncFile.delete()
        BackupCreateOutcome.Failure(BackupFailureReason.IO_ERROR)
      } finally {
        tempZipFile.delete()
        tempEncFile.delete()
        pwChars.fill('\u0000')
        salt.fill(0)
        iv.fill(0)
        derivedKey?.fill(0)
      }
    }

  /**
   * Decrypts and validates the selected .ansbak file into a temporary staging folder,
   * returning a preview summary without altering any existing app data.
   */
  suspend fun inspectEncryptedBackup(
    context: Context,
    sourceUri: Uri,
    password: String,
    isCancelled: () -> Boolean,
    onProgress: (fraction: Float) -> Unit,
  ): BackupInspectOutcome =
    withContext(Dispatchers.IO) {
      val stagingRoot = File(context.filesDir, "staging").apply { mkdirs() }
      val tempZipFile = File(stagingRoot, "restore_plain_${UUID.randomUUID()}.zip")
      val extractDir = File(stagingRoot, "restore_extracted_${UUID.randomUUID()}")
      val pwChars = password.toCharArray()
      var derivedKey: ByteArray? = null

      try {
        val header = ByteArray(HEADER_BYTES)
        val salt = ByteArray(SALT_BYTES)
        val iv = ByteArray(IV_BYTES)
        var iterations = 0

        val stream = context.contentResolver.openInputStream(sourceUri)
          ?: return@withContext BackupInspectOutcome.Failure(BackupFailureReason.IO_ERROR)

        onProgress(0.08f)
        stream.use { rawIn ->
          val buffered = BufferedInputStream(rawIn, IO_BUFFER_SIZE)
          val dis = DataInputStream(buffered)
          try {
            dis.readFully(header)
          } catch (_: Exception) {
            return@withContext BackupInspectOutcome.Failure(BackupFailureReason.WRONG_FILE_FORMAT)
          }

          for (i in MAGIC_BYTES.indices) {
            if (header[i] != MAGIC_BYTES[i]) {
              return@withContext BackupInspectOutcome.Failure(BackupFailureReason.WRONG_FILE_FORMAT)
            }
          }
          System.arraycopy(header, 8, salt, 0, SALT_BYTES)
          System.arraycopy(header, 8 + SALT_BYTES, iv, 0, IV_BYTES)
          iterations =
            ((header[36].toInt() and 0xFF) shl 24) or
              ((header[37].toInt() and 0xFF) shl 16) or
              ((header[38].toInt() and 0xFF) shl 8) or
              (header[39].toInt() and 0xFF)
          if (iterations !in 10_000..1_000_000) {
            return@withContext BackupInspectOutcome.Failure(BackupFailureReason.WRONG_FILE_FORMAT)
          }

          if (isCancelled()) throw InterruptedException()
          derivedKey = DocumentLockHelper.deriveKey(pwChars, salt, iterations, 32)
          onProgress(0.28f)

          val cipher = Cipher.getInstance("AES/GCM/NoPadding")
          cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(derivedKey, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, iv),
          )
          cipher.updateAAD(header)

          val buffer = ByteArray(IO_BUFFER_SIZE)
          FileOutputStream(tempZipFile).use { fos ->
            BufferedOutputStream(fos, IO_BUFFER_SIZE).use { bos ->
              while (true) {
                if (isCancelled()) throw InterruptedException()
                val read = buffered.read(buffer)
                if (read < 0) break
                val dec = cipher.update(buffer, 0, read)
                if (dec != null && dec.isNotEmpty()) bos.write(dec)
              }
              val finalBytes = cipher.doFinal()
              if (finalBytes != null && finalBytes.isNotEmpty()) bos.write(finalBytes)
              bos.flush()
            }
          }
        }

        if (isCancelled()) throw InterruptedException()
        onProgress(0.60f)

        // Safely unzip with Zip-Slip path confinement & size/count limits.
        extractDir.mkdirs()
        val canonicalRootPath = extractDir.canonicalPath + File.separator
        var entryCount = 0
        var totalBytesExtracted = 0L
        val buffer = ByteArray(IO_BUFFER_SIZE)

        ZipInputStream(BufferedInputStream(FileInputStream(tempZipFile), IO_BUFFER_SIZE)).use { zis ->
          while (true) {
            if (isCancelled()) throw InterruptedException()
            val entry = zis.nextEntry ?: break
            entryCount++
            if (entryCount > MAX_RESTORE_ENTRIES) {
              throw SecurityException("Too many entries in archive")
            }
            val destFile = File(extractDir, entry.name)
            val canonicalDest = destFile.canonicalPath
            if (!canonicalDest.startsWith(canonicalRootPath)) {
              throw SecurityException("Invalid archive entry path")
            }
            if (entry.isDirectory) {
              destFile.mkdirs()
            } else {
              destFile.parentFile?.mkdirs()
              FileOutputStream(destFile).use { fos ->
                BufferedOutputStream(fos, IO_BUFFER_SIZE).use { bos ->
                  while (true) {
                    if (isCancelled()) throw InterruptedException()
                    val read = zis.read(buffer)
                    if (read < 0) break
                    totalBytesExtracted += read
                    if (totalBytesExtracted > MAX_RESTORE_TOTAL_BYTES) {
                      throw SecurityException("Archive uncompressed size limit exceeded")
                    }
                    bos.write(buffer, 0, read)
                  }
                  bos.flush()
                }
              }
            }
            zis.closeEntry()
          }
        }

        onProgress(0.92f)
        val manifestFile = File(extractDir, ENTRY_MANIFEST)
        if (!manifestFile.exists()) {
          extractDir.deleteRecursively()
          return@withContext BackupInspectOutcome.Failure(BackupFailureReason.WRONG_FILE_FORMAT)
        }
        val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
        if (manifest.optString("app") != "ans_scan") {
          extractDir.deleteRecursively()
          return@withContext BackupInspectOutcome.Failure(BackupFailureReason.WRONG_FILE_FORMAT)
        }
        val (docCount, pageCount) = countDocsAndPages(File(extractDir, ENTRY_LIBRARY_INDEX))
        val trashCount = countTrashDocs(File(extractDir, ENTRY_TRASH_INDEX))
        val sigCount = countSignatures(File(extractDir, "signatures/signatures_index.json"))
        val dictCount =
          try {
            val df = File(extractDir, ENTRY_DICT_JSON)
            if (df.exists()) JSONObject(df.readText(Charsets.UTF_8)).optJSONArray("terms")?.length() ?: 0
            else 0
          } catch (_: Exception) {
            0
          }

        onProgress(1f)
        BackupInspectOutcome.Success(
          BackupPreviewSummary(
            stagingDirPath = extractDir.absolutePath,
            createdAtEpochMs = manifest.optLong("createdAt", System.currentTimeMillis()),
            documentCount = docCount,
            pageCount = pageCount,
            trashCount = trashCount,
            signaturesCount = sigCount,
            dictTermCount = dictCount,
          )
        )
      } catch (_: AEADBadTagException) {
        extractDir.deleteRecursively()
        BackupInspectOutcome.Failure(BackupFailureReason.WRONG_PASSWORD_OR_CORRUPT)
      } catch (_: InterruptedException) {
        extractDir.deleteRecursively()
        BackupInspectOutcome.Failure(BackupFailureReason.CANCELLED)
      } catch (_: Exception) {
        extractDir.deleteRecursively()
        BackupInspectOutcome.Failure(BackupFailureReason.WRONG_PASSWORD_OR_CORRUPT)
      } finally {
        tempZipFile.delete()
        pwChars.fill('\u0000')
        derivedKey?.fill(0)
      }
    }

  suspend fun applyRestoreFromStaging(
    context: Context,
    stagingDirPath: String,
    mode: BackupRestoreMode,
    dictionaryPreferences: InspectionDictionaryPreferences,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val extractDir = File(stagingDirPath)
      if (!extractDir.exists()) return@withContext false
      val filesRoot = context.filesDir
      val docsRoot = File(filesRoot, "documents").apply { mkdirs() }
      val trashRoot = File(filesRoot, "trash").apply { mkdirs() }
      val sigRoot = File(filesRoot, "signatures").apply { mkdirs() }
      val libraryIndex = File(filesRoot, "library_index.json")
      val trashIndex = File(filesRoot, "trash_index.json")

      try {
        val srcLibFile = File(extractDir, ENTRY_LIBRARY_INDEX)
        val srcDocsDir = File(extractDir, "documents")
        val srcTrashFile = File(extractDir, ENTRY_TRASH_INDEX)
        val srcTrashDir = File(extractDir, "trash")
        val srcSigDir = File(extractDir, "signatures")
        val srcDictFile = File(extractDir, ENTRY_DICT_JSON)

        if (mode == BackupRestoreMode.REPLACE_ALL) {
          // Clear existing dirs cleanly then copy everything from staging.
          docsRoot.listFiles()?.forEach { it.deleteRecursively() }
          trashRoot.listFiles()?.forEach { it.deleteRecursively() }
          sigRoot.listFiles()?.forEach { it.deleteRecursively() }

          if (srcDocsDir.exists()) copyTree(srcDocsDir, docsRoot)
          if (srcTrashDir.exists()) copyTree(srcTrashDir, trashRoot)
          if (srcSigDir.exists()) copyTree(srcSigDir, sigRoot)
          if (srcLibFile.exists()) atomicWriteBytes(libraryIndex, srcLibFile.readBytes())
          if (srcTrashFile.exists()) atomicWriteBytes(trashIndex, srcTrashFile.readBytes())
          else if (trashIndex.exists()) trashIndex.delete()

          if (srcDictFile.exists()) {
            val dictObj = JSONObject(srcDictFile.readText(Charsets.UTF_8))
            dictionaryPreferences.setEnabled(dictObj.optBoolean("enabled", true))
            val existingTerms = dictionaryPreferences.getTerms()
            existingTerms.forEach { dictionaryPreferences.removeTerm(it) }
            val arr = dictObj.optJSONArray("terms") ?: JSONArray()
            for (i in 0 until arr.length()) {
              dictionaryPreferences.addTerm(arr.optString(i))
            }
          }
        } else {
          // MERGE mode: add missing documents, folders, trash entries, signatures, and dictionary terms.
          val existingRoot =
            if (libraryIndex.exists()) runCatching { JSONObject(libraryIndex.readText(Charsets.UTF_8)) }.getOrNull() ?: JSONObject()
            else JSONObject()
          val incomingRoot =
            if (srcLibFile.exists()) runCatching { JSONObject(srcLibFile.readText(Charsets.UTF_8)) }.getOrNull() ?: JSONObject()
            else JSONObject()

          // Merge folders
          val mergedFolders = existingRoot.optJSONArray("folders") ?: JSONArray()
          val folderSet = mutableSetOf<String>()
          for (i in 0 until mergedFolders.length()) folderSet.add(mergedFolders.optString(i))
          val incFolders = incomingRoot.optJSONArray("folders") ?: JSONArray()
          for (i in 0 until incFolders.length()) {
            val f = incFolders.optString(i).trim()
            if (f.isNotEmpty() && folderSet.add(f)) mergedFolders.put(f)
          }
          existingRoot.put("folders", mergedFolders)

          // Merge documents by ID
          val mergedDocs = existingRoot.optJSONArray("documents") ?: JSONArray()
          val docIds = mutableSetOf<String>()
          for (i in 0 until mergedDocs.length()) {
            mergedDocs.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }?.let(docIds::add)
          }
          val incDocs = incomingRoot.optJSONArray("documents") ?: JSONArray()
          for (i in 0 until incDocs.length()) {
            val dObj = incDocs.optJSONObject(i) ?: continue
            val id = dObj.optString("id").takeIf { it.isNotBlank() } ?: continue
            if (docIds.add(id)) {
              mergedDocs.put(dObj)
              val srcDocFolder = File(srcDocsDir, id)
              if (srcDocFolder.exists()) {
                copyTree(srcDocFolder, File(docsRoot, id))
              }
            }
          }
          existingRoot.put("documents", mergedDocs)
          atomicWriteBytes(libraryIndex, existingRoot.toString(2).toByteArray(Charsets.UTF_8))

          // Merge trash by ID (avoiding IDs already active in library)
          if (srcTrashFile.exists()) {
            val exTrashArr =
              if (trashIndex.exists()) runCatching { JSONArray(trashIndex.readText(Charsets.UTF_8)) }.getOrNull() ?: JSONArray()
              else JSONArray()
            val trashIds = mutableSetOf<String>()
            for (i in 0 until exTrashArr.length()) {
              exTrashArr.optJSONObject(i)?.optJSONObject("document")?.optString("id")?.let(trashIds::add)
            }
            val incTrashArr = runCatching { JSONArray(srcTrashFile.readText(Charsets.UTF_8)) }.getOrNull() ?: JSONArray()
            for (i in 0 until incTrashArr.length()) {
              val tObj = incTrashArr.optJSONObject(i) ?: continue
              val id = tObj.optJSONObject("document")?.optString("id")?.takeIf { it.isNotBlank() } ?: continue
              if (id !in docIds && trashIds.add(id)) {
                exTrashArr.put(tObj)
                val srcTrashFolder = File(srcTrashDir, id)
                if (srcTrashFolder.exists()) {
                  copyTree(srcTrashFolder, File(trashRoot, id))
                }
              }
            }
            atomicWriteBytes(trashIndex, exTrashArr.toString(2).toByteArray(Charsets.UTF_8))
          }

          // Merge signatures (respecting cap of 10 most recent)
          val incSigIdx = File(srcSigDir, "signatures_index.json")
          if (incSigIdx.exists()) {
            val exSigIdx = File(sigRoot, "signatures_index.json")
            val exSigs =
              if (exSigIdx.exists()) runCatching { JSONArray(exSigIdx.readText(Charsets.UTF_8)) }.getOrNull() ?: JSONArray()
              else JSONArray()
            val sigIds = mutableSetOf<String>()
            val sigList = mutableListOf<JSONObject>()
            for (i in 0 until exSigs.length()) {
              val s = exSigs.optJSONObject(i) ?: continue
              val id = s.optString("id").takeIf { it.isNotBlank() } ?: continue
              if (sigIds.add(id)) sigList.add(s)
            }
            val incSigs = runCatching { JSONArray(incSigIdx.readText(Charsets.UTF_8)) }.getOrNull() ?: JSONArray()
            for (i in 0 until incSigs.length()) {
              val s = incSigs.optJSONObject(i) ?: continue
              val id = s.optString("id").takeIf { it.isNotBlank() } ?: continue
              val fName = s.optString("fileName").takeIf { it.isNotBlank() } ?: continue
              val srcPng = File(srcSigDir, fName)
              if (srcPng.exists() && sigIds.add(id)) {
                srcPng.copyTo(File(sigRoot, fName), overwrite = true)
                sigList.add(s)
              }
            }
            val kept = sigList.sortedByDescending { it.optLong("createdAt", 0L) }.take(SignatureRepository.MAX_SAVED_SIGNATURES)
            val keptArr = JSONArray()
            kept.forEach { keptArr.put(it) }
            atomicWriteBytes(exSigIdx, keptArr.toString(2).toByteArray(Charsets.UTF_8))
          }

          // Merge inspection dictionary terms
          if (srcDictFile.exists()) {
            val dictObj = JSONObject(srcDictFile.readText(Charsets.UTF_8))
            val arr = dictObj.optJSONArray("terms") ?: JSONArray()
            for (i in 0 until arr.length()) {
              dictionaryPreferences.addTerm(arr.optString(i))
            }
          }
        }
        true
      } catch (_: Exception) {
        false
      } finally {
        extractDir.deleteRecursively()
      }
    }

  fun discardStaging(stagingDirPath: String?) {
    if (stagingDirPath.isNullOrBlank()) return
    runCatching { File(stagingDirPath).deleteRecursively() }
  }

  private fun writeStringEntry(zos: ZipOutputStream, name: String, content: String) {
    zos.putNextEntry(ZipEntry(name))
    zos.write(content.toByteArray(Charsets.UTF_8))
    zos.closeEntry()
  }

  private fun collectRelativeFiles(dir: File, prefix: String): List<Pair<String, File>> {
    if (!dir.exists()) return emptyList()
    val out = mutableListOf<Pair<String, File>>()
    dir.walkTopDown().forEach { f ->
      if (f.isFile) {
        val rel = f.relativeTo(dir).path.replace(File.separatorChar, '/')
        out.add("$prefix/$rel" to f)
      }
    }
    return out
  }

  private fun copyTree(src: File, dest: File) {
    dest.mkdirs()
    src.walkTopDown().forEach { f ->
      val rel = f.relativeTo(src)
      if (rel.path.isEmpty()) return@forEach
      val target = File(dest, rel.path)
      if (f.isDirectory) target.mkdirs()
      else {
        target.parentFile?.mkdirs()
        f.copyTo(target, overwrite = true)
      }
    }
  }

  private fun atomicWriteBytes(target: File, bytes: ByteArray) {
    target.parentFile?.mkdirs()
    val tmp = File(target.parentFile, "${target.name}.tmp")
    FileOutputStream(tmp).use { fos ->
      fos.write(bytes)
      fos.flush()
    }
    if (target.exists()) target.delete()
    tmp.renameTo(target)
  }

  private fun uniqueFile(dir: File, baseName: String, ext: String): File {
    var candidate = File(dir, "$baseName.$ext")
    var counter = 2
    while (candidate.exists()) {
      candidate = File(dir, "$baseName ($counter).$ext")
      counter++
    }
    return candidate
  }

  private fun countDocsAndPages(indexFile: File): Pair<Int, Int> {
    if (!indexFile.exists()) return 0 to 0
    return try {
      val root = JSONObject(indexFile.readText(Charsets.UTF_8))
      val docs = root.optJSONArray("documents") ?: return 0 to 0
      var pages = 0
      for (i in 0 until docs.length()) {
        pages += docs.optJSONObject(i)?.optJSONArray("pages")?.length() ?: 0
      }
      docs.length() to pages
    } catch (_: Exception) {
      0 to 0
    }
  }

  private fun countTrashDocs(trashIndexFile: File): Int {
    if (!trashIndexFile.exists()) return 0
    return try {
      JSONArray(trashIndexFile.readText(Charsets.UTF_8)).length()
    } catch (_: Exception) {
      0
    }
  }

  private fun countSignatures(sigIndexFile: File): Int {
    if (!sigIndexFile.exists()) return 0
    return try {
      JSONArray(sigIndexFile.readText(Charsets.UTF_8)).length()
    } catch (_: Exception) {
      0
    }
  }
}
