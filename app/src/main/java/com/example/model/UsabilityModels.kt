package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class UndoActionKind(@param:StringRes val labelRes: Int) {
  DELETE_PAGE(R.string.undo_kind_delete_page),
  FILTER_DOCUMENT(R.string.undo_kind_filter_doc),
  FILTER_PAGE(R.string.undo_kind_filter_page),
  ROTATE_PAGE(R.string.undo_kind_rotate_page),
  SMART_ERASE(R.string.undo_kind_smart_erase),
  PAGE_NOTE(R.string.undo_kind_page_note),
  DEWARP(R.string.undo_kind_dewarp),
}

data class UndoActionEntry(
  val id: String,
  val docId: String,
  val kind: UndoActionKind,
  val labelText: String,
  val previousDocument: ScannedDocument,
  val restorePageIndex: Int,
  val isReversible: Boolean = true,
  val createdAtMs: Long = System.currentTimeMillis(),
)

enum class HelpTopicId(
  @param:StringRes val titleRes: Int,
  @param:StringRes val descRes: Int,
  @param:StringRes val keywordsRes: Int,
) {
  SCAN(
    titleRes = R.string.help_topic_scan_title,
    descRes = R.string.help_topic_scan_desc,
    keywordsRes = R.string.help_topic_scan_keywords,
  ),
  FILTERS(
    titleRes = R.string.help_topic_filters_title,
    descRes = R.string.help_topic_filters_desc,
    keywordsRes = R.string.help_topic_filters_keywords,
  ),
  OCR(
    titleRes = R.string.help_topic_ocr_title,
    descRes = R.string.help_topic_ocr_desc,
    keywordsRes = R.string.help_topic_ocr_keywords,
  ),
  EXPORT(
    titleRes = R.string.help_topic_export_title,
    descRes = R.string.help_topic_export_desc,
    keywordsRes = R.string.help_topic_export_keywords,
  ),
  CASE_BUNDLE(
    titleRes = R.string.help_topic_case_title,
    descRes = R.string.help_topic_case_desc,
    keywordsRes = R.string.help_topic_case_keywords,
  ),
  CORRESPONDENCE(
    titleRes = R.string.help_topic_correspondence_title,
    descRes = R.string.help_topic_correspondence_desc,
    keywordsRes = R.string.help_topic_correspondence_keywords,
  ),
  INSPECTION_TEMPLATES(
    titleRes = R.string.help_topic_templates_title,
    descRes = R.string.help_topic_templates_desc,
    keywordsRes = R.string.help_topic_templates_keywords,
  ),
  STAMPS(
    titleRes = R.string.help_topic_stamps_title,
    descRes = R.string.help_topic_stamps_desc,
    keywordsRes = R.string.help_topic_stamps_keywords,
  ),
  DUPLICATES(
    titleRes = R.string.help_topic_duplicates_title,
    descRes = R.string.help_topic_duplicates_desc,
    keywordsRes = R.string.help_topic_duplicates_keywords,
  ),
  ZIP(
    titleRes = R.string.help_topic_zip_title,
    descRes = R.string.help_topic_zip_desc,
    keywordsRes = R.string.help_topic_zip_keywords,
  ),
  COMPRESS(
    titleRes = R.string.help_topic_compress_title,
    descRes = R.string.help_topic_compress_desc,
    keywordsRes = R.string.help_topic_compress_keywords,
  ),
}
