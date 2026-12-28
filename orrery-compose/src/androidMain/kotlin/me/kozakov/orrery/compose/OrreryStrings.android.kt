package me.kozakov.orrery.compose

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource

@Composable
@ReadOnlyComposable
internal actual fun orreryString(string: OrreryString): String = stringResource(string.resId)

@get:StringRes
private val OrreryString.resId: Int
    get() =
        when (this) {
            OrreryString.DatePickerTitle -> R.string.orrery_date_picker_title
            OrreryString.DatePickerRangeTitle -> R.string.orrery_date_picker_range_title
            OrreryString.DatePickerHeadlinePlaceholder -> R.string.orrery_date_picker_headline_placeholder
            OrreryString.DatePickerRangeStartPlaceholder -> R.string.orrery_date_picker_range_start_placeholder
            OrreryString.DatePickerRangeEndPlaceholder -> R.string.orrery_date_picker_range_end_placeholder
            OrreryString.DatePickerInputLabel -> R.string.orrery_date_picker_input_label
            OrreryString.DatePickerRangeStartInputLabel -> R.string.orrery_date_picker_range_start_input_label
            OrreryString.DatePickerRangeEndInputLabel -> R.string.orrery_date_picker_range_end_input_label
            OrreryString.DatePickerInvalidFormatError -> R.string.orrery_date_picker_invalid_format_error
            OrreryString.DatePickerOutOfRangeError -> R.string.orrery_date_picker_out_of_range_error
            OrreryString.DatePickerDisabledDateError -> R.string.orrery_date_picker_disabled_date_error
            OrreryString.DatePickerInvalidRangeError -> R.string.orrery_date_picker_invalid_range_error
            OrreryString.DatePickerSwitchToInput -> R.string.orrery_date_picker_switch_to_input
            OrreryString.DatePickerSwitchToPicker -> R.string.orrery_date_picker_switch_to_picker
            OrreryString.PreviousMonth -> R.string.orrery_previous_month
            OrreryString.NextMonth -> R.string.orrery_next_month
            OrreryString.Close -> R.string.orrery_close
            OrreryString.MonthYearPickerDecade -> R.string.orrery_month_year_picker_decade
            OrreryString.NavHeaderExpanded -> R.string.orrery_nav_header_expanded
            OrreryString.NavHeaderCollapsed -> R.string.orrery_nav_header_collapsed
            OrreryString.MonthYearPickerCurrent -> R.string.orrery_month_year_picker_current
            OrreryString.MonthYearPickerSelectYear -> R.string.orrery_month_year_picker_select_year
            OrreryString.MonthYearPickerSelectDecade -> R.string.orrery_month_year_picker_select_decade
            OrreryString.HeatmapLegendLess -> R.string.orrery_heatmap_legend_less
            OrreryString.HeatmapLegendMore -> R.string.orrery_heatmap_legend_more
            OrreryString.HeatmapDayDescription -> R.string.orrery_heatmap_day_description
            OrreryString.HeatmapDayDescriptionEmpty -> R.string.orrery_heatmap_day_description_empty
            OrreryString.HeatmapSummaryActiveDays -> R.string.orrery_heatmap_summary_active_days
            OrreryString.HeatmapSummaryStreak -> R.string.orrery_heatmap_summary_streak
            OrreryString.DayRangeStart -> R.string.orrery_day_state_range_start
            OrreryString.DayRangeEnd -> R.string.orrery_day_state_range_end
            OrreryString.DayInRange -> R.string.orrery_day_state_in_range
            OrreryString.DayToday -> R.string.orrery_day_state_today
            OrreryString.DayUnavailable -> R.string.orrery_day_state_unavailable
            OrreryString.DaySelected -> R.string.orrery_day_state_selected
            OrreryString.DayHoliday -> R.string.orrery_day_state_holiday
            OrreryString.DayEvents -> R.string.orrery_day_events
            OrreryString.DayProgress -> R.string.orrery_day_progress
            OrreryString.AgendaTodayPrefix -> R.string.orrery_agenda_today_prefix
            OrreryString.AgendaAllDay -> R.string.orrery_agenda_all_day
            OrreryString.AgendaNoEvents -> R.string.orrery_agenda_no_events
            OrreryString.ScheduleNow -> R.string.orrery_schedule_now
            OrreryString.ScheduleMoveEarlier -> R.string.orrery_schedule_move_earlier
            OrreryString.ScheduleMoveLater -> R.string.orrery_schedule_move_later
            OrreryString.ScheduleMovePreviousDay -> R.string.orrery_schedule_move_previous_day
            OrreryString.ScheduleMoveNextDay -> R.string.orrery_schedule_move_next_day
            OrreryString.ScheduleExtendEnd -> R.string.orrery_schedule_extend_end
            OrreryString.ScheduleShortenEnd -> R.string.orrery_schedule_shorten_end
            OrreryString.ScheduleCreateAt -> R.string.orrery_schedule_create_at
            OrreryString.ScheduleDragTimeRange -> R.string.orrery_schedule_drag_time_range
            OrreryString.DatePickerPresetLast7Days -> R.string.orrery_date_picker_preset_last_7_days
            OrreryString.DatePickerPresetLast30Days -> R.string.orrery_date_picker_preset_last_30_days
            OrreryString.DatePickerPresetThisWeek -> R.string.orrery_date_picker_preset_this_week
            OrreryString.DatePickerPresetThisMonth -> R.string.orrery_date_picker_preset_this_month
            OrreryString.DateTimePickerTitle -> R.string.orrery_date_time_picker_title
            OrreryString.DateTimePickerNext -> R.string.orrery_date_time_picker_next
            OrreryString.DateTimePickerBack -> R.string.orrery_date_time_picker_back
            OrreryString.DateTimePickerTimeTitle -> R.string.orrery_date_time_picker_time_title
            OrreryString.DateTimePickerSwitchToClock -> R.string.orrery_date_time_picker_switch_to_clock
            OrreryString.DateTimePickerSwitchToKeyboard -> R.string.orrery_date_time_picker_switch_to_keyboard
            OrreryString.MonthPickerTitle -> R.string.orrery_month_picker_title
            OrreryString.MonthPickerHeadlinePlaceholder -> R.string.orrery_month_picker_headline_placeholder
            OrreryString.Today -> R.string.orrery_today
            OrreryString.YearMonthOpened -> R.string.orrery_year_month_opened
            OrreryString.YearMonthClosed -> R.string.orrery_year_month_closed
            OrreryString.DateInputOpenPicker -> R.string.orrery_date_input_open_picker
            OrreryString.DateInputInvalidDateError -> R.string.orrery_date_input_invalid_date_error
            OrreryString.DateInputFormatHint -> R.string.orrery_date_input_format_hint
            OrreryString.MonthInputLabel -> R.string.orrery_month_input_label
            OrreryString.MonthInputOpenPicker -> R.string.orrery_month_input_open_picker
            OrreryString.MonthInputInvalidError -> R.string.orrery_month_input_invalid_error
            OrreryString.MonthInputOutOfRangeError -> R.string.orrery_month_input_out_of_range_error
            OrreryString.InputPickerConfirm -> R.string.orrery_input_picker_confirm
            OrreryString.InputPickerCancel -> R.string.orrery_input_picker_cancel
            OrreryString.DateRangeInputOpenPicker -> R.string.orrery_date_range_input_open_picker
            OrreryString.DateRangeInputMissingStartError -> R.string.orrery_date_range_input_missing_start_error
            OrreryString.DateRangeInputMissingEndError -> R.string.orrery_date_range_input_missing_end_error
            OrreryString.DateRangeInputEndBeforeStartError -> R.string.orrery_date_range_input_end_before_start_error
            OrreryString.DateRangeInputTooShortError -> R.string.orrery_date_range_input_too_short_error
            OrreryString.DateRangeInputTooLongError -> R.string.orrery_date_range_input_too_long_error
            OrreryString.DateRangeInputContainsDisabledError -> R.string.orrery_date_range_input_contains_disabled_error
            OrreryString.TimeInputLabel -> R.string.orrery_time_input_label
            OrreryString.TimeInputOpenPicker -> R.string.orrery_time_input_open_picker
            OrreryString.TimeInputInvalidError -> R.string.orrery_time_input_invalid_error
            OrreryString.TimeInputMissingPeriodError -> R.string.orrery_time_input_missing_period_error
            OrreryString.TimeInputOutOfRangeError -> R.string.orrery_time_input_out_of_range_error
        }
