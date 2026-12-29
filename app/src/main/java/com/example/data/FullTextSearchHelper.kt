package com.example.data

import com.example.model.ScannedDocument
import com.example.util.ArabicUtils

data class PageTextHit(
  val pageIndex: Int,
  val pageNumber: Int,
  val snippet: String,
  val matchedRanges: List<IntRange>,
)

data class DocumentTextSearchResult(
  val document: ScannedDocument,
  val hits: List<PageTextHit>,
)

data class FullTextSearchSummary(
  val groups: List<DocumentTextSearchResult> = emptyList(),
  val skippedLockedCount: Int = 0,
  val unreadPagesCount: Int = 0,
  val unreadPageRefs: List<Pair<String, Int>> = emptyList(),
)

/**
 * Pure on-device full-text search across ScannedPage.extractedText («دوّر جوه الورق»).
 * Uses ArabicUtils.mapFullTextChar with index mapping so matched words inside snippets
 * highlight accurately even when tashkeel, tatweel, hamza, or digit variants differ.
 */
object FullTextSearchHelper {
  private const val MAX_SNIPPET_CHARS = 130
  private const val CONTEXT_BEFORE_MATCH = 42

  fun computeLibraryTextStats(
    documents: List<ScannedDocument>,
    sessionUnlockedDocIds: Set<String>,
  ): Triple<Int, Int, List<Pair<String, Int>>> {
    var skippedLocked = 0
    val unreadRefs = mutableListOf<Pair<String, Int>>()
    for (doc in documents) {
      val locked = doc.isLocked && !sessionUnlockedDocIds.contains(doc.id)
      if (locked) {
        skippedLocked++
        continue
      }
      doc.pages.forEachIndexed { pageIndex, page ->
        if (page.extractedText.isNullOrBlank()) {
          unreadRefs.add(doc.id to pageIndex)
        }
      }
    }
    return Triple(skippedLocked, unreadRefs.size, unreadRefs)
  }

  fun searchLibrary(
    documents: List<ScannedDocument>,
    sessionUnlockedDocIds: Set<String>,
    rawQuery: String,
  ): FullTextSearchSummary {
    val (skippedLocked, unreadCount, unreadRefs) =
      computeLibraryTextStats(documents, sessionUnlockedDocIds)

    val normQuery = ArabicUtils.normalizeForFullTextSearch(rawQuery)
    if (normQuery.isEmpty()) {
      return FullTextSearchSummary(
        groups = emptyList(),
        skippedLockedCount = skippedLocked,
        unreadPagesCount = unreadCount,
        unreadPageRefs = unreadRefs,
      )
    }

    val queryTokens = normQuery.split(' ').filter { it.isNotEmpty() }.distinct()
    val groups = mutableListOf<DocumentTextSearchResult>()

    for (doc in documents) {
      val locked = doc.isLocked && !sessionUnlockedDocIds.contains(doc.id)
      if (locked) continue

      val hits = mutableListOf<PageTextHit>()
      doc.pages.forEachIndexed { pageIndex, page ->
        val rawText = page.extractedText ?: return@forEachIndexed
        if (rawText.isBlank()) return@forEachIndexed
        val hit = matchPage(rawText, pageIndex, normQuery, queryTokens)
        if (hit != null) {
          hits.add(hit)
        }
      }

      if (hits.isNotEmpty()) {
        groups.add(DocumentTextSearchResult(document = doc, hits = hits))
      }
    }

    return FullTextSearchSummary(
      groups = groups,
      skippedLockedCount = skippedLocked,
      unreadPagesCount = unreadCount,
      unreadPageRefs = unreadRefs,
    )
  }

  private fun matchPage(
    rawText: String,
    pageIndex: Int,
    normQuery: String,
    queryTokens: List<String>,
  ): PageTextHit? {
    val indexed = buildNormalizedWithMap(rawText)
    if (indexed.norm.isEmpty()) return null

    // Require every query token to appear somewhere in the normalized page text.
    val allTokensPresent = queryTokens.all { token -> indexed.norm.contains(token) }
    if (!allTokensPresent) return null

    // Prefer exact phrase position for snippet anchor; fall back to first token match.
    val phraseIdx = indexed.norm.indexOf(normQuery)
    val anchorNormIdx =
      if (phraseIdx >= 0) phraseIdx
      else queryTokens.mapNotNull { token -> indexed.norm.indexOf(token).takeIf { it >= 0 } }.minOrNull() ?: 0

    val anchorRawIdx = indexed.origIndices.getOrElse(anchorNormIdx) { 0 }

    // Find the line containing the anchor match so snippet feels natural.
    val lineStart = rawText.lastIndexOf('\n', startIndex = anchorRawIdx).let { if (it < 0) 0 else it + 1 }
    val lineEnd = rawText.indexOf('\n', startIndex = anchorRawIdx).let { if (it < 0) rawText.length else it }

    var snippetStart = lineStart
    var snippetEnd = lineEnd
    if (snippetEnd - snippetStart > MAX_SNIPPET_CHARS) {
      snippetStart = maxOf(lineStart, anchorRawIdx - CONTEXT_BEFORE_MATCH)
      snippetEnd = minOf(lineEnd, snippetStart + MAX_SNIPPET_CHARS)
      // Snap start forward to word boundary when trimmed from middle of a word
      if (snippetStart > lineStart) {
        val nextSpace = rawText.indexOf(' ', startIndex = snippetStart)
        if (nextSpace in snippetStart until anchorRawIdx) {
          snippetStart = nextSpace + 1
        }
      }
      if (snippetEnd < lineEnd) {
        val prevSpace = rawText.lastIndexOf(' ', startIndex = snippetEnd)
        if (prevSpace > anchorRawIdx) {
          snippetEnd = prevSpace
        }
      }
    }

    val prefix = if (snippetStart > lineStart) "…" else ""
    val suffix = if (snippetEnd < lineEnd) "…" else ""
    val coreSnippet = rawText.substring(snippetStart, snippetEnd).trim()
    val fullSnippet = "$prefix$coreSnippet$suffix"

    val ranges = findHighlightRanges(fullSnippet, normQuery, queryTokens)
    return PageTextHit(
      pageIndex = pageIndex,
      pageNumber = pageIndex + 1,
      snippet = fullSnippet,
      matchedRanges = ranges,
    )
  }

  private fun findHighlightRanges(
    snippet: String,
    normQuery: String,
    queryTokens: List<String>,
  ): List<IntRange> {
    val indexed = buildNormalizedWithMap(snippet)
    if (indexed.norm.isEmpty()) return emptyList()

    val rawRanges = mutableListOf<IntRange>()
    val targets = (listOf(normQuery) + queryTokens).distinct().sortedByDescending { it.length }

    for (target in targets) {
      if (target.isEmpty()) continue
      var startSearch = 0
      while (startSearch < indexed.norm.length) {
        val matchPos = indexed.norm.indexOf(target, startIndex = startSearch)
        if (matchPos < 0) break
        val matchEndNorm = matchPos + target.length - 1
        val origStart = indexed.origIndices[matchPos]
        val origEnd = indexed.origIndices[matchEndNorm]
        rawRanges.add(origStart..origEnd)
        startSearch = matchPos + target.length
      }
    }

    return mergeRanges(rawRanges)
  }

  private fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
    if (ranges.isEmpty()) return emptyList()
    val sorted = ranges.sortedBy { it.first }
    val merged = mutableListOf<IntRange>()
    var current = sorted.first()
    for (i in 1 until sorted.size) {
      val next = sorted[i]
      if (next.first <= current.last + 1) {
        current = current.first..maxOf(current.last, next.last)
      } else {
        merged.add(current)
        current = next
      }
    }
    merged.add(current)
    return merged
  }

  private data class IndexedNormalized(
    val norm: String,
    val origIndices: IntArray,
  )

  private fun buildNormalizedWithMap(input: String): IndexedNormalized {
    val sb = StringBuilder(input.length)
    val indices = ArrayList<Int>(input.length)
    var lastWasSpace = true

    for (i in input.indices) {
      val mapped = ArabicUtils.mapFullTextChar(input[i]) ?: continue
      if (mapped.isWhitespace()) {
        if (!lastWasSpace) {
          sb.append(' ')
          indices.add(i)
          lastWasSpace = true
        }
      } else {
        sb.append(mapped)
        indices.add(i)
        lastWasSpace = false
      }
    }

    // Trim trailing space if any
    if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
      sb.deleteCharAt(sb.length - 1)
      indices.removeAt(indices.lastIndex)
    }

    return IndexedNormalized(
      norm = sb.toString(),
      origIndices = indices.toIntArray(),
    )
  }
}
