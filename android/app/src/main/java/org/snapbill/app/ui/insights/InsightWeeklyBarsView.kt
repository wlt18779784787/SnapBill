package org.snapbill.app.ui.insights

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import org.snapbill.app.R

class InsightWeeklyBarsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val labels = listOf("一", "二", "三", "四", "五", "六", "日")
    private val values = FloatArray(7)
    private var selectedIndex = 0
    private var accent = ContextCompat.getColor(context, R.color.theme_blue)
    private val muted = ContextCompat.getColor(context, R.color.text_tertiary)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11f * density
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun setValues(newValues: List<Float>, selected: Int, color: Int) {
        values.fill(0f)
        newValues.take(7).forEachIndexed { index, value -> values[index] = value.coerceAtLeast(0f) }
        selectedIndex = selected.coerceIn(-1, 6)
        accent = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val max = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val chartTop = 8f * density
        val chartBottom = height - 25f * density
        val column = width / 7f
        val barWidth = (column * 0.42f).coerceAtLeast(10f * density)
        for (index in 0 until 7) {
            val ratio = values[index] / max
            val barHeight = ((chartBottom - chartTop) * (0.12f + ratio * 0.88f))
            val centerX = column * (index + 0.5f)
            rect.set(
                centerX - barWidth / 2f,
                chartBottom - barHeight,
                centerX + barWidth / 2f,
                chartBottom
            )
            val highlighted = index == selectedIndex
            barPaint.color = if (highlighted) accent else muted
            barPaint.alpha = if (highlighted) 255 else 95
            canvas.drawRoundRect(rect, barWidth / 2f, barWidth / 2f, barPaint)
            labelPaint.color = if (highlighted) accent else muted
            canvas.drawText(labels[index], centerX, height - 5f * density, labelPaint)
        }
    }
}
