package org.snapbill.app.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.content.res.Configuration
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.content.ContextCompat
import org.snapbill.app.R
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Segmented control with a white thumb that slides between equal-width slots.
 * Replaces MaterialButtonToggleGroup so every two-option switch shares the same motion.
 */
class SlidingSegmentView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onSelectionChanged: ((Int) -> Unit)? = null

    private var items: List<String> = emptyList()
    private var thumbPosition = 0f
    private var darkMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

    var selectedIndex: Int = 0
        private set

    private val density = resources.displayMetrics.density
    private fun dp(value: Float): Float = value * density

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.fill_light)
    }
    private val thumbShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(26, 24, 39, 61)
    }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isNightMode()) Color.rgb(36, 42, 50) else Color.WHITE
    }
    private val thumbStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(0.6f)
        color = ContextCompat.getColor(context, R.color.separator)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = sp(13f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val rect = RectF()

    private val colorActive = ContextCompat.getColor(context, R.color.text_primary)
    private val colorInactive = ContextCompat.getColor(context, R.color.prefs_muted)
    private val colorTrack = ContextCompat.getColor(context, R.color.fill_light)
    private val colorThumbStroke = ContextCompat.getColor(context, R.color.separator)

    private var animator: ValueAnimator? = null
    private var downX = 0f
    private var dragging = false
    private var touchSlop = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 6f, resources.displayMetrics
    )

    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics
    )

    init {
        isClickable = true
        isFocusable = true
    }

    fun setItems(labels: List<String>) {
        items = labels
        selectedIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        if (animator == null) thumbPosition = selectedIndex.toFloat()
        contentDescription = labels.joinToString("，")
        invalidate()
    }

    /** Programmatic selection; does not invoke [onSelectionChanged]. */
    fun setSelectedIndex(index: Int, animate: Boolean = true) {
        if (items.isEmpty()) return
        val safe = index.coerceIn(0, items.size - 1)
        if (safe == selectedIndex) {
            if (animator == null && thumbPosition != safe.toFloat()) {
                thumbPosition = safe.toFloat()
                invalidate()
            }
            return
        }
        selectedIndex = safe
        if (animate && isLaidOut) animateThumbTo(safe.toFloat())
        else {
            animator?.cancel()
            animator = null
            thumbPosition = safe.toFloat()
            invalidate()
        }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else 0.45f
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (animator == null) thumbPosition = selectedIndex.toFloat()
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        darkMode = ((newConfig?.uiMode ?: resources.configuration.uiMode) and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        trackPaint.color = colorTrack
        thumbPaint.color = if (darkMode) Color.rgb(36, 42, 50) else Color.WHITE
        thumbStrokePaint.color = colorThumbStroke
        invalidate()
    }

    private fun isNightMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun animateThumbTo(target: Float) {
        animator?.cancel()
        val start = thumbPosition
        animator = ValueAnimator.ofFloat(start, target).apply {
            duration = 240
            interpolator = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
            addUpdateListener {
                thumbPosition = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (animator === animation) animator = null
                    thumbPosition = target
                    invalidate()
                }
            })
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val trackRadius = dp(11f)
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, trackRadius, trackRadius, trackPaint)

        val count = items.size
        if (count == 0) return

        val pad = dp(3f)
        val slotW = w / count
        val thumbLeft = pad + thumbPosition * slotW
        val thumbRight = thumbLeft + slotW - pad * 2f
        val thumbTop = pad
        val thumbBottom = h - pad
        val thumbRadius = trackRadius - pad

        // Soft drop shadow + white thumb.
        rect.set(thumbLeft, thumbTop + dp(1.5f), thumbRight, thumbBottom + dp(1.5f))
        canvas.drawRoundRect(rect, thumbRadius, thumbRadius, thumbShadowPaint)
        rect.set(thumbLeft, thumbTop, thumbRight, thumbBottom)
        canvas.drawRoundRect(rect, thumbRadius, thumbRadius, thumbPaint)
        canvas.drawRoundRect(rect, thumbRadius, thumbRadius, thumbStrokePaint)

        // Labels, fading toward the active color as the thumb approaches.
        val fm = labelPaint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        items.forEachIndexed { index, label ->
            val centerX = slotW * (index + 0.5f)
            val distance = abs(thumbPosition - index).coerceIn(0f, 1f)
            labelPaint.color = blendColor(colorActive, colorInactive, distance)
            canvas.drawText(label, centerX, baseline, labelPaint)
        }
    }

    private fun blendColor(active: Int, inactive: Int, t: Float): Int {
        val ratio = 1f - t
        val a = ((Color.alpha(active) * ratio) + (Color.alpha(inactive) * (1f - ratio))).roundToInt()
        val r = ((Color.red(active) * ratio) + (Color.red(inactive) * (1f - ratio))).roundToInt()
        val g = ((Color.green(active) * ratio) + (Color.green(inactive) * (1f - ratio))).roundToInt()
        val b = ((Color.blue(active) * ratio) + (Color.blue(inactive) * (1f - ratio))).roundToInt()
        return Color.argb(a, r, g, b)
    }

    private fun slotAt(x: Float): Int {
        if (items.isEmpty()) return 0
        val slotW = width / items.size.toFloat()
        return (x / slotW).toInt().coerceIn(0, items.size - 1)
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || items.isEmpty()) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                dragging = false
                animator?.cancel()
                animator = null
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(event.x - downX) > touchSlop) dragging = true
                if (dragging) {
                    val slotW = width / items.size.toFloat()
                    val position = (event.x / slotW - 0.5f).coerceIn(0f, (items.size - 1).toFloat())
                    thumbPosition = position
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val target = if (dragging) {
                    thumbPosition.roundToInt().coerceIn(0, items.size - 1)
                } else {
                    slotAt(event.x)
                }
                performClick()
                commitSelection(target)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                animateThumbTo(selectedIndex.toFloat())
                dragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun commitSelection(target: Int) {
        val changed = target != selectedIndex
        selectedIndex = target
        animateThumbTo(target.toFloat())
        if (changed) onSelectionChanged?.invoke(target)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
    }
}
