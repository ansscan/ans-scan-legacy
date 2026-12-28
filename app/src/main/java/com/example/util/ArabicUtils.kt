package com.example.util

import android.content.Context
import com.example.R
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ArabicUtils {
  private val ARABIC_LOCALE = Locale.forLanguageTag("ar")
  private val DIACRITICS_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
  private val TATWEEL_REGEX = Regex("\\u0640")
  private val WHITESPACE_REGEX = Regex("\\s+")
  private val INVALID_FILE_CHARS_REGEX = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]")

  /**
   * Normalizes Arabic text for forgiving search matching:
   * - Alef variants (أ، إ، آ، ٱ) -> ا
   * - Taa marbuta (ة) -> ه
   * - Alef maqsura (ى) -> ي
   * - Removes tashkeel/diacritics and tatweel (ـ)
   * - Trims, collapses whitespace, and lowercases any Latin letters
   */
  fun normalizeArabic(input: String): String {
    if (input.isEmpty()) return ""
    var text = input
    text = DIACRITICS_REGEX.replace(text, "")
    text = TATWEEL_REGEX.replace(text, "")
    val sb = StringBuilder(text.length)
    for (ch in text) {
      val mapped =
        when (ch) {
          'أ', 'إ', 'آ', 'ٱ' -> 'ا'
          'ة' -> 'ه'
          'ى' -> 'ي'
          'ؤ' -> 'و'
          'ئ' -> 'ي'
          else -> ch.lowercaseChar()
        }
      sb.append(mapped)
    }
    return WHITESPACE_REGEX.replace(sb.toString().trim(), " ")
  }

  fun formatArabicDate(epochMillis: Long): String {
    val formatter = SimpleDateFormat("d MMMM yyyy", ARABIC_LOCALE)
    return formatter.format(Date(epochMillis))
  }

  fun formatArabicDateTime(epochMillis: Long): String {
    val symbols = DateFormatSymbols.getInstance(ARABIC_LOCALE).apply {
      amPmStrings = arrayOf("ص", "م")
    }
    val formatter = SimpleDateFormat("d MMMM yyyy • h:mm a", ARABIC_LOCALE).apply {
      dateFormatSymbols = symbols
    }
    return formatter.format(Date(epochMillis))
  }

  fun defaultDocumentName(context: Context, epochMillis: Long = System.currentTimeMillis()): String {
    val prefix = context.getString(R.string.default_document_prefix)
    val datePart = SimpleDateFormat("d MMMM yyyy - HH:mm", ARABIC_LOCALE).format(Date(epochMillis))
    return "$prefix $datePart"
  }

  fun sanitizeFileName(raw: String, fallback: String = "document"): String {
    val cleaned = INVALID_FILE_CHARS_REGEX.replace(raw.trim(), "_").trim('.', ' ', '_')
    return if (cleaned.isNotEmpty()) cleaned.take(80) else fallback
  }

  fun formatFileSize(context: Context, bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
      safe < 1024L -> context.getString(R.string.bytes_unit, safe.toString())
      safe < 1024L * 1024L -> {
        val kb = String.format(ARABIC_LOCALE, "%.1f", safe / 1024.0)
        context.getString(R.string.kb_unit, kb)
      }
      safe < 1024L * 1024L * 1024L -> {
        val mb = String.format(ARABIC_LOCALE, "%.1f", safe / (1024.0 * 1024.0))
        context.getString(R.string.mb_unit, mb)
      }
      else -> {
        val gb = String.format(ARABIC_LOCALE, "%.2f", safe / (1024.0 * 1024.0 * 1024.0))
        context.getString(R.string.gb_unit, gb)
      }
    }
  }
}
