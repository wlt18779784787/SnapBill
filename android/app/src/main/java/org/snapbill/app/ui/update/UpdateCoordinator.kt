package org.snapbill.app.ui.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.BuildConfig
import org.snapbill.app.R
import org.snapbill.app.databinding.SheetUpdateBinding
import org.snapbill.app.service.UpdateCheckResult
import org.snapbill.app.service.UpdateInfo
import org.snapbill.app.service.UpdateService
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar
import java.io.File
import java.util.Locale

class UpdateCoordinator(
    private val activity: AppCompatActivity,
    private val rootView: View
) {

    private val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var updateDialog: BottomSheetDialog? = null
    private var downloadJob: Job? = null
    private var shownVersion: String? = null

    fun checkSilently() {
        if (activity.isFinishing || activity.isDestroyed) return
        activity.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { UpdateService.checkLatest(BuildConfig.VERSION_NAME) }
            }
            if (activity.isFinishing || activity.isDestroyed) return@launch
            result.onSuccess { check ->
                if (check is UpdateCheckResult.Available) {
                    showPrompt(check.info, force = false)
                }
            }
        }
    }

    fun showPrompt(info: UpdateInfo, force: Boolean = true) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (!force && shownVersion == info.version) return
        val existing = updateDialog
        if (existing?.isShowing == true) return
        shownVersion = info.version
        pendingInstallResumed = false

        val dialog = BottomSheetDialog(activity)
        val binding = SheetUpdateBinding.inflate(LayoutInflater.from(dialog.context))
        binding.versionLine.text = "v${info.version}  ·  当前 v${BuildConfig.VERSION_NAME}"
        binding.releaseNotes.text = displayReleaseNotes(info.releaseNotes)
        binding.packageSize.text = if (info.size > 0L) {
            String.format(Locale.US, "%.1f MB", info.size / 1024.0 / 1024.0)
        } else {
            "Android APK"
        }
        binding.close.installPressScale(0.92f)
        binding.laterButton.installPressScale(0.96f)
        binding.updateButton.installPressScale(0.96f)
        binding.close.setOnClickListener { dialog.dismiss() }
        binding.laterButton.setOnClickListener { dialog.dismiss() }
        binding.updateButton.setOnClickListener {
            startDownload(info, binding, dialog)
        }

        dialog.setContentView(binding.root)
        dialog.behavior.apply {
            isFitToContents = true
            skipCollapsed = true
            isHideable = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
        dialog.setOnDismissListener {
            if (updateDialog === dialog) updateDialog = null
            if (downloadJob?.isActive == true) {
                downloadJob?.cancel()
                downloadJob = null
            }
        }
        dialog.setOnShowListener {
            animateSheetUp(dialog)
        }
        updateDialog = dialog
        dialog.show()
    }

    private fun startDownload(
        info: UpdateInfo,
        binding: SheetUpdateBinding,
        dialog: BottomSheetDialog
    ) {
        if (downloadJob?.isActive == true) return
        binding.updateButton.isEnabled = false
        binding.laterButton.isEnabled = false
        binding.updateButton.text = "下载中…"
        binding.downloadProgress.isVisible = true
        binding.statusText.isVisible = true
        binding.statusText.text = "正在下载安装包，请保持网络连接"

        downloadJob = activity.lifecycleScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    UpdateService.downloadApk(activity.applicationContext, info) { percent ->
                        activity.runOnUiThread {
                            if (dialog.isShowing) {
                                binding.downloadProgress.progress = percent
                                binding.statusText.text = "下载 $percent%"
                            }
                        }
                    }
                }
                downloadJob = null
                if (activity.isFinishing || activity.isDestroyed) return@launch
                dialog.dismiss()
                installApk(apk)
                if (!prefs.contains(KEY_PENDING_APK)) {
                    shownVersion = null
                }
            } catch (e: Exception) {
                downloadJob = null
                if (activity.isFinishing || activity.isDestroyed) return@launch
                if (dialog.isShowing) {
                    binding.updateButton.isEnabled = true
                    binding.laterButton.isEnabled = true
                    binding.updateButton.text = "重试"
                    binding.downloadProgress.isVisible = false
                    binding.statusText.text = e.message ?: "下载失败，请重试"
                }
            }
        }
    }

    fun resumePendingInstall() {
        if (pendingInstallResumed) return
        val apkPath = prefs.getString(KEY_PENDING_APK, null) ?: return
        val apk = File(apkPath)
        if (!apk.isFile) {
            prefs.edit().remove(KEY_PENDING_APK).apply()
            pendingInstallResumed = false
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            activity.packageManager.canRequestPackageInstalls()
        ) {
            pendingInstallResumed = true
            installApk(apk)
        } else {
            pendingInstallResumed = false
        }
    }

    private fun installApk(apk: File) {
        if (!apk.isFile) {
            showSnackbar(rootView, "安装包不存在，请重新检查更新")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            prefs.edit().putString(KEY_PENDING_APK, apk.absolutePath).apply()
            showSnackbar(rootView, "允许安装未知应用后会继续安装")
            try {
                activity.startActivity(
                    Intent(
                        AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${activity.packageName}")
                    )
                )
            } catch (e: Exception) {
                showSnackbar(rootView, "无法打开系统设置，请手动允许安装未知应用")
            }
            return
        }
        launchInstaller(apk)
    }

    private fun launchInstaller(apk: File) {
        try {
            val uri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                apk
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            prefs.edit().remove(KEY_PENDING_APK).apply()
            pendingInstallResumed = false
            activity.startActivity(intent)
        } catch (e: Exception) {
            showSnackbar(rootView, "无法打开安装程序：${e.message ?: "未知错误"}")
        }
    }

    private fun animateSheetUp(dialog: BottomSheetDialog) {
        val container = dialog.findViewById<View>(
            com.google.android.material.R.id.design_bottom_sheet
        ) ?: return
        container.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        val content = (container as? ViewGroup)?.getChildAt(0) ?: return
        content.translationY = maxOf(
            container.height,
            content.height,
            activity.resources.displayMetrics.heightPixels
        ).toFloat()
        content.post {
            content.animate()
                .translationY(0f)
                .setDuration(360L)
                .setInterpolator(
                    android.view.animation.PathInterpolator(0.16f, 1f, 0.3f, 1f)
                )
                .start()
        }
    }

    private fun displayReleaseNotes(raw: String): String {
        val cleaned = raw
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filterNot { it.contains("Full Changelog", ignoreCase = true) }
            .joinToString("\n")
            .removePrefix("**")
            .removeSuffix("**")
        return cleaned.ifBlank { "稳定性改进、界面体验优化与问题修复。" }.take(900)
    }

    fun dispose() {
        downloadJob?.cancel()
        downloadJob = null
        updateDialog?.dismiss()
        updateDialog = null
    }
    private var pendingInstallResumed = false

    companion object {
        private const val PREFS_NAME = "updates"
        private const val KEY_PENDING_APK = "pending_install_apk"
    }
}
