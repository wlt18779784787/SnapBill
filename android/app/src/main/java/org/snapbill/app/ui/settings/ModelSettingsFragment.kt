package org.snapbill.app.ui.settings

import android.animation.AnimatorSet
import android.animation.Keyframe
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.DialogInterface
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Property
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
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

class ModelSettingsFragment : Fragment(R.layout.fragment_model_settings) {

    private var _binding: FragmentModelSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentModelSettingsBinding.bind(view)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnAddModel.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(TAG_ADD_SHEET) == null) {
                ModelAddSheet().show(parentFragmentManager, TAG_ADD_SHEET)
            }
        }
        binding.btnTestConnection.setOnClickListener { testCurrentModel() }
        binding.btnDisableModel.setOnClickListener { confirmDisableModel() }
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

    private fun refreshUi(animateProviderId: String? = null) {
        val active = ModelConfigStore.getActiveModel()
        val currentId = active?.provider?.id

        binding.testConnectionReset()
        binding.actionsRow.visibility = if (active == null) View.GONE else View.VISIBLE
        binding.btnDisableModel.visibility = if (active == null) View.GONE else View.VISIBLE

        val configured = ModelProviders.ALL.filter {
            ModelConfigStore.isProviderConfigured(it.id)
        }
        binding.configuredModelsContainer.removeAllViews()
        binding.emptyState.visibility = if (configured.isEmpty()) View.VISIBLE else View.GONE
        binding.modelsHint.visibility = if (configured.isEmpty()) View.GONE else View.VISIBLE
        binding.configuredSectionTitle.visibility =
            if (configured.isEmpty()) View.GONE else View.VISIBLE
        if (configured.isEmpty()) return

        configured.forEach { provider ->
            val item = ItemConfiguredModelBinding.inflate(
                layoutInflater, binding.configuredModelsContainer, false
            )
            val selected = provider.id == currentId
            val animate = selected && provider.id == animateProviderId
            bindItem(item, provider, selected, animate)
            binding.configuredModelsContainer.addView(item.root)
            if (animate) item.root.post { playSelectionAnimation(item) }
        }
    }

    private fun FragmentModelSettingsBinding.testConnectionReset() {
        btnTestConnection.isEnabled = true
        btnTestConnection.text = "测试连接"
    }

    private fun bindItem(
        item: ItemConfiguredModelBinding,
        provider: ModelProvider,
        selected: Boolean,
        animate: Boolean
    ) {
        val context = requireContext()
        val blue = ContextCompat.getColor(context, R.color.theme_blue)
        val white = ContextCompat.getColor(context, R.color.white)
        val primary = ContextCompat.getColor(context, R.color.text_primary)
        val secondary = ContextCompat.getColor(context, R.color.text_secondary)
        val separator = ContextCompat.getColor(context, R.color.separator)
        val blueLight = ContextCompat.getColor(context, R.color.theme_blue_light)

        item.modelBadge.text = providerBadge(provider)
        item.modelName.text = provider.name
        item.modelValue.text = ModelConfigStore.getModelName(provider.id)

        // M2 蓝底反色：选中整卡变主蓝，其余保持白卡 + 发丝描边，全部零阴影
        item.modelCard.setCardBackgroundColor(if (selected) blue else white)
        item.modelCard.setStrokeColor(if (selected) blue else separator)
        item.modelCard.setCardElevation(0f)
        item.modelName.setTextColor(if (selected) white else primary)
        item.modelValue.setTextColor(if (selected) Color.argb(200, 255, 255, 255) else secondary)
        item.modelBadgeWrap.setCardBackgroundColor(
            if (selected) Color.argb(51, 255, 255, 255) else blueLight
        )
        item.modelBadge.setTextColor(if (selected) white else blue)

        item.usingPill.visibility = if (selected) View.VISIBLE else View.GONE
        (item.usingPill.background?.mutate() as? GradientDrawable)?.setColor(
            Color.argb(51, 255, 255, 255)
        )
        (item.usingDot.background?.mutate() as? GradientDrawable)?.setColor(white)
        item.usingText.setTextColor(white)

        val radioBg = if (selected) {
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(white)
            }
        } else {
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(dp(1.5f).toInt(), ContextCompat.getColor(context, R.color.text_tertiary))
            }
        }
        item.radioBg.background = radioBg
        item.radioDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(blue)
        }
        item.radioDot.visibility = if (selected) View.VISIBLE else View.INVISIBLE
        item.radioBox.scaleX = 1f
        item.radioBox.scaleY = 1f
        item.modelCard.scaleX = 1f
        item.modelCard.scaleY = 1f
        if (selected && animate) {
            item.radioDot.scaleX = 0f
            item.radioDot.scaleY = 0f
        } else {
            item.radioDot.scaleX = 1f
            item.radioDot.scaleY = 1f
        }

        item.modelCard.setOnClickListener { card ->
            if (selected) return@setOnClickListener
            card.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            ModelConfigStore.setCurrentProviderId(provider.id)
            refreshUi(animateProviderId = provider.id)
            showSnackbar(binding.root, "已切换到 ${provider.name}")
        }
    }

    private fun playSelectionAnimation(item: ItemConfiguredModelBinding) {
        val card = ObjectAnimator.ofPropertyValuesHolder(
            item.modelCard,
            keyframes(View.SCALE_X, 0.972f, 1.012f, 1f),
            keyframes(View.SCALE_Y, 0.972f, 1.012f, 1f)
        ).setDuration(500)
        val ring = ObjectAnimator.ofPropertyValuesHolder(
            item.radioBox,
            keyframes(View.SCALE_X, 1f, 0.78f, 1.14f, 0.94f, 1.04f, 1f),
            keyframes(View.SCALE_Y, 1f, 0.78f, 1.14f, 0.94f, 1.04f, 1f)
        ).setDuration(560)
        val dot = ObjectAnimator.ofPropertyValuesHolder(
            item.radioDot,
            keyframes(View.SCALE_X, 0f, 1.55f, 0.82f, 1.16f, 0.95f, 1f),
            keyframes(View.SCALE_Y, 0f, 1.55f, 0.82f, 1.16f, 0.95f, 1f)
        ).setDuration(600)
        AnimatorSet().apply {
            playTogether(card, ring, dot)
            start()
        }
    }

    private fun keyframes(property: Property<View, Float>, vararg values: Float): PropertyValuesHolder {
        val lastIndex = (values.size - 1).coerceAtLeast(1)
        val frames = values.mapIndexed { index, value ->
            Keyframe.ofFloat(index / lastIndex.toFloat(), value).apply {
                interpolator = AccelerateDecelerateInterpolator()
            }
        }
        return PropertyValuesHolder.ofKeyframe(property, *frames.toTypedArray())
    }

    private fun testCurrentModel() {
        val active = ModelConfigStore.getActiveModel()
        if (active == null) {
            showSnackbar(binding.root, "请先添加并选择一个模型服务")
            return
        }
        binding.btnTestConnection.isEnabled = false
        binding.btnTestConnection.text = "正在测试…"
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { LlmService.testConnection(active) }
            }
            if (_binding == null) return@launch
            binding.btnTestConnection.isEnabled = true
            binding.btnTestConnection.text = "测试连接"
            result.onSuccess {
                showSnackbar(binding.root, "连接正常")
            }.onFailure {
                showSnackbar(binding.root, it.message?.take(80) ?: "连接失败")
            }
        }
    }

    private fun confirmDisableModel() {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("关闭 AI 识别？")
            .setMessage("关闭后，手动记账仍可正常使用，文字、图片和支付页面将不再调用 AI。已保存的模型配置会保留。")
            .setNegativeButton("取消", null)
            .setPositiveButton("关闭识别") { _, _ ->
                ModelConfigStore.setCurrentProviderId(null)
                refreshUi()
                showSnackbar(binding.root, "已关闭 AI 识别")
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

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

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
