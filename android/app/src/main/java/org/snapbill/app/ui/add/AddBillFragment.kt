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
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import org.snapbill.app.ui.period.DateTimePickerSheet
import org.snapbill.app.ui.settings.ModelSettingsFragment
import org.snapbill.app.util.ImageUtils
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.color
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar
import org.snapbill.app.util.tint
import java.io.File
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AddBillFragment : Fragment(R.layout.fragment_add_bill) {

    private var _binding: FragmentAddBillBinding? = null
    private val binding get() = _binding!!

    private enum class ScreenState { INPUT, MANUAL, IMAGE_PREVIEW, SCANNING, RESULT, ERROR }
    private var screenState = ScreenState.INPUT
    private var captureMode = "text"
    private var autoPickImage = false

    private var selectedImageUri: Uri? = null
    private var pendingCameraUri: Uri? = null
    private var isBusy = false
    private var scanStageJob: Job? = null
    private var scanLineJob: Job? = null

    private var selectedCategory: String? = null
    private var selectedSubcategory: String = ""
    private var selectedTime: String = TimeUtils.nowBillTime()
    private var aiDrafts: MutableList<Bill> = mutableListOf()
    private var lastPrompt = ""
    private var editingIndex: Int = -1
    private var editingDraft: Bill? = null
    private var editingBinding: DialogEditAiBillBinding? = null
    private var editingDialog: BottomSheetDialog? = null
    private var editingTime: String = TimeUtils.nowBillTime()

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
        captureMode = arguments?.getString(ARG_MODE) ?: "text"
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isBusy = false
        selectedTime = TimeUtils.nowBillTime()
        binding.manualTimeValue.text = selectedTime

        binding.btnBack.setOnClickListener {
            if (screenState == ScreenState.MANUAL || screenState == ScreenState.RESULT) {
                showInput()
            } else if (!isBusy) {
                parentFragmentManager.popBackStack()
            }
        }
        binding.suggestion1.setOnClickListener { setPrompt("午饭 28，公司附近") }
        binding.suggestion2.setOnClickListener { setPrompt("打车 43，高德快车") }
        binding.suggestion3.setOnClickListener { setPrompt("工资到账 5000") }
        binding.btnVoice.setOnClickListener {
            showSnackbar(binding.root, "语音输入可在系统键盘的语音按钮中打开")
        }
        binding.btnPickImage.setOnClickListener { chooseImageSource() }
        binding.btnImageAnalyze.setOnClickListener { submitAi() }
        binding.btnImageTextMode.setOnClickListener { showInput() }
        binding.btnRemoveImage.setOnClickListener { clearSelectedImage() }
        binding.btnAiSend.setOnClickListener { submitAi() }
        binding.btnRetry.setOnClickListener { submitAi() }
        binding.btnChangeModel.setOnClickListener {
            (activity as? MainActivity)?.openDetail(ModelSettingsFragment())
        }
        binding.btnContinueCapture.setOnClickListener { showInput() }
        binding.btnSaveAll.setOnClickListener { saveAiResults() }
        binding.btnManualMode.setOnClickListener { showManual() }
        binding.btnCancelManual.setOnClickListener { showInput() }
        binding.btnManualSave.setOnClickListener { saveManual() }
        binding.rowManualTime.setOnClickListener { if (!isBusy) pickDate() }
        binding.aiInput.doAfterTextChanged {
            val text = it?.toString()?.trim().orEmpty()
            binding.btnAiSend.isEnabled = text.isNotEmpty()
            binding.promptHint.text = if (text.isEmpty()) "金额和用途最重要" else "可以继续补充备注"
        }
        binding.btnAiSend.isEnabled = false

        parentFragmentManager.setFragmentResultListener(
            ImageSourceSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            when (bundle.getString(ImageSourceSheet.RESULT_KEY)) {
                "camera" -> launchCamera()
                "gallery" -> launchGallery()
            }
        }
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
        parentFragmentManager.setFragmentResultListener(
            DateTimePickerSheet.REQUEST_KEY, viewLifecycleOwner
        ) { _, bundle ->
            val picked = bundle.getString(DateTimePickerSheet.RESULT_BILL_TIME).orEmpty()
            if (picked.isBlank()) return@setFragmentResultListener
            val draft = editingDraft
            if (draft != null) {
                editingTime = picked
                editingDraft = draft.copy(billTime = picked)
                syncDraftEditor()
            } else {
                selectedTime = picked
                if (_binding != null) binding.manualTimeValue.text = picked
            }
        }

        binding.manualTypeSegment.setItems(listOf("支出", "收入"))
        binding.manualTypeSegment.setSelectedIndex(0, animate = false)
        renderCategoryGrid()
        renderSubcategoryGrid()
        listOf(
            binding.btnAiSend, binding.btnPickImage, binding.btnManualMode,
            binding.btnManualSave, binding.btnImageAnalyze, binding.btnRetry,
            binding.btnSaveAll, binding.btnChangeModel
        ).forEach { it.installPressScale() }

        if (autoPickImage && savedInstanceState == null) {
            captureMode = "image"
            binding.root.post { if (_binding != null) chooseImageSource() }
        } else {
            captureMode = "text"
            showInput()
            if (savedInstanceState == null) focusAiInput()
        }
        updateStepBar()
    }

    override fun onResume() {
        super.onResume()
        if (_binding == null) return
        val active = ModelConfigStore.getActiveModel()
        binding.aiModelHint.text = if (active == null) {
            "当前模型：未配置（请先到设置里配置模型）"
        } else {
            "当前模型：${active.provider.name} · ${active.modelName}"
        }
    }

    private fun showInput() {
        screenState = ScreenState.INPUT
        isBusy = false
        renderState()
    }

    private fun showManual() {
        screenState = ScreenState.MANUAL
        renderState()
    }

    private fun showImagePreview() {
        screenState = ScreenState.IMAGE_PREVIEW
        captureMode = "image"
        renderState()
    }

    private fun renderState() {
        val b = _binding ?: return
        b.stateInput.visibility = if (screenState == ScreenState.INPUT) View.VISIBLE else View.GONE
        b.manualPanel.visibility = if (screenState == ScreenState.MANUAL) View.VISIBLE else View.GONE
        b.stateImagePreview.visibility =
            if (screenState == ScreenState.IMAGE_PREVIEW) View.VISIBLE else View.GONE
        b.stateScanning.visibility = if (screenState == ScreenState.SCANNING) View.VISIBLE else View.GONE
        b.stateResult.visibility = if (screenState == ScreenState.RESULT) View.VISIBLE else View.GONE
        b.stateError.visibility = if (screenState == ScreenState.ERROR) View.VISIBLE else View.GONE
        updateStepBar()
    }

    private fun updateStepBar() {
        val step = when (screenState) {
            ScreenState.INPUT, ScreenState.MANUAL, ScreenState.IMAGE_PREVIEW -> 1
            ScreenState.SCANNING -> 2
            ScreenState.RESULT, ScreenState.ERROR -> 3
        }
        binding.step1.isActivated = step >= 1
        binding.step2.isActivated = step >= 2
        binding.step3.isActivated = step >= 3
    }

    private fun setPrompt(value: String) {
        lastPrompt = value
        binding.aiInput.setText(value)
        binding.aiInput.setSelection(binding.aiInput.length())
    }

    private fun focusAiInput() {
        binding.aiInput.postDelayed({
            if (_binding == null || screenState != ScreenState.INPUT) return@postDelayed
            binding.aiInput.requestFocus()
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(binding.aiInput, InputMethodManager.SHOW_IMPLICIT)
        }, 220)
    }

    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }

    private fun setBusy(busy: Boolean) {
        isBusy = busy
        binding.btnAiSend.isEnabled = !busy && binding.aiInput.text?.isNotBlank() == true
        binding.btnAiSend.text = if (busy) "正在识别…" else "识别并整理"
        binding.btnImageAnalyze.isEnabled = !busy
        binding.btnManualSave.isEnabled = !busy
        binding.btnSaveAll.isEnabled = !busy
    }

    private fun showError(message: String) {
        scanStageJob?.cancel()
        scanLineJob?.cancel()
        screenState = ScreenState.ERROR
        binding.aiErrorText.text = message
        renderState()
    }

    private fun chooseImageSource() {
        if (isBusy) return
        if (ModelConfigStore.getActiveModel() == null) {
            showError("还没有配置模型，请先到「设置 → 模型与识别」里配置。")
            return
        }
        ImageSourceSheet().show(parentFragmentManager, "imageSourceSheet")
    }

    private fun renderCategoryGrid() {
        val container = binding.manualCategoryContainer
        container.removeAllViews()
        val context = requireContext()
        var row: LinearLayout? = null
        Categories.ALL.forEachIndexed { index, category ->
            if (index % 3 == 0) {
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
            lp.setMargins(dp(4), dp(4), dp(4), dp(4))
            item.root.layoutParams = lp
            val selected = category == selectedCategory
            item.root.isSelected = selected
            item.catIcon.setImageResource(categoryIcon(category))
            item.catIcon.tint(if (selected) R.color.theme_blue else R.color.text_secondary)
            item.catName.text = category
            item.catName.setTextColor(context.color(if (selected) R.color.theme_blue else R.color.text_primary))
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
        val remainder = Categories.ALL.size % 3
        if (remainder != 0) {
            repeat(3 - remainder) {
                val spacer = View(context)
                spacer.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                row?.addView(spacer)
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun renderSubcategoryGrid() {
        val category = selectedCategory
        binding.manualSubcatHint.visibility = if (category == null) View.VISIBLE else View.GONE
        binding.manualSubcategoryContainer.visibility = if (category == null) View.GONE else View.VISIBLE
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
            item.subcatCell.text = if (value.isEmpty()) SubCategories.UNCATEGORIZED else value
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
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: Exception) {
            showError("无法打开相册：${e.message ?: "未知错误"}")
        }
    }

    private fun launchCamera() {
        try {
            val dir = File(requireContext().cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "IMG_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                requireContext(), "${requireContext().packageName}.fileprovider", file
            )
            pendingCameraUri = uri
            takePicture.launch(uri)
        } catch (e: Exception) {
            showError("无法打开相机：${e.message ?: "请确认设备有可用的相机应用"}")
        }
    }

    private fun setSelectedImage(uri: Uri) {
        selectedImageUri = uri
        captureMode = "image"
        showImagePreview()
        binding.aiImagePreview.setImageBitmap(null)
        val appContext = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val preview = withContext(Dispatchers.IO) {
                ImageUtils.decodePreview(appContext, uri, 420)
            }
            if (_binding == null || selectedImageUri != uri) return@launch
            binding.aiImagePreview.setImageBitmap(preview)
        }
    }

    private fun clearSelectedImage() {
        selectedImageUri = null
        binding.aiImagePreview.setImageBitmap(null)
        showInput()
    }

    private fun startScanStages() {
        scanStageJob?.cancel()
        scanLineJob?.cancel()
        applyScanStage(0)
        scanStageJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(550)
            if (_binding != null && screenState == ScreenState.SCANNING) applyScanStage(1)
            delay(700)
            if (_binding != null && screenState == ScreenState.SCANNING) applyScanStage(2)
        }
    }

    private fun startScanLineAnimation() {
        val line = binding.scanLine
        line.animate().cancel()
        line.translationY = 0f
        line.post {
            if (_binding == null || screenState != ScreenState.SCANNING) return@post
            val travel = (binding.scanImageContainer.height - binding.scanImageContainer.paddingTop -
                line.height).coerceAtLeast(0).toFloat()
            line.animate()
                .translationY(travel)
                .setDuration(1250L)
                .withEndAction {
                    if (_binding == null || screenState != ScreenState.SCANNING) return@withEndAction
                    startScanLineContainerAnimation()
                }
                .start()
        }
    }

    private fun startScanLineContainerAnimation() {
        val line = _binding?.scanLine ?: return
        val container = _binding?.scanImageContainer ?: return
        line.translationY = 0f
        line.animate()
            .translationY((container.height - line.height).coerceAtLeast(0).toFloat())
            .setDuration(1250L)
            .withEndAction {
                if (_binding == null || screenState != ScreenState.SCANNING) return@withEndAction
                startScanLineAnimation()
            }
            .start()
    }

    private fun applyScanStage(stage: Int) {
        val b = _binding ?: return
        val views = listOf(b.scanStage1, b.scanStage2, b.scanStage3)
        val normal = requireContext().getColor(R.color.text_secondary)
        val active = requireContext().getColor(R.color.theme_blue)
        val done = requireContext().getColor(R.color.mint)
        views.forEachIndexed { index, view ->
            val isDone = index < stage
            val isActive = index == stage
            view.setTextColor(when {
                isDone -> done
                isActive -> active
                else -> normal
            })
            view.alpha = if (index <= stage) 1f else 0.52f
            view.text = when (index) {
                0 -> if (isDone) "✓ 读取金额" else if (isActive) "● 读取金额" else "读取金额"
                1 -> if (isDone) "✓ 匹配分类与商户" else if (isActive) "● 匹配分类与商户" else "匹配分类与商户"
                else -> if (isDone) "✓ 补全时间与备注" else if (isActive) "● 补全时间与备注" else "补全时间与备注"
            }
        }
    }

    private fun submitAi() {
        if (isBusy) return
        val text = binding.aiInput.text?.toString()?.trim().orEmpty().ifBlank { lastPrompt }
        val uri = selectedImageUri
        val mode = if (uri != null) "image" else "text"
        val active = ModelConfigStore.getActiveModel()
        if (active == null) {
            showError("还没有配置模型，请先到「设置 → 模型与识别」里配置。")
            return
        }
        if (mode == "text" && text.isBlank()) return
        if (mode == "image" && uri == null) return
        hideKeyboard()
        captureMode = mode
        isBusy = true
        screenState = ScreenState.SCANNING
        renderState()
        startScanStages()
        val imageStage = mode == "image" && uri != null
        binding.scanImageContainer.visibility = if (imageStage) View.VISIBLE else View.GONE
        if (imageStage) {
            binding.scanImagePreview.setImageDrawable(binding.aiImagePreview.drawable)
            startScanLineAnimation()
        } else {
            scanLineJob?.cancel()
            binding.scanLine.animate().cancel()
        }
        binding.btnAiSend.isEnabled = false
        binding.scanningTitle.text =
            if (mode == "image") "正在读取这张小票" else "正在把这句话变成账单"
        binding.scanningSubtitle.text =
            if (mode == "image") "正在读取金额与商户名，并补全分类和时间。"
            else "「${text.ifBlank { "午饭 28" }}」"

        val appContext = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val drafts = withContext(Dispatchers.IO) {
                    val parsedList = if (mode == "image") {
                        val base64 = ImageUtils.encodeJpegBase64(appContext, uri!!)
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
                            source = mode,
                            rawText = text,
                            billTime = parsed.billTime
                        )
                    }
                }
                if (_binding == null) return@launch
                isBusy = false
                aiDrafts = drafts.toMutableList()
                renderAiResults()
                screenState = ScreenState.RESULT
                renderState()
            } catch (e: Exception) {
                if (_binding == null) return@launch
                isBusy = false
                scanStageJob?.cancel()
                binding.aiErrorText.text = e.message ?: "识别失败，请重试"
                showError(binding.aiErrorText.text.toString())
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
        b.aiResultTitle.text = "识别完成 · ${aiDrafts.size} 笔"
        b.aiResultMeta.text = if (captureMode == "image") "已读取小票信息" else "已从一句话中整理出信息"
        b.btnSaveAll.text = "确认入账 · ${formatMoney(total)}"
        b.resultSourceNote.text =
            "${if (captureMode == "image") "小票" else "一句话"}识别结果 · 确认后才会写入账本；如果识别有误，可以点任意一行修改。"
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
        val dialog = BottomSheetDialog(requireContext())
        val b = DialogEditAiBillBinding.inflate(LayoutInflater.from(dialog.context))
        dialog.setContentView(b.root)
        dialog.behavior.isFitToContents = true
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state =
            com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        editingBinding = b
        val draft = editingDraft!!
        editingTime = draft.billTime.takeIf { it.isNotBlank() } ?: TimeUtils.nowBillTime()
        b.draftAmountInput.setText(formatAmountInput(draft.amount))
        b.draftMerchantInput.setText(draft.merchant)
        b.draftTypeSegment.setItems(listOf("支出", "收入"))
        b.draftTypeSegment.setSelectedIndex(if (draft.type == "income") 1 else 0, animate = false)
        b.draftTypeSegment.onSelectionChanged = { typeIndex ->
            editingDraft = editingDraft?.copy(type = if (typeIndex == 1) "income" else "expense")
        }
        b.draftNoteInput.setText(draft.note)
        b.draftRowCategory.setOnClickListener {
            val current = editingDraft ?: return@setOnClickListener
            CategorySheet.newInstance(current.category).show(parentFragmentManager, "categorySheet")
        }
        b.draftRowSubcategory.setOnClickListener {
            val current = editingDraft ?: return@setOnClickListener
            SubcategorySheet.newInstance(current.category, current.subcategory)
                .show(parentFragmentManager, "subcategorySheet")
        }
        b.draftRowTime.setOnClickListener {
            pickDraftDate(editingTime)
        }
        b.draftClose.setOnClickListener { dialog.dismiss() }
        b.draftCancel.setOnClickListener { dialog.dismiss() }
        b.draftSave.setOnClickListener {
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
                merchant = b.draftMerchantInput.text?.toString()?.trim().orEmpty(),
                note = b.draftNoteInput.text?.toString()?.trim().orEmpty(),
                billTime = editingTime
            )
            if (editingIndex in aiDrafts.indices) aiDrafts[editingIndex] = updated
            dialog.dismiss()
            renderAiResults()
        }
        listOf(
            b.draftClose, b.draftCancel, b.draftSave,
            b.draftRowCategory, b.draftRowSubcategory, b.draftRowTime
        ).forEach { it.installPressScale(0.97f) }
        syncDraftEditor()
        dialog.setOnDismissListener {
            editingDialog = null
            editingBinding = null
            editingDraft = null
            editingIndex = -1
        }
        editingDialog = dialog
        dialog.show()
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.let { container ->
                container.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                val content = (container as? ViewGroup)?.getChildAt(0)
                content?.let { sheet ->
                    sheet.translationY = maxOf(
                        container.height,
                        sheet.height,
                        resources.displayMetrics.heightPixels
                    ).toFloat()
                    sheet.post {
                        sheet.animate()
                            .translationY(0f)
                            .setDuration(360L)
                            .setInterpolator(
                                android.view.animation.PathInterpolator(0.16f, 1f, 0.3f, 1f)
                            )
                            .start()
                    }
                }
            }
    }

    private fun syncDraftEditor() {
        val b = editingBinding ?: return
        val draft = editingDraft ?: return
        b.draftCategoryValue.text = draft.category
        b.draftSubcategoryValue.text = SubCategories.displayName(draft.subcategory)
        b.draftTimeValue.text = draft.billTime
    }

    private fun pickDraftDate(currentValue: String) {
        val current = TimeUtils.parseBillTime(currentValue) ?: Date()
        val cal = Calendar.getInstance().apply { time = current }
        DateTimePickerSheet.newInstance(
            current.time,
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        ).show(parentFragmentManager, "draftDateTimePicker")
    }

    private fun formatAmountInput(amount: Double): String =
        if (amount == amount.toLong().toDouble()) amount.toLong().toString()
        else String.format(Locale.US, "%.2f", amount)

    private fun saveAiResults() {
        if (isBusy || aiDrafts.isEmpty()) return
        hideKeyboard()
        val toSave = aiDrafts.toList()
        isBusy = true
        binding.btnSaveAll.isEnabled = false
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
                isBusy = false
                renderAiResults()
                showError("保存失败：${e.message ?: "未知错误"}")
            }
        }
    }

    private fun saveManual() {
        if (isBusy) return
        binding.manualErrorText.visibility = View.GONE
        val amount = binding.manualAmountInput.text?.toString()?.trim()?.toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            binding.manualErrorText.text = "请输入大于 0 的金额"
            binding.manualErrorText.visibility = View.VISIBLE
            return
        }
        val category = selectedCategory
        if (category == null) {
            binding.manualErrorText.text = "请选择一级分类"
            binding.manualErrorText.visibility = View.VISIBLE
            return
        }
        val draft = Bill(
            amount = amount,
            type = if (binding.manualTypeSegment.selectedIndex == 1) "income" else "expense",
            category = category,
            subcategory = SubCategories.normalize(category, selectedSubcategory),
            note = binding.manualNoteInput.text?.toString()?.trim().orEmpty(),
            source = "manual",
            billTime = selectedTime
        )
        isBusy = true
        binding.btnManualSave.isEnabled = false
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
                isBusy = false
                binding.btnManualSave.isEnabled = true
                binding.manualErrorText.text = "保存失败：${e.message ?: "未知错误"}"
                binding.manualErrorText.visibility = View.VISIBLE
            }
        }
    }

    private fun pickDate() {
        val current = TimeUtils.parseBillTime(selectedTime) ?: Date()
        val cal = Calendar.getInstance().apply { time = current }
        DateTimePickerSheet.newInstance(
            current.time,
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        ).show(parentFragmentManager, "manualDateTimePicker")
    }

    override fun onDestroyView() {
        scanStageJob?.cancel()
        scanStageJob = null
        scanLineJob?.cancel()
        scanLineJob = null
        binding.scanLine.animate().cancel()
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
        private const val ARG_MODE = "capture_mode"

        fun newInstance(autoPickImage: Boolean = false, mode: String = "text"): AddBillFragment =
            AddBillFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_AUTO_IMAGE, autoPickImage)
                    putString(ARG_MODE, mode)
                }
            }
    }
}
