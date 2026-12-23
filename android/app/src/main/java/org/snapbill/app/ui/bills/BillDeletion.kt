package org.snapbill.app.ui.bills

import androidx.fragment.app.Fragment
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.ui.confirmAction
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.showSnackbar

internal fun Fragment.confirmBillDeletion(bill: Bill, onDeleted: () -> Unit) {
    val title = bill.merchant.ifBlank { bill.note }.ifBlank { bill.subcategory }.ifBlank { bill.category }
    confirmAction("删除这笔账单？", "${title.take(24)} · ${formatMoney(bill.amount)}\n删除后无法恢复。", "删除") {
        val deleted = runCatching { BillService.deleteBill(bill.id) }.getOrDefault(false)
        if (deleted) onDeleted()
        showSnackbar(requireActivity().findViewById(R.id.root), if (deleted) "已删除" else "删除失败，请重试")
    }
}
