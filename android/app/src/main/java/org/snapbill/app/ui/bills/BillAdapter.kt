package org.snapbill.app.ui.bills

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import org.snapbill.app.data.Bill
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.ItemBillBinding
import org.snapbill.app.databinding.ItemBillHeaderBinding
import org.snapbill.app.ui.bindBillItem
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.formatMoney

sealed class BillListItem {
    data class Header(val title: String, val summary: String, val key: String) : BillListItem()

    data class Row(val bill: Bill, val timeText: String, val position: Int) : BillListItem() {
        companion object {
            const val SINGLE = 0
            const val TOP = 1
            const val MIDDLE = 2
            const val BOTTOM = 3
        }
    }
}

fun buildBillItems(bills: List<Bill>, period: Period): List<BillListItem> =
    groupBills(bills, daily = period.mode == PeriodMode.MONTH)

internal fun groupBills(bills: List<Bill>, daily: Boolean): List<BillListItem> {
    if (bills.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<String, MutableList<Bill>>()
    for (bill in bills) {
        val key = if (daily) bill.billTime.take(10)
        else bill.billTime.take(7)
        grouped.getOrPut(key) { mutableListOf() }.add(bill)
    }

    val items = ArrayList<BillListItem>()
    for ((key, group) in grouped) {
        val title = if (daily) {
            TimeUtils.daySectionLabel(group.first().billTime)
        } else {
            val month = key.substring(5, 7).toIntOrNull() ?: 0
            "${month}月"
        }

        val expense = group.filter { it.type == "expense" }.sumOf { it.amount }
        val income = group.filter { it.type == "income" }.sumOf { it.amount }
        val summaryParts = ArrayList<String>(2)
        if (expense > 0) summaryParts.add("支出 ${formatMoney(expense)}")
        if (income > 0) summaryParts.add("收入 ${formatMoney(income)}")
        items.add(BillListItem.Header(title, summaryParts.joinToString(" · "), key))

        group.forEachIndexed { index, bill ->
            val position = when {
                group.size == 1 -> BillListItem.Row.SINGLE
                index == 0 -> BillListItem.Row.TOP
                index == group.lastIndex -> BillListItem.Row.BOTTOM
                else -> BillListItem.Row.MIDDLE
            }
            val timeText = if (daily) {
                TimeUtils.formatHm(bill.billTime)
            } else {
                TimeUtils.formatMonthDayHm(bill.billTime)
            }
            items.add(BillListItem.Row(bill, timeText, position))
        }
    }
    return items
}

internal fun visibleBillItems(allItems: List<BillListItem>, collapsed: Set<String>): List<BillListItem> {
    var expanded = true
    return if (collapsed.isEmpty()) allItems else allItems.filter { item ->
        when (item) {
            is BillListItem.Header -> {
                expanded = item.key !in collapsed
                true
            }
            is BillListItem.Row -> expanded
        }
    }
}

class BillAdapter(
    private val daily: Boolean,
    private val onDelete: (Bill) -> Unit,
    private val onClick: (Bill) -> Unit
) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var items: List<BillListItem> = emptyList()

    private var activeRow: BillSwipeRow? = null
    private var allItems: List<BillListItem> = emptyList()
    private val collapsed = mutableSetOf<String>()

    private val onScroll = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            if (newState != RecyclerView.SCROLL_STATE_IDLE) closeActions()
        }
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        recyclerView.addOnScrollListener(onScroll)
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        recyclerView.removeOnScrollListener(onScroll)
        closeActions()
    }

    fun closeActions() {
        activeRow?.close()
        activeRow = null
    }

    fun submit(newItems: List<BillListItem>) {
        val first = newItems.firstOrNull() as? BillListItem.Header
        allItems = if (daily && first?.key?.length == 7) {
            groupBills(newItems.mapNotNull { (it as? BillListItem.Row)?.bill }, daily = true)
        } else newItems
        updateVisibleItems()
    }

    private fun updateVisibleItems() {
        closeActions()
        items = visibleBillItems(allItems, collapsed)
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
            val binding = ItemBillBinding.inflate(inflater, parent, false)
            RowHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is BillListItem.Header -> {
                val header = holder as HeaderHolder
                if (daily) {
                    val folded = item.key in collapsed
                    header.binding.sectionArrow.visibility = View.VISIBLE
                    header.binding.sectionArrow.rotation = if (folded) -90f else 0f
                    header.binding.sectionArrow.contentDescription = if (folded) "展开" else "折叠"
                    header.binding.root.setOnClickListener {
                        if (!collapsed.add(item.key)) collapsed.remove(item.key)
                        updateVisibleItems()
                    }
                }
                header.binding.sectionTitle.text = item.title
                header.binding.sectionSummary.text = item.summary
                header.binding.sectionSummary.visibility =
                    if (item.summary.isBlank()) View.GONE else View.VISIBLE
            }
            is BillListItem.Row -> {
                val row = (holder as RowHolder).binding
                row.root.close(animate = false)
                row.root.groupPosition = item.position
                row.billDivider.visibility = when (item.position) {
                    BillListItem.Row.SINGLE, BillListItem.Row.BOTTOM -> View.GONE
                    else -> View.VISIBLE
                }
                bindBillItem(row, item.bill, item.timeText)
                row.root.onDrag = {
                    if (activeRow !== row.root) closeActions()
                    activeRow = row.root
                }
                row.billRow.setOnClickListener {
                    if (activeRow?.revealed == true) closeActions() else onClick(item.bill)
                }
                row.edit.setOnClickListener {
                    closeActions()
                    onClick(item.bill)
                }
                row.delete.setOnClickListener {
                    closeActions()
                    onDelete(item.bill)
                }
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
