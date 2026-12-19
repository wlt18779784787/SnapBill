package org.snapbill.app.ui.nav

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.OvershootInterpolator
import androidx.core.content.ContextCompat
import org.snapbill.app.R
import kotlin.math.abs

/**
 * Floating Liquid Glass capsule navigation bar with 3 slots: bills | + | settings.
 * - iOS 26 style glass: real-time backdrop refraction/blur via AGSL RuntimeShader (Android 13+)
 * - spring-driven sliding indicator, drag scrubbing, press deformation and touch glow
 */
class LiquidGlassNavView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onSelectTab: ((Int) -> Unit)? = null
    var onAddClick: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private fun dp(value: Float): Float = value * density
    private fun sp(value: Float): Float = value * scaledDensity

    private val capsulePath = Path()
    private val indicatorRect = RectF()
    private val strokeRect = RectF()

    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(242, 248, 248, 251)
    }
    private val indicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val indicatorStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = Color.argb(150, 255, 255, 255)
    }
    private val touchGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.2f)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = sp(10f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private val icons = arrayOf(
        ContextCompat.getDrawable(context, R.drawable.ic_bill)!!.mutate(),
        ContextCompat.getDrawable(context, R.drawable.ic_plus)!!.mutate(),
        ContextCompat.getDrawable(context, R.drawable.ic_settings)!!.mutate()
    )
    private val labels = arrayOf("账单", "", "设置")

    private val colorBlue = ContextCompat.getColor(context, R.color.theme_blue)
    private val colorGray = Color.parseColor("#8E8E93")

    private var selectedIndex = 0
    private var hoverSlot = -1
    private var touchActive = false
    private var touchX = 0f
    private var touchY = 0f
    private var navVisible = true

    private val indicatorSpring = Spring(0f, stiffness = 380f, damping = 26f)
    private val pressScale = Spring(1f, stiffness = 520f, damping = 30f)
    private val touchAmount = Spring(0f, stiffness = 420f, damping = 34f)
    private val indicatorAlpha = Spring(1f, stiffness = 420f, damping = 34f)

    private var backdropSource: View? = null
    private var backdropBitmap: Bitmap? = null
    private var bitmapShader: BitmapShader? = null
    private var runtimeShader: RuntimeShader? = null
    private var glassReady = false

    private val backdropHandler = Handler(Looper.getMainLooper())
    private val backdropRunnable = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow || visibility != VISIBLE || windowVisibility != VISIBLE) return
            captureBackdrop()
            backdropHandler.postDelayed(this, 45)
        }
    }

    private var frameScheduled = false
    private var lastFrameNs = 0L
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val dt = if (lastFrameNs == 0L) 0.016f
            else ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
            lastFrameNs = frameTimeNanos
            indicatorSpring.step(dt)
            pressScale.step(dt)
            touchAmount.step(dt)
            indicatorAlpha.step(dt)
            invalidate()
            val keepGoing = touchActive ||
                !indicatorSpring.settled || !pressScale.settled ||
                !touchAmount.settled || !indicatorAlpha.settled
            if (keepGoing) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                frameScheduled = false
                lastFrameNs = 0L
            }
        }
    }

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
            }
        }
        clipToOutline = false
        elevation = dp(10f)
        contentDescription = "账单，加号记账，设置"
        initGlassShader()
    }

    fun bindBackdropSource(source: View) {
        backdropSource = source
        scheduleBackdrop()
    }

    fun setSelectedTab(index: Int) {
        if (index != 0 && index != 2) return
        if (selectedIndex == index) return
        selectedIndex = index
        hoverSlot = -1
        if (width > 0) {
            indicatorSpring.animateTo(slotCenter(index))
            startFrames()
        }
        invalidate()
    }

    fun setNavVisible(visible: Boolean) {
        if (navVisible == visible) return
        navVisible = visible
        animate().cancel()
        if (visible) {
            visibility = VISIBLE
            alpha = 0f
            translationY = dp(18f)
            animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(220)
                .setInterpolator(OvershootInterpolator(0.7f))
                .start()
            scheduleBackdrop()
        } else {
            backdropHandler.removeCallbacks(backdropRunnable)
            animate()
                .alpha(0f)
                .translationY(dp(16f))
                .setDuration(150)
                .withEndAction { if (!navVisible) visibility = GONE }
                .start()
        }
    }

    private fun initGlassShader() {
        if (Build.VERSION.SDK_INT < 33) return
        try {
            val shader = RuntimeShader(AGSL_GLASS)
            runtimeShader = shader
            glassReady = true
        } catch (_: Throwable) {
            glassReady = false
        }
    }

    private fun scheduleBackdrop() {
        backdropHandler.removeCallbacks(backdropRunnable)
        if (isAttachedToWindow && visibility == VISIBLE && windowVisibility == VISIBLE && navVisible) {
            backdropHandler.post(backdropRunnable)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scheduleBackdrop()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        backdropHandler.removeCallbacks(backdropRunnable)
        backdropBitmap?.recycle()
        backdropBitmap = null
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) scheduleBackdrop()
        else backdropHandler.removeCallbacks(backdropRunnable)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        capsulePath.reset()
        capsulePath.addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, Path.Direction.CW)

        val indH = h - dp(10f)
        indicatorPaint.shader = LinearGradient(
            0f, dp(5f), 0f, dp(5f) + indH,
            intArrayOf(Color.argb(225, 255, 255, 255), Color.argb(140, 255, 255, 255)),
            null, Shader.TileMode.CLAMP
        )
        edgePaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.argb(235, 255, 255, 255),
                Color.argb(60, 255, 255, 255),
                Color.argb(95, 255, 255, 255)
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        indicatorSpring.snapTo(slotCenter(selectedIndex))
        touchX = w / 2f
        touchY = h / 2f
        captureBackdrop()
    }

    private fun slotCenter(index: Int): Float = width * (index + 0.5f) / 3f

    private fun slotAt(x: Float): Int = when {
        x < width / 3f -> 0
        x < width * 2f / 3f -> 1
        else -> 2
    }

    private fun captureBackdrop() {
        val source = backdropSource ?: return
        if (width <= 0 || height <= 0) return
        if (Build.VERSION.SDK_INT < 33 || !glassReady) return
        val shader = runtimeShader ?: return

        var bitmap = backdropBitmap
        if (bitmap == null || bitmap.width != width || bitmap.height != height) {
            bitmap?.recycle()
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            backdropBitmap = bitmap
            val bShader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            bitmapShader = bShader
            shader.setInputShader("backdrop", bShader)
            glassPaint.shader = shader
        }

        val navLoc = IntArray(2)
        val contentLoc = IntArray(2)
        getLocationInWindow(navLoc)
        source.getLocationInWindow(contentLoc)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), height.toFloat())
        canvas.translate(
            (contentLoc[0] - navLoc[0]).toFloat(),
            (contentLoc[1] - navLoc[1]).toFloat()
        )
        try {
            source.draw(canvas)
        } catch (_: Throwable) {
            glassReady = false
        }
        canvas.restore()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Glass capsule background
        if (Build.VERSION.SDK_INT >= 33 && glassReady && backdropBitmap != null) {
            runtimeShader?.setFloatUniform("size", floatArrayOf(w, h))
            canvas.drawPath(capsulePath, glassPaint)
        } else {
            canvas.drawPath(capsulePath, fallbackPaint)
        }

        // 2. Sliding spring indicator
        val cellW = w / 3f
        val indW = cellW - dp(14f)
        val indH = h - dp(10f)
        val indCenterX = indicatorSpring.value
        val indLeft = indCenterX - indW / 2f
        val indTop = dp(5f)
        val indRadius = indH / 2f

        indicatorPaint.alpha = (255 * indicatorAlpha.value.coerceIn(0f, 1f)).toInt()
        val scale = pressScale.value.coerceIn(0.5f, 1.2f)
        canvas.save()
        canvas.scale(scale, scale, indCenterX, h / 2f)
        indicatorRect.set(indLeft, indTop, indLeft + indW, indTop + indH)
        canvas.drawRoundRect(indicatorRect, indRadius, indRadius, indicatorPaint)
        canvas.drawRoundRect(indicatorRect, indRadius, indRadius, indicatorStrokePaint)
        canvas.restore()

        // 3. Touch glow inside the capsule
        val glow = touchAmount.value.coerceIn(0f, 1f)
        if (glow > 0.01f) {
            val cx = touchX.coerceIn(0f, w)
            val cy = touchY.coerceIn(0f, h)
            touchGlowPaint.shader = RadialGradient(
                cx, cy, dp(78f),
                intArrayOf(
                    Color.argb(120, 255, 255, 255),
                    Color.argb(70, 0, 122, 255),
                    Color.argb(0, 0, 122, 255)
                ),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
            touchGlowPaint.alpha = (255 * glow).toInt()
            canvas.save()
            canvas.clipPath(capsulePath)
            canvas.drawCircle(cx, cy, dp(78f), touchGlowPaint)
            canvas.restore()
        }

        // 4. Adaptive edge highlight stroke
        val inset = dp(0.8f)
        strokeRect.set(inset, inset, w - inset, h - inset)
        canvas.drawRoundRect(strokeRect, (h - inset * 2) / 2f, (h - inset * 2) / 2f, edgePaint)

        // 5. Icons + labels
        val activeIndex = if (touchActive) hoverSlot else selectedIndex
        for (i in 0..2) {
            val centerX = slotCenter(i)
            val isPlus = i == 1
            val active = if (isPlus) (touchActive && hoverSlot == 1) else i == activeIndex

            val iconColor = if (isPlus) colorBlue
            else if (active) colorBlue else colorGray
            labelPaint.color = iconColor

            val icon = icons[i]
            icon.setTint(iconColor)

            if (isPlus) {
                val iconSize = dp(25f)
                val plusScale = when {
                    touchActive && hoverSlot == 1 -> 1.14f * scale
                    else -> 1.0f
                }
                val half = iconSize * plusScale / 2f
                val cy = h / 2f
                icon.setBounds(
                    (centerX - half).toInt(), (cy - half).toInt(),
                    (centerX + half).toInt(), (cy + half).toInt()
                )
                icon.draw(canvas)
            } else {
                val iconSize = dp(21f)
                val iconTop = dp(12f)
                icon.setBounds(
                    (centerX - iconSize / 2f).toInt(), iconTop.toInt(),
                    (centerX + iconSize / 2f).toInt(), (iconTop + iconSize).toInt()
                )
                icon.draw(canvas)
                val label = labels[i]
                val baseline = dp(49f)
                canvas.drawText(label, centerX, baseline, labelPaint)
            }
        }
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchActive = true
                touchX = event.x
                touchY = event.y
                pressScale.animateTo(0.94f)
                touchAmount.animateTo(1f)
                hoverSlot = slotAt(event.x)
                indicatorAlpha.animateTo(if (hoverSlot == 1) 0.25f else 1f)
                indicatorSpring.animateTo(slotCenter(hoverSlot))
                startFrames()
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                touchX = event.x
                touchY = event.y
                val slot = slotAt(event.x)
                if (slot != hoverSlot) {
                    hoverSlot = slot
                    indicatorAlpha.animateTo(if (slot == 1) 0.25f else 1f)
                    indicatorSpring.animateTo(slotCenter(slot))
                    startFrames()
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                touchActive = false
                pressScale.animateTo(1f)
                touchAmount.animateTo(0f)
                val releaseSlot = slotAt(event.x)
                val insideVertically = event.y >= -dp(28f) && event.y <= height + dp(28f)
                if (insideVertically && releaseSlot == 1) {
                    hoverSlot = -1
                    indicatorAlpha.animateTo(1f)
                    indicatorSpring.animateTo(slotCenter(selectedIndex))
                    performClick()
                    onAddClick?.invoke()
                } else if (insideVertically && (releaseSlot == 0 || releaseSlot == 2)) {
                    hoverSlot = -1
                    indicatorAlpha.animateTo(1f)
                    selectedIndex = releaseSlot
                    indicatorSpring.animateTo(slotCenter(releaseSlot))
                    onSelectTab?.invoke(releaseSlot)
                } else {
                    hoverSlot = -1
                    indicatorAlpha.animateTo(1f)
                    indicatorSpring.animateTo(slotCenter(selectedIndex))
                }
                startFrames()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                touchActive = false
                hoverSlot = -1
                pressScale.animateTo(1f)
                touchAmount.animateTo(0f)
                indicatorAlpha.animateTo(1f)
                indicatorSpring.animateTo(slotCenter(selectedIndex))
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

    private fun startFrames() {
        if (!frameScheduled) {
            frameScheduled = true
            lastFrameNs = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    private class Spring(
        var value: Float,
        var target: Float = value,
        val stiffness: Float,
        val damping: Float
    ) {
        var velocity = 0f

        fun animateTo(newTarget: Float) {
            target = newTarget
        }

        fun snapTo(newValue: Float) {
            value = newValue
            target = newValue
            velocity = 0f
        }

        fun step(dt: Float) {
            val acceleration = -stiffness * (value - target) - damping * velocity
            velocity += acceleration * dt
            value += velocity * dt
            if (abs(value - target) < 0.05f && abs(velocity) < 0.5f) {
                value = target
                velocity = 0f
            }
        }

        val settled: Boolean get() = value == target && velocity == 0f
    }

    companion object {
        private const val AGSL_GLASS = """
            uniform shader backdrop;
            uniform float2 size;

            half4 main(float2 coord) {
                float2 p = (coord / size) * 2.0 - 1.0;
                float r2 = dot(p, p);
                float2 sp = ((p * (1.0 - 0.03 * r2)) * 0.5 + 0.5) * size;

                half4 col = backdrop.eval(sp) * half(0.20);
                col += backdrop.eval(sp + float2(5.0, 0.0)) * half(0.10);
                col += backdrop.eval(sp + float2(-5.0, 0.0)) * half(0.10);
                col += backdrop.eval(sp + float2(0.0, 5.0)) * half(0.10);
                col += backdrop.eval(sp + float2(0.0, -5.0)) * half(0.10);
                col += backdrop.eval(sp + float2(4.0, 4.0)) * half(0.075);
                col += backdrop.eval(sp + float2(-4.0, 4.0)) * half(0.075);
                col += backdrop.eval(sp + float2(4.0, -4.0)) * half(0.075);
                col += backdrop.eval(sp + float2(-4.0, -4.0)) * half(0.075);

                half lum = dot(col.rgb, half3(0.299, 0.587, 0.114));
                col.rgb = mix(half3(lum), col.rgb, half(0.88));
                col.rgb = mix(col.rgb, half3(1.0), half(0.40));

                float edgeTop = 1.0 - smoothstep(0.0, 9.0, coord.y);
                float edgeBottom = smoothstep(size.y - 9.0, size.y, coord.y);
                col.rgb += half3(0.95) * half(edgeTop * 0.30 + edgeBottom * 0.12);
                return half4(col.rgb, 1.0);
            }
        """
    }
}
