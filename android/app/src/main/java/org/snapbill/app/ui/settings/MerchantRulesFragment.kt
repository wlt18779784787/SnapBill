package org.snapbill.app.ui.settings

import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.snapbill.app.R
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentMerchantRulesBinding
import org.snapbill.app.databinding.ItemMerchantRuleBinding
import org.snapbill.app.service.MerchantRule
import org.snapbill.app.service.MerchantRuleStore
import org.snapbill.app.util.categoryIcon

class MerchantRulesFragment : Fragment(R.layout.fragment_merchant_rules) {
    private var _binding: FragmentMerchantRulesBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentMerchantRulesBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) refresh()
    }

    private fun refresh() {
        val rules = MerchantRuleStore.all(requireContext())
            .sortedBy { it.merchant.lowercase() }
        binding.rulesContainer.removeAllViews()
        binding.rulesSubtitle.text = if (rules.isEmpty()) {
            "修改待确认账单的商户分类后会自动记住"
        } else {
            "已记住 ${rules.size} 个商户，优先用于后续自动分类"
        }
        binding.emptyState.visibility = if (rules.isEmpty()) View.VISIBLE else View.GONE
        rules.forEach { rule ->
            val row = ItemMerchantRuleBinding.inflate(
                layoutInflater, binding.rulesContainer, false
            )
            row.rowIcon.setImageResource(categoryIcon(rule.category))
            row.ruleMerchant.text = rule.merchant
            row.ruleCategory.text = buildString {
                append(rule.category)
                val subcategory = SubCategories.displayName(rule.subcategory)
                if (subcategory != SubCategories.UNCATEGORIZED) {
                    append(" · ")
                    append(subcategory)
                }
            }
            row.btnDeleteRule.setOnClickListener {
                confirmDelete(rule)
            }
            binding.rulesContainer.addView(row.root)
        }
    }

    private fun confirmDelete(rule: MerchantRule) {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("删除商户规则？")
            .setMessage("删除后，后续遇到“${rule.merchant}”时会重新使用自动分类。")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除") { _, _ ->
                MerchantRuleStore.delete(requireContext(), rule.merchant)
                refresh()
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
}
