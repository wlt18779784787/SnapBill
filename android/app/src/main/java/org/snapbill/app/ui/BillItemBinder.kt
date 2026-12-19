package org.snapbill.app.ui

import android.view.View
import org.snapbill.app.data.Bill
import org.snapbill.app.databinding.ItemBillBinding
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatSignedMoney

fun bindBillItem(item: ItemBillBinding, bill: Bill, timeText: String? = null) {
    item.billIcon.setImageResource(categoryIcon(bill.category))
    item.billTitle.text =
        if (bill.subcategory.isBlank()) bill.category
        else "${bill.category} · ${bill.subcategory}"

    val detail = bill.note.ifBlank { bill.merchant }
    val time = timeText ?: TimeUtils.formatForDisplay(bill.billTime)
    item.billSubtitle.text = if (detail.isBlank()) time else "$detail · $time"
    item.billSubtitle.visibility = if (item.billSubtitle.text.isBlank()) View.GONE else View.VISIBLE

    item.billAmount.text = formatSignedMoney(bill.amount, bill.type)
}
