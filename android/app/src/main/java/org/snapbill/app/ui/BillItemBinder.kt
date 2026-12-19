package org.snapbill.app.ui

import org.snapbill.app.data.Bill
import org.snapbill.app.databinding.ItemBillBinding
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.billTitle
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatSignedMoney

fun bindBillItem(item: ItemBillBinding, bill: Bill) {
    item.billIcon.setImageResource(categoryIcon(bill.category))
    item.billTitle.text = billTitle(bill.category, bill.note, bill.merchant)
    item.billSubtitle.text = TimeUtils.formatForDisplay(bill.billTime)
    item.billAmount.text = formatSignedMoney(bill.amount, bill.type)
}
