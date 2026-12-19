package org.snapbill.app.ui.stats

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.R
import org.snapbill.app.data.BillService
import org.snapbill.app.databinding.FragmentStatsBinding
import org.snapbill.app.databinding.ItemCategoryStatBinding
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney
import kotlin.math.roundToInt

class StatsFragment : Fragment(R.layout.fragment_stats) {

    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentStatsBinding.bind(view)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val stats = BillService.getCategoryStats("month")
        val totalIncome = stats.sumOf { it.income }
        val totalExpense = stats.sumOf { it.expense }

        binding.totalIncomeText.text = formatMoney(totalIncome)
        binding.totalExpenseText.text = formatMoney(totalExpense)
        binding.balanceText.text = formatMoney(totalIncome - totalExpense)
        binding.monthLabel.text = "本月\n${TimeUtils.currentYearMonthLabel()}"

        binding.statsContainer.removeAllViews()
        binding.emptyStatsText.visibility = if (stats.isEmpty()) View.VISIBLE else View.GONE

        stats.forEach { stat ->
            val item = ItemCategoryStatBinding.inflate(layoutInflater, binding.statsContainer, false)
            item.statIcon.setImageResource(categoryIcon(stat.category))
            item.statCategory.text = stat.category
            item.statAmount.text = formatMoney(stat.total)

            val useExpense = stat.expense > 0.0
            val part = if (useExpense) stat.expense else stat.income
            val denominator = if (useExpense) totalExpense else totalIncome
            val percent = if (denominator > 0.0) {
                (part / denominator * 100).roundToInt().coerceIn(1, 100)
            } else 0
            item.statProgress.setProgressCompat(percent, false)

            binding.statsContainer.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
