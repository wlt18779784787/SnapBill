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
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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
import org.snapbill.app.databinding.DialogEditAiBillBinding
import org.snapbill.app.databinding.FragmentAddBillBinding
import org.snapbill.app.databinding.ItemAiResultRowBinding
import org.snapbill.app.databinding.ItemCategoryBinding
import org.snapbill.app.databinding.ItemSubcategoryBinding
import org.snapbill.app.service.LlmService
import org.snapbill.app.ui.bills.CategorySheet
import org.snapbill.app.ui.bills.SubcategorySheet
import org.snapbill.app.util.ImageUtils
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.color
import org.snapbill.app.util.formatMoney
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
    private var autoPickImage = false

    private var selectedCategory: String? = null
    private var selectedSubcategory: String = ""
    private var selectedTime: String = TimeUtils.nowBillTime()
    private var pendingDate: Triple<Int, Int, Int>? = null

    private var aiDrafts: MutableList<Bill> = mutableListOf()
    private var editingIndex: Int = -1
    private var editingDraft: Bill? = null
    private var editingBinding: DialogEditAiBillBinding? = null
    private var editingDialog: AlertDialog? = null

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        autoPickImage = arguments?.getBoolean(ARG_AUTO_IMAGE, false) ?: false
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isBusy = false
        selectedTime = TimeUtils.nowBillTime()
        binding.manualTimeValue.text = selectedTime

        binding.btnBack.setOnClickListener {
            if (!isBusy) parentFragmentManager.popBackStack()
        }

        aiDrafts = mutableListOf()
        binding.modeSegment.setItems(listOf("一句话记账", "手动填写"))
        binding.modeSegment.setSelectedIndex(0, animate = false)
        binding.modeSegment.onSelectionChanged = { index ->
            binding.swipeLayout.setPage(index, animate = true)
            if (index == 1) hideKeyboard()
        }
        binding.swipeLayout.onPageChanged = { page ->
            binding.modeSegment.setSelectedIndex(page)
            if (page == 1) hideKeyboard()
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
        binding.btnSaveAll.setOnClickListener { saveAiResults() }

        parentFragmentManager.setFragmentResultListener(
            CategorySheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val category = bundle.getString(CategorySheet.RESULT_KEY) ?: return@setFragmentResultListener
            val draft = editingDraft ?: return@setFragmentResultListener
            editingDraft = draft.copy(
                category = category,
                subcategory = SubCategories.normalize(category, draft.subcategory)
            )
            syncDraftEditor()
        }
        parentFragmentManager.setFragmentResultListener(
            SubcategorySheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val sub = bundle.getString(SubcategorySheet.RESULT_KEY).orEmpty()
            val draft = editingDraft ?: return@setFragmentResultListener
            editingDraft = draft.copy(subcategory = SubCategories.normalize(draft.category, sub))
            syncDraftEditor()
        }

        binding.manualTypeSegment.setItems(listOf("支出", "收入"))
        binding.manualTypeSegment.setSelectedIndex(0, animate = false)
        renderCategoryGrid()
        renderSubcategoryGrid()
        binding.rowManualTime.setOnClickListener {
            if (!isBusy) pickDate()
        }
        binding.btnManualSave.setOnClickListener { saveManual() }

        if (autoPickImage && savedInstanceState == null) {
            binding.root.post {
                if (_binding != null) binding.btnPickImage.performClick()
            }
        } else {
            focusAiInput()
        }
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
            if (_binding == null || binding.swipeLayout.currentPage != 0) return@postDelayed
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
        binding.btnSaveAll.isEnabled = !busy
        binding.modeSegment.isEnabled = !busy
        binding.manualTypeSegment.isEnabled = !busy
        binding.swipeLayout.isLocked = busy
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

        hideKeyboard()
        setBusy(true)
        val appContext = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val drafts = withContext(Dispatchers.IO) {
                    val parsedList = if (uri != null) {
                        val base64 = ImageUtils.encodeJpegBase64(appContext, uri)
                        LlmService.parseImage(active, base64, caption = text.takeIf { it.isNotBlank() })
                    } else {
                        LlmService.parseText(active, text)
                    }
                    parsedList.map { parsed ->
                        Bill(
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
                    }
                }
                if (_binding == null) return@launch
                aiDrafts = drafts.toMutableList()
                renderAiResults()
                setBusy(false)
            } catch (e: Exception) {
                if (_binding == null) return@launch
                setBusy(false)
                showAiError(e.message ?: "识别失败，请重试")
            }
        }
    }

    private fun renderAiResults() {
        val b = _binding ?: return
        val container = b.aiResultContainer
        container.removeAllViews()
        if (aiDrafts.isEmpty()) {
            b.aiResultSection.visibility = View.GONE
            return
        }
        b.aiResultSection.visibility = View.VISIBLE
        val total = aiDrafts.sumOf { it.amount }
        b.aiResultTitle.text = "识别结果 · ${aiDrafts.size} 笔"
        b.aiResultMeta.text = "分类已判断"
        b.btnSaveAll.text = "保存 ${aiDrafts.size} 笔账单 · ${formatMoney(total)}"
        aiDrafts.forEachIndexed { index, draft ->
            val item = ItemAiResultRowBinding.inflate(layoutInflater, container, false)
            item.rowIcon.setImageResource(categoryIcon(draft.category))
            item.rowName.text = draft.note.ifBlank { draft.merchant }.ifBlank { draft.category }
            item.rowCategory.text = draft.category
            item.rowSubcategory.text = draft.subcategory.ifBlank { SubCategories.UNCATEGORIZED }
            item.rowTypeBadge.visibility = if (draft.type == "income") View.VISIBLE else View.GONE
            item.rowAmount.text = formatMoney(draft.amount)
            item.rowRoot.setOnClickListener { openDraftEditor(index) }
            item.rowEdit.setOnClickListener { openDraftEditor(index) }
            container.addView(item.root)
        }
    }

    private fun openDraftEditor(index: Int) {
        if (isBusy || index !in aiDrafts.indices) return
        hideKeyboard()
        editingIndex = index
        editingDraft = aiDrafts[index]
        val b = DialogEditAiBillBinding.inflate(layoutInflater)
        editingBinding = b
        val draft = editingDraft!!
        b.draftAmountInput.setText(formatAmountInput(draft.amount))
        b.draftTypeSegment.setItems(listOf("支出", "收入"))
        b.draftTypeSegment.setSelectedIndex(
            if (draft.type == "income") 1 else 0, animate = false
        )
        b.draftTypeSegment.onSelectionChanged = { typeIndex ->
            editingDraft = editingDraft?.copy(type = if (typeIndex == 1) "income" else "expense")
        }
        b.draftNoteInput.setText(draft.note)
        b.draftRowCategory.setOnClickListener {
            val current = editingDraft ?: return@setOnClickListener
            CategorySheet.newInstance(current.category)
                .show(parentFragmentManager, "draftCategorySheet")
        }
        b.draftRowSubcategory.setOnClickListener {
            val current = editingDraft ?: return@setOnClickListener
            SubcategorySheet.newInstance(current.category, current.subcategory)
                .show(parentFragmentManager, "draftSubcategorySheet")
        }
        syncDraftEditor()

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("编辑这笔账单")
            .setView(b.root)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val amount = b.draftAmountInput.text?.toString()?.trim()?.toDoubleOrNull()
                if (amount == null || !amount.isFinite() || amount <= 0.0) {
                    b.draftAmountLayout.error = "请输入大于 0 的金额"
                    return@setOnClickListener
                }
                b.draftAmountLayout.error = null
                val current = editingDraft ?: return@setOnClickListener
                val updated = current.copy(
                    amount = amount,
                    type = if (b.draftTypeSegment.selectedIndex == 1) "income" else "expense",
                    note = b.draftNoteInput.text?.toString()?.trim().orEmpty()
                )
                if (editingIndex in aiDrafts.indices) aiDrafts[editingIndex] = updated
                dialog.dismiss()
                renderAiResults()
            }
        }
        dialog.setOnDismissListener {
            editingDialog = null
            editingBinding = null
            editingDraft = null
            editingIndex = -1
        }
        editingDialog = dialog
        dialog.show()
    }

    private fun syncDraftEditor() {
        val b = editingBinding ?: return
        val draft = editingDraft ?: return
        b.draftCategoryValue.text = draft.category
        b.draftSubcategoryValue.text = SubCategories.displayName(draft.subcategory)
    }

    private fun formatAmountInput(amount: Double): String {
        return if (amount == amount.toLong().toDouble()) {
            amount.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
    }

    private fun saveAiResults() {
        if (isBusy || aiDrafts.isEmpty()) return
        hideKeyboard()
        binding.aiErrorText.visibility = View.GONE
        val toSave = aiDrafts.toList()
        setBusy(true)
        binding.btnSaveAll.text = "保存中…"
        val host = activity as? MainActivity
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    toSave.map { draft ->
                        val id = BillService.addBill(draft)
                        draft.copy(id = id)
                    }
                }
                if (_binding == null) return@launch
                parentFragmentManager.popBackStack()
                host?.onBillsSaved(saved)
            } catch (e: Exception) {
                if (_binding == null) return@launch
                setBusy(false)
                renderAiResults()
                showAiError("保存失败：${e.message ?: "未知错误"}")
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
        val type = if (binding.manualTypeSegment.selectedIndex == 1) "income" else "expense"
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
        editingDialog?.dismiss()
        editingDialog = null
        editingBinding = null
        editingDraft = null
        editingIndex = -1
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_AUTO_IMAGE = "auto_pick_image"

        fun newInstance(autoPickImage: Boolean = false): AddBillFragment =
            AddBillFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_AUTO_IMAGE, autoPickImage)
                }
            }
    }
}
