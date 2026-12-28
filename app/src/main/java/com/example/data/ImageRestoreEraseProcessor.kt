package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.model.EraseStroke
import com.example.model.RestoreEnhanceParams
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class RestoreEnhanceResult(
  val bitmap: Bitmap,
  val changed: Boolean,
)

data class SmartEraseResult(
  val bitmap: Bitmap,
  val changed: Boolean,
)

/**
 * Pure on-device pixel processing pipelines for:
 * 1) «استعادة وتحسين»: median denoise, S-curve + local contrast boost, separable Gaussian unsharp mask.
 * 2) «مسح ذكي»: surrounding paper color ring estimation + Gauss-Seidel diffusion + feathered edge blend.
 */
object ImageRestoreEraseProcessor {

  fun applyRestoreEnhance(
    source: Bitmap,
    params: RestoreEnhanceParams,
  ): RestoreEnhanceResult {
    if (params.isZero) {
      return RestoreEnhanceResult(source, changed = false)
    }
    val w = source.width
    val h = source.height
    if (w < 4 || h < 4) {
      return RestoreEnhanceResult(source, changed = false)
    }

    val total = w * h
    val pixels =
      try {
        IntArray(total).also { source.getPixels(it, 0, w, 0, 0, w, h) }
      } catch (_: OutOfMemoryError) {
        return RestoreEnhanceResult(source, changed = false)
      }

    // Keep lightweight original samples for honest change detection
    val stride = max(1, total / 24_000)
    val sampleCount = (total + stride - 1) / stride
    val origSampleR = IntArray(sampleCount)
    val origSampleG = IntArray(sampleCount)
    val origSampleB = IntArray(sampleCount)
    var sIdx = 0
    var pIdx = 0
    while (pIdx < total) {
      val c = pixels[pIdx]
      origSampleR[sIdx] = (c shr 16) and 0xFF
      origSampleG[sIdx] = (c shr 8) and 0xFF
      origSampleB[sIdx] = c and 0xFF
      sIdx++
      pIdx += stride
    }

    var working = pixels
    try {
      if (params.denoise > 0) {
        working = applyMedianDenoise(working, w, h, params.denoise.coerceIn(0, 100))
      }
      if (params.contrast > 0) {
        working = applyContrastAndLocalBoost(working, w, h, params.contrast.coerceIn(0, 100))
      }
      if (params.sharpen > 0) {
        working = applyGaussianUnsharpMask(working, w, h, params.sharpen.coerceIn(0, 100))
      }
    } catch (_: OutOfMemoryError) {
      return RestoreEnhanceResult(source, changed = false)
    }

    // Check if the output differs meaningfully from the input
    var changedSamples = 0
    sIdx = 0
    pIdx = 0
    while (pIdx < total && sIdx < sampleCount) {
      val c = working[pIdx]
      val r = (c shr 16) and 0xFF
      val g = (c shr 8) and 0xFF
      val b = c and 0xFF
      val diff = abs(r - origSampleR[sIdx]) + abs(g - origSampleG[sIdx]) + abs(b - origSampleB[sIdx])
      if (diff >= 3) {
        changedSamples++
      }
      sIdx++
      pIdx += stride
    }
    if (changedSamples < (sampleCount * 0.005).toInt().coerceAtLeast(1)) {
      return RestoreEnhanceResult(source, changed = false)
    }

    return try {
      val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      out.setPixels(working, 0, w, 0, 0, w, h)
      RestoreEnhanceResult(out, changed = true)
    } catch (_: OutOfMemoryError) {
      RestoreEnhanceResult(source, changed = false)
    }
  }

  private fun applyMedianDenoise(
    input: IntArray,
    w: Int,
    h: Int,
    strength: Int,
  ): IntArray {
    val radius = if (strength <= 70) 1 else 2
    val passes =
      when {
        strength <= 45 -> 1
        strength <= 70 -> 2
        strength <= 85 -> 1
        else -> 2
      }
    val blend =
      when {
        strength <= 45 -> 0.40f + 0.60f * (strength / 45f)
        strength <= 70 -> 0.70f + 0.30f * ((strength - 45) / 25f)
        strength <= 85 -> 0.80f + 0.20f * ((strength - 70) / 15f)
        else -> 1f
      }

    var src = input
    var dst = IntArray(w * h)
    val winSize = (radius * 2 + 1) * (radius * 2 + 1)
    val rWin = IntArray(winSize)
    val gWin = IntArray(winSize)
    val bWin = IntArray(winSize)
    val mid = winSize / 2

    for (pass in 0 until passes) {
      for (y in 0 until h) {
        val rowOff = y * w
        for (x in 0 until w) {
          var k = 0
          for (dy in -radius..radius) {
            val yy = (y + dy).coerceIn(0, h - 1)
            val nRowOff = yy * w
            for (dx in -radius..radius) {
              val xx = (x + dx).coerceIn(0, w - 1)
              val c = src[nRowOff + xx]
              rWin[k] = (c shr 16) and 0xFF
              gWin[k] = (c shr 8) and 0xFF
              bWin[k] = c and 0xFF
              k++
            }
          }
          insertionSort(rWin, k)
          insertionSort(gWin, k)
          insertionSort(bWin, k)

          val orig = src[rowOff + x]
          val a = (orig ushr 24) and 0xFF
          val mr = rWin[mid]
          val mg = gWin[mid]
          val mb = bWin[mid]

          if (pass == passes - 1 && blend < 0.999f) {
            val or = (orig shr 16) and 0xFF
            val og = (orig shr 8) and 0xFF
            val ob = orig and 0xFF
            val fr = (or + (mr - or) * blend).roundToInt().coerceIn(0, 255)
            val fg = (og + (mg - og) * blend).roundToInt().coerceIn(0, 255)
            val fb = (ob + (mb - ob) * blend).roundToInt().coerceIn(0, 255)
            dst[rowOff + x] = (a shl 24) or (fr shl 16) or (fg shl 8) or fb
          } else {
            dst[rowOff + x] = (a shl 24) or (mr shl 16) or (mg shl 8) or mb
          }
        }
      }
      if (pass < passes - 1) {
        val tmp = src
        src = dst
        dst = tmp
      }
    }
    return dst
  }

  private fun insertionSort(arr: IntArray, count: Int) {
    for (i in 1 until count) {
      val key = arr[i]
      var j = i - 1
      while (j >= 0 && arr[j] > key) {
        arr[j + 1] = arr[j]
        j--
      }
      arr[j + 1] = key
    }
  }

  private fun applyContrastAndLocalBoost(
    input: IntArray,
    w: Int,
    h: Int,
    strength: Int,
  ): IntArray {
    val s = strength / 100f
    // Global S-curve LUT with soft shoulder/toe clipping protection
    val sCurveLut = IntArray(256)
    val curveAmount = s * 0.85f
    for (v in 0..255) {
      val t = v / 255f
      val sVal = (0.5 - 0.5 * cos(PI * t)).toFloat()
      val blended = (t + (sVal - t) * curveAmount).coerceIn(0f, 1f)
      sCurveLut[v] = (blended * 255f).roundToInt().coerceIn(0, 255)
    }

    val total = w * h
    val curved = IntArray(total)
    val luma = FloatArray(total)
    for (i in 0 until total) {
      val c = input[i]
      val a = (c ushr 24) and 0xFF
      val r = sCurveLut[(c shr 16) and 0xFF]
      val g = sCurveLut[(c shr 8) and 0xFF]
      val b = sCurveLut[c and 0xFF]
      curved[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
      luma[i] = r * 0.299f + g * 0.587f + b * 0.114f
    }

    // Subtle local contrast boost using a separable box blur over luminance
    val localRadius = max(3, min(10, min(w, h) / 140))
    val blurredLuma = separableBoxBlurFloat(luma, w, h, localRadius)
    val localAmount = s * 0.32f
    val out = IntArray(total)
    for (i in 0 until total) {
      val c = curved[i]
      val a = (c ushr 24) and 0xFF
      val r = (c shr 16) and 0xFF
      val g = (c shr 8) and 0xFF
      val b = c and 0xFF
      val lum = luma[i]
      val detail = lum - blurredLuma[i]
      // Clipping protection near pure black and pure white
      val protection = 1f - abs((lum / 127.5f) - 1f).let { it * it }
      val delta = detail * localAmount * protection
      val nr = (r + delta).roundToInt().coerceIn(0, 255)
      val ng = (g + delta).roundToInt().coerceIn(0, 255)
      val nb = (b + delta).roundToInt().coerceIn(0, 255)
      out[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
    }
    return out
  }

  private fun applyGaussianUnsharpMask(
    input: IntArray,
    w: Int,
    h: Int,
    strength: Int,
  ): IntArray {
    val total = w * h
    val rCh = FloatArray(total)
    val gCh = FloatArray(total)
    val bCh = FloatArray(total)
    for (i in 0 until total) {
      val c = input[i]
      rCh[i] = ((c shr 16) and 0xFF).toFloat()
      gCh[i] = ((c shr 8) and 0xFF).toFloat()
      bCh[i] = (c and 0xFF).toFloat()
    }

    // Separable Gaussian kernel: radius 1 (3-tap) for <= 55, radius 2 (5-tap) for > 55
    val kernel =
      if (strength <= 55) floatArrayOf(0.25f, 0.5f, 0.25f)
      else floatArrayOf(0.0625f, 0.25f, 0.375f, 0.25f, 0.0625f)

    val blurR = separableConvolve(rCh, w, h, kernel)
    val blurG = separableConvolve(gCh, w, h, kernel)
    val blurB = separableConvolve(bCh, w, h, kernel)

    val amount = (strength / 100f) * 2.15f
    val out = IntArray(total)
    for (i in 0 until total) {
      val a = (input[i] ushr 24) and 0xFF
      val dr = rCh[i] - blurR[i]
      val dg = gCh[i] - blurG[i]
      val db = bCh[i] - blurB[i]

      // Tiny coring threshold prevents sharpening flat paper grain
      val nr =
        (rCh[i] + if (abs(dr) > 2f) dr * amount else 0f).roundToInt().coerceIn(0, 255)
      val ng =
        (gCh[i] + if (abs(dg) > 2f) dg * amount else 0f).roundToInt().coerceIn(0, 255)
      val nb =
        (bCh[i] + if (abs(db) > 2f) db * amount else 0f).roundToInt().coerceIn(0, 255)
      out[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
    }
    return out
  }

  private fun separableConvolve(
    src: FloatArray,
    w: Int,
    h: Int,
    kernel: FloatArray,
  ): FloatArray {
    val radius = kernel.size / 2
    val temp = FloatArray(w * h)
    val out = FloatArray(w * h)

    // Horizontal pass
    for (y in 0 until h) {
      val rowOff = y * w
      for (x in 0 until w) {
        var sum = 0f
        for (k in -radius..radius) {
          val xx = (x + k).coerceIn(0, w - 1)
          sum += src[rowOff + xx] * kernel[k + radius]
        }
        temp[rowOff + x] = sum
      }
    }

    // Vertical pass
    for (y in 0 until h) {
      val rowOff = y * w
      for (x in 0 until w) {
        var sum = 0f
        for (k in -radius..radius) {
          val yy = (y + k).coerceIn(0, h - 1)
          sum += temp[yy * w + x] * kernel[k + radius]
        }
        out[rowOff + x] = sum
      }
    }
    return out
  }

  private fun separableBoxBlurFloat(
    src: FloatArray,
    w: Int,
    h: Int,
    radius: Int,
  ): FloatArray {
    val temp = FloatArray(w * h)
    val out = FloatArray(w * h)
    val win = radius * 2 + 1

    // Horizontal sliding sum
    for (y in 0 until h) {
      val rowOff = y * w
      var sum = 0f
      for (dx in -radius..radius) {
        sum += src[rowOff + dx.coerceIn(0, w - 1)]
      }
      for (x in 0 until w) {
        temp[rowOff + x] = sum / win
        val removeX = (x - radius).coerceIn(0, w - 1)
        val addX = (x + radius + 1).coerceIn(0, w - 1)
        sum += src[rowOff + addX] - src[rowOff + removeX]
      }
    }

    // Vertical sliding sum
    for (x in 0 until w) {
      var sum = 0f
      for (dy in -radius..radius) {
        sum += temp[dy.coerceIn(0, h - 1) * w + x]
      }
      for (y in 0 until h) {
        out[y * w + x] = sum / win
        val removeY = (y - radius).coerceIn(0, h - 1)
        val addY = (y + radius + 1).coerceIn(0, h - 1)
        sum += temp[addY * w + x] - temp[removeY * w + x]
      }
    }
    return out
  }

  /**
   * Smart Erase:
   * - Rasterizes normalized paint strokes into a binary mask.
   * - Estimates surrounding paper color from an unmasked ring around the mask (bright-biased median).
   * - Seeds masked pixels and runs iterative Gauss-Seidel boundary averaging inward.
   * - Feathers the mask edge so no visible hard seam or rectangle appears.
   * Does NOT invent content or remove complex objects.
   */
  fun applySmartErase(
    source: Bitmap,
    strokes: List<EraseStroke>,
  ): SmartEraseResult {
    if (strokes.isEmpty() || strokes.all { it.points.isEmpty() }) {
      return SmartEraseResult(source, changed = false)
    }
    val w = source.width
    val h = source.height
    if (w < 8 || h < 8) {
      return SmartEraseResult(source, changed = false)
    }

    val maskBitmap =
      try {
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      } catch (_: OutOfMemoryError) {
        return SmartEraseResult(source, changed = false)
      }

    val maskBytes = ByteArray(w * h)
    var minX = w
    var maxX = 0
    var minY = h
    var maxY = 0
    var maskedCount = 0

    try {
      val canvas = Canvas(maskBitmap)
      canvas.drawColor(Color.TRANSPARENT)
      val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeJoin = Paint.Join.ROUND
        }
      val dotPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          style = Paint.Style.FILL
        }

      val refDim = min(w, h).toFloat()
      strokes.forEach { stroke ->
        if (stroke.points.isEmpty()) return@forEach
        val brushPx = (stroke.brushWidthFraction * refDim).coerceAtLeast(4f)
        paint.strokeWidth = brushPx
        if (stroke.points.size == 1) {
          val p = stroke.points.first()
          canvas.drawCircle(p.x * w, p.y * h, brushPx / 2f, dotPaint)
        } else {
          val path = Path()
          stroke.points.forEachIndexed { idx, p ->
            val px = p.x * w
            val py = p.y * h
            if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
          }
          canvas.drawPath(path, paint)
        }
      }

      val maskPixels = IntArray(w * h)
      maskBitmap.getPixels(maskPixels, 0, w, 0, 0, w, h)
      for (y in 0 until h) {
        val rowOff = y * w
        for (x in 0 until w) {
          val alpha = (maskPixels[rowOff + x] ushr 24) and 0xFF
          if (alpha >= 96) {
            maskBytes[rowOff + x] = 1
            maskedCount++
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
          }
        }
      }
    } catch (_: OutOfMemoryError) {
      return SmartEraseResult(source, changed = false)
    } finally {
      maskBitmap.recycle()
    }

    if (maskedCount == 0 || minX > maxX || minY > maxY) {
      return SmartEraseResult(source, changed = false)
    }

    val pixels =
      try {
        IntArray(w * h).also { source.getPixels(it, 0, w, 0, 0, w, h) }
      } catch (_: OutOfMemoryError) {
        return SmartEraseResult(source, changed = false)
      }

    val ringWidth = (min(w, h) * 0.015f).roundToInt().coerceIn(6, 18)
    val featherRadius = (min(w, h) * 0.005f).roundToInt().coerceIn(2, 6)
    val pad = ringWidth + featherRadius + 2
    val roiMinX = (minX - pad).coerceAtLeast(0)
    val roiMaxX = (maxX + pad).coerceAtMost(w - 1)
    val roiMinY = (minY - pad).coerceAtLeast(0)
    val roiMaxY = (maxY + pad).coerceAtMost(h - 1)
    val rw = roiMaxX - roiMinX + 1
    val rh = roiMaxY - roiMinY + 1
    val roiTotal = rw * rh

    val roiMask = ByteArray(roiTotal)
    val rBuf = FloatArray(roiTotal)
    val gBuf = FloatArray(roiTotal)
    val bBuf = FloatArray(roiTotal)

    for (ry in 0 until rh) {
      val sy = roiMinY + ry
      val srcRow = sy * w
      val roiRow = ry * rw
      for (rx in 0 until rw) {
        val sx = roiMinX + rx
        val ri = roiRow + rx
        val c = pixels[srcRow + sx]
        roiMask[ri] = maskBytes[srcRow + sx]
        rBuf[ri] = ((c shr 16) and 0xFF).toFloat()
        gBuf[ri] = ((c shr 8) and 0xFF).toFloat()
        bBuf[ri] = (c and 0xFF).toFloat()
      }
    }

    // Collect unmasked ring samples within Manhattan distance ringWidth around mask pixels
    val rHistAll = IntArray(256)
    val gHistAll = IntArray(256)
    val bHistAll = IntArray(256)
    val rHistBright = IntArray(256)
    val gHistBright = IntArray(256)
    val bHistBright = IntArray(256)
    var ringAllCount = 0
    var ringBrightCount = 0

    // Distance field approx (0 = mask, 1..ringWidth = ring)
    val nearMask = BooleanArray(roiTotal)
    for (ry in 0 until rh) {
      val roiRow = ry * rw
      for (rx in 0 until rw) {
        if (roiMask[roiRow + rx].toInt() == 1) {
          val y0 = (ry - ringWidth).coerceAtLeast(0)
          val y1 = (ry + ringWidth).coerceAtMost(rh - 1)
          val x0 = (rx - ringWidth).coerceAtLeast(0)
          val x1 = (rx + ringWidth).coerceAtMost(rw - 1)
          for (ny in y0..y1) {
            val nRow = ny * rw
            var nx = x0
            while (nx <= x1) {
              if (roiMask[nRow + nx].toInt() == 0) {
                nearMask[nRow + nx] = true
              }
              nx += 1
            }
          }
        }
      }
    }

    for (i in 0 until roiTotal) {
      if (nearMask[i] && roiMask[i].toInt() == 0) {
        val rr = rBuf[i].roundToInt().coerceIn(0, 255)
        val gg = gBuf[i].roundToInt().coerceIn(0, 255)
        val bb = bBuf[i].roundToInt().coerceIn(0, 255)
        rHistAll[rr]++
        gHistAll[gg]++
        bHistAll[bb]++
        ringAllCount++
        val lum = (rr * 77 + gg * 150 + bb * 29) shr 8
        if (lum >= 120) {
          rHistBright[rr]++
          gHistBright[gg]++
          bHistBright[bb]++
          ringBrightCount++
        }
      }
    }

    val useBright = ringBrightCount >= 24
    val paperR: Float
    val paperG: Float
    val paperB: Float
    if (useBright) {
      paperR = percentile(rHistBright, ringBrightCount, 0.55).toFloat()
      paperG = percentile(gHistBright, ringBrightCount, 0.55).toFloat()
      paperB = percentile(bHistBright, ringBrightCount, 0.55).toFloat()
    } else if (ringAllCount > 0) {
      paperR = percentile(rHistAll, ringAllCount, 0.60).toFloat()
      paperG = percentile(gHistAll, ringAllCount, 0.60).toFloat()
      paperB = percentile(bHistAll, ringAllCount, 0.60).toFloat()
    } else {
      paperR = 245f
      paperG = 245f
      paperB = 245f
    }

    // Seed masked pixels with estimated paper color
    val origR = rBuf.copyOf()
    val origG = gBuf.copyOf()
    val origB = bBuf.copyOf()
    for (i in 0 until roiTotal) {
      if (roiMask[i].toInt() == 1) {
        rBuf[i] = paperR
        gBuf[i] = paperG
        bBuf[i] = paperB
      }
    }

    // Iterative Gauss-Seidel boundary averaging inward so shadows/paper tint blend naturally
    val iterations = 36
    for (iter in 0 until iterations) {
      // Alternate sweep direction each iteration for symmetric diffusion
      val forward = (iter and 1) == 0
      val yStart = if (forward) 1 else rh - 2
      val yEnd = if (forward) rh - 1 else 0
      val yStep = if (forward) 1 else -1
      val xStart = if (forward) 1 else rw - 2
      val xEnd = if (forward) rw - 1 else 0
      val xStep = if (forward) 1 else -1

      var ry = yStart
      while (ry != yEnd) {
        val row = ry * rw
        var rx = xStart
        while (rx != xEnd) {
          val i = row + rx
          if (roiMask[i].toInt() == 1) {
            rBuf[i] = (rBuf[i - 1] + rBuf[i + 1] + rBuf[i - rw] + rBuf[i + rw]) * 0.25f
            gBuf[i] = (gBuf[i - 1] + gBuf[i + 1] + gBuf[i - rw] + gBuf[i + rw]) * 0.25f
            bBuf[i] = (bBuf[i - 1] + bBuf[i + 1] + bBuf[i - rw] + bBuf[i + rw]) * 0.25f
          }
          rx += xStep
        }
        ry += yStep
      }
    }

    // Build feathered alpha mask (2 passes of separable box blur over slightly softened mask)
    val rawAlpha = FloatArray(roiTotal) { i -> if (roiMask[i].toInt() == 1) 1f else 0f }
    val blur1 = separableBoxBlurFloat(rawAlpha, rw, rh, featherRadius)
    val blur2 = separableBoxBlurFloat(blur1, rw, rh, featherRadius)

    var changedCount = 0
    for (ry in 0 until rh) {
      val sy = roiMinY + ry
      val dstRow = sy * w
      val roiRow = ry * rw
      for (rx in 0 until rw) {
        val sx = roiMinX + rx
        val ri = roiRow + rx
        val alpha =
          if (roiMask[ri].toInt() == 1) 1f
          else (blur2[ri] * 1.1f).coerceIn(0f, 1f)
        if (alpha > 0.01f) {
          val nr = (origR[ri] + (rBuf[ri] - origR[ri]) * alpha).roundToInt().coerceIn(0, 255)
          val ng = (origG[ri] + (gBuf[ri] - origG[ri]) * alpha).roundToInt().coerceIn(0, 255)
          val nb = (origB[ri] + (bBuf[ri] - origB[ri]) * alpha).roundToInt().coerceIn(0, 255)
          val prev = pixels[dstRow + sx]
          val a = (prev ushr 24) and 0xFF
          val diff =
            abs(nr - ((prev shr 16) and 0xFF)) +
              abs(ng - ((prev shr 8) and 0xFF)) +
              abs(nb - (prev and 0xFF))
          if (diff >= 3) changedCount++
          pixels[dstRow + sx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
      }
    }

    if (changedCount == 0) {
      return SmartEraseResult(source, changed = false)
    }

    return try {
      val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      out.setPixels(pixels, 0, w, 0, 0, w, h)
      SmartEraseResult(out, changed = true)
    } catch (_: OutOfMemoryError) {
      SmartEraseResult(source, changed = false)
    }
  }

  private fun percentile(hist: IntArray, total: Int, fraction: Double): Int {
    val target = (total * fraction).toInt().coerceAtLeast(1)
    var acc = 0
    for (v in 0..255) {
      acc += hist[v]
      if (acc >= target) return v
    }
    return 255
  }
}
