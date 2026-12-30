package com.example.data

import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

import kotlin.math.min

data class OfficePageText(
  val pageNumber: Int,
  val text: String,
)

data class OfficePageImage(
  val pageNumber: Int,
  val jpegBytes: ByteArray,
  val widthPx: Int,
  val heightPx: Int,
)

/**
 * Pure Kotlin offline OOXML generator built solely with java.util.zip.
 * - Word (.docx): text-only document with RTL headings per page and RTL paragraphs.
 *   (Images are intentionally omitted to avoid risking corrupt drawings across viewers.)
 * - Excel (.xlsx): single RTL sheet named «الصفحات», one row per non-empty line,
 *   page number in column A, columns split by tabs or 2+ spaces (no table detection).
 */
object OfficeExportGenerator {
  private val COLUMN_SPLIT_REGEX = Regex("\\t+| {2,}")

  fun writeDocx(
    documentTitle: String,
    pages: List<OfficePageText>,
    pageHeadingFormatter: (Int) -> String,
    outputFile: File,
  ): Boolean {
    if (pages.all { it.text.isBlank() }) return false
    outputFile.parentFile?.mkdirs()
    val tmpFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
    return try {
      ZipOutputStream(FileOutputStream(tmpFile)).use { zip ->
        putXml(zip, "[Content_Types].xml", docxContentTypesXml())
        putXml(zip, "_rels/.rels", rootRelsFor("word/document.xml"))
        putXml(zip, "word/_rels/document.xml.rels", docxDocumentRelsXml())
        putXml(zip, "word/styles.xml", docxStylesXml())
        putXml(zip, "word/settings.xml", docxSettingsXml())
        putXml(zip, "word/document.xml", docxDocumentXml(documentTitle, pages, pageHeadingFormatter))
      }
      if (!tmpFile.exists() || tmpFile.length() == 0L) {
        tmpFile.delete()
        return false
      }
      if (outputFile.exists()) outputFile.delete()
      if (!tmpFile.renameTo(outputFile)) {
        tmpFile.copyTo(outputFile, overwrite = true)
        tmpFile.delete()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      tmpFile.delete()
      outputFile.delete()
      false
    }
  }

  /**
   * Builds a valid OOXML .docx where each scanned page is embedded as a JPEG image sized
   * cleanly inside an A4 page. Preserves exact page layout; not searchable/editable as text.
   */
  fun writeImageDocx(
    pages: List<OfficePageImage>,
    outputFile: File,
  ): Boolean {
    if (pages.isEmpty()) return false
    outputFile.parentFile?.mkdirs()
    val tmpFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
    return try {
      ZipOutputStream(FileOutputStream(tmpFile)).use { zip ->
        putXml(zip, "[Content_Types].xml", docxImageContentTypesXml())
        putXml(zip, "_rels/.rels", rootRelsFor("word/document.xml"))
        putXml(zip, "word/_rels/document.xml.rels", docxImageDocumentRelsXml(pages.size))
        putXml(zip, "word/styles.xml", docxStylesXml())
        putXml(zip, "word/settings.xml", docxSettingsXml())
        pages.forEachIndexed { idx, page ->
          val mediaName = "word/media/page_${idx + 1}.jpg"
          zip.putNextEntry(ZipEntry(mediaName))
          zip.write(page.jpegBytes)
          zip.closeEntry()
        }
        putXml(zip, "word/document.xml", docxImageDocumentXml(pages))
      }
      if (!tmpFile.exists() || tmpFile.length() == 0L) {
        tmpFile.delete()
        return false
      }
      if (outputFile.exists()) outputFile.delete()
      if (!tmpFile.renameTo(outputFile)) {
        tmpFile.copyTo(outputFile, overwrite = true)
        tmpFile.delete()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      tmpFile.delete()
      outputFile.delete()
      false
    }
  }

  fun writeXlsx(
    pages: List<OfficePageText>,
    sheetName: String,
    pageColumnHeader: String,
    textColumnHeader: String,
    outputFile: File,
  ): Boolean {
    val rows = mutableListOf<Pair<Int, List<String>>>()
    var maxTextColumns = 1
    pages.forEach { page ->
      val lines =
        page.text
          .replace("\r\n", "\n")
          .replace('\r', '\n')
          .split('\n')
          .map { it.trim() }
          .filter { it.isNotEmpty() }
      lines.forEach { line ->
        val cols =
          line.split(COLUMN_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(line) }
        if (cols.size > maxTextColumns) {
          maxTextColumns = cols.size
        }
        rows.add(page.pageNumber to cols)
      }
    }
    if (rows.isEmpty()) return false

    outputFile.parentFile?.mkdirs()
    val tmpFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
    return try {
      val safeSheetName = sanitizeExcelSheetName(sheetName)
      ZipOutputStream(FileOutputStream(tmpFile)).use { zip ->
        putXml(zip, "[Content_Types].xml", xlsxContentTypesXml())
        putXml(zip, "_rels/.rels", rootRelsFor("xl/workbook.xml"))
        putXml(zip, "xl/_rels/workbook.xml.rels", xlsxWorkbookRelsXml())
        putXml(zip, "xl/workbook.xml", xlsxWorkbookXml(safeSheetName))
        putXml(zip, "xl/styles.xml", xlsxStylesXml())
        putXml(
          zip,
          "xl/worksheets/sheet1.xml",
          xlsxSheetXml(
            rows = rows,
            maxTextColumns = maxTextColumns,
            pageColumnHeader = pageColumnHeader,
            textColumnHeader = textColumnHeader,
          ),
        )
      }
      if (!tmpFile.exists() || tmpFile.length() == 0L) {
        tmpFile.delete()
        return false
      }
      if (outputFile.exists()) outputFile.delete()
      if (!tmpFile.renameTo(outputFile)) {
        tmpFile.copyTo(outputFile, overwrite = true)
        tmpFile.delete()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      tmpFile.delete()
      outputFile.delete()
      false
    }
  }

  /**
   * Reusable RTL OOXML spreadsheet writer for arbitrary structured tables
   * (used by «دفتر متابعة» correspondence register export).
   */
  fun writeTableXlsx(
    headers: List<String>,
    rows: List<List<String>>,
    sheetName: String,
    columnWidths: List<Int>,
    outputFile: File,
  ): Boolean {
    if (headers.isEmpty()) return false
    outputFile.parentFile?.mkdirs()
    val tmpFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
    return try {
      val safeSheetName = sanitizeExcelSheetName(sheetName)
      ZipOutputStream(FileOutputStream(tmpFile)).use { zip ->
        putXml(zip, "[Content_Types].xml", xlsxContentTypesXml())
        putXml(zip, "_rels/.rels", rootRelsFor("xl/workbook.xml"))
        putXml(zip, "xl/_rels/workbook.xml.rels", xlsxWorkbookRelsXml())
        putXml(zip, "xl/workbook.xml", xlsxWorkbookXml(safeSheetName))
        putXml(zip, "xl/styles.xml", xlsxStylesXml())
        putXml(
          zip,
          "xl/worksheets/sheet1.xml",
          xlsxGenericTableSheetXml(headers = headers, rows = rows, columnWidths = columnWidths),
        )
      }
      if (!tmpFile.exists() || tmpFile.length() == 0L) {
        tmpFile.delete()
        return false
      }
      if (outputFile.exists()) outputFile.delete()
      if (!tmpFile.renameTo(outputFile)) {
        tmpFile.copyTo(outputFile, overwrite = true)
        tmpFile.delete()
      }
      outputFile.exists() && outputFile.length() > 0L
    } catch (_: Exception) {
      tmpFile.delete()
      outputFile.delete()
      false
    }
  }

  private fun putXml(zip: ZipOutputStream, entryName: String, content: String) {
    val entry = ZipEntry(entryName)
    zip.putNextEntry(entry)
    zip.write(content.toByteArray(Charsets.UTF_8))
    zip.closeEntry()
  }

  private fun rootRelsXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="%TARGET%"/>
</Relationships>"""

  private fun rootRelsFor(target: String): String =
    rootRelsXml().replace("%TARGET%", target)

  private fun docxContentTypesXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
  <Override PartName="/word/settings.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml"/>
</Types>"""

  private fun docxDocumentRelsXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/settings" Target="settings.xml"/>
</Relationships>"""

  private fun docxImageContentTypesXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
  <Override PartName="/word/settings.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml"/>
</Types>"""

  private fun docxImageDocumentRelsXml(imageCount: Int): String {
    val sb = StringBuilder(512)
    sb.append(
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/settings" Target="settings.xml"/>"""
    )
    for (i in 1..imageCount) {
      val rId = "rId${i + 2}"
      sb.append(
        """
  <Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/page_$i.jpg"/>"""
      )
    }
    sb.append("\n</Relationships>")
    return sb.toString()
  }

  private fun docxImageDocumentXml(pages: List<OfficePageImage>): String {
    // A4 printable area with 567 twips (~10mm) margins: 10772 x 15704 twips.
    // Convert safely under bounds (1 twip = 635 EMUs).
    val maxWidthEmu = 6_600_000.0
    val maxHeightEmu = 9_400_000.0
    val sb = StringBuilder(4096)
    sb.append(
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
            xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
            xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
            xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
            xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
  <w:body>"""
    )

    pages.forEachIndexed { idx, page ->
      val imgW = page.widthPx.coerceAtLeast(1).toDouble()
      val imgH = page.heightPx.coerceAtLeast(1).toDouble()
      val scale = min(maxWidthEmu / imgW, maxHeightEmu / imgH)
      val cx = (imgW * scale).toLong().coerceAtLeast(1L)
      val cy = (imgH * scale).toLong().coerceAtLeast(1L)
      val docPrId = idx + 1
      val relId = "rId${idx + 3}"

      sb.append(
        """
    <w:p>
      <w:pPr>
        <w:jc w:val="center"/>
        <w:spacing w:before="0" w:after="0"/>
      </w:pPr>
      <w:r>
        <w:drawing>
          <wp:inline distT="0" distB="0" distL="0" distR="0">
            <wp:extent cx="$cx" cy="$cy"/>
            <wp:effectExtent l="0" t="0" r="0" b="0"/>
            <wp:docPr id="$docPrId" name="Page $docPrId"/>
            <wp:cNvGraphicFramePr>
              <a:graphicFrameLocks xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" noChangeAspect="1"/>
            </wp:cNvGraphicFramePr>
            <a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
                <pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
                  <pic:nvPicPr>
                    <pic:cNvPr id="$docPrId" name="page_$docPrId.jpg"/>
                    <pic:cNvPicPr/>
                  </pic:nvPicPr>
                  <pic:blipFill>
                    <a:blip r:embed="$relId"/>
                    <a:stretch>
                      <a:fillRect/>
                    </a:stretch>
                  </pic:blipFill>
                  <pic:spPr>
                    <a:xfrm>
                      <a:off x="0" y="0"/>
                      <a:ext cx="$cx" cy="$cy"/>
                    </a:xfrm>
                    <a:prstGeom prst="rect">
                      <a:avLst/>
                    </a:prstGeom>
                  </pic:spPr>
                </pic:pic>
              </a:graphicData>
            </a:graphic>
          </wp:inline>
        </w:drawing>
      </w:r>
    </w:p>"""
      )

      if (idx < pages.lastIndex) {
        sb.append(
          """
    <w:p>
      <w:r>
        <w:br w:type="page"/>
      </w:r>
    </w:p>"""
        )
      }
    }

    sb.append(
      """
    <w:sectPr>
      <w:bidi/>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="567" w:right="567" w:bottom="567" w:left="567" w:header="283" w:footer="283" w:gutter="0"/>
    </w:sectPr>
  </w:body>
</w:document>"""
    )
    return sb.toString()
  }

  private fun docxStylesXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
        <w:sz w:val="24"/>
        <w:szCs w:val="24"/>
        <w:lang w:val="en-US" w:bidi="ar-EG"/>
      </w:rPr>
    </w:rPrDefault>
    <w:pPrDefault>
      <w:pPr>
        <w:bidi/>
        <w:spacing w:after="120" w:line="276" w:lineRule="auto"/>
      </w:pPr>
    </w:pPrDefault>
  </w:docDefaults>
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:pPr><w:bidi/></w:pPr>
    <w:rPr><w:rtl/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Title">
    <w:name w:val="Title"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr>
      <w:bidi/>
      <w:spacing w:before="0" w:after="240"/>
    </w:pPr>
    <w:rPr>
      <w:b/>
      <w:bCs/>
      <w:color w:val="0E7A5D"/>
      <w:sz w:val="36"/>
      <w:szCs w:val="36"/>
      <w:rtl/>
    </w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr>
      <w:bidi/>
      <w:keepNext/>
      <w:spacing w:before="240" w:after="100"/>
      <w:pBdr>
        <w:bottom w:val="single" w:sz="6" w:space="4" w:color="19C396"/>
      </w:pBdr>
    </w:pPr>
    <w:rPr>
      <w:b/>
      <w:bCs/>
      <w:color w:val="121315"/>
      <w:sz w:val="28"/>
      <w:szCs w:val="28"/>
      <w:rtl/>
    </w:rPr>
  </w:style>
</w:styles>"""

  private fun docxSettingsXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:settings xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:themeFontLang w:val="en-US" w:bidi="ar-EG"/>
</w:settings>"""

  private fun docxDocumentXml(
    documentTitle: String,
    pages: List<OfficePageText>,
    pageHeadingFormatter: (Int) -> String,
  ): String {
    val sb = StringBuilder(4096)
    sb.append(
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>"""
    )

    if (documentTitle.isNotBlank()) {
      sb.append(docxParagraph(documentTitle.trim(), styleId = "Title"))
    }

    pages.forEach { page ->
      val trimmedBody = page.text.trim()
      if (trimmedBody.isEmpty()) return@forEach
      sb.append(docxParagraph(pageHeadingFormatter(page.pageNumber), styleId = "Heading1"))
      val lines =
        trimmedBody
          .replace("\r\n", "\n")
          .replace('\r', '\n')
          .split('\n')
      lines.forEach { line ->
        val clean = line.trimEnd()
        if (clean.isNotBlank()) {
          sb.append(docxParagraph(clean, styleId = "Normal"))
        }
      }
    }

    sb.append(
      """
    <w:sectPr>
      <w:bidi/>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="708" w:footer="708" w:gutter="0"/>
    </w:sectPr>
  </w:body>
</w:document>"""
    )
    return sb.toString()
  }

  private fun docxParagraph(text: String, styleId: String): String {
    val escaped = escapeXml(text)
    val preserveAttr =
      if (text.startsWith(" ") || text.endsWith(" ") || text.contains("  ")) {
        """ xml:space="preserve""""
      } else {
        ""
      }
    return """
    <w:p>
      <w:pPr>
        <w:pStyle w:val="$styleId"/>
        <w:bidi/>
        <w:jc w:val="right"/>
      </w:pPr>
      <w:r>
        <w:rPr>
          <w:rFonts w:ascii="Arial" w:hAnsi="Arial" w:cs="Arial"/>
          <w:rtl/>
          <w:lang w:val="en-US" w:bidi="ar-EG"/>
        </w:rPr>
        <w:t$preserveAttr>$escaped</w:t>
      </w:r>
    </w:p>"""
  }

  private fun xlsxContentTypesXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

  private fun xlsxWorkbookRelsXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

  private fun xlsxWorkbookXml(sheetName: String): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

  private fun xlsxStylesXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Arial"/></font>
    <font><b/><sz val="11"/><color rgb="FF06291F"/><name val="Arial"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF19C396"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1">
      <alignment horizontal="right" vertical="center" readingOrder="2"/>
    </xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1">
      <alignment horizontal="right" vertical="center" wrapText="1" readingOrder="2"/>
    </xf>
  </cellXfs>
</styleSheet>"""

  private fun xlsxSheetXml(
    rows: List<Pair<Int, List<String>>>,
    maxTextColumns: Int,
    pageColumnHeader: String,
    textColumnHeader: String,
  ): String {
    val sb = StringBuilder(4096)
    sb.append(
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetViews>
    <sheetView rightToLeft="1" workbookViewId="0"/>
  </sheetViews>
  <cols>
    <col min="1" max="1" width="14" customWidth="1"/>
    <col min="2" max="${(1 + maxTextColumns).coerceAtLeast(2)}" width="42" customWidth="1"/>
  </cols>
  <sheetData>"""
    )

    // Header row (row 1)
    sb.append("""<row r="1">""")
    sb.append(xlsxInlineStringCell("A1", pageColumnHeader, styleIndex = 1))
    for (c in 0 until maxTextColumns) {
      val label = if (maxTextColumns == 1) textColumnHeader else "$textColumnHeader ${c + 1}"
      sb.append(xlsxInlineStringCell("${excelColumnName(c + 1)}1", label, styleIndex = 1))
    }
    sb.append("""</row>""")

    // Data rows (row 2+)
    rows.forEachIndexed { idx, (pageNumber, cols) ->
      val rowNum = idx + 2
      sb.append("""<row r="$rowNum">""")
      sb.append("""<c r="A$rowNum" s="2" t="n"><v>$pageNumber</v></c>""")
      cols.forEachIndexed { colIdx, value ->
        val ref = "${excelColumnName(colIdx + 1)}$rowNum"
        sb.append(xlsxInlineStringCell(ref, value, styleIndex = 2))
      }
      sb.append("""</row>""")
    }

    sb.append(
      """
  </sheetData>
</worksheet>"""
    )
    return sb.toString()
  }

  private fun xlsxGenericTableSheetXml(
    headers: List<String>,
    rows: List<List<String>>,
    columnWidths: List<Int>,
  ): String {
    val sb = StringBuilder(4096)
    sb.append(
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetViews>
    <sheetView rightToLeft="1" workbookViewId="0"/>
  </sheetViews>
  <cols>"""
    )
    headers.indices.forEach { idx ->
      val colNum = idx + 1
      val width = columnWidths.getOrNull(idx) ?: 22
      sb.append("""<col min="$colNum" max="$colNum" width="$width" customWidth="1"/>""")
    }
    sb.append(
      """
  </cols>
  <sheetData>"""
    )
    // Header row
    sb.append("""<row r="1">""")
    headers.forEachIndexed { colIdx, label ->
      sb.append(xlsxInlineStringCell("${excelColumnName(colIdx)}1", label, styleIndex = 1))
    }
    sb.append("""</row>""")
    // Data rows
    rows.forEachIndexed { rowIdx, cells ->
      val rowNum = rowIdx + 2
      sb.append("""<row r="$rowNum">""")
      headers.indices.forEach { colIdx ->
        val value = cells.getOrNull(colIdx).orEmpty()
        sb.append(xlsxInlineStringCell("${excelColumnName(colIdx)}$rowNum", value, styleIndex = 2))
      }
      sb.append("""</row>""")
    }
    sb.append(
      """
  </sheetData>
</worksheet>"""
    )
    return sb.toString()
  }

  private fun xlsxInlineStringCell(ref: String, value: String, styleIndex: Int): String {
    val escaped = escapeXml(value)
    return """<c r="$ref" s="$styleIndex" t="inlineStr"><is><t xml:space="preserve">$escaped</t></is></c>"""
  }

  private fun excelColumnName(zeroBasedIndex: Int): String {
    var n = zeroBasedIndex + 1
    val sb = StringBuilder()
    while (n > 0) {
      val rem = (n - 1) % 26
      sb.append(('A'.code + rem).toChar())
      n = (n - 1) / 26
    }
    return sb.reverse().toString()
  }

  private fun sanitizeExcelSheetName(raw: String): String {
    val cleaned = raw.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim()
    return cleaned.take(31).ifBlank { "Pages" }
  }

  /**
   * Strips illegal XML 1.0 control characters and escapes reserved XML markup entities.
   */
  fun escapeXml(input: String): String {
    val sb = StringBuilder(input.length + 16)
    for (ch in input) {
      when (ch) {
        '&' -> sb.append("&amp;")
        '<' -> sb.append("&lt;")
        '>' -> sb.append("&gt;")
        '"' -> sb.append("&quot;")
        '\'' -> sb.append("&apos;")
        '\t', '\n', '\r' -> sb.append(ch)
        else -> {
          if (ch.code >= 0x20 && ch.code != 0xFFFE && ch.code != 0xFFFF) {
            sb.append(ch)
          }
        }
      }
    }
    return sb.toString()
  }
}
