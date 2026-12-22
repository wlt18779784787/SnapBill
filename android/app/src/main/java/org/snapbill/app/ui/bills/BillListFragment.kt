package org.snapbill.app.ui.bills

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.BudgetMath
import org.snapbill.app.data.BudgetStore
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.DialogSetBudgetBinding
import org.snapbill.app.databinding.FragmentBillListBinding
import org.snapbill.app.databinding.ItemCategoryGroupBinding
import org.snapbill.app.databinding.ItemSubcategoryRowBinding
import org.snapbill.app.ui.period.PeriodPickerSheet
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney
import kotlin.math.roundToInt
import kotlin.math.roundToLong

class BillListFragment : Fragment(R.layout.fragment_bill_list) {

    private var _binding: FragmentBillListBinding? = null
    private val binding get() = _binding!!

    private var period: Period = Period.current()
    private var viewMode: String = "list"            // "list" or "category"
    private var categoryType: String = "expense"     // "expense" or "income"
    private val expandedCategories = LinkedHashSet<String>()
    private var currentBills: List<Bill> = emptyList()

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
            viewMode = if (it.getString(STATE_VIEW_MODE) == "category") "category" else "list"
            categoryType = if (it.getString(STATE_CATEGORY_TYPE) == "income") "income" else "expense"
        }

        adapter = BillAdapter { bill ->
            (activity as? MainActivity)?.openDetail(BillEditFragment.newInstance(bill.id))
        }
        binding.billRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.billRecycler.adapter = adapter
        attachBillSwipeDelete(binding.billRecycler, adapter) { refresh() }

        binding.modeSegment.setItems(listOf("月", "年"))
        binding.modeSegment.setSelectedIndex(
            if (period.mode == PeriodMode.YEAR) 1 else 0, animate = false
        )
        binding.modeSegment.onSelectionChanged = { index ->
            val newMode = if (index == 1) PeriodMode.YEAR else PeriodMode.MONTH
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
        binding.yearLabel.setOnClickListener { binding.periodPicker.performClick() }
        binding.periodPicker.setOnClickListener {
            PeriodPickerSheet.newInstance(period)
                .show(parentFragmentManager, "periodPicker")
        }
        parentFragmentManager.setFragmentResultListener(
            PeriodPickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            period = PeriodPickerSheet.readResult(bundle)
            binding.modeSegment.setSelectedIndex(
                if (period.mode == PeriodMode.YEAR) 1 else 0
            )
            refresh()
        }

        binding.viewSegment.setItems(listOf("明细", "分类"))
        binding.viewSegment.setSelectedIndex(
            if (viewMode == "category") 1 else 0, animate = false
        )
        binding.viewSegment.onSelectionChanged = { index ->
            val newMode = if (index == 1) "category" else "list"
            if (viewMode != newMode) {
                viewMode = newMode
                refresh()
            }
        }

        binding.categoryTypeSegment.setItems(listOf("支出", "收入"))
        binding.categoryTypeSegment.setSelectedIndex(
            if (categoryType == "income") 1 else 0, animate = false
        )
        binding.categoryTypeSegment.onSelectionChanged = { index ->
            val newType = if (index == 1) "income" else "expense"
            if (categoryType != newType) {
                categoryType = newType
                renderCategories(currentBills)
            }
        }

        binding.btnGoAdd.setOnClickListener {
            (activity as? MainActivity)?.openAddBill()
        }
        binding.pendingBillsCard.setOnClickListener {
            (activity as? MainActivity)?.openDetail(PendingBillsFragment())
        }
        binding.btnBudgetSettings.setOnClickListener { showBudgetDialog() }
        binding.budgetTotalBox.setOnClickListener { showBudgetDialog() }

        parentFragmentManager.setFragmentResultListener(
            MainActivity.KEY_BILLS_CHANGED, viewLifecycleOwner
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
        outState.putString(STATE_VIEW_MODE, viewMode)
        outState.putString(STATE_CATEGORY_TYPE, categoryType)
    }

    private fun refresh() {
        val pendingCount = PendingBillService.count()
        binding.pendingBillsCount.text = pendingCount.toString()
        binding.pendingBillsCard.visibility =
            if (pendingCount > 0) View.VISIBLE else View.GONE
        val bills = BillService.getBillsByPeriod(period)
        currentBills = bills
        adapter.submit(buildBillItems(bills, period))

        val expense = bills.filter { it.type == "expense" }.sumOf { it.amount }
        val income = bills.filter { it.type == "income" }.sumOf { it.amount }
        val totalBudget = BudgetStore.getPeriodTotal(requireContext(), period)

        if (period.mode == PeriodMode.YEAR) {
            binding.monthTitle.text = period.year.toString()
            binding.yearLabel.text = "全年"
        } else {
            binding.monthTitle.text = "${period.month}月"
            binding.yearLabel.text = "${period.year}年"
        }
        binding.budgetExpenseLabel.text =
            if (period.mode == PeriodMode.YEAR) "本年已支出" else "本月已支出"
        binding.budgetExpense.text = formatMoney(expense)

        val hasBudget = totalBudget > 0.0
        val remaining = BudgetMath.remaining(totalBudget, expense)
        if (hasBudget) {
            binding.budgetTotal.text = formatMoney(totalBudget)
            binding.budgetTotal.setTextColor(requireContext().getColor(
                if (remaining < 0) R.color.danger else R.color.text_primary
            ))
        } else {
            binding.budgetTotal.text = "未设置"
            binding.budgetTotal.setTextColor(requireContext().getColor(R.color.theme_blue))
        }
        val progress = if (hasBudget) {
            (expense / totalBudget).coerceIn(0.0, 1.0)
        } else 0.0
        binding.budgetProgress.setProgressCompat((progress * 1000).roundToInt(), true)

        val over = hasBudget && remaining < 0.0
        binding.budgetRemainingLabel.text = if (over) "已超支" else "剩余可支配"
        binding.budgetRemaining.text = if (hasBudget) formatMoney(kotlin.math.abs(remaining)) else "--"
        binding.budgetRemaining.setTextColor(requireContext().getColor(
            if (over) R.color.danger else R.color.text_primary
        ))
        binding.budgetIncome.text = formatMoney(income)
        binding.budgetCount.text = "${bills.size} 笔"

        val empty = bills.isEmpty()
        if (empty) {
            binding.emptyState.visibility = View.VISIBLE
            binding.emptySubtitle.text = "「${period.label()}」还没有账单记录"
            binding.billRecycler.visibility = View.GONE
            binding.categoryScroll.visibility = View.GONE
            binding.categoryTypeSegment.visibility = View.GONE
            return
        }

        binding.emptyState.visibility = View.GONE
        val showCategory = viewMode == "category"
        binding.categoryTypeSegment.visibility = if (showCategory) View.VISIBLE else View.GONE
        binding.billRecycler.visibility = if (showCategory) View.GONE else View.VISIBLE
        binding.categoryScroll.visibility = if (showCategory) View.VISIBLE else View.GONE
        if (showCategory) {
            renderCategories(bills)
        }
    }

    private fun showBudgetDialog() {
        val current = BudgetStore.getMonthlyTotal(requireContext())
        val dialogBinding = DialogSetBudgetBinding.inflate(layoutInflater)
        val dialog = BottomSheetDialog(requireContext())
        dialog.setContentView(dialogBinding.root)
        dialog.setOnShowListener {
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)
            dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        }
        dialogBinding.budgetTitle.text = "月度预算"
        val input = dialogBinding.budgetAmountInput
        val options = with(dialogBinding) {
            listOf(quick3000 to 3000, quick6000 to 6000, quick8000 to 8000, quick10000 to 10000)
        }
        options.forEach { (chip, amount) ->
            chip.setOnClickListener {
                input.setText(amount.toString())
                input.setSelection(input.length())
            }
        }
        input.doAfterTextChanged { text ->
            dialogBinding.budgetError.visibility = View.GONE
            val amount = text.toString().toDoubleOrNull()
            options.forEach { (chip, value) ->
                val selected = amount == value.toDouble()
                chip.isSelected = selected
                chip.backgroundTintList = if (selected) {
                    ColorStateList.valueOf(requireContext().getColor(R.color.theme_blue_light))
                } else null
                chip.setTextColor(requireContext().getColor(
                    if (selected) R.color.theme_blue else R.color.text_primary
                ))
            }
        }
        if (current > 0.0) {
            input.setText(java.math.BigDecimal.valueOf(current).stripTrailingZeros().toPlainString())
            input.setSelection(input.length())
        }
        dialogBinding.cancelBudget.setOnClickListener { dialog.dismiss() }
        dialogBinding.clearBudget.visibility = if (current > 0.0) View.VISIBLE else View.GONE
        dialogBinding.clearBudget.setOnClickListener {
            BudgetStore.clear(requireContext())
            dialog.dismiss()
            refresh()
        }
        fun showError(message: String) {
            dialogBinding.budgetError.text = message
            dialogBinding.budgetError.visibility = View.VISIBLE
        }
        dialogBinding.saveBudget.setOnClickListener {
            val raw = input.text.toString().trim()
            val amount = raw.toDoubleOrNull()
            if (amount == null || !amount.isFinite() || amount < 0.01) {
                showError("预算金额至少为 0.01 元")
                return@setOnClickListener
            }
            if (amount > 99_999_999.99) {
                showError("预算金额过大")
                return@setOnClickListener
            }
            val normalized = (amount * 100.0).roundToLong() / 100.0
            if (normalized < 0.01) {
                showError("预算金额至少为 0.01 元")
                return@setOnClickListener
            }
            BudgetStore.setMonthlyTotal(requireContext(), normalized)
            dialog.dismiss()
            refresh()
        }
        dialog.show()
    }

    private fun renderCategories(bills: List<Bill>) {
        if (_binding == null || viewMode != "category") return
        binding.categoryContainer.removeAllViews()
        val typeBills = bills.filter { it.type == categoryType }
        val total = typeBills.sumOf { it.amount }

        if (typeBills.isEmpty()) {
            binding.categoryCard.visibility = View.GONE
            binding.categoryEmptyText.visibility = View.VISIBLE
            binding.categoryEmptyText.text =
                if (categoryType == "expense") "该时间段暂无支出记录" else "该时间段暂无收入记录"
            return
        }
        binding.categoryCard.visibility = View.VISIBLE
        binding.categoryEmptyText.visibility = View.GONE

        val groups = typeBills.groupBy { it.category }
            .map { (category, list) -> category to list }
            .sortedByDescending { it.second.sumOf { b -> b.amount } }

        for ((category, categoryBills) in groups) {
            val item = ItemCategoryGroupBinding.inflate(
                layoutInflater, binding.categoryContainer, false
            )
            val amount = categoryBills.sumOf { it.amount }
            val percent = if (total > 0.0) {
                (amount / total * 100).roundToInt().coerceIn(1, 100)
            } else 0
            item.categoryIcon.setImageResource(categoryIcon(category))
            item.categoryName.text = category
            item.categorySubInfo.text = "${categoryBills.size} 笔 · $percent%"
            item.categoryAmount.text = formatMoney(amount)
            item.categoryProgress.setProgressCompat(percent, false)

            val expanded = category in expandedCategories
            item.categoryArrow.rotation = if (expanded) 180f else 0f
            item.subcategoryContainer.visibility = if (expanded) View.VISIBLE else View.GONE

            val subGroups = categoryBills
                .groupBy { SubCategories.displayName(it.subcategory) }
                .entries
                .sortedByDescending { entry -> entry.value.sumOf { it.amount } }

            for ((subName, subBills) in subGroups) {
                val subItem = ItemSubcategoryRowBinding.inflate(
                    layoutInflater, item.subcategoryContainer, false
                )
                val subAmount = subBills.sumOf { it.amount }
                val subPercent = if (total > 0.0) {
                    (subAmount / total * 100).roundToInt().coerceIn(1, 100)
                } else 0
                subItem.subName.text = subName
                subItem.subInfo.text = "${subBills.size} 笔 · $subPercent%"
                subItem.subAmount.text = formatMoney(subAmount)
                subItem.root.setOnClickListener {
                    (activity as? MainActivity)?.openDetail(
                        SubcategoryBillsFragment.newInstance(
                            period, categoryType, category, subName
                        )
                    )
                }
                item.subcategoryContainer.addView(subItem.root)
            }

            item.categoryHeader.setOnClickListener {
                val nowExpanded = category !in expandedCategories
                if (nowExpanded) expandedCategories.add(category)
                else expandedCategories.remove(category)
                item.categoryArrow.animate()
                    .rotation(if (nowExpanded) 180f else 0f)
                    .setDuration(180)
                    .start()
                if (nowExpanded) {
                    item.subcategoryContainer.alpha = 0f
                    item.subcategoryContainer.visibility = View.VISIBLE
                    item.subcategoryContainer.animate().alpha(1f).setDuration(180).start()
                } else {
                    item.subcategoryContainer.animate()
                        .alpha(0f)
                        .setDuration(140)
                        .withEndAction {
                            item.subcategoryContainer.visibility = View.GONE
                            item.subcategoryContainer.alpha = 1f
                        }
                        .start()
                }
            }
            binding.categoryContainer.addView(item.root)
        }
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
        private const val STATE_VIEW_MODE = "view_mode"
        private const val STATE_CATEGORY_TYPE = "category_type"
    }
}
