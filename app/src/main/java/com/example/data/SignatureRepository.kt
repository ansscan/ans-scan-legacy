package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.model.SavedSignature
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure geometry representation of one finger stroke captured on the signature pad
 * in the pad's pixel coordinate space.
 */
data class SignatureStroke(
  val points: List<Pair<Float, Float>>,
  val colorArgb: Int,
  val strokeWidthPx: Float,
)

/**
 * App-private signature storage kept outside filesDir/exports/ so clearing exports
 * never deletes saved signatures. Stores transparent PNG files plus a small JSON index
 * capped at the 10 most recent entries.
 */
class SignatureRepository(private val context: Context) {
  companion object {
    const val MAX_SAVED_SIGNATURES = 10
    private const val DIR_NAME = "signatures"
    private const val INDEX_FILE_NAME = "signatures_index.json"
  }

  private val signaturesDir: File = File(context.filesDir, DIR_NAME).apply { mkdirs() }
  private val indexFile: File = File(signaturesDir, INDEX_FILE_NAME)

  fun signatureFile(fileName: String): File = File(signaturesDir, fileName)

  suspend fun loadSignatures(): List<SavedSignature> =
    withContext(Dispatchers.IO) {
      if (!indexFile.exists()) return@withContext emptyList()
      try {
        val raw = indexFile.readText(Charsets.UTF_8)
        val array = JSONArray(raw)
        val result = mutableListOf<SavedSignature>()
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
          val fileName = obj.optString("fileName").takeIf { it.isNotBlank() } ?: continue
          val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
          if (File(signaturesDir, fileName).exists()) {
            result.add(SavedSignature(id = id, fileName = fileName, createdAt = createdAt))
          }
        }
        result.sortedByDescending { it.createdAt }.take(MAX_SAVED_SIGNATURES)
      } catch (_: Exception) {
        emptyList()
      }
    }

  suspend fun saveSignatureFromStrokes(
    strokes: List<SignatureStroke>,
    canvasWidthPx: Int,
    canvasHeightPx: Int,
  ): SavedSignature? =
    withContext(Dispatchers.IO) {
      if (strokes.isEmpty() || canvasWidthPx <= 0 || canvasHeightPx <= 0) return@withContext null

      val croppedBitmap = renderCroppedTransparentBitmap(strokes, canvasWidthPx, canvasHeightPx)
        ?: return@withContext null

      val id = UUID.randomUUID().toString()
      val fileName = "sig_${id}.png"
      val outFile = File(signaturesDir, fileName)
      return@withContext try {
        signaturesDir.mkdirs()
        FileOutputStream(outFile).use { fos ->
          croppedBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
          fos.flush()
        }
        if (!outFile.exists() || outFile.length() == 0L) {
          outFile.delete()
          return@withContext null
        }

        val entry = SavedSignature(id = id, fileName = fileName, createdAt = System.currentTimeMillis())
        val existing = loadSignatures().toMutableList()
        existing.add(0, entry)

        val kept = existing.sortedByDescending { it.createdAt }.take(MAX_SAVED_SIGNATURES)
        val removed = existing.filter { item -> kept.none { it.id == item.id } }
        removed.forEach { old -> File(signaturesDir, old.fileName).delete() }

        persistIndex(kept)
        entry
      } catch (_: Exception) {
        outFile.delete()
        null
      } finally {
        croppedBitmap.recycle()
      }
    }

  suspend fun deleteSignature(signatureId: String): List<SavedSignature> =
    withContext(Dispatchers.IO) {
      val current = loadSignatures()
      val target = current.firstOrNull { it.id == signatureId }
      if (target != null) {
        File(signaturesDir, target.fileName).delete()
      }
      val updated = current.filterNot { it.id == signatureId }
      persistIndex(updated)
      updated
    }

  suspend fun computeSignaturesBytes(): Long =
    withContext(Dispatchers.IO) {
      if (!signaturesDir.exists()) return@withContext 0L
      var total = 0L
      signaturesDir.listFiles()?.forEach { f ->
        if (f.isFile) total += f.length()
      }
      total
    }

  private fun persistIndex(list: List<SavedSignature>) {
    val array = JSONArray()
    list.sortedByDescending { it.createdAt }.take(MAX_SAVED_SIGNATURES).forEach { sig ->
      array.put(
        JSONObject()
          .put("id", sig.id)
          .put("fileName", sig.fileName)
          .put("createdAt", sig.createdAt),
      )
    }
    val tmp = File(signaturesDir, "$INDEX_FILE_NAME.tmp")
    FileOutputStream(tmp).use { fos ->
      fos.write(array.toString(2).toByteArray(Charsets.UTF_8))
      fos.flush()
    }
    if (indexFile.exists()) indexFile.delete()
    tmp.renameTo(indexFile)
  }

  private fun renderCroppedTransparentBitmap(
    strokes: List<SignatureStroke>,
    canvasWidthPx: Int,
    canvasHeightPx: Int,
  ): Bitmap? {
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    var maxStroke = 0f

    strokes.forEach { stroke ->
      maxStroke = max(maxStroke, stroke.strokeWidthPx)
      stroke.points.forEach { (x, y) ->
        minX = min(minX, x)
        minY = min(minY, y)
        maxX = max(maxX, x)
        maxY = max(maxY, y)
      }
    }
    if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) {
      return null
    }

    val padding = max(20f, maxStroke * 1.8f)
    val left = (minX - padding).coerceAtLeast(0f)
    val top = (minY - padding).coerceAtLeast(0f)
    val right = (maxX + padding).coerceAtMost(canvasWidthPx.toFloat())
    val bottom = (maxY + padding).coerceAtMost(canvasHeightPx.toFloat())

    val rawW = (right - left).coerceAtLeast(32f)
    val rawH = (bottom - top).coerceAtLeast(32f)

    // Keep output crisp and lightweight (max 1024px wide/tall)
    val maxSide = 1024f
    val scale = if (max(rawW, rawH) > maxSide) maxSide / max(rawW, rawH) else 1f
    val outW = (rawW * scale).toInt().coerceAtLeast(32)
    val outH = (rawH * scale).toInt().coerceAtLeast(32)

    return try {
      val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bitmap)
      canvas.drawColor(Color.TRANSPARENT)

      strokes.forEach { stroke ->
        if (stroke.points.isEmpty()) return@forEach
        val paint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (stroke.strokeWidthPx * scale).coerceAtLeast(2f)
          }

        if (stroke.points.size == 1) {
          val (px, py) = stroke.points.first()
          paint.style = Paint.Style.FILL
          canvas.drawCircle((px - left) * scale, (py - top) * scale, paint.strokeWidth / 2f, paint)
        } else {
          val path = Path()
          val (x0, y0) = stroke.points.first()
          path.moveTo((x0 - left) * scale, (y0 - top) * scale)
          for (i in 1 until stroke.points.size) {
            val (px, py) = stroke.points[i - 1]
            val (cx, cy) = stroke.points[i]
            val midX = ((px + cx) / 2f - left) * scale
            val midY = ((py + cy) / 2f - top) * scale
            path.quadTo((px - left) * scale, (py - top) * scale, midX, midY)
          }
          val (lx, ly) = stroke.points.last()
          path.lineTo((lx - left) * scale, (ly - top) * scale)
          canvas.drawPath(path, paint)
        }
      }
      bitmap
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Exception) {
      null
    }
  }
}
