package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.ModelProviders
import org.snapbill.app.databinding.FragmentModelSettingsBinding
import org.snapbill.app.databinding.ItemProviderBinding
import org.snapbill.app.service.LlmService
import org.snapbill.app.util.color
import org.snapbill.app.util.tint

class ModelSettingsFragment : Fragment(R.layout.fragment_model_settings) {

    private var _binding: FragmentModelSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentModelSettingsBinding.bind(view)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.currentModelCard.setOnClickListener {
            ModelPickerSheet().show(parentFragmentManager, "modelPicker")
        }
        binding.btnTestConnection.setOnClickListener { testCurrentModel() }

        parentFragmentManager.setFragmentResultListener(
            ModelPickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val action = bundle.getString(ModelPickerSheet.RESULT_ACTION)
            if (action == "configure") {
                val providerId = bundle.getString(ModelPickerSheet.RESULT_PROVIDER) ?: return@setFragmentResultListener
                (activity as? MainActivity)?.openDetail(ProviderConfigFragment.newInstance(providerId))
            }
            refreshUi()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        val currentId = ModelConfigStore.getCurrentProviderId()
        binding.currentModelValue.text = ModelConfigStore.currentModelDisplayName()

        binding.providerContainer.removeAllViews()
        ModelProviders.ALL.forEachIndexed { index, provider ->
            val item = ItemProviderBinding.inflate(
                layoutInflater, binding.providerContainer, false
            )
            item.providerName.text = provider.name
            item.providerIcon.setImageResource(
                if (provider.isCustom) R.drawable.ic_link else R.drawable.ic_key
            )
            val configured = ModelConfigStore.isProviderConfigured(provider.id)
            item.providerSubtitle.text = when {
                configured && provider.id == currentId ->
                    "当前使用 · ${ModelConfigStore.getModelName(provider.id)}"
                configured ->
                    "已配置 · ${ModelConfigStore.getModelName(provider.id)}"
                provider.isCustom ->
                    "填写接口地址、模型名和 API Key"
                else ->
                    "未配置，点击填写 API Key"
            }
            item.providerDivider.visibility =
                if (index == ModelProviders.ALL.lastIndex) View.GONE else View.VISIBLE
            item.providerRow.setOnClickListener {
                (activity as? MainActivity)?.openDetail(
                    ProviderConfigFragment.newInstance(provider.id)
                )
            }
            binding.providerContainer.addView(item.root)
        }
    }

    private fun testCurrentModel() {
        val active = ModelConfigStore.getActiveModel()
        if (active == null) {
            showTestResult("还没有配置模型，请先配置并选择一个当前模型", false)
            return
        }
        binding.btnTestConnection.isEnabled = false
        binding.btnTestConnection.text = "测试中…"
        binding.testResultText.visibility = View.GONE
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { LlmService.testConnection(active) }
            }
            if (_binding == null) return@launch
            result.onSuccess {
                showTestResult("连接成功（${active.provider.name} · ${active.modelName}）", true)
            }.onFailure {
                showTestResult(it.message ?: "连接失败", false)
            }
            binding.btnTestConnection.isEnabled = true
            binding.btnTestConnection.text = "测试连接"
        }
    }

    private fun showTestResult(message: String, success: Boolean) {
        binding.testResultText.text = message
        binding.testResultText.setTextColor(
            requireContext().color(if (success) R.color.theme_blue else R.color.danger)
        )
        binding.testResultText.visibility = View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
