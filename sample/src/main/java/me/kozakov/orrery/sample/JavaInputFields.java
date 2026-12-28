package me.kozakov.orrery.sample;

import android.widget.TextView;
import androidx.annotation.OptIn;
import me.kozakov.orrery.ExperimentalOrreryApi;
import me.kozakov.orrery.views.OrreryDateInputView;
import me.kozakov.orrery.views.OrreryFieldStyle;
import me.kozakov.orrery.views.OrreryImeAction;
import me.kozakov.orrery.views.OrreryMonthInputView;

/**
 * The input fields (#198) from Java. Compiled by the sample build, so the Java snippet in
 * docs/guide/input-fields.md cannot drift from the orrery-views API.
 */
@OptIn(markerClass = ExperimentalOrreryApi.class)
final class JavaInputFields {
    private JavaInputFields() {
    }

    static void bind(OrreryDateInputView date, OrreryMonthInputView expiry, TextView status) {
        date.setDateRange(null, null);
        date.setMinDate(2026, 1, 1);
        date.setMaxDate(2027, 12, 31);
        date.setPattern("dd.MM.yyyy");
        date.setFieldStyle(OrreryFieldStyle.Filled);
        date.setImeAction(OrreryImeAction.Next);
        date.setOnDateChangedListener((view, value) ->
                status.setText(value == null ? "No valid date" : value.toString()));
        date.setOnImeActionListener(view -> expiry.requestFocus());

        expiry.setPattern("MM/yy");
        expiry.setMinMonth(2026, 1);
        expiry.setShowPickerButton(false);
        expiry.setOnMonthChangedListener((view, value) ->
                status.setText(value == null ? "No valid month" : value.toString()));
        expiry.setOnImeActionListener(view -> {
            boolean valid = date.validate() & expiry.validate();
            expiry.setExternalError(valid ? null : "Check the fields above");
        });
    }
}
