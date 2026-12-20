package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.databinding.FragmentPendingBillsBinding
import org.snapbill.app.databinding.ItemPendingBillBinding
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney

class PendingBillsFragment : Fragment(R.layout.fragment_pending_bills) {
    private var _binding: FragmentPendingBillsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPendingBillsBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) refresh()
    }

    private fun refresh() {
        val pending = PendingBillService.getAll()
        binding.pendingContainer.removeAllViews()
        binding.pendingSubtitle.text = if (pending.isEmpty()) {
            "暂无待确认账单"
        } else {
            "${pending.size} 笔账单等待确认"
        }
        pending.forEach { item ->
            val row = ItemPendingBillBinding.inflate(layoutInflater, binding.pendingContainer, false)
            row.rowIcon.setImageResource(categoryIcon(item.category))
            row.rowTitle.text = item.merchant.ifBlank { item.sourceApp }
            row.rowSubtitle.text = buildString {
                append(item.category)
                if (item.subcategory.isNotBlank()) append(" · ${item.subcategory}")
                append("  ·  ${item.paymentMethod}")
            }
            row.rowAmount.text = formatMoney(item.amount)
            row.root.setOnClickListener {
                (activity as? MainActivity)?.openDetail(
                    PendingBillEditFragment.newInstance(item.id)
                )
            }
            binding.pendingContainer.addView(row.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
