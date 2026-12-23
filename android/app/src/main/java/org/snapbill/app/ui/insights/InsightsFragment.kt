package org.snapbill.app.ui.insights

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.BillService
import org.snapbill.app.data.BudgetStore
import org.snapbill.app.data.InsightCategory
import org.snapbill.app.data.InsightMath
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.FragmentInsightsBinding
import org.snapbill.app.databinding.ItemInsightCategoryBinding
import org.snapbill.app.ui.widget.SlidingSegmentView
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney
import kotlin.math.roundToInt

class InsightsFragment : Fragment(R.layout.fragment_insights) {

    private var _binding: FragmentInsightsBinding? = null
    private val binding get() = _binding!!
    private var period = Period.current()
    private var type = "expense"
    private var typeSwitch: SlidingSegmentView? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentInsightsBinding.bind(view)
        val switch = SlidingSegmentView(requireContext()).apply {
            setItems(listOf("支出", "收入"))
            setSelectedIndex(0, animate = false)
            onSelectionChanged = { index ->
                type = if (index == 1) "income" else "expense"
                refresh()
            }
        }
        typeSwitch = switch
        binding.typeSwitch.addView(
            switch,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        )
        binding.previousPeriod.setOnClickListener {
            period = period.previous()
            refresh()
        }
        binding.nextPeriod.setOnClickListener {
            period = period.next()
            refresh()
        }
        parentFragmentManager.setFragmentResultListener(
            MainActivity.KEY_BILLS_CHANGED, viewLifecycleOwner
        ) { _, _ -> refresh() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        if (_binding == null) return
        binding.periodTitle.text = if (period.mode == PeriodMode.YEAR) {
            "${period.year}年"
        } else {
            "${period.month}月"
        }
        val bills = BillService.getBillsByPeriod(period)
        val (total, summaries) = InsightMath.summarize(bills, type)
        val grouped = summaries.map { it.name to it.amount }
        val label = if (type == "expense") "支出" else "收入"
        binding.heroKicker.text = "${period.label()} · $label"
        binding.heroTotal.text = formatMoney(total)

        val top = grouped.firstOrNull()
        if (top == null) {
            binding.topCategoryLabel.text = "最大分类"
            binding.topCategory.text = "暂无"
            binding.topCategoryMeta.text = "记一笔后这里会出现分类占比。"
            binding.donut.setData(emptyList(), "¥0", label)
            binding.categoryContainer.visibility = View.GONE
            binding.emptyText.visibility = View.VISIBLE
        } else {
            binding.emptyText.visibility = View.GONE
            binding.categoryContainer.visibility = View.VISIBLE
            val percent = summaries.first().percent
            binding.topCategoryLabel.text = "最大${label}分类"
            binding.topCategory.text = top.first
            binding.topCategoryMeta.text = "${formatMoney(top.second)} · 占${label} $percent%"
            binding.donut.setData(grouped.map { it.second.toFloat() }, formatMoney(total), label)
            renderCategories(summaries)
        }
        renderBudget(total)
    }

    private fun renderBudget(total: Double) {
        val budget = BudgetStore.getPeriodTotal(requireContext(), period)
        if (budget <= 0.0) {
            binding.budgetLabel.text = "本${if (period.mode == PeriodMode.YEAR) "年" else "月"}预算"
            binding.budgetValue.text = "尚未设置"
            binding.budgetPercent.text = ""
            return
        }
        val left = budget - total
        binding.budgetLabel.text = when {
            type == "income" -> "收入占预算"
            left < 0.0 -> "预算已超出"
            else -> "预算还剩"
        }
        binding.budgetValue.text = formatMoney(kotlin.math.abs(left))
        binding.budgetValue.setTextColor(requireContext().getColor(
            if (left < 0.0) R.color.danger else R.color.text_primary
        ))
        binding.budgetPercent.text = "${(total / budget * 100).roundToInt().coerceIn(0, 999)}%"
    }

    private fun renderCategories(groups: List<InsightCategory>) {
        val container = _binding?.categoryContainer ?: return
        container.removeAllViews()
        groups.forEach { insight ->
            val item = ItemInsightCategoryBinding.inflate(layoutInflater, container, false)
            item.categoryIcon.setImageResource(categoryIcon(insight.name))
            item.categoryName.text = insight.name
            item.categoryMeta.text = "${insight.percent}% · 可回到账单继续查看明细"
            item.categoryAmount.text = formatMoney(insight.amount)
            item.categoryProgress.progress = insight.percent
            container.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
