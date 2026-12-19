package org.snapbill.app.ui.stats

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.CategoryStat
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.FragmentStatsBinding
import org.snapbill.app.databinding.ItemCategoryStatBinding
import org.snapbill.app.databinding.ItemMonthStatBinding
import org.snapbill.app.ui.period.PeriodPickerSheet
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney
import kotlin.math.roundToInt

class StatsFragment : Fragment(R.layout.fragment_stats) {

    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!

    private var period: Period = Period.current()
    private var statType: String = "expense"

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentStatsBinding.bind(view)

        savedInstanceState?.let {
            val mode = runCatching {
                PeriodMode.valueOf(it.getString(STATE_MODE) ?: PeriodMode.MONTH.name)
            }.getOrDefault(PeriodMode.MONTH)
            period = Period(
                mode = mode,
                year = it.getInt(STATE_YEAR, period.year),
                month = it.getInt(STATE_MONTH, period.month)
            )
            statType = it.getString(STATE_STAT_TYPE, "expense")
        }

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

        binding.analysisGroup.check(
            if (statType == "income") R.id.btnAnalyzeIncome else R.id.btnAnalyzeExpense
        )
        binding.analysisGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val newType = if (checkedId == R.id.btnAnalyzeIncome) "income" else "expense"
            if (statType != newType) {
                statType = newType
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
        outState.putString(STATE_STAT_TYPE, statType)
    }

    private fun refresh() {
        val stats = BillService.getCategoryStats(period)
        val totalIncome = stats.sumOf { it.income }
        val totalExpense = stats.sumOf { it.expense }

        binding.periodLabel.text = period.label()
        binding.balanceText.text = formatMoney(totalIncome - totalExpense)
        binding.totalIncomeText.text = formatMoney(totalIncome)
        binding.totalExpenseText.text = formatMoney(totalExpense)

        val yearBills =
            if (period.mode == PeriodMode.YEAR) BillService.getBillsByPeriod(period)
            else emptyList()
        updateMonthly(yearBills)
        updateCategories(stats)
    }

    private fun updateCategories(stats: List<CategoryStat>) {
        val isExpense = statType == "expense"
        val rows = stats.mapNotNull { stat ->
            val amount = if (isExpense) stat.expense else stat.income
            if (amount > 0.0) stat.category to amount else null
        }.sortedByDescending { it.second }

        val total = rows.sumOf { it.second }
        binding.statsContainer.removeAllViews()
        binding.emptyStatsText.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        binding.emptyStatsText.text =
            if (isExpense) "该时间段暂无支出数据" else "该时间段暂无收入数据"

        rows.forEach { (category, amount) ->
            val item = ItemCategoryStatBinding.inflate(
                layoutInflater, binding.statsContainer, false
            )
            item.statIcon.setImageResource(categoryIcon(category))
            item.statCategory.text = category
            item.statAmount.text = formatMoney(amount)

            val percentValue = if (total > 0.0) amount / total * 100 else 0.0
            val percentInt = if (percentValue > 0.0) {
                percentValue.roundToInt().coerceIn(1, 100)
            } else 0
            item.statPercent.text = when {
                percentValue > 0.0 && percentValue < 1.0 -> "<1%"
                else -> "${percentValue.roundToInt()}%"
            }
            item.statProgress.setProgressCompat(percentInt, false)

            binding.statsContainer.addView(item.root)
        }
    }

    private fun updateMonthly(bills: List<Bill>) {
        if (period.mode != PeriodMode.YEAR) {
            binding.monthlySection.visibility = View.GONE
            return
        }
        binding.monthlySection.visibility = View.VISIBLE
        binding.monthlyContainer.removeAllViews()

        val expenseByMonth = DoubleArray(12)
        val incomeByMonth = DoubleArray(12)
        bills.forEach { bill ->
            val month = bill.billTime.substring(5, 7).toIntOrNull() ?: return@forEach
            if (month !in 1..12) return@forEach
            if (bill.type == "income") {
                incomeByMonth[month - 1] += bill.amount
            } else {
                expenseByMonth[month - 1] += bill.amount
            }
        }

        val activeMonths = (1..12).filter {
            expenseByMonth[it - 1] > 0.0 || incomeByMonth[it - 1] > 0.0
        }
        binding.emptyMonthlyText.visibility =
            if (activeMonths.isEmpty()) View.VISIBLE else View.GONE

        val maxExpense = expenseByMonth.maxOrNull() ?: 0.0
        activeMonths.forEach { month ->
            val expense = expenseByMonth[month - 1]
            val income = incomeByMonth[month - 1]
            val item = ItemMonthStatBinding.inflate(
                layoutInflater, binding.monthlyContainer, false
            )
            item.monthStatName.text = "${month}月"
            val parts = ArrayList<String>(2)
            if (expense > 0.0) parts.add("支出 ${formatMoney(expense)}")
            if (income > 0.0) parts.add("收入 ${formatMoney(income)}")
            item.monthStatAmount.text = parts.joinToString(" · ")

            val percent = if (maxExpense > 0.0) {
                (expense / maxExpense * 100).roundToInt()
                    .coerceIn(if (expense > 0.0) 1 else 0, 100)
            } else 0
            item.monthStatProgress.setProgressCompat(percent, false)
            binding.monthlyContainer.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val STATE_MODE = "period_mode"
        private const val STATE_YEAR = "period_year"
        private const val STATE_MONTH = "period_month"
        private const val STATE_STAT_TYPE = "stat_type"
    }
}
