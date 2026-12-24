package org.snapbill.app.util

import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.R

/**
 * Makes every bottom sheet enter along the same bottom-to-top path.
 * The material uses its native drag/settle behavior; only the first reveal is staged here
 * so it reads as a physical panel instead of a cross-fade.
 */
fun BottomSheetDialogFragment.installLiquidSheetMotion(expanded: Boolean = true) {
    val sheet = dialog as? BottomSheetDialog ?: return
    val container = sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        ?: return
    container.setBackgroundColor(android.graphics.Color.TRANSPARENT)
    if (container.getTag(R.id.liquid_sheet_motion_tag) == true) return
    container.setTag(R.id.liquid_sheet_motion_tag, true)
    sheet.behavior.apply {
        isFitToContents = true
        skipCollapsed = true
        isHideable = true
        if (expanded) state = BottomSheetBehavior.STATE_EXPANDED
    }
    val content = (container as? ViewGroup)?.getChildAt(0) ?: return
    content.animate().cancel()
    val distance = maxOf(
        container.height,
        content.height,
        resources.displayMetrics.heightPixels
    ).toFloat()
    content.translationY = distance
    content.alpha = 1f
    content.post {
        if (content.parent == null) return@post
        content.animate()
            .translationY(0f)
            .setDuration(360L)
            .setInterpolator(android.view.animation.PathInterpolator(0.16f, 1f, 0.3f, 1f))
            .start()
    }
}

/**
 * Serializes the sheet's desired state after [installLiquidSheetMotion] has laid out its
 * content, avoiding the half-expanded frame that leaves a hole under the panel.
 */
fun BottomSheetDialogFragment.attachLiquidSheetMotion(
    root: View,
    expanded: Boolean = true,
    onReady: (() -> Unit)? = null
) {
    root.doOnLayout {
        installLiquidSheetMotion(expanded)
        onReady?.invoke()
    }
}

private fun View.doOnLayout(action: () -> Unit) {
    if (width > 0 && height > 0) {
        action()
        return
    }
    if (isLaidOut) {
        action()
        return
    }
    addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
        override fun onLayoutChange(
            view: View,
            left: Int,
            top: Int,
            right: Int,
            bottom: Int,
            oldLeft: Int,
            oldTop: Int,
            oldRight: Int,
            oldBottom: Int
        ) {
            if (right - left <= 0 || bottom - top <= 0) return
            view.removeOnLayoutChangeListener(this)
            action()
        }
    })
}
