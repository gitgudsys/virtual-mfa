package com.tools.virtualmfa.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.tools.virtualmfa.R
import kotlin.math.min

class ScanOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99000000.toInt()
        style = Paint.Style.FILL
    }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCCFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
    }
    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(4f)
        strokeCap = Paint.Cap.ROUND
    }
    private val dimPath = Path()
    private val frameRect = RectF()
    private val radius = dp(24f)
    private val cornerLen = dp(28f)

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        cornerPaint.color = ContextCompat.getColor(context, R.color.brand_primary)
        val frameSize = min(width, height) * 0.68f
        val left = (width - frameSize) / 2f
        val top = (height - frameSize) / 2f - height * 0.06f
        frameRect.set(left, top, left + frameSize, top + frameSize)

        dimPath.reset()
        dimPath.fillType = Path.FillType.EVEN_ODD
        dimPath.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        dimPath.addRoundRect(frameRect, radius, radius, Path.Direction.CW)
        canvas.drawPath(dimPath, dimPaint)
        canvas.drawRoundRect(frameRect, radius, radius, framePaint)

        val l = frameRect.left
        val t = frameRect.top
        val r = frameRect.right
        val b = frameRect.bottom
        canvas.drawLine(l, t + radius, l, t + radius + cornerLen, cornerPaint)
        canvas.drawLine(l + radius, t, l + radius + cornerLen, t, cornerPaint)
        canvas.drawLine(r, t + radius, r, t + radius + cornerLen, cornerPaint)
        canvas.drawLine(r - radius, t, r - radius - cornerLen, t, cornerPaint)
        canvas.drawLine(l, b - radius, l, b - radius - cornerLen, cornerPaint)
        canvas.drawLine(l + radius, b, l + radius + cornerLen, b, cornerPaint)
        canvas.drawLine(r, b - radius, r, b - radius - cornerLen, cornerPaint)
        canvas.drawLine(r - radius, b, r - radius - cornerLen, b, cornerPaint)
    }
}