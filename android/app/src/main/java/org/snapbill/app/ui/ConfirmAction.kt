package org.snapbill.app.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.snapbill.app.databinding.SheetConfirmActionBinding
import org.snapbill.app.util.installPressScale

fun Fragment.confirmAction(title: String, message: String, action: String, onConfirm: () -> Unit) {
    val owner = viewLifecycleOwner
    val dialog = BottomSheetDialog(requireContext())
    val sheet = SheetConfirmActionBinding.inflate(LayoutInflater.from(dialog.context))
    sheet.title.text = title
    sheet.message.text = message
    sheet.confirm.text = action
    sheet.cancel.installPressScale(0.96f)
    sheet.confirm.installPressScale(0.96f)
    sheet.confirm.setOnClickListener {
        dialog.dismiss()
        onConfirm()
    }
    sheet.cancel.setOnClickListener { dialog.dismiss() }
    dialog.setContentView(sheet.root)
    dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        ?.setBackgroundColor(Color.TRANSPARENT)
    dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    val observer = object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) = dialog.dismiss()
    }
    owner.lifecycle.addObserver(observer)
    dialog.setOnDismissListener { owner.lifecycle.removeObserver(observer) }
    dialog.show()
}
