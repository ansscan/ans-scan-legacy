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
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.PageNoteAnnotation
import kotlin.math.ceil

/**
 * Renders a user-created PageNoteAnnotation onto a page bitmap using the bundled Cairo font
 * and proper RTL StaticLayout text shaping, either inside a light note box or as bare text.
 */
object PageNoteRenderer {

  @Volatile private var appContext: Context? = null
  @Volatile private var cachedCairo: Typeface? = null

  fun init(context: Context) {
    if (appContext == null) {
      appContext = context.applicationContext
    }
  }

  private fun resolveTypeface(context: Context?): Typeface {
    cachedCairo?.let { return it }
    val ctx = context ?: appContext
    val loaded =
      if (ctx != null) {
        try {
          ResourcesCompat.getFont(ctx, R.font.cairo)
        } catch (_: Exception) {
          null
        }
      } else null
    val resolved = loaded ?: Typeface.DEFAULT_BOLD
    if (loaded != null) {
      cachedCairo = loaded
    }
    return resolved
  }

  /**
   * Draws [note] directly onto [bitmap]. The bitmap MUST be mutable.
   */
  fun drawNoteOnBitmap(
    context: Context?,
    bitmap: Bitmap,
    note: PageNoteAnnotation,
  ) {
    val cleanText = note.text.trim()
    if (cleanText.isEmpty() || bitmap.width <= 0 || bitmap.height <= 0 || !bitmap.isMutable) return

    val w = bitmap.width.toFloat()
    val h = bitmap.height.toFloat()
    val textSizePx = (w * note.fontSize.widthFractionScale).coerceAtLeast(13f)

    val textPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = Color.rgb(17, 24, 39) // #111827 crisp dark ink
        textSize = textSizePx
        typeface = resolveTypeface(context)
        if (!note.hasLightBackground) {
          setShadowLayer((textSizePx * 0.14f).coerceAtLeast(2f), 0f, 0f, Color.WHITE)
        }
      }

    val maxWrapWidth = (w * 0.72f).toInt().coerceAtLeast(48)
    val initialLayout = buildRtlLayout(cleanText, textPaint, maxWrapWidth)
    var maxLineWidth = 0f
    for (i in 0 until initialLayout.lineCount) {
      val lw = initialLayout.getLineWidth(i)
      if (lw > maxLineWidth) maxLineWidth = lw
    }
    val tightWidth = ceil(maxLineWidth).toInt().coerceIn(24, maxWrapWidth)
    val layout =
      if (tightWidth < maxWrapWidth) buildRtlLayout(cleanText, textPaint, tightWidth)
      else initialLayout

    val padX = if (note.hasLightBackground) textSizePx * 0.55f else textSizePx * 0.2f
    val padY = if (note.hasLightBackground) textSizePx * 0.35f else textSizePx * 0.12f
    val boxW = tightWidth + padX * 2f
    val boxH = layout.height.toFloat() + padY * 2f

    val edgeMargin = (w * 0.02f).coerceAtLeast(6f)
    val maxLeft = (w - edgeMargin - boxW).coerceAtLeast(edgeMargin)
    val maxTop = (h - edgeMargin - boxH).coerceAtLeast(edgeMargin)
    val left = (note.centerXFraction * w - boxW / 2f).coerceIn(edgeMargin, maxLeft)
    val top = (note.centerYFraction * h - boxH / 2f).coerceIn(edgeMargin, maxTop)

    val canvas = Canvas(bitmap)
    if (note.hasLightBackground) {
      val boxRect = RectF(left, top, left + boxW, top + boxH)
      val radius = (textSizePx * 0.38f).coerceAtLeast(6f)

      val fillPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(236, 255, 252, 240) // Light warm paper note background
          style = Paint.Style.FILL
        }
      val borderPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(190, 148, 163, 184)
          style = Paint.Style.STROKE
          strokeWidth = (textSizePx * 0.06f).coerceAtLeast(1.5f)
        }
      canvas.drawRoundRect(boxRect, radius, radius, fillPaint)
      canvas.drawRoundRect(boxRect, radius, radius, borderPaint)
    }

    canvas.save()
    canvas.translate(left + padX, top + padY)
    layout.draw(canvas)
    canvas.restore()
  }

  private fun buildRtlLayout(
    text: String,
    paint: TextPaint,
    width: Int,
  ): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .setTextDirection(TextDirectionHeuristics.RTL)
      .setLineSpacing(0f, 1.15f)
      .setIncludePad(false)
      .build()
}
