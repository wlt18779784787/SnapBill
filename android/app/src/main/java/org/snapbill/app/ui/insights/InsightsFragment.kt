package org.snapbill.app.ui.insights

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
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
import org.snapbill.app.ui.period.PeriodPickerSheet
import org.snapbill.app.ui.add.BudgetSheet
import org.snapbill.app.ui.bills.SubcategoryBillsFragment
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.installPressScale
import java.util.Calendar
import kotlin.math.abs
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
        binding.typeSwitch.apply {
            setItems(listOf("支出", "收入"))
            setSelectedIndex(0, animate = false)
            onSelectionChanged = { index ->
                type = if (index == 1) "income" else "expense"
                refresh()
            }
        }
        binding.periodTitle.setOnClickListener {
            PeriodPickerSheet.newInstance(period)
                .show(parentFragmentManager, "insightPeriodPicker")
        }
        parentFragmentManager.setFragmentResultListener(
            PeriodPickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            period = PeriodPickerSheet.readResult(bundle)
            refresh()
        }
        binding.budgetMiniCard.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag("insightBudgetSheet") == null) {
                BudgetSheet().show(parentFragmentManager, "insightBudgetSheet")
            }
        }
        binding.periodTitle.installPressScale()
        binding.budgetMiniCard.installPressScale(0.97f)
        parentFragmentManager.setFragmentResultListener(
            BudgetSheet.BUDGET_CHANGED, viewLifecycleOwner
        ) { _, _ -> refresh() }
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
        binding.periodEyebrow.text = period.label()
        binding.periodTitle.contentDescription =
            "选择时间范围，当前${period.label()}"
        val bills = BillService.getBillsByPeriod(period)
        val (total, summaries) = InsightMath.summarize(bills, type)
        val grouped = summaries.map { it.name to it.amount }
        val label = if (type == "expense") "支出" else "收入"
        binding.heroKicker.text = "${period.label()} · $label"
        binding.heroTotal.text = formatMoney(total)
        binding.heroComparison.text = when {
            type == "income" -> "${bills.count { it.type == "income" }} 笔收入"
            else -> comparisonText()
        }
        binding.heroCompareLabel.text = if (type == "income") "平均每笔" else "日均支出"
        binding.heroCompareValue.text = if (type == "income") {
            formatMoney(total / bills.count { it.type == "income" }.coerceAtLeast(1))
        } else {
            formatMoney(total / currentPeriodDays().coerceAtLeast(1))
        }
        binding.trendSubtitle.text = when {
            period.mode == PeriodMode.WEEK -> "本周${label}在周一至周日之间的分布"
            period.mode == PeriodMode.TODAY -> "今日${label}落在星期${arrayOf("一", "二", "三", "四", "五", "六", "日")[todayIndex()]}"
            else -> "${period.label()}${label}按星期一到星期日归集"
        }
        binding.trendLegend.text = if (type == "income") "收入" else "高于日均"
        binding.weeklyBars.setValues(
            weeklyShares(bills, period),
            if (period.mode == PeriodMode.WEEK) todayIndex() else -1,
            ContextCompat.getColor(
                requireContext(),
                if (type == "income") R.color.mint else R.color.theme_blue
            )
        )

        val top = grouped.firstOrNull()
        if (top == null) {
            binding.topCategoryLabel.text = "最大分类"
            binding.topCategory.text = "暂无"
            binding.topCategoryMeta.text = "记一笔后这里会出现分类占比。"
            binding.donut.setData(emptyList(), "¥0", label)
            binding.categoryContainer.visibility = View.GONE
            binding.emptyText.text = "这个时间范围还没有${label}记录。记下第一笔后，这里会出现分类占比和预算进度。"
            binding.emptyText.visibility = View.VISIBLE
        } else {
            binding.emptyText.visibility = View.GONE
            binding.categoryContainer.visibility = View.VISIBLE
            val percent = summaries.first().percent
            binding.topCategoryLabel.text = "最大${label}分类"
            binding.topCategory.text = top.first
            binding.topCategoryMeta.text = "${formatMoney(top.second)} · 占${label} $percent%"
            binding.donut.setData(
                grouped.map { it.second.toFloat() },
                formatMoney(total),
                "$label ${summaries.size} 类"
            )
            renderCategories(summaries)
        }
        renderBudget(bills.filter { it.type == "expense" }.sumOf { it.amount })
    }

    private fun renderBudget(expenseTotal: Double) {
        val budget = BudgetStore.getPeriodTotal(requireContext(), period)
        if (budget <= 0.0) {
            binding.budgetLabel.text = "本${if (period.mode == PeriodMode.YEAR) "年" else "月"}预算"
            binding.budgetValue.text = "尚未设置 · 点击设置预算"
            binding.budgetPercent.text = ""
            binding.budgetValue.setTextColor(requireContext().getColor(R.color.text_secondary))
            return
        }
        val left = budget - expenseTotal
        val usagePercent = (expenseTotal / budget * 100).roundToInt().coerceIn(0, 999)
        binding.budgetLabel.text = when {
            left < 0.0 -> "本${if (period.mode == PeriodMode.YEAR) "年" else "月"}预算 · 已超出"
            else -> "本${if (period.mode == PeriodMode.YEAR) "年" else "月"}预算"
        }
        binding.budgetValue.text = when {
            left < 0.0 -> "已超出 ${formatMoney(kotlin.math.abs(left))}"
            else -> "还剩 ${formatMoney(left)} · 已用预算 $usagePercent%"
        }
        binding.budgetValue.setTextColor(requireContext().getColor(
            if (left < 0.0) R.color.danger else R.color.text_primary
        ))
        binding.budgetPercent.text = "$usagePercent%"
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
            item.root.setOnClickListener {
                (activity as? MainActivity)?.openDetail(
                    SubcategoryBillsFragment.newInstance(
                        period, type, insight.name
                    )
                )
            }
            item.root.installPressScale(0.98f)
            container.addView(item.root)
        }
    }

    private fun comparisonText(): String {
        val current = BillService.getBillsByPeriod(period)
            .filter { it.type == "expense" }.sumOf { it.amount }
        val previous = BillService.getBillsByPeriod(period.previous())
            .filter { it.type == "expense" }.sumOf { it.amount }
        val delta = previous - current
        return when {
            delta > 0.005 -> "比上期少 ${formatMoney(delta)}"
            delta < -0.005 -> "比上期多 ${formatMoney(abs(delta))}"
            else -> "与上期持平"
        }
    }

    private fun currentPeriodDays(): Int {
        val now = Calendar.getInstance()
        return when (period.mode) {
            PeriodMode.YEAR -> now.get(Calendar.DAY_OF_YEAR)
            PeriodMode.TODAY -> 1
            PeriodMode.WEEK -> 7
            PeriodMode.CUSTOM -> {
                val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                val start = runCatching { format.parse(period.startDate)?.time }.getOrNull()
                val end = runCatching { format.parse(period.endDate)?.time }.getOrNull()
                if (start != null && end != null) {
                    ((end - start) / 86_400_000L + 1).toInt().coerceAtLeast(1)
                } else 30
            }
            else -> if (
                period.year == now.get(Calendar.YEAR) &&
                period.month == now.get(Calendar.MONTH) + 1
            ) now.get(Calendar.DAY_OF_MONTH) else now.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
    }

    private fun todayIndex(): Int =
        (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7

    private fun weeklyShares(
        bills: List<org.snapbill.app.data.Bill>,
        selectedPeriod: Period
    ): List<Float> {
        val values = FloatArray(7)
        bills.filter { it.type == type }.forEach { bill ->
            val date = org.snapbill.app.util.TimeUtils.parseBillTime(bill.billTime)
                ?.let { Calendar.getInstance().apply { time = it } } ?: return@forEach
            val weekday = (date.get(Calendar.DAY_OF_WEEK) + 5) % 7
            if (selectedPeriod.mode == PeriodMode.WEEK) {
                val startText = selectedPeriod.range().first.take(10)
                val start = org.snapbill.app.util.TimeUtils.parseBillTime("$startText 00:00")
                    ?: return@forEach
                val day = ((date.timeInMillis - start.time) / 86_400_000L).toInt()
                if (day in 0..6) values[day] += bill.amount.toFloat()
            } else {
                values[weekday] += bill.amount.toFloat()
            }
        }
        return values.toList()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
