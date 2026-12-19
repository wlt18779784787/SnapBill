package org.snapbill.app.ui.add

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.Categories
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.FragmentAddBillBinding
import org.snapbill.app.databinding.ItemCategoryBinding
import org.snapbill.app.databinding.ItemSubcategoryBinding
import org.snapbill.app.service.LlmService
import org.snapbill.app.util.ImageUtils
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.color
import org.snapbill.app.util.tint
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class AddBillFragment : Fragment(R.layout.fragment_add_bill) {

    private var _binding: FragmentAddBillBinding? = null
    private val binding get() = _binding!!

    private var selectedImageUri: Uri? = null
    private var pendingCameraUri: Uri? = null
    private var isBusy = false

    private var selectedCategory: String? = null
    private var selectedSubcategory: String = ""
    private var selectedTime: String = TimeUtils.nowBillTime()
    private var pendingDate: Triple<Int, Int, Int>? = null

    private val pickMedia = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) setSelectedImage(uri)
    }

    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) setSelectedImage(uri)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddBillBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isBusy = false
        selectedTime = TimeUtils.nowBillTime()
        binding.manualTimeValue.text = selectedTime

        binding.btnBack.setOnClickListener {
            if (!isBusy) parentFragmentManager.popBackStack()
        }

        binding.billModeGroup.check(R.id.btnModeAi)
        binding.billModeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || isBusy) return@addOnButtonCheckedListener
            val manual = checkedId == R.id.btnModeManual
            binding.aiPanel.visibility = if (manual) View.GONE else View.VISIBLE
            binding.manualPanel.visibility = if (manual) View.VISIBLE else View.GONE
            if (manual) hideKeyboard() else focusAiInput()
        }

        binding.btnPickImage.setOnClickListener {
            if (isBusy) return@setOnClickListener
            if (ModelConfigStore.getActiveModel() == null) {
                showAiError("还没有配置模型，请先到「设置 → 模型配置」里配置")
                return@setOnClickListener
            }
            ImageSourceSheet().show(parentFragmentManager, "imageSourceSheet")
        }
        parentFragmentManager.setFragmentResultListener(
            ImageSourceSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            when (bundle.getString(ImageSourceSheet.RESULT_KEY)) {
                "camera" -> launchCamera()
                "gallery" -> launchGallery()
            }
        }
        binding.btnRemoveImage.setOnClickListener {
            if (!isBusy) clearSelectedImage()
        }
        binding.btnAiSend.setOnClickListener { submitAi() }

        binding.manualTypeGroup.check(R.id.btnManualExpense)
        renderCategoryGrid()
        renderSubcategoryGrid()
        binding.rowManualTime.setOnClickListener {
            if (!isBusy) pickDate()
        }
        binding.btnManualSave.setOnClickListener { saveManual() }

        focusAiInput()
    }

    override fun onResume() {
        super.onResume()
        val active = ModelConfigStore.getActiveModel()
        binding.aiModelHint.text = if (active == null) {
            "当前模型：未配置（请先到设置里配置模型）"
        } else {
            "当前模型：${active.provider.name} · ${active.modelName}"
        }
    }

    private fun focusAiInput() {
        binding.aiInput.postDelayed({
            if (_binding == null) return@postDelayed
            binding.aiInput.requestFocus()
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(binding.aiInput, InputMethodManager.SHOW_IMPLICIT)
        }, 200)
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }

    private fun setBusy(busy: Boolean) {
        isBusy = busy
        binding.aiProgress.visibility = if (busy) View.VISIBLE else View.GONE
        binding.btnAiSend.isEnabled = !busy
        binding.btnAiSend.text = if (busy) "识别中…" else "识别"
        binding.btnPickImage.isEnabled = !busy
        binding.btnRemoveImage.isEnabled = !busy
        binding.btnManualSave.isEnabled = !busy
        for (i in 0 until binding.billModeGroup.childCount) {
            binding.billModeGroup.getChildAt(i).isEnabled = !busy
        }
    }

    private fun showAiError(message: String) {
        binding.aiErrorText.text = message
        binding.aiErrorText.visibility = View.VISIBLE
    }

    private fun showManualError(message: String) {
        binding.manualErrorText.text = message
        binding.manualErrorText.visibility = View.VISIBLE
    }

    private fun renderCategoryGrid() {
        val container = binding.manualCategoryContainer
        container.removeAllViews()
        val context = requireContext()
        var row: LinearLayout? = null
        Categories.ALL.forEachIndexed { index, category ->
            if (index % 4 == 0) {
                row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                container.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ))
            }
            val item = ItemCategoryBinding.inflate(layoutInflater, row, false)
            val lp = item.root.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.width = 0
            lp.weight = 1f
            item.root.layoutParams = lp
            val selected = category == selectedCategory
            item.root.isSelected = selected
            item.catIcon.setImageResource(categoryIcon(category))
            item.catIcon.tint(if (selected) R.color.theme_blue else R.color.text_secondary)
            item.catName.text = category
            item.catName.setTextColor(
                context.color(if (selected) R.color.theme_blue else R.color.text_primary)
            )
            item.root.setOnClickListener {
                if (isBusy) return@setOnClickListener
                selectedCategory = category
                selectedSubcategory = ""
                binding.manualErrorText.visibility = View.GONE
                renderCategoryGrid()
                renderSubcategoryGrid()
            }
            row?.addView(item.root)
        }
        val remainder = Categories.ALL.size % 4
        if (remainder != 0) {
            repeat(4 - remainder) {
                val spacer = View(context)
                spacer.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                row?.addView(spacer)
            }
        }
    }

    private fun renderSubcategoryGrid() {
        val category = selectedCategory
        binding.manualSubcatHint.visibility = if (category == null) View.VISIBLE else View.GONE
        binding.manualSubcategoryContainer.visibility =
            if (category == null) View.GONE else View.VISIBLE
        binding.manualSubcategoryContainer.removeAllViews()
        if (category == null) return

        val context = requireContext()
        val options = listOf("") + SubCategories.forCategory(category)
        var row: LinearLayout? = null
        options.forEachIndexed { index, value ->
            if (index % 3 == 0) {
                row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                binding.manualSubcategoryContainer.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ))
            }
            val item = ItemSubcategoryBinding.inflate(layoutInflater, row, false)
            val lp = item.root.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.width = 0
            lp.weight = 1f
            item.root.layoutParams = lp
            item.subcatCell.text =
                if (value.isEmpty()) SubCategories.UNCATEGORIZED else value
            item.subcatCell.isSelected = value == selectedSubcategory
            item.subcatCell.setOnClickListener {
                if (isBusy) return@setOnClickListener
                selectedSubcategory = value
                renderSubcategoryGrid()
            }
            row?.addView(item.root)
        }
        val remainder = options.size % 3
        if (remainder != 0) {
            repeat(3 - remainder) {
                val spacer = View(context)
                spacer.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                row?.addView(spacer)
            }
        }
    }

    private fun launchGallery() {
        try {
            pickMedia.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (e: Exception) {
            showAiError("无法打开相册：${e.message ?: "未知错误"}")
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
            showAiError("无法打开相机：${e.message ?: "请确认设备有可用的相机应用"}")
        }
    }

    private fun setSelectedImage(uri: Uri) {
        selectedImageUri = uri
        binding.aiErrorText.visibility = View.GONE
        binding.imagePreviewContainer.visibility = View.VISIBLE
        binding.aiImagePreview.setImageBitmap(null)
        val appContext = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val preview = withContext(Dispatchers.IO) {
                ImageUtils.decodePreview(appContext, uri, 300)
            }
            if (_binding == null || selectedImageUri != uri) return@launch
            binding.aiImagePreview.setImageBitmap(preview)
        }
    }

    private fun clearSelectedImage() {
        selectedImageUri = null
        binding.aiImagePreview.setImageBitmap(null)
        binding.imagePreviewContainer.visibility = View.GONE
    }

    private fun submitAi() {
        if (isBusy) return
        val text = binding.aiInput.text?.toString()?.trim().orEmpty()
        val uri = selectedImageUri
        val active = ModelConfigStore.getActiveModel()
        binding.aiErrorText.visibility = View.GONE
        if (active == null) {
            showAiError("还没有配置模型，请先到「设置 → 模型配置」里配置")
            return
        }
        if (text.isBlank() && uri == null) {
            showAiError("请输入一句话或选择一张图片")
            return
        }

        setBusy(true)
        val appContext = requireContext().applicationContext
        val host = activity as? MainActivity
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val bill = withContext(Dispatchers.IO) {
                    val parsed = if (uri != null) {
                        val base64 = ImageUtils.encodeJpegBase64(appContext, uri)
                        LlmService.parseImage(active, base64, caption = text.takeIf { it.isNotBlank() })
                    } else {
                        LlmService.parseText(active, text)
                    }
                    val draft = Bill(
                        amount = parsed.amount,
                        type = parsed.type,
                        category = parsed.category,
                        subcategory = parsed.subcategory,
                        merchant = parsed.merchant,
                        note = parsed.note,
                        source = if (uri != null) "image" else "text",
                        rawText = text,
                        billTime = parsed.billTime
                    )
                    val id = BillService.addBill(draft)
                    draft.copy(id = id)
                }
                if (_binding == null) return@launch
                parentFragmentManager.popBackStack()
                host?.onBillSaved(bill)
            } catch (e: Exception) {
                if (_binding == null) return@launch
                setBusy(false)
                showAiError(e.message ?: "识别失败，请重试")
            }
        }
    }

    private fun saveManual() {
        if (isBusy) return
        binding.manualErrorText.visibility = View.GONE

        val amount = binding.manualAmountInput.text?.toString()?.trim()?.toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            showManualError("请输入大于 0 的金额")
            binding.manualAmountInput.requestFocus()
            return
        }
        val category = selectedCategory
        if (category == null) {
            showManualError("请选择一级分类")
            return
        }
        val type = if (binding.manualTypeGroup.checkedButtonId == R.id.btnManualIncome) {
            "income"
        } else {
            "expense"
        }
        val note = binding.manualNoteInput.text?.toString()?.trim().orEmpty()
        val draft = Bill(
            amount = amount,
            type = type,
            category = category,
            subcategory = SubCategories.normalize(category, selectedSubcategory),
            note = note,
            source = "manual",
            billTime = selectedTime
        )

        setBusy(true)
        val host = activity as? MainActivity
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val bill = withContext(Dispatchers.IO) {
                    val id = BillService.addBill(draft)
                    draft.copy(id = id)
                }
                if (_binding == null) return@launch
                parentFragmentManager.popBackStack()
                host?.onBillSaved(bill)
            } catch (e: Exception) {
                if (_binding == null) return@launch
                setBusy(false)
                showManualError("保存失败：${e.message ?: "未知错误"}")
            }
        }
    }

    private fun pickDate() {
        val current = TimeUtils.parseBillTime(selectedTime) ?: Date()
        val utcDate = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            time = current
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("选择日期")
            .setSelection(utcDate.timeInMillis)
            .build()
        picker.addOnPositiveButtonClickListener { selection ->
            val dateCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = selection
            }
            pendingDate = Triple(
                dateCal.get(Calendar.YEAR),
                dateCal.get(Calendar.MONTH),
                dateCal.get(Calendar.DAY_OF_MONTH)
            )
            pickTime(current)
        }
        picker.show(parentFragmentManager, "datePicker")
    }

    private fun pickTime(current: Date) {
        val cal = Calendar.getInstance().apply { time = current }
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(cal.get(Calendar.HOUR_OF_DAY))
            .setMinute(cal.get(Calendar.MINUTE))
            .setTitleText("选择时间")
            .build()
        picker.addOnPositiveButtonClickListener {
            val (year, month, day) = pendingDate ?: return@addOnPositiveButtonClickListener
            val result = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, picker.hour)
                set(Calendar.MINUTE, picker.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            selectedTime = SimpleDateFormat(TimeUtils.BILL_TIME_PATTERN, Locale.US).format(result.time)
            binding.manualTimeValue.text = selectedTime
        }
        picker.show(parentFragmentManager, "timePicker")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance(): AddBillFragment = AddBillFragment()
    }
}
