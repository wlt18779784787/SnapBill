package org.snapbill.app.ui.settings

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.R
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentMerchantRulesBinding
import org.snapbill.app.databinding.ItemMerchantRuleBinding
import org.snapbill.app.service.MerchantRule
import org.snapbill.app.service.MerchantRuleStore
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.installPressScale

class MerchantRulesFragment : Fragment(R.layout.fragment_merchant_rules) {
    private var _binding: FragmentMerchantRulesBinding? = null
    private val binding get() = _binding!!
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentMerchantRulesBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnAddRule.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(TAG_RULE_SHEET) == null) {
                MerchantRuleSheet.newInstance().show(parentFragmentManager, TAG_RULE_SHEET)
            }
        }
        binding.btnBack.installPressScale(0.94f)
        binding.btnAddRule.installPressScale(0.92f)
        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refresh()
        })
        parentFragmentManager.setFragmentResultListener(
            MerchantRuleSheet.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, _ -> refresh() }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) refresh()
    }

    private fun refresh() {
        val query = binding.searchInput.text?.toString()?.trim().orEmpty().lowercase()
        val allRules = MerchantRuleStore.all(requireContext())
            .sortedBy { it.merchant.lowercase() }
        val rules = if (query.isBlank()) allRules else allRules.filter { rule ->
            listOf(rule.merchant, rule.category, SubCategories.displayName(rule.subcategory))
                .any { it.lowercase().contains(query) }
        }
        binding.rulesContainer.removeAllViews()
        binding.emptyState.visibility = if (rules.isEmpty()) View.VISIBLE else View.GONE
        binding.emptyTitle.text = if (query.isBlank()) "还没有商户规则" else "没有找到这条规则"
        binding.rulesContainer.visibility = if (rules.isEmpty()) View.GONE else View.VISIBLE

        rules.forEach { rule ->
            val row = ItemMerchantRuleBinding.inflate(layoutInflater, binding.rulesContainer, false)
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
            row.rulePill.text = rule.category
            row.btnEditRule.setOnClickListener { openRuleEditor(rule) }
            row.btnEditRule.installPressScale(0.9f)
            row.root.setOnClickListener { openRuleEditor(rule) }
            row.root.installPressScale(0.98f)
            binding.rulesContainer.addView(row.root)
        }
    }

    private fun openRuleEditor(rule: MerchantRule) {
        if (parentFragmentManager.findFragmentByTag(TAG_RULE_SHEET) == null) {
            MerchantRuleSheet.newInstance(rule.merchant, rule.category, rule.subcategory)
                .show(parentFragmentManager, TAG_RULE_SHEET)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG_RULE_SHEET = "merchantRuleSheet"
    }
}
