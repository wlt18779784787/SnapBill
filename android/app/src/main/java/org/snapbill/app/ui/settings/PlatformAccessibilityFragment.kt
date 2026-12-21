package org.snapbill.app.ui.settings

import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.snapbill.app.R
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.databinding.FragmentPlatformAccessibilityBinding
import org.snapbill.app.databinding.ItemPlatformAppBinding
import org.snapbill.app.util.showSnackbar
import org.snapbill.app.util.tint

class PlatformAccessibilityFragment : Fragment(R.layout.fragment_platform_accessibility) {

    private var _binding: FragmentPlatformAccessibilityBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlatformAccessibilityBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnAddApp.setOnClickListener { showInstalledApps() }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) refresh()
    }

    private fun refresh() {
        val context = requireContext()
        binding.platformContainer.removeAllViews()
        val packages = SmartBookkeepingSettings.pageApps().toList().sortedWith(
            compareBy(
                { SmartBookkeepingSettings.displayLabel(context, it).lowercase() },
                { it }
            )
        )
        val enabledInstalledCount = SmartBookkeepingSettings.enabledPageApps().count {
            SmartBookkeepingSettings.isPackageInstalled(context, it)
        }
        binding.platformSubtitle.text =
            "已启用 $enabledInstalledCount 个平台 · 仅读取支付结果文字"

        packages.forEachIndexed { index, packageName ->
            val item = ItemPlatformAppBinding.inflate(
                layoutInflater, binding.platformContainer, false
            )
            val installed = SmartBookkeepingSettings.isPackageInstalled(context, packageName)
            item.platformName.text =
                SmartBookkeepingSettings.displayLabel(context, packageName)
            item.platformDescription.text = when {
                !installed -> "未安装"
                SmartBookkeepingSettings.isPageAppEnabled(packageName) ->
                    "识别支付成功页 · ${packageName.take(28)}"
                else ->
                    "未启用 · ${packageName.take(28)}"
            }
            val appIcon = runCatching {
                context.packageManager.getApplicationIcon(packageName)
            }.getOrNull()
            if (appIcon != null) {
                item.platformIcon.setImageDrawable(appIcon)
                item.platformIcon.imageTintList = null
            } else {
                item.platformIcon.setImageResource(R.drawable.ic_bill)
                item.platformIcon.tint(R.color.theme_blue)
            }
            item.platformSwitch.setOnCheckedChangeListener(null)
            item.platformSwitch.isChecked =
                installed && SmartBookkeepingSettings.isPageAppEnabled(packageName)
            item.platformSwitch.isEnabled = installed
            item.platformRow.isEnabled = installed
            item.platformRow.alpha = if (installed) 1f else 0.55f
            item.platformSwitch.setOnCheckedChangeListener { _, checked ->
                if (!installed) return@setOnCheckedChangeListener
                SmartBookkeepingSettings.setPageAppEnabled(packageName, checked)
                refresh()
            }
            item.platformDivider.visibility =
                if (index == packages.lastIndex) View.GONE else View.VISIBLE
            binding.platformContainer.addView(item.root)
        }
    }

    private fun showInstalledApps() {
        val context = requireContext()
        val installed = SmartBookkeepingSettings.customLaunchableApps(context)
            .filterNot { (packageName, _) ->
                SmartBookkeepingSettings.pageApps().contains(packageName)
            }
        if (installed.isEmpty()) {
            showSnackbar(binding.root, "没有可添加的应用")
            return
        }
        val labels = installed.map { "${it.second}\n${it.first}" }.toTypedArray()
        MaterialAlertDialogBuilder(context)
            .setTitle("选择要识别的应用")
            .setItems(labels) { _, which ->
                val (packageName, _) = installed[which]
                SmartBookkeepingSettings.addPageApp(packageName, enabled = true)
                refresh()
                showSnackbar(binding.root, "已添加并开启页面识别")
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
