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
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.PendingBill
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentPendingBillEditBinding
import org.snapbill.app.service.MerchantRuleStore
import org.snapbill.app.service.PaymentNotificationNotifier
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.showSnackbar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class PendingBillEditFragment : Fragment(R.layout.fragment_pending_bill_edit) {
    private var _binding: FragmentPendingBillEditBinding? = null
    private val binding get() = _binding!!
    private var pending: PendingBill? = null
    private var selectedCategory = "其他"
    private var selectedSubcategory = ""
    private var selectedTime = TimeUtils.nowBillTime()
    private var pendingDate: Triple<Int, Int, Int>? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPendingBillEditBinding.bind(view)
        val id = arguments?.getLong(ARG_PENDING_ID) ?: 0L
        val loaded = PendingBillService.get(id)
        if (loaded == null) {
            showSnackbar(binding.root, "待确认账单不存在")
            parentFragmentManager.popBackStack()
            return
        }
        pending = loaded
        selectedCategory = loaded.category
        selectedSubcategory = loaded.subcategory
        selectedTime = loaded.billTime

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.amountInput.setText(formatAmount(loaded.amount))
        binding.typeSegment.setItems(listOf("支出", "收入"))
        binding.typeSegment.setSelectedIndex(if (loaded.type == "income") 1 else 0, animate = false)
        binding.merchantInput.setText(loaded.merchant)
        binding.noteInput.setText(loaded.note)
        binding.categoryValue.text = selectedCategory
        binding.subcategoryValue.text = SubCategories.displayName(selectedSubcategory)
        binding.timeValue.text = selectedTime
        binding.paymentMethodValue.text = "支付方式：${loaded.paymentMethod} · 来源：${loaded.sourceApp}"

        binding.rowCategory.setOnClickListener {
            CategorySheet.newInstance(selectedCategory)
                .show(parentFragmentManager, "pendingCategorySheet")
        }
        parentFragmentManager.setFragmentResultListener(
            CategorySheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            selectedCategory = bundle.getString(CategorySheet.RESULT_KEY) ?: return@setFragmentResultListener
            selectedSubcategory = SubCategories.normalize(selectedCategory, selectedSubcategory)
            binding.categoryValue.text = selectedCategory
            binding.subcategoryValue.text = SubCategories.displayName(selectedSubcategory)
        }
        binding.rowSubcategory.setOnClickListener {
            SubcategorySheet.newInstance(selectedCategory, selectedSubcategory)
                .show(parentFragmentManager, "pendingSubcategorySheet")
        }
        parentFragmentManager.setFragmentResultListener(
            SubcategorySheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            selectedSubcategory = bundle.getString(SubcategorySheet.RESULT_KEY).orEmpty()
            binding.subcategoryValue.text = SubCategories.displayName(selectedSubcategory)
        }
        binding.rowTime.setOnClickListener { pickDate() }
        binding.btnSave.setOnClickListener { save() }
        binding.btnDelete.setOnClickListener { deletePending() }
    }

    private fun save() {
        val current = pending ?: return
        val amount = binding.amountInput.text?.toString()?.trim()?.toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            binding.amountLayout.error = "请输入大于 0 的金额"
            return
        }
        binding.amountLayout.error = null
        val merchant = binding.merchantInput.text?.toString()?.trim().orEmpty()
        val note = binding.noteInput.text?.toString()?.trim().orEmpty()
        val type = if (binding.typeSegment.selectedIndex == 1) "income" else "expense"
        val updated = current.copy(
            amount = amount,
            type = type,
            category = selectedCategory,
            subcategory = selectedSubcategory,
            merchant = merchant,
            note = note,
            billTime = selectedTime
        )
        try {
            val draft = Bill(
                amount = updated.amount,
                type = updated.type,
                category = updated.category,
                subcategory = updated.subcategory,
                merchant = updated.merchant,
                note = updated.note,
                paymentMethod = updated.paymentMethod,
                source = "notification",
                rawText = "",
                billTime = updated.billTime
            )
            val saved = draft.copy(id = BillService.addBill(draft))
            MerchantRuleStore.save(requireContext(), merchant, selectedCategory, selectedSubcategory)
            PendingBillService.delete(current.id)
            PaymentNotificationNotifier.updateSummary(requireContext())
            parentFragmentManager.popBackStack()
            (activity as? MainActivity)?.onBillSaved(saved)
        } catch (e: Exception) {
            showSnackbar(binding.root, "保存失败：${e.message ?: "未知错误"}")
        }
    }

    private fun deletePending() {
        val id = pending?.id ?: return
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("忽略这条账单？")
            .setMessage("忽略后不会写入账单，也不会再出现在待确认列表。")
            .setNegativeButton("取消", null)
            .setPositiveButton("忽略") { _, _ ->
                PendingBillService.delete(id)
                PaymentNotificationNotifier.updateSummary(requireContext())
                parentFragmentManager.popBackStack()
            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger))
        }
        dialog.show()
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
                dateCal.get(Calendar.YEAR), dateCal.get(Calendar.MONTH), dateCal.get(Calendar.DAY_OF_MONTH)
            )
            pickTime(current)
        }
        picker.show(parentFragmentManager, "pendingDatePicker")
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
        picker.show(parentFragmentManager, "pendingTimePicker")
    }

    private fun formatAmount(amount: Double): String =
        if (amount == amount.toLong().toDouble()) amount.toLong().toString()
        else String.format(Locale.US, "%.2f", amount)

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_PENDING_ID = "pending_id"
        fun newInstance(id: Long) = PendingBillEditFragment().apply {
            arguments = bundleOf(ARG_PENDING_ID to id)
        }
    }
}
