package org.snapbill.app.ui.export

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.R
import org.snapbill.app.data.BillService
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.FragmentExportBinding
import org.snapbill.app.databinding.ItemPeriodCellBinding
import org.snapbill.app.util.ExcelExporter
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.showSnackbar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ExportFragment : Fragment(R.layout.fragment_export) {

    private var _binding: FragmentExportBinding? = null
    private val binding get() = _binding!!

    private var mode = PeriodMode.MONTH
    private var displayedYear: Int = Calendar.getInstance().get(Calendar.YEAR)
    private val selectedMonths = HashMap<Int, MutableSet<Int>>()
    private val selectedYears = LinkedHashSet<Int>()
    private var availableYears: List<Int> = emptyList()
    private var visibleYears: List<Int> = emptyList()

    private var monthAdapter: CellAdapter? = null
    private var yearAdapter: CellAdapter? = null
    private var isExporting = false

    private val writePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val periods = currentPeriods()
            if (periods.isNotEmpty()) performExport(periods) else updateSummary()
        } else if (_binding != null) {
            showSnackbar(binding.root, "没有存储权限，无法保存到下载目录")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExportBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isExporting = false

        val now = Calendar.getInstance()
        displayedYear = now.get(Calendar.YEAR)
        selectedMonths[displayedYear] = mutableSetOf(now.get(Calendar.MONTH) + 1)
        selectedYears.add(displayedYear)

        val years = LinkedHashSet<Int>()
        years.addAll(BillService.getBillYears())
        years.add(displayedYear)
        availableYears = years.sortedDescending()
        visibleYears = availableYears

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }

        monthAdapter = CellAdapter(
            labels = (1..12).map { "${it}月" },
            isSelected = { position ->
                selectedMonths[displayedYear]?.contains(position + 1) == true
            },
            onClick = { position ->
                if (isExporting) return@CellAdapter
                val month = position + 1
                val set = selectedMonths.getOrPut(displayedYear) { mutableSetOf() }
                if (!set.add(month)) set.remove(month)
                if (set.isEmpty()) selectedMonths.remove(displayedYear)
                monthAdapter?.notifyDataSetChanged()
                updateSummary()
            }
        )
        binding.monthGrid.layoutManager = GridLayoutManager(requireContext(), 4)
        binding.monthGrid.adapter = monthAdapter

        yearAdapter = CellAdapter(
            labels = visibleYears.map { "${it}年" },
            isSelected = { position -> visibleYears[position] in selectedYears },
            onClick = { position ->
                if (isExporting) return@CellAdapter
                val year = visibleYears[position]
                if (!selectedYears.add(year)) selectedYears.remove(year)
                yearAdapter?.notifyDataSetChanged()
                updateSummary()
            }
        )
        binding.yearGrid.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.yearGrid.adapter = yearAdapter

        binding.modeGroup.check(R.id.btnModeMonth)
        binding.modeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val newMode =
                if (checkedId == R.id.btnModeYear) PeriodMode.YEAR else PeriodMode.MONTH
            if (mode != newMode) {
                mode = newMode
                applyMode()
            }
        }

        binding.btnPrevYear.setOnClickListener {
            displayedYear -= 1
            updateYearViews()
        }
        binding.btnNextYear.setOnClickListener {
            displayedYear += 1
            updateYearViews()
        }
        binding.btnSelectAll.setOnClickListener { toggleSelectAll(true) }
        binding.btnClearSelection.setOnClickListener { toggleSelectAll(false) }
        binding.btnExport.setOnClickListener { export() }

        applyMode()
    }

    private fun applyMode() {
        val isMonth = mode == PeriodMode.MONTH
        binding.monthPanel.visibility = if (isMonth) View.VISIBLE else View.GONE
        binding.yearGrid.visibility = if (isMonth) View.GONE else View.VISIBLE
        if (isMonth) {
            updateYearViews()
        } else {
            yearAdapter?.notifyDataSetChanged()
        }
        updateSummary()
    }

    private fun updateYearViews() {
        binding.yearText.text = "${displayedYear}年"
        monthAdapter?.notifyDataSetChanged()
    }

    private fun toggleSelectAll(selectAll: Boolean) {
        if (isExporting) return
        if (mode == PeriodMode.MONTH) {
            if (selectAll) {
                selectedMonths[displayedYear] = (1..12).toMutableSet()
            } else {
                selectedMonths.remove(displayedYear)
            }
            monthAdapter?.notifyDataSetChanged()
        } else {
            if (selectAll) {
                selectedYears.addAll(visibleYears)
            } else {
                selectedYears.clear()
            }
            yearAdapter?.notifyDataSetChanged()
        }
        updateSummary()
    }

    private fun currentPeriods(): List<Period> = when (mode) {
        PeriodMode.MONTH -> selectedMonths.entries
            .flatMap { (year, months) ->
                months.map { month -> Period(PeriodMode.MONTH, year, month) }
            }
            .sortedWith(compareBy<Period>({ it.year }, { it.month }))
        PeriodMode.YEAR -> selectedYears
            .sorted()
            .map { year -> Period(PeriodMode.YEAR, year, 1) }
    }

    private fun selectionLabel(periods: List<Period>): String = when (mode) {
        PeriodMode.MONTH -> periods
            .groupBy { it.year }
            .toSortedMap()
            .entries
            .joinToString("；") { (year, list) ->
                val months = list.map { it.month }.distinct().sorted()
                if (months.size == 12) "${year}年全年"
                else "${year}年" + months.joinToString("、") { "${it}月" }
            }
        PeriodMode.YEAR -> periods
            .map { it.year }
            .distinct()
            .sorted()
            .joinToString("、") { "${it}年" }
    }

    private fun updateSummary() {
        val periods = currentPeriods()
        if (periods.isEmpty()) {
            binding.selectedRangeText.text = "未选择"
            binding.selectionSummaryText.text =
                if (mode == PeriodMode.MONTH) "请选择要导出的月份" else "请选择要导出的年份"
            binding.btnExport.isEnabled = false
            return
        }
        binding.selectedRangeText.text = selectionLabel(periods)
        val bills = BillService.getBillsForPeriods(periods)
        val expense = bills.filter { it.type == "expense" }.sumOf { it.amount }
        val income = bills.filter { it.type == "income" }.sumOf { it.amount }
        binding.selectionSummaryText.text =
            "共 ${bills.size} 笔 · 支出 ${formatMoney(expense)} · 收入 ${formatMoney(income)}"
        binding.btnExport.isEnabled = !isExporting
    }

    private fun export() {
        if (isExporting) return
        val periods = currentPeriods()
        if (periods.isEmpty()) {
            showSnackbar(binding.root, "请先选择要导出的时间范围")
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        performExport(periods)
    }

    private fun performExport(periods: List<Period>) {
        if (isExporting) return
        isExporting = true
        binding.btnExport.isEnabled = false
        binding.btnExport.text = "正在导出…"

        val label = selectionLabel(periods)
        val appContext = requireContext().applicationContext
        val fileName = "秒记账单_" +
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".xlsx"

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val bills = BillService.getBillsForPeriods(periods)
                    val bytes = ExcelExporter.buildBytes(bills, label)
                    val path = ExcelExporter.saveToDownloads(appContext, fileName, bytes)
                    path to bills.size
                }
                if (_binding == null) return@launch
                isExporting = false
                binding.btnExport.text = "导出为 Excel"
                updateSummary()
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("导出成功")
                    .setMessage("已保存到：\n${result.first}\n\n共导出 ${result.second} 笔账单")
                    .setPositiveButton("好的", null)
                    .show()
            } catch (e: Exception) {
                if (_binding == null) return@launch
                isExporting = false
                binding.btnExport.text = "导出为 Excel"
                updateSummary()
                showSnackbar(binding.root, "导出失败：${e.message ?: "未知错误"}")
            }
        }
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
}
