package org.snapbill.app.ui.insights

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import org.snapbill.app.R
import kotlin.math.min

class InsightsDonutView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private fun dp(value: Float): Float = value * density
    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics
    )

    private val rect = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.argb(34, 120, 120, 128)
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.rgb(19, 142, 162)
    }
    private val arcs = intArrayOf(
        ContextCompat.getColor(context, R.color.teal),
        ContextCompat.getColor(context, R.color.violet),
        ContextCompat.getColor(context, R.color.coral),
        ContextCompat.getColor(context, R.color.theme_blue)
    )
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private var values: List<Float> = emptyList()
    private var centerValue = ""
    private var centerLabel = "支出"

    fun setData(categories: List<Float>, totalText: String, label: String = "支出") {
        values = categories.filter { it > 0f }
        centerValue = totalText
        centerLabel = label
        contentDescription = "$label $totalText"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        val size = min(width, height).toFloat()
        val stroke = dp(13f)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (size - stroke) / 2f - dp(3f)
        rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        trackPaint.strokeWidth = stroke
        valuePaint.strokeWidth = stroke
        canvas.drawArc(rect, -90f, 360f, false, trackPaint)

        val total = values.sum().takeIf { it > 0f }
        if (total != null) {
            var start = -90f
            values.take(4).forEachIndexed { index, value ->
                val sweep = value / total * 360f
                valuePaint.color = arcs[index % arcs.size]
                canvas.drawArc(rect, start + 2f, (sweep - 4f).coerceAtLeast(1f), false, valuePaint)
                start += sweep
            }
        }

        tickPaint.color = ContextCompat.getColor(context, R.color.theme_blue)
        canvas.drawCircle(cx, cy - dp(21f), dp(2f), tickPaint)
        labelPaint.color = ContextCompat.getColor(context, R.color.text_secondary)
        labelPaint.textSize = sp(11f)
        canvas.drawText(centerLabel, cx, cy - dp(6f), labelPaint)
        labelPaint.color = ContextCompat.getColor(context, R.color.text_primary)
        labelPaint.textSize = sp(19f)
        labelPaint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        canvas.drawText(centerValue, cx, cy + dp(19f), labelPaint)
    }
}
