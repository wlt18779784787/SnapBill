package org.snapbill.app.ui.add

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.databinding.FragmentAddImageBinding
import org.snapbill.app.service.LlmException
import org.snapbill.app.service.LlmService
import org.snapbill.app.ui.settings.ModelSettingsFragment
import org.snapbill.app.util.ImageUtils
import org.snapbill.app.util.billResultText
import org.snapbill.app.util.showSnackbar
import java.io.File

class AddImageFragment : Fragment(R.layout.fragment_add_image) {

    private var _binding: FragmentAddImageBinding? = null
    private val binding get() = _binding!!

    private var pendingCameraUri: Uri? = null
    private var isProcessing = false

    private val pickMedia = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handleSelectedImage(uri)
    }

    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) handleSelectedImage(uri)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAddImageBinding.bind(view)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnGoSettingsImage.setOnClickListener { openModelSettings() }
        binding.btnErrorSettings.setOnClickListener { openModelSettings() }
        binding.btnChooseImage.setOnClickListener {
            if (ModelConfigStore.getActiveModel() == null) {
                updateModelState()
            } else {
                ImageSourceSheet().show(parentFragmentManager, "imageSourceSheet")
            }
        }

        parentFragmentManager.setFragmentResultListener(
            ImageSourceSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            when (bundle.getString(ImageSourceSheet.RESULT_KEY)) {
                "camera" -> launchCamera()
                "gallery" -> launchGallery()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateModelState()
    }

    private fun openModelSettings() {
        (activity as? MainActivity)?.openDetail(ModelSettingsFragment())
    }

    private fun updateModelState() {
        val active = ModelConfigStore.getActiveModel()
        binding.currentModelHintImage.text =
            "当前模型：${active?.let { "${it.provider.name} · ${it.modelName}" } ?: "未配置"}"
        when {
            active == null -> {
                binding.imagePromptText.text = "还没有配置模型，去设置里填一个 API Key 即可使用。"
                binding.imagePromptCard.visibility = View.VISIBLE
                binding.btnChooseImage.isEnabled = false
            }
            !active.supportsVision -> {
                binding.imagePromptText.text =
                    "当前模型 ${active.provider.name} 不支持图片，请到设置换一个支持看图的模型。"
                binding.imagePromptCard.visibility = View.VISIBLE
                binding.btnChooseImage.isEnabled = false
            }
            else -> {
                binding.imagePromptCard.visibility = View.GONE
                binding.btnChooseImage.isEnabled = !isProcessing
            }
        }
    }

    private fun launchGallery() {
        try {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: Exception) {
            showImageError("无法打开相册：${e.message ?: "未知错误"}")
        }
    }

    private fun launchCamera() {
        try {
            val dir = File(requireContext().cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "IMG_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.fileprovider",
                file
            )
            pendingCameraUri = uri
            takePicture.launch(uri)
        } catch (e: Exception) {
            showImageError("无法打开相机：${e.message ?: "请确认设备有可用的相机应用"}")
        }
    }

    private fun handleSelectedImage(uri: Uri) {
        if (isProcessing) return
        val active = ModelConfigStore.getActiveModel()
        if (active == null) {
            updateModelState()
            return
        }
        if (!active.supportsVision) {
            showImageError("当前模型 ${active.provider.name} 不支持图片，请到设置换一个支持看图的模型", true)
            return
        }

        isProcessing = true
        binding.imageResultCard.visibility = View.GONE
        binding.imageErrorText.visibility = View.GONE
        binding.btnErrorSettings.visibility = View.GONE
        binding.previewCard.visibility = View.VISIBLE
        binding.previewImage.setImageBitmap(null)
        binding.imageLoadingRow.visibility = View.VISIBLE
        binding.btnChooseImage.isEnabled = false
        binding.btnChooseImage.text = "正在识别…"

        val appContext = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val preview = withContext(Dispatchers.IO) {
                    ImageUtils.decodePreview(appContext, uri, 900)
                }
                if (_binding == null) return@launch
                if (preview != null) {
                    binding.previewImage.setImageBitmap(preview)
                } else {
                    binding.previewCard.visibility = View.GONE
                }

                val bill = withContext(Dispatchers.IO) {
                    val base64 = ImageUtils.encodeJpegBase64(appContext, uri)
                    val parsed = LlmService.parseImage(active, base64)
                    val draft = Bill(
                        amount = parsed.amount,
                        type = parsed.type,
                        category = parsed.category,
                        merchant = parsed.merchant,
                        note = parsed.note,
                        source = "image",
                        rawText = listOf(parsed.merchant, parsed.note).filter { it.isNotBlank() }.joinToString(" "),
                        billTime = parsed.billTime
                    )
                    val id = BillService.addBill(draft)
                    draft.copy(id = id)
                }
                if (_binding == null) return@launch
                binding.imageResultCard.visibility = View.VISIBLE
                binding.imageResultText.text = billResultText(bill)
                showSnackbar(binding.root, "已保存")
            } catch (e: Exception) {
                if (_binding == null) return@launch
                val message = e.message ?: "识别失败，请重试"
                val showSettings = e is LlmException && e.code == "NO_VISION" ||
                    message.contains("设置") || message.contains("模型") || message.contains("Key")
                showImageError(message, showSettings)
            } finally {
                isProcessing = false
                if (_binding != null) {
                    binding.imageLoadingRow.visibility = View.GONE
                    binding.btnChooseImage.text = "选择图片并识别"
                    updateModelState()
                }
            }
        }
    }

    private fun showImageError(message: String, showSettings: Boolean = false) {
        if (_binding == null) return
        binding.imageResultCard.visibility = View.GONE
        binding.imageErrorText.text = message
        binding.imageErrorText.visibility = View.VISIBLE
        binding.btnErrorSettings.visibility = if (showSettings) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
