package org.snapbill.app.ui.settings

import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.BuildConfig
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.ModelProviders
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.databinding.FragmentSettingsBinding
import org.snapbill.app.service.MerchantRuleStore
import org.snapbill.app.service.UpdateCheckResult
import org.snapbill.app.service.UpdateInfo
import org.snapbill.app.service.UpdateService
import org.snapbill.app.ui.bills.PendingBillsFragment
import org.snapbill.app.ui.export.ExportFragment
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private var isBusy = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSettingsBinding.bind(view)
        isBusy = false
        binding.btnTheme.setOnClickListener {
            (activity as? MainActivity)?.toggleTheme()
        }
        binding.rowModelConfig.setOnClickListener {
            (activity as? MainActivity)?.openDetail(ModelSettingsFragment())
        }
        binding.rowSmartBookkeeping.setOnClickListener {
            (activity as? MainActivity)?.openDetail(SmartBookkeepingFragment())
        }
        binding.rowPendingBills.setOnClickListener {
            (activity as? MainActivity)?.openDetail(PendingBillsFragment())
        }
        binding.rowMerchantRules.setOnClickListener {
            (activity as? MainActivity)?.openDetail(MerchantRulesFragment())
        }
        binding.rowExport.setOnClickListener {
            (activity as? MainActivity)?.openDetail(ExportFragment())
        }
        binding.rowPlatforms.setOnClickListener {
            (activity as? MainActivity)?.openDetail(PlatformAccessibilityFragment())
        }
        binding.rowCheckUpdate.setOnClickListener { checkForUpdates() }
        binding.rowAbout.setOnClickListener {
            (activity as? MainActivity)?.openDetail(AboutFragment())
        }
        listOf(
            binding.btnTheme, binding.rowModelConfig, binding.rowSmartBookkeeping,
            binding.rowPendingBills, binding.rowMerchantRules, binding.rowExport,
            binding.rowPlatforms, binding.rowCheckUpdate, binding.rowAbout
        ).forEach { it.installPressScale(0.97f) }
        parentFragmentManager.setFragmentResultListener(
            MainActivity.KEY_BILLS_CHANGED, viewLifecycleOwner
        ) { _, _ -> refreshHomeState() }
    }

    override fun onResume() {
        super.onResume()
        refreshHomeState()
    }

    private fun refreshHomeState() {
        if (_binding == null) return
        val active = ModelConfigStore.getActiveModel()
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        ImageViewCompat.setImageTintList(
            binding.btnTheme,
            ContextCompat.getColorStateList(
                requireContext(),
                R.color.text_primary
            )
        )
        binding.btnTheme.setImageResource(if (dark) R.drawable.ic_sun else R.drawable.ic_moon)
        binding.btnTheme.contentDescription = if (dark) "切换到浅色主题" else "切换到深色主题"
        binding.rowModelConfig.alpha = if (active == null) 0.72f else 1f
        val model = ModelConfigStore.getModelName(active?.provider?.id.orEmpty())
        binding.currentModelSummary.text = if (active == null) {
            "未配置，点击添加识别模型"
        } else {
            "${active.provider.name} · $model"
        }
        binding.currentModelCapability.text = when {
            active == null -> "未启用"
            active.provider.supportsVision -> "可看图"
            else -> "仅文字"
        }

        val smartEnabled = SmartBookkeepingSettings.isEnabled()
        val sourceCount = listOf(
            SmartBookkeepingSettings.WECHAT_PACKAGE,
            SmartBookkeepingSettings.ALIPAY_PACKAGE
        ).count { SmartBookkeepingSettings.isAppEnabled(it) }
        binding.smartSummary.text = if (smartEnabled) "已开启" else "已关闭"
        binding.smartSummary.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (smartEnabled) R.color.mint else R.color.text_secondary
            )
        )
        binding.smartSubtitle.text = if (smartEnabled) {
            "$sourceCount 个来源正在监听"
        } else {
            "已暂停自动识别"
        }
        binding.pendingBillsCount.text = "${PendingBillService.count()} 笔"
        binding.merchantRulesCount.text = "${MerchantRuleStore.all(requireContext()).size} 条"
        val platforms = SmartBookkeepingSettings.enabledPageApps().count {
            SmartBookkeepingSettings.isPackageInstalled(requireContext(), it)
        }
        binding.platformsCount.text = "$platforms 个"
        binding.versionText.text = BuildConfig.VERSION_NAME
        binding.versionFooter.text =
            "版本 ${BuildConfig.VERSION_NAME} · 为每天几秒钟的记录而设计"
    }

    private fun checkForUpdates() {
        if (isBusy) {
            showSnackbar(binding.root, "正在处理，请稍候")
            return
        }
        isBusy = true
        binding.updateSubtitle.text = "检查中…"
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { UpdateService.checkLatest(BuildConfig.VERSION_NAME) }
            }
            if (_binding == null) return@launch
            isBusy = false
            result.onSuccess { check ->
                when (check) {
                    is UpdateCheckResult.UpToDate -> {
                        binding.updateSubtitle.text = "当前已是最新版本"
                        showSnackbar(binding.root, "已是最新版本（v${check.latestVersion}）")
                    }
                    is UpdateCheckResult.Available -> {
                        binding.updateSubtitle.text = "发现 v${check.info.version}"
                        showUpdatePrompt(check.info)
                    }
                }
            }.onFailure { e ->
                binding.updateSubtitle.text = "检查失败，点击重试"
                showSnackbar(binding.root, e.message ?: "检查更新失败")
            }
        }
    }

    private fun showUpdatePrompt(info: UpdateInfo) {
        (activity as? MainActivity)?.showUpdatePrompt(info, force = true)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        isBusy = false
        _binding = null
    }
}
