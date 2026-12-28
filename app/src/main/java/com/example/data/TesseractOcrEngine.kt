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

  @Volatile
  private var tessBaseApi: TessBaseAPI? = null

  @Volatile
  private var cancelled: Boolean = false

  fun prepare() {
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

  fun extractText(bitmap: Bitmap): String {
    if (cancelled) return ""
    val api = tessBaseApi ?: run {
      prepare()
      tessBaseApi
    } ?: throw OcrFailureException(context.getString(R.string.ocr_error_tesseract_init))

    return try {
      api.setImage(bitmap)
      val text = api.utF8Text.orEmpty()
      api.clear()
      text.trim()
    } catch (t: Throwable) {
      if (cancelled) "" else throw OcrFailureException(context.getString(R.string.ocr_error_generic), t)
    }
  }

  fun cancel() {
    cancelled = true
    try {
      tessBaseApi?.stop()
    } catch (_: Throwable) {}
  }

  fun release() {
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
