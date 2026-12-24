package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.PendingBill
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentPendingBillEditBinding
import org.snapbill.app.service.MerchantRuleStore
import org.snapbill.app.service.PaymentNotificationNotifier
import org.snapbill.app.ui.confirmAction
import org.snapbill.app.ui.period.DateTimePickerSheet
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PendingBillEditFragment : Fragment(R.layout.fragment_pending_bill_edit) {
    private var _binding: FragmentPendingBillEditBinding? = null
    private val binding get() = _binding!!
    private var pending: PendingBill? = null
    private var selectedCategory = "其他"
    private var selectedSubcategory = ""
    private var selectedTime = TimeUtils.nowBillTime()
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
        binding.detailCategoryIcon.setImageResource(categoryIcon(selectedCategory))
        listOf(
            binding.btnBack, binding.rowCategory, binding.rowSubcategory,
            binding.rowTime, binding.btnDelete, binding.btnSave
        ).forEach { it.installPressScale() }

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
            binding.detailCategoryIcon.setImageResource(categoryIcon(selectedCategory))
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
        parentFragmentManager.setFragmentResultListener(
            DateTimePickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val picked = bundle.getString(DateTimePickerSheet.RESULT_BILL_TIME).orEmpty()
            if (picked.isNotBlank()) {
                selectedTime = picked
                binding.timeValue.text = picked
            }
        }
        binding.btnSave.setOnClickListener { save() }
        binding.btnDelete.setOnClickListener { deletePending() }
    }

    private fun save() {
        val current = pending ?: return
        val amount = binding.amountInput.text?.toString()?.trim()?.toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            binding.amountError.text = "请输入大于 0 的金额"
            binding.amountError.visibility = View.VISIBLE
            return
        }
        binding.amountError.visibility = View.GONE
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
            billTime = selectedTime,
            userEdited = true
        )
        try {
            val saved = PendingBillService.confirm(updated) ?: return
            MerchantRuleStore.save(requireContext(), merchant, selectedCategory, selectedSubcategory)
            PaymentNotificationNotifier.cancel(requireContext(), current.id)
            PaymentNotificationNotifier.updateSummary(requireContext())
            parentFragmentManager.popBackStack()
            parentFragmentManager.setFragmentResult(MainActivity.KEY_BILLS_CHANGED, Bundle.EMPTY)
            (activity as? MainActivity)?.onBillSaved(saved)
        } catch (e: Exception) {
            showSnackbar(binding.root, "保存失败：${e.message ?: "未知错误"}")
        }
    }

    private fun deletePending() {
        val id = pending?.id ?: return
        confirmAction(
            title = "忽略这条账单？",
            message = "忽略后不会写入账单，也不会再出现在待确认列表。",
            action = "忽略"
        ) {
            PendingBillService.delete(id)
            PaymentNotificationNotifier.cancel(requireContext(), id)
            PaymentNotificationNotifier.updateSummary(requireContext())
            parentFragmentManager.popBackStack()
        }
    }

    private fun pickDate() {
        val current = TimeUtils.parseBillTime(selectedTime) ?: Date()
        val cal = Calendar.getInstance().apply { time = current }
        DateTimePickerSheet.newInstance(
            current.time,
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        ).show(parentFragmentManager, "pendingDateTimePicker")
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
