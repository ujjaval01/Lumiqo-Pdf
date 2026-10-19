package com.lumiqo.app.util

object PageRangeParser {

    /**
     * Parses a string of page numbers or ranges (e.g., "1, 3, 5-8, 10") into a unique,
     * sorted list of 0-based page indices.
     */
    fun parsePageNumbers(input: String, totalPages: Int): Result<List<Int>> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Page input cannot be empty."))
        }
        if (totalPages < 1) {
            return Result.failure(IllegalArgumentException("Total pages must be at least 1."))
        }

        val parts = trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid page input format."))
        }

        val resultIndices = mutableSetOf<Int>()

        for (part in parts) {
            if (part.contains("-")) {
                val rangeBounds = part.split("-").map { it.trim() }
                if (rangeBounds.size != 2) {
                    return Result.failure(IllegalArgumentException("Invalid range format: '$part'. Use 'start-end' (e.g., 1-5)."))
                }
                val start = rangeBounds[0].toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid start page number in '$part'."))
                val end = rangeBounds[1].toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid end page number in '$part'."))

                if (start < 1 || end < 1) {
                    return Result.failure(IllegalArgumentException("Page numbers must be 1 or greater."))
                }
                if (start > totalPages || end > totalPages) {
                    return Result.failure(IllegalArgumentException("Page numbers cannot exceed total pages ($totalPages)."))
                }
                if (start > end) {
                    return Result.failure(IllegalArgumentException("Range start ($start) cannot be greater than end ($end)."))
                }

                for (p in start..end) {
                    resultIndices.add(p - 1)
                }
            } else {
                val page = part.toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid page number: '$part'."))
                if (page < 1) {
                    return Result.failure(IllegalArgumentException("Page numbers must be 1 or greater."))
                }
                if (page > totalPages) {
                    return Result.failure(IllegalArgumentException("Page $page is out of bounds (document has $totalPages pages)."))
                }
                resultIndices.add(page - 1)
            }
        }

        return Result.success(resultIndices.sorted())
    }

    /**
     * Parses a string of custom ranges for splitting a PDF (e.g., "1-3, 4-6, 7-10")
     * into a list of 0-based IntRanges.
     */
    fun parseSplitRanges(input: String, totalPages: Int): Result<List<IntRange>> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Split range input cannot be empty."))
        }
        if (totalPages < 1) {
            return Result.failure(IllegalArgumentException("Total pages must be at least 1."))
        }

        val parts = trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid range format."))
        }

        val ranges = mutableListOf<IntRange>()
        val coveredPages = mutableSetOf<Int>()

        for (part in parts) {
            if (part.contains("-")) {
                val rangeBounds = part.split("-").map { it.trim() }
                if (rangeBounds.size != 2) {
                    return Result.failure(IllegalArgumentException("Invalid range format: '$part'. Use 'start-end'."))
                }
                val start = rangeBounds[0].toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid start page number in '$part'."))
                val end = rangeBounds[1].toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid end page number in '$part'."))

                if (start < 1 || end < 1) {
                    return Result.failure(IllegalArgumentException("Page numbers must be 1 or greater."))
                }
                if (start > totalPages || end > totalPages) {
                    return Result.failure(IllegalArgumentException("Page numbers cannot exceed total pages ($totalPages)."))
                }
                if (start > end) {
                    return Result.failure(IllegalArgumentException("Range start ($start) cannot be greater than end ($end)."))
                }

                for (p in start..end) {
                    if (coveredPages.contains(p)) {
                        return Result.failure(IllegalArgumentException("Overlapping range detected for page $p."))
                    }
                    coveredPages.add(p)
                }

                ranges.add((start - 1)..(end - 1))
            } else {
                val page = part.toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid page number: '$part'."))
                if (page < 1 || page > totalPages) {
                    return Result.failure(IllegalArgumentException("Page $page is out of bounds (document has $totalPages pages)."))
                }
                if (coveredPages.contains(page)) {
                    return Result.failure(IllegalArgumentException("Overlapping range detected for page $page."))
                }
                coveredPages.add(page)
                ranges.add((page - 1)..(page - 1))
            }
        }

        return Result.success(ranges)
    }
}
