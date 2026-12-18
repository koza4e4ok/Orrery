@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.sample

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.ComponentActivity
import kotlinx.datetime.DayOfWeek
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.views.OrreryDateInputView
import me.kozakov.orrery.views.OrreryMonthInputView

/**
 * The input fields Views (XML) screen (#198): two [OrreryDateInputView]s and two
 * [OrreryMonthInputView]s inflated from `activity_input_views_demo.xml`. Their listeners write
 * to a status line; the return date gets a form-level error through `externalError` when it
 * is not after the departure.
 */
class InputViewsDemoActivity : ComponentActivity() {
    private lateinit var departure: OrreryDateInputView
    private lateinit var returnDate: OrreryDateInputView
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_input_views_demo)

        departure = findViewById(R.id.departure)
        returnDate = findViewById(R.id.return_date)
        status = findViewById(R.id.input_status)
        val expiry = findViewById<OrreryMonthInputView>(R.id.card_expiry)
        val billing = findViewById<OrreryMonthInputView>(R.id.billing_month)

        // Not settable from XML: no departures on Sundays. The picker greys them out too.
        departure.disabledDates = DisabledDates { daysOfWeek(DayOfWeek.SUNDAY) }

        departure.onDateChangedListener =
            OrreryDateInputView.OnDateChangedListener { view, date ->
                status.text = date?.let { getString(R.string.inputs_status_departure, it) } ?: describe(view)
                checkStay()
            }
        returnDate.onDateChangedListener =
            OrreryDateInputView.OnDateChangedListener { view, date ->
                status.text = date?.let { getString(R.string.inputs_status_return, it) } ?: describe(view)
                checkStay()
            }
        expiry.onMonthChangedListener =
            OrreryMonthInputView.OnMonthChangedListener { _, month ->
                status.text = getString(R.string.inputs_status_expiry, month?.toString() ?: "-")
            }
        // The last field's action key: validate everything, as a form submit would.
        expiry.onImeActionListener =
            OrreryMonthInputView.OnImeActionListener { validateAll(expiry) }

        findViewById<Button>(R.id.inputs_validate).setOnClickListener { validateAll(expiry) }
        findViewById<Button>(R.id.inputs_clear).setOnClickListener {
            departure.clear()
            returnDate.clear()
            expiry.clear()
        }
        findViewById<Button>(R.id.inputs_toggle_billing).setOnClickListener {
            billing.inputEnabled = !billing.inputEnabled
        }
    }

    private fun checkStay() {
        val from = departure.date
        val to = returnDate.date
        returnDate.externalError =
            if (from != null && to != null && to <= from) getString(R.string.inputs_error_return) else null
    }

    private fun validateAll(expiry: OrreryMonthInputView) {
        // validate() also shows an unfinished input as an error; run all three, not just the first.
        val results = listOf(departure.validate(), returnDate.validate(), expiry.validate())
        val ok = results.all { it } && returnDate.externalError == null
        status.text = getString(if (ok) R.string.inputs_status_valid else R.string.inputs_status_invalid)
    }

    // DateInputValidation may gain subtypes in a minor release, hence the else branch.
    private fun describe(view: OrreryDateInputView): String =
        when (val validation = view.validation) {
            DateInputValidation.Empty -> getString(R.string.inputs_status_empty)
            is DateInputValidation.Incomplete -> getString(R.string.inputs_status_typing)
            is DateInputValidation.Disabled -> getString(R.string.inputs_status_disabled, validation.date)
            is DateInputValidation.OutOfRange -> getString(R.string.inputs_status_out_of_range, validation.date)
            else -> getString(R.string.inputs_status_not_a_date)
        }
}
