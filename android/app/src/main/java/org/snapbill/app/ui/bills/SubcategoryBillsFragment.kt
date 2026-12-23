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
import org.snapbill.app.util.formatMoney

class SubcategoryBillsFragment : Fragment(R.layout.fragment_subcategory_bills) {

    private var _binding: FragmentSubcategoryBillsBinding? = null
    private val binding get() = _binding!!

    private lateinit var period: Period
    private var type: String = "expense"
    private var category: String = "其他"
    private var subName: String = SubCategories.UNCATEGORIZED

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
            month = args.getInt(ARG_MONTH, Period.current().month)
        )
        type = args.getString(ARG_TYPE) ?: "expense"
        category = args.getString(ARG_CATEGORY) ?: "其他"
        subName = args.getString(ARG_SUB_NAME) ?: SubCategories.UNCATEGORIZED
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSubcategoryBillsBinding.bind(view)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.subTitle.text = "$category · $subName"

        adapter = BillAdapter(daily = false, onDelete = { bill ->
            confirmBillDeletion(bill) { refresh() }
        }) { bill ->
            (activity as? MainActivity)?.openDetail(BillEditFragment.newInstance(bill.id))
        }
        binding.billRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.billRecycler.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val bills = BillService.getBillsByPeriod(period).filter { bill ->
            bill.type == type &&
                bill.category == category &&
                SubCategories.displayName(bill.subcategory) == subName
        }
        adapter.submit(buildBillItems(bills, period))
        val total = bills.sumOf { it.amount }
        val typeLabel = if (type == "income") "收入" else "支出"
        binding.subSummary.text =
            "${period.label()} · ${bills.size} 笔 · $typeLabel ${formatMoney(total)}"

        if (bills.isEmpty()) {
            binding.billRecycler.visibility = View.GONE
            binding.emptyText.visibility = View.VISIBLE
        } else {
            binding.billRecycler.visibility = View.VISIBLE
            binding.emptyText.visibility = View.GONE
        }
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
        private const val ARG_TYPE = "type"
        private const val ARG_CATEGORY = "category"
        private const val ARG_SUB_NAME = "sub_name"

        fun newInstance(
            period: Period,
            type: String,
            category: String,
            subName: String
        ): SubcategoryBillsFragment = SubcategoryBillsFragment().apply {
            arguments = bundleOf(
                ARG_MODE to period.mode.name,
                ARG_YEAR to period.year,
                ARG_MONTH to period.month,
                ARG_TYPE to type,
                ARG_CATEGORY to category,
                ARG_SUB_NAME to subName
            )
        }
    }
}
