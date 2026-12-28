package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.example.R
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

/**
 * Optional online OCR engine using Google Gemini REST API.
 * Called ONLY when the user explicitly selects «أونلاين» and has saved their own API key.
 * This is the only network call in the entire app.
 * The API key is sent strictly via the x-goog-api-key header and is never placed in URLs or logged.
 */
object GeminiOcrEngine {
  const val GEMINI_MODEL = "gemini-2.5-flash"

  private const val ENDPOINT_URL =
    "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent"
  private const val TIMEOUT_MS = 60_000
  private const val MAX_ATTEMPTS = 2
  private const val JPEG_QUALITY = 88

  private const val OCR_PROMPT =
    "Extract all visible text from this document page image. " +
      "Output the plain text only, preserving line breaks and natural reading order (Arabic RTL and English LTR as they appear). " +
      "Do not add any commentary, headings, explanations, or markdown code fences. " +
      "If there is no readable text on the page, return an empty response."

  fun extractText(
    context: Context,
    apiKey: String,
    bitmap: Bitmap,
  ): String {
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty()) {
      throw OcrFailureException(context.getString(R.string.ocr_online_key_missing))
    }

    val jpegBytes = compressToJpeg(bitmap)
    val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
    val requestBody = buildRequestJson(base64Image)

    var lastIoError: IOException? = null
    for (attempt in 1..MAX_ATTEMPTS) {
      var conn: HttpURLConnection? = null
      try {
        conn = (URL(ENDPOINT_URL).openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = TIMEOUT_MS
          readTimeout = TIMEOUT_MS
          doOutput = true
          useCaches = false
          setRequestProperty("Content-Type", "application/json; charset=UTF-8")
          setRequestProperty("x-goog-api-key", cleanKey)
        }

        conn.outputStream.use { out ->
          out.write(requestBody.toByteArray(Charsets.UTF_8))
          out.flush()
        }

        val statusCode = conn.responseCode
        if (statusCode in 200..299) {
          val responseText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
          return parseResponseText(responseText)
        }

        // Drain error stream cleanly without logging sensitive details
        try {
          conn.errorStream?.close()
        } catch (_: Throwable) {}

        when (statusCode) {
          400, 401, 403 -> throw OcrFailureException(context.getString(R.string.ocr_error_invalid_key))
          429 -> throw OcrFailureException(context.getString(R.string.ocr_error_quota))
          else -> throw OcrFailureException(context.getString(R.string.ocr_error_server_format, statusCode))
        }
      } catch (e: OcrFailureException) {
        throw e
      } catch (e: SocketTimeoutException) {
        lastIoError = e
        if (attempt == MAX_ATTEMPTS) {
          throw OcrFailureException(context.getString(R.string.ocr_error_no_connection), e)
        }
      } catch (e: IOException) {
        lastIoError = e
        if (attempt == MAX_ATTEMPTS) {
          throw OcrFailureException(context.getString(R.string.ocr_error_no_connection), e)
        }
      } catch (t: Throwable) {
        throw OcrFailureException(context.getString(R.string.ocr_error_generic), t)
      } finally {
        conn?.disconnect()
      }
    }

    throw OcrFailureException(context.getString(R.string.ocr_error_no_connection), lastIoError)
  }

  private fun compressToJpeg(bitmap: Bitmap): ByteArray {
    val buffer = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, buffer)
    return buffer.toByteArray()
  }

  private fun buildRequestJson(base64Image: String): String {
    val textPart = JSONObject().put("text", OCR_PROMPT)
    val imagePart =
      JSONObject().put(
        "inline_data",
        JSONObject()
          .put("mime_type", "image/jpeg")
          .put("data", base64Image),
      )
    val parts = JSONArray().put(textPart).put(imagePart)
    val content = JSONObject().put("parts", parts)
    val root = JSONObject().put("contents", JSONArray().put(content))
    return root.toString()
  }

  private fun parseResponseText(rawJson: String): String {
    val root = JSONObject(rawJson)
    val candidates = root.optJSONArray("candidates") ?: return ""
    if (candidates.length() == 0) return ""
    val first = candidates.optJSONObject(0) ?: return ""
    val content = first.optJSONObject("content") ?: return ""
    val parts = content.optJSONArray("parts") ?: return ""
    val sb = StringBuilder()
    for (i in 0 until parts.length()) {
      val part = parts.optJSONObject(i) ?: continue
      val text = part.optString("text", "")
      if (text.isNotEmpty()) {
        if (sb.isNotEmpty()) sb.append('\n')
        sb.append(text)
      }
    }
    return stripCodeFences(sb.toString()).trim()
  }

  private fun stripCodeFences(input: String): String {
    val trimmed = input.trim()
    if (!trimmed.startsWith("```")) return trimmed
    val firstNewline = trimmed.indexOf('\n')
    if (firstNewline == -1) return trimmed.removeSurrounding("```").trim()
    val body = trimmed.substring(firstNewline + 1)
    return if (body.trimEnd().endsWith("```")) {
      body.trimEnd().removeSuffix("```").trim()
    } else {
      body.trim()
    }
  }
}
