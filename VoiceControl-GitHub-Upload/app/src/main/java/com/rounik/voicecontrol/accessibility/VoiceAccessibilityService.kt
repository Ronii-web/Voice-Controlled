package com.rounik.voicecontrol.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.rounik.voicecontrol.data.AppSettings
import com.rounik.voicecontrol.state.DuplicateSelectionSummary
import com.rounik.voicecontrol.state.VoiceControlRuntime
import com.rounik.voicecontrol.system.ActionOutcome
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class VoiceAccessibilityService : AccessibilityService() {

    private data class SelectionSession(
        val query: String,
        val matches: List<ScreenTextMatch>,
        val selectedIndex: Int,
        val activePackage: String?
    )

    private lateinit var ocrEngine: OfflineOcrEngine
    private lateinit var highlightOverlay: SelectionHighlightOverlay
    private var selectionSession: SelectionSession? = null
    private var currentForegroundPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        ocrEngine = OfflineOcrEngine()
        highlightOverlay = SelectionHighlightOverlay(this)
        VoiceControlRuntime.update {
            it.copy(
                accessibilityConnected = true,
                statusMessage = if (it.isListening) it.statusMessage else "Accessibility connected"
            )
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val newPkg = event.packageName?.toString()
            if (!newPkg.isNullOrBlank() && newPkg != currentForegroundPackage) {
                currentForegroundPackage = newPkg
                val session = selectionSession
                if (session != null && session.activePackage != null && session.activePackage != newPkg) {
                    clearSelection("Screen changed; previous selection cleared")
                }
            }
        }
    }

    override fun onInterrupt() {
        clearSelection(null)
    }

    override fun onDestroy() {
        clearSelection(null)
        if (::ocrEngine.isInitialized) {
            ocrEngine.close()
        }
        if (instance === this) {
            instance = null
        }
        VoiceControlRuntime.update {
            it.copy(accessibilityConnected = false)
        }
        super.onDestroy()
    }

    fun performHome(): ActionOutcome =
        if (performGlobalAction(GLOBAL_ACTION_HOME)) {
            clearSelection(null)
            ActionOutcome(true, "Returned to Home screen")
        } else {
            ActionOutcome(false, "Could not perform Home action")
        }

    fun performBack(): ActionOutcome =
        if (performGlobalAction(GLOBAL_ACTION_BACK)) {
            clearSelection(null)
            ActionOutcome(true, "Navigated back")
        } else {
            ActionOutcome(false, "Could not perform Back action")
        }

    fun performRecents(): ActionOutcome =
        if (performGlobalAction(GLOBAL_ACTION_RECENTS)) {
            clearSelection(null)
            ActionOutcome(true, "Opened Recent Apps")
        } else {
            ActionOutcome(false, "Could not open Recent Apps")
        }

    fun performNotifications(): ActionOutcome =
        if (performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)) {
            ActionOutcome(true, "Opened Notifications")
        } else {
            ActionOutcome(false, "Could not open Notifications")
        }

    fun performQuickSettings(): ActionOutcome =
        if (performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)) {
            ActionOutcome(true, "Opened Quick Settings")
        } else {
            ActionOutcome(false, "Could not open Quick Settings")
        }

    fun performLockScreen(): ActionOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return ActionOutcome(false, "Lock screen requires Android 9 or newer")
        }
        return if (performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)) {
            clearSelection(null)
            ActionOutcome(true, "Screen locked")
        } else {
            ActionOutcome(false, "Could not lock screen")
        }
    }

    suspend fun performSwipe(direction: SwipeDirection, settings: AppSettings): ActionOutcome {
        clearSelection(null)
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()
        val distanceRatio = settings.swipeDistancePercent.coerceIn(0.25f, 0.85f)
        val durationMs = settings.swipeDurationMs.coerceIn(120L, 900L)

        val halfX = (w * distanceRatio) / 2f
        val halfY = (h * distanceRatio) / 2f
        val cx = w / 2f
        val cy = h / 2f

        val (startX, startY, endX, endY) = when (direction) {
            SwipeDirection.LEFT -> Quad(cx + halfX, cy, cx - halfX, cy)
            SwipeDirection.RIGHT -> Quad(cx - halfX, cy, cx + halfX, cy)
            // Scroll down = reveal content below = drag finger upward
            SwipeDirection.SCROLL_DOWN -> Quad(cx, cy + halfY, cx, cy - halfY)
            // Scroll up = reveal content above = drag finger downward
            SwipeDirection.SCROLL_UP -> Quad(cx, cy - halfY, cx, cy + halfY)
        }

        val path = Path().apply {
            moveTo(startX.coerceIn(20f, w - 20f), startY.coerceIn(40f, h - 40f))
            lineTo(endX.coerceIn(20f, w - 20f), endY.coerceIn(40f, h - 40f))
        }
        val completed = dispatchStroke(path, durationMs)
        return if (completed) {
            ActionOutcome(true, direction.successMessage)
        } else {
            ActionOutcome(false, "${direction.label} gesture was cancelled")
        }
    }

    suspend fun searchAndInteract(
        targetQuery: String,
        settings: AppSettings
    ): ActionOutcome {
        val matches = scanScreenForText(targetQuery, settings.ocrFallbackEnabled)
        if (matches.isEmpty()) {
            clearSelection(null)
            return ActionOutcome(false, "Target '$targetQuery' not found")
        }

        if (matches.size == 1) {
            clearSelection(null)
            return revalidateAndActivate(targetQuery, matches.first(), settings)
        }

        val session = SelectionSession(
            query = targetQuery,
            matches = matches,
            selectedIndex = 0,
            activePackage = currentForegroundPackage ?: rootInActiveWindow?.packageName?.toString()
        )
        selectionSession = session
        publishSelection(session, settings)
        return ActionOutcome(
            succeeded = true,
            message = "Found ${matches.size} matches for $targetQuery. Selected 1 of ${matches.size}. Say next, previous, or click.",
            enteredSelectionMode = true
        )
    }

    fun selectNext(settings: AppSettings): ActionOutcome {
        val session = selectionSession
            ?: return ActionOutcome(false, "No duplicate matches are currently selected")
        val nextIndex = (session.selectedIndex + 1) % session.matches.size
        val updated = session.copy(selectedIndex = nextIndex)
        selectionSession = updated
        publishSelection(updated, settings)
        val item = updated.matches[nextIndex]
        return ActionOutcome(
            succeeded = true,
            message = "Selected ${nextIndex + 1} of ${updated.matches.size}: ${item.label}"
        )
    }

    fun selectPrevious(settings: AppSettings): ActionOutcome {
        val session = selectionSession
            ?: return ActionOutcome(false, "No duplicate matches are currently selected")
        val prevIndex = if (session.selectedIndex == 0) {
            session.matches.lastIndex
        } else {
            session.selectedIndex - 1
        }
        val updated = session.copy(selectedIndex = prevIndex)
        selectionSession = updated
        publishSelection(updated, settings)
        val item = updated.matches[prevIndex]
        return ActionOutcome(
            succeeded = true,
            message = "Selected ${prevIndex + 1} of ${updated.matches.size}: ${item.label}"
        )
    }

    suspend fun confirmSelectedMatch(settings: AppSettings): ActionOutcome {
        val session = selectionSession
            ?: return ActionOutcome(false, "No match is currently selected")
        val chosen = session.matches.getOrNull(session.selectedIndex)
            ?: return ActionOutcome(false, "Selection is no longer valid")

        clearSelection(null)
        return revalidateAndActivate(session.query, chosen, settings)
    }

    fun clearSelection(statusNote: String? = "Selection cleared"): ActionOutcome {
        selectionSession = null
        if (::highlightOverlay.isInitialized) {
            highlightOverlay.dismiss()
        }
        VoiceControlRuntime.update {
            it.copy(
                selection = null,
                statusMessage = statusNote ?: it.statusMessage
            )
        }
        return ActionOutcome(true, statusNote ?: "Selection cleared")
    }

    fun isInSelectionMode(): Boolean = selectionSession != null

    /**
     * Re-scans the screen immediately before clicking so stale coordinates are never used.
     */
    private suspend fun revalidateAndActivate(
        query: String,
        targetMatch: ScreenTextMatch,
        settings: AppSettings
    ): ActionOutcome {
        val freshMatches = scanScreenForText(
            query = query,
            allowOcrFallback = settings.ocrFallbackEnabled || targetMatch.source == MatchSource.OCR
        )
        val verified = MatchOrdering.findRevalidatedMatch(targetMatch, freshMatches)
            ?: return ActionOutcome(
                false,
                "Screen changed and '$query' is no longer at that location"
            )

        // 1. Prefer direct AccessibilityNodeInfo ACTION_CLICK when available
        if (verified.source != MatchSource.OCR) {
            val clickedViaNode = tryClickMatchingAccessibilityNode(verified)
            if (clickedViaNode) {
                return ActionOutcome(true, "Activated ${verified.label}")
            }
        }

        // 2. Fallback to verified center tap gesture
        val tapX = verified.clickBounds.centerX.toFloat()
        val tapY = verified.clickBounds.centerY.toFloat()
        val tapped = dispatchTap(tapX, tapY)
        return if (tapped) {
            val suffix = if (verified.source == MatchSource.OCR) " (via OCR position)" else ""
            ActionOutcome(true, "Tapped ${verified.label}$suffix")
        } else {
            ActionOutcome(false, "Could not activate ${verified.label}")
        }
    }

    private suspend fun scanScreenForText(
        query: String,
        allowOcrFallback: Boolean
    ): List<ScreenTextMatch> {
        val metrics = resources.displayMetrics
        val screenArea = metrics.widthPixels.toLong() * metrics.heightPixels.toLong()
        val a11yCandidates = collectAccessibilityMatches(query, screenArea)

        val combined = mutableListOf<ScreenTextMatch>()
        combined.addAll(a11yCandidates)

        if (a11yCandidates.isEmpty() && allowOcrFallback && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val ocrMatches = captureAndRunOcr(query)
            combined.addAll(ocrMatches)
        }

        return MatchOrdering.mergeAndSort(combined)
    }

    private fun collectAccessibilityMatches(
        query: String,
        screenArea: Long
    ): List<ScreenTextMatch> {
        val results = mutableListOf<ScreenTextMatch>()
        val roots = mutableListOf<AccessibilityNodeInfo>()

        try {
            windows?.forEach { window ->
                val root = window.root
                if (root != null) {
                    roots.add(root)
                }
            }
        } catch (_: Throwable) {
        }

        if (roots.isEmpty()) {
            rootInActiveWindow?.let { roots.add(it) }
        }

        for (root in roots) {
            traverseNode(root, query, screenArea, results)
        }
        return results
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo,
        query: String,
        screenArea: Long,
        out: MutableList<ScreenTextMatch>
    ) {
        if (node.isVisibleToUser) {
            val textStr = node.text?.toString()?.trim().orEmpty()
            val descStr = node.contentDescription?.toString()?.trim().orEmpty()

            val textScore = MatchOrdering.scoreTextMatch(textStr, query)
            val descScore = if (textScore == 0) MatchOrdering.scoreTextMatch(descStr, query) else 0

            if (textScore > 0 || descScore > 0) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val nodeBounds = SimpleBounds(rect.left, rect.top, rect.right, rect.bottom)
                if (nodeBounds.isValid) {
                    val clickableContainer = findClickableAncestor(node, screenArea)
                    val clickRect = Rect()
                    if (clickableContainer != null) {
                        clickableContainer.getBoundsInScreen(clickRect)
                    } else {
                        clickRect.set(rect)
                    }
                    val clickBounds = SimpleBounds(
                        clickRect.left,
                        clickRect.top,
                        clickRect.right,
                        clickRect.bottom
                    ).takeIf { it.isValid } ?: nodeBounds

                    val source = if (textScore > 0) {
                        MatchSource.ACCESSIBILITY_TEXT
                    } else {
                        MatchSource.CONTENT_DESCRIPTION
                    }
                    val label = if (textScore > 0) textStr else descStr

                    out.add(
                        ScreenTextMatch(
                            label = label,
                            bounds = nodeBounds,
                            clickBounds = clickBounds,
                            source = source,
                            textMatchQuality = maxOf(textScore, descScore),
                            isDirectlyClickable = clickableContainer != null,
                            viewId = node.viewIdResourceName,
                            packageName = node.packageName?.toString()
                        )
                    )
                }
            }
        }

        val childCount = node.childCount
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            traverseNode(child, query, screenArea, out)
        }
    }

    private fun findClickableAncestor(
        node: AccessibilityNodeInfo,
        screenArea: Long
    ): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth <= 6) {
            if (current.isClickable && current.isEnabled) {
                val r = Rect()
                current.getBoundsInScreen(r)
                val area = (r.width().coerceAtLeast(0).toLong()) * (r.height().coerceAtLeast(0).toLong())
                if (screenArea <= 0L || area < (screenArea * 0.85f).toLong()) {
                    return current
                }
            }
            current = current.parent
            depth++
        }
        return null
    }

    private fun tryClickMatchingAccessibilityNode(target: ScreenTextMatch): Boolean {
        val metrics = resources.displayMetrics
        val screenArea = metrics.widthPixels.toLong() * metrics.heightPixels.toLong()
        val roots = mutableListOf<AccessibilityNodeInfo>()
        try {
            windows?.forEach { it.root?.let(roots::add) }
        } catch (_: Throwable) {
        }
        if (roots.isEmpty()) {
            rootInActiveWindow?.let(roots::add)
        }

        var bestNode: AccessibilityNodeInfo? = null
        var bestDistance = Int.MAX_VALUE

        fun inspect(node: AccessibilityNodeInfo) {
            if (node.isVisibleToUser) {
                val candidateLabel = when (target.source) {
                    MatchSource.ACCESSIBILITY_TEXT -> node.text?.toString().orEmpty()
                    MatchSource.CONTENT_DESCRIPTION -> node.contentDescription?.toString().orEmpty()
                    MatchSource.OCR -> node.text?.toString().orEmpty()
                }
                if (MatchOrdering.normalizeForSearch(candidateLabel) == MatchOrdering.normalizeForSearch(target.label)) {
                    val r = Rect()
                    node.getBoundsInScreen(r)
                    val b = SimpleBounds(r.left, r.top, r.right, r.bottom)
                    val dist = b.centerDistanceTo(target.bounds)
                    if (dist < bestDistance && dist <= 75) {
                        bestDistance = dist
                        bestNode = node
                    }
                }
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                inspect(child)
            }
        }

        roots.forEach(::inspect)
        val matched = bestNode ?: return false
        val clickable = findClickableAncestor(matched, screenArea)
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }
        return matched.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private suspend fun captureAndRunOcr(query: String): List<ScreenTextMatch> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        val screenshot = withTimeoutOrNull(2500L) {
            suspendCancellableCoroutine<ScreenshotResult?> { cont ->
                try {
                    takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        mainExecutor,
                        object : TakeScreenshotCallback {
                            override fun onSuccess(result: ScreenshotResult) {
                                if (cont.isActive) cont.resume(result)
                            }

                            override fun onFailure(errorCode: Int) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } ?: return emptyList()

        return ocrEngine.findTextInHardwareBuffer(
            hardwareBuffer = screenshot.hardwareBuffer,
            colorSpace = screenshot.colorSpace,
            query = query,
            activePackage = currentForegroundPackage
        )
    }

    private suspend fun dispatchTap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        return dispatchStroke(path, 55L)
    }

    private suspend fun dispatchStroke(path: Path, durationMs: Long): Boolean {
        return withTimeoutOrNull(durationMs + 1500L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
                val gesture = GestureDescription.Builder().addStroke(stroke).build()
                val accepted = dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    null
                )
                if (!accepted && cont.isActive) {
                    cont.resume(false)
                }
            }
        } ?: false
    }

    private fun publishSelection(session: SelectionSession, settings: AppSettings) {
        val current = session.matches[session.selectedIndex]
        if (settings.highlightOverlayEnabled && ::highlightOverlay.isInitialized) {
            highlightOverlay.showMatches(session.matches, session.selectedIndex)
        }
        VoiceControlRuntime.update {
            it.copy(
                selection = DuplicateSelectionSummary(
                    targetQuery = session.query,
                    totalMatches = session.matches.size,
                    selectedIndex = session.selectedIndex,
                    selectedLabel = current.label,
                    source = current.source.label
                ),
                statusMessage = "Match ${session.selectedIndex + 1} of ${session.matches.size} for '${session.query}'"
            )
        }
    }

    enum class SwipeDirection(val label: String, val successMessage: String) {
        LEFT("Swipe left", "Swiped left"),
        RIGHT("Swipe right", "Swiped right"),
        SCROLL_UP("Scroll up", "Scrolled up"),
        SCROLL_DOWN("Scroll down", "Scrolled down")
    }

    private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

    companion object {
        @Volatile
        var instance: VoiceAccessibilityService? = null
    }
}
