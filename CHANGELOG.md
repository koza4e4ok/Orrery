# Changelog

## [Unreleased]

## [1.1.1] - 2027-01-01

The first 1.1 release on Maven Central. 1.1.0 was tagged but never published there, so 1.1.1
also includes everything listed under 1.1.0 below.

### Added

- `WeekStripDay`, a day cell for week strips (`WeekCalendar` with `weekHeader = null`): the
  short weekday name above the day number, a progress ring around the number and an outlined
  pill around both on the selected day. Colors (`CalendarDefaults.weekStripDayColors`), stroke
  widths and the pill shape are configurable, and `rememberAnimatedDayValues` animates the
  ring. Screen readers hear the progress after the date ("Progress: 40%"), translated into all
  six built-in languages.
- Experimental (`@ExperimentalOrreryApi`) Compose date range field (#214):
  `OrreryOutlinedDateRangeField` / `OrreryDateRangeField` with `OrreryDateRangeFieldState`,
  remembered saveably via `rememberOrreryDateRangeFieldState`. Start and end are two linked masked
  date fields, side by side or stacked depending on the width (`DateRangeFieldLayout`), with
  min/max dates, `DisabledDates` and a minimum and maximum length. One calendar button opens
  `OrreryDateRangePickerDialog` (`onPickerClick` replaces it). Texts come in all six built-in
  languages (`DateRangeFieldStrings`, `DateFieldDefaults.rangeStrings`). There is no XML view for
  a date range yet. See the [input fields guide](docs/guide/input-fields.md#date-range).
- Experimental (`@ExperimentalOrreryApi`) date range and time validation in `orrery-core` (#214):
  `validateDateRangeInput` returns a `DateRangeInputValidation`; `TimeInputPattern` formats,
  parses and masks 12-hour and 24-hour times and reads pasted ones, and `validateTimeInput`
  returns a `TimeInputValidation`. This is the engine only: there is no time field yet.

### Changed

- `CollapsibleCalendarScaffold` collapses and expands more smoothly. Settles now spring the
  calendar's height in pixels instead of `expandFraction`, so the edge no longer slows down
  sharply at the two-row point and crawls through the last row, and the expand fraction is
  read only in layout and placement, so the month grid is no longer recomposed on every
  frame of a drag or settle. `expandFraction` still lands exactly on each anchor.
- `CollapsibleCalendarScaffold` sizes its rows from the visible month's own page. Next to a
  six-row month, a five-row month used to be measured as if it had six rows, so the morph
  showed a slice of the row above the anchor week and an empty row below it, then jumped
  when the week strip took over. `dayHeight` is now only the row height assumed until the
  rows are measured, so rows shorter than it no longer misalign the morph either.
- `CollapsibleCalendarScaffold` settles on the nearest anchor once nested scrolling stops
  without a fling (mouse wheels and trackpads on desktop and web, or a content fling that
  runs into the calendar) instead of staying between two rows, and a new scroll cancels a
  running settle instead of fighting it. An `expand()` or `collapse()` called in between wins.
- `OrreryDatePickerDialog` fades between its calendar and the month picker instead of
  switching, and the dialog height follows.
- `CollapsibleCalendarScaffold`: paging the expanded month away and back returns to the week
  chosen before, not to the first week of the month.
- `CalendarState` and `WeekCalendarState` next/previous scroll functions called while a
  programmatic scroll runs step on from its target instead of the page on screen.
- Build: kotlinx-datetime 0.9.1 (was 0.8.0). Orrery exposes it as an `api` dependency, so apps
  get it too: it deprecates `TimeZone.currentSystemDefault()`, `TimeZone.of()` and
  `LocalDateTime.toInstant(timeZone)`, and `TimeZone.toString()` no longer returns just the ID.
  See the [0.9.0 release notes](https://github.com/Kotlin/kotlinx-datetime/releases/tag/v0.9.0) (#232).

### Fixed

- Android and desktop: built-in texts (event counts, heatmap descriptions, the decade label and
  the year announcement) use Latin digits in every locale, like the day cells and the iOS and
  web versions. In Arabic, for example, they mixed two digit styles (#220).
- README and the 0.9 to 1.0 migration guide: Android apps with `minSdk` 24 or 25 need core
  library desugaring, or they crash on those versions (#222).
- Widget guide: a minified app with `glance-appwidget:1.2.0` crashes at start; the guide now has
  two ways to fix it (#223).
- `CollapsibleCalendarScaffold` follows `visibleDaysOfWeek`: with hidden weekdays its week
  header had too many columns and the morph counted rows the month does not show.
- `CalendarNavHeader` names the month it is moving to as soon as an arrow is tapped, and quick
  repeated taps each move one month.
- `HorizontalCalendar` no longer grows to a taller month that a button or programmatic scroll
  only passes on the way.
- `WeekCalendar` with `animateHeight` takes the new page's height after paging.
- `CalendarState` and `WeekCalendarState` scroll functions no longer suspend until a calendar
  appears when none shows the state: they jump there right away.
- `rememberAnimatedDayValues`: a value still animating reaches its target when another day's
  value changes.
- Drag selection updates the current `dragSelection` after it is replaced by another state.
- `VerticalCalendar` no longer shows another month for a frame when sticky headers are toggled.
- `HeatmapCalendar` computes its summary only when the data changes.
- `DayDecorators.badge` no longer grows with a large system font until it covers the day number (#227).

## [1.1.0] - 2026-12-18

Tagged on GitHub only, never published to Maven Central. Use 1.1.1 instead.

### Added

- Experimental (`@ExperimentalOrreryApi`) masked date and month input engine in
  `orrery-core` (#198): `DateInputPattern` and `MonthInputPattern` format, parse and mask
  typed digits for a locale pattern (CJK literals included), map cursor offsets, and convert
  an exact pasted ISO `yyyy-MM-dd` / `yyyy-MM` to the field's order. `validateDateInput` and
  `validateMonthInput` return `DateInputValidation` / `MonthInputValidation` against min/max
  bounds and `DisabledDates`. Input is bounded (64 characters scanned) and drops control and
  bidi characters.
- Experimental (`@ExperimentalOrreryApi`) Compose date and month input fields (#198):
  `OrreryOutlinedDateField` / `OrreryDateField` with `OrreryDateFieldState` and
  `OrreryOutlinedMonthField` / `OrreryMonthField` with `OrreryMonthFieldState`, remembered
  saveably via `rememberOrreryDateFieldState` / `rememberOrreryMonthFieldState`. They take
  digits only in the locale's numeric order (`MM/DD/YYYY`, `DD.MM.YYYY`, `YYYY/MM/DD`, ...),
  insert separators by themselves, reorder a pasted ISO date, validate against min/max and
  `DisabledDates`, and show an unfinished date as an error on Enter or focus loss. A locale
  change rewrites a complete date in the new order and never transposes partial digits. A
  48 dp calendar button opens `OrreryDatePickerDialog` / `OrreryMonthPickerDialog`
  (`onPickerClick` replaces it). Screen readers get the full date as state description and the
  error message via `error()`. `DateMaskVisualTransformation`, `DateFieldDefaults`,
  `DateFieldStrings` and `MonthFieldStrings` support custom fields. New strings in all six
  locales.
- Experimental (`@ExperimentalOrreryApi`) date and month input fields for XML layouts in
  `orrery-views` (#198): `OrreryDateInputView` and `OrreryMonthInputView` wrap the Compose
  fields and take their colours from the context's theme like `OrreryCalendarView`. XML
  attributes `orreryLabel`, `orreryPattern`, `orreryMinDate` / `orreryMaxDate` (strict ISO
  `yyyy-MM-dd`), `orreryMinMonth` / `orreryMaxMonth` (`yyyy-MM`), `orreryShowPickerButton`,
  `orreryFieldStyle` (`outlined`, `filled`), `orreryInputEnabled` and `orreryImeAction`
  (`done`, `next`, `unspecified`); a malformed value fails inflation naming the attribute.
  Java-friendly `fun interface` listeners for value changes, the picker button and the IME
  action, `(year, month, dayOfMonth)` / `(year, month)` overloads, and `openPicker()` /
  `dismissPicker()` for the built-in picker dialog. With an `android:id` the typed digits and
  an open picker survive configuration changes (after a locale change a complete date is
  rewritten in the new format, never transposed); a corrupt saved state restores an empty
  field. `orreryMinDate` and `orreryMaxDate` are now declared once at the top level of
  `attrs.xml` and shared with `OrreryCalendarView` (no change for layouts).
- Input fields guide ([docs/guide/input-fields.md](docs/guide/input-fields.md)) and sample
  screens (#198): an Inputs tab with the four Compose fields, and an XML screen with
  `OrreryDateInputView` / `OrreryMonthInputView`, opened from the Views (XML) screen.
- New module `me.kozakov.orrery:orrery-views` (Android only, #141): `OrreryCalendarView`, the
  month calendar as an Android View for XML layouts, built on `orrery-compose`. It is
  configured with `orrery*` XML attributes (strict ISO `yyyy-MM-dd` dates) or Kotlin/Java
  properties, offers single, range, multi, week and month selection, Java-friendly listeners
  and `(year, month, dayOfMonth)` overloads, and keeps its selection and visible month across
  configuration changes. Like `orrery-compose` it needs `minSdk` 24 and `compileSdk` 37.1;
  on API 24 and 25 enable core library desugaring (kotlinx-datetime). The header has a Today
  button, on by default and configurable via `showTodayButton` / `app:orreryShowTodayButton`;
  it shows while another month is visible and today is within the date range. The view hosts
  Compose, so a View-only app that adds it also pulls in the Compose runtime (ADR 0010).
- `OrreryCalendarView` takes its colours from the context's theme: every Material Components
  colour attribute the theme or a `ThemeOverlay` sets (`colorPrimary`, `colorSurface`,
  `colorOnSurface` and the other Material 3 roles) replaces that role of the Material 3
  baseline, which follows the theme's `isLightTheme` or else night mode. No Material
  Components dependency is needed; a Material Components 2 or AppCompat theme changes only the
  roles it defines. The theme is read again only on a configuration change. The library ships
  a `res/raw` keep file so resource shrinking keeps these attributes and their names (#141).
- `DayMark` and `OrreryCalendarView.marks` / `clearMarks()`, the counterpart of CalendarView's
  scheme dates: a coloured dot per mark and an optional short label, announced by TalkBack.
  Colours are drawn as given, except on a selected day's filled circle; colour-only marks are announced only as "N events", so give
  meaningful marks a label. Labels are ellipsized when they do not fit, e.g. at 200% font on a
  narrow screen (#178). `marks` returns an unmodifiable copy and rejects null elements (#141).
- D-pad Up and Down on the first or last row of `OrreryCalendarView` move focus to the
  neighbouring control (the header buttons or the next view) instead of paging to another
  month, so the grid is no focus trap. With nothing focusable below, Down on the last row still
  pages, as do Left/Right at the ends of a row, PageUp/PageDown and Shift+arrows (#141).
- [Migrating from CalendarView to orrery-views](docs/migration/from-calendarview-views.md):
  CalendarView's XML attributes, listeners and methods mapped to `OrreryCalendarView`
  (checked against CalendarView 3.7.1), behaviour differences, the release-APK footprint and
  troubleshooting. The sample app has a "Views (XML)" screen in Kotlin and in Java with a
  Material 3 XML theme (#141).
- Sample: a Zoom tab in the Android sample and the web demo shows the year ↔ month zoom, with a
  visible "Year" back control; the `:baselineprofile` module adds the zoom to the baseline
  profile journeys and a `YearMonthZoomBenchmark` macrobenchmark (`FrameTimingMetric`),
  run by hand on a device and not in CI (#142).
- Sample: a minimal iOS sample app ([`iosApp/`](iosApp/README.md)) shows the same Zoom screen as
  the Android sample, from the new multiplatform `:sample-shared` module that both apps use;
  CI builds it for the iOS simulator with `xcodebuild` (#185).
- Sample: the Almanac style studio adds a Galaxy style (planet-coloured day markers, WCAG AA
  contrast in light and dark) and a Full-screen colourful style, with screenshot tests in
  light, dark and at a large font scale (#143).
- Docs: new guide [Year ↔ month zoom](docs/guide/year-month-zoom.md), KDoc examples for the new
  API, and the experimental #142 API listed in [`docs/API-STABILITY.md`](docs/API-STABILITY.md) (#142).
- Demo: the [web demo](https://koza4e4ok.github.io/Orrery/demo/) gets an Inputs tab with the
  experimental date and month fields (bounds, disabled dates, an external error, a custom picker,
  hoisted state; #198), and its Almanac tab gets the Galaxy and Full-screen colourful styles
  from the Android sample (#143).

### Changed

- The input mode of `OrreryDatePickerDialog` and `OrreryDateRangePickerDialog` now uses the
  masked date input of the new fields: separators appear as you type, letters are ignored, a
  pasted ISO date is reordered, and an unfinished date shows its error on Enter or focus loss
  instead of while typing (#198).

- Demo: on a large screen the [web demo](https://koza4e4ok.github.io/Orrery/demo/) shows at a
  phone's size (412 × 915) in a device frame instead of filling the browser window; on a phone
  it is still full screen. New tabs show more of the library: Trips (`VerticalCalendar` with
  sticky month headers, range / week / month stays and stay rules), Pickers (the date, range,
  date-time and month picker dialogs), Habits (progress rings, `HeatmapCalendar` and
  `HeatmapMonth`) and Almanac (`orrery-lunar` and `orrery-calendars` day labels, every selection
  mode and a `MonthYearPicker` jump). The tabs moved from the bottom bar to a scrollable tab row.
- Build: Kotlin 2.5.0 and Compose Multiplatform 1.13.0 (material3 1.13.0) (#187).
- ABI: Kotlin 2.5 no longer generates the `ComposableSingletons$CalendarsKt`,
  `ComposableSingletons$CollapsibleCalendarScaffoldKt`, `ComposableSingletons$HeatmapCalendarKt`
  and `ComposableSingletons$YearCalendarKt` classes of `orrery-compose` on Android and desktop.
  They are compiler-generated holders of default lambdas that no user code references; a
  recompile needs no change. Listed as row B-047 of the
  [API audit ledger](docs/api-audit-1.0.md) (#187).
- Widget: on iOS and desktop, a process that renders snapshots headless, with no Compose
  window, view controller or `ImageComposeScene` (an iOS widget extension, a headless desktop
  job), must now initialize the Compose Skiko backend before calling `renderCalendarSnapshot`
  or creating its `FontFamily.Resolver`: Compose Multiplatform 1.13 no longer sets it up on
  first use. See [Widgets and snapshots](docs/guide/widgets-and-snapshots.md#headless-on-ios-and-desktop-initialize-the-compose-backend)
  for the snippet (#187).

### Fixed

- `orrery-compose`: the month grid fits a narrow window at a large font scale (#178). The
  weekday header of `CalendarDefaults.WeekHeader` stays on one line and switches the whole
  row to the narrow names ("M") when a short name does not fit its column; a narrow name keeps
  the full weekday name in its semantics. A `DefaultDay` label that cannot show at least
  three characters (two CJK ideographs) and an ellipsis is hidden instead of clipped to "P…"; its colour dot or
  other decorators stay, and the day's description still includes the label for screen
  readers. Normal widths and font scales render as before.

### Experimental

- Compose: year ↔ month zoom (#142). `YearMonthTransitionHost` shows a `YearCalendar`
  overview and zooms a tapped month cell into your own month layer and back, with layer
  transforms only. `YearMonthTransitionState` / `rememberYearMonthTransitionState` hoist and
  save the level and month, `YearMonthLevel`, `YearMonthTransitionDefaults` hold the
  default specs, and `ReducedMotionPolicy` follows the platform's reduce-motion setting
  (override-only on desktop). All `@ExperimentalOrreryApi`; the ABI dumps are unchanged.
- Compose: `YearMonthTransitionHost` (experimental) hides the inactive layer from screen readers,
  announces the open month or year as a pane title, moves keyboard focus into the month and back
  to its cell, and closes the month on Escape and on the Android system back (#142).

## [1.0.0] - 2026-12-15

The first stable release (#89). It is `1.0.0-rc.1` unchanged: no public API, behaviour or
dependency change since the RC, which was tested from 2026-12-01 without a break. From this
release on the public API follows semantic versioning ([`docs/API-STABILITY.md`](docs/API-STABILITY.md)).
Upgrading from 0.9.x: read the [0.9 to 1.0 migration guide](docs/migration/0.9-to-1.0.md);
the full list of changes is under 1.0.0-rc.1 below.

## [1.0.0-rc.1] - 2026-11-26

The release candidate of 1.0.0 (#89). It is a deliberate, one-time break against 0.9.x:
read the [0.9 to 1.0 migration guide](docs/migration/0.9-to-1.0.md) before upgrading.
From this release on, CI compares the public ABI of every change with the last release and
fails on a removal or signature change ([`docs/API-STABILITY.md`](docs/API-STABILITY.md)). A
break found while the RC is tested needs a new RC; `1.0.0` follows after about a week of
testing without one.

### BREAKING

The 1.0 breaks are listed row by row in the API audit ledger,
[`docs/api-audit-1.0.md`](docs/api-audit-1.0.md) (#89).

**Migration guide:** [`docs/migration/0.9-to-1.0.md`](docs/migration/0.9-to-1.0.md) covers every
ledger row (who is affected, including libraries built against 0.9.x, and what to change).

- Android: apps and libraries depending on `orrery-compose` or `orrery-widget` need
  `compileSdk` 37.1 or later and `minSdk` 24 or higher (was 37 and 23), because Compose 1.13
  requires both (see Changed). Apps that must keep `minSdk 23` stay on 0.9.2.
The 1.0 API rules and the ABI gate are described in
[`docs/API-STABILITY.md`](docs/API-STABILITY.md).

- The 45 hidden binary-compatibility bridges are removed (ledger section B, B-001 to
  B-045: 38 in `orrery-compose`, 7 in `orrery-core`). They were invisible to source, so
  this is a binary-only break: an app or library compiled against 0.9.x or earlier that
  links one of the old signatures fails with `NoSuchMethodError` until it is recompiled
  against 1.0. Recompiling needs no source change. Their `*BinaryCompatTest` tests are
  removed with them.
- `CalendarDefaults.DaysOfWeekHeader` is removed (ledger row X-001), a source break:
  it was an alias of `CalendarDefaults.WeekHeader`, which takes the same parameters,
  so replace `DaysOfWeekHeader(...)` with `WeekHeader(...)`.
- The growth-prone data classes of `orrery-core` are plain classes now (ledger
  [section D](docs/api-audit-1.0.md#d-public-data-classes-8b-decision-8), tiers A and B):
  `CalendarEvent`, `DayInfo`, `SelectionMode.Single`, `Range`, `Multi`, `Week` and `Month`,
  `Selection`, `SelectionResult`, `CalendarDay`, `CalendarWeek`, `CalendarMonth`,
  `HeatmapSummary`, `EventOverlapMode.Stacked`, `PositionedEvent`, `DayScheduleLayout`,
  `AllDayBanner`, `WeekEventBanner` and `WeekBannerPackResult`. Their `componentN`
  functions are gone, so destructuring declarations such as `val (id, title) = event` stop
  compiling: read the properties by name. Constructors, named arguments and `copy(...)` keep
  the same parameters and defaults, and `equals`, `hashCode` and `toString` give the same
  results, so other call sites compile unchanged; code compiled against 0.9.x that calls a
  `componentN` function needs a rebuild. The closed value types `ByDay`, `EventSpan.AllDay`,
  `EventSpan.Timed` and `SelectionEvent.*` stay data classes.
- The growth-prone data classes of `orrery-holidays` and `orrery-lunar` are plain classes
  now (ledger [section D](docs/api-audit-1.0.md#d-public-data-classes-8b-decision-8), tier B):
  `HolidayRule`, `PublicHoliday` and `LunarDayMetadata`. Their `componentN` functions are
  gone, so destructuring declarations such as `val (date, ruleId) = holiday` stop compiling:
  read the properties by name. Constructors, named arguments and `copy(...)` keep the same
  parameters and defaults (`HolidayRule.copy` still requires `"en"` in `names`), and
  `equals`, `hashCode` and `toString` give the same results, so other call sites compile
  unchanged; code compiled against 0.9.x that calls a `componentN` function needs a rebuild.
  `LunarDate` and the `HolidayDate` rule shapes stay data classes.
- The growth-prone data classes of `orrery-compose` are plain classes now (ledger
  [section D](docs/api-audit-1.0.md#d-public-data-classes-8b-decision-8), tier B):
  `CalendarRowHeight.Fixed`, `CalendarRowHeight.FillViewport`, `TodayIndicator.Ring`,
  `VisibleMonthChange` and `VisibleWeekChange`. Their `componentN` functions are gone, so
  destructuring declarations such as `val (month, source) = change` stop compiling: read the
  properties by name. Constructors, named arguments and `copy(...)` keep the same parameters
  and defaults, and `equals`, `hashCode` and `toString` give the same results, so other call
  sites compile unchanged; code compiled against 0.9.x that calls a `componentN` function
  needs a rebuild.

### Changed

- Recurrence parsing (#89 task 7, F9): `RecurrenceRule.parse` and `parseOrNull` reject
  `RRULE` text longer than 4096 chars, and `RecurrenceRule.parseExDates` rejects `EXDATE`
  text longer than 65,536 chars, before parsing (`IllegalArgumentException`; null from
  `parseOrNull`). The KDoc of `occurrences` now warns that it returns the whole window as one list.
- Agenda day headings follow the locale's order on every platform (#136): Android now
  uses the `EEEMMMd` skeleton like iOS and Web, so Ukrainian reads "сб, 14 лист."
  instead of "сб, лист. 14", and the `CalendarSnapshot` composable prints the same
  headings as `renderCalendarSnapshot(context, …)`. Desktop (JDK 17 has no skeleton API)
  approximates the skeleton from the JDK's long date pattern without the year and era:
  the day and month order match, but punctuation and the weekday position can differ
  from Android (ja "土, 11月14日" instead of "11月14日(土)").
- Month titles of locales that write month names in lower case start with a capital
  letter ("листопад 2026" → "Листопад 2026"). On Android and Desktop,
  `YearMonth.displayName` title-cases the month and prints "<Month> <year>"; on iOS and
  Web the first character of the platform's title is title-cased, so year-first titles
  (hu "2026. november") keep their lower-case month.
- Calendar snapshots (`orrery-widget`): weekday labels are never larger than the day
  numbers, event dots keep a gap below the numbers in short widget cells, day numbers
  inside a selected range reach 4.5:1 contrast against the range band, and a title that
  does not fit shrinks (down to the text floor) before it is ellipsised, so the end of
  an agenda's date range stays visible. Snapshot goldens changed.
- `DefaultDay` keeps a gap between the day shapes of adjacent weeks (#134): everything it draws
  is inset by the new `CalendarDayShapes.verticalInset` (default `2.dp` above and below,
  also a `CalendarDefaults.dayShapes` parameter), so circles, badges and today rings no
  longer touch in short rows. The cell keeps its height and the whole cell stays
  clickable; pass `verticalInset = 0.dp` for the previous look. Screenshot goldens changed.
- The month/year title button of `CalendarNavHeader` and the Date/Time step pills of
  `OrreryDateTimePickerDialog` now have an explicit 48 dp layout target (#89): the
  clickable sits outside `minimumInteractiveComponentSize()`, so its own bounds are at
  least 48 dp (about 32 dp and 36-44 dp before). Compose already extended their hit-testing
  to 48 dp; this makes the visible layout target 48 dp too. The pills keep their visible
  size; the title's ripple now covers the 48 dp target. Signatures are unchanged.
- `DefaultDay` announces more to screen readers (#89 task 13, M1/M2): the content
  description is the full date with the weekday ("Thursday, July 9, 2026"), followed by
  the `DayInfo.label` when the cell shows it and "Events: N" for the built-in event
  decorators (`eventDots`, `eventDotsForEvents`, `spanningEventBars`, `badge`; the full
  count, not the drawn dots, and the largest one when several are set). A label hidden by
  the density (`CalendarDensity.Compact`) is not announced. The state description also says
  "Selected" and "Holiday" now, and states are joined instead of one replacing another: a
  selected today is "Selected, Today" (before, the state description hid the selection).
  Range days keep "Range start" / "Range end" / "In range" without an extra "Selected".
  Tests that matched the old date text exactly need the weekday or `substring = true`.
- Titles and pickers expose more to screen readers (#89 task 13, S1-S6). The month title of
  `CalendarNavHeader`, `CalendarDefaults.MonthTitle` (`VerticalCalendar`'s default month
  header), the dual-month header and the titles of the date, range, month and date-time
  dialogs are headings. The `CalendarNavHeader` title is a polite live region, so paging
  announces the new month (only the incoming title is in the semantics tree while the title
  animates, so the outgoing month is not read with it), and with `onTitleClick` it says
  "Expanded" or "Collapsed" from `expanded`. Callers that set `onTitleClick` should pass
  `expanded` too: it defaults to `false`, which is announced as "Collapsed" even while the
  picker is open. `OrreryDatePickerDialog` now passes `expanded` while its month/year picker is
  open, so the dropdown triangle points up then too. `MonthYearPicker` says "Current" on the
  current year, decade and month (with "Selected" first when the current month is also the
  selected one), and its drill-up buttons are announced as "Select decade" / "Select year".
  The weekday labels of `CalendarDefaults.WeekHeader` are hidden from accessibility, because
  each `DefaultDay` already says its weekday; custom day cells should include it.
  `HeatmapMonth`, which shows that header, now describes its cells with the full date
  including the weekday ("Wednesday, July 8, 2026, level 4 of 5" instead of "Jul 8, 2026,
  level 4 of 5"); tests that matched the old description need the new text. Date
  input fields report their error message as the field's error, including the range
  dialog's invalid-range error. The date/time step pills form a selectable group. New
  strings in all six languages; signatures are unchanged.
- Layouts hold up at 200 % font scale and in 320 dp windows (#89 task 13, S8). The date,
  month and date-time dialogs are at most 360 dp wide instead of exactly 360 dp, so they no
  longer overflow narrower windows. Dialog headlines and the date-time step pills that do
  not fit on one line even in their compact style now wrap instead of being ellipsized
  (the range headline at 130 % on a Pixel 5 was cut off before). The `CalendarNavHeader`
  title wraps so the dropdown triangle stays visible. `ScheduleDefaults.DayHeader` falls
  back to the narrow weekday name when the short one does not fit its column (screen
  readers still hear the weekday name). These fits are re-checked when the width or font
  scale changes. `YearCalendar` uses fewer columns (6, 4, 3, 2 or 1, so rows stay full)
  when cells would be narrower than a default mini-month needs for its day numbers. This
  applies to custom `monthContent` too, since the minimum is measured from the default
  mini-month's text. With a bounded height, a year page taller than the calendar scrolls
  vertically. Month cells are now measured with an unbounded max height, so custom content
  should not fill the maximum height. A caller's width modifier on the date, month and
  date-time dialogs is now honored (`requiredWidth` used to override it). Nothing changes
  at the default text size on a phone; signatures are unchanged.
- Heatmaps (#122): the default color scale starts level 1 at 35% of the way from
  `surfaceVariant` to `primary` (was 20%) and rises linearly to `primary`, so the
  lowest level is easier to tell apart from an empty day. Heatmap colors change
  for levels 1-4.
- `CalendarDefaults.MiniMonth` draws the whole month on one canvas with shared,
  cached text layouts instead of composing about 40 nodes per month, so
  `YearCalendar` pages compose and scroll faster. The month is now one
  accessibility node described by its month and year (with "today" and selected
  state) instead of reading every day number. Signatures are unchanged.
- Every public declaration of the six library modules has KDoc, and detekt now fails the
  build on a missing one (#149-#154).
- Build and supply chain (#89 task 7): Gradle wrapper 9.9.2 with a pinned distribution
  checksum (#156); every GitHub Action pinned to a commit SHA, least-privilege workflow
  permissions, Dependabot and `SECURITY.md` (#155). The tag publish job runs in the
  `release` environment and first runs an ABI gate against the previous release tag (#139).
- Build: Compose BOM 2026.11.01 (Compose 1.13.0, material3 1.5.0 on Android), Android
  Gradle Plugin 9.5.2 and uiautomator 2.4.1 (supersedes #164). Compose Multiplatform stays
  1.12.2.
- `compileSdk` is 37.1, because the Compose 1.13 artifacts require it: Android apps and
  libraries depending on `orrery-compose` or `orrery-widget` must now compile against
  API 37.1 or later (with AGP 9: `compileSdk { version = release(37) { minorApiLevel = 1 } }`).
- `minSdk` of `orrery-compose` and `orrery-widget` is 24 (was 23), because Compose 1.13 and
  material3 1.5 declare `minSdk 24`: apps with `minSdk 23` fail the manifest merger.
- The material3 1.5 `TimePicker` restyles the AM/PM selector, so the time step of
  `DateTimePickerDialog` looks different on Android.

### Added

- Day announcements (#89 task 13): `DefaultDay(describeDay = ...)` replaces a cell's
  content description. It receives a `DayAnnouncement` (date, states, `info`, `eventCount`
  and the default texts), so `{ it.contentDescription + ", booked" }` extends the default
  and `it.info?.label` can announce a label the density hides. The default text counts the
  events of `eventDots`, `eventDotsForEvents`, `spanningEventBars` and `badge`; `stackedBars`
  is not counted (its bars are colour markers), so announce it through `describeDay` if
  needed. `CalendarDayStrings` and
  `CalendarDefaults.dayStrings` gain `selected`, `holiday` and `events` (translated in all
  six bundled locales); the five-string constructor still compiles and uses English for
  the new three. The `DefaultDay` and `dayStrings` JVM/klib signatures change (ledger rows
  S-003, S-004): recompile. Calls that pass `onClick` positionally right after `strings`
  must name it; named and trailing-lambda calls need no source change.
- Heatmaps (#123, #124): `HeatmapDefaults.colorScale(levels, from, to)` ramps toward
  any target color (existing calls are unchanged), and the public
  `HeatmapDefaults.Levels` and `HeatmapDefaults.levelOf(value)` give the level a
  cell announces, which the default scale also uses. `HeatmapMonth` takes
  `showLegend` (default `false`) for the same legend row as `HeatmapCalendar`.
- Opt-in markers in `orrery-core` (#89): `@ExperimentalOrreryApi` (warning) for API
  without a compatibility promise and `@InternalOrreryApi` (error) for declarations
  that are public only for sibling `orrery-*` modules. Declarations marked with them are
  left out of the ABI dumps, and `@InternalOrreryApi` packages are left out of the API docs.
- Interactive `DaySchedule` / `WeekSchedule` editing (#88): `onEmptySlotLongPress`,
  `onSlotCreate`, `onEventMove` and `onEventResize` (long press to create or move on
  touch, press-and-drag with a mouse, resize handles), snapping to `snapMinutes`,
  a themeable drag ghost (`ghostContent`, `ScheduleDefaults.DragGhost`,
  `ScheduleDragPreview`, `ScheduleDragKind`), edge auto-scroll, keyboard editing
  (`Alt`+arrows, a column caret with `Enter`) and TalkBack custom actions. All
  callbacks default to `null`, so existing schedules are unchanged. An `endTime`
  that is not after `startTime` means 00:00 of the following day. The new
  `ScheduleDimensions` / `ScheduleStrings` constructor parameters have defaults
  (English for the strings), so existing constructor calls still compile; the previous
  signatures are not kept as bridges in 1.0 (see BREAKING).
- RFC 5545 recurrence in `orrery-core` (#86): `RecurrenceRule` (`FREQ` DAILY to
  YEARLY, `INTERVAL`, `COUNT`, `UNTIL`, `BYDAY` with ordinals, `BYMONTHDAY`,
  `BYMONTH`, `BYSETPOS`, `WKST`, `EXDATE`) with an RRULE/EXDATE parser and
  canonical formatter, the `recurrenceRule {}` DSL and companion factories.
  Expansion follows RFC 5545 section 3.3.10: invalid dates such as 31 February
  are skipped without consuming `COUNT` (`BYMONTHDAY=-1` is the last day of the
  month, `InvalidDatePolicy.ClampToMonthEnd` is an explicit opt-in), `COUNT` is
  counted from `DTSTART` whatever the query window, and `EXDATE` removes dates
  without refilling. Unsupported parts (`BYYEARDAY`, `BYWEEKNO`, time parts,
  `RDATE`, `EXRULE`, sub-daily frequencies) are rejected.
- `CalendarEvent.recurrence` and `CalendarEvent.instance`, `occurrencesIn` and
  `expandRecurring`; multi-day occurrences keep their duration. `eventsByDate`
  expands recurring events automatically. The previous 6-argument constructor and
  `copy` are not kept as bridges in 1.0 (see BREAKING).
- Viewport date ranges for lazy loading (#87): `CalendarState.visibleDateRange` and
  `WeekCalendarState.visibleDateRange` (the dates painted by every page that is at
  least partly on screen), plus `visibleDateRangeFlow(prefetchMonths = 1)`,
  `visibleDateRangeFlow(prefetchWeeks = 1)` and
  `CollapsibleCalendarState.visibleDateRangeFlow(calendarState, weekState, ...)`,
  which widen the range by whole months/weeks, clamp it to the configured bounds
  and only emit changes.
- Dual-month layout for `OrreryDateRangePickerDialog` (#88b, #121): the new `layoutMode`
  parameter takes a `DateRangeCalendarLayoutMode`. The default `Adaptive()` shows two
  consecutive months side by side in a centred card when the dialog window is at least
  `DatePickerDefaults.MinDualMonthWidth` (640 dp) wide, and the single column of months below
  that; it is resolved live, so rotating or resizing switches the layout. `DualMonth` always
  shows two months and `SingleMonth` is the 0.9 layout, so wide windows (tablets, desktop,
  landscape) now get the two-month card unless `SingleMonth` is passed. The Input face puts
  the two fields side by side.
- Range selection across the two months of the dual-month
  `OrreryDateRangePickerDialog` (#88b, #125): a long-press drag can start in one month
  and end in the other (in either order), and holding a drag near the left or
  right edge pages one month after a short pause, then one more every 400 ms
  while it stays there; with a mouse or stylus, hovering previews the
  range the next click would make in both months; arrow keys move between the
  two months without scrolling (`Shift+Arrow` extends the range across them)
  and page by exactly one month past either side.

### Experimental

- `orrery-widget` is published to Maven Central for the first time with this release,
  as an experimental module next to the five stable ones.
- New module `me.kozakov.orrery:orrery-widget` (#89, #130): the headless calendar
  snapshot renderer, with `CalendarSnapshotRange` (`Month`, `Week`,
  `Agenda`). Every public declaration is `@ExperimentalOrreryApi` and has no
  compatibility promise in 1.0.x. It requires exactly the same `orrery-compose`
  version (`strictly` in the Gradle metadata, `[x.y.z]` in the POM).
- `orrery-widget` snapshot model (#89, #133): `CalendarSnapshotSpec` (range, today,
  selection, day info tint, event dot counts, agenda events, first day of week, title,
  weekday and outside-day switches), `CalendarSnapshotColors` and
  `CalendarSnapshotDefaults.colors(colorScheme)` / `colors()` (the `MiniMonth` colour
  mapping), `CalendarSnapshotStyle` (text sizes, padding, corner radius, `minTextScale`)
  and `CalendarSnapshotOutput` (pixel size up to 4096 px a side and 4 194 304 px in total,
  density, font resolver, layout direction). All are plain classes with `copy`, all
  `@ExperimentalOrreryApi`. `CalendarSnapshotRange.Agenda.days` is limited to 1..366.
  The internal painter draws month, week and agenda strips; text shrinks with the cells
  down to `minTextScale` of its size at font scale 1, so a large system font never hides
  the day numbers.
- `orrery-widget` renderer (#89, #135): `renderCalendarSnapshot(spec, output, colors, style)`
  draws a snapshot into an `ImageBitmap` on `Dispatchers.Default` with software drawing
  only, on every target. On Android, `renderCalendarSnapshot(context, spec, widthPx, heightPx)`
  takes density, font scale, locale, layout direction and the 24-hour setting from the
  `Context` without keeping it, and `CalendarSnapshotDefaults.colors(context)` gives the
  dynamic colours on Android 12+ or the Material 3 light or dark scheme by night mode.
  The `CalendarSnapshot` composable shows the same pixels in the app as one accessibility
  node, and `rememberCalendarSnapshotBitmap` renders a bitmap from composition. Sizes
  outside 1..4096 px a side or above 4 194 304 px throw `IllegalArgumentException` naming
  the values. Agenda text now shrinks down to `minTextScale` of its size at font scale 1
  before rows are dropped, like the day numbers. All `@ExperimentalOrreryApi`.
- `orrery-widget` home-screen widgets (#89, #137): `calendarSnapshotDescription(context, spec)` on
  Android returns the text the `CalendarSnapshot` composable announces (month title or the
  spoken date range) in the context's locale, for the content description of a widget image.
  The sample app has a Glance month widget (2×2 and up) and agenda widget (4×2 and up) that
  render at the widget's pixel size and refresh at midnight, on clock, time zone and locale
  changes and hourly. New guide: [Widgets and snapshots](docs/guide/widgets-and-snapshots.md).
  Glance is a dependency of the sample only, never of a published module.

## [0.9.2] - 2026-11-05

### Changed

- Agenda rows, schedule tiles and schedule hour labels follow the device's
  12/24-hour setting (new `is24Hour` parameter on `AgendaDefaults.EventRow`,
  `ScheduleDefaults.HourLabel` and `ScheduleDefaults.EventTile`; the previous
  signatures stay as hidden binary-compatible bridges), and the schedule's hour
  gutter widens to fit its labels.

### Added

- `WeekCalendar` and `CollapsibleCalendarScaffold` take `showWeekNumbers` /
  `weekNumber` like `HorizontalCalendar`; the previous signatures stay as hidden
  binary-compatible bridges.

### Fixed

- `DayDecorators.progressRing` sits 3dp inside the cell, so it no longer
  overlaps the today ring.
- `DefaultDay` shows turnover days in the Full-cell range style, filled like the
  range with a thin diagonal divider (previously they were ignored).
- Schedule all-day rows take at most about a quarter of a short page, so
  landscape and split-screen windows keep a visible time grid.
- `MonthYearPicker` outlines the current year in the year grid, like the
  current month.
- `WeekEventBanners` dims a banner that lies only on out-of-month days, matching
  those days.
- Schedule tiles too narrow for their whole time range show only the start
  time instead of cutting the range off mid-way.
- `DefaultDay` keeps a 6dp band above and below a labelled day's text when it
  has decorators, so dots and bars no longer draw over the label at large font
  sizes.
- `CollapsibleCalendarScaffold` measures its rows, so a month with tall rows
  (large text, labels) is no longer clipped and the Two Weeks/Week stops show the
  right rows; `dayHeight` is now the minimum row height.
- `WeekEventBanners` lanes grow to fit one line of text, so banner titles are no
  longer clipped at large font sizes.
- `AgendaDefaults.EventRow` widens its time column to fit the time on one line
  at large font sizes, and limits titles to two lines and subtitles to one.
- Date, month and date-range picker headlines stay on one line, stepping down to
  a smaller type style at large font sizes.
- Month event banners (`packWeekEventBanners`) order same-day timed events by
  start time instead of title, with all-day events first, so the earliest
  events stay visible when a day overflows.
- Schedule event tiles and all-day chips are filled opaque, so hour grid lines
  no longer cross their text.
- Schedule tile titles show only the lines that fit the tile and fall back to
  one ellipsized line instead of breaking their first word mid-way.
- Schedule all-day chips draw an end square and flush when the event continues
  before or after the visible days, matching month-view banners.
- The schedule's top hour label slides fully into view instead of being half
  hidden under the header.
- `DefaultDay` dims an out-of-month day's secondary label and all its
  decorators (dots, badges, bars, rings) like its number; decorators draw at
  38% opacity there.
- `DayDecorators.spanningEventBars` keeps each multi-day event on one lane
  across its week row (new `firstDayOfWeek` parameter; the previous signature
  stays as a hidden binary-compatible bridge), and it and `stackedBars` no
  longer draw over a day's secondary label.
- `HeatmapCalendar` month labels no longer widen their week column, which
  caused uneven, off-by-one gaps between months.
- `OrreryDateRangePickerDialog` hides out-of-month days, so boundary weeks (and
  selected ranges) are no longer drawn under two months.
- `MonthYearPicker` switches the month grid to short names (with full-name
  accessibility labels) instead of breaking a name mid-word when the grid is
  narrow.
- The date-time picker headline stays on one line, stepping down to a smaller
  type style when the date and time don't fit side by side.
- Almanac sample: the weekday header stays aligned when week numbers are on.

## [0.9.1] - 2026-11-04

### Added

- Booking range guardrails in `orrery-core` and `orrery-compose` (#102).
  `SelectionEngine`, `CalendarSelectionState` / `rememberCalendarSelectionState`
  and `OrreryDateRangePickerState` / `rememberOrreryDateRangePickerState` take
  `disallowDisabledInRange` (default `false`), `minRangeDays` (default `1`) and
  `maxRangeDays` (default `null`), counted in inclusive days (one night is
  `minRangeDays = 2`). On the tap that would complete a `SelectionMode.Range`,
  a span across a disabled date restarts the range at the tapped date when
  `disallowDisabledInRange = true` (`Intercepted`), a span longer than
  `maxRangeDays` restarts it there too (`RangeTooLong`), and a span shorter than
  `minRangeDays` is ignored and keeps the start (`RangeTooShort`). Programmatic
  writes (`set`, picker text input) are checked against the same limits. They
  combine with `SelectionMode.Range(minDays, maxDays)`, which keeps its behavior.
  `minRangeDays < 1` or `maxRangeDays < minRangeDays` throws. The previous
  constructors and `remember*` signatures stay as hidden binary-compatible bridges.
- Relative navigation helpers in `orrery-compose` (#102):
  `CalendarState.(animate)ScrollToNextMonth()` / `(animate)ScrollToPreviousMonth()`,
  `WeekCalendarState.(animate)ScrollToNextWeek()` / `(animate)ScrollToPreviousWeek()`
  (one page of `visibleWeeksCount` weeks), and `ScheduleState.(animate)ScrollToNextPage()`
  / `(animate)ScrollToPreviousPage()` (one page of `daysPerPage` days) plus
  `animateScrollToNextDay()` / `animateScrollToPreviousDay()`. All of them clamp
  to the state's bounds.
- `ScheduleState.animateHourHeightTo(target, animationSpec)` (#101) animates the
  hour height (clamped to `minHourHeight..maxHourHeight`) and scales the vertical
  scroll so the time at the top of the grid stays in place, for toolbar zoom
  buttons and shortcuts next to pinch-to-zoom.
- `WeekCalendar(animateHeight = true)` springs the strip's height when
  `visibleWeeksCount` changes (#101), and `CalendarNavHeader(expanded = ...)`
  rotates the title's dropdown chevron while a jump picker is open.
- Weekend styling in `orrery-compose` (#103). `CalendarDefaults.WeekHeader` and
  `CalendarDefaults.DaysOfWeekHeader` take `contentColor`, `weekendDays`
  (default Saturday and Sunday) and `weekendContentColor`;
  `CalendarDayColors` / `CalendarDefaults.dayColors(...)` take
  `weekendContentColor` and `weekendDays`, which `DefaultDay` uses for weekend
  day numbers below the selected, in-range, out-date, unavailable and today
  states. The weekend color defaults to the regular content color, so nothing
  changes until you set it. The previous overloads stay as hidden bridges.
- Keyboard navigation in `VerticalCalendar` and multi-row `WeekCalendar`
  (`visibleWeeksCount` 1..4) (#103). `VerticalCalendar` gets
  `keyboardNavigation` (default `true`): arrow keys, `Home` / `End` and
  `PageUp` / `PageDown` (`Shift` for a year) work as in `HorizontalCalendar`, and
  moving past a month's first or last row scrolls the list to the target month.

### Changed

- `CollapsibleCalendarScaffold` morphs between Month, TwoWeeks and Week without
  fading the month grid, so the active week row no longer blinks at the end of a
  collapse, and drags and flings settle on a velocity-aware spring instead of a
  fixed 240 ms tween (#101).
- `DefaultDay` animates its content color and hover fill (150 ms, `snap()` when
  `animateSelection = false`); `DaySchedule` / `WeekSchedule` slide timed events
  to their new lanes when `overlapMode` changes; the date and range picker
  headlines slide up or down depending on the direction of the new date (#101).
- Full RTL mirroring (#103): under `LayoutDirection.Rtl`, `DefaultDay` mirrors
  range bands and `SplitHorizontal` / `SplitDiagonal` check-in / check-out
  halves, the schedule grid draws its day dividers next to the hour gutter on the
  right, and `Left` / `Right` arrow keys move one day forward / back to follow
  the mirrored grid.
- `:sample`: Trips adds a "Stay rules" chip (1–13 nights, no stay across a
  booked night) and tints Friday and Saturday nights; Agenda's Day and Week grids
  get page chevrons and an animated Zoom chip; Habits pages the two-week strip
  with chevrons; the Almanac style studio uses the month step helpers and adds an
  RTL preview.

## [0.9.0] - 2026-10-30

### Added

- Hospitality / booking range endpoints in `orrery-compose` (#83).
  `CalendarDayShapes.rangeEndpointStyle` takes a `RangeEndpointStyle`:
  `FullCell` (the default, unchanged rendering), `SplitHorizontal` (the range
  start fills the PM half facing the next day, the range end the AM half facing
  the previous day) or `SplitDiagonal` (bottom-right / top-left triangles), in
  `inRangeContainerColor` so a stay reads as one band; halves mirror in RTL.
  `CalendarDefaults.hospitalityStyle(...)` is a preset (`SplitDiagonal` by
  default). A new `DefaultDay(day, style, turnoverDates, ...)` overload draws
  both halves with a 2.dp gap on turnover days (check-out AM + check-in PM in
  one cell) and takes `calendarState` / `outDateClickPolicy`.
- `OutDateClickPolicy` (`Ignore`, `SelectOnly`, `SelectAndScrollToMonth`) and
  `CalendarSelectionState.onDayClick(day, calendarState, outDateClickPolicy,
coroutineScope)`: taps on in-dates / out-dates can be ignored, only select, or
  select and animate the calendar to the date's month (#83).
- `SelectionMode.Single(allowClear)` in `orrery-core` (#83). `allowClear = true`
  lets a tap on the selected day clear the selection; the default `false` keeps
  the 0.8.0 behavior, where the selected day stays selected. The 2-argument
  constructor and `copy` stay as hidden binary-compatibility bridges.
- Two-week (`visibleWeeksCount = 1..4`) mode, `visibleDaysOfWeek` work-week
  filter and `CalendarRowHeight` (`WrapContent`, `Fixed`, `FillViewport`) (#82).
  `orrery-core` adds `daysOfWeek(firstDayOfWeek, visibleDaysOfWeek)`,
  `monthGrid(..., visibleDaysOfWeek)` (dropping week rows that have zero
  in-month days after filtering unless `OutDateStyle.EndOfGrid`),
  `weekGrid(..., visibleDaysOfWeek)`, `multiWeekGrid(anchor, weeksCount, ...)`
  and multi-week `CalendarPages` helpers. `orrery-compose` adds additive
  overloads on `rememberWeekCalendarState`, `WeekCalendar`,
  `rememberCalendarState`, `HorizontalCalendar` and `VerticalCalendar`, plus
  `CalendarDefaults.DaysOfWeekHeader` and `WeekCalendarState.visiblePages()`.
- Schedule view power features (#85). `orrery-core`: `EventOverlapMode`
  (`SideBySide`, `Stacked(laneIndentFraction = 0.15f)`), a
  `layoutDaySchedule(date, events, minDurationMinutes, minHour, maxHour,
overlapMode)` overload that clips timed events to the visible
  `minHour:00..maxHour:00` window and can cascade overlapping events, and
  `packAllDayBanners` / `AllDayBanner` to lay out multi-day all-day events
  across day columns. `orrery-compose`: `ScheduleState.minHour` /
  `maxHour` (new `rememberScheduleState(..., minHour, maxHour)` overload),
  `ScheduleState.scrollToHour` / `animateScrollToHour` /
  `scrollToCurrentTime`, and `DaySchedule` / `WeekSchedule` overloads with
  an `overlapMode` parameter. Existing signatures are unchanged.
- Direct drag and a Month / TwoWeeks / Week morph on `CollapsibleCalendarScaffold`
  in `orrery-compose` (#84). A new overload adds `enableDirectDrag` (default
  `true`: vertical drags on the week header and calendar grid collapse and
  expand it even when `content` does not scroll) and an optional `dragHandle`
  slot, with `CalendarDefaults.CollapsibleDragHandle()` as a Material 3 grab bar;
  the existing signature also gets direct drag. `CollapsibleCalendarAnchor`
  (`Week` 0f, `TwoWeeks` 0.35f, `Month` 1f) names the snap stops,
  `rememberCollapsibleCalendarState(initialAnchor, enableTwoWeekStop)` and
  `rememberCollapsibleCalendarState(initialExpanded, enableTwoWeekStop)` turn on
  the two-row stop, and `CollapsibleCalendarState` gains `currentAnchor`,
  `enableTwoWeekStop` and `animateTo(anchor)`. Releases settle on the next stop
  in the fling direction or the nearest one. The collapsing grid keeps the week
  strip's row in view, and the scaffold keeps `weekState` and `calendarState`
  in sync, so paging weeks while collapsed moves the month along.
- `ScrollSource` (`Initial`, `UserDrag`, `Programmatic`) and
  `lastScrollSource` on `CalendarState`, `WeekCalendarState` and
  `YearCalendarState`, plus `CalendarState.visibleMonthChanges()` and
  `WeekCalendarState.visibleWeekChanges()` flows emitting `VisibleMonthChange` /
  `VisibleWeekChange` with the source of each change (#84).
- Multi-day event title banners (#81). `packWeekEventBanners(weekDates, events,
maxVisibleLanes = 3)` in `orrery-core` packs the events overlapping a week row
  into greedy lanes (earlier start, then longer span, then title, then id) and
  returns `WeekBannerPackResult`: one `WeekEventBanner` per visible event (start
  / end column, lane, `continuesFromPreviousWeek` / `continuesIntoNextWeek`)
  plus per-column `overflowCountByColumn`. `WeekEventBanners` in
  `orrery-compose` draws them as single-line, ellipsized title pills in the
  event's `colorArgb` (or `primaryContainer`) with a readable text color, cut
  flat where an event continues into the previous or next week, and a
  clickable `+N` indicator per overflowing column (`overflowLabel` customizes
  the text). A `WeekEventBanners(week, events, ...)` overload packs for you.
- `weekOverlay` and `weekFooter` slots on `HorizontalCalendar`,
  `VerticalCalendar` and `WeekCalendar`, and a `monthFooter` slot on
  `HorizontalCalendar` and `VerticalCalendar` (#81). They come as new
  overloads; the existing signatures are unchanged. Long-press drag selection
  keeps hitting the right day when overlays or footers make week rows uneven.

### Changed

- The `DaySchedule` / `WeekSchedule` all-day header shows each multi-day
  all-day event as one banner spanning the days it covers on the page instead
  of a separate chip per day; the "+N" overflow now counts hidden banners per
  column (#85).

## [0.8.0] - 2026-10-28

### Added

- `CalendarDensity` (`Compact` 36.dp, `Comfortable` 48.dp, `Expanded` 56.dp
  min cell height; `Compact` hides secondary labels) and `CalendarStyle`
  (colors, shapes, density, cell border and selected elevation) in
  `orrery-compose` (#66). `CalendarDefaults.style(...)` builds the default
  Material 3 circle style, and `CalendarDefaults.roundedSquareStyle(...)`,
  `CalendarDefaults.segmentedRangeStyle(...)` and
  `CalendarDefaults.borderedCardStyle(...)` are curated presets (rounded-square
  cells with a continuous band, per-day rounded range segments, and
  `outlineVariant`-bordered Expanded cards with a 2.dp selected elevation). A new
  `DefaultDay(day, style, ...)` overload applies a `CalendarStyle`; the
  existing `DefaultDay` signature is unchanged.
- `DayDecorators.spanningEventBars`, `DayDecorators.stackedBars`, and
  `DayDecorators.rangePreview` in `orrery-compose`, plus a redesigned universal
  `:sample` showcase app with `SampleHeroHeader`, in-place `YearCalendar`
  overview jump, live-switchable visual theme presets (_M3 Default_, _Meizu
  Badges_, _Colorful Glow_, _Solar Progress_, _Stacked & Spanning_, _Rounded &
  Card_), and a dynamic controls bottom sheet (#67).
- Visible keyboard / D-pad focus rings and pointer hover states (#61).
  `DefaultDay` draws a ring of `CalendarDayShapes.focusedBorderWidth` (default
  `2.dp`) in `CalendarDayColors.focusedBorderColor` (default
  `todayIndicatorColor`) around the day shape while focused (with a 1.dp contrasting inner halo on
  selected days), unclipped by the cell, and fills available, unselected days with
  `CalendarDayColors.hoverContainerColor` (default `contentColor` at 8% alpha)
  while hovered on Desktop and Web. `CalendarDefaults.dayColors(...)` and
  `CalendarDefaults.dayShapes(...)` take the matching parameters; the previous
  constructors and overloads stay as hidden binary-compatible bridges.
  Interactive `HeatmapCalendar` cells (with `onDayClick`) draw a 2.dp
  `onSurface` ring just outside the focused tile, and `YearCalendar`
  mini-month cells a 2.dp `primary` ring inside the focused cell.
- Full keyboard navigation in `HorizontalCalendar` and `WeekCalendar` (#62).
  `Up` / `Down` on the top / bottom row page to the previous / next month
  (week in `WeekCalendar`) and focus the date 7 days earlier / later;
  `PageUp` / `PageDown` jump one month (one year with `Shift`) and focus the
  same day, clamped to the month's length; `Home` / `End` focus the first /
  last day of the week row. With a `SelectionMode.Range` `dragSelection`,
  `Shift` + arrow keys move focus and extend the range from its fixed end to
  the newly focused day, validated like a drag (min / max length, disabled
  days, bounds).
- Picker dialogs place initial focus (#62): `OrreryDatePickerDialog`,
  `OrreryDateTimePickerDialog` and `OrreryDateRangePickerDialog` focus the
  date (or start-date) text field when opened in or switched to input mode,
  and, in keyboard input mode, the selected (or today's) day cell of the
  visible month in calendar mode.
- `Escape` / Back in `MonthYearPicker` and `OrreryMonthPickerDialog` drills up
  from a year's month grid or from the decade grid to the year grid before
  the host dialog dismisses (#62).
- Clickable event items in `DaySchedule` / `WeekSchedule`
  (`ScheduleDefaults.EventTile`, `ScheduleDefaults.AllDayEventChip`) and
  `Agenda` (`AgendaDefaults.EventRow`) draw a 2.dp `onSurface` focus ring
  inside the item when keyboard-focused (#62).
- `CalendarNavHeader` "Today" action (#64): with `showTodayButton = true` a
  compact, localized (`todayLabel`, EN/DE/ES/JA/UK/ZH-CN) text button appears
  after the next-month chevron while the visible month differs from `today`
  (default `currentYearMonth()`) and `today` lies within the state's month range;
  clicking it animates back to `today`. The previous overload stays as a hidden
  binary-compatible bridge.
- Richer `CalendarDefaults.MiniMonth` in `YearCalendar` (#64): `today` is drawn
  on a filled `primary` circle with `onPrimary` text, the new optional
  `selection: Selection?` shows selected dates and ranges on a subtle
  `primaryContainer` pill, and day numbers whose optional
  `dayInfo: ((LocalDate) -> DayInfo?)?` reports `isHoliday` use the `primary`
  color. The previous overload stays as a hidden binary-compatible bridge.

### Changed

- `DefaultDay` keeps the secondary `DayInfo.label` on one centered line with
  2 dp side padding and an ellipsis, so long holiday or calendar names ("Day of
  Defenders and Defendresses of Ukraine") no longer wrap or shift the day
  number (#63).
- `DefaultDay` fades each half of the range connector band on its own, so
  range start and end connectors now fade in and out like in-range days when a
  range is completed, changed or cleared, instead of appearing or vanishing at
  once (#63).
- In `DefaultDay`, `DayDecorators.eventDots` draw in the selected content color
  on selected days (a new `eventDots(selectedColor, ...)` overload picks the
  color) and sit closer
  to the bottom edge on days with a secondary label; `DayDecorators.badge` gets
  a 1 dp outline on selected days (new `selectedOutlineColor` parameter, default
  the selected content color) so it stays distinct from the selection fill. The
  previous overloads stay for binary compatibility (#63).
- `OrreryDatePickerDialog`, `OrreryDateTimePickerDialog` and
  `OrreryMonthPickerDialog` scroll their body on short windows (for example a
  420 dp tall landscape phone), and `OrreryDateRangePickerDialog` fits its
  calendar or scrolling text-input pane into the height left under the top bar,
  so the confirm and dismiss buttons are never pushed out of the dialog (#65).
- `OrreryDateTimePickerDialog` slides and fades between the Date and Time steps
  and puts the active step's headline part (date or time) on a
  `secondaryContainer` pill with `onSecondaryContainer` text; both parts are
  selectable tabs for accessibility services (#65).
- `DaySchedule` / `WeekSchedule` default event tiles and all-day chips with a
  custom `CalendarEvent.colorArgb` pick `onSurface` or `inverseOnSurface`
  text, whichever contrasts more with the tinted background, so pale or very
  bright event colors stay legible in light and dark themes (#65).

## [0.7.0] - 2026-10-28

### Added

- New `orrery-calendars` module: Hijri (`HijriVariant.UmmAlQura` for
  1300–1600 AH, `HijriVariant.Tabular` unbounded) and Persian (Jalali,
  -61–3177 AP) conversions with `HijriDayInfoProvider` and
  `PersianDayInfoProvider` (English, Arabic and Persian strings). Checked for
  every day against java.time `HijrahDate` and ICU4J (#23).
- New `orrery-holidays` module: a rule engine (`HolidayRule`, `HolidayDate`,
  `Observance`, `HolidayCalendar`), built-in calendars for US, GB, DE and UA in
  `PublicHolidays`, and `PublicHolidayDayInfoProvider`. Checked against
  python-holidays for 2000–2050 (UA 2000–2021) (#23).

- `OrreryDateTimePickerDialog`: a date, then a time of day, in one dialog. The
  Date step is the `OrreryDatePickerDialog` body (calendar or text input,
  unchanged); **Next** opens a Material 3 `TimePicker` dial with a toggle to
  `TimeInput`. Adds `DateTimePickerStep`, `OrreryDateTimePickerState` /
  `rememberOrreryDateTimePickerState(initialDateTime, bounds, disabled, is24Hour)`
  (the result is a `LocalDateTime`; bounds and disabled dates apply to the date)
  and `DateTimePickerStrings` / `DatePickerDefaults.dateTimeStrings()` in the six
  bundled languages; the dialog's `dateStrings: DatePickerStrings` parameter
  (default `DatePickerDefaults.strings()`) localizes the date step. `is24Hour`
  defaults to the "Use 24-hour format" setting on Android and to the locale's
  clock on Desktop, iOS and Web; it and `initialDateTime` are read once. The
  headline time uses the locale's format and AM/PM text ("2:05 PM", "下午2:05").
  Consumers need no Material 3 experimental opt-in (#24).

- `OrreryMonthPickerDialog` for picking a month and year without a day (for
  example a card expiry date), with `OrreryMonthPickerState` /
  `rememberOrreryMonthPickerState(initialSelectedMonth, range)`,
  `DatePickerDefaults.monthRange()` (current year ±100) and
  `MonthPickerStrings` / `DatePickerDefaults.monthPickerStrings()` in the six
  bundled languages. It opens on the month grid of the selected (or current)
  year and reuses `MonthYearPicker`'s year and decade grids, whose look and
  behavior are unchanged (#24).

- Preset chips in `OrreryDateRangePickerDialog`: the new `presets` parameter
  (default empty, so the dialog looks the same) shows a scrollable row of
  `DateRangePreset(label, range)` chips in calendar mode; tapping one selects
  its range through the selection engine and scrolls to it.
  `DatePickerDefaults.rangePresets(today, firstDayOfWeek)` builds "Last 7
  days", "Last 30 days", "This week" and "This month" from `SelectionPresets`,
  with labels in the six bundled languages (#24).

- `SelectionMode.Week(firstDayOfWeek, allowClear)` and
  `SelectionMode.Month(allowClear)`: a tap selects the whole week or month
  containing the day as a range, so range rendering and TalkBack range states
  apply unchanged. The period is clamped to the selection bounds, rejected with
  `SelectionEvent.Intercepted` when any day in it is disabled, and cleared by
  tapping inside it. Calendars skip long-press drag-to-select in these modes
  (#25). `firstDayOfWeek` defaults to null, which
  `rememberCalendarSelectionState` resolves to the locale's first day of week
  (the calendar's default) and a bare `SelectionEngine` to Monday.
  Programmatic writes (`set`, `SelectionEngine.replace`, `initialSelection`)
  are snapped to the whole week or month containing `rangeStart`.

### Changed

- Build: Kotlin 2.4.21, Android Gradle Plugin 9.4.1, Compose BOM 2026.09.00,
  Compose Multiplatform 1.12.2, detekt 2.0.0-alpha.6, Roborazzi 1.77.0 and
  Robolectric 4.17 (#35).
- `compileSdk` is 37, because the Compose 1.12 artifacts require it; apps
  depending on `orrery-compose` must also compile against API 37. `minSdk`
  stays 23.

## [0.6.0] - 2026-10-27

### Added

- `orrery-compose` targets iOS (`iosArm64`, `iosSimulatorArm64`) and Web
  (`wasmJs`) through Compose Multiplatform, next to Android and Desktop (#20).
  There is no `iosX64` (Intel simulator) variant: Compose Multiplatform 1.11
  does not publish one. `orrery-core` and `orrery-lunar` keep `iosX64`. Month and weekday names, date headlines and the date input
  pattern come from `NSDateFormatter` on iOS and `Intl.DateTimeFormat` on the
  Web; built-in strings use the same six bundled translations as Desktop.
  The Android and Desktop APIs are unchanged.

- `CalendarEvent` and `EventSpan` (`AllDay`, `Timed`) in `orrery-core` with
  `occursOn` and `eventsByDate` range indexing, plus `Agenda`, `AgendaState` /
  `rememberAgendaState`, `AgendaDefaults` / `AgendaStrings`, and
  `DayDecorators.eventDotsForEvents` in `orrery-compose` (#22).
- `DaySchedule` and `WeekSchedule` 24-hour time-grid views in `orrery-compose`
  with `ScheduleState` / `rememberScheduleState` (paged dates, shared vertical
  scroll, `scrollToTime`, pinch-to-zoom `hourHeight`) and `ScheduleDefaults`
  (`ScheduleColors`, `ScheduleDimensions`, `ScheduleStrings` and default day
  header, all-day chip, hour label, now line and event tile). Overlap packing
  lives in `orrery-core` as `layoutDaySchedule`, `DayScheduleLayout` and
  `PositionedEvent`. Adds the localized `orrery_schedule_now` string (#21).
- Richer `DayInfo` and provider composition (#19): `DayInfo` adds `priority: Int`
  (with standard tiers in `DayInfoPriority`), `colorArgb: Long?` and
  `payload: Any?` (extracted via `info.payloadAs<T>()`), while preserving
  binary compatibility with 0.5.x callers. `DayInfoProvider.plus` (`a + b`)
  combines two providers by priority, merging `isHoliday` and deduplicating
  `tags`. `LunarDayInfoProvider` populates `priority` and attaches a
  `LunarDayMetadata` payload. `DefaultDay` tints holiday labels with
  `CalendarDayColors.holidayLabelColor` and honors `DayInfo.colorArgb`.
- `orrery-compose` ships a baseline profile, generated from the sample's
  `HorizontalCalendar` and `VerticalCalendar` scroll journeys, so its calendar
  code (and the `orrery-core` code it calls) is compiled ahead of time in apps
  instead of being interpreted and JIT-compiled on first use (#17).
- Localized built-in strings: date picker dialogs, `CalendarNavHeader`
  chevron descriptions, heatmap legend/summary/day descriptions and the
  `MonthYearPicker` decade labels now resolve from Android string resources.
  Ships English, Ukrainian, German, Spanish, Simplified Chinese (zh-CN) and
  Japanese; other locales fall back to English. Every string can still be
  overridden (#15).
- `DefaultDay` reports range start, range end, in range, today and
  unavailable as its accessibility state description, so TalkBack announces
  them after the date (e.g. "July 9, 2026, Range start, Today"). The strings
  come from the new `CalendarDayStrings` / `CalendarDefaults.dayStrings()`,
  are localized like the other built-in strings, and can be overridden through
  `DefaultDay`'s new `strings` parameter (#16).

### Changed

- **Breaking:** `CalendarDayColors` gained a `holidayLabelColor` constructor
  parameter (#19), and `CalendarDefaults.dayColors()` a matching parameter.
  Source using defaults still compiles, but the change is binary-incompatible:
  code compiled against 0.5.x that calls either one must be recompiled
  (#45).
- `DayInfoProvider.plus` falls back to the lower-priority entry's `label` when
  the higher-priority entry has none, so a label-less holiday no longer hides
  e.g. the lunar date label (#45).
- **Breaking:** `DatePickerDefaults.strings()` and `HeatmapDefaults.strings()`
  are now `@Composable` (they read the current locale's resources), so they
  must be called from composition. Calls from non-composable code no longer
  compile, and code compiled against the previous signature must be
  recompiled (#15).
- Interactive elements now report `Role.Button` to accessibility services, so
  TalkBack announces them as buttons: day cells in `DefaultDay`, clickable
  days in `HeatmapCalendar` and `HeatmapMonth`, months in `YearCalendar`,
  and the clickable title of `CalendarNavHeader` (#4, #6).
- Date picker text input opens the numeric keyboard. In
  `OrreryDateRangePickerDialog` the IME action moves from the start date to
  the end date field (`Next`), then `Done` (#2).
- Faster date iteration: `SelectionEngine`, `CalendarSelectionState`,
  `heatmapSummary()`, `HeatmapCalendar`, `monthGrid` and `weekGrid` walk
  dates by epoch day instead of repeated `LocalDate.plus(1, DAY)`
  (#1, #3, #5, #9).

## [0.5.0] - 2026-07-18

### Added

- Unbounded (infinite) scrolling for `CalendarState` and `WeekCalendarState`:
  bounds are now nullable and default to null (open); one-sided ranges
  supported. Far `animateScrollTo*` jumps teleport near the target before
  animating.

### Changed

- **Breaking:** `CalendarState.startMonth`/`endMonth` and
  `WeekCalendarState.startDate`/`endDate` are now nullable;
  `rememberWeekCalendarState`'s `startDate`/`endDate` parameters are now
  optional. The default calendar range changes from 1971–2055 to unbounded.

## [0.4.0] - 2026-07-18

### Added

- `HeatmapCalendar`: GitHub-style contribution graph — week columns over an
  arbitrary date range with month labels, weekday labels, legend, and a
  summary slot, backed by `rememberHeatmapCalendarState`.
- `HeatmapMonth`: static month grid of heat tiles for dashboards.
- `heatmapSummary()` (orrery-core): pure active-days/streak aggregation.
- `HeatmapStrings` / `HeatmapDefaults`: quantized color scale, legend and
  accessibility strings — all overridable for localization.

## [0.3.0] - 2026-07-18

### Added

- `OrreryDatePickerDialog`: Material-3-shaped single-date picker dialog
  (slot-based confirm/dismiss buttons) with calendar and locale-aware
  text-input modes, backed by `rememberOrreryDatePickerState`.
- `OrreryDateRangePickerDialog`: full-screen range picker with drag
  selection, sticky month headers, and dual text-input fields, backed by
  `rememberOrreryDateRangePickerState`.
- `DatePickerStrings` / `DatePickerDefaults.strings()`: every built-in
  string is an overridable parameter (English defaults).

## [0.2.0] - 2026-07-17

> Never tagged or published to Maven Central. These changes first shipped in
> 0.3.0, which was the next published release.

### Added

- `SelectionPresets.lastNDays`, `SelectionPresets.thisQuarter`, and
  `SelectionPresets.workweek`.
- `CalendarState.animateScrollToDate(date)`, the animated counterpart of
  `scrollToDate`.
- Segmented in-range style: a non-rectangular `CalendarDayShapes.inRangeShape`
  now draws a centered per-day fill instead of the connector band (the
  parameter previously had no effect).
- `DefaultDay(selectedElevation = ...)`: draws a shadow under the selected
  day's fill.
- `weekNumber` slot on `HorizontalCalendar` and `VerticalCalendar` for custom
  week-number content; `showWeekNumbers` still gates visibility.
- `MonthYearPicker`: decade level — tap the year grid's title to jump by
  decade.

### Fixed

- Day-cell ripple is clipped to `CalendarDayShapes.dayShape` instead of
  covering the whole rectangular cell.

## [0.1.0] - 2026-07-13

### Added

- `DisabledDates` (orrery-core): declarative unavailable dates — explicit
  dates, inclusive ranges, days of week, exclusive before/after bounds, and
  predicate escape hatches — honored by selection, drag-select, and rendered
  automatically by `DefaultDay`.
- `CalendarDayShapes` + `CalendarDefaults.dayShapes()`: configurable day cell,
  selection and in-range shapes, plus `TodayIndicator` styles (`Ring`,
  `FilledCircle`, `Underline`, `None`).
- `CalendarDayColors.unavailableContainerColor`.
- `DayDecorator` + `DayDecorators`: stackable DrawScope day decorations with
  `Behind`/`Over` layers and prebuilt factories — `eventDots`, `progressRing`,
  `progressBar`, `strikethrough` (over the day number), `underline`, and a
  GitHub-style `heatmap`.
- `CalendarNavHeader`: previous/next month buttons around an animated title;
  the title becomes clickable with a dropdown affordance via `onTitleClick`.
- `MonthYearPicker`: two-level year → month jump picker, range-aware.
- `CalendarState.animateScrollToToday()`.
- The in-range band now animates in when a range completes (driven by the
  existing `animateSelection` flag).
- Haptic feedback on day click, drag-select start, and drag boundary changes
  (`hapticsEnabled` on `DefaultDay`, `HorizontalCalendar`, `VerticalCalendar`).
- Keyboard/D-pad navigation: arrow keys move between days natively, wrap at
  row edges, and page the calendar when crossing into another month's grid
  (`keyboardNavigation` on `HorizontalCalendar` and `WeekCalendar`).
- Flow observation extensions: `CalendarState.visibleMonths()`,
  `WeekCalendarState.visibleWeeks()`, `CalendarSelectionState.selectionChanges()`.
- `SelectionPresets` (`nextDays`, `thisWeek`, `thisMonth`, `nextWeekend`) and
  `CalendarSelectionState.set(selection)` — programmatic selection validated
  like clicks (mode, bounds, disabled dates).
- `DayDecorators.badge`: count bubble at the cell's top-end (RTL-aware) with a
  `maxCount` cap rendering `"9+"`.
- `rememberAnimatedDayValues`: eases per-day decorator data (progress rings,
  heatmaps) toward new targets.
- Sample rework: four product-style screens (Agenda, Trips, Habits, Almanac)
  with a navigation bar, dynamic color, and realistic named data.
- `HorizontalCalendar` animates its height between months with different week
  counts — tracking the swipe 1:1, then springing to the settled page's height
  so content laid out below the calendar glides rather than jumps
  (`animateHeight`, default on).
- `CalendarSelectionState.isRangeStart`/`isRangeEnd` for styling range endpoints.

### Fixed

- Count badges (`DayDecorators.badge`) and other `Over` decorators are no longer
  clipped by the day cell shape — they render fully at the cell corner.
- The `TodayIndicator.Ring` marker is now a true circle on non-square cells
  instead of a stretched ellipse.
- A completed date range renders as one continuous rounded band that connects
  the endpoint fills, replacing the disjoint endpoints and sharp rectangular
  band.

### Changed

- **Breaking:** `SelectionEngine` and `rememberCalendarSelectionState` take
  `disabled: DisabledDates` instead of `interceptor: (LocalDate) -> Boolean`.
  Migrate `interceptor = { ... }` to `disabled = DisabledDates { predicate { ... } }`.
- **Breaking:** `CalendarDayColors.disabledContentColor` is renamed to
  `unavailableContentColor`.
- `DefaultDay` renders dates disabled by the selection state's `DisabledDates`
  automatically (unavailable colors, no click, disabled semantics); the
  `enabled` parameter remains as a manual override.
- **Breaking:** `DefaultDay`'s `decorator: (DrawScope.(CalendarDay) -> Unit)?`
  is replaced by `decorators: List<DayDecorator>`. Migrate
  `decorator = { day -> ... }` to `decorators = listOf(DayDecorator { day -> ... })`.

[Unreleased]: https://github.com/koza4e4ok/Orrery/compare/v1.1.1...HEAD
[1.1.1]: https://github.com/koza4e4ok/Orrery/compare/v1.1.0...v1.1.1
[1.1.0]: https://github.com/koza4e4ok/Orrery/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/koza4e4ok/Orrery/compare/v1.0.0-rc.1...v1.0.0
[1.0.0-rc.1]: https://github.com/koza4e4ok/Orrery/compare/v0.9.2...v1.0.0-rc.1
[0.9.2]: https://github.com/koza4e4ok/Orrery/compare/v0.9.1...v0.9.2
[0.9.1]: https://github.com/koza4e4ok/Orrery/compare/v0.9.0...v0.9.1
[0.9.0]: https://github.com/koza4e4ok/Orrery/compare/v0.8.0...v0.9.0
[0.8.0]: https://github.com/koza4e4ok/Orrery/compare/v0.7.0...v0.8.0
[0.7.0]: https://github.com/koza4e4ok/Orrery/compare/v0.6.0...v0.7.0
[0.6.0]: https://github.com/koza4e4ok/Orrery/compare/v0.5.0...v0.6.0
[0.5.0]: https://github.com/koza4e4ok/Orrery/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/koza4e4ok/Orrery/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/koza4e4ok/Orrery/compare/v0.1.0...v0.3.0
[0.1.0]: https://github.com/koza4e4ok/Orrery/releases/tag/v0.1.0
