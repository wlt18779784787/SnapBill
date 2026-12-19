package org.snapbill.app.ui.bills

import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentBillEditBinding
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.showSnackbar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class BillEditFragment : Fragment(R.layout.fragment_bill_edit) {

    private var _binding: FragmentBillEditBinding? = null
    private val binding get() = _binding!!

    private var billId: Long = 0L
    private var bill: Bill? = null
    private var selectedCategory: String = "其他"
    private var selectedSubcategory: String = ""
    private var selectedTime: String = TimeUtils.nowBillTime()
    private var pendingDate: Triple<Int, Int, Int>? = null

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
        binding.amountInput.setText(formatAmountInput(loaded.amount))
        if (loaded.type == "income") {
            binding.typeGroup.check(R.id.btnTypeIncome)
        } else {
            binding.typeGroup.check(R.id.btnTypeExpense)
        }
        binding.noteInput.setText(loaded.note)
        binding.categoryValue.text = selectedCategory
        binding.categoryRowIcon.setImageResource(categoryIcon(selectedCategory))
        binding.subcategoryValue.text = SubCategories.displayName(selectedSubcategory)
        binding.timeValue.text = selectedTime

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
            binding.categoryValue.text = category
            binding.categoryRowIcon.setImageResource(categoryIcon(category))
            binding.subcategoryValue.text = SubCategories.displayName(selectedSubcategory)
        }
        binding.rowSubcategory.setOnClickListener {
            SubcategorySheet.newInstance(selectedCategory, selectedSubcategory)
                .show(parentFragmentManager, "subcategorySheet")
        }
        parentFragmentManager.setFragmentResultListener(
            SubcategorySheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            selectedSubcategory = bundle.getString(SubcategorySheet.RESULT_KEY).orEmpty()
            binding.subcategoryValue.text = SubCategories.displayName(selectedSubcategory)
        }

        binding.rowTime.setOnClickListener { pickDate() }
        binding.btnSave.setOnClickListener { save() }
        binding.btnDelete.setOnClickListener { confirmDelete() }
    }

    private fun formatAmountInput(amount: Double): String {
        return if (amount == amount.toLong().toDouble()) {
            amount.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
    }

    private fun pickDate() {
        val current = TimeUtils.parseBillTime(selectedTime) ?: Date()
        val utcDate = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            time = current
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("选择日期")
            .setSelection(utcDate.timeInMillis)
            .build()
        picker.addOnPositiveButtonClickListener { selection ->
            val dateCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = selection
            }
            pendingDate = Triple(
                dateCal.get(Calendar.YEAR),
                dateCal.get(Calendar.MONTH),
                dateCal.get(Calendar.DAY_OF_MONTH)
            )
            pickTime(current)
        }
        picker.show(parentFragmentManager, "datePicker")
    }

    private fun pickTime(current: Date) {
        val cal = Calendar.getInstance().apply { time = current }
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(cal.get(Calendar.HOUR_OF_DAY))
            .setMinute(cal.get(Calendar.MINUTE))
            .setTitleText("选择时间")
            .build()
        picker.addOnPositiveButtonClickListener {
            val (year, month, day) = pendingDate ?: return@addOnPositiveButtonClickListener
            val result = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, picker.hour)
                set(Calendar.MINUTE, picker.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            selectedTime = SimpleDateFormat(TimeUtils.BILL_TIME_PATTERN, Locale.US).format(result.time)
            binding.timeValue.text = selectedTime
        }
        picker.show(parentFragmentManager, "timePicker")
    }

    private fun save() {
        val amount = binding.amountInput.text?.toString()?.trim()?.toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            binding.amountLayout.error = "请输入大于 0 的金额"
            return
        }
        binding.amountLayout.error = null

        val type = if (binding.typeGroup.checkedButtonId == R.id.btnTypeIncome) "income" else "expense"
        val current = bill ?: return
        val updated = current.copy(
            amount = amount,
            type = type,
            category = selectedCategory,
            subcategory = selectedSubcategory,
            note = binding.noteInput.text?.toString()?.trim().orEmpty(),
            billTime = selectedTime
        )
        try {
            if (BillService.updateBill(updated)) {
                showSnackbar(requireActivity().findViewById(R.id.root), "已保存")
                parentFragmentManager.popBackStack()
            } else {
                showSnackbar(binding.root, "保存失败，请重试")
            }
        } catch (e: Exception) {
            showSnackbar(binding.root, "保存失败：${e.message ?: "未知错误"}")
        }
    }

    private fun confirmDelete() {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("删除这条账单？")
            .setMessage("删除后无法恢复，这条账单将从列表和统计中移除。")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除") { _, _ ->
                try {
                    BillService.deleteBill(billId)
                    showSnackbar(requireActivity().findViewById(R.id.root), "已删除")
                    parentFragmentManager.popBackStack()
                } catch (e: Exception) {
                    showSnackbar(binding.root, "删除失败：${e.message ?: "未知错误"}")
                }
            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger))
        }
        dialog.show()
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
