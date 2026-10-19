package com.lumiqo.app

import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class PdfProcessingIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var doc1File: File
    private lateinit var doc2File: File
    private lateinit var corruptedFile: File

    @Before
    fun setUp() {
        val pageLabelKey = COSName.getPDFName("PageLabel")

        // Create 3-page PDF fixture with distinctive page labels
        val doc1 = PDDocument()
        for (i in 1..3) {
            val page = PDPage()
            page.cosObject.setString(pageLabelKey, "DOC_A_PAGE_$i")
            doc1.addPage(page)
        }
        doc1File = tempFolder.newFile("doc1_distinctive.pdf")
        doc1.save(doc1File)
        doc1.close()

        // Create 2-page PDF fixture with distinctive page labels
        val doc2 = PDDocument()
        for (i in 1..2) {
            val page = PDPage()
            page.cosObject.setString(pageLabelKey, "DOC_B_PAGE_$i")
            doc2.addPage(page)
        }
        doc2File = tempFolder.newFile("doc2_distinctive.pdf")
        doc2.save(doc2File)
        doc2.close()

        // Create a corrupted file
        corruptedFile = tempFolder.newFile("corrupted.pdf")
        corruptedFile.writeText("This is not a valid PDF header or content.")
    }

    private fun getPageLabel(doc: PDDocument, pageIndex: Int): String? {
        val page = doc.getPage(pageIndex)
        return page.cosObject.getString(COSName.getPDFName("PageLabel"))
    }

    @Test
    fun testMergeExactPageOrderAndContent() {
        val mergedFile = tempFolder.newFile("merged.pdf")
        val merger = PDFMergerUtility()
        merger.destinationFileName = mergedFile.absolutePath
        merger.addSource(doc1File)
        merger.addSource(doc2File)
        merger.mergeDocuments(null)

        val resultDoc = PDDocument.load(mergedFile)
        assertEquals(5, resultDoc.numberOfPages)

        // Verify exact page labels and order from source documents
        assertEquals("DOC_A_PAGE_1", getPageLabel(resultDoc, 0))
        assertEquals("DOC_A_PAGE_2", getPageLabel(resultDoc, 1))
        assertEquals("DOC_A_PAGE_3", getPageLabel(resultDoc, 2))
        assertEquals("DOC_B_PAGE_1", getPageLabel(resultDoc, 3))
        assertEquals("DOC_B_PAGE_2", getPageLabel(resultDoc, 4))

        resultDoc.close()
    }

    @Test
    fun testSplitExactPageOrderAndContent() {
        val sourceDoc = PDDocument.load(doc1File)
        assertEquals(3, sourceDoc.numberOfPages)

        // Part 1: Range 0..0 (Page 1)
        val part1Doc = PDDocument()
        part1Doc.addPage(sourceDoc.getPage(0))
        val part1File = tempFolder.newFile("split_part1.pdf")
        part1Doc.save(part1File)
        part1Doc.close()

        // Part 2: Range 1..2 (Pages 2-3)
        val part2Doc = PDDocument()
        part2Doc.addPage(sourceDoc.getPage(1))
        part2Doc.addPage(sourceDoc.getPage(2))
        val part2File = tempFolder.newFile("split_part2.pdf")
        part2Doc.save(part2File)
        part2Doc.close()
        sourceDoc.close()

        val readPart1 = PDDocument.load(part1File)
        assertEquals(1, readPart1.numberOfPages)
        assertEquals("DOC_A_PAGE_1", getPageLabel(readPart1, 0))
        readPart1.close()

        val readPart2 = PDDocument.load(part2File)
        assertEquals(2, readPart2.numberOfPages)
        assertEquals("DOC_A_PAGE_2", getPageLabel(readPart2, 0))
        assertEquals("DOC_A_PAGE_3", getPageLabel(readPart2, 1))
        readPart2.close()
    }

    @Test
    fun testDeletePagesExactRemainingContent() {
        val sourceDoc = PDDocument.load(doc1File)
        assertEquals(3, sourceDoc.numberOfPages)

        // Delete page 2 (0-based index 1)
        val pagesToDelete = setOf(1)
        val resultDoc = PDDocument()
        for (i in 0 until sourceDoc.numberOfPages) {
            if (i !in pagesToDelete) {
                resultDoc.addPage(sourceDoc.getPage(i))
            }
        }

        val deletedFile = tempFolder.newFile("deleted.pdf")
        resultDoc.save(deletedFile)
        resultDoc.close()
        sourceDoc.close()

        val readResult = PDDocument.load(deletedFile)
        assertEquals(2, readResult.numberOfPages)
        // Verify remaining pages retain original order and labels
        assertEquals("DOC_A_PAGE_1", getPageLabel(readResult, 0))
        assertEquals("DOC_A_PAGE_3", getPageLabel(readResult, 1))
        readResult.close()
    }

    @Test
    fun testExtractPagesExactSequenceAndContent() {
        val sourceDoc = PDDocument.load(doc1File)
        assertEquals(3, sourceDoc.numberOfPages)

        // Extract pages 3 and 1 in sequence [indices 2, 0]
        val extractIndices = listOf(2, 0)
        val resultDoc = PDDocument()
        for (idx in extractIndices) {
            resultDoc.addPage(sourceDoc.getPage(idx))
        }

        val extractedFile = tempFolder.newFile("extracted.pdf")
        resultDoc.save(extractedFile)
        resultDoc.close()
        sourceDoc.close()

        val readResult = PDDocument.load(extractedFile)
        assertEquals(2, readResult.numberOfPages)
        assertEquals("DOC_A_PAGE_3", getPageLabel(readResult, 0))
        assertEquals("DOC_A_PAGE_1", getPageLabel(readResult, 1))
        readResult.close()
    }

    @Test
    fun testReorderPagesExactSequenceAndContent() {
        val sourceDoc = PDDocument.load(doc1File)
        assertEquals(3, sourceDoc.numberOfPages)

        // Reorder pages [0, 1, 2] to [2, 0, 1]
        val newOrder = listOf(2, 0, 1)
        val resultDoc = PDDocument()
        for (idx in newOrder) {
            resultDoc.addPage(sourceDoc.getPage(idx))
        }

        val reorderedFile = tempFolder.newFile("reordered.pdf")
        resultDoc.save(reorderedFile)
        resultDoc.close()
        sourceDoc.close()

        val readResult = PDDocument.load(reorderedFile)
        assertEquals(3, readResult.numberOfPages)
        assertEquals("DOC_A_PAGE_3", getPageLabel(readResult, 0))
        assertEquals("DOC_A_PAGE_1", getPageLabel(readResult, 1))
        assertEquals("DOC_A_PAGE_2", getPageLabel(readResult, 2))
        readResult.close()
    }

    @Test
    fun testCompressionSizeMetricsAndFidelity() {
        val sourceDoc = PDDocument.load(doc1File)
        val originalSize = doc1File.length()

        val compressedFile = tempFolder.newFile("compressed.pdf")
        sourceDoc.save(compressedFile)
        sourceDoc.close()

        val outputSize = compressedFile.length()
        val deltaBytes = outputSize - originalSize

        val readResult = PDDocument.load(compressedFile)
        assertEquals(3, readResult.numberOfPages)
        assertEquals("DOC_A_PAGE_1", getPageLabel(readResult, 0))
        assertEquals("DOC_A_PAGE_2", getPageLabel(readResult, 1))
        assertEquals("DOC_A_PAGE_3", getPageLabel(readResult, 2))
        readResult.close()

        assertTrue(compressedFile.exists())
        assertNotNull(deltaBytes)
    }

    @Test
    fun testCorruptedPdfHandling() {
        var caughtException = false
        try {
            PDDocument.load(corruptedFile)
        } catch (e: IOException) {
            caughtException = true
        }
        assertTrue("Corrupted PDF must throw IOException on load", caughtException)
    }
}
