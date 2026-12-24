package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.ui.confirmAction
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.showSnackbar

internal fun Fragment.confirmBillDeletion(bill: Bill, onDeleted: () -> Unit) {
    val title = bill.merchant.ifBlank { bill.note }.ifBlank { bill.subcategory }.ifBlank { bill.category }
    confirmAction(
        "删除这笔账单？",
        "${title.take(24)} · ${formatMoney(bill.amount)}\n删除后会立即从账本和统计中移除，你还可以在提示条里撤销。",
        "删除账单"
    ) {
        val deleted = runCatching { BillService.deleteBill(bill.id) }.getOrDefault(false)
        if (!deleted) {
            showSnackbar(requireActivity().findViewById(R.id.root), "删除失败，请重试")
            return@confirmAction
        }
        onDeleted()
        val root = requireActivity().findViewById<View>(R.id.root)
        com.google.android.material.snackbar.Snackbar.make(root, "已删除这笔账单", com.google.android.material.snackbar.Snackbar.LENGTH_LONG)
            .setAction("撤销") {
                val restored = runCatching { BillService.addBill(bill) }.isSuccess
                if (restored) {
                    parentFragmentManager.setFragmentResult(
                        MainActivity.KEY_BILLS_CHANGED,
                        Bundle.EMPTY
                    )
                    showSnackbar(root, "已恢复账单")
                } else {
                    showSnackbar(root, "恢复失败")
                }
            }
            .show()
    }
}
