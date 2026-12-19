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
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentBillListBinding
import org.snapbill.app.databinding.ItemCategoryGroupBinding
import org.snapbill.app.databinding.ItemSubcategoryRowBinding
import org.snapbill.app.ui.period.PeriodPickerSheet
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney
import kotlin.math.roundToInt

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

        binding.viewGroup.check(
            if (viewMode == "category") R.id.btnViewCategory else R.id.btnViewList
        )
        binding.viewGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val newMode = if (checkedId == R.id.btnViewCategory) "category" else "list"
            if (viewMode != newMode) {
                viewMode = newMode
                refresh()
            }
        }

        binding.categoryTypeGroup.check(
            if (categoryType == "income") R.id.btnCatIncome else R.id.btnCatExpense
        )
        binding.categoryTypeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val newType = if (checkedId == R.id.btnCatIncome) "income" else "expense"
            if (categoryType != newType) {
                categoryType = newType
                renderCategories(currentBills)
            }
        }

        binding.btnGoAdd.setOnClickListener {
            (activity as? MainActivity)?.openAddBillSheet()
        }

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
        val bills = BillService.getBillsByPeriod(period)
        currentBills = bills
        adapter.submit(buildBillItems(bills, period))

        val expense = bills.filter { it.type == "expense" }.sumOf { it.amount }
        val income = bills.filter { it.type == "income" }.sumOf { it.amount }

        binding.periodLabel.text = period.label()
        binding.summaryExpense.text = formatMoney(expense)
        binding.summarySubtitle.text =
            "收入 ${formatMoney(income)} · 结余 ${formatMoney(income - expense)} · 共 ${bills.size} 笔"

        val empty = bills.isEmpty()
        if (empty) {
            binding.emptyState.visibility = View.VISIBLE
            binding.emptySubtitle.text = "「${period.label()}」还没有账单记录"
            binding.billRecycler.visibility = View.GONE
            binding.categoryScroll.visibility = View.GONE
            binding.categoryTypeGroup.visibility = View.GONE
            return
        }

        binding.emptyState.visibility = View.GONE
        val showCategory = viewMode == "category"
        binding.categoryTypeGroup.visibility = if (showCategory) View.VISIBLE else View.GONE
        binding.billRecycler.visibility = if (showCategory) View.GONE else View.VISIBLE
        binding.categoryScroll.visibility = if (showCategory) View.VISIBLE else View.GONE
        if (showCategory) {
            renderCategories(bills)
        }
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
