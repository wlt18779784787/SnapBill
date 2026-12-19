package org.snapbill.app.ui.bills

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import org.snapbill.app.data.Bill
import org.snapbill.app.databinding.ItemBillBinding
import org.snapbill.app.ui.bindBillItem

class BillAdapter(private val onClick: (Bill) -> Unit) :
    RecyclerView.Adapter<BillAdapter.Holder>() {

    private var items: List<Bill> = emptyList()

    fun submit(newItems: List<Bill>) {
        items = newItems
        @Suppress("NotifyDataSetChanged")
        notifyDataSetChanged()
    }

    class Holder(val binding: ItemBillBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemBillBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val bill = items[position]
        bindBillItem(holder.binding, bill)
        holder.binding.billDivider.visibility =
            if (position == items.lastIndex) View.GONE else View.VISIBLE
        holder.binding.billRow.setOnClickListener { onClick(bill) }
    }

    override fun getItemCount(): Int = items.size
}
