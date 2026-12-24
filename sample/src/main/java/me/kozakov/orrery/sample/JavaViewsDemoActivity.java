package me.kozakov.orrery.sample;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import androidx.annotation.Nullable;
import me.kozakov.orrery.core.Selection;
import me.kozakov.orrery.core.SelectionEvent;
import me.kozakov.orrery.views.DayMark;
import me.kozakov.orrery.views.OrreryCalendarView;
import me.kozakov.orrery.views.OrreryDensity;
import me.kozakov.orrery.views.OrreryFirstDayOfWeek;
import me.kozakov.orrery.views.OrrerySelectionMode;
import me.kozakov.orrery.views.OrreryStylePreset;

import java.util.Arrays;

/**
 * The Views (XML) screen in Java (#141). Compiled by the sample build, so it is the Java-API
 * compile gate of orrery-views: it calls every setter and sets every listener with a lambda.
 */
public class JavaViewsDemoActivity extends ComponentActivity {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_views_demo);
        findViewById(R.id.open_java).setVisibility(View.GONE);
        findViewById(R.id.open_inputs).setVisibility(View.GONE);

        OrreryCalendarView calendar = findViewById(R.id.calendar);
        TextView status = findViewById(R.id.status);

        calendar.setOnSelectionChangedListener((view, selection) -> status.setText(describe(selection)));
        calendar.setOnSelectionRejectedListener((view, event) ->
                status.setText(getString(R.string.views_status_rejected, event.getDate(), reason(event))));
        calendar.setOnMonthChangedListener((view, year, month) ->
                status.setText(getString(R.string.views_status_month, year, month)));

        RadioGroup modes = findViewById(R.id.modes);
        modes.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.mode_single) {
                calendar.setSelectionMode(OrrerySelectionMode.Single);
            } else if (checkedId == R.id.mode_multi) {
                calendar.setSelectionMode(OrrerySelectionMode.Multi);
            } else {
                calendar.setSelectionMode(OrrerySelectionMode.Range);
            }
        });

        if (savedInstanceState == null) {
            configure(calendar);
        }
    }

    /** Sets what the XML already sets, from Java: the same screen, every setter compiled. */
    private static void configure(OrreryCalendarView calendar) {
        calendar.setFirstDayOfWeek(OrreryFirstDayOfWeek.Monday);
        calendar.setSelectionMode(OrrerySelectionMode.Range);
        calendar.setMinRangeDays(2);
        calendar.setMaxRangeDays(14);
        calendar.setMaxSelectedDays(null);
        calendar.setAllowClear(true);
        calendar.setMinDate(2026, 1, 1);
        calendar.setMaxDate(2027, 12, 31);
        calendar.setStylePreset(OrreryStylePreset.RoundedSquare);
        calendar.setDensity(OrreryDensity.Comfortable);
        calendar.setShowHeader(true);
        calendar.setShowTodayButton(true);
        calendar.setShowWeekNumbers(false);
        calendar.setShowOutDates(true);
        calendar.setScrollEnabled(true);
        // Month is 1..12, as in CalendarView. Marks: an ARGB colour and an optional label.
        calendar.setMarks(Arrays.asList(
                new DayMark(2026, 12, 24, 0xFFD32F2F, "Eve"),
                new DayMark(2026, 12, 31, 0xFF1976D2)));
    }

    private String describe(Selection selection) {
        if (selection.getRange() != null) {
            return getString(R.string.views_status_range,
                    selection.getRange().getStart(), selection.getRange().getEndInclusive());
        } else if (selection.getRangeStart() != null) {
            return getString(R.string.views_status_range_start, selection.getRangeStart());
        } else if (selection.getSingle() != null) {
            return getString(R.string.views_status_single, selection.getSingle());
        } else if (!selection.getMulti().isEmpty()) {
            int days = selection.getMulti().size();
            return getResources().getQuantityString(R.plurals.views_status_multi, days, days);
        }
        return getString(R.string.views_status_nothing);
    }

    // SelectionEvent may gain subtypes in a minor release, hence the final fallback.
    private static String reason(SelectionEvent event) {
        if (event instanceof SelectionEvent.RangeTooShort) {
            return "shorter than " + ((SelectionEvent.RangeTooShort) event).getMinDays() + " days";
        } else if (event instanceof SelectionEvent.RangeTooLong) {
            return "longer than " + ((SelectionEvent.RangeTooLong) event).getMaxDays() + " days";
        } else if (event instanceof SelectionEvent.TooManyDays) {
            return "more than " + ((SelectionEvent.TooManyDays) event).getMaxCount() + " days";
        } else if (event instanceof SelectionEvent.OutOfRange) {
            return "outside the allowed dates";
        }
        return "not allowed";
    }
}
