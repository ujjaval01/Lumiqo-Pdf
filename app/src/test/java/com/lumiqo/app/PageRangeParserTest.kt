package com.lumiqo.app

import com.lumiqo.app.util.PageRangeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageRangeParserTest {

    @Test
    fun testParsePageNumbersValid() {
        val result = PageRangeParser.parsePageNumbers("1, 3, 5-7, 10", 10)
        assertTrue(result.isSuccess)
        val pages = result.getOrNull()!!
        assertEquals(listOf(0, 2, 4, 5, 6, 9), pages)
    }

    @Test
    fun testParsePageNumbersOutOfBounds() {
        val result = PageRangeParser.parsePageNumbers("1, 12", 10)
        assertTrue(result.isFailure)
        assertEquals("Page 12 is out of bounds (document has 10 pages).", result.exceptionOrNull()?.message)
    }

    @Test
    fun testParsePageNumbersInvalidRangeOrder() {
        val result = PageRangeParser.parsePageNumbers("5-3", 10)
        assertTrue(result.isFailure)
        assertEquals("Range start (5) cannot be greater than end (3).", result.exceptionOrNull()?.message)
    }

    @Test
    fun testParseSplitRangesValid() {
        val result = PageRangeParser.parseSplitRanges("1-3, 4-6, 7-10", 10)
        assertTrue(result.isSuccess)
        val ranges = result.getOrNull()!!
        assertEquals(3, ranges.size)
        assertEquals(0..2, ranges[0])
        assertEquals(3..5, ranges[1])
        assertEquals(6..9, ranges[2])
    }

    @Test
    fun testParseSplitRangesOverlapping() {
        val result = PageRangeParser.parseSplitRanges("1-5, 4-7", 10)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Overlapping range detected") == true)
    }
}
