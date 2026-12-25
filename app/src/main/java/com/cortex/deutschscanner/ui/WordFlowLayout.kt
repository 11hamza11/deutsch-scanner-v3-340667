package com.cortex.deutschscanner.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup

class WordFlowLayout(context: Context) : ViewGroup(context) {

    private val hSpace = (5 * resources.displayMetrics.density).toInt()
    private val vSpace = (4 * resources.displayMetrics.density).toInt()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxWidth = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var curX = 0
        var curY = 0
        var rowHeight = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            val cw = child.measuredWidth
            val ch = child.measuredHeight

            if (curX > 0 && curX + cw > maxWidth) {
                curX = 0
                curY += rowHeight + vSpace
                rowHeight = 0
            }
            curX += cw + hSpace
            if (ch > rowHeight) rowHeight = ch
        }

        val totalHeight = curY + rowHeight + paddingTop + paddingBottom
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            resolveSize(totalHeight, heightMeasureSpec)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxWidth = (r - l) - paddingLeft - paddingRight
        var curX = paddingLeft
        var curY = paddingTop
        var rowHeight = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            val cw = child.measuredWidth
            val ch = child.measuredHeight

            if (curX > paddingLeft && curX - paddingLeft + cw > maxWidth) {
                curX = paddingLeft
                curY += rowHeight + vSpace
                rowHeight = 0
            }
            child.layout(curX, curY, curX + cw, curY + ch)
            curX += cw + hSpace
            if (ch > rowHeight) rowHeight = ch
        }
    }
}
