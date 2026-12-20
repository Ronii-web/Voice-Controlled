package com.rounik.voicecontrol.accessibility

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager

class SelectionHighlightOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayView: HighlightCanvasView? = null

    fun showMatches(matches: List<ScreenTextMatch>, selectedIndex: Int) {
        mainHandler.post {
            if (matches.isEmpty()) {
                dismissInternal()
                return@post
            }
            val view = overlayView ?: HighlightCanvasView(context).also { created ->
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                }
                try {
                    windowManager.addView(created, params)
                    overlayView = created
                } catch (_: Throwable) {
                    return@post
                }
            }
            view.updateSelection(matches, selectedIndex.coerceIn(0, matches.lastIndex))
        }
    }

    fun dismiss() {
        mainHandler.post { dismissInternal() }
    }

    private fun dismissInternal() {
        overlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Throwable) {
            }
            overlayView = null
        }
    }

    private class HighlightCanvasView(context: Context) : View(context) {
        private var matches: List<ScreenTextMatch> = emptyList()
        private var selectedIndex: Int = 0

        private val candidateStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 4f
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }

        private val selectedFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 56, 189, 248)
            style = Paint.Style.FILL
        }

        private val selectedStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(56, 189, 248)
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }

        private val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 15, 23, 42)
            style = Paint.Style.FILL
        }

        private val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(56, 189, 248)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        private val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            isFakeBoldText = true
        }

        private val numberText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            isFakeBoldText = true
        }

        fun updateSelection(newMatches: List<ScreenTextMatch>, newIndex: Int) {
            matches = newMatches
            selectedIndex = newIndex
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (matches.isEmpty()) return

            val loc = IntArray(2)
            getLocationOnScreen(loc)
            val offsetX = loc[0].toFloat()
            val offsetY = loc[1].toFloat()

            matches.forEachIndexed { index, match ->
                val b = match.clickBounds
                val rect = RectF(
                    b.left - offsetX - 6f,
                    b.top - offsetY - 6f,
                    b.right - offsetX + 6f,
                    b.bottom - offsetY + 6f
                )
                if (index == selectedIndex) {
                    canvas.drawRoundRect(rect, 18f, 18f, selectedFill)
                    canvas.drawRoundRect(rect, 18f, 18f, selectedStroke)
                } else {
                    canvas.drawRoundRect(rect, 14f, 14f, candidateStroke)
                    val tag = "${index + 1}"
                    val tagRect = RectF(rect.left, rect.top - 42f, rect.left + 44f, rect.top - 4f)
                    canvas.drawRoundRect(tagRect, 10f, 10f, badgeBg)
                    canvas.drawText(tag, tagRect.left + 12f, tagRect.bottom - 10f, numberText)
                }
            }

            val selected = matches.getOrNull(selectedIndex) ?: return
            val sb = selected.clickBounds
            val caption = "${selectedIndex + 1}/${matches.size} · ${selected.label.take(24)} · Next / Click"
            val textWidth = badgeText.measureText(caption)
            val padH = 22f
            val pillHeight = 60f
            var pillLeft = (sb.left - offsetX).coerceIn(16f, (width - textWidth - padH * 2 - 16f).coerceAtLeast(16f))
            var pillTop = sb.top - offsetY - pillHeight - 14f
            if (pillTop < 48f) {
                pillTop = (sb.bottom - offsetY + 14f).coerceAtMost(height - pillHeight - 24f)
            }
            val pillRect = RectF(pillLeft, pillTop, pillLeft + textWidth + padH * 2, pillTop + pillHeight)
            canvas.drawRoundRect(pillRect, 20f, 20f, badgeBg)
            canvas.drawRoundRect(pillRect, 20f, 20f, badgeBorder)
            canvas.drawText(caption, pillRect.left + padH, pillRect.bottom - 18f, badgeText)
        }
    }
}
