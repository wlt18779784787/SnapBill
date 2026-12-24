package org.snapbill.app.ui.add

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.data.BillService
import org.snapbill.app.data.BudgetStore
import org.snapbill.app.data.Period
import org.snapbill.app.databinding.DialogSetBudgetBinding
import org.snapbill.app.util.installPressScale
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

class BudgetSheet : BottomSheetDialogFragment() {

    private var _binding: DialogSetBudgetBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogSetBudgetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.budgetTitle.text = "设置本月预算"
        val current = BudgetStore.getMonthlyTotal(requireContext())
        val input = binding.budgetAmountInput
        val quickChips = listOf(
            binding.quick4000 to 4000,
            binding.quick4800 to 4800,
            binding.quick6000 to 6000,
            binding.quick8000 to 8000
        )
        fun syncQuickChipSelection() {
            val amount = input.text?.toString()?.toDoubleOrNull()
            quickChips.forEach { (chip, value) ->
                chip.isSelected = amount == value.toDouble()
            }
        }
        if (current > 0.0) {
            input.setText(levelAmount(current))
            input.setSelection(input.length())
        }
        syncQuickChipSelection()

        val spent = BillService.getBillsByPeriod(Period.current())
            .filter { it.type == "expense" }
            .sumOf { it.amount }
        fun updatePreview() {
            syncQuickChipSelection()
            val budget = input.text?.toString()?.toDoubleOrNull()
            if (budget == null || !budget.isFinite() || budget <= 0.0) {
                binding.heroBudgetLeftLabel.text = "设置预算后显示剩余额度"
                binding.heroBudgetPct.text = "—"
                return
            }
            val left = budget - spent
            binding.heroBudgetLeftLabel.text =
                if (left < 0) "已超出 ¥${money(abs(left))}" else "预算还剩 ¥${money(left)}"
            binding.heroBudgetPct.text = String.format(Locale.US, "%.1f%%", spent / budget * 100)
            binding.heroBudgetPct.setTextColor(requireContext().getColor(
                if (left < 0) org.snapbill.app.R.color.danger else org.snapbill.app.R.color.text_primary
            ))
        }
        input.doAfterTextChanged { updatePreview() }
        updatePreview()

        quickChips.forEach { (chip, value) ->
            chip.setOnClickListener {
                input.setText(value.toString())
                input.setSelection(input.length())
            }
            chip.installPressScale()
        }
        binding.cancelBudget.setOnClickListener { dismiss() }
        binding.cancelBudget.installPressScale(0.94f)
        binding.clearBudget.setOnClickListener {
            if (BudgetStore.getMonthlyTotal(requireContext()) > 0.0) {
                BudgetStore.clear(requireContext())
                parentFragmentManager.setFragmentResult(BUDGET_CHANGED, Bundle.EMPTY)
            }
            dismiss()
        }
        binding.clearBudget.installPressScale(0.94f)
        binding.saveBudget.setOnClickListener {
            val amount = input.text?.toString()?.toDoubleOrNull()
            if (amount == null || !amount.isFinite() || amount < 0.01) {
                binding.budgetError.text = "请输入大于 0 的月度预算金额"
                binding.budgetError.visibility = View.VISIBLE
                return@setOnClickListener
            }
            BudgetStore.setMonthlyTotal(requireContext(), (amount * 100).roundToLong() / 100.0)
            parentFragmentManager.setFragmentResult(BUDGET_CHANGED, Bundle.EMPTY)
            dismiss()
        }
        binding.saveBudget.installPressScale()
    }

    override fun onStart() {
        super.onStart()
        val dialog = dialog as? BottomSheetDialog ?: return
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(Color.TRANSPARENT)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    }

    override fun onDismiss(container: android.content.DialogInterface) {
        super.onDismiss(container)
        parentFragmentManager.setFragmentResult(BUDGET_CHANGED, Bundle.EMPTY)
    }

    private fun levelAmount(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)

    private fun money(value: Double): String = String.format(Locale.US, "%,.2f", value)

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val BUDGET_CHANGED = "budget_changed"
    }
}
