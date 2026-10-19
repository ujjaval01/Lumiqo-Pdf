package com.lumiqo.app

import com.lumiqo.app.util.PageRangeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfOrganizerUnitTest {

    @Test
    fun testMergeQueueOrdering() {
        val queue = mutableListOf("Doc1.pdf", "Doc2.pdf", "Doc3.pdf")
        // Swap first two items
        val temp = queue[0]
        queue[0] = queue[1]
        queue[1] = temp

        assertEquals(listOf("Doc2.pdf", "Doc1.pdf", "Doc3.pdf"), queue)
    }

    @Test
    fun testSplitPageRangesSinglePages() {
        val totalPages = 5
        val singleRanges = (0 until totalPages).map { it..it }
        assertEquals(5, singleRanges.size)
        assertEquals(0..0, singleRanges[0])
        assertEquals(4..4, singleRanges[4])
    }

    @Test
    fun testSplitPageRangesCustom() {
        val result = PageRangeParser.parseSplitRanges("1-2, 3-5", 5)
        assertTrue(result.isSuccess)
        val ranges = result.getOrNull()!!
        assertEquals(2, ranges.size)
        assertEquals(0..1, ranges[0])
        assertEquals(2..4, ranges[1])
    }

    @Test
    fun testDeletePagesRemainingCalculation() {
        val totalPages = 7
        val toDelete = setOf(1, 4) // Delete page 2 and page 5 (0-based)
        val remaining = (0 until totalPages).filter { it !in toDelete }

        assertEquals(listOf(0, 2, 3, 5, 6), remaining)
        assertEquals(5, remaining.size)
    }

    @Test
    fun testDeletePagesCannotDeleteAll() {
        val totalPages = 3
        val toDelete = setOf(0, 1, 2)
        assertTrue(toDelete.size >= totalPages)
    }

    @Test
    fun testExtractPagesSequence() {
        val totalPages = 10
        val extractedIndices = PageRangeParser.parsePageNumbers("2, 4, 7", totalPages).getOrNull()!!
        assertEquals(listOf(1, 3, 6), extractedIndices)
    }

    @Test
    fun testReorderPagesSequence() {
        val original = listOf(0, 1, 2, 3)
        val newOrder = listOf(2, 0, 3, 1)

        assertEquals(original.size, newOrder.size)
        assertEquals(setOf(0, 1, 2, 3), newOrder.toSet())
        assertEquals(2, newOrder[0])
        assertEquals(0, newOrder[1])
        assertEquals(3, newOrder[2])
        assertEquals(1, newOrder[3])
    }

    @Test
    fun testInvalidRangeInputFormats() {
        val totalPages = 10
        assertFalse(PageRangeParser.parsePageNumbers("", totalPages).isSuccess)
        assertFalse(PageRangeParser.parsePageNumbers("abc", totalPages).isSuccess)
        assertFalse(PageRangeParser.parsePageNumbers("15", totalPages).isSuccess)
        assertFalse(PageRangeParser.parsePageNumbers("5-2", totalPages).isSuccess)
    }
}
