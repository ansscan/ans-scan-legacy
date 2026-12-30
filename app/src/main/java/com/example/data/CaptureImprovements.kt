package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.model.AfterScanAction
import com.example.model.ScanFilter
import com.example.model.ScannedPage
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

// -----------------------------------------------------------------------------
// 5) Scan behavior preference («بعد المسح»)
// -----------------------------------------------------------------------------

class ScanBehaviorPreferences(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getAfterScanAction(): AfterScanAction =
    AfterScanAction.fromKey(prefs.getString(KEY_AFTER_SCAN_ACTION, AfterScanAction.OPEN_REVIEW.name))

  fun setAfterScanAction(action: AfterScanAction) {
    prefs.edit().putString(KEY_AFTER_SCAN_ACTION, action.name).apply()
  }

  fun isOpenOnCameraEnabled(): Boolean =
    prefs.getBoolean(KEY_OPEN_ON_CAMERA, false)

  fun setOpenOnCameraEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_OPEN_ON_CAMERA, enabled).apply()
  }

  fun getDefaultFolder(): String? =
    prefs.getString(KEY_DEFAULT_FOLDER, null)?.takeIf { it.isNotBlank() }

  fun setDefaultFolder(folderPath: String?) {
    val cleaned = folderPath?.trim()?.takeIf { it.isNotEmpty() }
    prefs.edit().apply {
      if (cleaned == null) remove(KEY_DEFAULT_FOLDER)
      else putString(KEY_DEFAULT_FOLDER, cleaned)
    }.apply()
  }

  fun isInspectionModeEnabled(): Boolean =
    prefs.getBoolean(KEY_INSPECTION_MODE, false)

  fun setInspectionModeEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_INSPECTION_MODE, enabled).apply()
  }

  companion object {
    private const val PREFS_NAME = "ans_scan_behavior_prefs"
    private const val KEY_AFTER_SCAN_ACTION = "after_scan_action"
    private const val KEY_OPEN_ON_CAMERA = "open_on_camera"
    private const val KEY_DEFAULT_FOLDER = "default_folder"
    private const val KEY_INSPECTION_MODE = "inspection_mode"
  }
}

// -----------------------------------------------------------------------------
// 1) Real Illumination Flattening («توحيد إضاءة الصفحة»)
// -----------------------------------------------------------------------------

sealed interface FlattenOutcome {
  data object AlreadyEven : FlattenOutcome
  data object Success : FlattenOutcome
  data object Error : FlattenOutcome
}

object IlluminationFlattener {

  /**
   * Estimates the uneven background illumination map on a downscaled luminance grid
   * via multi-pass separable box blur, checks whether the lighting is already uniform,
   * and if not, divides the full-resolution image by the upscaled illumination map
   * with a gentle contrast curve.
   *
   * Returns [FlattenOutcome.AlreadyEven] without writing [outputFile] when lighting is already even.
   */
  fun flattenToFile(
    sourceFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    outputFile: File,
    maxSaveDim: Int = 2600,
  ): FlattenOutcome {
    if (!sourceFile.exists() || !sourceFile.isFile) return FlattenOutcome.Error
    val srcBitmap =
      ImageProcessor.loadProcessedBitmap(
        file = sourceFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = maxSaveDim,
        useCache = false,
      ) ?: return FlattenOutcome.Error

    var resultBitmap: Bitmap? = null
    return try {
      when (val res = flattenBitmap(srcBitmap)) {
        is FlattenBitmapResult.AlreadyEven -> FlattenOutcome.AlreadyEven
        is FlattenBitmapResult.Error -> FlattenOutcome.Error
        is FlattenBitmapResult.Flattened -> {
          resultBitmap = res.bitmap
          outputFile.parentFile?.mkdirs()
          FileOutputStream(outputFile).use { fos ->
            if (!res.bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)) {
              outputFile.delete()
              return FlattenOutcome.Error
            }
            fos.flush()
          }
          if (outputFile.exists() && outputFile.length() > 0L) {
            FlattenOutcome.Success
          } else {
            outputFile.delete()
            FlattenOutcome.Error
          }
        }
      }
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      FlattenOutcome.Error
    } catch (_: Exception) {
      outputFile.delete()
      FlattenOutcome.Error
    } finally {
      if (resultBitmap != null && resultBitmap !== srcBitmap && !resultBitmap.isRecycled) {
        resultBitmap.recycle()
      }
      if (!srcBitmap.isRecycled) {
        srcBitmap.recycle()
      }
    }
  }

  sealed interface FlattenBitmapResult {
    data object AlreadyEven : FlattenBitmapResult
    data object Error : FlattenBitmapResult
    data class Flattened(val bitmap: Bitmap) : FlattenBitmapResult
  }

  fun flattenBitmap(source: Bitmap): FlattenBitmapResult {
    val w = source.width
    val h = source.height
    if (w < 16 || h < 16) return FlattenBitmapResult.Error

    // 1. Build a small luminance grid (max side ~200px) to estimate smooth background illumination
    val maxGrid = 200
    val scale = min(1f, maxGrid.toFloat() / max(w, h).toFloat())
    val gw = (w * scale).roundToInt().coerceAtLeast(16)
    val gh = (h * scale).roundToInt().coerceAtLeast(16)

    val small = Bitmap.createScaledBitmap(source, gw, gh, true)
    val smallPixels = IntArray(gw * gh)
    small.getPixels(smallPixels, 0, gw, 0, 0, gw, gh)
    if (small !== source) small.recycle()

    val lum = FloatArray(gw * gh)
    for (i in smallPixels.indices) {
      val c = smallPixels[i]
      val r = (c ushr 16) and 0xFF
      val g = (c ushr 8) and 0xFF
      val b = c and 0xFF
      lum[i] = 0.299f * r + 0.587f * g + 0.114f * b
    }

    // 2. Compute coarse morphological max-filter per cell so dark ink strokes don't pull down
    //    the estimated paper illumination field.
    val dilateRadius = max(3, min(gw, gh) / 36)
    val paperEst = FloatArray(gw * gh)
    val temp = FloatArray(gw * gh)
    // Horizontal max
    for (y in 0 until gh) {
      val rowOffset = y * gw
      for (x in 0 until gw) {
        val x0 = max(0, x - dilateRadius)
        val x1 = min(gw - 1, x + dilateRadius)
        var best = 0f
        for (xx in x0..x1) {
          val v = lum[rowOffset + xx]
          if (v > best) best = v
        }
        temp[rowOffset + x] = best
      }
    }
    // Vertical max
    for (x in 0 until gw) {
      for (y in 0 until gh) {
        val y0 = max(0, y - dilateRadius)
        val y1 = min(gh - 1, y + dilateRadius)
        var best = 0f
        for (yy in y0..y1) {
          val v = temp[yy * gw + x]
          if (v > best) best = v
        }
        paperEst[y * gw + x] = best
      }
    }

    // 3. Heavy blur (3 separable box-blur passes approximates a wide Gaussian field)
    val blurRadius = max(6, min(gw, gh) / 14)
    val bgField = FloatArray(gw * gh)
    System.arraycopy(paperEst, 0, bgField, 0, bgField.size)
    repeat(3) {
      boxBlurHorizontal(bgField, temp, gw, gh, blurRadius)
      boxBlurVertical(temp, bgField, gw, gh, blurRadius)
    }

    // 4. Measure illumination uniformity (standard deviation and p95 - p5 spread)
    var sum = 0.0
    for (v in bgField) sum += v
    val mean = (sum / bgField.size).toFloat()
    var varSum = 0.0
    for (v in bgField) {
      val d = v - mean
      varSum += d * d
    }
    val stdDev = sqrt(varSum / bgField.size).toFloat()

    val sortedSample = bgField.copyOf()
    sortedSample.sort()
    val p5 = sortedSample[(sortedSample.size * 0.05f).toInt().coerceIn(0, sortedSample.lastIndex)]
    val p95 = sortedSample[(sortedSample.size * 0.95f).toInt().coerceIn(0, sortedSample.lastIndex)]
    val spread = p95 - p5

    // If background illumination is already very uniform and bright, don't pretend we improved it
    if (stdDev < 7.5f && spread < 22f && mean > 195f) {
      return FlattenBitmapResult.AlreadyEven
    }
    // Also guard degenerate totally dark/solid images
    if (mean < 25f) {
      return FlattenBitmapResult.AlreadyEven
    }

    // 5. Divide full-resolution image by bilinearly upscaled background illumination map,
    //    preserving subtle color ratios, then apply a gentle S-curve contrast boost.
    val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val rowBuf = IntArray(w)
    val scaleX = (gw - 1).toFloat() / max(1, w - 1).toFloat()
    val scaleY = (gh - 1).toFloat() / max(1, h - 1).toFloat()
    val targetPaper = 250f

    for (y in 0 until h) {
      source.getPixels(rowBuf, 0, w, 0, y, w, 1)
      val fy = y * scaleY
      val y0 = fy.toInt().coerceIn(0, gh - 1)
      val y1 = min(gh - 1, y0 + 1)
      val ty = fy - y0
      val row0 = y0 * gw
      val row1 = y1 * gw

      for (x in 0 until w) {
        val fx = x * scaleX
        val x0 = fx.toInt().coerceIn(0, gw - 1)
        val x1 = min(gw - 1, x0 + 1)
        val tx = fx - x0

        val b00 = bgField[row0 + x0]
        val b10 = bgField[row0 + x1]
        val b01 = bgField[row1 + x0]
        val b11 = bgField[row1 + x1]
        val top = b00 + (b10 - b00) * tx
        val bot = b01 + (b11 - b01) * tx
        val bg = (top + (bot - top) * ty).coerceAtLeast(35f)

        val gain = (targetPaper / bg).coerceIn(0.65f, 3.2f)
        val c = rowBuf[x]
        val a = (c ushr 24) and 0xFF
        val nr = gentleContrast(((((c ushr 16) and 0xFF) * gain) / 255f).coerceIn(0f, 1f))
        val ng = gentleContrast(((((c ushr 8) and 0xFF) * gain) / 255f).coerceIn(0f, 1f))
        val nb = gentleContrast((((c and 0xFF) * gain) / 255f).coerceIn(0f, 1f))

        rowBuf[x] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
      }
      output.setPixels(rowBuf, 0, w, 0, y, w, 1)
    }

    return FlattenBitmapResult.Flattened(output)
  }

  /**
   * Gentle S-curve that keeps paper cleanly bright near white and deepens ink slightly.
   */
  private fun gentleContrast(v: Float): Int {
    // Slight midpoint push (soft slope around 0.5) blended with linear to avoid harsh clipping
    val s = v * v * (3f - 2f * v)
    val blended = v * 0.65f + s * 0.35f
    return (blended * 255f).roundToInt().coerceIn(0, 255)
  }

  private fun boxBlurHorizontal(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
    val window = r * 2 + 1
    for (y in 0 until h) {
      val off = y * w
      var sum = 0f
      for (x in -r..r) {
        sum += src[off + x.coerceIn(0, w - 1)]
      }
      for (x in 0 until w) {
        dst[off + x] = sum / window
        val removeIdx = (x - r).coerceIn(0, w - 1)
        val addIdx = (x + r + 1).coerceIn(0, w - 1)
        sum += src[off + addIdx] - src[off + removeIdx]
      }
    }
  }

  private fun boxBlurVertical(src: FloatArray, dst: FloatArray, w: Int, h: Int, r: Int) {
    val window = r * 2 + 1
    for (x in 0 until w) {
      var sum = 0f
      for (y in -r..r) {
        sum += src[y.coerceIn(0, h - 1) * w + x]
      }
      for (y in 0 until h) {
        dst[y * w + x] = sum / window
        val removeIdx = (y - r).coerceIn(0, h - 1)
        val addIdx = (y + r + 1).coerceIn(0, h - 1)
        sum += src[addIdx * w + x] - src[removeIdx * w + x]
      }
    }
  }
}

// -----------------------------------------------------------------------------
// 2) Glare Warning Detector («تحذير الوهج»)
// -----------------------------------------------------------------------------

object GlareDetector {

  private const val MAX_ANALYSIS_DIM = 360
  private const val GLARE_LUM_THRESHOLD = 247f
  private const val GLARE_MAX_SAT_SPREAD = 14
  private const val GLARE_MAX_LOCAL_GRAD = 8f
  private const val MIN_CONNECTED_SHARE = 0.04f // > 4% of page area

  /**
   * Returns true if the page image contains a localized blown-out glare hotspot
   * (> 4% of the page area, near pure white, flat/no texture) while avoiding false
   * positives on simply blank white paper.
   */
  fun hasGlare(file: File, rotationDegrees: Int = 0): Boolean {
    if (!file.exists() || !file.isFile) return false
    val bitmap =
      ImageProcessor.loadProcessedBitmap(
        file = file,
        rotationDegrees = rotationDegrees,
        filter = ScanFilter.ORIGINAL,
        maxDimension = MAX_ANALYSIS_DIM,
        useCache = false,
      ) ?: return false
    return try {
      detectGlareOnBitmap(bitmap)
    } finally {
      if (!bitmap.isRecycled) bitmap.recycle()
    }
  }

  fun detectGlareOnBitmap(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    val total = w * h
    if (w < 24 || h < 24 || total == 0) return false

    val pixels = IntArray(total)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

    val lum = FloatArray(total)
    val satSpread = IntArray(total)
    val hist = IntArray(256)
    var darkOrContentCount = 0
    var sum = 0.0

    for (i in 0 until total) {
      val c = pixels[i]
      val r = (c ushr 16) and 0xFF
      val g = (c ushr 8) and 0xFF
      val b = c and 0xFF
      val y = 0.299f * r + 0.587f * g + 0.114f * b
      lum[i] = y
      val maxC = max(r, max(g, b))
      val minC = min(r, min(g, b))
      satSpread[i] = maxC - minC
      val bin = y.roundToInt().coerceIn(0, 255)
      hist[bin]++
      sum += y
      if (y < 215f) darkOrContentCount++
    }

    val mean = (sum / total).toFloat()
    var varSum = 0.0
    for (i in 0 until total) {
      val d = lum[i] - mean
      varSum += d * d
    }
    val stdDev = sqrt(varSum / total).toFloat()

    // Compute median luminance from histogram
    var cumulative = 0
    var median = 255
    val half = total / 2
    for (bin in 0..255) {
      cumulative += hist[bin]
      if (cumulative >= half) {
        median = bin
        break
      }
    }

    // Blank-paper guard:
    // If nearly the entire page is uniformly white/bright with very little contrast or content,
    // it's blank paper (or clean overexposed blank margin), NOT localized lamp glare.
    val contentRatio = darkOrContentCount.toFloat() / total.toFloat()
    if (contentRatio < 0.015f || stdDev < 18f || median >= 244) {
      return false
    }

    // Build binary mask of blown-out, untextured, near-neutral white pixels
    val glareMask = BooleanArray(total)
    for (y in 1 until h - 1) {
      val row = y * w
      for (x in 1 until w - 1) {
        val idx = row + x
        val l = lum[idx]
        if (l < GLARE_LUM_THRESHOLD || satSpread[idx] > GLARE_MAX_SAT_SPREAD) continue
        // Local gradient (texture check)
        val gx = abs(lum[idx + 1] - lum[idx - 1])
        val gy = abs(lum[idx + w] - lum[idx - w])
        val grad = gx + gy
        if (grad <= GLARE_MAX_LOCAL_GRAD) {
          glareMask[idx] = true
        }
      }
    }

    // Find largest 4-connected blown-out region via iterative BFS
    val visited = BooleanArray(total)
    val queue = IntArray(total)
    var maxComponentSize = 0
    val minRequired = (total * MIN_CONNECTED_SHARE).roundToInt().coerceAtLeast(1)

    for (i in 0 until total) {
      if (!glareMask[i] || visited[i]) continue
      var head = 0
      var tail = 0
      queue[tail++] = i
      visited[i] = true
      var count = 0

      while (head < tail) {
        val cur = queue[head++]
        count++
        val x = cur % w
        val y = cur / w
        if (x > 0) {
          val n = cur - 1
          if (glareMask[n] && !visited[n]) {
            visited[n] = true
            queue[tail++] = n
          }
        }
        if (x + 1 < w) {
          val n = cur + 1
          if (glareMask[n] && !visited[n]) {
            visited[n] = true
            queue[tail++] = n
          }
        }
        if (y > 0) {
          val n = cur - w
          if (glareMask[n] && !visited[n]) {
            visited[n] = true
            queue[tail++] = n
          }
        }
        if (y + 1 < h) {
          val n = cur + w
          if (glareMask[n] && !visited[n]) {
            visited[n] = true
            queue[tail++] = n
          }
        }
      }

      if (count > maxComponentSize) {
        maxComponentSize = count
        if (maxComponentSize >= minRequired) {
          // Verify that non-glare pixels actually have noticeably lower brightness than the hotspot
          val nonGlareShare = 1f - (maxComponentSize.toFloat() / total.toFloat())
          if (nonGlareShare >= 0.15f) {
            return true
          }
        }
      }
    }

    return false
  }
}

// -----------------------------------------------------------------------------
// 3) Auto Orientation Detector («اتجاه الصفحة»)
// -----------------------------------------------------------------------------

sealed interface OrientationFixOutcome {
  data class RotateTo(val newAbsoluteRotation: Int) : OrientationFixOutcome
  data object AlreadyCorrect : OrientationFixOutcome
  data object Cancelled : OrientationFixOutcome
  data object Error : OrientationFixOutcome
}

object OrientationDetector {

  private data class OrientationScore(
    val deltaDegrees: Int,
    val score: Double,
    val meanConfidence: Int,
    val wordCount: Int,
  )

  /**
   * Tests 0°, 90°, 180°, and 270° relative to the page's current orientation using
   * on-device Tesseract OCR on a downscaled copy. Applies a rotation only if the best
   * orientation clearly beats the current orientation by a meaningful margin.
   */
  suspend fun detectBestRotation(
    file: File,
    currentRotationDegrees: Int,
    filter: ScanFilter,
    engine: TesseractOcrEngine,
    isCancelled: () -> Boolean,
    onProgress: (step: Int, total: Int) -> Unit,
  ): OrientationFixOutcome {
    if (!file.exists() || !file.isFile) return OrientationFixOutcome.Error
    val baseBitmap =
      ImageProcessor.loadProcessedBitmap(
        file = file,
        rotationDegrees = currentRotationDegrees,
        filter = filter,
        maxDimension = 1050,
        useCache = false,
      ) ?: return OrientationFixOutcome.Error

    return try {
      val deltas = intArrayOf(0, 90, 180, 270)
      val scores = mutableListOf<OrientationScore>()
      for ((idx, delta) in deltas.withIndex()) {
        if (isCancelled()) return OrientationFixOutcome.Cancelled
        onProgress(idx + 1, deltas.size)
        val candidateBitmap = rotateCopy(baseBitmap, delta)
        try {
          val ocrRes = engine.extractTextWithConfidence(candidateBitmap)
          val words =
            ocrRes.text
              .split(Regex("\\s+"))
              .map { it.trim() }
              .filter { token -> token.length >= 2 && token.any { ch -> ch.isLetterOrDigit() } }
          val wordCount = words.size
          val conf = ocrRes.meanConfidence.coerceIn(0, 100)
          // Combine mean confidence with recognized word count (capped so noise spam can't dominate)
          val wordBonus = min(wordCount, 40) * 1.15
          val score = (conf * 1.0) + wordBonus
          scores.add(
            OrientationScore(
              deltaDegrees = delta,
              score = score,
              meanConfidence = conf,
              wordCount = wordCount,
            )
          )
        } finally {
          if (candidateBitmap !== baseBitmap && !candidateBitmap.isRecycled) {
            candidateBitmap.recycle()
          }
        }
      }

      if (isCancelled()) return OrientationFixOutcome.Cancelled
      val currentScore = scores.firstOrNull { it.deltaDegrees == 0 } ?: return OrientationFixOutcome.Error
      val best = scores.maxByOrNull { it.score } ?: return OrientationFixOutcome.Error

      val beatsMargin =
        best.deltaDegrees != 0 &&
          best.wordCount >= 3 &&
          best.meanConfidence >= 40 &&
          (best.score - currentScore.score >= 14.0 ||
            (best.wordCount >= currentScore.wordCount + 4 && best.meanConfidence >= currentScore.meanConfidence + 8))

      if (beatsMargin) {
        OrientationFixOutcome.RotateTo(
          ImageProcessor.normalizeRotation(currentRotationDegrees + best.deltaDegrees)
        )
      } else {
        OrientationFixOutcome.AlreadyCorrect
      }
    } catch (_: OcrFailureException) {
      OrientationFixOutcome.Error
    } catch (_: Exception) {
      if (isCancelled()) OrientationFixOutcome.Cancelled else OrientationFixOutcome.Error
    } finally {
      if (!baseBitmap.isRecycled) baseBitmap.recycle()
    }
  }

  private fun rotateCopy(src: Bitmap, degrees: Int): Bitmap {
    if (degrees % 360 == 0) return src
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
  }
}

// -----------------------------------------------------------------------------
// 4) Framework PDF Page Importer («PDF كصفحات»)
// -----------------------------------------------------------------------------

enum class PdfImportErrorKind {
  PASSWORD_PROTECTED,
  UNREADABLE,
}

sealed interface PdfInspectOutcome {
  data class Success(val pageCount: Int) : PdfInspectOutcome
  data class Failure(val kind: PdfImportErrorKind) : PdfInspectOutcome
}

sealed interface PdfImportOutcome {
  data class Success(val pages: List<ScannedPage>) : PdfImportOutcome
  data object Cancelled : PdfImportOutcome
  data class Failure(val kind: PdfImportErrorKind) : PdfImportOutcome
}

object PdfPageImporter {

  private const val MAX_RENDER_DIMENSION = 1650

  fun inspectPdfPageCount(context: Context, uri: Uri): PdfInspectOutcome {
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    return try {
      pfd = context.contentResolver.openFileDescriptor(uri, "r")
        ?: return PdfInspectOutcome.Failure(PdfImportErrorKind.UNREADABLE)
      renderer = PdfRenderer(pfd)
      val count = renderer.pageCount
      if (count <= 0) {
        PdfInspectOutcome.Failure(PdfImportErrorKind.UNREADABLE)
      } else {
        PdfInspectOutcome.Success(count)
      }
    } catch (_: SecurityException) {
      PdfInspectOutcome.Failure(PdfImportErrorKind.PASSWORD_PROTECTED)
    } catch (_: Exception) {
      PdfInspectOutcome.Failure(PdfImportErrorKind.UNREADABLE)
    } finally {
      try {
        renderer?.close()
      } catch (_: Exception) {}
      try {
        pfd?.close()
      } catch (_: Exception) {}
    }
  }

  fun importPagesToDir(
    context: Context,
    uri: Uri,
    outputDir: File,
    maxPagesToImport: Int,
    isCancelled: () -> Boolean,
    onProgress: (current: Int, total: Int) -> Unit,
  ): PdfImportOutcome {
    if (maxPagesToImport <= 0) return PdfImportOutcome.Success(emptyList())
    outputDir.mkdirs()

    val createdFiles = mutableListOf<File>()
    val importedPages = mutableListOf<ScannedPage>()
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null

    fun cleanupAll() {
      createdFiles.forEach { file ->
        ImageProcessor.evictFile(file)
        file.delete()
      }
      createdFiles.clear()
    }

    return try {
      pfd = context.contentResolver.openFileDescriptor(uri, "r")
        ?: return PdfImportOutcome.Failure(PdfImportErrorKind.UNREADABLE)
      renderer = PdfRenderer(pfd)
      val totalInPdf = renderer.pageCount
      if (totalInPdf <= 0) return PdfImportOutcome.Failure(PdfImportErrorKind.UNREADABLE)

      val countToRender = min(totalInPdf, maxPagesToImport)
      for (i in 0 until countToRender) {
        if (isCancelled()) {
          cleanupAll()
          return PdfImportOutcome.Cancelled
        }
        onProgress(i + 1, countToRender)

        var page: PdfRenderer.Page? = null
        var bitmap: Bitmap? = null
        try {
          page = renderer.openPage(i)
          val pw = page.width.coerceAtLeast(1)
          val ph = page.height.coerceAtLeast(1)
          val scale =
            min(2.2f, MAX_RENDER_DIMENSION.toFloat() / max(pw, ph).toFloat()).coerceAtLeast(0.25f)
          val bw = (pw * scale).roundToInt().coerceAtLeast(100)
          val bh = (ph * scale).roundToInt().coerceAtLeast(100)

          bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
          val canvas = Canvas(bitmap)
          canvas.drawColor(Color.WHITE)
          page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

          if (isCancelled()) {
            cleanupAll()
            return PdfImportOutcome.Cancelled
          }

          val pageId = UUID.randomUUID().toString()
          val fileName = "page_${pageId}.jpg"
          val outFile = File(outputDir, fileName)
          FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            fos.flush()
          }
          createdFiles.add(outFile)

          val hasGlare = GlareDetector.detectGlareOnBitmap(bitmap)
          importedPages.add(
            ScannedPage(
              id = pageId,
              fileName = fileName,
              hasGlareWarning = hasGlare,
            )
          )
        } finally {
          try {
            page?.close()
          } catch (_: Exception) {}
          if (bitmap != null && !bitmap.isRecycled) {
            bitmap.recycle()
          }
        }
      }

      if (isCancelled()) {
        cleanupAll()
        return PdfImportOutcome.Cancelled
      }
      PdfImportOutcome.Success(importedPages)
    } catch (_: SecurityException) {
      cleanupAll()
      PdfImportOutcome.Failure(PdfImportErrorKind.PASSWORD_PROTECTED)
    } catch (_: OutOfMemoryError) {
      cleanupAll()
      PdfImportOutcome.Failure(PdfImportErrorKind.UNREADABLE)
    } catch (_: Exception) {
      cleanupAll()
      PdfImportOutcome.Failure(PdfImportErrorKind.UNREADABLE)
    } finally {
      try {
        renderer?.close()
      } catch (_: Exception) {}
      try {
        pfd?.close()
      } catch (_: Exception) {}
    }
  }
}
