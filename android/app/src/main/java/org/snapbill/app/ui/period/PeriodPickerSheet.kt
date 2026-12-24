package org.snapbill.app.ui.period

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.ItemPeriodCellBinding
import org.snapbill.app.databinding.SheetPeriodPickerBinding
import org.snapbill.app.util.installPressScale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class PeriodPickerSheet : BottomSheetDialogFragment() {

    private var _binding: SheetPeriodPickerBinding? = null
    private val binding get() = _binding!!

    private var mode = PeriodMode.MONTH
    private var pickYear = 2026
    private var pickMonth = 1
    private var pickStart = ""
    private var pickEnd = ""
    private var adapter: DayAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initial = Period.current()
        mode = runCatching {
            PeriodMode.valueOf(arguments?.getString(ARG_MODE) ?: initial.mode.name)
        }.getOrDefault(initial.mode)
        pickYear = arguments?.getInt(ARG_YEAR) ?: initial.year
        pickMonth = arguments?.getInt(ARG_MONTH) ?: initial.month
        pickStart = arguments?.getString(ARG_START).orEmpty()
        pickEnd = arguments?.getString(ARG_END).orEmpty()
        if (pickStart.isBlank() || pickEnd.isBlank()) {
            val range = Period(PeriodMode.MONTH, pickYear, pickMonth).range()
            pickStart = range.first.take(10)
            pickEnd = range.second.take(10)
        }
        pickYear = pickStart.take(4).toIntOrNull() ?: pickYear
        pickMonth = pickStart.drop(5).take(2).toIntOrNull() ?: pickMonth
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
        adapter = DayAdapter()
        binding.monthGrid.layoutManager = GridLayoutManager(requireContext(), 7)
        binding.monthGrid.adapter = adapter
        binding.monthGrid.itemAnimator = null

        binding.quickToday.setOnClickListener { finish(Period.current(PeriodMode.TODAY)) }
        binding.quickWeek.setOnClickListener { finish(Period.current(PeriodMode.WEEK)) }
        binding.quickMonth.setOnClickListener { finish(Period.current(PeriodMode.MONTH)) }
        binding.quickYear.setOnClickListener { finish(Period.current(PeriodMode.YEAR)) }
        binding.pickerClose.setOnClickListener { dismiss() }
        binding.quickResetText.setOnClickListener { finish(Period.current(PeriodMode.TODAY)) }
        binding.pickerCancel.setOnClickListener { finish(selectedPeriod()) }
        binding.btnPrevYear.setOnClickListener { shiftMonth(-1) }
        binding.btnNextYear.setOnClickListener { shiftMonth(1) }
        listOf(
            binding.quickToday, binding.quickWeek, binding.quickMonth,
            binding.quickYear, binding.quickResetText, binding.pickerCancel,
            binding.btnPrevYear, binding.btnNextYear, binding.pickerClose
        ).forEach { it.installPressScale(0.96f) }
        renderMonth()
    }

    override fun onStart() {
        super.onStart()
        (dialog as? com.google.android.material.bottomsheet.BottomSheetDialog)
            ?.behavior?.state = BottomSheetBehavior.STATE_EXPANDED
    }

    private fun shiftMonth(delta: Int) {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.YEAR, pickYear)
            set(Calendar.MONTH, pickMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        pickYear = calendar.get(Calendar.YEAR)
        pickMonth = calendar.get(Calendar.MONTH) + 1
        renderMonth()
    }

    private fun renderMonth() {
        binding.quickToday.isSelected = mode == PeriodMode.TODAY
        binding.quickWeek.isSelected = mode == PeriodMode.WEEK
        binding.quickMonth.isSelected = mode == PeriodMode.MONTH
        binding.quickYear.isSelected = mode == PeriodMode.YEAR
        binding.yearText.text = "${pickYear}年${pickMonth}月"
        binding.calendarRangeLabel.text = if (pickStart.isBlank() || pickEnd.isBlank()) {
            "点选起止日期，任意范围均可筛选"
        } else {
            "$pickStart 至 $pickEnd · 再点一天重新选择"
        }
        adapter?.refresh()
    }

    private data class DayCell(
        val date: String,
        val label: String,
        val inMonth: Boolean,
        val isStart: Boolean,
        val isEnd: Boolean,
        val inRange: Boolean
    )

    class DayHolder(val binding: ItemPeriodCellBinding) : RecyclerView.ViewHolder(binding.root)

    private inner class DayAdapter : RecyclerView.Adapter<DayHolder>() {

        private var cells: List<DayCell> = buildCells()

        private fun buildCells(): List<DayCell> {
            val first = Calendar.getInstance().apply {
                set(Calendar.YEAR, pickYear)
                set(Calendar.MONTH, pickMonth - 1)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val leading = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
            val total = if (leading + daysInMonth <= 35) 35 else 42
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return List(total) { index ->
                val day = index - leading + 1
                val inMonth = day in 1..daysInMonth
                val calendar = (first.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, day - 1)
                }
                val date = format.format(calendar.time)
                DayCell(
                    date = date,
                    label = calendar.get(Calendar.DAY_OF_MONTH).toString(),
                    inMonth = inMonth,
                    isStart = inMonth && date == pickStart,
                    isEnd = inMonth && date == pickEnd,
                    inRange = inMonth && pickStart.isNotBlank() && pickEnd.isNotBlank() &&
                        date > pickStart && date < pickEnd
                )
            }
        }

        fun refresh() {
            cells = buildCells()
            @Suppress("NotifyDataSetChanged")
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayHolder =
            DayHolder(ItemPeriodCellBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: DayHolder, position: Int) {
            val cell = cells[position]
            val view = holder.binding.periodCell
            view.text = cell.label
            view.isEnabled = cell.inMonth
            view.alpha = if (cell.inMonth) 1f else 0.28f
            view.isSelected = cell.isStart || cell.isEnd
            view.isActivated = cell.inRange
            view.setOnClickListener {
                if (cell.inMonth) chooseDay(cell.date)
            }
        }

        override fun getItemCount(): Int = cells.size
    }

    private fun chooseDay(date: String) {
        mode = PeriodMode.CUSTOM
        when {
            pickStart.isBlank() || pickEnd.isNotBlank() -> {
                pickStart = date
                pickEnd = ""
            }
            date < pickStart -> {
                pickEnd = pickStart
                pickStart = date
            }
            else -> pickEnd = date
        }
        renderMonth()
    }

    private fun selectedPeriod(): Period {
        if (mode != PeriodMode.CUSTOM) {
            return when (mode) {
                PeriodMode.TODAY -> Period.current(PeriodMode.TODAY)
                PeriodMode.WEEK -> Period.current(PeriodMode.WEEK)
                PeriodMode.YEAR -> Period(PeriodMode.YEAR, pickYear, pickMonth)
                PeriodMode.MONTH -> Period(PeriodMode.MONTH, pickYear, pickMonth)
                PeriodMode.CUSTOM -> Period.custom(pickStart, pickEnd.ifBlank { pickStart })
            }
        }
        return Period.custom(pickStart, pickEnd.ifBlank { pickStart })
    }

    private fun finish(period: Period) {
        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(
                RESULT_MODE to period.mode.name,
                RESULT_YEAR to period.year,
                RESULT_MONTH to period.month,
                RESULT_START to period.startDate,
                RESULT_END to period.endDate
            )
        )
        dismiss()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.monthGrid.adapter = null
        adapter = null
        _binding = null
    }

    companion object {
        private const val ARG_MODE = "mode"
        private const val ARG_YEAR = "year"
        private const val ARG_MONTH = "month"
        private const val ARG_START = "start"
        private const val ARG_END = "end"
        const val REQUEST_KEY = "period_picker_request"
        const val RESULT_MODE = "period_mode"
        const val RESULT_YEAR = "period_year"
        const val RESULT_MONTH = "period_month"
        const val RESULT_START = "period_start"
        const val RESULT_END = "period_end"

        fun newInstance(period: Period): PeriodPickerSheet = PeriodPickerSheet().apply {
            arguments = bundleOf(
                ARG_MODE to period.mode.name,
                ARG_YEAR to period.year,
                ARG_MONTH to period.month,
                ARG_START to period.startDate,
                ARG_END to period.endDate
            )
        }

        fun readResult(bundle: Bundle): Period {
            val mode = runCatching {
                PeriodMode.valueOf(bundle.getString(RESULT_MODE) ?: PeriodMode.MONTH.name)
            }.getOrDefault(PeriodMode.MONTH)
            return if (mode == PeriodMode.CUSTOM) {
                Period.custom(
                    bundle.getString(RESULT_START).orEmpty(),
                    bundle.getString(RESULT_END).orEmpty()
                )
            } else {
                Period(
                    mode = mode,
                    year = bundle.getInt(RESULT_YEAR, Period.current().year),
                    month = bundle.getInt(RESULT_MONTH, Period.current().month)
                )
            }
        }
    }
}
