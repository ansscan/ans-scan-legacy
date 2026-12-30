package com.example.data

import android.content.Context
import android.graphics.Bitmap
import com.example.R
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.FileOutputStream

class OcrFailureException(val userMessage: String, cause: Throwable? = null) :
  Exception(userMessage, cause)

/**
 * Offline on-device OCR powered by Tesseract4Android with Arabic + English traineddata
 * bundled inside the APK assets (assets/tessdata/ara.traineddata & eng.traineddata).
 * Never downloads anything at runtime — copies assets once to app-private filesDir.
 */
class TesseractOcrEngine(private val context: Context) {
  companion object {
    private const val TESS_DIR_NAME = "tessdata"
    private const val LANGUAGE_SPEC = "ara+eng"
    private const val MIN_VALID_DATA_BYTES = 100_000L
    private val REQUIRED_FILES = listOf("ara.traineddata", "eng.traineddata")
  }

  private val engineLock = Any()

  @Volatile
  private var tessBaseApi: TessBaseAPI? = null

  @Volatile
  private var cancelled: Boolean = false

  fun isModelDataReady(): Boolean {
    val tessDataDir = File(context.filesDir, TESS_DIR_NAME)
    return REQUIRED_FILES.all { fileName ->
      val f = File(tessDataDir, fileName)
      f.exists() && f.length() >= MIN_VALID_DATA_BYTES
    }
  }

  fun prepare() {
    synchronized(engineLock) {
      cancelled = false
      val tessRoot = context.filesDir
      val tessDataDir = File(tessRoot, TESS_DIR_NAME).apply { mkdirs() }

      for (fileName in REQUIRED_FILES) {
        val destFile = File(tessDataDir, fileName)
        if (!destFile.exists() || destFile.length() < MIN_VALID_DATA_BYTES) {
          copyAssetTrainedData(fileName, destFile)
        }
      }

      if (tessBaseApi == null) {
        val api =
          try {
            TessBaseAPI()
          } catch (t: Throwable) {
            throw OcrFailureException(context.getString(R.string.ocr_error_tesseract_init), t)
          }
        val initialized =
          try {
            api.init(tessRoot.absolutePath, LANGUAGE_SPEC)
          } catch (t: Throwable) {
            try {
              api.recycle()
            } catch (_: Throwable) {}
            throw OcrFailureException(context.getString(R.string.ocr_error_tesseract_init), t)
          }
        if (!initialized) {
          try {
            api.recycle()
          } catch (_: Throwable) {}
          throw OcrFailureException(context.getString(R.string.ocr_error_tessdata_missing))
        }
        tessBaseApi = api
      }
    }
  }

  data class TesseractOcrResult(
    val text: String,
    val meanConfidence: Int,
    val lowConfidenceWords: List<String>,
  )

  data class OcrWordBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val confidence: Float,
  ) {
    val width: Int get() = (right - left).coerceAtLeast(1)
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
  }

  data class TesseractWordBoxResult(
    val imageWidth: Int,
    val imageHeight: Int,
    val words: List<OcrWordBox>,
    val meanConfidence: Int,
  )

  fun extractWordsWithBoxes(bitmap: Bitmap): TesseractWordBoxResult {
    synchronized(engineLock) {
      if (cancelled) return TesseractWordBoxResult(bitmap.width, bitmap.height, emptyList(), 0)
      val api = tessBaseApi ?: run {
        prepare()
        tessBaseApi
      } ?: throw OcrFailureException(context.getString(R.string.ocr_error_tesseract_init))

      return try {
        api.setImage(bitmap)
        // Calling utF8Text triggers layout analysis + recognition cleanly on Tesseract4Android
        val fullText = api.utF8Text.orEmpty()
        val mean =
          try {
            api.meanConfidence()
          } catch (_: Throwable) {
            0
          }
        val words = ArrayList<OcrWordBox>(128)
        if (!cancelled && fullText.isNotBlank()) {
          val iterator =
            try {
              api.resultIterator
            } catch (_: Throwable) {
              null
            }
          if (iterator != null) {
            try {
              iterator.begin()
              val level = TessBaseAPI.PageIteratorLevel.RIL_WORD
              do {
                if (cancelled) break
                val word = iterator.getUTF8Text(level)?.trim().orEmpty()
                val rect =
                  try {
                    iterator.getBoundingRect(level)
                  } catch (_: Throwable) {
                    null
                  }
                val conf = iterator.confidence(level)
                if (word.isNotEmpty() && rect != null && rect.right > rect.left && rect.bottom > rect.top) {
                  words.add(
                    OcrWordBox(
                      text = word,
                      left = rect.left.coerceAtLeast(0),
                      top = rect.top.coerceAtLeast(0),
                      right = rect.right.coerceAtMost(bitmap.width),
                      bottom = rect.bottom.coerceAtMost(bitmap.height),
                      confidence = conf,
                    )
                  )
                }
              } while (iterator.next(level))
            } finally {
              try {
                iterator.delete()
              } catch (_: Throwable) {}
            }
          }
        }
        api.clear()
        TesseractWordBoxResult(
          imageWidth = bitmap.width,
          imageHeight = bitmap.height,
          words = words,
          meanConfidence = mean,
        )
      } catch (t: Throwable) {
        try {
          api.clear()
        } catch (_: Throwable) {}
        if (cancelled) TesseractWordBoxResult(bitmap.width, bitmap.height, emptyList(), 0)
        else throw OcrFailureException(context.getString(R.string.ocr_error_generic), t)
      }
    }
  }

  fun extractTextWithConfidence(
    bitmap: Bitmap,
    lowConfidenceThreshold: Float = 60f,
  ): TesseractOcrResult {
    synchronized(engineLock) {
      if (cancelled) return TesseractOcrResult("", 0, emptyList())
      val api = tessBaseApi ?: run {
        prepare()
        tessBaseApi
      } ?: throw OcrFailureException(context.getString(R.string.ocr_error_tesseract_init))

      return try {
        api.setImage(bitmap)
        val text = api.utF8Text.orEmpty().trim()
        val mean =
          try {
            api.meanConfidence()
          } catch (_: Throwable) {
            0
          }
        val lowWords = LinkedHashSet<String>()
        if (!cancelled && text.isNotEmpty()) {
          val iterator =
            try {
              api.resultIterator
            } catch (_: Throwable) {
              null
            }
          if (iterator != null) {
            try {
              iterator.begin()
              val level = TessBaseAPI.PageIteratorLevel.RIL_WORD
              do {
                if (cancelled) break
                val word = iterator.getUTF8Text(level)?.trim().orEmpty()
                val conf = iterator.confidence(level)
                if (word.isNotEmpty() && conf < lowConfidenceThreshold) {
                  lowWords.add(word)
                }
              } while (iterator.next(level))
            } catch (_: Throwable) {
              // Keep recognized text even if iterator fails on an edge-case image.
            } finally {
              try {
                iterator.delete()
              } catch (_: Throwable) {}
            }
          }
        }
        api.clear()
        TesseractOcrResult(
          text = text,
          meanConfidence = mean,
          lowConfidenceWords = lowWords.toList(),
        )
      } catch (t: Throwable) {
        try {
          api.clear()
        } catch (_: Throwable) {}
        if (cancelled) TesseractOcrResult("", 0, emptyList())
        else throw OcrFailureException(context.getString(R.string.ocr_error_generic), t)
      }
    }
  }

  fun extractText(bitmap: Bitmap): String = extractTextWithConfidence(bitmap).text

  fun cancel() {
    cancelled = true
    try {
      tessBaseApi?.stop()
    } catch (_: Throwable) {}
  }

  fun release() {
    synchronized(engineLock) {
      val api = tessBaseApi
      tessBaseApi = null
      if (api != null) {
        try {
          api.stop()
        } catch (_: Throwable) {}
        try {
          api.recycle()
        } catch (_: Throwable) {}
      }
    }
  }

  private fun copyAssetTrainedData(fileName: String, destFile: File) {
    val tmpFile = File(destFile.parentFile, "$fileName.tmp")
    try {
      context.assets.open("$TESS_DIR_NAME/$fileName").use { input ->
        FileOutputStream(tmpFile).use { output ->
          input.copyTo(output)
          output.flush()
        }
      }
      if (!tmpFile.exists() || tmpFile.length() < MIN_VALID_DATA_BYTES) {
        tmpFile.delete()
        throw OcrFailureException(context.getString(R.string.ocr_error_tessdata_missing))
      }
      if (destFile.exists()) destFile.delete()
      if (!tmpFile.renameTo(destFile)) {
        tmpFile.copyTo(destFile, overwrite = true)
        tmpFile.delete()
      }
    } catch (e: OcrFailureException) {
      throw e
    } catch (t: Throwable) {
      tmpFile.delete()
      throw OcrFailureException(context.getString(R.string.ocr_error_tessdata_missing), t)
    }
  }
}
