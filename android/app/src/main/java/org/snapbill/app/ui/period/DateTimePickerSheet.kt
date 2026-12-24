package org.snapbill.app.ui.period

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.NumberPicker
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.databinding.SheetDateTimePickerBinding
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.installPressScale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Native bottom-sheet replacement for MaterialDatePicker / MaterialTimePicker.
 * It keeps date and time selection inside the same Liquid Glass visual language as the app.
 */
class DateTimePickerSheet : BottomSheetDialogFragment() {

    private var _binding: SheetDateTimePickerBinding? = null
    private val binding get() = _binding!!

    private var initialYear = 2026
    private var initialMonth = 1
    private var initialDay = 1
    private var initialHour = 0
    private var initialMinute = 0
    private var dateOnly = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val current = Calendar.getInstance().apply {
            timeInMillis = arguments?.getLong(ARG_SELECTION) ?: System.currentTimeMillis()
        }
        initialYear = current.get(Calendar.YEAR)
        initialMonth = current.get(Calendar.MONTH) + 1
        initialDay = current.get(Calendar.DAY_OF_MONTH)
        initialHour = arguments?.getInt(ARG_HOUR) ?: current.get(Calendar.HOUR_OF_DAY)
        initialMinute = arguments?.getInt(ARG_MINUTE) ?: current.get(Calendar.MINUTE)
        dateOnly = arguments?.getBoolean(ARG_DATE_ONLY, false) ?: false
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetDateTimePickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        super.onCreateDialog(savedInstanceState).also { dialog ->
            dialog.setOnShowListener {
                (dialog as? BottomSheetDialog)?.behavior?.apply {
                    isFitToContents = true
                    skipCollapsed = true
                    state = BottomSheetBehavior.STATE_EXPANDED
                }
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setUpPicker(binding.yearPicker, 1970, 2100, initialYear, "%04d")
        setUpPicker(binding.monthPicker, 1, 12, initialMonth, "%02d")
        setUpPicker(binding.dayPicker, 1, 31, initialDay, "%02d")
        setUpPicker(binding.hourPicker, 0, 23, initialHour, "%02d")
        setUpPicker(binding.minutePicker, 0, 59, initialMinute, "%02d")

        binding.timeColumns.visibility = if (dateOnly) View.GONE else View.VISIBLE
        binding.dateTitle.text = if (dateOnly) "选择日期" else "选择日期与时间"
        binding.dateSubtitle.text = if (dateOnly) {
            "日期用于筛选这次导出的账单范围。"
        } else {
            "日期与时间会一起保存在这笔账单里。"
        }
        binding.pickerClose.setOnClickListener { dismiss() }
        binding.dateCancel.setOnClickListener { dismiss() }
        binding.dateConfirm.setOnClickListener {
            val year = binding.yearPicker.value
            val month = binding.monthPicker.value - 1
            val maxDay = Calendar.getInstance().apply {
                clear()
                set(year, month, 1)
            }.getActualMaximum(Calendar.DAY_OF_MONTH)
            val day = binding.dayPicker.value.coerceAtMost(maxDay)
            val calendar = Calendar.getInstance().apply {
                clear()
                set(
                    year,
                    month,
                    day,
                    binding.hourPicker.value,
                    binding.minutePicker.value,
                    0
                )
            }
            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(
                    RESULT_DATE to String.format(
                        java.util.Locale.US,
                        "%04d-%02d-%02d",
                        year,
                        month + 1,
                        day
                    ),
                    RESULT_TIME to String.format(
                        Locale.US,
                        "%02d:%02d",
                        binding.hourPicker.value,
                        binding.minutePicker.value
                    ),
                    RESULT_BILL_TIME to SimpleDateFormat(
                        TimeUtils.BILL_TIME_PATTERN,
                        Locale.US
                    ).format(calendar.time)
                )
            )
            dismiss()
        }
        binding.pickerClose.installPressScale(0.94f)
        binding.dateCancel.installPressScale(0.95f)
        binding.dateConfirm.installPressScale(0.95f)
        updateDayRange()
    }

    private fun setUpPicker(
        picker: NumberPicker,
        minValue: Int,
        maxValue: Int,
        value: Int,
        format: String
    ) {
        picker.minValue = minValue
        picker.maxValue = maxValue
        picker.value = value.coerceIn(minValue, maxValue)
        picker.wrapSelectorWheel = false
        picker.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        picker.setFormatter { number ->
            String.format(Locale.US, format, number)
        }
        picker.setOnValueChangedListener { _, _, _ -> updateDayRange() }
    }

    private fun updateDayRange() {
        if (_binding == null) return
        val maxDay = Calendar.getInstance().apply {
            clear()
            set(binding.yearPicker.value, binding.monthPicker.value - 1, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
        val old = binding.dayPicker.value
        binding.dayPicker.maxValue = maxDay
        binding.dayPicker.value = old.coerceIn(1, maxDay)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_SELECTION = "selection"
        private const val ARG_HOUR = "hour"
        private const val ARG_MINUTE = "minute"
        private const val ARG_DATE_ONLY = "date_only"
        const val REQUEST_KEY = "date_time_picker_request"
        const val RESULT_DATE = "date"
        const val RESULT_TIME = "time"
        const val RESULT_BILL_TIME = "bill_time"

        fun newInstance(
            selectionMillis: Long,
            hour: Int,
            minute: Int,
            dateOnly: Boolean = false
        ): DateTimePickerSheet = DateTimePickerSheet().apply {
            arguments = bundleOf(
                ARG_SELECTION to selectionMillis,
                ARG_HOUR to hour,
                ARG_MINUTE to minute,
                ARG_DATE_ONLY to dateOnly
            )
        }
    }
}
