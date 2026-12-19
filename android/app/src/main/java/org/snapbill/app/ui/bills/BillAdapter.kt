package org.snapbill.app.ui.bills

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.databinding.ItemBillBinding
import org.snapbill.app.databinding.ItemBillHeaderBinding
import org.snapbill.app.ui.bindBillItem

sealed class BillListItem {
    data class Header(val title: String, val summary: String) : BillListItem()

    data class Row(val bill: Bill, val timeText: String, val position: Int) : BillListItem() {
        companion object {
            const val SINGLE = 0
            const val TOP = 1
            const val MIDDLE = 2
            const val BOTTOM = 3
        }
    }
}

class BillAdapter(private val onClick: (Bill) -> Unit) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var items: List<BillListItem> = emptyList()

    fun submit(newItems: List<BillListItem>) {
        items = newItems
        @Suppress("NotifyDataSetChanged")
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int =
        if (items[position] is BillListItem.Header) TYPE_HEADER else TYPE_ROW

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(ItemBillHeaderBinding.inflate(inflater, parent, false))
        } else {
            RowHolder(ItemBillBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is BillListItem.Header -> {
                val header = holder as HeaderHolder
                header.binding.sectionTitle.text = item.title
                header.binding.sectionSummary.text = item.summary
                header.binding.sectionSummary.visibility =
                    if (item.summary.isBlank()) View.GONE else View.VISIBLE
            }
            is BillListItem.Row -> {
                val row = holder as RowHolder
                row.binding.root.setBackgroundResource(
                    when (item.position) {
                        BillListItem.Row.SINGLE -> R.drawable.bg_bill_group_single
                        BillListItem.Row.TOP -> R.drawable.bg_bill_group_top
                        BillListItem.Row.BOTTOM -> R.drawable.bg_bill_group_bottom
                        else -> R.drawable.bg_bill_group_middle
                    }
                )
                row.binding.billDivider.visibility =
                    if (item.position == BillListItem.Row.SINGLE ||
                        item.position == BillListItem.Row.BOTTOM
                    ) View.GONE else View.VISIBLE
                bindBillItem(row.binding, item.bill, item.timeText)
                row.binding.billRow.setOnClickListener { onClick(item.bill) }
            }
        }
    }

    override fun getItemCount(): Int = items.size

    class HeaderHolder(val binding: ItemBillHeaderBinding) :
        RecyclerView.ViewHolder(binding.root)

    class RowHolder(val binding: ItemBillBinding) :
        RecyclerView.ViewHolder(binding.root)

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_ROW = 1
    }
}
