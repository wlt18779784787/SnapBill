package org.snapbill.app.ui

import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.databinding.ItemBillBinding
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatSignedMoney

fun bindBillItem(item: ItemBillBinding, bill: Bill, timeText: String? = null) {
    item.billIcon.setImageResource(categoryIcon(bill.category))
    val title = bill.merchant.ifBlank { bill.note }.ifBlank { bill.subcategory }.ifBlank { bill.category }
    item.billTitle.text = title
    val time = timeText ?: TimeUtils.formatForDisplay(bill.billTime)
    item.billSubtitle.text = listOf(bill.category, bill.subcategory, time)
        .filter { it.isNotBlank() && it != title }.distinct().joinToString(" · ")
    item.billAmount.text = formatSignedMoney(bill.amount, bill.type)
    item.billAmount.setTextColor(item.root.context.getColor(
        if (bill.type == "income") R.color.income else R.color.text_primary
    ))
}
