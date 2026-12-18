@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.views

import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import java.time.Duration

/** Activity recreation (rotation, process death) of the input views through the framework's saved-state path. */
@RunWith(AndroidJUnit4::class)
class OrreryInputViewRecreateTest {
    private class Views(
        val date: OrreryDateInputView,
        val month: OrreryMonthInputView,
    )

    private fun ComponentActivity.addViews(): Views {
        val date = OrreryDateInputView(this).apply { id = 4243 }
        date.setDateRange(LocalDate(2026, 1, 1), LocalDate(2026, 12, 31))
        val month = OrreryMonthInputView(this).apply { id = 4244 }
        month.pattern = "MM/yy"
        val layout = android.widget.LinearLayout(this)
        layout.orientation = android.widget.LinearLayout.VERTICAL
        layout.addView(date)
        layout.addView(month)
        setContentView(layout)
        return Views(date, month)
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private fun recreate(change: (Views) -> Unit): Views {
        val first = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val views = first.get().addViews()
        first.start().resume().visible()
        idle()
        change(views)
        idle()
        val outState = Bundle()
        first
            .saveInstanceState(outState)
            .pause()
            .stop()
            .destroy()

        val second: ActivityController<ComponentActivity> =
            Robolectric.buildActivity(ComponentActivity::class.java).create(outState)
        val restored = second.get().addViews()
        second
            .start()
            .restoreInstanceState(outState)
            .postCreate(outState)
            .resume()
            .visible()
        idle()
        return restored
    }

    @Test
    fun recreatingTheActivityRestoresDatesAndOpenPicker() {
        val restored =
            recreate {
                it.date.setDate(2026, 7, 8)
                it.date.openPicker()
                it.month.setMonth(2027, 3)
            }
        assertEquals(LocalDate(2026, 7, 8), restored.date.date)
        assertTrue(restored.date.isPickerOpen)
        assertEquals(YearMonth(2027, 3), restored.month.month)
    }
}
