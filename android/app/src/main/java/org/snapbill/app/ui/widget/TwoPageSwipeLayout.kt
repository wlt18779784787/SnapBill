package org.snapbill.app.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Hosts exactly two full-size pages that sit side by side. Horizontal swipes drag the pages
 * with the finger and settle on the nearest page; vertical scrolling stays with the children.
 */
class TwoPageSwipeLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    var onPageChanged: ((Int) -> Unit)? = null

    var isLocked: Boolean = false
        set(value) {
            field = value
            if (value) {
                isDragging = false
                velocityTracker?.recycle()
                velocityTracker = null
            }
        }

    private var pageOffset = 0f // 0f = first page, 1f = second page
    var currentPage: Int = 0
        private set

    private val touchSlop = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 8f, resources.displayMetrics
    )
    private val flingThreshold = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 340f, resources.displayMetrics
    )

    private var downX = 0f
    private var downY = 0f
    private var startOffset = 0f
    private var isDragging = false
    private var velocityTracker: VelocityTracker? = null
    private var animator: ValueAnimator? = null

    init {
        clipChildren = true
        clipToPadding = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        val childWidthSpec = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
        val childHeightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        for (i in 0 until childCount) {
            getChildAt(i).measure(childWidthSpec, childHeightSpec)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        for (i in 0 until childCount) {
            getChildAt(i).layout(0, 0, width, height)
        }
        applyOffset()
    }

    fun setPage(page: Int, animate: Boolean = true) {
        val target = page.coerceIn(0, 1)
        val changed = target != currentPage
        currentPage = target
        if (changed || abs(pageOffset - target) > 0.001f) {
            if (animate && isLaidOut && width > 0) animateTo(target.toFloat())
            else {
                animator?.cancel()
                animator = null
                pageOffset = target.toFloat()
                applyOffset()
            }
        }
        if (changed) onPageChanged?.invoke(target)
    }

    private fun animateTo(target: Float) {
        animator?.cancel()
        val start = pageOffset
        if (abs(target - start) < 0.0001f) {
            pageOffset = target
            applyOffset()
            return
        }
        animator = ValueAnimator.ofFloat(start, target).apply {
            duration = max(140L, (280f * abs(target - start)).toLong())
            interpolator = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
            addUpdateListener {
                pageOffset = it.animatedValue as Float
                applyOffset()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (animator === animation) animator = null
                    pageOffset = target
                    applyOffset()
                }
            })
            start()
        }
    }

    private fun applyOffset() {
        val w = width.toFloat()
        if (w <= 0f) return
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.translationX = (i - pageOffset) * w
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (isLocked || childCount < 2) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                startOffset = pageOffset
                isDragging = false
                animator?.cancel()
                animator = null
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().also { it.addMovement(ev) }
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(ev)
                if (isDragging) return true
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.2f) {
                    val canDrag = (dx < 0 && startOffset < 1f) || (dx > 0 && startOffset > 0f)
                    if (!canDrag) return false
                    isDragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    updateDrag(ev.x)
                    return true
                }
                return false
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                velocityTracker?.recycle()
                velocityTracker = null
                isDragging = false
                return false
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isLocked) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                startOffset = pageOffset
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain().also { it.addMovement(event) }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                if (isDragging) updateDrag(event.x)
                return true
            }
            MotionEvent.ACTION_UP -> {
                velocityTracker?.addMovement(event)
                val tracker = velocityTracker
                tracker?.computeCurrentVelocity(1000)
                val velocityX = tracker?.xVelocity ?: 0f
                tracker?.recycle()
                velocityTracker = null
                if (isDragging) {
                    val target = when {
                        velocityX < -flingThreshold -> 1
                        velocityX > flingThreshold -> 0
                        else -> if (pageOffset >= 0.5f) 1 else 0
                    }
                    settleOn(target)
                }
                isDragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                velocityTracker?.recycle()
                velocityTracker = null
                if (isDragging) settleOn(if (pageOffset >= 0.5f) 1 else 0)
                isDragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateDrag(x: Float) {
        val w = width.toFloat()
        if (w <= 0f) return
        pageOffset = (startOffset - (x - downX) / w).coerceIn(0f, 1f)
        applyOffset()
    }

    private fun settleOn(target: Int) {
        val changed = target != currentPage
        currentPage = target
        animateTo(target.toFloat())
        if (changed) onPageChanged?.invoke(target)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
        velocityTracker?.recycle()
        velocityTracker = null
    }
}
