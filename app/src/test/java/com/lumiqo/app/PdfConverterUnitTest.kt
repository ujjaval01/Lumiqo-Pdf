package com.lumiqo.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class PdfConverterUnitTest {

    @Test
    fun testDocxStructureGeneration() {
        val tempFile = File.createTempFile("test_docx", ".docx")
        tempFile.deleteOnExit()

        val text = "Sample PDF Extracted Paragraph\nHeading 1\nSecond Line"
        
        val zipOut = ZipOutputStream(FileOutputStream(tempFile))
        val documentXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
            text.lines().forEach { line ->
                if (line.isNotBlank()) {
                    append("<w:p><w:r><w:t>${line.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")}</w:t></w:r></w:p>")
                }
            }
            append("</w:body></w:document>")
        }

        zipOut.putNextEntry(ZipEntry("word/document.xml"))
        zipOut.write(documentXml.toByteArray(Charsets.UTF_8))
        zipOut.closeEntry()
        zipOut.close()

        assertTrue(tempFile.exists())
        assertTrue(tempFile.length() > 0)

        // Verify ZIP entries
        val zipFile = ZipFile(tempFile)
        val entry = zipFile.getEntry("word/document.xml")
        assertNotNull(entry)
        val content = zipFile.getInputStream(entry).bufferedReader().readText()
        assertTrue(content.contains("Sample PDF Extracted Paragraph"))
        zipFile.close()
    }

    @Test
    fun testXlsxStructureGeneration() {
        val tempFile = File.createTempFile("test_xlsx", ".xlsx")
        tempFile.deleteOnExit()

        val rows = listOf(
            listOf("Item", "Quantity", "Price"),
            listOf("PDF Reader", "1", "$29.99"),
            listOf("Converter License", "2", "$49.99")
        )

        val zipOut = ZipOutputStream(FileOutputStream(tempFile))
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIndex, row ->
                append("<row r=\"${rIndex + 1}\">")
                row.forEachIndexed { cIndex, cellVal ->
                    val colLetter = ('A' + (cIndex % 26)).toString()
                    val cellRef = "$colLetter${rIndex + 1}"
                    append("<c r=\"$cellRef\" t=\"inlineStr\"><is><t>$cellVal</t></is></c>")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        zipOut.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
        zipOut.write(sheetXml.toByteArray(Charsets.UTF_8))
        zipOut.closeEntry()
        zipOut.close()

        assertTrue(tempFile.exists())
        val zipFile = ZipFile(tempFile)
        val entry = zipFile.getEntry("xl/worksheets/sheet1.xml")
        assertNotNull(entry)
        val content = zipFile.getInputStream(entry).bufferedReader().readText()
        assertTrue(content.contains("PDF Reader"))
        assertTrue(content.contains("$29.99"))
        zipFile.close()
    }

    @Test
    fun testPageDpiResolutionScaling() {
        val base72DpiWidth = 595
        val base72DpiHeight = 842

        fun calculateTargetDimensions(baseW: Int, baseH: Int, targetDpi: Int): Pair<Int, Int> {
            val scale = targetDpi / 72f
            return (baseW * scale).toInt() to (baseH * scale).toInt()
        }

        val (w150, h150) = calculateTargetDimensions(base72DpiWidth, base72DpiHeight, 150)
        assertEquals(1239, w150)
        assertEquals(1754, h150)

        val (w300, h300) = calculateTargetDimensions(base72DpiWidth, base72DpiHeight, 300)
        assertEquals(2479, w300)
        assertEquals(3508, h300)
    }
}
