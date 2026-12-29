package com.example.data

import android.content.Context
import com.example.util.ArabicUtils
import org.json.JSONArray

data class DictionaryCorrectionResult(
  val text: String,
  val correctedCount: Int,
)

/**
 * Local SharedPreferences store for «قاموس التفتيش»:
 * custom terms (drug names, hospital names, ticket numbers, committee names)
 * that correct fresh on-device Tesseract OCR output within edit distance 1.
 */
class InspectionDictionaryPreferences(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

  fun setEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
  }

  fun getTerms(): List<String> {
    val raw = prefs.getString(KEY_TERMS, null) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val term = arr.optString(i).trim()
          if (term.isNotEmpty()) add(term)
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  /**
   * Adds a term if not blank and not already present (case/Arabic-variant insensitive).
   * Returns true if added, false if blank or duplicate.
   */
  fun addTerm(rawTerm: String): Boolean {
    val clean = rawTerm.trim()
    if (clean.isEmpty()) return false
    val normalizedNew = ArabicUtils.normalizeForFullTextSearch(clean)
    if (normalizedNew.isEmpty()) return false
    val current = getTerms()
    if (current.any { ArabicUtils.normalizeForFullTextSearch(it) == normalizedNew }) {
      return false
    }
    saveTerms(listOf(clean) + current)
    return true
  }

  fun removeTerm(term: String) {
    val updated = getTerms().filterNot { it == term }
    saveTerms(updated)
  }

  private fun saveTerms(terms: List<String>) {
    val arr = JSONArray()
    terms.forEach { arr.put(it) }
    prefs.edit().putString(KEY_TERMS, arr.toString()).apply()
  }

  companion object {
    private const val PREFS_NAME = "ans_scan_inspection_dict_prefs"
    private const val KEY_ENABLED = "dict_enabled"
    private const val KEY_TERMS = "dict_terms"
  }
}

/**
 * Pure post-processor that corrects tokens in freshly recognized on-device OCR text
 * against user-defined dictionary terms using Levenshtein edit distance == 1.
 *
 * Rules:
 * - Only runs when both the OCR token and the dictionary term have length >= 4.
 * - Never alters exact normalized matches or counts them as corrections.
 * - Preserves all surrounding whitespace, newlines, and punctuation verbatim.
 */
object InspectionDictionaryProcessor {
  private val WORD_TOKEN_REGEX = Regex("[\\p{L}\\p{N}]+")
  const val MIN_LENGTH_FOR_CORRECTION = 4

  fun applyCorrections(text: String, terms: List<String>): DictionaryCorrectionResult {
    if (text.isBlank() || terms.isEmpty()) {
      return DictionaryCorrectionResult(text = text, correctedCount = 0)
    }

    val eligibleTerms =
      terms
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.contains(' ') }
        .map { original ->
          original to ArabicUtils.normalizeForFullTextSearch(original)
        }
        .filter { (_, norm) -> norm.length >= MIN_LENGTH_FOR_CORRECTION }

    if (eligibleTerms.isEmpty()) {
      return DictionaryCorrectionResult(text = text, correctedCount = 0)
    }

    val sb = StringBuilder(text.length + 16)
    var lastEnd = 0
    var correctedCount = 0

    for (match in WORD_TOKEN_REGEX.findAll(text)) {
      val range = match.range
      if (range.first > lastEnd) {
        sb.append(text, lastEnd, range.first)
      }
      val token = match.value
      val normToken = ArabicUtils.normalizeForFullTextSearch(token)

      val replacement = findDistanceOneReplacement(token, normToken, eligibleTerms)
      if (replacement != null) {
        sb.append(replacement)
        correctedCount++
      } else {
        sb.append(token)
      }
      lastEnd = range.last + 1
    }

    if (lastEnd < text.length) {
      sb.append(text, lastEnd, text.length)
    }

    return DictionaryCorrectionResult(
      text = sb.toString(),
      correctedCount = correctedCount,
    )
  }

  private fun findDistanceOneReplacement(
    rawToken: String,
    normToken: String,
    eligibleTerms: List<Pair<String, String>>,
  ): String? {
    if (rawToken.length < MIN_LENGTH_FOR_CORRECTION || normToken.length < MIN_LENGTH_FOR_CORRECTION) {
      return null
    }
    // If token already matches a dictionary term after normalization, do not alter it.
    if (eligibleTerms.any { (_, normTerm) -> normTerm == normToken }) {
      return null
    }
    var bestOriginal: String? = null
    for ((originalTerm, normTerm) in eligibleTerms) {
      if (kotlin.math.abs(normToken.length - normTerm.length) > 1) continue
      if (levenshteinDistance(normToken, normTerm) == 1) {
        bestOriginal = originalTerm
        break
      }
    }
    return bestOriginal
  }

  /**
   * Standard bounded Levenshtein edit distance (optimized to short-circuit when > 1).
   */
  internal fun levenshteinDistance(a: String, b: String): Int {
    if (a == b) return 0
    val lenA = a.length
    val lenB = b.length
    if (kotlin.math.abs(lenA - lenB) > 1) return 2
    if (lenA == 0) return lenB
    if (lenB == 0) return lenA

    val prev = IntArray(lenB + 1) { it }
    val curr = IntArray(lenB + 1)

    for (i in 1..lenA) {
      curr[0] = i
      var rowMin = curr[0]
      val chA = a[i - 1]
      for (j in 1..lenB) {
        val cost = if (chA == b[j - 1]) 0 else 1
        val insert = curr[j - 1] + 1
        val delete = prev[j] + 1
        val substitute = prev[j - 1] + cost
        val best = minOf(insert, delete, substitute)
        curr[j] = best
        if (best < rowMin) rowMin = best
      }
      if (rowMin > 1) return 2
      System.arraycopy(curr, 0, prev, 0, lenB + 1)
    }
    return prev[lenB]
  }
}
