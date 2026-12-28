package me.kozakov.orrery.sample

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.ComponentActivity
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionEvent
import me.kozakov.orrery.views.OrreryCalendarView
import me.kozakov.orrery.views.OrrerySelectionMode

/**
 * The Views (XML) screen (#141): an [OrreryCalendarView] inflated from
 * `activity_views_demo.xml`, its three listeners writing to a status line and a radio group
 * switching the selection mode. [JavaViewsDemoActivity] is the same screen in Java.
 */
class ViewsDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_views_demo)

        val calendar = findViewById<OrreryCalendarView>(R.id.calendar)
        val status = findViewById<TextView>(R.id.status)

        calendar.onSelectionChangedListener =
            OrreryCalendarView.OnSelectionChangedListener { _, selection ->
                status.text = describe(selection)
            }
        calendar.onSelectionRejectedListener =
            OrreryCalendarView.OnSelectionRejectedListener { _, event ->
                status.text = getString(R.string.views_status_rejected, event.date, reason(event))
            }
        calendar.onMonthChangedListener =
            OrreryCalendarView.OnMonthChangedListener { _, year, month ->
                status.text = getString(R.string.views_status_month, year, month)
            }

        findViewById<RadioGroup>(R.id.modes).setOnCheckedChangeListener { _, checkedId ->
            calendar.selectionMode =
                when (checkedId) {
                    R.id.mode_single -> OrrerySelectionMode.Single
                    R.id.mode_multi -> OrrerySelectionMode.Multi
                    else -> OrrerySelectionMode.Range
                }
        }
        findViewById<Button>(R.id.open_java).setOnClickListener {
            startActivity(Intent(this, JavaViewsDemoActivity::class.java))
        }
        findViewById<Button>(R.id.open_inputs).setOnClickListener {
            startActivity(Intent(this, InputViewsDemoActivity::class.java))
        }
    }

    private fun describe(selection: Selection): String {
        val range = selection.range
        val single = selection.single
        val start = selection.rangeStart
        return when {
            range != null -> getString(R.string.views_status_range, range.start, range.endInclusive)
            start != null -> getString(R.string.views_status_range_start, start)
            single != null -> getString(R.string.views_status_single, single)
            selection.multi.isNotEmpty() ->
                resources.getQuantityString(R.plurals.views_status_multi, selection.multi.size, selection.multi.size)
            else -> getString(R.string.views_status_nothing)
        }
    }

    // SelectionEvent may gain subtypes in a minor release, hence the else branch.
    private fun reason(event: SelectionEvent): String =
        when (event) {
            is SelectionEvent.RangeTooShort -> "shorter than ${event.minDays} days"
            is SelectionEvent.RangeTooLong -> "longer than ${event.maxDays} days"
            is SelectionEvent.TooManyDays -> "more than ${event.maxCount} days"
            is SelectionEvent.OutOfRange -> "outside the allowed dates"
            else -> "not allowed"
        }
}
