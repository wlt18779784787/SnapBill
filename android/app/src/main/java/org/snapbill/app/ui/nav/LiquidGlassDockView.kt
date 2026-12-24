package org.snapbill.app.ui.nav

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import org.snapbill.app.R
import kotlin.math.abs
import kotlin.math.hypot

/**
 * iOS 26-style neutral Liquid Glass dock:
 * a three-slot capsule on the left and an independent circular add button on the right.
 */
class LiquidGlassDockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onSelectTab: ((Int) -> Unit)? = null
    var onAddClick: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private fun dp(value: Float): Float = value * density
    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics
    )

    private val capsulePath = Path()
    private val rect = RectF()
    private val edgeRect = RectF()
    private val thumbRect = RectF()
    private val addRect = RectF()
    private val shimmerRect = RectF()

    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val innerShadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val thumbShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val addGlassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val addEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val addHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val addShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val addGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.15f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = sp(11f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private val dim = ContextCompat.getColor(context, R.color.dock_dim)
    private var accent = ContextCompat.getColor(context, R.color.dock_blue)
    private var darkMode = false
    private var mainGlassBitmap: Bitmap? = null
    private var thumbBitmap: Bitmap? = null
    private var addBitmap: Bitmap? = null
    private var mainGlassRect = RectF()
    private val labels = listOf("账单", "洞察", "设置")

    private var selectedIndex = 0
    private var hoverIndex = -1
    private var dragging = false
    private var touchActive = false
    private var touchX = 0f
    private var touchY = 0f
    private var dragStartX = 0f
    private var dragCenter = 0f
    private var pressTarget = -1
    private var addPressed = false
    private val touchSlop = dp(8f)

    private val indicator = Spring(0f, stiffness = 430f, damping = 27f)
    private val press = Spring(1f, stiffness = 560f, damping = 32f)
    private val stretch = Spring(1f, stiffness = 520f, damping = 34f)
    private val addPress = Spring(1f, stiffness = 560f, damping = 32f)
    private var frameScheduled = false
    private var lastFrameNs = 0L

    private val frameCallback = object : android.view.Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val dt = if (lastFrameNs == 0L) 0.016f
            else ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
            lastFrameNs = frameTimeNanos
            val steps = (dt * 120f).toInt().coerceIn(1, 4)
            val step = dt / steps
            repeat(steps) {
                indicator.step(step)
                press.step(step)
                stretch.step(step)
                addPress.step(step)
            }
            invalidate()
            if (touchActive || !indicator.settled || !press.settled ||
                !stretch.settled || !addPress.settled
            ) {
                android.view.Choreographer.getInstance().postFrameCallback(this)
            } else {
                frameScheduled = false
                lastFrameNs = 0L
            }
        }
    }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "账单，洞察，设置，右侧加号记一笔"
        syncThemeColors()
    }

    private fun syncThemeColors() {
        darkMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        accent = ContextCompat.getColor(context, R.color.dock_blue)
        recycleGlassCache()
        invalidate()
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        syncThemeColors()
    }

    private fun mainHeight(): Float = dp(64f)
    private fun outerInset(): Float = dp(16f)
    private fun gap(): Float = dp(10f)
    private fun addSize(): Float = dp(64f)
    private fun mainWidth(): Float =
        (width - outerInset() * 2f - addSize() - gap()).coerceAtLeast(0f)
    private fun innerLeft(): Float = outerInset() + dp(6f)
    private fun innerWidth(): Float = (mainWidth() - dp(12f)).coerceAtLeast(0f)
    private fun slotWidth(): Float = innerWidth() / 3f

    private fun slotCenter(index: Int): Float =
        innerLeft() + slotWidth() * (index + 0.5f)

    private fun mainRect(): RectF {
        val top = (height - mainHeight()) / 2f
        rect.set(outerInset(), top, outerInset() + mainWidth(), top + mainHeight())
        return rect
    }

    private fun addCenterX(): Float = width - outerInset() - addSize() / 2f
    private fun addCenterY(): Float = height / 2f

    private fun slotAt(x: Float): Int {
        val left = innerLeft()
        val slot = slotWidth().coerceAtLeast(1f)
        return ((x - left) / slot).toInt().coerceIn(0, 2)
    }

    private fun isAddHit(x: Float, y: Float): Boolean =
        hypot(x - addCenterX(), y - addCenterY()) <= dp(34f)

    private fun isMainHit(x: Float, y: Float): Boolean =
        x >= outerInset() && x <= outerInset() + mainWidth() &&
            y >= (height - mainHeight()) / 2f && y <= (height + mainHeight()) / 2f

    fun setSelectedTab(index: Int, animate: Boolean = true) {
        val safe = index.coerceIn(0, 2)
        if (safe == selectedIndex && indicator.target == slotCenter(safe)) return
        selectedIndex = safe
        hoverIndex = -1
        if (width > 0) {
            indicator.target = slotCenter(safe)
            if (!animate) indicator.snapTo(slotCenter(safe))
            startFrames()
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildGlassCache()
        indicator.snapTo(slotCenter(selectedIndex))
        dragCenter = indicator.value
        stretch.snapTo(1f)
        touchX = w * 0.25f
        touchY = h / 2f
        startFrames()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        val main = mainRect()
        val cached = mainGlassBitmap
        if (cached != null && !cached.isRecycled) {
            canvas.drawBitmap(cached, null, mainGlassRect, null)
        } else {
            val mainRadius = main.height() / 2f
            capsulePath.reset()
            capsulePath.addRoundRect(main, mainRadius, mainRadius, Path.Direction.CW)
            drawMainGlass(canvas, main, mainRadius)
        }
        drawThumb(canvas, main)
        drawIconsAndLabels(canvas, main)
        drawAddButton(canvas)
    }

    private fun recycleGlassCache() {
        mainGlassBitmap?.recycle()
        thumbBitmap?.recycle()
        addBitmap?.recycle()
        mainGlassBitmap = null
        thumbBitmap = null
        addBitmap = null
    }

    private fun rebuildGlassCache() {
        if (width <= 0 || height <= 0) return
        recycleGlassCache()
        val main = mainRect()
        val pad = dp(18f).toInt()
        val mainW = main.width().toInt().coerceAtLeast(1) + pad * 2
        val mainH = main.height().toInt().coerceAtLeast(1) + pad * 2
        mainGlassBitmap = Bitmap.createBitmap(mainW, mainH, Bitmap.Config.ARGB_8888).also { bmp ->
            val c = Canvas(bmp)
            val local = RectF(pad.toFloat(), pad.toFloat(), pad + main.width(), pad + main.height())
            val radius = local.height() / 2f
            capsulePath.reset()
            capsulePath.addRoundRect(local, radius, radius, Path.Direction.CW)
            drawMainGlass(c, local, radius)
        }
        mainGlassRect.set(main.left - pad, main.top - pad, main.right + pad, main.bottom + pad)

        val slot = slotWidth().coerceAtLeast(1f)
        val thumbW = (slot * 1.18f).toInt().coerceAtLeast(1) + pad * 2
        val thumbH = (main.height() - dp(12f)).toInt().coerceAtLeast(1) + pad * 2
        thumbBitmap = Bitmap.createBitmap(thumbW, thumbH, Bitmap.Config.ARGB_8888).also { bmp ->
            val c = Canvas(bmp)
            val local = RectF(pad.toFloat(), pad.toFloat(), pad + slot * 1.18f, pad + main.height() - dp(12f))
            drawThumbSurface(c, local)
        }

        val addSize = dp(64f)
        val addPad = dp(18f).toInt()
        val addW = addSize.toInt() + addPad * 2
        addBitmap = Bitmap.createBitmap(addW, addW, Bitmap.Config.ARGB_8888).also { bmp ->
            val c = Canvas(bmp)
            val local = RectF(
                addPad.toFloat(), addPad.toFloat(),
                addPad + addSize, addPad + addSize
            )
            drawAddSurface(c, local)
        }
    }

    private fun drawMainGlass(canvas: Canvas, main: RectF, radius: Float) {
        shadowPaint.color = Color.argb(if (darkMode) 74 else 28, 0, 0, 0)
        shadowPaint.setShadowLayer(dp(14f), 0f, dp(8f), Color.argb(if (darkMode) 102 else 36, 0, 0, 0))
        canvas.drawRoundRect(main, radius, radius, shadowPaint)
        shadowPaint.clearShadowLayer()

        glassPaint.shader = android.graphics.LinearGradient(
            main.left, main.top, main.right, main.bottom,
            if (darkMode) intArrayOf(
                Color.argb(158, 104, 104, 110),
                Color.argb(107, 72, 72, 78),
                Color.argb(138, 88, 88, 94)
            ) else intArrayOf(
                Color.argb(204, 255, 255, 255),
                Color.argb(117, 255, 255, 255),
                Color.argb(158, 250, 250, 252)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(capsulePath, glassPaint)
        glassPaint.shader = null

        canvas.save()
        canvas.clipPath(capsulePath)
        shimmerRect.set(
            main.left + main.width() * 0.18f,
            main.top - dp(26f),
            main.left + main.width() * 0.78f,
            main.top + dp(28f)
        )
        highlightPaint.shader = RadialGradient(
            shimmerRect.centerX(), shimmerRect.centerY(), shimmerRect.width() * 0.52f,
            intArrayOf(
                Color.argb(if (darkMode) 38 else 72, 255, 255, 255),
                Color.argb(0, 255, 255, 255)
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(shimmerRect, highlightPaint)
        highlightPaint.shader = null

        innerShadePaint.shader = android.graphics.LinearGradient(
            0f, main.top, 0f, main.bottom,
            intArrayOf(
                Color.argb(if (darkMode) 38 else 42, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Color.argb(if (darkMode) 44 else 24, 150, 150, 160)
            ),
            floatArrayOf(0f, 0.24f, 0.76f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(main, innerShadePaint)
        innerShadePaint.shader = null
        canvas.restore()

        edgeRect.set(main.left + dp(0.6f), main.top + dp(0.6f), main.right - dp(0.6f), main.bottom - dp(0.6f))
        edgePaint.color = Color.argb(if (darkMode) 71 else 209, 255, 255, 255)
        canvas.drawRoundRect(edgeRect, radius, radius, edgePaint)
    }

    private fun drawThumb(canvas: Canvas, main: RectF) {
        val slot = slotWidth()
        val activeCenter = if (dragging) dragCenter else indicator.value
        val pressedScale = press.value.coerceIn(0.92f, 1f)
        val thumbW = slot * pressedScale * stretch.value.coerceIn(1f, 1.18f)
        val thumbH = (main.height() - dp(12f)) * pressedScale
        val pad = dp(18f)
        val dst = RectF(
            activeCenter - thumbW / 2f - pad,
            main.centerY() - thumbH / 2f - pad,
            activeCenter + thumbW / 2f + pad,
            main.centerY() + thumbH / 2f + pad
        )
        val cached = thumbBitmap
        if (cached != null && !cached.isRecycled) {
            canvas.drawBitmap(cached, null, dst, null)
        } else {
            thumbRect.set(dst.left + pad, dst.top + pad, dst.right - pad, dst.bottom - pad)
            drawThumbSurface(canvas, thumbRect)
        }
    }

    private fun drawThumbSurface(canvas: Canvas, rectF: RectF) {
        val r = rectF.height() / 2f
        thumbShadowPaint.color = Color.argb(if (darkMode) 56 else 24, 0, 0, 0)
        thumbShadowPaint.setShadowLayer(
            dp(7f), 0f, dp(4f),
            Color.argb(if (darkMode) 76 else 34, 0, 0, 0)
        )
        canvas.drawRoundRect(rectF, r, r, thumbShadowPaint)
        thumbShadowPaint.clearShadowLayer()
        thumbPaint.shader = android.graphics.LinearGradient(
            rectF.left, rectF.top, rectF.right, rectF.bottom,
            if (darkMode) intArrayOf(
                Color.argb(235, 126, 126, 132),
                Color.argb(184, 96, 96, 102),
                Color.argb(209, 108, 108, 114)
            ) else intArrayOf(
                Color.argb(245, 255, 255, 255),
                Color.argb(163, 255, 255, 255),
                Color.argb(194, 255, 255, 255)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rectF, r, r, thumbPaint)
        thumbPaint.shader = null
        thumbEdgePaint.color = Color.argb(if (darkMode) 82 else 239, 255, 255, 255)
        canvas.drawRoundRect(rectF, r, r, thumbEdgePaint)
        canvas.save()
        canvas.clipRect(rectF)
        innerShadePaint.shader = android.graphics.LinearGradient(
            0f, rectF.top, 0f, rectF.bottom,
            intArrayOf(
                Color.argb(0, 255, 255, 255),
                Color.argb(if (darkMode) 46 else 26, 150, 150, 160)
            ),
            floatArrayOf(0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(rectF, innerShadePaint)
        innerShadePaint.shader = null
        canvas.restore()
    }

    private fun drawIconsAndLabels(canvas: Canvas, main: RectF) {
        val active = if (touchActive && hoverIndex >= 0) hoverIndex else selectedIndex
        for (index in 0..2) {
            val x = slotCenter(index)
            val isActive = index == active
            val color = if (isActive) accent else dim
            val iconY = main.top + dp(22f)
            drawIcon(canvas, index, x, iconY, color)
            labelPaint.color = color
            labelPaint.typeface = Typeface.create(
                "sans-serif-medium",
                if (isActive) Typeface.BOLD else Typeface.NORMAL
            )
            val baseline = main.bottom - dp(10f)
            canvas.drawText(labels[index], x, baseline, labelPaint)
        }
    }

    private fun drawIcon(canvas: Canvas, index: Int, cx: Float, cy: Float, color: Int) {
        iconPaint.color = color
        val r = dp(9.5f)
        when (index) {
            0 -> {
                val path = Path().apply {
                    moveTo(cx - r * 0.72f, cy - r * 0.82f)
                    lineTo(cx + r * 0.72f, cy - r * 0.82f)
                    lineTo(cx + r * 0.72f, cy + r * 0.85f)
                    lineTo(cx + r * 0.36f, cy + r * 0.55f)
                    lineTo(cx, cy + r * 0.85f)
                    lineTo(cx - r * 0.36f, cy + r * 0.55f)
                    lineTo(cx - r * 0.72f, cy + r * 0.85f)
                    close()
                    moveTo(cx - r * 0.35f, cy - r * 0.25f)
                    lineTo(cx + r * 0.35f, cy - r * 0.25f)
                    moveTo(cx - r * 0.35f, cy + r * 0.12f)
                    lineTo(cx + r * 0.35f, cy + r * 0.12f)
                }
                canvas.drawPath(path, iconPaint)
            }
            1 -> {
                canvas.drawLine(cx - r * 0.72f, cy + r * 0.72f, cx - r * 0.72f, cy - r * 0.18f, iconPaint)
                canvas.drawLine(cx, cy + r * 0.72f, cx, cy - r * 0.72f, iconPaint)
                canvas.drawLine(cx + r * 0.72f, cy + r * 0.72f, cx + r * 0.72f, cy - r * 0.38f, iconPaint)
                canvas.drawLine(cx - r, cy + r * 0.92f, cx + r, cy + r * 0.92f, iconPaint)
            }
            else -> {
                canvas.drawLine(cx - r, cy - r * 0.5f, cx - r * 0.05f, cy - r * 0.5f, iconPaint)
                canvas.drawLine(cx + r * 0.34f, cy - r * 0.5f, cx + r, cy - r * 0.5f, iconPaint)
                canvas.drawCircle(cx + r * 0.12f, cy - r * 0.5f, r * 0.25f, iconPaint)
                canvas.drawLine(cx - r, cy + r * 0.5f, cx + r * 0.20f, cy + r * 0.5f, iconPaint)
                canvas.drawLine(cx + r * 0.58f, cy + r * 0.5f, cx + r, cy + r * 0.5f, iconPaint)
                canvas.drawCircle(cx + r * 0.40f, cy + r * 0.5f, r * 0.25f, iconPaint)
            }
        }
    }

    private fun drawAddButton(canvas: Canvas) {
        val cx = addCenterX()
        val cy = addCenterY()
        val radius = dp(32f) * addPress.value.coerceIn(0.92f, 1f)
        addRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        val cached = addBitmap
        if (cached != null && !cached.isRecycled) {
            val pad = dp(18f)
            val dst = RectF(
                addRect.left - pad, addRect.top - pad,
                addRect.right + pad, addRect.bottom + pad
            )
            canvas.drawBitmap(cached, null, dst as RectF, null)
        } else {
            drawAddSurface(canvas, addRect)
        }
        if (addPressed) {
            canvas.save()
            canvas.clipPath(Path().apply { addOval(addRect, Path.Direction.CW) })
            addGlowPaint.shader = RadialGradient(
                cx, cy, radius * 0.92f,
                intArrayOf(
                    Color.argb(28, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    Color.argb(0, Color.red(accent), Color.green(accent), Color.blue(accent))
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius, addGlowPaint)
            addGlowPaint.shader = null
            canvas.restore()
        }
        iconPaint.color = accent
        iconPaint.strokeWidth = dp(2.4f)
        val arm = dp(9f)
        canvas.drawLine(cx - arm, cy, cx + arm, cy, iconPaint)
        canvas.drawLine(cx, cy - arm, cx, cy + arm, iconPaint)
        iconPaint.strokeWidth = dp(2.15f)
    }

    private fun drawAddSurface(canvas: Canvas, rectF: RectF) {
        val cx = rectF.centerX()
        val cy = rectF.centerY()
        val radius = rectF.width() / 2f
        addShadowPaint.color = Color.argb(if (darkMode) 74 else 28, 0, 0, 0)
        addShadowPaint.setShadowLayer(dp(14f), 0f, dp(8f), Color.argb(if (darkMode) 102 else 36, 0, 0, 0))
        canvas.drawOval(rectF, addShadowPaint)
        addShadowPaint.clearShadowLayer()
        addGlassPaint.shader = RadialGradient(
            cx - radius * 0.24f, cy - radius * 0.34f, radius * 1.5f,
            if (darkMode) intArrayOf(
                Color.argb(224, 104, 104, 110),
                Color.argb(133, 72, 72, 78),
                Color.argb(174, 88, 88, 94)
            ) else intArrayOf(
                Color.argb(235, 255, 255, 255),
                Color.argb(133, 255, 255, 255),
                Color.argb(176, 250, 250, 252)
            ),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(rectF, addGlassPaint)
        addGlassPaint.shader = null
        addEdgePaint.color = Color.argb(if (darkMode) 71 else 214, 255, 255, 255)
        canvas.drawOval(rectF, addEdgePaint)
        addHighlightPaint.shader = RadialGradient(
            cx - radius * 0.18f, cy - radius * 0.58f, radius * 0.68f,
            intArrayOf(
                Color.argb(if (darkMode) 54 else 120, 255, 255, 255),
                Color.argb(0, 255, 255, 255)
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.clipPath(Path().apply { addOval(addRect, Path.Direction.CW) })
        canvas.drawOval(addRect, addHighlightPaint)
        canvas.restore()
        addHighlightPaint.shader = null
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchActive = true
                touchX = event.x
                touchY = event.y
                dragging = false
                dragStartX = event.x
                if (isAddHit(event.x, event.y)) {
                    addPressed = true
                    addPress.target = 0.92f
                    pressTarget = -1
                } else if (isMainHit(event.x, event.y)) {
                    pressTarget = slotAt(event.x)
                    hoverIndex = pressTarget
                    press.target = 0.94f
                    indicator.target = slotCenter(hoverIndex)
                    dragCenter = indicator.value
                }
                parent?.requestDisallowInterceptTouchEvent(true)
                startFrames()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                touchX = event.x
                touchY = event.y
                if (addPressed) {
                    if (!isAddHit(event.x, event.y)) {
                        addPressed = false
                        addPress.target = 1f
                    }
                } else if (pressTarget >= 0) {
                    val travel = abs(event.x - dragStartX)
                    if (!dragging && travel > touchSlop) {
                        dragging = true
                        press.snapTo(1f)
                        dragCenter = indicator.value
                        stretch.snapTo(1f)
                    }
                    if (dragging) {
                        val slot = slotWidth().coerceAtLeast(1f)
                        val nextStretch = (1f + 0.18f * (travel / slot).coerceIn(0f, 1f))
                        stretch.target = nextStretch
                        stretch.snapTo(nextStretch)
                        val halfWidth = slot * nextStretch / 2f
                        val minCenter = dp(16f) + halfWidth
                        val maxCenter = dp(16f) + mainWidth() - halfWidth
                        dragCenter = event.x.coerceIn(minCenter, maxCenter)
                        val hovered = slotAt(dragCenter)
                        if (hovered != hoverIndex) hoverIndex = hovered
                    }
                }
                startFrames()
                return true
            }
            MotionEvent.ACTION_UP -> {
                touchActive = false
                press.target = 1f
                stretch.target = 1f
                addPress.target = 1f
                val add = addPressed
                val wasDragging = dragging
                addPressed = false
                dragging = false
                if (add) {
                    performClick()
                    onAddClick?.invoke()
                } else if ((wasDragging && hoverIndex >= 0) ||
                    (pressTarget >= 0 && isMainHit(event.x, event.y))
                ) {
                    val target = if (wasDragging) {
                        hoverIndex.coerceIn(0, 2)
                    } else {
                        slotAt(event.x)
                    }
                    hoverIndex = -1
                    if (wasDragging) {
                        indicator.value = dragCenter
                        indicator.velocity = 0f
                    }
                    selectedIndex = target
                    indicator.target = slotCenter(target)
                    performClick()
                    onSelectTab?.invoke(target)
                } else {
                    hoverIndex = -1
                    indicator.target = slotCenter(selectedIndex)
                }
                pressTarget = -1
                startFrames()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                touchActive = false
                dragStartX = 0f
                dragging = false
                hoverIndex = -1
                addPressed = false
                press.target = 1f
                stretch.target = 1f
                addPress.target = 1f
                indicator.target = slotCenter(selectedIndex)
                startFrames()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.TabWidget"
        info.contentDescription = "主导航：账单、洞察、设置；右侧加号打开记一笔"
    }

    private fun startFrames() {
        if (frameScheduled) return
        frameScheduled = true
        lastFrameNs = 0L
        android.view.Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        recycleGlassCache()
        android.view.Choreographer.getInstance().removeFrameCallback(frameCallback)
        frameScheduled = false
    }

    private class Spring(
        var value: Float,
        var target: Float = value,
        private val stiffness: Float,
        private val damping: Float
    ) {
        var velocity = 0f
        fun snapTo(v: Float) {
            value = v
            target = v
            velocity = 0f
        }
        fun step(dt: Float) {
            val a = -stiffness * (value - target) - damping * velocity
            velocity += a * dt
            value += velocity * dt
            if (abs(value - target) < 0.05f && abs(velocity) < 0.5f) {
                value = target
                velocity = 0f
            }
        }
        val settled: Boolean get() = value == target && velocity == 0f
    }
}
