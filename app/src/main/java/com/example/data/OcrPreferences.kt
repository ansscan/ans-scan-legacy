package com.example.data

import android.content.Context

/**
 * Private SharedPreferences store for the user's optional Gemini API key.
 * Never logs, prints, or transmits the key anywhere except the x-goog-api-key
 * header when the user explicitly starts online OCR.
 */
class OcrPreferences(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getApiKey(): String? = prefs.getString(KEY_GEMINI_API_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

  fun hasApiKey(): Boolean = getApiKey() != null

  fun saveApiKey(rawKey: String) {
    val cleaned = rawKey.trim()
    if (cleaned.isEmpty()) {
      clearApiKey()
    } else {
      prefs.edit().putString(KEY_GEMINI_API_KEY, cleaned).apply()
    }
  }

  fun clearApiKey() {
    prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
  }

  companion object {
    private const val PREFS_NAME = "ans_scan_ocr_prefs"
    private const val KEY_GEMINI_API_KEY = "gemini_api_key"
  }
}
