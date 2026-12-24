package org.snapbill.app.util

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.animation.PathInterpolator
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import androidx.core.widget.NestedScrollView
import java.util.Collections
import java.util.WeakHashMap

object StaggeredEntrance {

    private const val DURATION_MS = 620L
    private const val MAX_TARGETS = 12
    private const val MAX_TOTAL_STAGGER_MS = 660f
    private const val DEFAULT_STAGGER_MS = 58L
    private const val ENTER_OFFSET_DP = 18f
    private const val ENTER_SCALE = 0.985f

    private val interpolator = PathInterpolator(0.2f, 1.16f, 0.3f, 1f)
    private val playedViews = Collections.newSetFromMap(WeakHashMap<View, Boolean>())

    fun playOnce(root: View, delayMs: Long = 0L) {
        if (!playedViews.add(root)) return
        play(root, delayMs)
    }

    fun replay(root: View, delayMs: Long = 0L) {
        playedViews.remove(root)
        play(root, delayMs)
    }

    fun reset(root: View?) {
        if (root != null) playedViews.remove(root)
    }

    private fun play(root: View, delayMs: Long) {
        if (!animationsEnabled()) return
        val targets = collectTargets(root)
        if (targets.isEmpty()) return

        targets.forEach { target ->
            target.animate().setListener(null).cancel()
            target.alpha = 0f
            target.translationY = -dp(target, ENTER_OFFSET_DP)
            target.scaleX = ENTER_SCALE
            target.scaleY = ENTER_SCALE
        }

        val staggerMs = if (targets.size <= 1) {
            0L
        } else {
            minOf(
                DEFAULT_STAGGER_MS.toFloat(),
                MAX_TOTAL_STAGGER_MS / (targets.size - 1)
            ).toLong()
        }

        val runAfterLayout = {
            if (delayMs > 0L) {
                root.postDelayed({ startAnimations(root, targets, staggerMs) }, delayMs)
            } else {
                startAnimations(root, targets, staggerMs)
            }
            Unit
        }
        val waitForLayout = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit
            override fun onViewDetachedFromWindow(view: View) {
                view.removeOnAttachStateChangeListener(this)
                targets.forEach(::cancelAndRestore)
            }
        }
        root.addOnAttachStateChangeListener(waitForLayout)
        root.post {
            root.removeOnAttachStateChangeListener(waitForLayout)
            if (!root.isAttachedToWindow) {
                targets.forEach(::cancelAndRestore)
            } else if (root.isLaidOut) {
                runAfterLayout()
            } else {
                root.viewTreeObserver.addOnGlobalLayoutListener(
                    object : ViewTreeObserver.OnGlobalLayoutListener {
                        override fun onGlobalLayout() {
                            root.viewTreeObserver.removeOnGlobalLayoutListener(this)
                            if (root.isAttachedToWindow) {
                                runAfterLayout()
                            } else {
                                targets.forEach(::cancelAndRestore)
                            }
                        }
                    }
                )
            }
        }
    }

    private fun startAnimations(root: View, targets: List<View>, staggerMs: Long) {
        if (!root.isAttachedToWindow || root.width <= 0 || root.height <= 0) {
            targets.forEach(::cancelAndRestore)
            return
        }
        targets.forEachIndexed { index, target ->
            target.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(index * staggerMs)
                .setDuration(DURATION_MS)
                .setInterpolator(interpolator)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        target.animate().setListener(null)
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        target.animate().setListener(null)
                        restoreFinalState(target)
                    }
                })
                .start()
        }
    }

    private fun collectTargets(root: View): List<View> {
        val targets = ArrayList<View>()
        when (root) {
            is ScrollView -> collectScrollContent(root, targets)
            is NestedScrollView -> collectScrollContent(root, targets)
            is HorizontalScrollView -> collectScrollContent(root, targets)
            is ViewGroup -> collectGroupTargets(root, targets)
            else -> targets.add(root)
        }
        return targets.distinct().take(MAX_TARGETS)
    }

    private fun collectGroupTargets(group: ViewGroup, targets: MutableList<View>) {
        for (index in 0 until group.childCount) {
            val child = group.getChildAt(index)
            if (child.visibility != View.VISIBLE) continue
            when (child) {
                is ScrollView -> collectScrollContent(child, targets)
                is NestedScrollView -> collectScrollContent(child, targets)
                is HorizontalScrollView -> collectScrollContent(child, targets)
                else -> targets.add(child)
            }
        }
    }

    private fun collectScrollContent(scroll: ViewGroup, targets: MutableList<View>) {
        val content = scroll.getChildAt(0)
        if (content is ViewGroup && content.childCount > 0) {
            collectGroupTargets(content, targets)
        } else if (content != null) {
            targets.add(content)
        } else {
            targets.add(scroll)
        }
    }

    private fun restoreFinalState(view: View) {
        view.animate().setListener(null)
        view.alpha = 1f
        view.translationY = 0f
        view.scaleX = 1f
        view.scaleY = 1f
    }

    private fun cancelAndRestore(view: View) {
        view.animate().setListener(null).cancel()
        restoreFinalState(view)
    }

    private fun animationsEnabled(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

    private fun dp(view: View, value: Float): Float =
        value * view.resources.displayMetrics.density
}
