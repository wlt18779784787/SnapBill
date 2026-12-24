package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.BudgetStore
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.FragmentBillListBinding
import org.snapbill.app.ui.add.BudgetSheet
import org.snapbill.app.ui.period.PeriodPickerSheet
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.installPressScale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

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

        adapter = BillAdapter(daily = true, onDelete = { bill ->
            confirmBillDeletion(bill) { refresh() }
        }) { bill ->
            (activity as? MainActivity)?.openDetail(BillEditFragment.newInstance(bill.id))
        }
        binding.billRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.billRecycler.adapter = adapter

        binding.periodPicker.setOnClickListener {
            PeriodPickerSheet.newInstance(period)
                .show(parentFragmentManager, "periodPicker")
        }
        parentFragmentManager.setFragmentResultListener(
            PeriodPickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            period = PeriodPickerSheet.readResult(bundle)
            binding.viewSegment.setSelectedIndex(currentQuickIndex(), animate = false)
            refresh()
        }

        binding.viewSegment.setItems(listOf("今天", "本周", "本月", "今年"))
        binding.viewSegment.setSelectedIndex(currentQuickIndex(), animate = false)
        binding.viewSegment.onSelectionChanged = { index ->
            adapter.closeActions()
            period = when (index) {
                0 -> Period.current(PeriodMode.TODAY)
                1 -> Period.current(PeriodMode.WEEK)
                3 -> Period.current(PeriodMode.YEAR)
                else -> Period.current(PeriodMode.MONTH)
            }
            binding.billRecycler.scrollToPosition(0)
            refresh()
        }

        binding.pendingBillsCard.setOnClickListener {
            (activity as? MainActivity)?.openDetail(PendingBillsFragment())
        }
        binding.budgetOverview.setOnClickListener { showBudgetSheet() }
        binding.emptyAddButton.setOnClickListener { showQuickAdd() }
        binding.emptyMonthButton.setOnClickListener {
            period = Period.current()
            binding.viewSegment.setSelectedIndex(2, animate = false)
            refresh()
        }
        listOf(
            binding.periodPicker, binding.budgetOverview, binding.pendingBillsCard,
            binding.emptyAddButton, binding.emptyMonthButton
        ).forEach { it.installPressScale() }

        parentFragmentManager.setFragmentResultListener(
            MainActivity.KEY_BILLS_CHANGED, viewLifecycleOwner
        ) { _, _ -> refresh() }
        parentFragmentManager.setFragmentResultListener(
            BudgetSheet.BUDGET_CHANGED, viewLifecycleOwner
        ) { _, _ -> refresh() }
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

    private fun currentQuickIndex(): Int = when (period.mode) {
        PeriodMode.TODAY -> 0
        PeriodMode.WEEK -> 1
        PeriodMode.YEAR -> 3
        else -> 2
    }

    private fun refresh() {
        if (_binding == null) return
        val pendingCount = PendingBillService.count()
        binding.pendingBillsCount.text = "$pendingCount 笔"
        binding.pendingBillsTitle.text = "$pendingCount 笔支付等待确认"
        binding.pendingBillsCard.visibility = if (pendingCount > 0) View.VISIBLE else View.GONE

        val bills = BillService.getBillsByPeriod(period)
        adapter.submit(buildBillItems(bills, period))

        val expense = bills.filter { it.type == "expense" }.sumOf { it.amount }
        val income = bills.filter { it.type == "income" }.sumOf { it.amount }
        val balance = income - expense
        val totalBudget = BudgetStore.getPeriodTotal(requireContext(), period)
        val hasBudget = totalBudget > 0.0
        val remaining = totalBudget - expense

        val now = Calendar.getInstance()
        binding.dateEyebrow.text = SimpleDateFormat(
            "yyyy年M月d日 · EEEE", Locale.SIMPLIFIED_CHINESE
        ).format(now.time)
        binding.periodPicker.contentDescription =
            "选择时间范围，当前${period.label()}"
        val periodLabel = when {
            period.mode == PeriodMode.YEAR -> "全年"
            period.mode == PeriodMode.TODAY -> "今日"
            period.mode == PeriodMode.WEEK -> "本周"
            period.mode == PeriodMode.CUSTOM -> "区间"
            isCurrentMonth() -> "本月"
            else -> "该月"
        }
        if (hasBudget) {
            binding.heroBalanceLabel.text = "${periodLabel}预算还剩"
            binding.budgetExpense.text = when {
                remaining < 0.0 -> "−" + formatMoney(abs(remaining))
                else -> formatMoney(remaining)
            }
            binding.budgetExpense.setTextColor(requireContext().getColor(
                if (remaining < 0.0) R.color.white else R.color.mint
            ))
        } else {
            binding.heroBalanceLabel.text = "${periodLabel}结余"
            binding.budgetExpense.text = formatSignedBalance(balance)
            binding.budgetExpense.setTextColor(requireContext().getColor(
                if (balance < 0.0) R.color.white else R.color.mint
            ))
        }
        binding.heroBudgetChip.text =
            if (hasBudget) "预算 ${formatPlainMoney(totalBudget)}" else "设置预算"
        binding.heroExpenseLabel.text = when (period.mode) {
            PeriodMode.YEAR -> "全年支出"
            PeriodMode.TODAY -> "今日支出"
            PeriodMode.WEEK -> "本周支出"
            PeriodMode.CUSTOM -> "区间支出"
            PeriodMode.MONTH -> if (isCurrentMonth()) "本月支出" else "该月支出"
        }
        binding.heroExpense.text = formatMoney(expense)
        binding.budgetIncome.text = formatMoney(income)

        if (period.mode == PeriodMode.YEAR) {
            binding.heroDays.text = "${bills.size} 笔"
        } else if (period.mode == PeriodMode.MONTH) {
            val daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH)
            val day = if (isCurrentMonth()) now.get(Calendar.DAY_OF_MONTH) else daysInMonth
            binding.heroDays.text = "$day / $daysInMonth 天"
        } else {
            binding.heroDays.text = "${rangeDays()} 天"
        }

        val progress = if (hasBudget) (expense / totalBudget).coerceIn(0.0, 1.0) else 0.0
        binding.budgetProgress.progress = (progress * 1000).roundToInt()
        binding.heroBudgetPct.text = if (hasBudget) {
            String.format(Locale.US, "%.1f%%", (expense / totalBudget * 100).coerceIn(0.0, 999.0))
        } else {
            "未设置"
        }
        binding.heroBudgetLeftLabel.text = when {
            !hasBudget -> "设置预算后显示剩余额度"
            remaining < 0.0 -> "已超出 ${formatMoney(abs(remaining))}"
            else -> "已支出 ${formatMoney(expense)}"
        }

        binding.listSectionTitle.text = when (period.mode) {
            PeriodMode.YEAR -> "全年记录"
            PeriodMode.TODAY -> "今日记录"
            PeriodMode.WEEK -> "本周记录"
            PeriodMode.CUSTOM -> "区间记录"
            else -> monthQuickLabel() + "记录"
        }
        renderState(bills)
    }

    private fun renderState(bills: List<Bill>) {
        val empty = bills.isEmpty()
        binding.emptyState.visibility = if (empty) View.VISIBLE else View.GONE
        binding.contentSection.visibility = if (empty) View.GONE else View.VISIBLE
        if (empty) {
            binding.emptySubtitle.text =
                "「${period.label()}」还没有账单。记下第一笔后，金额、分类和趋势会自动出现在这里。"
        }
    }

    private fun showBudgetSheet() {
        if (parentFragmentManager.findFragmentByTag(TAG_BUDGET) != null) return
        BudgetSheet().show(parentFragmentManager, TAG_BUDGET)
    }

    private fun showQuickAdd() {
        if (parentFragmentManager.findFragmentByTag(TAG_QUICK_ADD) != null) return
        org.snapbill.app.ui.add.QuickAddSheet().show(parentFragmentManager, TAG_QUICK_ADD)
    }

    private fun isCurrentMonth(): Boolean {
        val now = Calendar.getInstance()
        return period.mode == PeriodMode.MONTH &&
            period.year == now.get(Calendar.YEAR) &&
            period.month == now.get(Calendar.MONTH) + 1
    }

    private fun monthQuickLabel(): String =
        if (isCurrentMonth()) "本月" else "${period.month}月"

    private fun rangeDays(): Int {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val start = runCatching { format.parse(period.startDate)?.time }.getOrNull() ?: return 1
        val end = runCatching { format.parse(period.endDate.ifBlank { period.startDate })?.time }
            .getOrNull() ?: start
        return ((end - start) / 86_400_000L + 1).toInt().coerceAtLeast(1)
    }

    private fun formatPlainMoney(value: Double): String {
        val rounded = (value * 100).roundToLong() / 100.0
        return "¥" + String.format(Locale.US, "%,.0f", rounded)
    }

    private fun formatSignedBalance(value: Double): String =
        (if (value < 0) "−" else "") + formatMoney(abs(value))

    override fun onDestroyView() {
        super.onDestroyView()
        binding.billRecycler.adapter = null
        _binding = null
    }

    companion object {
        private const val STATE_MODE = "period_mode"
        private const val STATE_YEAR = "period_year"
        private const val STATE_MONTH = "period_month"
        private const val TAG_BUDGET = "budgetSheet"
        private const val TAG_QUICK_ADD = "billListQuickAdd"
    }
}
