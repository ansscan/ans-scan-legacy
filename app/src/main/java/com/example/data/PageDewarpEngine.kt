package com.example.data

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.ScanFilter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure-Kotlin offline page dewarp engine.
 *
 * Estimates real text-line curvature from binarized horizontal strips, tracks continuous
 * baselines across strips, fits a smooth degree-3 polynomial vertical displacement curve
 * via weighted least squares, and remaps the image geometrically using bilinear sampling.
 *
 * Never invents curvature on blank/non-text pages: returns [DewarpEstimateResult.Unreliable]
 * or [DewarpEstimateResult.AlreadyFlat] when the geometry should not be touched.
 */
object PageDewarpEngine {

  private const val ANALYSIS_MAX_DIM = 900
  private const val NUM_STRIPS = 14
  private const val MIN_RELIABLE_LINES = 3
  private const val MIN_STRIPS_PER_LINE = 7

  /**
   * Smooth vertical displacement curve y_offset(u) = sum_{k=0..3} coeffs[k] * u^k,
   * where u = (x / width) - 0.5 in [-0.5, +0.5], returning displacement in normalized
   * fractions of image height (positive = bowed downward in source image).
   */
  data class DewarpCurve(
    val coeffsNormalized: DoubleArray,
    val detectedLineCount: Int,
    val maxDeflectionFraction: Float,
    val rmseFraction: Float,
    val sampledPolylines: List<List<Pair<Float, Float>>>, // normalized (x/w, y/h) for visual verification
  ) {
    fun offsetFractionAt(normX: Double): Double {
      val u = normX - 0.5
      val u2 = u * u
      val u3 = u2 * u
      return coeffsNormalized[0] +
        coeffsNormalized[1] * u +
        coeffsNormalized[2] * u2 +
        coeffsNormalized[3] * u3
    }

    override fun equals(other: Any?): Boolean {
      if (this === other) return true
      if (other !is DewarpCurve) return false
      return coeffsNormalized.contentEquals(other.coeffsNormalized) &&
        detectedLineCount == other.detectedLineCount &&
        maxDeflectionFraction == other.maxDeflectionFraction &&
        rmseFraction == other.rmseFraction
    }

    override fun hashCode(): Int {
      var result = coeffsNormalized.contentHashCode()
      result = 31 * result + detectedLineCount
      result = 31 * result + maxDeflectionFraction.hashCode()
      result = 31 * result + rmseFraction.hashCode()
      return result
    }
  }

  sealed interface DewarpEstimateResult {
    data class CurveReady(val curve: DewarpCurve) : DewarpEstimateResult
    data object AlreadyFlat : DewarpEstimateResult
    data class Unreliable(val reasonCode: UnreliableReason) : DewarpEstimateResult
  }

  enum class UnreliableReason {
    IMAGE_TOO_SMALL,
    TOO_FEW_TEXT_LINES,
    NOISY_CURVATURE,
  }

  fun estimateCurve(bitmap: Bitmap): DewarpEstimateResult {
    val srcW = bitmap.width
    val srcH = bitmap.height
    if (srcW < 120 || srcH < 120) {
      return DewarpEstimateResult.Unreliable(UnreliableReason.IMAGE_TOO_SMALL)
    }

    val scale = min(1f, ANALYSIS_MAX_DIM.toFloat() / max(srcW, srcH).toFloat())
    val w = (srcW * scale).roundToInt().coerceAtLeast(100)
    val h = (srcH * scale).roundToInt().coerceAtLeast(100)
    val work = if (w == srcW && h == srcH) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, true)

    return try {
      estimateCurveOnSizedBitmap(work)
    } finally {
      if (work !== bitmap && !work.isRecycled) work.recycle()
    }
  }

  private data class StripBand(val stripIdx: Int, val normX: Double, val normY: Double)

  private fun estimateCurveOnSizedBitmap(bitmap: Bitmap): DewarpEstimateResult {
    val w = bitmap.width
    val h = bitmap.height
    val total = w * h
    val pixels = IntArray(total)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

    // 1. Grayscale luminance
    val lum = IntArray(total)
    for (i in 0 until total) {
      val c = pixels[i]
      val r = (c ushr 16) and 0xFF
      val g = (c ushr 8) and 0xFF
      val b = c and 0xFF
      lum[i] = (299 * r + 587 * g + 114 * b) / 1000
    }

    // 2. Integral image for Bradley adaptive thresholding (robust to book-spine shadows)
    val stride = w + 1
    val integral = LongArray(stride * (h + 1))
    for (y in 0 until h) {
      var rowSum = 0L
      val srcRow = y * w
      val curRow = (y + 1) * stride
      val prevRow = y * stride
      for (x in 0 until w) {
        rowSum += lum[srcRow + x]
        integral[curRow + x + 1] = integral[prevRow + x + 1] + rowSum
      }
    }

    val halfWin = max(12, w / 22)
    val ink = BooleanArray(total)
    var inkCount = 0
    for (y in 0 until h) {
      val y0 = max(0, y - halfWin)
      val y1 = min(h - 1, y + halfWin)
      val rowOffset = y * w
      val r0 = y0 * stride
      val r1 = (y1 + 1) * stride
      for (x in 0 until w) {
        val x0 = max(0, x - halfWin)
        val x1 = min(w - 1, x + halfWin)
        val area = (x1 - x0 + 1) * (y1 - y0 + 1)
        val sum = integral[r1 + x1 + 1] - integral[r0 + x1 + 1] - integral[r1 + x0] + integral[r0 + x0]
        val localMean = sum / area
        // Require pixel to be noticeably darker than local mean and not near-white noise
        val px = lum[rowOffset + x]
        if (px < (localMean * 0.85).toInt() && px < 210) {
          ink[rowOffset + x] = true
          inkCount++
        }
      }
    }

    // Guard against blank or completely dark images
    val inkRatio = inkCount.toFloat() / total.toFloat()
    if (inkRatio < 0.008f || inkRatio > 0.55f) {
      return DewarpEstimateResult.Unreliable(UnreliableReason.TOO_FEW_TEXT_LINES)
    }

    // 3. Slice active page width (trimmed 4% margins) into NUM_STRIPS vertical strips
    val marginX = (w * 0.04f).roundToInt()
    val marginY = (h * 0.03f).roundToInt()
    val usableW = max(NUM_STRIPS, w - marginX * 2)
    val stripW = usableW.toFloat() / NUM_STRIPS.toFloat()

    val minBandH = max(2, (h * 0.006f).roundToInt())
    val maxBandH = max(minBandH + 4, (h * 0.065f).roundToInt())

    val bandsPerStrip = Array(NUM_STRIPS) { mutableListOf<StripBand>() }
    for (s in 0 until NUM_STRIPS) {
      val sx0 = (marginX + s * stripW).roundToInt().coerceIn(0, w - 1)
      val sx1 = (marginX + (s + 1) * stripW).roundToInt().coerceIn(sx0 + 1, w)
      val curStripW = sx1 - sx0
      val normX = ((sx0 + sx1) * 0.5) / w.toDouble()

      val rawProj = FloatArray(h)
      var peak = 0f
      for (y in marginY until (h - marginY)) {
        var count = 0
        val row = y * w
        for (x in sx0 until sx1) {
          if (ink[row + x]) count++
        }
        val density = count.toFloat() / curStripW.toFloat()
        rawProj[y] = density
        if (density > peak) peak = density
      }

      if (peak < 0.04f) continue

      // Light vertical smoothing (radius 2) so ascenders/descenders merge cleanly into one text band
      val smoothed = FloatArray(h)
      for (y in marginY until (h - marginY)) {
        var sum = 0f
        var cnt = 0
        for (yy in max(marginY, y - 2)..min(h - marginY - 1, y + 2)) {
          sum += rawProj[yy]
          cnt++
        }
        smoothed[y] = if (cnt > 0) sum / cnt else 0f
      }

      val threshold = max(0.032f, peak * 0.22f)
      var inBand = false
      var bandStart = 0
      for (y in marginY until (h - marginY)) {
        val active = smoothed[y] >= threshold
        if (active && !inBand) {
          inBand = true
          bandStart = y
        } else if (!active && inBand) {
          inBand = false
          val bandEnd = y - 1
          val bandH = bandEnd - bandStart + 1
          if (bandH in minBandH..maxBandH) {
            // Use ink-weighted baseline (slightly lower than centroid to track Arabic baselines cleanly)
            var wSum = 0.0
            var wySum = 0.0
            for (yy in bandStart..bandEnd) {
              val weight = rawProj[yy].toDouble()
              wSum += weight
              wySum += weight * yy
            }
            val center = if (wSum > 0.0) wySum / wSum else (bandStart + bandEnd) * 0.5
            bandsPerStrip[s].add(StripBand(s, normX, center / h.toDouble()))
          }
        }
      }
    }

    // 4. Track continuous text lines outward from the middle strip (robust for spine curves!)
    val centerStrip = NUM_STRIPS / 2
    val maxStepY = 0.032 // max vertical jump between adjacent strips (fraction of height)
    val used = Array(NUM_STRIPS) { BooleanArray(bandsPerStrip[it].size) }

    // Seed from strips near the center in case center strip sits inside a gutter
    val seedOrder = listOf(centerStrip, centerStrip - 1, centerStrip + 1, centerStrip - 2, centerStrip + 2)
      .filter { it in 0 until NUM_STRIPS }

    val trackedLines = mutableListOf<List<StripBand>>()
    for (seedStrip in seedOrder) {
      val candidates = bandsPerStrip[seedStrip]
      for (bIdx in candidates.indices) {
        if (used[seedStrip][bIdx]) continue
        val chain = mutableListOf<StripBand>()
        val seedBand = candidates[bIdx]
        used[seedStrip][bIdx] = true
        chain.add(seedBand)

        // Expand left
        var prevY = seedBand.normY
        var skipped = 0
        for (s in (seedStrip - 1) downTo 0) {
          val matchIdx = findClosestUnused(bandsPerStrip[s], used[s], prevY, maxStepY * (1.0 + skipped * 0.45))
          if (matchIdx >= 0) {
            used[s][matchIdx] = true
            val found = bandsPerStrip[s][matchIdx]
            chain.add(found)
            prevY = found.normY
            skipped = 0
          } else {
            skipped++
            if (skipped > 2) break
          }
        }

        // Expand right
        prevY = seedBand.normY
        skipped = 0
        for (s in (seedStrip + 1) until NUM_STRIPS) {
          val matchIdx = findClosestUnused(bandsPerStrip[s], used[s], prevY, maxStepY * (1.0 + skipped * 0.45))
          if (matchIdx >= 0) {
            used[s][matchIdx] = true
            val found = bandsPerStrip[s][matchIdx]
            chain.add(found)
            prevY = found.normY
            skipped = 0
          } else {
            skipped++
            if (skipped > 2) break
          }
        }

        if (chain.size >= MIN_STRIPS_PER_LINE) {
          trackedLines.add(chain.sortedBy { it.stripIdx })
        }
      }
    }

    if (trackedLines.size < MIN_RELIABLE_LINES) {
      return DewarpEstimateResult.Unreliable(UnreliableReason.TOO_FEW_TEXT_LINES)
    }

    // 5. Build displacement observations (remove each line's own mean Y so lines pool together)
    val obsX = mutableListOf<Double>()
    val obsDy = mutableListOf<Double>()
    trackedLines.forEach { line ->
      val meanY = line.map { it.normY }.average()
      line.forEach { pt ->
        obsX.add(pt.normX - 0.5) // centered u in [-0.5, 0.5]
        obsDy.add(pt.normY - meanY)
      }
    }

    // 6. Fit degree-3 polynomial using iteratively reweighted least squares (Huber-like)
    //    so one outlier line (e.g. a stamp/caption) cannot distort the smooth curve.
    val weights = DoubleArray(obsX.size) { 1.0 }
    var coeffs = fitCubicPoly(obsX, obsDy, weights)
      ?: return DewarpEstimateResult.Unreliable(UnreliableReason.NOISY_CURVATURE)

    repeat(2) {
      val residuals = DoubleArray(obsX.size) { i ->
        obsDy[i] - evalCubic(coeffs, obsX[i])
      }
      val absRes = residuals.map { abs(it) }.sorted()
      val mad = absRes[absRes.size / 2].coerceAtLeast(0.0025)
      val scaleH = 1.4826 * mad * 1.5
      for (i in obsX.indices) {
        val ar = abs(residuals[i])
        weights[i] = if (ar <= scaleH) 1.0 else (scaleH / ar).coerceAtLeast(0.1)
      }
      coeffs = fitCubicPoly(obsX, obsDy, weights) ?: coeffs
    }

    // Measure RMSE after robust fit to reject chaotic non-text / multi-column tilted photos
    var sqErr = 0.0
    for (i in obsX.indices) {
      val r = obsDy[i] - evalCubic(coeffs, obsX[i])
      sqErr += r * r
    }
    val rmse = sqrt(sqErr / obsX.size).toFloat()
    if (rmse > 0.022f) {
      return DewarpEstimateResult.Unreliable(UnreliableReason.NOISY_CURVATURE)
    }

    // Zero-mean shift so the center of the page doesn't drift vertically
    var sumEval = 0.0
    val samples = 41
    for (i in 0 until samples) {
      val u = -0.5 + i.toDouble() / (samples - 1).toDouble()
      sumEval += evalCubic(coeffs, u)
    }
    val meanEval = sumEval / samples
    val centeredCoeffs = doubleArrayOf(coeffs[0] - meanEval, coeffs[1], coeffs[2], coeffs[3])

    // Measure peak-to-peak deflection across the usable width
    var minOff = Double.POSITIVE_INFINITY
    var maxOff = Double.NEGATIVE_INFINITY
    for (i in 0 until samples) {
      val u = -0.5 + i.toDouble() / (samples - 1).toDouble()
      val v = evalCubic(centeredCoeffs, u)
      if (v < minOff) minOff = v
      if (v > maxOff) maxOff = v
    }
    val maxDeflection = (maxOff - minOff).toFloat()
    if (maxDeflection < 0.0038f) {
      return DewarpEstimateResult.AlreadyFlat
    }

    val polylines =
      trackedLines.take(10).map { line ->
        line.map { it.normX.toFloat() to it.normY.toFloat() }
      }

    return DewarpEstimateResult.CurveReady(
      DewarpCurve(
        coeffsNormalized = centeredCoeffs,
        detectedLineCount = trackedLines.size,
        maxDeflectionFraction = maxDeflection,
        rmseFraction = rmse,
        sampledPolylines = polylines,
      )
    )
  }

  private fun findClosestUnused(
    list: List<StripBand>,
    used: BooleanArray,
    targetY: Double,
    maxJump: Double,
  ): Int {
    var bestIdx = -1
    var bestDiff = maxJump
    for (i in list.indices) {
      if (used[i]) continue
      val d = abs(list[i].normY - targetY)
      if (d < bestDiff) {
        bestDiff = d
        bestIdx = i
      }
    }
    return bestIdx
  }

  private fun evalCubic(c: DoubleArray, u: Double): Double {
    val u2 = u * u
    return c[0] + c[1] * u + c[2] * u2 + c[3] * u2 * u
  }

  /**
   * Weighted least squares fit for degree-3 polynomial using 4x4 normal equations
   * solved via Gaussian elimination with partial pivoting.
   */
  private fun fitCubicPoly(uList: List<Double>, yList: List<Double>, weights: DoubleArray): DoubleArray? {
    val n = 4
    val ata = Array(n) { DoubleArray(n) }
    val aty = DoubleArray(n)

    for (idx in uList.indices) {
      val u = uList[idx]
      val y = yList[idx]
      val wt = weights[idx]
      val p = doubleArrayOf(1.0, u, u * u, u * u * u)
      for (r in 0 until n) {
        aty[r] += wt * p[r] * y
        for (c in 0 until n) {
          ata[r][c] += wt * p[r] * p[c]
        }
      }
    }
    // Tiny ridge stabilizer to prevent singular matrix if samples cluster narrowly
    for (i in 0 until n) ata[i][i] += 1e-6

    // Gaussian elimination with partial pivoting
    val mat = Array(n) { r -> DoubleArray(n + 1) { c -> if (c < n) ata[r][c] else aty[r] } }
    for (col in 0 until n) {
      var pivotRow = col
      var pivotVal = abs(mat[col][col])
      for (r in (col + 1) until n) {
        val av = abs(mat[r][col])
        if (av > pivotVal) {
          pivotVal = av
          pivotRow = r
        }
      }
      if (pivotVal < 1e-10) return null
      if (pivotRow != col) {
        val tmp = mat[col]
        mat[col] = mat[pivotRow]
        mat[pivotRow] = tmp
      }
      val diag = mat[col][col]
      for (c in col..n) mat[col][c] /= diag
      for (r in 0 until n) {
        if (r == col) continue
        val factor = mat[r][col]
        for (c in col..n) mat[r][c] -= factor * mat[col][c]
      }
    }
    return DoubleArray(n) { r -> mat[r][n] }
  }

  /**
   * Applies the smooth vertical displacement curve [curve] geometrically to [source]
   * using bilinear interpolation along Y. Out-of-bounds areas are filled with the estimated
   * paper background color.
   */
  fun applyDewarp(
    source: Bitmap,
    curve: DewarpCurve,
    strength: Float = 1.0f,
  ): Bitmap {
    val w = source.width
    val h = source.height
    if (abs(strength) < 0.01f || w < 2 || h < 2) {
      return source.copy(Bitmap.Config.ARGB_8888, false)
    }

    val srcPixels = IntArray(w * h)
    source.getPixels(srcPixels, 0, w, 0, 0, w, h)
    val bgColor = estimatePaperBackgroundColor(srcPixels, w, h)
    val dstPixels = IntArray(w * h)

    // Precompute vertical offset for each column X
    val colShift = FloatArray(w)
    for (x in 0 until w) {
      val normX = x.toDouble() / max(1, w - 1).toDouble()
      colShift[x] = (curve.offsetFractionAt(normX) * h.toDouble() * strength.toDouble()).toFloat()
    }

    val maxY = (h - 1).toFloat()
    for (x in 0 until w) {
      val shift = colShift[x]
      for (y in 0 until h) {
        val sy = y + shift
        val outIdx = y * w + x
        if (sy < 0f || sy > maxY) {
          dstPixels[outIdx] = bgColor
          continue
        }
        val y0 = floor(sy).toInt().coerceIn(0, h - 1)
        val y1 = ceil(sy).toInt().coerceIn(0, h - 1)
        val t = sy - y0
        if (y0 == y1 || t < 0.001f) {
          dstPixels[outIdx] = srcPixels[y0 * w + x]
        } else {
          val c0 = srcPixels[y0 * w + x]
          val c1 = srcPixels[y1 * w + x]
          val inv = 1f - t
          val r = (((c0 ushr 16) and 0xFF) * inv + ((c1 ushr 16) and 0xFF) * t).roundToInt().coerceIn(0, 255)
          val g = (((c0 ushr 8) and 0xFF) * inv + ((c1 ushr 8) and 0xFF) * t).roundToInt().coerceIn(0, 255)
          val b = ((c0 and 0xFF) * inv + (c1 and 0xFF) * t).roundToInt().coerceIn(0, 255)
          dstPixels[outIdx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
      }
    }

    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(dstPixels, 0, w, 0, 0, w, h)
    return out
  }

  private fun estimatePaperBackgroundColor(pixels: IntArray, w: Int, h: Int): Int {
    // Sample every ~12th pixel along borders & interior to get a clean bright paper median
    val rList = ArrayList<Int>(1024)
    val gList = ArrayList<Int>(1024)
    val bList = ArrayList<Int>(1024)
    val stepX = max(1, w / 36)
    val stepY = max(1, h / 36)
    var y = 0
    while (y < h) {
      val row = y * w
      var x = 0
      while (x < w) {
        val c = pixels[row + x]
        val r = (c ushr 16) and 0xFF
        val g = (c ushr 8) and 0xFF
        val b = c and 0xFF
        val lum = (299 * r + 587 * g + 114 * b) / 1000
        if (lum >= 165) {
          rList.add(r)
          gList.add(g)
          bList.add(b)
        }
        x += stepX
      }
      y += stepY
    }
    if (rList.isEmpty()) return Color.WHITE
    rList.sort()
    gList.sort()
    bList.sort()
    val mid = (rList.size * 0.65f).toInt().coerceIn(0, rList.lastIndex)
    return Color.rgb(rList[mid], gList[mid], bList[mid])
  }

  /**
   * Loads full-resolution page image, applies [curve] with [strength], and saves JPEG to [outputFile].
   * Returns 1 on success, -1 on error.
   */
  fun dewarpToFile(
    sourceFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    curve: DewarpCurve,
    strength: Float,
    outputFile: File,
    maxSaveDim: Int = 2600,
  ): Int {
    if (!sourceFile.exists() || !sourceFile.isFile) return -1
    val srcBitmap =
      ImageProcessor.loadProcessedBitmap(
        file = sourceFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = maxSaveDim,
        useCache = false,
      ) ?: return -1

    var resultBitmap: Bitmap? = null
    return try {
      resultBitmap = applyDewarp(srcBitmap, curve, strength)
      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        if (!resultBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)) {
          outputFile.delete()
          return -1
        }
        fos.flush()
      }
      if (outputFile.exists() && outputFile.length() > 0L) 1 else {
        outputFile.delete()
        -1
      }
    } catch (_: OutOfMemoryError) {
      outputFile.delete()
      -1
    } catch (_: Exception) {
      outputFile.delete()
      -1
    } finally {
      if (resultBitmap != null && resultBitmap !== srcBitmap && !resultBitmap.isRecycled) {
        resultBitmap.recycle()
      }
      if (!srcBitmap.isRecycled) srcBitmap.recycle()
    }
  }
}
