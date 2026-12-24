package org.snapbill.app.util

import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import org.snapbill.app.R

/**
 * Press feedback starts on ACTION_DOWN instead of waiting for a completed click.
 * The listener returns false so normal click/ripple handling continues.
 */
fun View.installPressScale(scale: Float = 0.96f) {
    if (getTag(R.id.press_feedback_tag) == true) return
    setTag(R.id.press_feedback_tag, true)
    var current: ValueAnimator? = null
    fun animateTo(target: Float, overshoot: Boolean = false) {
        current?.cancel()
        current = ValueAnimator.ofFloat(scaleX, target).apply {
            duration = if (target < 1f) 90 else 170
            interpolator = if (overshoot) OvershootInterpolator(1.6f) else null
            addUpdateListener {
                val value = it.animatedValue as Float
                scaleX = value
                scaleY = value
            }
            start()
        }
    }
    setOnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> animateTo(scale)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> animateTo(1f, overshoot = true)
        }
        false
    }
}
