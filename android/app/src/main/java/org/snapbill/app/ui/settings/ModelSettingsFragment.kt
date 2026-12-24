package org.snapbill.app.ui.settings

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.ModelProvider
import org.snapbill.app.data.ModelProviders
import org.snapbill.app.databinding.FragmentModelSettingsBinding
import org.snapbill.app.databinding.ItemConfiguredModelBinding
import org.snapbill.app.service.LlmService
import org.snapbill.app.ui.confirmAction
import org.snapbill.app.util.installPressScale

class ModelSettingsFragment : Fragment(R.layout.fragment_model_settings) {

    private var _binding: FragmentModelSettingsBinding? = null
    private val binding get() = _binding!!

    private var connectionJob: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentModelSettingsBinding.bind(view)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.emptyState.setOnClickListener { binding.btnAddModel.performClick() }
        binding.btnAddModel.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(TAG_ADD_SHEET) == null) {
                ModelAddSheet().show(parentFragmentManager, TAG_ADD_SHEET)
            }
        }
        binding.btnBack.installPressScale(0.94f)
        binding.btnAddModel.installPressScale(0.92f)
        binding.btnTestConnection.installPressScale()
        parentFragmentManager.setFragmentResultListener(
            ModelAddSheet.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            val providerId = bundle.getString(ModelAddSheet.RESULT_KEY) ?: return@setFragmentResultListener
            if (ModelProviders.find(providerId) == null) return@setFragmentResultListener
            val configured = ModelConfigStore.isProviderConfigured(providerId)
            (activity as? MainActivity)?.openDetail(
                ProviderConfigFragment.newInstance(
                    providerId = providerId,
                    selectAfterSave = !configured
                )
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        connectionJob?.cancel()
        val currentId = ModelConfigStore.getCurrentProviderId()
        val active = ModelConfigStore.getActiveModel()
        val configured = ModelProviders.ALL.filter { ModelConfigStore.isProviderConfigured(it.id) }
        binding.configuredModelsContainer.removeAllViews()
        binding.manualContainer.removeAllViews()
        binding.emptyState.visibility =
            if (configured.isEmpty() && currentId == null) View.VISIBLE else View.GONE
        binding.currentModelCard.visibility = if (active == null) View.GONE else View.VISIBLE
        binding.connectionStatus.visibility = View.GONE
        if (active != null) {
            styleProviderBadge(binding.currentModelBadge, active.provider)
            binding.currentModelName.text = active.provider.name
            binding.currentModelValue.text = active.modelName
            binding.currentModelCapabilityText.text = providerCapability(active.provider)
        }
        binding.editModel.setOnClickListener {
            if (currentId != null) (activity as? MainActivity)?.openDetail(
                ProviderConfigFragment.newInstance(currentId)
            )
        }
        binding.btnTestConnection.apply {
            isEnabled = active != null
            text = if (active == null) "先添加模型" else "测试连接"
            setOnClickListener { testConnection() }
        }
        val unconfigured = ModelProviders.ALL.filter {
            it.id != currentId && !ModelConfigStore.isProviderConfigured(it.id)
        }
        (configured + unconfigured + null).forEach { provider ->
            val container = if (provider == null) binding.manualContainer else binding.configuredModelsContainer
            val item = ItemConfiguredModelBinding.inflate(layoutInflater, container, false)
            val selected = provider?.id == currentId
            item.option.isSelected = selected
            item.check.isSelected = selected
            item.modelName.text = provider?.name ?: "手动记账"
            if (provider == null) {
                item.modelBadge.visibility = View.GONE
                item.manualIcon.visibility = View.VISIBLE
                item.modelPill.text = "无 AI"
                item.modelValue.text = "不使用 AI 识别"
            } else {
                styleProviderBadge(item.modelBadge, provider)
                val isConfigured = ModelConfigStore.isProviderConfigured(provider.id)
                item.modelPill.text = when {
                    !isConfigured -> "未配置"
                    provider.supportsVision -> "可看图"
                    else -> "文字"
                }
                item.modelValue.text = if (isConfigured) {
                    ModelConfigStore.getModelName(provider.id)
                } else {
                    provider.defaultModel.ifBlank { "OpenAI 兼容" }
                }
            }
            item.option.installPressScale(0.98f)
            item.option.setOnClickListener {
                if (selected) return@setOnClickListener
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                if (provider == null) {
                    confirmAction("切换为手动记账？", "将暂停文字、图片和支付页面的 AI 识别。模型配置会保留。", "关闭识别") {
                        ModelConfigStore.setCurrentProviderId(null)
                        refreshUi()
                    }
                } else if (!ModelConfigStore.isProviderConfigured(provider.id)) {
                    (activity as? MainActivity)?.openDetail(
                        ProviderConfigFragment.newInstance(
                            providerId = provider.id,
                            selectAfterSave = currentId == null
                        )
                    )
                } else {
                    ModelConfigStore.setCurrentProviderId(provider.id)
                    refreshUi()
                }
            }
            container.addView(item.root)
        }
    }

    private fun testConnection() {
        val active = ModelConfigStore.getActiveModel() ?: return
        val button = binding.btnTestConnection
        button.isEnabled = false
        button.text = "正在测试…"
        binding.connectionStatus.visibility = View.VISIBLE
        binding.connectionTitle.text = "正在测试连接…"
        binding.connectionDetail.text = "验证接口地址、模型名与 API Key。"
        binding.connectionIcon.setImageResource(R.drawable.ic_update)
        binding.connectionStatus.setBackgroundResource(R.drawable.bg_connection_testing)
        binding.connectionTitle.setTextColor(requireContext().getColor(R.color.theme_blue))
        binding.connectionIcon.setColorFilter(requireContext().getColor(R.color.theme_blue))
        connectionJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { LlmService.testConnection(active) }
            }
            button.isEnabled = true
            if (result.isSuccess) {
                button.text = "连接正常 · 再次测试"
                binding.connectionTitle.text = "连接正常"
                binding.connectionDetail.text = "${active.provider.name} · ${active.modelName}"
                binding.connectionIcon.setImageResource(R.drawable.ic_check)
                binding.connectionStatus.setBackgroundResource(R.drawable.bg_connection_ok)
                binding.connectionTitle.setTextColor(requireContext().getColor(R.color.mint))
                binding.connectionIcon.setColorFilter(requireContext().getColor(R.color.mint))
            } else {
                button.text = "连接失败 · 点击重试"
                binding.connectionTitle.text = "连接失败"
                binding.connectionDetail.text =
                    result.exceptionOrNull()?.message?.take(90) ?: "请检查 API Key 与接口地址"
                binding.connectionIcon.setImageResource(R.drawable.ic_alert)
                binding.connectionStatus.setBackgroundResource(R.drawable.bg_connection_error)
                binding.connectionTitle.setTextColor(requireContext().getColor(R.color.coral))
                binding.connectionIcon.setColorFilter(requireContext().getColor(R.color.coral))
            }
        }
    }

    override fun onDestroyView() {
        connectionJob?.cancel()
        connectionJob = null
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG_ADD_SHEET = "modelAddSheet"

        fun providerBadge(provider: ModelProvider): String = when (provider.id) {
            ModelProviders.DEEPSEEK -> "D"
            ModelProviders.KIMI -> "K"
            ModelProviders.YUANBAO -> "元"
            else -> "自"
        }

        fun styleProviderBadge(view: android.widget.TextView, provider: ModelProvider) {
            view.text = if (provider.id == ModelProviders.YUANBAO) "元" else providerBadge(provider)
            view.setBackgroundResource(R.drawable.bg_provider_mark)
            view.setTextColor(view.context.getColor(R.color.white))
            val gradient = view.background as? GradientDrawable ?: return
            val colors = when (provider.id) {
                ModelProviders.DEEPSEEK -> intArrayOf(
                    view.context.getColor(R.color.provider_deepseek_start),
                    view.context.getColor(R.color.provider_deepseek_end)
                )
                ModelProviders.KIMI -> intArrayOf(
                    view.context.getColor(R.color.provider_kimi_start),
                    view.context.getColor(R.color.provider_kimi_end)
                )
                ModelProviders.YUANBAO -> intArrayOf(
                    view.context.getColor(R.color.provider_yuanbao_start),
                    view.context.getColor(R.color.provider_yuanbao_end)
                )
                else -> intArrayOf(
                    view.context.getColor(R.color.provider_custom_start),
                    view.context.getColor(R.color.provider_custom_end)
                )
            }
            gradient.colors = colors
            gradient.orientation = GradientDrawable.Orientation.TL_BR
        }

        fun providerCapability(provider: ModelProvider): String =
            if (provider.supportsVision) "支持文字与图片" else "仅支持文字"
    }
}
