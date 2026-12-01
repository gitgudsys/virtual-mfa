package com.tools.virtualmfa.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.google.android.material.color.MaterialColors
import kotlin.math.ceil
import kotlin.math.min

class CountdownRing @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var periodSeconds: Int = 30

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val rect = RectF()
    private var running = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun start() {
        if (!running) {
            running = true
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    private fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        start()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) start() else stop()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0) return
        val stroke = size * 0.09f
        trackPaint.strokeWidth = stroke
        arcPaint.strokeWidth = stroke
        val inset = stroke / 2f + size * 0.02f
        rect.set(inset, inset, size - inset, size - inset)

        trackPaint.color = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceVariant)
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        val periodMs = periodSeconds * 1000L
        val now = System.currentTimeMillis()
        val remainingMs = periodMs - now % periodMs
        val frac = remainingMs.toFloat() / periodMs
        val warn = remainingMs <= 5000L
        val color = MaterialColors.getColor(
            this,
            if (warn) com.google.android.material.R.attr.colorError
            else com.google.android.material.R.attr.colorPrimary
        )
        arcPaint.color = color
        canvas.drawArc(rect, -90f, 360f * frac, false, arcPaint)

        textPaint.color = color
        textPaint.textSize = size * 0.36f
        val secs = ceil(remainingMs / 1000.0).toInt()
        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(secs.toString(), size / 2f, baseline, textPaint)
    }
}