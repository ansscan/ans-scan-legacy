package com.example.data

import android.content.Context
import com.example.R
import com.example.model.TranslateTargetLanguage
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

class TranslateFailureException(
  val userMessage: String,
  cause: Throwable? = null,
) : Exception(userMessage, cause)

/**
 * Optional online translation helper reusing the exact Gemini API key stored in OcrPreferences.
 * Called ONLY when the user has entered a key and explicitly triggers «ترجمة».
 * Sends the key strictly in the x-goog-api-key header and never logs or persists it in URLs.
 */
object GeminiTranslateEngine {
  private const val ENDPOINT_URL =
    "https://generativelanguage.googleapis.com/v1beta/models/${GeminiOcrEngine.GEMINI_MODEL}:generateContent"
  private const val TIMEOUT_MS = 60_000
  private const val MAX_ATTEMPTS = 2

  fun translateText(
    context: Context,
    apiKey: String,
    sourceText: String,
    targetLanguage: TranslateTargetLanguage,
  ): String {
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty()) {
      throw TranslateFailureException(context.getString(R.string.translate_needs_key_dialog_message))
    }
    val cleanText = sourceText.trim()
    if (cleanText.isEmpty()) return ""

    val prompt =
      "Translate the following document text into ${targetLanguage.apiLanguageName}. " +
        "Preserve paragraph breaks, line order, numbers, and names accurately. " +
        "Output ONLY the translated text without commentary, notes, headings, or markdown fences.\n\n" +
        cleanText

    val requestBody = buildRequestJson(prompt)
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
          val parsed = parseResponseText(responseText)
          if (parsed.isBlank()) {
            throw TranslateFailureException(context.getString(R.string.translate_error_generic))
          }
          return parsed
        }

        try {
          conn.errorStream?.close()
        } catch (_: Throwable) {}

        when (statusCode) {
          400, 401, 403 ->
            throw TranslateFailureException(context.getString(R.string.translate_error_invalid_key))
          429 ->
            throw TranslateFailureException(context.getString(R.string.translate_error_quota))
          else ->
            throw TranslateFailureException(
              context.getString(R.string.translate_error_server_format, statusCode)
            )
        }
      } catch (e: TranslateFailureException) {
        throw e
      } catch (e: SocketTimeoutException) {
        lastIoError = e
        if (attempt == MAX_ATTEMPTS) {
          throw TranslateFailureException(context.getString(R.string.translate_error_no_connection), e)
        }
      } catch (e: IOException) {
        lastIoError = e
        if (attempt == MAX_ATTEMPTS) {
          throw TranslateFailureException(context.getString(R.string.translate_error_no_connection), e)
        }
      } catch (t: Throwable) {
        throw TranslateFailureException(context.getString(R.string.translate_error_generic), t)
      } finally {
        conn?.disconnect()
      }
    }

    throw TranslateFailureException(context.getString(R.string.translate_error_no_connection), lastIoError)
  }

  private fun buildRequestJson(prompt: String): String {
    val textPart = JSONObject().put("text", prompt)
    val content = JSONObject().put("parts", JSONArray().put(textPart))
    return JSONObject().put("contents", JSONArray().put(content)).toString()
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
