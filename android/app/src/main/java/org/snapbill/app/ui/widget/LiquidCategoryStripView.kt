package org.snapbill.app.ui.widget

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.LinearLayout
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Four-slot category selector with one physical glass capsule that slides behind the
 * selected tile. Child views keep their existing click/accessibility behavior.
 */
class LiquidCategoryStripView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private fun dp(value: Float): Float = value * density

    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = Color.argb(230, 255, 255, 255)
    }
    private val innerShadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rectF = RectF()
    private var selectedIndex = 0
    private var position = 0f
    private var animator: ValueAnimator? = null
    private var thumbBitmap: Bitmap? = null
    private var thumbCacheWidth = 0
    private var thumbCacheHeight = 0
    var onSelectionChanged: ((Int) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        clipChildren = false
        clipToPadding = false
    }

    fun setSelectedIndex(index: Int, animate: Boolean) {
        val safe = index.coerceIn(0, 3)
        selectedIndex = safe
        if (!animate || width == 0) {
            animator?.cancel()
            animator = null
            position = safe.toFloat()
            syncChildren()
            invalidate()
        } else {
            animator?.cancel()
            val start = position
            animator = ValueAnimator.ofFloat(start, safe.toFloat()).apply {
                duration = 420L
                interpolator = PathInterpolator(0.22f, 1.12f, 0.36f, 1f)
                addUpdateListener {
                    position = it.animatedValue as Float
                    syncChildren()
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (animator === animation) animator = null
                        position = safe.toFloat()
                        syncChildren()
                        invalidate()
                    }
                })
                start()
            }
        }
    }

    fun currentSelectedIndex(): Int = selectedIndex

    fun setSelectedIndexWithCallback(index: Int, animate: Boolean) {
        if (index == selectedIndex) return
        setSelectedIndex(index, animate)
        onSelectionChanged?.invoke(index)
    }

    fun animateToUnselected() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(position, selectedIndex.toFloat()).apply {
            duration = 380L
            interpolator = PathInterpolator(0.22f, 1.12f, 0.36f, 1f)
            addUpdateListener {
                position = it.animatedValue as Float
                syncChildren()
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) animator = null
                    invalidate()
                }
            })
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (animator == null) position = selectedIndex.toFloat()
        rebuildThumbCache()
        syncChildren()
    }

    private fun rebuildThumbCache() {
        if (width <= 0 || height <= 0) return
        val count = childCount.coerceAtLeast(1)
        val slotW = width.toFloat() / count
        val pad = dp(14f).toInt()
        val thumbW = (slotW - dp(10f)).toInt().coerceAtLeast(1) + pad * 2
        val thumbH = (height - dp(10f)).toInt().coerceAtLeast(1) + pad * 2
        if (thumbBitmap != null && thumbCacheWidth == thumbW && thumbCacheHeight == thumbH) return
        thumbBitmap?.recycle()
        thumbBitmap = Bitmap.createBitmap(thumbW, thumbH, Bitmap.Config.ARGB_8888).also { bmp ->
            val c = Canvas(bmp)
            val local = RectF(
                pad.toFloat(), pad.toFloat(),
                pad + slotW - dp(10f), pad + height - dp(10f)
            )
            drawThumbSurface(c, local)
        }
        thumbCacheWidth = thumbW
        thumbCacheHeight = thumbH
    }

    override fun onDraw(canvas: Canvas) {
        val count = childCount.coerceAtLeast(1)
        val slotW = width.toFloat() / count
        val pad = dp(5f)
        val left = slotW * position + pad
        rectF.set(left, pad, left + slotW - pad * 2f, height - pad)
        val cachePad = dp(14f)
        val cached = thumbBitmap
        if (cached != null && !cached.isRecycled) {
            val dst = RectF(
                rectF.left - cachePad, rectF.top - cachePad,
                rectF.right + cachePad, rectF.bottom + cachePad
            )
            canvas.drawBitmap(cached, null, dst, null)
        } else {
            drawThumbSurface(canvas, rectF)
        }
        super.onDraw(canvas)
    }

    private fun drawThumbSurface(canvas: Canvas, rectF: RectF) {
        val r = rectF.height() / 2f
        thumbShadowPaint.setShadowLayer(dp(8f), 0f, dp(4f), Color.argb(34, 0, 0, 0))
        canvas.drawRoundRect(rectF, r, r, thumbShadowPaint)
        thumbShadowPaint.clearShadowLayer()
        thumbPaint.shader = android.graphics.LinearGradient(
            rectF.left, rectF.top, rectF.right, rectF.bottom,
            intArrayOf(
                Color.argb(244, 255, 255, 255),
                Color.argb(165, 255, 255, 255),
                Color.argb(202, 255, 255, 255)
            ),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rectF, r, r, thumbPaint)
        thumbPaint.shader = null
        canvas.drawRoundRect(rectF, r, r, thumbStrokePaint)
        canvas.save()
        canvas.clipRect(rectF)
        innerShadePaint.shader = android.graphics.LinearGradient(
            0f, rectF.top, 0f, rectF.bottom,
            intArrayOf(
                Color.argb(0, 255, 255, 255),
                Color.argb(28, 150, 150, 160)
            ),
            floatArrayOf(0.55f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(rectF, innerShadePaint)
        innerShadePaint.shader = null
        canvas.restore()
    }

    private fun syncChildren() {
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            val distance = abs(position - index).coerceIn(0f, 1f)
            val progress = 1f - distance
            child.isSelected = index == selectedIndex
            child.scaleX = 0.96f + 0.04f * progress
            child.scaleY = 0.96f + 0.04f * progress
            child.alpha = 0.72f + 0.28f * progress
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        thumbBitmap?.recycle()
        thumbBitmap = null
        super.onDetachedFromWindow()
    }
}
