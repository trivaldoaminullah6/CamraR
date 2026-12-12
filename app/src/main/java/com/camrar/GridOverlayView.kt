package com.camrar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/**
 * Overlay grid 3x3. Tampil hanya jika [showGrid] true.
 */
class GridOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var showGrid: Boolean = false
        set(value) {
            field = value
            visibility = if (value) VISIBLE else GONE
            invalidate()
        }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFFFFF.toInt()
        strokeWidth = 1.5f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!showGrid) return

        val thirdW = width / 3f
        val thirdH = height / 3f

        for (i in 1..2) {
            val x = thirdW * i
            canvas.drawLine(x, 0f, x, height.toFloat(), linePaint)
            val y = thirdH * i
            canvas.drawLine(0f, y, width.toFloat(), y, linePaint)
        }
    }
}
