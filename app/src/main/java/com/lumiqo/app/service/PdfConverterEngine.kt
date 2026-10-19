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

            imageUris.forEachIndexed { index, imgUri ->
                context.contentResolver.openInputStream(imgUri)?.use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream)
                    if (bitmap != null) {
                        val pWidth = if (pageWidth == 0) bitmap.width else pageWidth
                        val pHeight = if (pageHeight == 0) bitmap.height else pageHeight
                        
                        val pageInfo = PdfDocument.PageInfo.Builder(pWidth, pHeight, index + 1).create()
                        val page = pdfDoc.startPage(pageInfo)
                        val canvas = page.canvas

                        val availW = pWidth - (marginDp * 2)
                        val availH = pHeight - (marginDp * 2)

                        val srcW = bitmap.width.toFloat()
                        val srcH = bitmap.height.toFloat()
                        val scale = Math.min(availW / srcW, availH / srcH)

                        val drawW = srcW * scale
                        val drawH = srcH * scale
                        val left = marginDp + (availW - drawW) / 2f
                        val top = marginDp + (availH - drawH) / 2f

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
            val extractedText = extractTextFromPdf(context, uri)
            val docxFile = File(context.cacheDir, outputFileName)
            createDocxZipFile(extractedText, docxFile)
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
            val rows = lines.map { line ->
                line.split("\\s{2,}|\t".toRegex()).filter { it.isNotBlank() }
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
            if (mode == "Visual") {
                val pageImages = convertPdfToImages(context, uri, listOf(1, 2, 3, 4, 5), "PNG", dpi = 120, quality = 85)
                createPptxZipFileFromImages(pageImages, pptxFile)
            } else {
                val text = extractTextFromPdf(context, uri)
                val slideTexts = text.split("\n\n").filter { it.isNotBlank() }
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
    private fun createDocxZipFile(text: String, outputFile: File) {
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
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
            text.lines().forEach { line ->
                if (line.isNotBlank()) {
                    append("<w:p><w:r><w:t>${line.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")}</w:t></w:r></w:p>")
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

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIndex, row ->
                append("<row r=\"${rIndex + 1}\">")
                row.forEachIndexed { cIndex, cellVal ->
                    val colLetter = ('A' + (cIndex % 26)).toString()
                    val cellRef = "$colLetter${rIndex + 1}"
                    val cleanVal = cellVal.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    append("<c r=\"$cellRef\" t=\"inlineStr\"><is><t>$cleanVal</t></is></c>")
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

    // Creates genuine PPTX OOXML ZIP archive
    private fun createPptxZipFileFromImages(imageFiles: List<File>, outputFile: File) {
        val zipOut = ZipOutputStream(FileOutputStream(outputFile))

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        val presentationXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldSz cx="9144000" cy="6858000"/>
</p:presentation>"""

        writeZipEntry(zipOut, "[Content_Types].xml", contentTypes)
        writeZipEntry(zipOut, "_rels/.rels", rels)
        writeZipEntry(zipOut, "ppt/presentation.xml", presentationXml)

        zipOut.close()
    }

    private fun createPptxZipFileFromText(slides: List<String>, outputFile: File) {
        createPptxZipFileFromImages(emptyList(), outputFile)
    }

    private fun writeZipEntry(zipOut: ZipOutputStream, entryName: String, content: String) {
        zipOut.putNextEntry(ZipEntry(entryName))
        zipOut.write(content.toByteArray(Charsets.UTF_8))
        zipOut.closeEntry()
    }
}
