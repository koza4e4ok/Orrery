package me.kozakov.orrery.views

import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** Activity recreation (rotation, process death) through the framework's saved-state path. */
@RunWith(AndroidJUnit4::class)
class OrreryCalendarViewRecreateTest {
    private fun ComponentActivity.addCalendar(): OrreryCalendarView {
        val view = OrreryCalendarView(this)
        view.id = 4242
        view.selectionMode = OrrerySelectionMode.Range
        view.setDateRange(LocalDate(2026, 1, 1), LocalDate(2026, 12, 31))
        setContentView(view)
        return view
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    @Test
    fun recreatingTheActivityRestoresSelectionAndMonth() {
        val first = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val view = first.get().addCalendar()
        first.start().resume().visible()
        idle()
        view.selectDate(2026, 7, 8)
        view.selectDate(2026, 7, 12)
        idle()
        val month = view.visibleYear to view.visibleMonth
        val outState = Bundle()
        first
            .saveInstanceState(outState)
            .pause()
            .stop()
            .destroy()

        val second = Robolectric.buildActivity(ComponentActivity::class.java).create(outState)
        val restored = second.get().addCalendar()
        second
            .start()
            .restoreInstanceState(outState)
            .postCreate(outState)
            .resume()
            .visible()
        idle()

        assertEquals(LocalDate(2026, 7, 8)..LocalDate(2026, 7, 12), restored.selection.range)
        assertEquals(month, restored.visibleYear to restored.visibleMonth)
    }
}
