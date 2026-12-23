# Migrating from CalendarView to orrery-views (XML layouts)

This guide is for apps built with Android Views: XML layouts with Java or Kotlin
activities and fragments that use
[huanghaibin-dev/CalendarView](https://github.com/huanghaibin-dev/CalendarView) and want to
replace it without moving the screen to Compose. If you can move the screen to Compose, see
the [Compose migration guide](from-calendarview.md) instead: it covers far more of
CalendarView.

The mappings below were checked against CalendarView 3.7.1, its last open-source release:
its `attrs.xml` and `CalendarView.java` on master, which have not changed since the v3.7.1
commit.

## 1. What you get, and what you do not

`me.kozakov.orrery:orrery-views` adds one class, `OrreryCalendarView`: the Orrery month
calendar as an Android View that you put in an XML layout and configure with `orrery*`
attributes or from Java and Kotlin. You get:

- single, range, multi, week and month selection, with minimum and maximum range lengths, a
  maximum number of days and a selectable date range;
- Java-friendly listeners for selection changes, rejected taps and month changes;
- the selection and visible month kept across rotation and process death (give the view an
  `android:id`);
- colours from your Material theme, four style presets and three densities;
- coloured marks with an optional label per date (CalendarView's scheme dates);
- a built-in header with previous and next buttons and a Today button;
- TalkBack, keyboard and D-pad support.

Not in 1.1.0 (each may come later as an addition):

- a week strip, the collapsible month and week layout (`CalendarLayout`), a vertical list,
  the year view, schedules, agendas and heatmaps;
- View versions of the picker dialogs (show `OrreryCalendarView` in a dialog of your own);
- custom day cell drawing (CalendarView's subclass-and-draw `MonthView`): use marks, or move
  that screen to Compose;
- lunar, Hijri and holiday labels: they need the Compose calendar and `orrery-lunar`,
  `orrery-calendars` or `orrery-holidays`;
- a date interceptor (CalendarView's `onCalendarIntercept`): limit dates with
  `orreryMinDate` and `orreryMaxDate`, or use `DisabledDates` in Compose;
- typography from Material text appearances.

**Footprint.** `OrreryCalendarView` hosts the Compose calendar, so adding it to a View-only
app also adds the Compose runtime, UI and Material 3. In a minimal View-only app (AppCompat
and Material Components, R8 with resource shrinking, minSdk 24, core library desugaring) the
release APK grew from 1.24 MiB to 2.31 MiB (+1.07 MiB: dex +1.74 MiB uncompressed,
`resources.arsc` +96 KiB), and the estimated download size from 653 KiB to 1,585 KiB
(+931 KiB), measured with Orrery 1.1.0 development builds and Compose BOM 2026.11.01.
If your app already uses Compose, the extra size is only Orrery's own code.

## 2. Gradle

```kotlin
// app/build.gradle.kts
android {
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 24
    }
    compileOptions {
        // Only needed with minSdk 24 or 25, see below.
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    // Not on Maven Central yet: 1.1.1 is planned for January 2027.
    implementation("me.kozakov.orrery:orrery-views:1.1.1")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}
```

- **`compileSdk` 37.1 and `minSdk` 24**, as for `orrery-compose`: Compose 1.13 requires
  both. With a lower `compileSdk` the `checkAarMetadata` task fails, with a lower `minSdk`
  the manifest merger does. The `compileSdk { release(37) { minorApiLevel = 1 } }` form
  needs AGP 9; Orrery itself is built with AGP 9.5.
- **Core library desugaring on API 24 and 25.** Dates are
  [kotlinx-datetime](https://github.com/Kotlin/kotlinx-datetime) `LocalDate`s, which use
  `java.time` (API 26) on Android. With `minSdk` 26 or higher you can leave desugaring off.
- **Kotlin.** Orrery 1.1.0 is built with Kotlin 2.5.0. A Kotlin app needs Kotlin 2.4 or
  newer to read its metadata (the compiler reads metadata at most one version newer than
  itself). A Java-only app needs no Kotlin plugin; the Kotlin standard library comes in as a
  dependency.
- **Compose version.** Do not force Compose below the version Orrery was built with (BOM
  2026.12.00, see the [compatibility table](../../README.md#stability-and-compatibility)),
  for example with a `resolutionStrategy` or an older BOM: the calendar can then fail at run
  time with `NoSuchMethodError`. Newer Compose versions are fine.
- **Host.** The view needs a lifecycle and a saved-state registry from its window. They are
  there when it is shown by a `ComponentActivity` or `AppCompatActivity` (through
  `setContentView`), a `Fragment`, or a `ComponentDialog` or AppCompat dialog. A plain
  `android.app.Activity`, a bare `android.app.Dialog`, a `PopupWindow` and a
  `WindowManager` overlay do not provide them: see [Troubleshooting](#8-troubleshooting).
- Material Components is **not** needed. If your theme is a Material Components theme, the
  calendar uses its colours (section 5).

## 3. XML attributes

Replace the `com.haibin.calendarview.CalendarView` tag with
`me.kozakov.orrery.views.OrreryCalendarView` and map the attributes:

| CalendarView | orrery-views |
| --- | --- |
| `week_start_with` (`sun` / `mon` / `sat`) | `orreryFirstDayOfWeek`: any day (`monday` to `sunday`), or `locale` (the default) |
| `select_mode` (`default_mode`, `single_mode`, `range_mode`, `multi_mode`) | `orrerySelectionMode`: `none`, `single` (the default), `range`, `multi`, plus `week` and `month` |
| `min_select_range`, `max_select_range` | `orreryMinRangeDays`, `orreryMaxRangeDays` |
| `max_multi_select_size` | `orreryMaxSelectedDays` |
| `min_year`, `min_year_month`, `min_year_day` / `max_*` | `orreryMinDate` / `orreryMaxDate`: one ISO date each, `yyyy-MM-dd` |
| `month_view_auto_select_day` | no equivalent in orrery-views: nothing is selected until the user taps (the Compose `SelectionMode.Single(autoSelectDay)` has it) |
| `month_view_scrollable` | `orreryScrollEnabled` |
| `week_text_color`, `week_text_size`, `week_background`, `week_bar_view`, `week_bar_height` | the theme (section 5) and `orreryStylePreset`; there is no custom week bar view |
| `scheme_text`, `scheme_theme_color`, `scheme_text_color`, `scheme_month_text_color` | `setMarks(List<DayMark>)` from code: a colour and an optional label per date |
| `selected_theme_color`, `selected_text_color`, `current_day_text_color`, `current_month_text_color`, `other_month_text_color` | the theme's colours (`colorPrimary`, `colorOnPrimary`, `colorOnSurface`, ...) or a `ThemeOverlay` on the view; `orreryShowOutDates` hides the other months' days |
| `day_text_size`, `lunar_text_size`, `calendar_height`, `calendar_padding*` | `orreryDensity` (`compact`, `comfortable`, `expanded`), layout params and the font scale; lunar text needs Compose and `orrery-lunar` |
| `month_view`, `week_view`, `year_view` (custom View classes) | not supported; use the Compose calendar for custom cells |
| `default_status`, `calendar_content_view_id`, `gesture_mode`, `calendar_show_mode` | not in 1.1.0; the Compose `CollapsibleCalendarScaffold` has the collapsible layout |
| `year_view_*` | not supported (`YearCalendar` is Compose) |

orrery-views also has `orreryAllowClear`, `orreryStylePreset` (`materialCircle`,
`roundedSquare`, `segmentedRange`, `borderedCard`), `orreryShowHeader`,
`orreryShowTodayButton` and `orreryShowWeekNumbers`. A malformed date fails inflation with
an `IllegalArgumentException` that names the attribute.

The sample's layout:

<!-- snippet: sample/src/main/res/layout/activity_views_demo.xml -->
```xml
        <me.kozakov.orrery.views.OrreryCalendarView
            android:id="@+id/calendar"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            app:orreryFirstDayOfWeek="monday"
            app:orrerySelectionMode="range"
            app:orreryMinRangeDays="2"
            app:orreryMaxRangeDays="14"
            app:orreryMinDate="2026-01-01"
            app:orreryMaxDate="2027-12-31"
            app:orreryStylePreset="roundedSquare"
            app:orreryDensity="comfortable" />
```

## 4. Listeners and methods

| CalendarView | orrery-views |
| --- | --- |
| `OnCalendarSelectListener.onCalendarSelect(Calendar, isClick)` | `OnSelectionChangedListener.onSelectionChanged(view, selection)`: read `selection.single` |
| `OnCalendarRangeSelectListener.onCalendarRangeSelect(Calendar, isEnd)` | `OnSelectionChangedListener`: `selection.rangeStart` while the range is open, `selection.range` once it is complete |
| `OnCalendarMultiSelectListener.onCalendarMultiSelect(Calendar, curSize, maxSize)` | `OnSelectionChangedListener`: `selection.multi` (its size is `curSize`; `maxSelectedDays` is `maxSize`) |
| `onCalendarOutOfRange(Calendar)`, `onCalendarSelectOutOfRange(Calendar)`, `onCalendarMultiSelectOutOfRange(Calendar)` | `OnSelectionRejectedListener.onSelectionRejected(view, event)` with `SelectionEvent.OutOfRange` |
| `onSelectOutOfRange(Calendar, isOutOfMinRange)` | `OnSelectionRejectedListener` with `SelectionEvent.RangeTooShort` or `RangeTooLong` |
| `onMultiSelectOutOfSize(Calendar, maxSize)` | `OnSelectionRejectedListener` with `SelectionEvent.TooManyDays` (`maxCount`) |
| `OnCalendarInterceptListener.onCalendarIntercept(Calendar)`, `onCalendarInterceptClick(Calendar, isClick)` | not in 1.1.0: `setDateRange`, or the Compose `DisabledDates` |
| `OnMonthChangeListener.onMonthChange(year, month)` | `OnMonthChangedListener.onMonthChanged(view, year, month)` |
| `OnYearChangeListener`, `OnViewChangeListener`, `OnWeekChangeListener`, `OnYearViewChangeListener`, `OnClickCalendarPaddingListener`, `OnCalendarLongClickListener` | no equivalent (no year, week or collapsible views and no long-press callback in 1.1.0) |
| `getSelectedCalendar()` | `getSelection().getSingle()` |
| `getSelectCalendarRange()` (a list of every day) | `getSelection().getRange()` (the first and last day) |
| `getMultiSelectCalendars()` | `getSelection().getMulti()` |
| `putMultiSelect`, `setSelectStartCalendar` / `setSelectEndCalendar` | `selectDate(year, month, day)` (applied like a tap), or `setSelection(Selection)` |
| `scrollToCalendar(year, month, day[, smooth[, invokeListener]])` | `scrollToMonth(year, month[, animate])` |
| `scrollToCurrent()`, `scrollToNext()`, `scrollToPre()` | `scrollToMonth` with today's month, or `getVisibleYear()` / `getVisibleMonth()` plus or minus one; the header's buttons do the same for the user |
| `getCurYear()`, `getCurMonth()` | `getVisibleYear()`, `getVisibleMonth()` |
| `setRange(minY, minM, minD, maxY, maxM, maxD)` | `setDateRange(min, max)`, or `setMinDate(y, m, d)` and `setMaxDate(y, m, d)` |
| `setSelectSingleMode()`, `setSelectRangeMode()`, `setSelectMultiMode()` | `setSelectionMode(OrrerySelectionMode.Single / Range / Multi)` |
| `setSelectRange(min, max)`, `setMaxMultiSelectSize(n)` | `setMinRangeDays` / `setMaxRangeDays`, `setMaxSelectedDays` |
| `setWeekStarWithSun()`, `setWeekStarWithMon()`, `setWeekStarWithSat()` | `setFirstDayOfWeek(OrreryFirstDayOfWeek.Sunday / Monday / Saturday)` |
| `setSchemeDate(Map<String, Calendar>)`, `addSchemeDate`, `clearSchemeDate()` | `setMarks(List<DayMark>)`, `clearMarks()` |
| `clearSelectRange()`, `clearSingleSelect()`, `clearMultiSelect()` | `clearSelection()` |
| `Calendar` (year, month, day, scheme, lunar) | `kotlinx.datetime.LocalDate` and `DayMark`. Months are 1..12 in both, as in every `(year, month, day)` overload here; check your own code for `java.util.Calendar`'s 0-based months |

`SelectionEvent` may gain new types in a minor release, so keep an `else` branch when you
switch on it. In Kotlin:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/ViewsDemoActivity.kt -->
```kotlin
    // SelectionEvent may gain subtypes in a minor release, hence the else branch.
    private fun reason(event: SelectionEvent): String =
        when (event) {
            is SelectionEvent.RangeTooShort -> "shorter than ${event.minDays} days"
            is SelectionEvent.RangeTooLong -> "longer than ${event.maxDays} days"
            is SelectionEvent.TooManyDays -> "more than ${event.maxCount} days"
            is SelectionEvent.OutOfRange -> "outside the allowed dates"
            else -> "not allowed"
        }
```

## 5. Behaviour differences

- **Restoring state fires no listener.** After rotation or process death the view restores
  its selection and visible month silently: read `getSelection()` in `onCreate` if your UI
  shows it. Set the view's options from code before the state is restored (in `onCreate`);
  marks are app data and are not saved, so set them again there too.
- **`android:id` is required for saving**, as for any View. Without one the selection is lost
  on rotation (a debug warning says so); with two views sharing an id, one gets the other's
  state.
- **Changing the selection mode clears the selection.** Changing the date range or the range
  or count limits re-validates it.
- **A range that is too long restarts at the tapped day.** CalendarView keeps the start and
  only calls `onSelectOutOfRange`. `OrreryCalendarView` reports `SelectionEvent.RangeTooLong`
  to the `OnSelectionRejectedListener` and then makes the tapped day the new start, which the
  `OnSelectionChangedListener` receives. A range that is too short keeps the start, as in
  CalendarView.
- **Setters are validated like taps.** `setSelection` and `selectDate` apply the same rules as
  a tap; a rejected value leaves the selection unchanged and goes to the
  `OnSelectionRejectedListener`.
- **The header is built in**: the month title with previous and next buttons and a Today
  button. Hide it with `orreryShowHeader` (or only the Today button with
  `orreryShowTodayButton`) if you keep your own.
- **Week numbers** are available with `orreryShowWeekNumbers`.
- **The first day of the week follows the locale** by default, where CalendarView defaults
  to Sunday. Set `orreryFirstDayOfWeek` to keep Sunday.
- **Colours come from the theme.** Each Material colour attribute the view's theme sets
  (`colorPrimary`, `colorOnSurface`, `colorSurfaceContainer` and the other Material 3 roles)
  replaces that role of the Material 3 baseline, which is dark when the theme is not a light
  theme. Put `android:theme="@style/ThemeOverlay.MyCalendar"` on the view to change only the
  calendar. A Material Components 2 or AppCompat theme sets only some roles.
- All calls must be on the main thread, and listeners are called on it.

## 6. Worked example

The range screen of the [Compose guide](from-calendarview.md#example), a stay of 2 to 14
nights, as the sample's `ViewsDemoActivity` and `JavaViewsDemoActivity` (the "Views (XML)"
tab of the sample app) build it from the layout in section 3. In Kotlin:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/ViewsDemoActivity.kt -->
```kotlin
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
```

Switching the selection mode at run time:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/ViewsDemoActivity.kt -->
```kotlin
        findViewById<RadioGroup>(R.id.modes).setOnCheckedChangeListener { _, checkedId ->
            calendar.selectionMode =
                when (checkedId) {
                    R.id.mode_single -> OrrerySelectionMode.Single
                    R.id.mode_multi -> OrrerySelectionMode.Multi
                    else -> OrrerySelectionMode.Range
                }
        }
```

In Java, the listeners are lambdas:

<!-- snippet: sample/src/main/java/me/kozakov/orrery/sample/JavaViewsDemoActivity.java -->
```java
        OrreryCalendarView calendar = findViewById(R.id.calendar);
        TextView status = findViewById(R.id.status);

        calendar.setOnSelectionChangedListener((view, selection) -> status.setText(describe(selection)));
        calendar.setOnSelectionRejectedListener((view, event) ->
                status.setText(getString(R.string.views_status_rejected, event.getDate(), reason(event))));
        calendar.setOnMonthChangedListener((view, year, month) ->
                status.setText(getString(R.string.views_status_month, year, month)));
```

Everything the XML sets can be set from code too, here with two marked holidays:

<!-- snippet: sample/src/main/java/me/kozakov/orrery/sample/JavaViewsDemoActivity.java -->
```java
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
```

## 7. When to leave Views

orrery-views covers the month calendar. For custom day cells, disabled dates, lunar or
holiday labels, week strips, the collapsible calendar, year views, schedules or the picker
dialogs, move that screen to Compose with the [Compose migration guide](from-calendarview.md)
and the [guides](../guide/README.md). You can do it one screen at a time: put a
`ComposeView` in the XML layout and call `HorizontalCalendar` and the rest from its
`setContent`.

## 8. Troubleshooting

**`IllegalStateException: ViewTreeLifecycleOwner not found`** when the view is attached: it
is in a window without a lifecycle (a plain `Activity`, a bare `Dialog`, a `PopupWindow` or
a `WindowManager` overlay). Prefer a `ComponentActivity` or `ComponentDialog`. Otherwise set
the owners on the window's root view before it is attached, from an owner that lives at
least as long as the window (here a `ComponentActivity`):

```kotlin
val root = dialog.window!!.decorView
root.setViewTreeLifecycleOwner(activity)
root.setViewTreeSavedStateRegistryOwner(activity)
```

For a `PopupWindow`, set them on its content view. A `RecyclerView` item or a `Fragment`
needs nothing: they use the activity's owners.

**The selection is lost on rotation.** Give the view an `android:id` that is unique in the
window. Also check that nothing sets the mode or the date range after `onCreate`: a later
change re-validates (and a mode change clears) the restored selection.

**The calendar ignores the theme colours.** The colours are read from the view's own
context: a `ThemeOverlay` must be on the view or a parent in the layout. They are read again
only on a configuration change. With an AppCompat or Material Components 2 theme only the
roles it defines change.

**Kotlin metadata errors** such as "Module was compiled with an incompatible version of
Kotlin. The binary version of its metadata is 2.4.0, expected version is 2.2.0": update the
Kotlin Gradle plugin to 2.3 or newer (section 2).

**`NoClassDefFoundError` for a `java.time` class on Android 7.0 or 7.1** (API 24 or 25):
enable core library desugaring (section 2).

**`NoSuchMethodError` in Compose** after adding the view: something forces an older Compose
than the one Orrery was built with. Run `./gradlew :app:dependencies`, look for
`androidx.compose` versions with a downgrade or a strict constraint, and remove it.

**The build fails in `checkAarMetadata` or the manifest merger**: raise `compileSdk` to 37.1
and `minSdk` to 24 (section 2).
