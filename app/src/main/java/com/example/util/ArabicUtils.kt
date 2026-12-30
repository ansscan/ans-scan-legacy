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
   * Converts Arabic-Indic (٠-٩) and Extended Arabic-Indic / Persian (۰-۹) digits to Latin (0-9).
   */
  fun normalizeDigits(input: String): String {
    if (input.isEmpty()) return ""
    val sb = StringBuilder(input.length)
    for (ch in input) {
      val mapped =
        when (ch) {
          in '\u0660'..'\u0669' -> ('0'.code + (ch.code - '\u0660'.code)).toChar()
          in '\u06F0'..'\u06F9' -> ('0'.code + (ch.code - '\u06F0'.code)).toChar()
          else -> ch
        }
      sb.append(mapped)
    }
    return sb.toString()
  }

  /**
   * Converts Latin ASCII digits (0-9) to Arabic-Indic digits (٠-٩).
   */
  fun toArabicIndicDigits(input: String): String {
    if (input.isEmpty()) return ""
    val sb = StringBuilder(input.length)
    for (ch in input) {
      val mapped =
        if (ch in '0'..'9') ('\u0660'.code + (ch.code - '0'.code)).toChar()
        else ch
      sb.append(mapped)
    }
    return sb.toString()
  }

  fun toArabicIndicDigits(value: Int): String = toArabicIndicDigits(value.toString())

  /**
   * Normalizes Arabic text for forgiving search matching:
   * - Alef variants (أ، إ، آ، ٱ) -> ا
   * - Taa marbuta (ة) -> ه
   * - Alef maqsura (ى) -> ي
   * - Removes tashkeel/diacritics and tatweel (ـ)
   * - Converts Arabic-Indic digits to Latin digits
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
          in '\u0660'..'\u0669' -> ('0'.code + (ch.code - '\u0660'.code)).toChar()
          in '\u06F0'..'\u06F9' -> ('0'.code + (ch.code - '\u06F0'.code)).toChar()
          else -> ch.lowercaseChar()
        }
      sb.append(mapped)
    }
    return WHITESPACE_REGEX.replace(sb.toString().trim(), " ")
  }

  /**
   * Dedicated normalization for full-text search inside OCR output («دوّر جوه الورق»):
   * - Strips tashkeel/diacritics and tatweel (ـ)
   * - Unifies أ إ آ ٱ -> ا
   * - Unifies ى -> ي
   * - Unifies ة -> ه
   * - Unifies ؤ ئ -> ء
   * - Unifies Arabic-Indic & Persian digits -> Latin 0-9
   * - Lowercases Latin characters and collapses whitespace
   */
  fun normalizeForFullTextSearch(input: String): String {
    if (input.isEmpty()) return ""
    var text = DIACRITICS_REGEX.replace(input, "")
    text = TATWEEL_REGEX.replace(text, "")
    val sb = StringBuilder(text.length)
    for (ch in text) {
      val mapped = mapFullTextChar(ch)
      if (mapped != null) sb.append(mapped)
    }
    return WHITESPACE_REGEX.replace(sb.toString().trim(), " ")
  }

  /**
   * Maps a single character for full-text search comparison.
   * Returns null if the character is a diacritic or tatweel that should be stripped.
   */
  internal fun mapFullTextChar(ch: Char): Char? {
    if (ch in '\u0610'..'\u061A' || ch in '\u064B'..'\u065F' || ch == '\u0670' || ch in '\u06D6'..'\u06ED') {
      return null
    }
    if (ch == '\u0640') return null
    return when (ch) {
      'أ', 'إ', 'آ', 'ٱ' -> 'ا'
      'ة' -> 'ه'
      'ى' -> 'ي'
      'ؤ', 'ئ' -> 'ء'
      in '\u0660'..'\u0669' -> ('0'.code + (ch.code - '\u0660'.code)).toChar()
      in '\u06F0'..'\u06F9' -> ('0'.code + (ch.code - '\u06F0'.code)).toChar()
      else -> ch.lowercaseChar()
    }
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

  fun formatRelativeTime(epochMillis: Long): String {
    val diffMs = (System.currentTimeMillis() - epochMillis).coerceAtLeast(0)
    val diffSec = diffMs / 1000
    val diffMin = diffSec / 60
    val diffHours = diffMin / 60
    val diffDays = diffHours / 24

    return when {
      diffMin < 1 -> "منذ لحظات"
      diffMin < 60 -> "منذ $diffMin دقيقة"
      diffHours < 24 -> "منذ $diffHours ساعة"
      diffDays == 1L -> "أمس"
      diffDays < 7 -> "منذ $diffDays أيام"
      else -> formatArabicDate(epochMillis)
    }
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
