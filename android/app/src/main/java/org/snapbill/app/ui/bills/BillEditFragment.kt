package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentBillEditBinding
import org.snapbill.app.ui.period.DateTimePickerSheet
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.showSnackbar
import java.util.Calendar
import java.util.Date
import java.util.Locale

class BillEditFragment : Fragment(R.layout.fragment_bill_edit) {

    private var _binding: FragmentBillEditBinding? = null
    private val binding get() = _binding!!

    private var billId: Long = 0L
    private var bill: Bill? = null
    private var selectedCategory: String = "其他"
    private var selectedSubcategory: String = ""
    private var selectedTime: String = TimeUtils.nowBillTime()
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentBillEditBinding.bind(view)
        billId = arguments?.getLong(ARG_BILL_ID) ?: 0L

        val loaded = BillService.getBillById(billId)
        if (loaded == null) {
            showSnackbar(requireActivity().findViewById(R.id.root), "账单不存在")
            parentFragmentManager.popBackStack()
            return
        }
        bill = loaded
        selectedCategory = loaded.category
        selectedSubcategory = SubCategories.normalize(loaded.category, loaded.subcategory)
        selectedTime = loaded.billTime

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnTopSave.setOnClickListener { save() }
        binding.btnSave.setOnClickListener { save() }
        binding.amountInput.setText(formatAmountInput(loaded.amount))
        binding.titleInput.setText(
            loaded.merchant.ifBlank { loaded.note }.ifBlank { loaded.subcategory }
        )
        binding.noteInput.setText(
            if (loaded.merchant.isBlank()) "" else loaded.note.takeIf { it != loaded.merchant }.orEmpty()
        )
        binding.typeSegmentControl.setItems(listOf("支出", "收入"))
        binding.typeSegmentControl.setSelectedIndex(
            if (loaded.type == "income") 1 else 0, animate = false
        )
        binding.typeSegmentControl.onSelectionChanged = { refreshHeader() }
        refreshHeader()

        binding.rowCategory.setOnClickListener {
            CategorySheet.newInstance(selectedCategory)
                .show(parentFragmentManager, "categorySheet")
        }
        parentFragmentManager.setFragmentResultListener(
            CategorySheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val category = bundle.getString(CategorySheet.RESULT_KEY) ?: return@setFragmentResultListener
            selectedCategory = category
            selectedSubcategory = SubCategories.normalize(category, selectedSubcategory)
            refreshHeader()
        }
        binding.rowSubcategory.setOnClickListener {
            SubcategorySheet.newInstance(selectedCategory, selectedSubcategory)
                .show(parentFragmentManager, "subcategorySheet")
        }
        parentFragmentManager.setFragmentResultListener(
            SubcategorySheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            selectedSubcategory = bundle.getString(SubcategorySheet.RESULT_KEY).orEmpty()
            refreshHeader()
        }
        binding.rowTime.setOnClickListener { pickDate() }
        parentFragmentManager.setFragmentResultListener(
            DateTimePickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val picked = bundle.getString(DateTimePickerSheet.RESULT_BILL_TIME).orEmpty()
            if (picked.isNotBlank()) {
                selectedTime = picked
                refreshHeader()
            }
        }
        binding.rowDelete.setOnClickListener {
            confirmBillDeletion(loaded) { parentFragmentManager.popBackStack() }
        }
    }

    private fun refreshHeader() {
        val loaded = bill ?: return
        val income = binding.typeSegmentControl.selectedIndex == 1
        binding.categoryRowIcon.setImageResource(categoryIcon(selectedCategory))
        binding.categoryValue.text = selectedCategory
        binding.subcategoryValue.text = SubCategories.displayName(selectedSubcategory)
        binding.timeValue.text = TimeUtils.formatForDisplay(selectedTime)
        binding.detailSummary.text = "${selectedCategory} · ${TimeUtils.formatForDisplay(selectedTime)}"
        binding.amountInput.setTextColor(requireContext().getColor(
            if (income) R.color.income else R.color.text_primary
        ))
        binding.sourceNote.text = when (loaded.source) {
            "image" -> "这笔来自图片识别。原始内容已脱敏，只保留完成记账所需的信息。"
            "text" -> "这笔来自然语言识别。原始内容已脱敏，只保留完成记账所需的信息。"
            "notification" -> "这笔来自支付通知。确认前不会计入账本和统计。"
            "accessibility" -> "这笔来自支付页面识别。只保留金额、商户和交易时间。"
            else -> "这笔由你手动记录，数据仅保存在本机。"
        }
    }

    private fun formatAmountInput(amount: Double): String =
        if (amount == amount.toLong().toDouble()) amount.toLong().toString()
        else String.format(Locale.US, "%.2f", amount)

    private fun pickDate() {
        val current = TimeUtils.parseBillTime(selectedTime) ?: Date()
        val cal = Calendar.getInstance().apply { time = current }
        DateTimePickerSheet.newInstance(
            current.time,
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        ).show(parentFragmentManager, "billDateTimePicker")
    }

    private fun save() {
        val amount = binding.amountInput.text?.toString()?.trim()?.toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            binding.amountError.visibility = View.VISIBLE
            return
        }
        binding.amountError.visibility = View.GONE

        val type = if (binding.typeSegmentControl.selectedIndex == 1) "income" else "expense"
        val current = bill ?: return
        val title = binding.titleInput.text?.toString()?.trim().orEmpty()
        val note = binding.noteInput.text?.toString()?.trim().orEmpty()
        val mergedNote = note.ifBlank { current.note.takeIf { current.merchant.isNotBlank() }.orEmpty() }
        val updated = current.copy(
            amount = amount,
            type = type,
            merchant = if (title.isNotBlank()) title else current.merchant,
            note = mergedNote,
            category = selectedCategory,
            subcategory = selectedSubcategory,
            billTime = selectedTime
        )
        try {
            if (BillService.updateBill(updated)) {
                parentFragmentManager.setFragmentResult(
                    MainActivity.KEY_BILLS_CHANGED,
                    Bundle.EMPTY
                )
                showSnackbar(requireActivity().findViewById(R.id.root), "已保存")
                parentFragmentManager.popBackStack()
            } else {
                showSnackbar(binding.root, "保存失败，请重试")
            }
        } catch (e: Exception) {
            showSnackbar(binding.root, "保存失败：${e.message ?: "未知错误"}")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_BILL_ID = "bill_id"

        fun newInstance(billId: Long): BillEditFragment = BillEditFragment().apply {
            arguments = bundleOf(ARG_BILL_ID to billId)
        }
    }
}
