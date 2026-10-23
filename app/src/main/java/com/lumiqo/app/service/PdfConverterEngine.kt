package com.lumiqo.app.service

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.lumiqo.app.data.LumiqoRepository
import com.lumiqo.app.getFileMetadata
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object PdfConverterEngine {

    // --- 1. PDF TO IMAGE ---
    suspend fun convertPdfToImages(
        context: Context,
        uri: Uri,
        selectedPages: List<Int>, // 1-based page numbers
        format: String, // "PNG" or "JPEG"
        dpi: Int = 150,
        quality: Int = 90,
        baseName: String = "Page"
    ): List<File> = withContext(Dispatchers.IO) {
        val outputFiles = mutableListOf<File>()
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val scale = dpi / 72f
                    selectedPages.forEach { pageNum ->
                        if (pageNum in 1..renderer.pageCount) {
                            val page = renderer.openPage(pageNum - 1)
                            val width = (page.width * scale).toInt().coerceAtLeast(1)
                            val height = (page.height * scale).toInt().coerceAtLeast(1)
                            
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()

                            val ext = if (format.equals("JPEG", ignoreCase = true)) "jpg" else "png"
                            val compressFormat = if (format.equals("JPEG", ignoreCase = true)) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                            
                            val fileName = "${baseName}_page_${String.format("%03d", pageNum)}.$ext"
                            val tempFile = File(context.cacheDir, fileName)
                            
                            FileOutputStream(tempFile).use { out ->
                                bitmap.compress(compressFormat, quality, out)
                            }
                            bitmap.recycle()
                            outputFiles.add(tempFile)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        outputFiles
    }

    // --- 2. IMAGE TO PDF ---
    suspend fun convertImagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        pageSize: String = "A4", // "A4", "Letter", "Original"
        marginDp: Int = 10,
        outputFileName: String = "Images_${System.currentTimeMillis()}.pdf"
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val pdfDoc = PdfDocument()

            // Standard Page Dimensions in Points (72 points per inch)
            val (pageWidth, pageHeight) = when (pageSize) {
                "Letter" -> 612 to 792
                "Original" -> 0 to 0
                else -> 595 to 842 // A4
            }

            // Convert the dp margin into PDF points. A4/Letter page sizes above are in
            // points (72/inch), while marginDp is in Android dp. Multiplying by the
            // display density gives the equivalent point value; otherwise margins scale
            // with screen density and can exceed the page on high-density devices.
            val density = context.resources.displayMetrics.density
            val margin = (marginDp * density).toInt().coerceAtLeast(0)

            imageUris.forEachIndexed { index, imgUri ->
                context.contentResolver.openInputStream(imgUri)?.use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream)
                    if (bitmap != null) {
                        val pWidth = if (pageWidth == 0) bitmap.width else pageWidth
                        val pHeight = if (pageHeight == 0) bitmap.height else pageHeight

                        val pageInfo = PdfDocument.PageInfo.Builder(pWidth, pHeight, index + 1).create()
                        val page = pdfDoc.startPage(pageInfo)
                        val canvas = page.canvas

                        val availW = (pWidth - (margin * 2)).toInt().coerceAtLeast(1)
                        val availH = (pHeight - (margin * 2)).toInt().coerceAtLeast(1)

                        val srcW = bitmap.width.toFloat()
                        val srcH = bitmap.height.toFloat()
                        val scale = Math.min(availW / srcW, availH / srcH)

                        val drawW = srcW * scale
                        val drawH = srcH * scale
                        val left = margin + (availW - drawW) / 2f
                        val top = margin + (availH - drawH) / 2f

                        val dstRect = RectF(left, top, left + drawW, top + drawH)
                        canvas.drawBitmap(bitmap, null, dstRect, null)
                        pdfDoc.finishPage(page)
                        bitmap.recycle()
                    }
                }
            }

            val tempFile = File(context.cacheDir, "temp_img_to_pdf_${System.currentTimeMillis()}.pdf")
            FileOutputStream(tempFile).use { out ->
                pdfDoc.writeTo(out)
            }
            pdfDoc.close()

            val publicUri = saveFileToPublicStorage(context, tempFile, outputFileName, "application/pdf")
            if (publicUri != null) {
                val metadata = getFileMetadata(context, publicUri)
                LumiqoRepository.addFile(metadata)
            }
            publicUri
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- 3. PDF TO WORD (DOCX) ---
    suspend fun convertPdfToWord(
        context: Context,
        uri: Uri,
        outputFileName: String = "Converted_${System.currentTimeMillis()}.docx"
    ): File? = withContext(Dispatchers.IO) {
        try {
            val pages = extractTextPerPage(context, uri)
            val docxFile = File(context.cacheDir, outputFileName)
            createDocxZipFile(pages, docxFile)
            saveFileToPublicFolder(context, docxFile, outputFileName, "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
            docxFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- 4. PDF TO EXCEL (XLSX) ---
    suspend fun convertPdfToExcel(
        context: Context,
        uri: Uri,
        outputFileName: String = "Spreadsheet_${System.currentTimeMillis()}.xlsx"
    ): File? = withContext(Dispatchers.IO) {
        try {
            val extractedText = extractTextFromPdf(context, uri)
            val lines = extractedText.lines().filter { it.isNotBlank() }
            val rows = mutableListOf<List<String>>()
            lines.forEach { line ->
                val cells = when {
                    line.contains('\t') -> line.split('\t').map { it.trim() }
                    line.contains('|') -> line.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                    line.contains(',') && line.count { it == ',' } >= 2 -> line.split(',').map { it.trim() }
                    else -> line.split("\\s{2,}".toRegex()).map { it.trim() }
                }.filter { it.isNotEmpty() }
                if (cells.isNotEmpty()) {
                    rows.add(cells)
                }
            }
            if (rows.isEmpty()) {
                rows.add(listOf("No table data found in PDF"))
            }

            val xlsxFile = File(context.cacheDir, outputFileName)
            createXlsxZipFile(rows, xlsxFile)
            saveFileToPublicFolder(context, xlsxFile, outputFileName, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            xlsxFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- 5. PDF TO POWERPOINT (PPTX) ---
    suspend fun convertPdfToPpt(
        context: Context,
        uri: Uri,
        mode: String = "Visual", // "Visual" or "Editable"
        outputFileName: String = "Presentation_${System.currentTimeMillis()}.pptx"
    ): File? = withContext(Dispatchers.IO) {
        try {
            val pptxFile = File(context.cacheDir, outputFileName)
            var totalPages = 0
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    totalPages = renderer.pageCount
                }
            }
            if (totalPages == 0) totalPages = 1

            if (mode == "Visual") {
                val pageNumbers = (1..totalPages).toList()
                val pageImages = convertPdfToImages(context, uri, pageNumbers, "PNG", dpi = 150, quality = 90)
                createPptxZipFileFromImages(pageImages, pptxFile)
            } else {
                val slideTexts = extractTextPerPage(context, uri)
                createPptxZipFileFromText(slideTexts, pptxFile)
            }
            saveFileToPublicFolder(context, pptxFile, outputFileName, "application/vnd.openxmlformats-officedocument.presentationml.presentation")
            pptxFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- 6. MORE CONVERTERS: PDF TO TXT / HTML / GRAYSCALE ---
    suspend fun convertPdfToText(
        context: Context,
        uri: Uri,
        outputFileName: String = "Extracted_${System.currentTimeMillis()}.txt"
    ): File? = withContext(Dispatchers.IO) {
        try {
            val text = extractTextFromPdf(context, uri)
            val txtFile = File(context.cacheDir, outputFileName)
            txtFile.writeText(text)
            saveFileToPublicFolder(context, txtFile, outputFileName, "text/plain")
            txtFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun convertPdfToHtml(
        context: Context,
        uri: Uri,
        outputFileName: String = "Document_${System.currentTimeMillis()}.html"
    ): File? = withContext(Dispatchers.IO) {
        try {
            val text = extractTextFromPdf(context, uri)
            val htmlContent = buildString {
                append("<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>Lumiqo Export</title>")
                append("<style>body{font-family:sans-serif;padding:24px;line-height:1.6;color:#333;}p{margin-bottom:16px;}</style></head><body>")
                text.lines().forEach { line ->
                    if (line.isNotBlank()) {
                        append("<p>${line.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")}</p>")
                    }
                }
                append("</body></html>")
            }
            val htmlFile = File(context.cacheDir, outputFileName)
            htmlFile.writeText(htmlContent)
            saveFileToPublicFolder(context, htmlFile, outputFileName, "text/html")
            htmlFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun convertPdfToGrayscale(
        context: Context,
        uri: Uri,
        outputFileName: String = "Grayscale_${System.currentTimeMillis()}.pdf"
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val pdfDoc = PdfDocument()
            val paint = Paint().apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            }

            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        val page = renderer.openPage(i)
                        val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, i + 1).create()
                        val newPage = pdfDoc.startPage(pageInfo)
                        newPage.canvas.drawBitmap(bitmap, 0f, 0f, paint)
                        pdfDoc.finishPage(newPage)
                        bitmap.recycle()
                    }
                }
            }

            val tempFile = File(context.cacheDir, "temp_grayscale_${System.currentTimeMillis()}.pdf")
            FileOutputStream(tempFile).use { out ->
                pdfDoc.writeTo(out)
            }
            pdfDoc.close()

            val publicUri = saveFileToPublicStorage(context, tempFile, outputFileName, "application/pdf")
            if (publicUri != null) {
                val metadata = getFileMetadata(context, publicUri)
                LumiqoRepository.addFile(metadata)
            }
            publicUri
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- HELPER METHODS FOR TEXT EXTRACTION & DOCX/XLSX/PPTX GENERATION ---

    private fun extractTextFromPdf(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val pdDoc = PDDocument.load(inputStream)
            val stripper = PDFTextStripper()
            val text = stripper.getText(pdDoc)
            pdDoc.close()
            text
        } ?: ""
    }

    private fun saveFileToPublicStorage(context: Context, file: File, fileName: String, mimeType: String): Uri? {
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/Lumiqo")
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Files.getContentUri("external"), contentValues)
        return uri?.also {
            resolver.openOutputStream(it)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            file.delete()
        }
    }

    private fun saveFileToPublicFolder(context: Context, file: File, fileName: String, mimeType: String) {
        saveFileToPublicStorage(context, file, fileName, mimeType)
    }

    // Creates genuine DOCX OOXML ZIP archive
    private fun createDocxZipFile(pages: List<String>, outputFile: File) {
        val zipOut = ZipOutputStream(FileOutputStream(outputFile))
        
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val documentXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:body>""")
            pages.forEachIndexed { pageIdx, pageText ->
                if (pageIdx > 0) {
                    append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
                }
                val lines = pageText.lines()
                lines.forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isNotEmpty()) {
                        val clean = escapeXml(line)
                        val isHeading = line.length < 50 && (line == line.uppercase() || !line.endsWith("."))
                        if (isHeading) {
                            append("<w:p><w:pPr><w:spacing w:before=\"240\" w:after=\"120\"/></w:pPr><w:r><w:rPr><w:b/><w:sz w:val=\"28\"/><w:color w:val=\"1F497D\"/></w:rPr><w:t xml:space=\"preserve\">$clean</w:t></w:r></w:p>")
                        } else {
                            append("<w:p><w:pPr><w:spacing w:after=\"120\"/></w:pPr><w:r><w:rPr><w:sz w:val=\"22\"/></w:rPr><w:t xml:space=\"preserve\">$clean</w:t></w:r></w:p>")
                        }
                    }
                }
            }
            append("</w:body></w:document>")
        }

        writeZipEntry(zipOut, "[Content_Types].xml", contentTypes)
        writeZipEntry(zipOut, "_rels/.rels", rels)
        writeZipEntry(zipOut, "word/document.xml", documentXml)
        
        zipOut.close()
    }

    // Creates genuine XLSX OOXML ZIP archive
    private fun createXlsxZipFile(rows: List<List<String>>, outputFile: File) {
        val zipOut = ZipOutputStream(FileOutputStream(outputFile))

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="Sheet1" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        // Calculate column widths
        val colWidths = mutableMapOf<Int, Int>()
        rows.forEach { row ->
            row.forEachIndexed { cIndex, cellVal ->
                val current = colWidths.getOrDefault(cIndex, 12)
                colWidths[cIndex] = maxOf(current, cellVal.length + 4)
            }
        }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            if (colWidths.isNotEmpty()) {
                append("<cols>")
                colWidths.toSortedMap().forEach { (colIdx, width) ->
                    val colNum = colIdx + 1
                    val w = width.coerceIn(12, 60)
                    append("<col min=\"$colNum\" max=\"$colNum\" width=\"$w\" customWidth=\"1\"/>")
                }
                append("</cols>")
            }
            append("<sheetData>")
            rows.forEachIndexed { rIndex, row ->
                append("<row r=\"${rIndex + 1}\">")
                row.forEachIndexed { cIndex, cellVal ->
                    val colLetter = getExcelColumnName(cIndex)
                    val cellRef = "$colLetter${rIndex + 1}"
                    val isNumber = cellVal.matches("-?\\d+(\\.\\d+)?".toRegex())
                    if (isNumber) {
                        append("<c r=\"$cellRef\"><v>$cellVal</v></c>")
                    } else {
                        val cleanVal = escapeXml(cellVal)
                        append("<c r=\"$cellRef\" t=\"inlineStr\"><is><t xml:space=\"preserve\">$cleanVal</t></is></c>")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        writeZipEntry(zipOut, "[Content_Types].xml", contentTypes)
        writeZipEntry(zipOut, "_rels/.rels", rels)
        writeZipEntry(zipOut, "xl/workbook.xml", workbookXml)
        writeZipEntry(zipOut, "xl/_rels/workbook.xml.rels", wbRels)
        writeZipEntry(zipOut, "xl/worksheets/sheet1.xml", sheetXml)

        zipOut.close()
    }

    // Creates genuine PPTX OOXML ZIP archive with slide images
    private fun createPptxZipFileFromImages(imageFiles: List<File>, outputFile: File) {
        val zipOut = ZipOutputStream(FileOutputStream(outputFile))
        val slideCount = imageFiles.size.coerceAtLeast(1)

        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Default Extension="jpeg" ContentType="image/jpeg"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
            for (i in 1..slideCount) {
                append("\n  <Override PartName=\"/ppt/slides/slide$i.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>")
            }
            append("\n</Types>")
        }

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        val presRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            for (i in 1..slideCount) {
                append("\n  <Relationship Id=\"rId$i\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide\" Target=\"slides/slide$i.xml\"/>")
            }
            append("\n</Relationships>")
        }

        val presentationXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <p:sldMasterIdLst/>
  <p:sldIdLst>""")
            for (i in 1..slideCount) {
                append("\n    <p:sldId id=\"${255 + i}\" r:id=\"rId$i\"/>")
            }
            append("""
  </p:sldIdLst>
  <p:sldSz cx="9144000" cy="6858000"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>""")
        }

        writeZipEntry(zipOut, "[Content_Types].xml", contentTypes)
        writeZipEntry(zipOut, "_rels/.rels", rels)
        writeZipEntry(zipOut, "ppt/_rels/presentation.xml.rels", presRels)
        writeZipEntry(zipOut, "ppt/presentation.xml", presentationXml)

        // Write each slide and its image
        imageFiles.forEachIndexed { index, imgFile ->
            val slideIdx = index + 1
            val slideRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$slideIdx.png"/>
</Relationships>"""

            val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
       xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
       xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:spTree>
      <p:nvGrpSpPr>
        <p:cNvPr id="1" name=""/>
        <p:cNvGrpSpPr/>
        <p:nvPr/>
      </p:nvGrpSpPr>
      <p:grpSpPr>
        <a:xfrm>
          <a:off x="0" y="0"/>
          <a:ext cx="0" cy="0"/>
          <a:chOff x="0" y="0"/>
          <a:chExt cx="0" cy="0"/>
        </a:xfrm>
      </p:grpSpPr>
      <p:pic>
        <p:nvPicPr>
          <p:cNvPr id="2" name="Slide Image $slideIdx"/>
          <p:cNvPicPr>
            <a:picLocks noChangeAspect="1"/>
          </p:cNvPicPr>
          <p:nvPr/>
        </p:nvPicPr>
        <p:blipFill>
          <a:blip r:embed="rId1"/>
          <a:stretch>
            <a:fillRect/>
          </a:stretch>
        </p:blipFill>
        <p:spPr>
          <a:xfrm>
            <a:off x="0" y="0"/>
            <a:ext cx="9144000" cy="6858000"/>
          </a:xfrm>
          <a:prstGeom prst="rect">
            <a:avLst/>
          </a:prstGeom>
        </p:spPr>
      </p:pic>
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr>
    <a:masterClrMapping/>
  </p:clrMapOvr>
</p:sld>"""

            writeZipEntry(zipOut, "ppt/slides/_rels/slide$slideIdx.xml.rels", slideRels)
            writeZipEntry(zipOut, "ppt/slides/slide$slideIdx.xml", slideXml)
            writeZipFileEntry(zipOut, "ppt/media/image$slideIdx.png", imgFile)
        }

        zipOut.close()
    }

    private fun createPptxZipFileFromText(slides: List<String>, outputFile: File) {
        val zipOut = ZipOutputStream(FileOutputStream(outputFile))
        val slideCount = slides.size.coerceAtLeast(1)

        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
            for (i in 1..slideCount) {
                append("\n  <Override PartName=\"/ppt/slides/slide$i.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>")
            }
            append("\n</Types>")
        }

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        val presRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            for (i in 1..slideCount) {
                append("\n  <Relationship Id=\"rId$i\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide\" Target=\"slides/slide$i.xml\"/>")
            }
            append("\n</Relationships>")
        }

        val presentationXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <p:sldMasterIdLst/>
  <p:sldIdLst>""")
            for (i in 1..slideCount) {
                append("\n    <p:sldId id=\"${255 + i}\" r:id=\"rId$i\"/>")
            }
            append("""
  </p:sldIdLst>
  <p:sldSz cx="9144000" cy="6858000"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>""")
        }

        writeZipEntry(zipOut, "[Content_Types].xml", contentTypes)
        writeZipEntry(zipOut, "_rels/.rels", rels)
        writeZipEntry(zipOut, "ppt/_rels/presentation.xml.rels", presRels)
        writeZipEntry(zipOut, "ppt/presentation.xml", presentationXml)

        slides.forEachIndexed { index, slideText ->
            val slideIdx = index + 1
            val lines = slideText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val slideXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
       xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
       xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:spTree>
      <p:nvGrpSpPr>
        <p:cNvPr id="1" name=""/>
        <p:cNvGrpSpPr/>
        <p:nvPr/>
      </p:nvGrpSpPr>
      <p:grpSpPr>
        <a:xfrm>
          <a:off x="0" y="0"/>
          <a:ext cx="0" cy="0"/>
          <a:chOff x="0" y="0"/>
          <a:chExt cx="0" cy="0"/>
        </a:xfrm>
      </p:grpSpPr>
      <p:sp>
        <p:nvSpPr>
          <p:cNvPr id="2" name="Slide Text $slideIdx"/>
          <p:cNvSpPr txBox="1"/>
          <p:nvPr/>
        </p:nvSpPr>
        <p:spPr>
          <a:xfrm>
            <a:off x="457200" y="457200"/>
            <a:ext cx="8229600" cy="5943600"/>
          </a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:noFill/>
        </p:spPr>
        <p:txBody>
          <a:bodyPr wrap="square" rtlCol="0">
            <a:spAutoFit/>
          </a:bodyPr>
          <a:lstStyle/>""")
                if (lines.isEmpty()) {
                    append("<a:p><a:r><a:rPr lang=\"en-US\" sz=\"2000\"/><a:t>Page $slideIdx</a:t></a:r></a:p>")
                } else {
                    lines.forEachIndexed { lineIdx, line ->
                        val clean = escapeXml(line)
                        val isTitle = lineIdx == 0 && lines.size > 1
                        val sz = if (isTitle) "2400" else "1600"
                        val boldAttr = if (isTitle) " b=\"1\"" else ""
                        append("<a:p><a:r><a:rPr lang=\"en-US\" sz=\"$sz\"$boldAttr/><a:t xml:space=\"preserve\">$clean</a:t></a:r></a:p>")
                    }
                }
                append("""
        </p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr>
    <a:masterClrMapping/>
  </p:clrMapOvr>
</p:sld>""")
            }

            writeZipEntry(zipOut, "ppt/slides/slide$slideIdx.xml", slideXml)
        }

        zipOut.close()
    }

    private fun getExcelColumnName(colIndex: Int): String {
        var col = colIndex
        val sb = StringBuilder()
        while (col >= 0) {
            sb.append(('A'.code + (col % 26)).toChar())
            col = (col / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(text: String): String {
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun extractTextPerPage(context: Context, uri: Uri): List<String> {
        val result = mutableListOf<String>()
        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val pdDoc = PDDocument.load(inputStream)
                val totalPages = pdDoc.numberOfPages
                // PDFTextStripper is stateful: a single instance cannot be safely
                // reused across multiple getText() calls with mutated start/end page
                // bounds. Create a fresh stripper per page so each extraction is
                // independent and correct.
                for (page in 1..totalPages) {
                    val stripper = PDFTextStripper()
                    stripper.startPage = page
                    stripper.endPage = page
                    val text = stripper.getText(pdDoc)
                    result.add(text.trim())
                }
                pdDoc.close()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return if (result.isEmpty()) listOf("No text extracted from document") else result
    }

    private fun writeZipFileEntry(zipOut: ZipOutputStream, entryName: String, file: File) {
        zipOut.putNextEntry(ZipEntry(entryName))
        file.inputStream().use { input -> input.copyTo(zipOut) }
        zipOut.closeEntry()
    }

    private fun writeZipEntry(zipOut: ZipOutputStream, entryName: String, content: String) {
        zipOut.putNextEntry(ZipEntry(entryName))
        zipOut.write(content.toByteArray(Charsets.UTF_8))
        zipOut.closeEntry()
    }
}
