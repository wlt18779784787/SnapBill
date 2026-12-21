package org.snapbill.app.ui.settings

import android.graphics.Typeface
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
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
import org.snapbill.app.util.showSnackbar
import org.snapbill.app.util.tint

class ModelSettingsFragment : Fragment(R.layout.fragment_model_settings) {

    private var _binding: FragmentModelSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentModelSettingsBinding.bind(view)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.rowManageProviders.setOnClickListener {
            (activity as? MainActivity)?.openDetail(ModelProvidersFragment())
        }
        binding.rowTestConnection.setOnClickListener { testCurrentModel() }
        binding.rowDisableModel.setOnClickListener { confirmDisableModel() }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        val currentId = ModelConfigStore.getCurrentProviderId()
        val active = ModelConfigStore.getActiveModel()
        binding.currentModelBadge.text = active?.let { providerBadge(it.provider) } ?: "AI"
        binding.currentModelValue.text = when (active) {
            null -> "未启用 AI"
            else -> active.modelName
        }
        binding.currentModelSubtitle.text = when (active) {
            null -> "添加并选择一个模型服务后可启用智能识别"
            else -> "${active.provider.name} · 用于文字、图片和支付页面解析"
        }
        binding.rowDisableModel.visibility = if (active == null) View.GONE else View.VISIBLE
        binding.disableModelDivider.visibility = if (active == null) View.GONE else View.VISIBLE
        binding.testResultIcon.visibility = View.GONE
        binding.testProgress.visibility = View.GONE
        binding.testResultText.apply {
            text = if (active == null) "尚未启用" else "点击测试连接"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            visibility = View.VISIBLE
        }

        binding.configuredModelsContainer.removeAllViews()
        val configured = ModelProviders.ALL.filter {
            ModelConfigStore.isProviderConfigured(it.id)
        }
        if (configured.isEmpty()) {
            val empty = android.widget.TextView(requireContext()).apply {
                text = "还没有可用模型\n先从下方添加一个模型服务"
                textSize = 14f
                gravity = android.view.Gravity.CENTER
                setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                setPadding(24, 26.dp, 24, 26.dp)
            }
            binding.configuredModelsContainer.addView(empty)
            return
        }

        configured.forEachIndexed { index, provider ->
            val item = ItemConfiguredModelBinding.inflate(
                layoutInflater, binding.configuredModelsContainer, false
            )
            val selected = provider.id == currentId
            item.configuredModelBadge.text = providerBadge(provider)
            item.configuredModelName.text = provider.name
            item.configuredModelValue.text = ModelConfigStore.getModelName(provider.id)
            item.configuredModelCheckWrap.visibility =
                if (selected) View.VISIBLE else View.INVISIBLE
            item.configuredModelName.setTypeface(
                Typeface.DEFAULT,
                if (selected) Typeface.BOLD else Typeface.NORMAL
            )
            item.root.setBackgroundColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (selected) R.color.theme_blue_light else R.color.white
                )
            )
            item.configuredModelDivider.visibility =
                if (index == configured.lastIndex) View.GONE else View.VISIBLE
            item.configuredModelRow.setOnClickListener {
                if (selected) return@setOnClickListener
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                ModelConfigStore.setCurrentProviderId(provider.id)
                refreshUi()
                binding.configuredModelsContainer.animate().cancel()
                binding.configuredModelsContainer.apply {
                    alpha = 0.72f
                    scaleX = 0.992f
                    scaleY = 0.992f
                    animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(180)
                        .start()
                }
                showSnackbar(binding.root, "已设为当前模型")
            }
            binding.configuredModelsContainer.addView(item.root)
        }
    }

    private fun testCurrentModel() {
        val active = ModelConfigStore.getActiveModel()
        if (active == null) {
            showTestResult("请先添加并选择一个模型服务", false)
            return
        }
        binding.rowTestConnection.isEnabled = false
        binding.testProgress.visibility = View.VISIBLE
        binding.testResultIcon.visibility = View.GONE
        binding.testResultText.apply {
            text = "正在测试连接…"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { LlmService.testConnection(active) }
            }
            if (_binding == null) return@launch
            binding.rowTestConnection.isEnabled = true
            binding.testProgress.visibility = View.GONE
            result.onSuccess {
                showTestResult("连接正常", true)
            }.onFailure {
                showTestResult(it.message?.take(80) ?: "连接失败", false)
            }
        }
    }

    private fun showTestResult(message: String, success: Boolean) {
        val color = ContextCompat.getColor(
            requireContext(),
            if (success) R.color.theme_blue else R.color.danger
        )
        binding.testResultIcon.apply {
            visibility = View.VISIBLE
            setImageResource(if (success) R.drawable.ic_check else R.drawable.ic_close)
            tint(if (success) R.color.theme_blue else R.color.danger)
        }
        binding.testResultText.apply {
            text = message
            setTextColor(color)
            visibility = View.VISIBLE
        }
    }

    private fun confirmDisableModel() {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("关闭 AI 识别？")
            .setMessage("关闭后，手动记账仍可正常使用，文字、图片和支付页面将不再调用 AI。已保存的服务商配置会保留。")
            .setNegativeButton("取消", null)
            .setPositiveButton("关闭识别") { _, _ ->
                ModelConfigStore.setCurrentProviderId(null)
                refreshUi()
                showSnackbar(binding.root, "已关闭 AI 识别")
            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
                ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger))
        }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()

    companion object {
        fun providerBadge(provider: ModelProvider): String = when (provider.id) {
            ModelProviders.DEEPSEEK -> "D"
            ModelProviders.KIMI -> "K"
            ModelProviders.YUANBAO -> "元"
            else -> "自"
        }
    }
}
