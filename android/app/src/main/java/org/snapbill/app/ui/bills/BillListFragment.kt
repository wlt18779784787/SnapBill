package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.FragmentBillListBinding
import org.snapbill.app.ui.add.AddTextFragment
import org.snapbill.app.ui.period.PeriodPickerSheet
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.formatMoney

class BillListFragment : Fragment(R.layout.fragment_bill_list) {

    private var _binding: FragmentBillListBinding? = null
    private val binding get() = _binding!!

    private var period: Period = Period.current()
    private lateinit var adapter: BillAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentBillListBinding.bind(view)

        savedInstanceState?.let {
            val mode = runCatching {
                PeriodMode.valueOf(it.getString(STATE_MODE) ?: PeriodMode.MONTH.name)
            }.getOrDefault(PeriodMode.MONTH)
            period = Period(
                mode = mode,
                year = it.getInt(STATE_YEAR, period.year),
                month = it.getInt(STATE_MONTH, period.month)
            )
        }

        adapter = BillAdapter { bill ->
            (activity as? MainActivity)?.openDetail(BillEditFragment.newInstance(bill.id))
        }
        binding.billRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.billRecycler.adapter = adapter

        binding.modeGroup.check(
            if (period.mode == PeriodMode.YEAR) R.id.btnModeYear else R.id.btnModeMonth
        )
        binding.modeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val newMode =
                if (checkedId == R.id.btnModeYear) PeriodMode.YEAR else PeriodMode.MONTH
            if (period.mode != newMode) {
                period = period.withMode(newMode)
                refresh()
            }
        }

        binding.btnPrev.setOnClickListener {
            period = period.previous()
            refresh()
        }
        binding.btnNext.setOnClickListener {
            period = period.next()
            refresh()
        }
        binding.periodPicker.setOnClickListener {
            PeriodPickerSheet.newInstance(period)
                .show(parentFragmentManager, "periodPicker")
        }
        parentFragmentManager.setFragmentResultListener(
            PeriodPickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            period = PeriodPickerSheet.readResult(bundle)
            val targetId =
                if (period.mode == PeriodMode.YEAR) R.id.btnModeYear else R.id.btnModeMonth
            if (binding.modeGroup.checkedButtonId != targetId) {
                binding.modeGroup.check(targetId)
            }
            refresh()
        }

        binding.btnAdd.setOnClickListener { openAdd() }
        binding.btnGoAdd.setOnClickListener { openAdd() }
    }

    private fun openAdd() {
        (activity as? MainActivity)?.openDetail(AddTextFragment())
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_MODE, period.mode.name)
        outState.putInt(STATE_YEAR, period.year)
        outState.putInt(STATE_MONTH, period.month)
    }

    private fun refresh() {
        val bills = BillService.getBillsByPeriod(period)
        adapter.submit(buildItems(bills))

        val expense = bills.filter { it.type == "expense" }.sumOf { it.amount }
        val income = bills.filter { it.type == "income" }.sumOf { it.amount }

        binding.periodLabel.text = period.label()
        binding.summaryExpense.text = formatMoney(expense)
        binding.summarySubtitle.text =
            "收入 ${formatMoney(income)} · 结余 ${formatMoney(income - expense)} · 共 ${bills.size} 笔"

        if (bills.isEmpty()) {
            binding.emptyState.visibility = View.VISIBLE
            binding.emptySubtitle.text = "「${period.label()}」还没有账单记录"
        } else {
            binding.emptyState.visibility = View.GONE
        }
    }

    private fun buildItems(bills: List<Bill>): List<BillListItem> {
        if (bills.isEmpty()) return emptyList()

        val grouped = LinkedHashMap<String, MutableList<Bill>>()
        for (bill in bills) {
            val key =
                if (period.mode == PeriodMode.MONTH) bill.billTime.take(10)
                else bill.billTime.take(7)
            grouped.getOrPut(key) { mutableListOf() }.add(bill)
        }

        val items = ArrayList<BillListItem>()
        for ((key, group) in grouped) {
            val title = if (period.mode == PeriodMode.MONTH) {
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
            items.add(BillListItem.Header(title, summaryParts.joinToString(" · ")))

            group.forEachIndexed { index, bill ->
                val position = when {
                    group.size == 1 -> BillListItem.Row.SINGLE
                    index == 0 -> BillListItem.Row.TOP
                    index == group.lastIndex -> BillListItem.Row.BOTTOM
                    else -> BillListItem.Row.MIDDLE
                }
                val timeText = if (period.mode == PeriodMode.MONTH) {
                    TimeUtils.formatHm(bill.billTime)
                } else {
                    TimeUtils.formatMonthDayHm(bill.billTime)
                }
                items.add(BillListItem.Row(bill, timeText, position))
            }
        }
        return items
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.billRecycler.adapter = null
        _binding = null
    }

    companion object {
        private const val STATE_MODE = "period_mode"
        private const val STATE_YEAR = "period_year"
        private const val STATE_MONTH = "period_month"
    }
}
