package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentSubcategoryBillsBinding
import org.snapbill.app.ui.add.QuickAddSheet
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.installPressScale

class SubcategoryBillsFragment : Fragment(R.layout.fragment_subcategory_bills) {

    private var _binding: FragmentSubcategoryBillsBinding? = null
    private val binding get() = _binding!!

    private lateinit var period: Period
    private var type: String = "expense"
    private var category: String = "其他"
    private var subName: String = ""
    private lateinit var adapter: BillAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val args = arguments ?: return
        val mode = runCatching {
            PeriodMode.valueOf(args.getString(ARG_MODE) ?: PeriodMode.MONTH.name)
        }.getOrDefault(PeriodMode.MONTH)
        period = Period(
            mode = mode,
            year = args.getInt(ARG_YEAR, Period.current().year),
            month = args.getInt(ARG_MONTH, Period.current().month),
            startDate = args.getString(ARG_START).orEmpty(),
            endDate = args.getString(ARG_END).orEmpty()
        )
        type = args.getString(ARG_TYPE) ?: "expense"
        category = args.getString(ARG_CATEGORY) ?: "其他"
        subName = args.getString(ARG_SUB_NAME).orEmpty()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSubcategoryBillsBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.subTitle.text = "${category}账单"
        binding.categoryIcon.setImageResource(categoryIcon(category))
        binding.btnBack.installPressScale(0.94f)
        binding.emptyAddButton.installPressScale()
        binding.emptyAddButton.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag("subcategoryQuickAdd") == null) {
                QuickAddSheet().show(parentFragmentManager, "subcategoryQuickAdd")
            }
        }
        adapter = BillAdapter(daily = false, onDelete = { bill ->
            confirmBillDeletion(bill) { refresh() }
        }) { bill ->
            (activity as? MainActivity)?.openDetail(BillEditFragment.newInstance(bill.id))
        }
        binding.billRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.billRecycler.adapter = adapter
        binding.billRecycler.itemAnimator = null
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val bills = BillService.getBillsByPeriod(period).filter { bill ->
            bill.type == type && bill.category == category &&
                (subName.isBlank() || bill.subcategory == subName)
        }
        adapter.submit(buildBillItems(bills, period.copy(mode = PeriodMode.YEAR)))
        val total = bills.sumOf { it.amount }
        val typeLabel = if (type == "income") "收入" else "支出"
        binding.heroEyebrow.text = "${period.label()} · $typeLabel"
        binding.heroAmount.text = formatMoney(total)
        binding.heroCount.text = "${bills.size} 笔"
        binding.emptyTitle.text = "还没有${category}账单"
        binding.emptySubtitle.text = "记下一笔后，这里会自动按分类汇总。"
        binding.billRecycler.visibility = if (bills.isEmpty()) View.GONE else View.VISIBLE
        binding.emptyState.visibility = if (bills.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.billRecycler.adapter = null
        _binding = null
    }

    companion object {
        private const val ARG_MODE = "mode"
        private const val ARG_YEAR = "year"
        private const val ARG_MONTH = "month"
        private const val ARG_START = "start"
        private const val ARG_END = "end"
        private const val ARG_TYPE = "type"
        private const val ARG_CATEGORY = "category"
        private const val ARG_SUB_NAME = "sub_name"

        fun newInstance(
            period: Period,
            type: String,
            category: String,
            subName: String = ""
        ): SubcategoryBillsFragment = SubcategoryBillsFragment().apply {
            arguments = bundleOf(
                ARG_MODE to period.mode.name,
                ARG_YEAR to period.year,
                ARG_MONTH to period.month,
                ARG_START to period.startDate,
                ARG_END to period.endDate,
                ARG_TYPE to type,
                ARG_CATEGORY to category,
                ARG_SUB_NAME to subName
            )
        }
    }
}
