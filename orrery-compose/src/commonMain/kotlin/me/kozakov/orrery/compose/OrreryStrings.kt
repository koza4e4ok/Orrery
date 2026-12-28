package me.kozakov.orrery.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Built-in UI strings. On Android they are the `orrery_*` string resources;
 * other platforms use the bundled translations in OrreryStrings.nonAndroid.kt.
 */
internal enum class OrreryString(
    /** Name of the backing Android string resource. */
    val resourceName: String,
) {
    DatePickerTitle("orrery_date_picker_title"),
    DatePickerRangeTitle("orrery_date_picker_range_title"),
    DatePickerHeadlinePlaceholder("orrery_date_picker_headline_placeholder"),
    DatePickerRangeStartPlaceholder("orrery_date_picker_range_start_placeholder"),
    DatePickerRangeEndPlaceholder("orrery_date_picker_range_end_placeholder"),
    DatePickerInputLabel("orrery_date_picker_input_label"),
    DatePickerRangeStartInputLabel("orrery_date_picker_range_start_input_label"),
    DatePickerRangeEndInputLabel("orrery_date_picker_range_end_input_label"),
    DatePickerInvalidFormatError("orrery_date_picker_invalid_format_error"),
    DatePickerOutOfRangeError("orrery_date_picker_out_of_range_error"),
    DatePickerDisabledDateError("orrery_date_picker_disabled_date_error"),
    DatePickerInvalidRangeError("orrery_date_picker_invalid_range_error"),
    DatePickerSwitchToInput("orrery_date_picker_switch_to_input"),
    DatePickerSwitchToPicker("orrery_date_picker_switch_to_picker"),
    DatePickerPresetLast7Days("orrery_date_picker_preset_last_7_days"),
    DatePickerPresetLast30Days("orrery_date_picker_preset_last_30_days"),
    DatePickerPresetThisWeek("orrery_date_picker_preset_this_week"),
    DatePickerPresetThisMonth("orrery_date_picker_preset_this_month"),
    PreviousMonth("orrery_previous_month"),
    NextMonth("orrery_next_month"),
    Close("orrery_close"),
    MonthYearPickerDecade("orrery_month_year_picker_decade"),
    NavHeaderExpanded("orrery_nav_header_expanded"),
    NavHeaderCollapsed("orrery_nav_header_collapsed"),
    MonthYearPickerCurrent("orrery_month_year_picker_current"),
    MonthYearPickerSelectYear("orrery_month_year_picker_select_year"),
    MonthYearPickerSelectDecade("orrery_month_year_picker_select_decade"),
    HeatmapLegendLess("orrery_heatmap_legend_less"),
    HeatmapLegendMore("orrery_heatmap_legend_more"),
    HeatmapDayDescription("orrery_heatmap_day_description"),
    HeatmapDayDescriptionEmpty("orrery_heatmap_day_description_empty"),
    HeatmapSummaryActiveDays("orrery_heatmap_summary_active_days"),
    HeatmapSummaryStreak("orrery_heatmap_summary_streak"),
    DayRangeStart("orrery_day_state_range_start"),
    DayRangeEnd("orrery_day_state_range_end"),
    DayInRange("orrery_day_state_in_range"),
    DayToday("orrery_day_state_today"),
    DayUnavailable("orrery_day_state_unavailable"),
    DaySelected("orrery_day_state_selected"),
    DayHoliday("orrery_day_state_holiday"),
    DayEvents("orrery_day_events"),
    DayProgress("orrery_day_progress"),
    AgendaTodayPrefix("orrery_agenda_today_prefix"),
    AgendaAllDay("orrery_agenda_all_day"),
    AgendaNoEvents("orrery_agenda_no_events"),
    ScheduleNow("orrery_schedule_now"),
    ScheduleMoveEarlier("orrery_schedule_move_earlier"),
    ScheduleMoveLater("orrery_schedule_move_later"),
    ScheduleMovePreviousDay("orrery_schedule_move_previous_day"),
    ScheduleMoveNextDay("orrery_schedule_move_next_day"),
    ScheduleExtendEnd("orrery_schedule_extend_end"),
    ScheduleShortenEnd("orrery_schedule_shorten_end"),
    ScheduleCreateAt("orrery_schedule_create_at"),
    ScheduleDragTimeRange("orrery_schedule_drag_time_range"),
    DateTimePickerTitle("orrery_date_time_picker_title"),
    DateTimePickerNext("orrery_date_time_picker_next"),
    DateTimePickerBack("orrery_date_time_picker_back"),
    DateTimePickerTimeTitle("orrery_date_time_picker_time_title"),
    DateTimePickerSwitchToClock("orrery_date_time_picker_switch_to_clock"),
    DateTimePickerSwitchToKeyboard("orrery_date_time_picker_switch_to_keyboard"),
    MonthPickerTitle("orrery_month_picker_title"),
    MonthPickerHeadlinePlaceholder("orrery_month_picker_headline_placeholder"),
    Today("orrery_today"),
    YearMonthOpened("orrery_year_month_opened"),
    YearMonthClosed("orrery_year_month_closed"),
    DateInputOpenPicker("orrery_date_input_open_picker"),
    DateInputInvalidDateError("orrery_date_input_invalid_date_error"),
    DateInputFormatHint("orrery_date_input_format_hint"),
    MonthInputLabel("orrery_month_input_label"),
    MonthInputOpenPicker("orrery_month_input_open_picker"),
    MonthInputInvalidError("orrery_month_input_invalid_error"),
    MonthInputOutOfRangeError("orrery_month_input_out_of_range_error"),
    InputPickerConfirm("orrery_input_picker_confirm"),
    InputPickerCancel("orrery_input_picker_cancel"),
    DateRangeInputOpenPicker("orrery_date_range_input_open_picker"),
    DateRangeInputMissingStartError("orrery_date_range_input_missing_start_error"),
    DateRangeInputMissingEndError("orrery_date_range_input_missing_end_error"),
    DateRangeInputEndBeforeStartError("orrery_date_range_input_end_before_start_error"),
    DateRangeInputTooShortError("orrery_date_range_input_too_short_error"),
    DateRangeInputTooLongError("orrery_date_range_input_too_long_error"),
    DateRangeInputContainsDisabledError("orrery_date_range_input_contains_disabled_error"),
    TimeInputLabel("orrery_time_input_label"),
    TimeInputOpenPicker("orrery_time_input_open_picker"),
    TimeInputInvalidError("orrery_time_input_invalid_error"),
    TimeInputMissingPeriodError("orrery_time_input_missing_period_error"),
    TimeInputOutOfRangeError("orrery_time_input_out_of_range_error"),
}

/**
 * Resolves a built-in string for the current locale. The only lookup
 * point for library text, so the backing source can be swapped here
 * without touching callers. Templates are returned raw; callers format them.
 */
@Composable
@ReadOnlyComposable
internal expect fun orreryString(string: OrreryString): String
