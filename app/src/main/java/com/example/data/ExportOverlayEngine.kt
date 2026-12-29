package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.ScanFilter
import com.example.util.ArabicUtils
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

enum class OverlayFooterPosition(@param:StringRes val labelRes: Int) {
  BOTTOM_RIGHT(R.string.overlay_pos_bottom_right),
  BOTTOM_CENTER(R.string.overlay_pos_bottom_center),
  BOTTOM_LEFT(R.string.overlay_pos_bottom_left);

  companion object {
    fun fromKey(key: String?): OverlayFooterPosition =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: BOTTOM_CENTER
  }
}

enum class OverlayTextSize(
  @param:StringRes val labelRes: Int,
  val footerFractionOfWidth: Float,
) {
  SMALL(R.string.overlay_size_small, 0.017f),
  MEDIUM(R.string.overlay_size_medium, 0.021f),
  LARGE(R.string.overlay_size_large, 0.026f);

  companion object {
    fun fromKey(key: String?): OverlayTextSize =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: MEDIUM
  }
}

enum class OverlayApplyTarget(@param:StringRes val labelRes: Int) {
  PDF_ONLY(R.string.overlay_target_pdf_only),
  IMAGES_TOO(R.string.overlay_target_images_too);

  companion object {
    fun fromKey(key: String?): OverlayApplyTarget =
      entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: PDF_ONLY
  }
}

data class ExportOverlaySettings(
  val pageNumberEnabled: Boolean = false,
  val footerPosition: OverlayFooterPosition = OverlayFooterPosition.BOTTOM_CENTER,
  val textSize: OverlayTextSize = OverlayTextSize.MEDIUM,
  val extraFooterText: String = "",
  val letterheadLine1: String = "",
  val letterheadLine2: String = "",
  val letterheadFirstPageOnly: Boolean = false,
  val watermarkText: String = "",
  val applyTarget: OverlayApplyTarget = OverlayApplyTarget.PDF_ONLY,
) {
  val cleanExtraFooter: String
    get() = extraFooterText.trim()

  val cleanLetterheadLine1: String
    get() = letterheadLine1.trim()

  val cleanLetterheadLine2: String
    get() = letterheadLine2.trim()

  val cleanWatermark: String
    get() = watermarkText.trim()

  val hasLetterheadContent: Boolean
    get() = cleanLetterheadLine1.isNotEmpty() || cleanLetterheadLine2.isNotEmpty()

  val hasFooterContent: Boolean
    get() = pageNumberEnabled || cleanExtraFooter.isNotEmpty()

  val hasWatermarkContent: Boolean
    get() = cleanWatermark.isNotEmpty()

  val hasAnyOverlay: Boolean
    get() = hasLetterheadContent || hasFooterContent || hasWatermarkContent

  fun hasHeaderForPage(pageNumber: Int): Boolean {
    if (!hasLetterheadContent) return false
    return if (letterheadFirstPageOnly) pageNumber == 1 else true
  }
}

class ExportOverlayPreferences(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun load(): ExportOverlaySettings =
    ExportOverlaySettings(
      pageNumberEnabled = prefs.getBoolean(KEY_PAGE_NUM_ENABLED, false),
      footerPosition = OverlayFooterPosition.fromKey(prefs.getString(KEY_FOOTER_POS, null)),
      textSize = OverlayTextSize.fromKey(prefs.getString(KEY_TEXT_SIZE, null)),
      extraFooterText = prefs.getString(KEY_EXTRA_FOOTER, "").orEmpty(),
      letterheadLine1 = prefs.getString(KEY_LETTERHEAD_1, "").orEmpty(),
      letterheadLine2 = prefs.getString(KEY_LETTERHEAD_2, "").orEmpty(),
      letterheadFirstPageOnly = prefs.getBoolean(KEY_LETTERHEAD_FIRST_ONLY, false),
      watermarkText = prefs.getString(KEY_WATERMARK, "").orEmpty(),
      applyTarget = OverlayApplyTarget.fromKey(prefs.getString(KEY_APPLY_TARGET, null)),
    )

  fun save(settings: ExportOverlaySettings) {
    prefs.edit()
      .putBoolean(KEY_PAGE_NUM_ENABLED, settings.pageNumberEnabled)
      .putString(KEY_FOOTER_POS, settings.footerPosition.name)
      .putString(KEY_TEXT_SIZE, settings.textSize.name)
      .putString(KEY_EXTRA_FOOTER, settings.extraFooterText.trim())
      .putString(KEY_LETTERHEAD_1, settings.letterheadLine1.trim())
      .putString(KEY_LETTERHEAD_2, settings.letterheadLine2.trim())
      .putBoolean(KEY_LETTERHEAD_FIRST_ONLY, settings.letterheadFirstPageOnly)
      .putString(KEY_WATERMARK, settings.watermarkText.trim())
      .putString(KEY_APPLY_TARGET, settings.applyTarget.name)
      .apply()
  }

  companion object {
    private const val PREFS_NAME = "ans_scan_export_overlay_prefs"
    private const val KEY_PAGE_NUM_ENABLED = "page_num_enabled"
    private const val KEY_FOOTER_POS = "footer_pos"
    private const val KEY_TEXT_SIZE = "text_size"
    private const val KEY_EXTRA_FOOTER = "extra_footer"
    private const val KEY_LETTERHEAD_1 = "letterhead_line_1"
    private const val KEY_LETTERHEAD_2 = "letterhead_line_2"
    private const val KEY_LETTERHEAD_FIRST_ONLY = "letterhead_first_only"
    private const val KEY_WATERMARK = "watermark_text"
    private const val KEY_APPLY_TARGET = "apply_target"
  }
}

/**
 * Single shared overlay rendering engine for:
 * - PDF export & Downloads & Print output
 * - Stored page images (when the user chooses «على الصور كمان»)
 * - Live preview inside «ترقيم وختم الصفحات»
 *
 * Uses the app's bundled Cairo font (R.font.cairo) with explicit RTL StaticLayout shaping.
 * Empty fields draw nothing and reserve zero blank margin.
 */
object ExportOverlayEngine {
  private const val A4_WIDTH_PT = 595f
  private const val A4_HEIGHT_PT = 842f

  private const val HEADER_COLOR = 0xFF1F2937.toInt()
  private const val RULE_COLOR = 0xFF6B7280.toInt()
  private const val FOOTER_COLOR = 0xFF1F2937.toInt()
  private const val FOOTER_SUB_COLOR = 0xFF4B5563.toInt()
  // Low opacity (~14%) dark slate so text remains crisp and fully readable.
  private const val WATERMARK_COLOR = 0x241E293B

  fun formatPageNumber(pageNumber: Int, totalPages: Int): String {
    val safeTotal = totalPages.coerceAtLeast(1)
    val safePage = pageNumber.coerceIn(1, safeTotal)
    val pageAr = ArabicUtils.toArabicIndicDigits(safePage)
    val totalAr = ArabicUtils.toArabicIndicDigits(safeTotal)
    return "صفحة $pageAr من $totalAr"
  }

  private fun loadCairoTypeface(context: Context, bold: Boolean): Typeface {
    val base =
      try {
        ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT
      } catch (_: Exception) {
        Typeface.DEFAULT
      }
    return if (bold) Typeface.create(base, Typeface.BOLD) else Typeface.create(base, Typeface.NORMAL)
  }

  /**
   * Computes top band height in canvas units for a given page.
   * Returns 0f if letterhead is empty or disabled for this page.
   */
  fun measureTopBandHeight(
    context: Context,
    pageWidth: Float,
    pageNumber: Int,
    settings: ExportOverlaySettings,
  ): Float {
    if (!settings.hasHeaderForPage(pageNumber)) return 0f
    val marginX = pageWidth * 0.055f
    val maxW = (pageWidth - marginX * 2f).toInt().coerceAtLeast(40)
    val topPad = pageWidth * 0.028f
    val line1Size = (pageWidth * 0.026f).coerceIn(9f, 72f)
    val line2Size = (pageWidth * 0.021f).coerceIn(8f, 60f)
    val gapBetweenLines = pageWidth * 0.006f
    val gapBeforeRule = pageWidth * 0.012f
    val gapAfterRule = pageWidth * 0.018f

    var h = topPad
    if (settings.cleanLetterheadLine1.isNotEmpty()) {
      val layout1 = buildRtlLayout(settings.cleanLetterheadLine1, maxW, line1Size, HEADER_COLOR, context, bold = true, align = Layout.Alignment.ALIGN_CENTER)
      h += layout1.height.toFloat()
      if (settings.cleanLetterheadLine2.isNotEmpty()) h += gapBetweenLines
    }
    if (settings.cleanLetterheadLine2.isNotEmpty()) {
      val layout2 = buildRtlLayout(settings.cleanLetterheadLine2, maxW, line2Size, FOOTER_SUB_COLOR, context, bold = false, align = Layout.Alignment.ALIGN_CENTER)
      h += layout2.height.toFloat()
    }
    h += gapBeforeRule + (pageWidth * 0.0018f).coerceAtLeast(0.8f) + gapAfterRule
    return h
  }

  /**
   * Computes bottom band height in canvas units.
   * Returns 0f if both page numbering is off and extra footer line is empty.
   */
  fun measureBottomBandHeight(
    context: Context,
    pageWidth: Float,
    pageNumber: Int,
    totalPages: Int,
    settings: ExportOverlaySettings,
  ): Float {
    if (!settings.hasFooterContent) return 0f
    val marginX = pageWidth * 0.055f
    val maxW = (pageWidth - marginX * 2f).toInt().coerceAtLeast(40)
    val bottomPad = pageWidth * 0.026f
    val topGap = pageWidth * 0.014f
    val pageNumSize = (pageWidth * settings.textSize.footerFractionOfWidth).coerceIn(8f, 64f)
    val extraSize = (pageNumSize * 0.90f).coerceIn(7.5f, 56f)
    val lineGap = pageWidth * 0.005f

    var h = topGap
    if (settings.pageNumberEnabled) {
      val layout = buildRtlLayout(formatPageNumber(pageNumber, totalPages), maxW, pageNumSize, FOOTER_COLOR, context, bold = true, align = Layout.Alignment.ALIGN_CENTER)
      h += layout.height.toFloat()
      if (settings.cleanExtraFooter.isNotEmpty()) h += lineGap
    }
    if (settings.cleanExtraFooter.isNotEmpty()) {
      val layout = buildRtlLayout(settings.cleanExtraFooter, maxW, extraSize, FOOTER_SUB_COLOR, context, bold = false, align = Layout.Alignment.ALIGN_CENTER)
      h += layout.height.toFloat()
    }
    h += bottomPad
    return h
  }

  /**
   * Draws letterhead, footer (page number + extra line), and traceable diagonal watermark
   * onto any Canvas (PDF page, stored page bitmap, or preview bitmap).
   */
  fun drawOverlaysOnCanvas(
    context: Context,
    canvas: Canvas,
    pageWidth: Float,
    pageHeight: Float,
    pageNumber: Int,
    totalPages: Int,
    settings: ExportOverlaySettings,
  ) {
    if (!settings.hasAnyOverlay) return

    val marginX = pageWidth * 0.055f
    val maxW = (pageWidth - marginX * 2f).toInt().coerceAtLeast(40)

    // 1) Diagonal low-opacity traceable watermark (never obscures text).
    if (settings.hasWatermarkContent) {
      drawWatermark(context, canvas, pageWidth, pageHeight, settings.cleanWatermark)
    }

    // 2) Letterhead block at top (centered, two lines max, thin rule under it).
    if (settings.hasHeaderForPage(pageNumber)) {
      val topPad = pageWidth * 0.028f
      val line1Size = (pageWidth * 0.026f).coerceIn(9f, 72f)
      val line2Size = (pageWidth * 0.021f).coerceIn(8f, 60f)
      val gapBetweenLines = pageWidth * 0.006f
      val gapBeforeRule = pageWidth * 0.012f
      val ruleStroke = (pageWidth * 0.0018f).coerceAtLeast(0.8f)

      var y = topPad
      if (settings.cleanLetterheadLine1.isNotEmpty()) {
        val layout1 =
          buildRtlLayout(
            text = settings.cleanLetterheadLine1,
            maxWidth = maxW,
            textSizePx = line1Size,
            color = HEADER_COLOR,
            context = context,
            bold = true,
            align = Layout.Alignment.ALIGN_CENTER,
          )
        canvas.save()
        canvas.translate(marginX, y)
        layout1.draw(canvas)
        canvas.restore()
        y += layout1.height.toFloat()
        if (settings.cleanLetterheadLine2.isNotEmpty()) y += gapBetweenLines
      }
      if (settings.cleanLetterheadLine2.isNotEmpty()) {
        val layout2 =
          buildRtlLayout(
            text = settings.cleanLetterheadLine2,
            maxWidth = maxW,
            textSizePx = line2Size,
            color = FOOTER_SUB_COLOR,
            context = context,
            bold = false,
            align = Layout.Alignment.ALIGN_CENTER,
          )
        canvas.save()
        canvas.translate(marginX, y)
        layout2.draw(canvas)
        canvas.restore()
        y += layout2.height.toFloat()
      }
      val ruleY = y + gapBeforeRule
      val rulePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = RULE_COLOR
          strokeWidth = ruleStroke
          style = Paint.Style.STROKE
        }
      canvas.drawLine(marginX, ruleY, pageWidth - marginX, ruleY, rulePaint)
    }

    // 3) Footer: page number «صفحة X من Y» and extra footer line below it.
    if (settings.hasFooterContent) {
      val bottomPad = pageWidth * 0.026f
      val pageNumSize = (pageWidth * settings.textSize.footerFractionOfWidth).coerceIn(8f, 64f)
      val extraSize = (pageNumSize * 0.90f).coerceIn(7.5f, 56f)
      val lineGap = pageWidth * 0.005f

      val align =
        when (settings.footerPosition) {
          OverlayFooterPosition.BOTTOM_CENTER -> Layout.Alignment.ALIGN_CENTER
          // In RTL StaticLayout, ALIGN_NORMAL is right-aligned and ALIGN_OPPOSITE is left-aligned.
          OverlayFooterPosition.BOTTOM_RIGHT -> Layout.Alignment.ALIGN_NORMAL
          OverlayFooterPosition.BOTTOM_LEFT -> Layout.Alignment.ALIGN_OPPOSITE
        }

      val pageNumLayout =
        if (settings.pageNumberEnabled) {
          buildRtlLayout(
            text = formatPageNumber(pageNumber, totalPages),
            maxWidth = maxW,
            textSizePx = pageNumSize,
            color = FOOTER_COLOR,
            context = context,
            bold = true,
            align = align,
          )
        } else null

      val extraLayout =
        if (settings.cleanExtraFooter.isNotEmpty()) {
          buildRtlLayout(
            text = settings.cleanExtraFooter,
            maxWidth = maxW,
            textSizePx = extraSize,
            color = FOOTER_SUB_COLOR,
            context = context,
            bold = false,
            align = align,
          )
        } else null

      val totalFooterH =
        (pageNumLayout?.height ?: 0) +
          (if (pageNumLayout != null && extraLayout != null) lineGap else 0f) +
          (extraLayout?.height ?: 0)

      var y = (pageHeight - bottomPad - totalFooterH).coerceAtLeast(0f)
      if (pageNumLayout != null) {
        canvas.save()
        canvas.translate(marginX, y)
        pageNumLayout.draw(canvas)
        canvas.restore()
        y += pageNumLayout.height.toFloat() + lineGap
      }
      if (extraLayout != null) {
        canvas.save()
        canvas.translate(marginX, y)
        extraLayout.draw(canvas)
        canvas.restore()
      }
    }
  }

  private fun drawWatermark(
    context: Context,
    canvas: Canvas,
    pageWidth: Float,
    pageHeight: Float,
    watermarkText: String,
  ) {
    val maxDiagonalSpan = (kotlin.math.hypot(pageWidth.toDouble(), pageHeight.toDouble()).toFloat() * 0.78f)
      .toInt()
      .coerceAtLeast(80)
    val baseSize = (pageWidth * 0.048f).coerceIn(14f, 120f)
    val paint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = WATERMARK_COLOR
        textSize = baseSize
        typeface = loadCairoTypeface(context, bold = true)
      }

    // Shrink gently if watermark text is long so it stays cleanly on one or two diagonal lines.
    val measured = paint.measureText(watermarkText)
    if (measured > maxDiagonalSpan) {
      val shrink = (maxDiagonalSpan / measured).coerceIn(0.45f, 1f)
      paint.textSize = (baseSize * shrink).coerceAtLeast(10f)
    }

    val layout =
      StaticLayout.Builder.obtain(watermarkText, 0, watermarkText.length, paint, maxDiagonalSpan)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setTextDirection(TextDirectionHeuristics.RTL)
        .setIncludePad(false)
        .setMaxLines(2)
        .build()

    canvas.save()
    canvas.translate(pageWidth / 2f, pageHeight / 2f)
    canvas.rotate(-32f)
    canvas.translate(-maxDiagonalSpan / 2f, -layout.height / 2f)
    layout.draw(canvas)
    canvas.restore()
  }

  private fun buildRtlLayout(
    text: String,
    maxWidth: Int,
    textSizePx: Float,
    color: Int,
    context: Context,
    bold: Boolean,
    align: Layout.Alignment,
  ): StaticLayout {
    val tp =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = textSizePx
        typeface = loadCairoTypeface(context, bold = bold)
      }
    return StaticLayout.Builder.obtain(text, 0, text.length, tp, maxWidth.coerceAtLeast(20))
      .setAlignment(align)
      .setTextDirection(TextDirectionHeuristics.RTL)
      .setIncludePad(false)
      .build()
  }

  /**
   * Renders an A4-proportioned preview bitmap showing page 1 with the exact overlays
   * that will be drawn on the PDF export.
   */
  fun renderPreviewBitmap(
    context: Context,
    sourcePageFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    totalPages: Int,
    settings: ExportOverlaySettings,
    previewWidthPx: Int = 720,
  ): Bitmap? {
    val pageBmp =
      ImageProcessor.loadProcessedBitmap(
        file = sourcePageFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = 960,
        useCache = true,
      ) ?: return null

    val previewW = previewWidthPx.coerceIn(320, 1200)
    val previewH = (previewW * (A4_HEIGHT_PT / A4_WIDTH_PT)).toInt()
    val out = Bitmap.createBitmap(previewW, previewH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.WHITE)

    val topBand = measureTopBandHeight(context, previewW.toFloat(), pageNumber = 1, settings = settings)
    val bottomBand = measureBottomBandHeight(context, previewW.toFloat(), pageNumber = 1, totalPages = totalPages, settings = settings)
    val defaultMargin = previewW * (18f / A4_WIDTH_PT)
    val topInset = maxOf(defaultMargin, topBand)
    val bottomInset = maxOf(defaultMargin, bottomBand)

    val availW = (previewW - defaultMargin * 2f).coerceAtLeast(20f)
    val availH = (previewH - topInset - bottomInset).coerceAtLeast(20f)
    val scale = min(availW / pageBmp.width.toFloat(), availH / pageBmp.height.toFloat())
    val drawW = pageBmp.width * scale
    val drawH = pageBmp.height * scale
    val left = (previewW - drawW) / 2f
    val top = topInset + (availH - drawH) / 2f

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(pageBmp, null, RectF(left, top, left + drawW, top + drawH), paint)

    drawOverlaysOnCanvas(
      context = context,
      canvas = canvas,
      pageWidth = previewW.toFloat(),
      pageHeight = previewH.toFloat(),
      pageNumber = 1,
      totalPages = totalPages,
      settings = settings,
    )
    return out
  }

  /**
   * Burns overlays directly onto a white A4-fitted high-resolution JPEG page image
   * so overlays also appear in JPG exports, long image exports, and thumbnails.
   */
  fun burnOverlaysOntoPageFile(
    context: Context,
    sourcePageFile: File,
    rotationDegrees: Int,
    filter: ScanFilter,
    pageNumber: Int,
    totalPages: Int,
    settings: ExportOverlaySettings,
    outputFile: File,
  ): Boolean {
    if (!settings.hasAnyOverlay) return false
    val pageBmp =
      ImageProcessor.loadProcessedBitmap(
        file = sourcePageFile,
        rotationDegrees = rotationDegrees,
        filter = filter,
        maxDimension = 2200,
        useCache = false,
      ) ?: return false

    var outBmp: Bitmap? = null
    return try {
      val outW = 1654 // ~200 DPI A4 width
      val outH = 2339 // ~200 DPI A4 height
      outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(outBmp)
      canvas.drawColor(Color.WHITE)

      val topBand = measureTopBandHeight(context, outW.toFloat(), pageNumber, settings)
      val bottomBand = measureBottomBandHeight(context, outW.toFloat(), pageNumber, totalPages, settings)
      val defaultMargin = outW * (18f / A4_WIDTH_PT)
      val topInset = maxOf(defaultMargin, topBand)
      val bottomInset = maxOf(defaultMargin, bottomBand)

      val availW = (outW - defaultMargin * 2f).coerceAtLeast(40f)
      val availH = (outH - topInset - bottomInset).coerceAtLeast(40f)
      val scale = min(availW / pageBmp.width.toFloat(), availH / pageBmp.height.toFloat())
      val drawW = pageBmp.width * scale
      val drawH = pageBmp.height * scale
      val left = (outW - drawW) / 2f
      val top = topInset + (availH - drawH) / 2f

      val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      canvas.drawBitmap(pageBmp, null, RectF(left, top, left + drawW, top + drawH), paint)

      drawOverlaysOnCanvas(
        context = context,
        canvas = canvas,
        pageWidth = outW.toFloat(),
        pageHeight = outH.toFloat(),
        pageNumber = pageNumber,
        totalPages = totalPages,
        settings = settings,
      )

      outputFile.parentFile?.mkdirs()
      FileOutputStream(outputFile).use { fos ->
        outBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        fos.flush()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      outputFile.delete()
      false
    } finally {
      pageBmp.recycle()
      outBmp?.recycle()
    }
  }
}
