package com.thainh.daily.check.core.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.thainh.daily.check.R
import com.thainh.daily.check.core.common.Formatters

class BarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class Entry(val label: String, val value: Long, val color: Int)

    private var entries: List<Entry> = emptyList()
    private val density = resources.displayMetrics.density
    private val barRect = RectF()

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.divider)
        strokeWidth = 1f * density
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10.5f * density
        color = ContextCompat.getColor(context, R.color.text_secondary)
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 9.5f * density
        color = ContextCompat.getColor(context, R.color.text_primary)
    }

    fun setData(items: List<Entry>) {
        entries = items
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0 || entries.isEmpty()) return

        val topPad = 20f * density
        val bottomPad = 24f * density
        val sidePad = 8f * density
        val chartHeight = (height - topPad - bottomPad).coerceAtLeast(20f)
        val baseY = topPad + chartHeight

        canvas.drawLine(sidePad, baseY, width - sidePad, baseY, gridPaint)
        canvas.drawLine(sidePad, topPad + chartHeight * 0.5f, width - sidePad, topPad + chartHeight * 0.5f, gridPaint)

        val maxVal = (entries.maxOfOrNull { it.value } ?: 1L).coerceAtLeast(1L)
        val slotW = (width - sidePad * 2f) / entries.size
        val barW = (slotW * 0.56f).coerceAtMost(32f * density)
        val corner = 6f * density

        entries.forEachIndexed { idx, entry ->
            val cx = sidePad + slotW * idx + slotW / 2f
            val ratio = (entry.value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val barH = (chartHeight * ratio).coerceAtLeast(if (entry.value > 0) 4f * density else 0f)

            barPaint.color = entry.color
            barRect.set(cx - barW / 2f, baseY - barH, cx + barW / 2f, baseY)
            canvas.drawRoundRect(barRect, corner, corner, barPaint)

            if (entry.value > 0L) {
                canvas.drawText(Formatters.formatCompactVnd(entry.value), cx, baseY - barH - 5f * density, valuePaint)
            }
            canvas.drawText(entry.label, cx, height - 6f * density, labelPaint)
        }
    }
}
