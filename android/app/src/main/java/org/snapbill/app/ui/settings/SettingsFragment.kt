package org.snapbill.app.ui.settings

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings as AndroidSettings
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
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
import org.snapbill.app.ui.confirmAction
import org.snapbill.app.ui.export.ExportFragment
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar
import java.io.File
import java.util.Locale

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private var isBusy = false
    private var pendingInstallApk: String? = null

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
        resumePendingInstall()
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
                        showUpdateDialog(check.info)
                    }
                }
            }.onFailure { e ->
                binding.updateSubtitle.text = "检查失败，点击重试"
                showSnackbar(binding.root, e.message ?: "检查更新失败")
            }
        }
    }

    private fun showUpdateDialog(info: UpdateInfo) {
        val notes = info.releaseNotes.ifBlank { "修复问题并优化体验。" }.take(600)
        val sizeLine = if (info.size > 0L) {
            String.format(Locale.US, "\n\n安装包大小：%.1f MB", info.size / 1024.0 / 1024.0)
        } else {
            ""
        }
        confirmAction(
            title = "发现新版本 v${info.version}",
            message = notes + sizeLine,
            action = "立即更新"
        ) {
            downloadAndInstall(info)
        }
    }

    private fun downloadAndInstall(info: UpdateInfo) {
        if (isBusy) return
        isBusy = true
        binding.updateSubtitle.text = "下载中…"
        val appContext = requireContext().applicationContext
        val mainHandler = Handler(Looper.getMainLooper())
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    UpdateService.downloadApk(appContext, info) { percent ->
                        mainHandler.post {
                            if (_binding != null) {
                                binding.updateSubtitle.text = "下载 $percent%"
                            }
                        }
                    }
                }
                if (_binding == null) return@launch
                isBusy = false
                binding.updateSubtitle.text = "准备安装…"
                startInstall(apk.absolutePath)
            } catch (e: Exception) {
                if (_binding == null) return@launch
                isBusy = false
                binding.updateSubtitle.text = "下载失败，点击重试"
                showSnackbar(binding.root, e.message ?: "下载失败")
            }
        }
    }

    private fun resumePendingInstall() {
        val apkPath = pendingInstallApk ?: return
        val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            requireContext().packageManager.canRequestPackageInstalls()
        if (canInstall) {
            startInstall(apkPath)
        } else {
            binding.updateSubtitle.text = "待允许安装"
        }
    }

    private fun startInstall(apkPath: String) {
        val context = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            pendingInstallApk = apkPath
            binding.updateSubtitle.text = "允许未知来源"
            try {
                startActivity(
                    Intent(
                        AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            } catch (e: Exception) {
                showSnackbar(binding.root, "无法打开系统设置，请手动允许安装未知应用")
            }
            return
        }

        pendingInstallApk = null
        val apkFile = File(apkPath)
        if (!apkFile.exists()) {
            binding.updateSubtitle.text = "检查是否有新版本"
            showSnackbar(binding.root, "安装包不存在，请重新检查更新")
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
            binding.updateSubtitle.text = "检查是否有新版本"
            showSnackbar(binding.root, "已打开安装程序")
        } catch (e: Exception) {
            binding.updateSubtitle.text = "检查是否有新版本"
            showSnackbar(binding.root, "无法打开安装程序：${e.message ?: "未知错误"}")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        isBusy = false
        _binding = null
    }
}
