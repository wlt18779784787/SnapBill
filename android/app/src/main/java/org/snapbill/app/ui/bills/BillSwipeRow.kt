package org.snapbill.app.ui.bills

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.view.HapticFeedbackConstants
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import org.snapbill.app.R
import kotlin.math.abs

/** Dragging only adjusts the reveal distance. Actions are ordinary buttons. */
class BillSwipeRow(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {
    private val content by lazy { findViewById<View>(R.id.billRow) }
    private val description by lazy { findViewById<View>(R.id.billText) }
    private val actions by lazy { findViewById<View>(R.id.actions) }
    private val corners = Path()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var originX = 0f
    private var originY = 0f
    private var initialOffset = 0f
    private var animator: ValueAnimator? = null
    private var edgeNotified = false
    var onDrag: () -> Unit = {}
    var revealed = false
        private set

    var groupPosition = BillListItem.Row.SINGLE
        set(value) {
            field = value
            updateClip()
            invalidate()
        }

    // clipToOutline cannot clip a partial set of corners on older Android releases.
    private fun updateClip() {
        val radius = 20f * resources.displayMetrics.density
        val single = groupPosition == BillListItem.Row.SINGLE
        val top = if (single || groupPosition == BillListItem.Row.TOP) radius else 0f
        val bottom = if (single || groupPosition == BillListItem.Row.BOTTOM) radius else 0f
        corners.reset()
        corners.addRoundRect(0f, 0f, width.toFloat(), height.toFloat(),
            floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom), Path.Direction.CW)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateClip()
        close(animate = false)
    }

    override fun draw(canvas: Canvas) {
        val saved = canvas.save()
        canvas.clipPath(corners)
        super.draw(canvas)
        canvas.restoreToCount(saved)
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                originX = event.x
                originY = event.y
                initialOffset = -content.translationX
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - originX
                if (abs(dx) > slop && abs(dx) > abs(event.y - originY) && (dx < 0 || initialOffset > 0)) {
                    parent.requestDisallowInterceptTouchEvent(true)
                    animator?.cancel()
                    edgeNotified = false
                    onDrag()
                    move(initialOffset - dx)
                    return true
                }
            }
        }
        return false
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val distance = initialOffset + originX - event.x
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> move(distance)
            MotionEvent.ACTION_UP -> settle(distance >= actions.width * 0.4f)
            MotionEvent.ACTION_CANCEL -> close()
        }
        return true
    }

    private fun move(distance: Float) {
        val width = actions.width.toFloat().coerceAtLeast(1f)
        val raw = distance.coerceAtLeast(0f)
        val offset = if (raw <= width) raw else width + (raw - width) * 0.18f
        if (raw >= width && !edgeNotified) {
            edgeNotified = true
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        content.translationX = -offset
        // Let the icon slide away, then keep the title aligned to the row inset.
        val pinned = (offset - description.left + content.paddingLeft).coerceIn(0f, offset)
        description.translationX = pinned
        description.setPadding(0, 0, pinned.toInt(), 0)
        actions.translationX = actions.width - offset
        actions.visibility = if (offset > 0f) VISIBLE else INVISIBLE
    }

    private fun settle(open: Boolean, animate: Boolean = true) {
        animator?.cancel()
        revealed = open
        val target = if (open) actions.width.toFloat() else 0f
        if (!animate || target == -content.translationX) {
            move(target)
            return
        }
        animator = ValueAnimator.ofFloat(-content.translationX, target).apply {
            duration = 180
            interpolator = DecelerateInterpolator()
            addUpdateListener { move(it.animatedValue as Float) }
            start()
        }
    }

    fun close(animate: Boolean = true) = settle(false, animate)

    override fun onDetachedFromWindow() {
        close(animate = false)
        super.onDetachedFromWindow()
    }
}
