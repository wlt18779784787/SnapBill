package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.BillService
import org.snapbill.app.databinding.FragmentBillListBinding
import org.snapbill.app.ui.add.AddTextFragment
import org.snapbill.app.util.formatMoney

class BillListFragment : Fragment(R.layout.fragment_bill_list) {

    private var _binding: FragmentBillListBinding? = null
    private val binding get() = _binding!!

    private var currentRange = "month"
    private lateinit var adapter: BillAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentBillListBinding.bind(view)

        adapter = BillAdapter { bill ->
            (activity as? MainActivity)?.openDetail(BillEditFragment.newInstance(bill.id))
        }
        binding.billRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.billRecycler.adapter = adapter

        val initialButtonId = when (currentRange) {
            "today" -> R.id.btnRangeToday
            "week" -> R.id.btnRangeWeek
            "year" -> R.id.btnRangeYear
            else -> R.id.btnRangeMonth
        }
        binding.rangeGroup.check(initialButtonId)
        binding.rangeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            currentRange = when (checkedId) {
                R.id.btnRangeToday -> "today"
                R.id.btnRangeWeek -> "week"
                R.id.btnRangeYear -> "year"
                else -> "month"
            }
            refresh()
        }

        binding.btnGoAdd.setOnClickListener {
            (activity as? MainActivity)?.openDetail(AddTextFragment())
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val bills = BillService.getBillsByRange(currentRange)
        adapter.submit(bills)

        val label = when (currentRange) {
            "today" -> "今日"
            "week" -> "本周"
            "year" -> "本年"
            else -> "本月"
        }
        val expense = bills.filter { it.type == "expense" }.sumOf { it.amount }
        val income = bills.filter { it.type == "income" }.sumOf { it.amount }
        binding.summaryText.text =
            "$label 共 ${bills.size} 笔 · 支出 ${formatMoney(expense)} · 收入 ${formatMoney(income)}"

        if (bills.isEmpty()) {
            binding.billRecycler.visibility = View.GONE
            binding.emptyState.visibility = View.VISIBLE
        } else {
            binding.billRecycler.visibility = View.VISIBLE
            binding.emptyState.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.billRecycler.adapter = null
        _binding = null
    }
}
