package org.snapbill.app.ui.period

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.R
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.ItemPeriodCellBinding
import org.snapbill.app.databinding.SheetPeriodPickerBinding

class PeriodPickerSheet : BottomSheetDialogFragment() {

    private var _binding: SheetPeriodPickerBinding? = null
    private val binding get() = _binding!!

    private var mode = PeriodMode.MONTH
    private var pickYear = 2026
    private var pickMonth = 1

    private var monthAdapter: CellAdapter? = null
    private var yearAdapter: CellAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = runCatching {
            PeriodMode.valueOf(arguments?.getString(ARG_MODE) ?: PeriodMode.MONTH.name)
        }.getOrDefault(PeriodMode.MONTH)
        pickYear = arguments?.getInt(ARG_YEAR) ?: Period.current().year
        pickMonth = arguments?.getInt(ARG_MONTH) ?: Period.current().month
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetPeriodPickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val monthLabels = (1..12).map { "${it}月" }
        monthAdapter = CellAdapter(
            labels = monthLabels,
            isSelected = { position -> position == pickMonth - 1 },
            onClick = { position ->
                pickMonth = position + 1
                finish(Period(PeriodMode.MONTH, pickYear, pickMonth))
            }
        )
        binding.monthGrid.layoutManager = GridLayoutManager(requireContext(), 4)
        binding.monthGrid.adapter = monthAdapter

        val years = (START_YEAR..END_YEAR).toList()
        yearAdapter = CellAdapter(
            labels = years.map { it.toString() },
            isSelected = { position -> years[position] == pickYear },
            onClick = { position ->
                pickYear = years[position]
                finish(Period(PeriodMode.YEAR, pickYear, pickMonth))
            }
        )
        binding.yearGrid.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.yearGrid.adapter = yearAdapter

        binding.btnPrevYear.setOnClickListener {
            pickYear -= 1
            updateYearText()
            monthAdapter?.notifyDataSetChanged()
        }
        binding.btnNextYear.setOnClickListener {
            pickYear += 1
            updateYearText()
            monthAdapter?.notifyDataSetChanged()
        }

        setMode(mode)
        binding.pickModeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            setMode(if (checkedId == R.id.btnPickYear) PeriodMode.YEAR else PeriodMode.MONTH)
        }

        binding.quickResetText.setOnClickListener {
            finish(Period.current(mode))
        }
        binding.pickerCancel.setOnClickListener { dismiss() }
    }

    private fun setMode(newMode: PeriodMode) {
        mode = newMode
        val checkedId = if (mode == PeriodMode.YEAR) R.id.btnPickYear else R.id.btnPickMonth
        if (binding.pickModeGroup.checkedButtonId != checkedId) {
            binding.pickModeGroup.check(checkedId)
        }
        binding.pickerTitle.text = if (mode == PeriodMode.YEAR) "选择年份" else "选择月份"
        binding.monthPanel.visibility = if (mode == PeriodMode.MONTH) View.VISIBLE else View.GONE
        binding.yearGrid.visibility = if (mode == PeriodMode.YEAR) View.VISIBLE else View.GONE
        binding.quickResetText.text = if (mode == PeriodMode.YEAR) "回到今年" else "回到本月"
        updateYearText()

        if (mode == PeriodMode.YEAR) {
            yearAdapter?.notifyDataSetChanged()
            binding.yearGrid.post {
                val index = (pickYear - START_YEAR).coerceIn(0, END_YEAR - START_YEAR)
                binding.yearGrid.scrollToPosition((index - 6).coerceAtLeast(0))
            }
        } else {
            monthAdapter?.notifyDataSetChanged()
        }
    }

    private fun updateYearText() {
        binding.yearText.text = "${pickYear}年"
    }

    private fun finish(period: Period) {
        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(
                RESULT_MODE to period.mode.name,
                RESULT_YEAR to period.year,
                RESULT_MONTH to period.month
            )
        )
        dismiss()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.monthGrid.adapter = null
        binding.yearGrid.adapter = null
        monthAdapter = null
        yearAdapter = null
        _binding = null
    }

    private class CellAdapter(
        private val labels: List<String>,
        private val isSelected: (Int) -> Boolean,
        private val onClick: (Int) -> Unit
    ) : RecyclerView.Adapter<CellAdapter.Holder>() {

        class Holder(val binding: ItemPeriodCellBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemPeriodCellBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.binding.periodCell.text = labels[position]
            holder.binding.periodCell.isSelected = isSelected(position)
            holder.binding.periodCell.setOnClickListener { onClick(position) }
        }

        override fun getItemCount(): Int = labels.size
    }

    companion object {
        private const val ARG_MODE = "mode"
        private const val ARG_YEAR = "year"
        private const val ARG_MONTH = "month"

        const val REQUEST_KEY = "period_picker_request"
        const val RESULT_MODE = "period_mode"
        const val RESULT_YEAR = "period_year"
        const val RESULT_MONTH = "period_month"

        private const val START_YEAR = 1970
        private const val END_YEAR = 2070

        fun newInstance(period: Period): PeriodPickerSheet = PeriodPickerSheet().apply {
            arguments = bundleOf(
                ARG_MODE to period.mode.name,
                ARG_YEAR to period.year,
                ARG_MONTH to period.month
            )
        }

        fun readResult(bundle: Bundle): Period {
            val mode = runCatching {
                PeriodMode.valueOf(bundle.getString(RESULT_MODE) ?: PeriodMode.MONTH.name)
            }.getOrDefault(PeriodMode.MONTH)
            return Period(
                mode = mode,
                year = bundle.getInt(RESULT_YEAR, Period.current().year),
                month = bundle.getInt(RESULT_MONTH, Period.current().month)
            )
        }
    }
}
