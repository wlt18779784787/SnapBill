package org.snapbill.app.ui.export

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.Period
import org.snapbill.app.data.PeriodMode
import org.snapbill.app.databinding.FragmentExportBinding
import org.snapbill.app.ui.period.DateTimePickerSheet
import org.snapbill.app.util.ExcelExporter
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ExportFragment : Fragment(R.layout.fragment_export) {

    private var _binding: FragmentExportBinding? = null
    private val binding get() = _binding!!

    private var mode = PeriodMode.MONTH
    private var customStart = ""
    private var customEnd = ""
    private var isExporting = false
    private var lastExport: ExcelExporter.SavedExport? = null
    private var pendingExportDateStart = true

    private val writePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startExport() else if (_binding != null) {
            showSnackbar(binding.root, "没有存储权限，无法保存到下载目录")
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentExportBinding.bind(view)
        val now = Calendar.getInstance()
        customStart = formatDate(now)
        customEnd = formatDate(now)
        binding.monthChoiceSubtitle.text =
            "${now.get(Calendar.YEAR)} 年 ${now.get(Calendar.MONTH) + 1} 月 · 推荐"
        binding.yearChoiceSubtitle.text =
            "${now.get(Calendar.YEAR)} 年 1 月 1 日至今天"

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.monthChoice.setOnClickListener { setMode(PeriodMode.MONTH) }
        binding.yearChoice.setOnClickListener { setMode(PeriodMode.YEAR) }
        binding.customChoice.setOnClickListener {
            setMode(PeriodMode.CUSTOM)
            binding.customDateRow.visibility = View.VISIBLE
        }
        binding.startDate.setOnClickListener { chooseDate(true) }
        binding.endDate.setOnClickListener { chooseDate(false) }
        parentFragmentManager.setFragmentResultListener(
            DateTimePickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val picked = bundle.getString(DateTimePickerSheet.RESULT_DATE).orEmpty()
            if (picked.isBlank()) return@setFragmentResultListener
            if (pendingExportDateStart) customStart = picked else customEnd = picked
            if (customStart > customEnd) {
                if (pendingExportDateStart) customEnd = customStart else customStart = customEnd
            }
            setMode(PeriodMode.CUSTOM)
        }
        binding.btnExport.setOnClickListener { requestExport() }
        binding.btnOpen.setOnClickListener { openExport() }
        binding.btnShare.setOnClickListener { shareExport() }
        listOf(
            binding.btnBack, binding.monthChoice, binding.yearChoice, binding.customChoice,
            binding.startDate, binding.endDate, binding.btnExport, binding.btnOpen, binding.btnShare
        ).forEach { it.installPressScale(0.97f) }
        setMode(PeriodMode.MONTH)
    }

    private fun setMode(newMode: PeriodMode) {
        mode = newMode
        lastExport = null
        binding.monthChoice.isSelected = mode == PeriodMode.MONTH
        binding.yearChoice.isSelected = mode == PeriodMode.YEAR
        binding.customChoice.isSelected = mode == PeriodMode.CUSTOM
        binding.monthRadio.text = if (mode == PeriodMode.MONTH) "●" else "○"
        binding.yearRadio.text = if (mode == PeriodMode.YEAR) "●" else "○"
        binding.customRadio.text = if (mode == PeriodMode.CUSTOM) "●" else "○"
        binding.customDateRow.visibility =
            if (mode == PeriodMode.CUSTOM) View.VISIBLE else View.GONE
        updateSummary()
    }

    private fun currentPeriod(): Period = when (mode) {
        PeriodMode.MONTH -> Period.current(PeriodMode.MONTH)
        PeriodMode.YEAR -> Period.current(PeriodMode.YEAR)
        PeriodMode.CUSTOM -> Period.custom(customStart, customEnd)
        else -> Period.current(PeriodMode.MONTH)
    }

    private fun currentBills(): List<Bill> =
        BillService.getBillsByPeriod(currentPeriod())

    private fun updateSummary() {
        val bills = currentBills()
        val expense = bills.filter { it.type == "expense" }.sumOf { it.amount }
        binding.countStat.text = "${bills.size} 笔"
        binding.expenseStat.text = formatMoney(expense)
        binding.customRangeText.text =
            if (mode == PeriodMode.CUSTOM) "$customStart 至 $customEnd"
            else "选择起止日期和包含的分类"
        val range = currentPeriod().label()
        val ready = lastExport != null && !isExporting
        binding.readyCard.visibility = if (ready) View.VISIBLE else View.GONE
        binding.btnOpen.visibility = if (ready) View.VISIBLE else View.GONE
        binding.openGap.visibility = if (ready) View.VISIBLE else View.GONE
        binding.btnShare.visibility = if (ready) View.VISIBLE else View.GONE
        binding.btnExport.visibility = if (ready) View.GONE else View.VISIBLE
        binding.btnExport.isEnabled = bills.isNotEmpty() && !isExporting
        binding.btnExport.text = when {
            isExporting -> "正在生成…"
            bills.isEmpty() -> "当前范围没有账单"
            else -> "导出 Excel"
        }
        lastExport?.let {
            binding.readyFileName.text =
                "${it.fileName} · ${String.format(Locale.US, "%.1f KB", it.sizeBytes / 1024.0)}"
        }
        binding.exportError.visibility = View.GONE
        if (bills.isNotEmpty() && range.isNotBlank()) binding.exportError.text = ""
    }

    private fun requestExport() {
        if (isExporting) return
        if (currentBills().isEmpty()) {
            showSnackbar(binding.root, "当前范围没有可导出的账单")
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
        startExport()
    }

    private fun startExport() {
        if (isExporting) return
        val period = currentPeriod()
        isExporting = true
        lastExport = null
        updateSummary()
        val appContext = requireContext().applicationContext
        val fileName = "秒记账单_" +
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".xlsx"
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    val bills = BillService.getBillsByPeriod(period)
                    val bytes = ExcelExporter.buildBytes(bills, period.label())
                    val result = ExcelExporter.saveToDownloads(appContext, fileName, bytes)
                    result
                }
                if (_binding == null) return@launch
                isExporting = false
                lastExport = saved
                updateSummary()
            } catch (e: Exception) {
                if (_binding == null) return@launch
                isExporting = false
                updateSummary()
                binding.exportError.text = "导出失败：${e.message ?: "未知错误"}"
                binding.exportError.visibility = View.VISIBLE
            }
        }
    }

    private fun exportUri(): Uri? {
        val saved = lastExport ?: return null
        return saved.shareUri ?: saved.contentUri
    }

    private fun openExport() {
        val uri = exportUri()
        if (uri == null) {
            showSnackbar(binding.root, "文件已保存在「下载/秒记」中")
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, ExcelExporter.XLSX_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(intent) }.onFailure {
            showSnackbar(binding.root, "没有可打开 Excel 的应用")
        }
    }

    private fun shareExport() {
        val uri = exportUri()
        if (uri == null) {
            showSnackbar(binding.root, "文件已保存在「下载/秒记」中")
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = ExcelExporter.XLSX_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            startActivity(Intent.createChooser(intent, "分享账单"))
        }.onFailure {
            showSnackbar(binding.root, "无法打开分享面板")
        }
    }

    private fun chooseDate(start: Boolean) {
        pendingExportDateStart = start
        val current = runCatching {
            Calendar.getInstance().apply {
                time = SimpleDateFormat(
                    "yyyy-MM-dd",
                    Locale.US
                ).parse(if (start) customStart else customEnd) ?: Date()
            }
        }.getOrElse { Calendar.getInstance() }
        DateTimePickerSheet.newInstance(
            current.timeInMillis,
            0,
            0,
            dateOnly = true
        ).show(parentFragmentManager, "exportDatePicker")
    }

    private fun formatDate(calendar: Calendar): String =
        String.format(
            Locale.US,
            "%04d-%02d-%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH)
        )

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
