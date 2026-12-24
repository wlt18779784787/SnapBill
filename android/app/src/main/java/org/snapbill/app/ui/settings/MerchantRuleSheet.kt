package org.snapbill.app.ui.settings

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.setFragmentResult
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.R
import org.snapbill.app.data.Categories
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.ItemRuleCategoryBinding
import org.snapbill.app.databinding.SheetAddRuleBinding
import org.snapbill.app.service.MerchantRuleStore
import org.snapbill.app.ui.confirmAction
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.color
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.tint

class MerchantRuleSheet : BottomSheetDialogFragment() {
    private var _binding: SheetAddRuleBinding? = null
    private val binding get() = _binding!!
    private var selectedCategory = Categories.FOOD
    private var editingMerchant = ""
    private var editingSubcategory = ""
    private val options = mutableListOf<Pair<String, ItemRuleCategoryBinding>>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetAddRuleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.cancel.setOnClickListener { dismiss() }
        binding.btnCancel.setOnClickListener { dismiss() }
        binding.cancel.installPressScale(0.94f)
        binding.btnCancel.installPressScale()
        binding.btnSave.installPressScale()
        binding.merchantInput.doAfterTextChanged { binding.ruleError.visibility = View.GONE }
        editingMerchant = arguments?.getString(ARG_MERCHANT).orEmpty()
        editingSubcategory = arguments?.getString(ARG_SUBCATEGORY).orEmpty()
        selectedCategory = Categories.normalize(arguments?.getString(ARG_CATEGORY))
        binding.ruleTitle.text = if (editingMerchant.isBlank()) "新增商户规则" else "编辑商户规则"
        binding.btnSave.text = if (editingMerchant.isBlank()) "保存规则" else "保存修改"
        binding.merchantInput.setText(editingMerchant)
        binding.merchantInput.setSelection(binding.merchantInput.length())
        if (editingMerchant.isNotBlank()) {
            binding.btnDelete.visibility = View.VISIBLE
            binding.deleteGap.visibility = View.VISIBLE
            binding.btnDelete.installPressScale()
            binding.btnDelete.setOnClickListener {
                confirmAction(
                    title = "删除商户规则？",
                    message = "删除后，后续识别遇到“$editingMerchant”时会重新使用模型的分拣结果。",
                    action = "删除规则"
                ) {
                    MerchantRuleStore.delete(requireContext(), editingMerchant)
                    parentFragmentManager.setFragmentResult(
                        REQUEST_KEY,
                        bundleOf(RESULT_KEY to editingMerchant)
                    )
                    dismiss()
                }
            }
        }
        binding.btnSave.setOnClickListener {
            val merchant = binding.merchantInput.text?.toString()?.trim().orEmpty()
            if (merchant.isBlank()) {
                binding.ruleError.text = "先填写商户名或关键词"
                binding.ruleError.visibility = View.VISIBLE
                binding.merchantInput.requestFocus()
                return@setOnClickListener
            }
            if (editingMerchant.isNotBlank() &&
                editingMerchant.trim().lowercase() != merchant.lowercase()
            ) {
                MerchantRuleStore.delete(requireContext(), editingMerchant)
            }
            MerchantRuleStore.save(
                requireContext(),
                merchant,
                selectedCategory,
                if (selectedCategory == Categories.normalize(arguments?.getString(ARG_CATEGORY))) {
                    editingSubcategory
                } else {
                    SubCategories.UNCATEGORIZED
                }
            )
            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(RESULT_KEY to merchant)
            )
            dismiss()
        }
        renderCategories()
    }

    override fun onStart() {
        super.onStart()
        val dialog = dialog as? BottomSheetDialog ?: return
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(Color.TRANSPARENT)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    }

    private fun renderCategories() {
        binding.categoryGrid.removeAllViews()
        options.clear()
        val displayCategories = listOf(
            Categories.FOOD, Categories.TRANSPORT, Categories.SHOPPING,
            Categories.ENTERTAINMENT, Categories.HOUSING, Categories.COMMUNICATION,
            Categories.MEDICAL, Categories.OTHER
        )
        displayCategories.forEach { category ->
            val item = ItemRuleCategoryBinding.inflate(
                layoutInflater, binding.categoryGrid, false
            )
            item.ruleCategoryIcon.setImageResource(categoryIcon(category))
            item.ruleCategoryName.text = category
            item.root.setOnClickListener {
                selectedCategory = category
                updateSelection()
            }
            item.root.installPressScale(0.94f)
            binding.categoryGrid.addView(item.root)
            options += category to item
        }
        updateSelection()
    }

    private fun updateSelection() {
        options.forEach { (category, item) ->
            val selected = category == selectedCategory
            item.root.isSelected = selected
            item.ruleCategoryIcon.tint(if (selected) R.color.theme_blue else R.color.text_secondary)
            item.ruleCategoryName.setTextColor(
                requireContext().color(if (selected) R.color.theme_blue else R.color.text_primary)
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        options.clear()
        _binding = null
    }

    companion object {
        const val REQUEST_KEY = "merchant_rule_request"
        const val RESULT_KEY = "merchant_rule_saved"
        private const val ARG_MERCHANT = "merchant"
        private const val ARG_CATEGORY = "category"
        private const val ARG_SUBCATEGORY = "subcategory"

        fun newInstance(
            merchant: String? = null,
            category: String? = null,
            subcategory: String? = null
        ) =
            MerchantRuleSheet().apply {
                arguments = bundleOf(
                    ARG_MERCHANT to merchant.orEmpty(),
                    ARG_CATEGORY to category.orEmpty(),
                    ARG_SUBCATEGORY to subcategory.orEmpty()
                )
            }
    }
}
