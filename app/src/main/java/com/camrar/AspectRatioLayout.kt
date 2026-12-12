package com.camrar

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout

/**
 * FrameLayout yang memaksa anaknya memakai rasio tertentu,
 * dipusatkan di dalam area yang tersedia (letterbox hitam di sekeliling).
 * ratio <= 0 berarti memenuhi area penuh.
 */
class AspectRatioLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var ratio: Float = 0f
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)

        if (ratio > 0f && width > 0 && height > 0) {
            val availableRatio = width.toFloat() / height.toFloat()
            val childWidth: Int
            val childHeight: Int
            if (availableRatio > ratio) {
                // area lebih lebar dari target -> batasi lebar
                childHeight = height
                childWidth = (height * ratio).toInt()
            } else {
                childWidth = width
                childHeight = (width / ratio).toInt()
            }
            super.onMeasure(
                MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(childHeight, MeasureSpec.EXACTLY)
            )
        } else {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val count = childCount
        if (count == 0) return
        val w = right - left
        val h = bottom - top
        for (i in 0 until count) {
            val child = getChildAt(i)
            val childW = child.measuredWidth
            val childH = child.measuredHeight
            val childLeft = (w - childW) / 2
            val childTop = (h - childH) / 2
            child.layout(childLeft, childTop, childLeft + childW, childTop + childH)
        }
    }
}
