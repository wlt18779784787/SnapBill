package org.snapbill.app.ui.home

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.BillService
import org.snapbill.app.databinding.FragmentHomeBinding
import org.snapbill.app.databinding.ItemBillBinding
import org.snapbill.app.ui.bindBillItem
import org.snapbill.app.ui.add.AddImageFragment
import org.snapbill.app.ui.add.AddTextFragment
import org.snapbill.app.util.formatMoney

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)

        binding.btnAddText.setOnClickListener {
            (activity as? MainActivity)?.openDetail(AddTextFragment())
        }
        binding.btnAddImage.setOnClickListener {
            (activity as? MainActivity)?.openDetail(AddImageFragment())
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val todayExpense = BillService.getBillsByRange("today")
            .filter { it.type == "expense" }
            .sumOf { it.amount }
        val monthExpense = BillService.getBillsByRange("month")
            .filter { it.type == "expense" }
            .sumOf { it.amount }

        binding.todayExpenseText.text = formatMoney(todayExpense)
        binding.monthExpenseText.text = formatMoney(monthExpense)

        val recent = BillService.getRecentBills(4)
        binding.recentContainer.removeAllViews()
        if (recent.isEmpty()) {
            binding.recentCard.visibility = View.GONE
            binding.emptyRecentText.visibility = View.VISIBLE
            return
        }
        binding.recentCard.visibility = View.VISIBLE
        binding.emptyRecentText.visibility = View.GONE
        recent.forEachIndexed { index, bill ->
            val item = ItemBillBinding.inflate(layoutInflater, binding.recentContainer, false)
            bindBillItem(item, bill)
            item.billDivider.visibility = if (index == recent.lastIndex) View.GONE else View.VISIBLE
            item.billRow.setOnClickListener {
                (activity as? MainActivity)?.selectTab(R.id.nav_bills)
            }
            binding.recentContainer.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
