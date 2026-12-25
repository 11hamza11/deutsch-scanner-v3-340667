package com.cortex.deutschscanner.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import com.cortex.deutschscanner.util.AppStrings
import com.cortex.deutschscanner.util.PrefsManager
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class CropOverlayView(
    context: Context,
    private val screenshot: Bitmap,
    private val onRegionSelected: (Rect) -> Unit,
    private val onCancel: () -> Unit
) : View(context) {

    private val str = AppStrings.of(PrefsManager(context).uiLang)
    private val bgPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val scrimPaint = Paint().apply {
        color = Color.parseColor("#99050814")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D4AF37")
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
    }
    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FDE047")
        style = Paint.Style.STROKE
        strokeWidth = dp(4.5f)
        strokeCap = Paint.Cap.ROUND
    }
    private val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E60D1528")
        style = Paint.Style.FILL
    }
    private val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#99D4AF37")
        style = Paint.Style.STROKE
        strokeWidth = dp(1.2f)
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(14f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val btnCancelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6EF4444")
        style = Paint.Style.FILL
    }
    private val btnFullPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6D4AF37")
        style = Paint.Style.FILL
    }
    private val btnDarkTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B0F19")
        textSize = dp(13f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private var startX = 0f
    private var startY = 0f
    private var currentX = 0f
    private var currentY = 0f
    private var isDragging = false

    private val cancelBtnRect = RectF()
    private val fullBtnRect = RectF()

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val destRect = Rect(0, 0, width, height)
        canvas.drawBitmap(screenshot, null, destRect, bgPaint)

        if (isDragging) {
            val left = min(startX, currentX)
            val top = min(startY, currentY)
            val right = max(startX, currentX)
            val bottom = max(startY, currentY)

            canvas.drawRect(0f, 0f, width.toFloat(), top, scrimPaint)
            canvas.drawRect(0f, bottom, width.toFloat(), height.toFloat(), scrimPaint)
            canvas.drawRect(0f, top, left, bottom, scrimPaint)
            canvas.drawRect(right, top, width.toFloat(), bottom, scrimPaint)
            canvas.drawRect(left, top, right, bottom, borderPaint)

            val cLen = min(dp(22f), min((right - left) / 2f, (bottom - top) / 2f))
            canvas.drawLine(left, top, left + cLen, top, cornerPaint)
            canvas.drawLine(left, top, left, top + cLen, cornerPaint)
            canvas.drawLine(right, top, right - cLen, top, cornerPaint)
            canvas.drawLine(right, top, right, top + cLen, cornerPaint)
            canvas.drawLine(left, bottom, left + cLen, bottom, cornerPaint)
            canvas.drawLine(left, bottom, left, bottom - cLen, cornerPaint)
            canvas.drawLine(right, bottom, right - cLen, bottom, cornerPaint)
            canvas.drawLine(right, bottom, right, bottom - cLen, cornerPaint)
        } else {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        }

        val topMargin = dp(46f)
        val pillWidth = min(width - dp(32f), dp(300f))
        val pillHeight = dp(42f)
        val pillLeft = (width - pillWidth) / 2f
        val pillRect = RectF(pillLeft, topMargin, pillLeft + pillWidth, topMargin + pillHeight)
        canvas.drawRoundRect(pillRect, dp(21f), dp(21f), pillBgPaint)
        canvas.drawRoundRect(pillRect, dp(21f), dp(21f), pillStrokePaint)
        canvas.drawText(str.cropHint, width / 2f, pillRect.centerY() + dp(5f), textPaint)

        val btnY = height - dp(84f)
        val btnH = dp(44f)
        val btnW = dp(136f)
        val gap = dp(14f)

        fullBtnRect.set(width / 2f + gap / 2f, btnY, width / 2f + gap / 2f + btnW, btnY + btnH)
        cancelBtnRect.set(width / 2f - gap / 2f - btnW, btnY, width / 2f - gap / 2f, btnY + btnH)

        canvas.drawRoundRect(fullBtnRect, dp(22f), dp(22f), btnFullPaint)
        canvas.drawText(str.cropFull, fullBtnRect.centerX(), fullBtnRect.centerY() + dp(5f), btnDarkTextPaint)

        canvas.drawRoundRect(cancelBtnRect, dp(22f), dp(22f), btnCancelPaint)
        canvas.drawText("${str.cancel} ✕", cancelBtnRect.centerX(), cancelBtnRect.centerY() + dp(5f), textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (cancelBtnRect.contains(event.x, event.y)) {
                    onCancel()
                    return true
                }
                if (fullBtnRect.contains(event.x, event.y)) {
                    onRegionSelected(Rect(0, 0, screenshot.width, screenshot.height))
                    return true
                }
                startX = event.x
                startY = event.y
                currentX = event.x
                currentY = event.y
                isDragging = true
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    currentX = event.x.coerceIn(0f, width.toFloat())
                    currentY = event.y.coerceIn(0f, height.toFloat())
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (isDragging) {
                    isDragging = false
                    val dx = abs(currentX - startX)
                    val dy = abs(currentY - startY)
                    if (dx > dp(24f) && dy > dp(18f) && width > 0 && height > 0) {
                        val scaleX = screenshot.width.toFloat() / width.toFloat()
                        val scaleY = screenshot.height.toFloat() / height.toFloat()
                        val cropRect = Rect(
                            (min(startX, currentX) * scaleX).toInt().coerceIn(0, screenshot.width - 1),
                            (min(startY, currentY) * scaleY).toInt().coerceIn(0, screenshot.height - 1),
                            (max(startX, currentX) * scaleX).toInt().coerceIn(1, screenshot.width),
                            (max(startY, currentY) * scaleY).toInt().coerceIn(1, screenshot.height)
                        )
                        if (cropRect.width() > 10 && cropRect.height() > 10) {
                            onRegionSelected(cropRect)
                        }
                    }
                    invalidate()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
