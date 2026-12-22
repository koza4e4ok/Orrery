package me.kozakov.orrery.baselineprofile

import android.graphics.Point
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern
import kotlin.concurrent.thread
import kotlin.math.abs

/** Walks every sample tab, recording video, settled screenshots and frame stats for inspection. */
@RunWith(AndroidJUnit4::class)
class DeviceCheck {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val out: File =
        File(
            checkNotNull(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")) {
                "additionalTestOutputDir is not set"
            },
        )
    private val problems = mutableListOf<String>()
    private var prefix = ""

    @After
    fun restoreSpeed() {
        shell("settings put global animator_duration_scale 1")
    }

    @Test
    fun normalSpeed() = walk("x1", 1)

    @Test
    fun slowMotion() = walk("x5", 5)

    /** Picks a day outside today's week, then collapses: the strip must show the picked day's week. */
    @Test
    fun pickedDayCollapse() {
        prefix = "pick"
        out.mkdirs()
        val picked = By.desc(Pattern.compile(".*December 8, 2026.*"))
        scenario("agenda_pick", "Agenda") {
            val w = device.displayWidth
            val h = device.displayHeight
            tap(picked)
            pause(1500)
            shot("picked")
            device.swipe(w / 2, h * 3 / 4, w / 2, h / 4, 60)
            pause(1500)
            shot("collapsed")
        }
        File(out, "pick_problems.txt").writeText(problems.joinToString("\n").ifEmpty { "none" })
    }

    private fun walk(
        name: String,
        scale: Int,
    ) {
        prefix = name
        out.mkdirs()
        shell("settings put global animator_duration_scale $scale")
        val settle = 700L * scale
        agendaList(settle)
        agendaGrids(settle)
        trips(settle)
        habits(settle)
        almanac(settle)
        pickers(settle)
        inputs(settle)
        zoom(settle)
        views(settle)
        File(out, prefix + "_problems.txt").writeText(problems.joinToString("\n").ifEmpty { "none" })
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private fun agendaList(settle: Long) =
        scenario("agenda_list", "Agenda") {
            shot("start")
            val w = device.displayWidth
            val h = device.displayHeight
            repeat(3) {
                tap(NEXT)
                pause(settle)
                shot("month_$it")
            }
            // Two quick taps should move two months.
            val before = title()
            doubleTapQuickly(NEXT)
            pause(settle * 2)
            note("quick double next: $before -> " + title())
            shot("after_quick_double")
            tap(By.descStartsWith("Jump to today"))
            pause(settle * 3)
            shot("today")
            // Collapse and expand by dragging the list, then by a fling, then reversed midway.
            device.swipe(w / 2, h * 3 / 4, w / 2, h / 4, 60)
            pause(settle)
            shot("collapsed_slow_drag")
            device.swipe(w / 2, h / 2, w / 2, h * 9 / 10, 60)
            pause(settle)
            shot("expanded_slow_drag")
            device.swipe(w / 2, h * 3 / 4, w / 2, h / 4, 8)
            pause(settle)
            shot("collapsed_fling")
            device.swipe(w * 4 / 5, h * 3 / 10, w / 5, h * 3 / 10, 15)
            pause(settle)
            shot("collapsed_paged")
            device.swipe(w / 2, h / 2, w / 2, h * 9 / 10, 8)
            pause(settle)
            shot("expanded_fling")
            device.swipe(arrayOf(Point(w / 2, h * 3 / 4), Point(w / 2, h / 2), Point(w / 2, h * 3 / 4)), 30)
            pause(settle)
            shot("drag_reversed")
            tap(By.desc("Year overview"))
            pause(settle)
            shot("year_overview")
        }

    private fun agendaGrids(settle: Long) =
        scenario("agenda_grids", "Agenda") {
            for (mode in listOf("Month", "Day", "Week")) {
                tap(By.text(mode))
                pause(settle)
                shot(mode)
                if (mode == "Month") {
                    tap(NEXT)
                    pause(settle)
                    shot("Month_next")
                    continue
                }
                tap(By.desc("Next page"))
                pause(settle)
                shot(mode + "_next")
                doubleTapQuickly(By.desc("Next page"))
                pause(settle * 2)
                shot(mode + "_after_quick_double")
                // Zoom at the bottom of the day, where the scroll position is clamped.
                val w = device.displayWidth
                val h = device.displayHeight
                device.swipe(w / 2, h * 3 / 4, w / 2, h / 2, 10)
                pause(settle)
                shot(mode + "_bottom")
                tapChip("Zoom", "Edit")
                pause(settle)
                shot(mode + "_bottom_zoomed")
                tapChip("Zoom", "Stacked overlap")
                pause(settle)
                shot(mode + "_bottom_unzoomed")
                tapChip("Stacked overlap", "Zoom")
                pause(settle)
                shot(mode + "_stacked")
                tapChip("Edit", "Stacked overlap", forward = false)
                pause(settle)
                device.swipe(arrayOf(Point(w / 2, h * 3 / 5), Point(w / 2, h * 3 / 5), Point(w / 2, h * 7 / 10)), 80)
                pause(settle)
                shot(mode + "_edit_drag")
                tapChip("Edit", "Stacked overlap", forward = false)
            }
        }

    private fun trips(settle: Long) =
        scenario("trips", "Trips") {
            val w = device.displayWidth
            val h = device.displayHeight
            for (style in listOf("split", "fullcell", "full", "diagonal")) {
                device.findObject(By.res("endpoint_style_$style"))?.let {
                    it.click()
                    pause(settle)
                    shot("endpoint_$style")
                }
            }
            for (mode in listOf("week", "month", "range")) {
                tap(By.res("stay_mode_$mode"))
                pause(settle / 2)
                device.click(w / 2, h * 3 / 5)
                pause(settle)
                shot("mode_$mode")
            }
            tap(By.text("Next 7 days"))
            pause(settle)
            shot("next_7_days")
            val y = h * 3 / 5
            device.swipe(arrayOf(Point(w / 5, y), Point(w / 5, y), Point(w * 4 / 5, y)), 80)
            pause(settle)
            shot("long_press_drag")
            device.swipe(w / 2, h * 3 / 4, w / 2, h * 2 / 5, 8)
            pause(settle * 2)
            shot("scrolled")
        }

    private fun habits(settle: Long) =
        scenario("habits", "Habits") {
            pause(settle)
            shot("start")
            val chips = habitChips()
            note("habit chips on screen: " + chips.size)
            chips.lastOrNull()?.let { tapPoint(it) }
            pause(settle * 2)
            shot("last_habit_settled")
            // The same final habit, reached through quick switches: must look like last_habit_settled.
            repeat(3) { chips.forEach { tapPoint(it) } }
            pause(settle * 2)
            shot("last_habit_after_quick_switches")
            tap(By.desc("Previous two weeks"))
            pause(settle)
            shot("previous_two_weeks")
            tap(By.desc("Next two weeks"))
            pause(settle)
            shot("next_two_weeks")
            device.findObject(By.text("Mon–Fri"))?.let {
                it.click()
                pause(settle)
                shot("mon_fri")
                tap(By.text("Mon–Fri"))
                pause(settle)
                shot("mon_fri_off")
            } ?: note("Mon–Fri chip is not on screen")
            val w = device.displayWidth
            val h = device.displayHeight
            repeat(4) {
                device.swipe(w / 2, h * 3 / 4, w / 2, h * 2 / 5, 30)
                pause(settle)
                shot("scroll_$it")
            }
        }

    private fun almanac(settle: Long) =
        scenario("almanac", "Almanac") {
            val w = device.displayWidth
            val h = device.displayHeight
            shot("start")
            repeat(3) {
                device.swipe(w * 4 / 5, h * 2 / 5, w / 5, h * 2 / 5, 15)
                pause(settle)
                shot("swipe_$it")
            }
            repeat(2) {
                tap(By.res("almanac_expand_collapse_chip"))
                pause(settle)
                shot("toggle_$it")
            }
            // Reverse the collapse before it ends.
            doubleTapQuickly(By.res("almanac_expand_collapse_chip"))
            pause(settle * 2)
            shot("toggle_reversed")
            repeat(8) { index ->
                val strip = device.findObjects(By.res(Pattern.compile("theme_preset_.*")))
                val next = strip.firstOrNull { it.resourceName !in seenPresets }
                if (next != null) {
                    seenPresets += next.resourceName
                    val y = next.visibleCenter.y
                    next.click()
                    pause(settle)
                    shot("preset_$index")
                    device.swipe(w * 3 / 5, y, w * 2 / 5, y, 20)
                    pause(500)
                }
            }
            note("presets seen: $seenPresets")
            seenPresets.clear()
            tap(TITLE)
            pause(settle)
            shot("jump_dialog")
            device.pressBack()
            pause(settle)
            tap(By.desc("Style and dynamic controls"))
            pause(settle)
            shot("controls_sheet")
            for (label in listOf("Week Numbers", "RTL Preview")) {
                repeat(5) {
                    if (device.findObject(By.text(label)) == null) {
                        device.swipe(w / 2, h * 4 / 5, w / 2, h * 3 / 5, 30)
                        pause(500)
                    }
                }
                tap(By.text(label))
                pause(500)
            }
            device.pressBack()
            pause(settle)
            shot("rtl_week_numbers")
            tap(NEXT)
            pause(settle)
            shot("rtl_next")
        }

    private fun pickers(settle: Long) =
        scenario("pickers", "Pickers") {
            for (label in listOf("Pick date", "Pick range", "Pick date and time", "Pick month")) {
                val name = label.replace(' ', '_')
                tap(By.text(label))
                pause(settle)
                shot(name)
                if (label != "Pick month") {
                    if (device.findObject(TITLE) != null) {
                        tap(TITLE)
                        pause(settle)
                        shot(name + "_months")
                    } else {
                        note("no month title in $label")
                    }
                }
                device.pressBack()
                pause(settle)
                if (device.findObject(By.text("Cancel")) != null) {
                    device.pressBack()
                    pause(settle)
                }
            }
        }

    private fun inputs(settle: Long) =
        scenario("inputs", "Inputs") {
            shot("start")
            tap(By.res("input-birth-date"))
            shell("input text 02301990")
            pause(settle)
            shot("invalid_date")
            device.pressBack()
            pause(settle)
            device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 3, 30)
            pause(settle)
            shot("scrolled")
        }

    private fun zoom(settle: Long) =
        scenario("zoom", "Zoom") {
            for (month in listOf(1, 6, 12)) {
                tap(By.res("zoom_month_$month"))
                pause(settle)
                shot("month_$month")
                tap(By.res("zoom_back"))
                pause(settle)
                shot("back_$month")
            }
            // Go back while the month is still opening.
            tap(By.res("zoom_month_2"))
            SystemClock.sleep(120)
            device.pressBack()
            pause(settle * 2)
            shot("interrupted")
        }

    private fun views(settle: Long) =
        scenario("views", "Views (XML)") {
            pause(settle)
            shot("start")
            repeat(3) {
                tap(NEXT)
                pause(settle)
                shot("next_$it")
            }
        }

    private val seenPresets = mutableSetOf<String>()

    private fun scenario(
        name: String,
        tab: String,
        block: Scenario.() -> Unit,
    ) {
        val s = Scenario(name)
        shell("am force-stop $TARGET_PACKAGE")
        shell("logcat -c")
        shell("am start -W -n $TARGET_PACKAGE/.MainActivity")
        val video = "/data/local/tmp/" + prefix + "_" + name + ".mp4"
        var recorder: Thread? = null
        try {
            check(device.wait(Until.hasObject(By.text("Habits")), 20_000L)) { "app did not start" }
            tapPoint(device.findObjects(By.text(tab)).maxBy { it.visibleCenter.y }.visibleCenter)
            device.waitForIdle()
            shell("dumpsys gfxinfo $TARGET_PACKAGE reset")
            recorder = thread { runCatching { shell("screenrecord --time-limit 170 --bit-rate 6000000 $video") } }
            pause(1000)
            s.block()
        } catch (e: Throwable) {
            s.note("STOPPED: $e")
            problems += "$name: $e"
            runCatching { s.shot("stopped") }
        }
        s.save("gfxinfo", shell("dumpsys gfxinfo $TARGET_PACKAGE"))
        shell("pkill -INT screenrecord")
        recorder?.join(15_000L)
        shell("cp $video " + out.path + "/")
        val crash = shell("logcat -d -b crash")
        if (TARGET_PACKAGE in crash) {
            problems += "$name: app crashed"
            s.save("crash", crash)
        }
        s.save("notes", s.notes.joinToString("\n"))
    }

    private inner class Scenario(
        private val name: String,
    ) {
        val notes = mutableListOf<String>()

        fun note(text: String) {
            notes += text
        }

        fun save(
            kind: String,
            text: String,
        ) = File(out, prefix + "_" + name + "_" + kind + ".txt").writeText(text)

        fun shot(label: String) {
            device.takeScreenshot(File(out, prefix + "_" + name + "__" + label + ".png"))
        }
    }

    private fun shell(command: String): String = device.executeShellCommand(command)

    private fun pause(ms: Long) = SystemClock.sleep(ms)

    private fun find(selector: BySelector): UiObject2 =
        checkNotNull(device.wait(Until.findObject(selector), 5_000L)) { "not found: $selector" }

    private fun tap(selector: BySelector) = tapPoint(find(selector).visibleCenter)

    private fun tapPoint(point: Point) {
        device.click(point.x, point.y)
    }

    private fun doubleTapQuickly(selector: BySelector) {
        val point = find(selector).visibleCenter
        tapPoint(point)
        tapPoint(point)
    }

    /** Taps a chip of a sideways scrolling row, scrolling at the height of [anchor] when it is off screen. */
    private fun tapChip(
        label: String,
        anchor: String,
        forward: Boolean = true,
    ) {
        val w = device.displayWidth
        repeat(3) {
            if (chip(label) == null) {
                val y = checkNotNull(chip(anchor)) { "neither $label nor $anchor is on screen" }.visibleCenter.y
                if (forward) device.swipe(w * 4 / 5, y, w / 4, y, 20) else device.swipe(w / 4, y, w * 4 / 5, y, 20)
                pause(700)
            }
        }
        tapPoint(checkNotNull(chip(label)) { "chip $label not found" }.visibleCenter)
    }

    // The "Zoom" chip shares its label with a bottom tab.
    private fun chip(label: String): UiObject2? =
        device.findObjects(By.text(label)).firstOrNull { it.visibleCenter.y < device.displayHeight * 3 / 4 }

    private fun habitChips(): List<Point> {
        val row = find(By.text(FIRST_HABIT)).visibleCenter.y
        return device
            .findObjects(By.clickable(true))
            .map { it.visibleCenter }
            .filter { abs(it.y - row) < 20 }
            .sortedBy { it.x }
            .let { points -> device.findObject(By.text("Mon–Fri"))?.let { points.dropLast(1) } ?: points }
    }

    private fun title(): String = device.findObject(TITLE)?.text ?: "no title"

    private companion object {
        const val FIRST_HABIT = "Water"
        val NEXT: BySelector = By.desc(Pattern.compile("next month", Pattern.CASE_INSENSITIVE))
        val TITLE: BySelector =
            By.text(
                Pattern.compile(
                    "(January|February|March|April|May|June|July|August|September|October|November|December) 20[0-9]{2}",
                ),
            )
    }
}
