package com.thainh.daily.check.core.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.thainh.daily.check.R
import kotlin.math.min

class DonutChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class Slice(val label: String, val value: Float, val color: Int)

    private var slices: List<Slice> = emptyList()
    private var centerTitle: String = ""
    private var centerSubtitle: String = ""

    private val density = resources.displayMetrics.density
    private val arcRect = RectF()
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val emptyTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.surface_stroke)
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 15f * density
        typeface = Typeface.DEFAULT_BOLD
        color = ContextCompat.getColor(context, R.color.text_primary)
    }
    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11f * density
        color = ContextCompat.getColor(context, R.color.text_secondary)
    }

    fun setData(items: List<Slice>, title: String, subtitle: String = "") {
        slices = items.filter { it.value > 0f }
        centerTitle = title
        centerSubtitle = subtitle
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return

        val stroke = (size * 0.17f).coerceIn(14f * density, 28f * density)
        arcPaint.strokeWidth = stroke
        emptyTrackPaint.strokeWidth = stroke

        val pad = stroke / 2f + 4f * density
        val cx = width / 2f
        val cy = height / 2f
        val r = size / 2f - pad
        arcRect.set(cx - r, cy - r, cx + r, cy + r)

        val total = slices.sumOf { it.value.toDouble() }.toFloat()
        if (total <= 0f) {
            canvas.drawArc(arcRect, 0f, 360f, false, emptyTrackPaint)
        } else {
            var startAngle = -90f
            val gap = if (slices.size > 1) 2.5f else 0f
            for (slice in slices) {
                val sweep = (slice.value / total) * 360f
                arcPaint.color = slice.color
                canvas.drawArc(arcRect, startAngle, (sweep - gap).coerceAtLeast(1f), false, arcPaint)
                startAngle += sweep
            }
        }

        if (centerTitle.isNotEmpty()) {
            val yOffset = if (centerSubtitle.isNotEmpty()) -4f * density else 5f * density
            canvas.drawText(centerTitle, cx, cy + yOffset, titlePaint)
        }
        if (centerSubtitle.isNotEmpty()) {
            canvas.drawText(centerSubtitle, cx, cy + 14f * density, subtitlePaint)
        }
    }
}
