package com.rounik.voicecontrol.accessibility

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class MatchSource(val priority: Int, val label: String) {
    ACCESSIBILITY_TEXT(3, "Accessibility text"),
    CONTENT_DESCRIPTION(2, "Content description"),
    OCR(1, "Offline OCR")
}

data class SimpleBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Int get() = left + width / 2
    val centerY: Int get() = top + height / 2
    val area: Long get() = width.toLong() * height.toLong()
    val isValid: Boolean get() = width > 2 && height > 2

    fun iou(other: SimpleBounds): Float {
        val interLeft = max(left, other.left)
        val interTop = max(top, other.top)
        val interRight = min(right, other.right)
        val interBottom = min(bottom, other.bottom)
        if (interRight <= interLeft || interBottom <= interTop) return 0f
        val interArea = (interRight - interLeft).toFloat() * (interBottom - interTop).toFloat()
        val unionArea = (area + other.area).toFloat() - interArea
        if (unionArea <= 0f) return 0f
        return interArea / unionArea
    }

    fun centerDistanceTo(other: SimpleBounds): Int {
        val dx = abs(centerX - other.centerX)
        val dy = abs(centerY - other.centerY)
        return max(dx, dy)
    }
}

data class ScreenTextMatch(
    val label: String,
    val bounds: SimpleBounds,
    val clickBounds: SimpleBounds,
    val source: MatchSource,
    val textMatchQuality: Int,
    val isDirectlyClickable: Boolean,
    val viewId: String? = null,
    val packageName: String? = null
)

object MatchOrdering {

    fun normalizeForSearch(text: String): String =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Returns match quality score:
     * 4 = exact normalized match
     * 3 = space-collapsed exact match (e.g. "you tube" matches "YouTube")
     * 2 = whole-word / token phrase match
     * 1 = substring or close fuzzy token match (e.g. "ronnie" matches "Roni")
     * 0 = no match
     */
    fun scoreTextMatch(candidateRaw: String, queryRaw: String): Int {
        val candidate = normalizeForSearch(candidateRaw)
        val query = normalizeForSearch(queryRaw)
        if (candidate.isBlank() || query.isBlank()) return 0
        if (candidate == query) return 4

        val collapsedCandidate = candidate.replace(" ", "")
        val collapsedQuery = query.replace(" ", "")
        if (collapsedCandidate == collapsedQuery) return 3

        val paddedCandidate = " $candidate "
        val paddedQuery = " $query "
        if (paddedCandidate.contains(paddedQuery)) return 2
        if (candidate.contains(query) || collapsedCandidate.contains(collapsedQuery)) return 1

        // Fuzzy token similarity for minor ASR spelling differences ("ronnie" vs "roni")
        if (collapsedQuery.length >= 4) {
            val candidateTokens = candidate.split(" ").filter { it.length >= 3 }
            for (token in candidateTokens) {
                val maxDist = if (max(token.length, collapsedQuery.length) <= 5) 1 else 2
                if (abs(token.length - collapsedQuery.length) <= maxDist) {
                    if (levenshtein(token, collapsedQuery) <= maxDist) {
                        return 1
                    }
                }
            }
        }
        return 0
    }

    /**
     * Deduplicates overlapping matches (keeping higher-priority accessibility matches over OCR)
     * and orders results deterministically top-to-bottom, then left-to-right within each row band.
     */
    fun mergeAndSort(
        candidates: List<ScreenTextMatch>,
        rowTolerancePx: Int = 48,
        overlapIouThreshold: Float = 0.45f,
        centerMergeDistancePx: Int = 36
    ): List<ScreenTextMatch> {
        val prioritized = candidates
            .filter { it.bounds.isValid }
            .sortedWith(
                compareByDescending<ScreenTextMatch> { it.source.priority }
                    .thenByDescending { it.textMatchQuality }
                    .thenByDescending { it.isDirectlyClickable }
                    .thenBy { it.bounds.area }
            )

        val kept = mutableListOf<ScreenTextMatch>()
        for (candidate in prioritized) {
            val isDuplicate = kept.any { existing ->
                existing.bounds.iou(candidate.bounds) >= overlapIouThreshold ||
                    existing.clickBounds.iou(candidate.clickBounds) >= 0.7f ||
                    existing.bounds.centerDistanceTo(candidate.bounds) <= centerMergeDistancePx
            }
            if (!isDuplicate) {
                kept.add(candidate)
            }
        }

        val safeTolerance = rowTolerancePx.coerceAtLeast(1)
        return kept.sortedWith(
            Comparator { a, b ->
                val yDiff = a.bounds.top - b.bounds.top
                if (abs(yDiff) > safeTolerance) {
                    yDiff
                } else {
                    val xDiff = a.bounds.left - b.bounds.left
                    if (xDiff != 0) xDiff else yDiff
                }
            }
        )
    }

    /**
     * Re-validates a previously selected match against freshly scanned matches
     * so stale screen coordinates are never clicked.
     */
    fun findRevalidatedMatch(
        previous: ScreenTextMatch,
        freshMatches: List<ScreenTextMatch>,
        maxDriftPx: Int = 90
    ): ScreenTextMatch? {
        if (freshMatches.isEmpty()) return null
        val prevLabel = normalizeForSearch(previous.label)
        return freshMatches
            .filter { match ->
                val sameLabel = normalizeForSearch(match.label) == prevLabel ||
                    scoreTextMatch(match.label, previous.label) > 0
                sameLabel && match.bounds.centerDistanceTo(previous.bounds) <= maxDriftPx
            }
            .minByOrNull { it.bounds.centerDistanceTo(previous.bounds) }
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
