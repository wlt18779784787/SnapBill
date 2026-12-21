package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.ModelProviders
import org.snapbill.app.databinding.FragmentModelProvidersBinding
import org.snapbill.app.databinding.ItemProviderBinding

class ModelProvidersFragment : Fragment(R.layout.fragment_model_providers) {

    private var _binding: FragmentModelProvidersBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentModelProvidersBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val currentId = ModelConfigStore.getCurrentProviderId()
        binding.providerContainer.removeAllViews()
        ModelProviders.ALL.forEachIndexed { index, provider ->
            val item = ItemProviderBinding.inflate(
                layoutInflater, binding.providerContainer, false
            )
            val configured = ModelConfigStore.isProviderConfigured(provider.id)
            item.providerBadge.text = ModelSettingsFragment.providerBadge(provider)
            item.providerName.text = provider.name
            item.providerSubtitle.text = when {
                configured && provider.id == currentId ->
                    "当前使用 · ${ModelConfigStore.getModelName(provider.id)}"
                configured ->
                    "已配置 · ${ModelConfigStore.getModelName(provider.id)}"
                provider.isCustom ->
                    "填写 OpenAI 兼容接口地址、模型名和 API Key"
                else ->
                    "填写 API Key 后即可使用"
            }
            item.providerDivider.visibility =
                if (index == ModelProviders.ALL.lastIndex) View.GONE else View.VISIBLE
            item.providerRow.setOnClickListener {
                (activity as? MainActivity)?.openDetail(
                    ProviderConfigFragment.newInstance(
                        providerId = provider.id,
                        selectAfterSave = !configured
                    )
                )
            }
            binding.providerContainer.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
