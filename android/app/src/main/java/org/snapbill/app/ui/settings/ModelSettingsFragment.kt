package org.snapbill.app.ui.settings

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
        val configured = ModelProviders.ALL.filter { ModelConfigStore.isProviderConfigured(it.id) }
        binding.configuredModelsContainer.removeAllViews()
        binding.manualContainer.removeAllViews()
        binding.emptyState.visibility = if (configured.isEmpty()) View.VISIBLE else View.GONE
        binding.activeActions.visibility = if (currentId == null) View.GONE else View.VISIBLE
        binding.editModel.setOnClickListener {
            if (currentId != null) (activity as? MainActivity)?.openDetail(
                ProviderConfigFragment.newInstance(currentId)
            )
        }
        binding.btnTestConnection.apply {
            isEnabled = true
            text = "测试连接"
            setOnClickListener { testConnection() }
        }
        (configured + null).forEachIndexed { index, provider ->
            val container = if (provider == null) binding.manualContainer else binding.configuredModelsContainer
            val item = ItemConfiguredModelBinding.inflate(layoutInflater, container, false)
            val selected = provider?.id == currentId
            item.option.isSelected = selected
            item.check.visibility = if (selected) View.VISIBLE else View.INVISIBLE
            item.divider.visibility = if (index > 0 && provider != null) View.VISIBLE else View.GONE
            item.modelName.text = provider?.name ?: "手动记账"
            if (provider == null) {
                item.modelBadge.visibility = View.GONE
                item.manualIcon.visibility = View.VISIBLE
                item.modelValue.text = "不使用 AI 识别"
            } else {
                item.modelBadge.text = providerBadge(provider)
                item.modelValue.text = ModelConfigStore.getModelName(provider.id)
            }
            item.option.setOnClickListener {
                if (selected) return@setOnClickListener
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                if (provider == null) {
                    confirmAction("切换为手动记账？", "将暂停文字、图片和支付页面的 AI 识别。模型配置会保留。", "关闭识别") {
                        ModelConfigStore.setCurrentProviderId(null)
                        refreshUi()
                    }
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
        connectionJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { LlmService.testConnection(active) }
            }
            button.isEnabled = true
            button.text = if (result.isSuccess) "连接成功 · 再次测试" else "连接失败 · 点击重试"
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
    }
}
