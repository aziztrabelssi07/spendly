package com.spendly.app.ui.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.spendly.app.R

/**
 * ST-02: a donut chart. Each slice is one category; its size is the category's share.
 * Drawn by hand so the app needs no chart library.
 */
class CategoryChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val palette = intArrayOf(
        R.color.chart_1, R.color.chart_2, R.color.chart_3, R.color.chart_4,
        R.color.chart_5, R.color.chart_6, R.color.chart_7, R.color.chart_8
    ).map { ContextCompat.getColor(context, it) }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val oval = RectF()
    private var shares: List<Float> = emptyList()
    private var highlighted: Int? = null

    /** Called with the slice index when the user taps a segment of the ring. */
    var onSliceClick: ((Int) -> Unit)? = null

    /** The color of the slice at [index]; the legend uses it too so both always match. */
    fun colorAt(index: Int): Int = palette[index % palette.size]

    /** @param percents the share of each category, in the same order as the legend */
    fun setShares(percents: List<Double>) {
        shares = percents.map { it.toFloat() }
        invalidate()
    }

    /** Emphasises one slice; null returns to the neutral donut. */
    fun setHighlight(index: Int?) {
        highlighted = index
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) return true
        if (event.action != MotionEvent.ACTION_UP || shares.isEmpty()) {
            return super.onTouchEvent(event)
        }

        val dx = event.x - width / 2f
        val dy = event.y - height / 2f
        val distance = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val stroke = minOf(width, height) * 0.2f
        val outer = minOf(width, height) / 2f
        if (distance < outer - stroke || distance > outer) return true

        var angle = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
        if (angle < 0f) angle += 360f
        val sum = shares.sum()
        var swept = 0f
        for (index in shares.indices) {
            val sweep = shares[index] / sum * 360f
            if (angle < swept + sweep) {
                onSliceClick?.invoke(index)
                performClick()
                return true
            }
            swept += sweep
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (shares.isEmpty()) return
        val stroke = minOf(width, height) * 0.2f
        arcPaint.strokeWidth = stroke
        val half = stroke / 2f
        oval.set(half, half, width - half, height - half)

        val sum = shares.sum().takeIf { it > 0f } ?: return
        var start = -90f                                  // start at the top
        shares.forEachIndexed { i, share ->
            val sweep = share / sum * 360f
            arcPaint.strokeWidth = if (i == highlighted) stroke * 1.18f else stroke
            arcPaint.color = colorAt(i)
            // A hair of gap between slices, but never for a single full circle
            val gap = if (shares.size > 1 && sweep > 2f) 1f else 0f
            canvas.drawArc(oval, start + gap / 2, sweep - gap, false, arcPaint)
            start += sweep
        }
    }
}
