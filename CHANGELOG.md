# Changelog

## [Unreleased]

### Added

- Experimental (`@ExperimentalOrreryApi`) masked date and month input engine in
  `orrery-core` (#198): `DateInputPattern` and `MonthInputPattern` format, parse and mask
  typed digits for a locale pattern (CJK literals included), map cursor offsets, and convert
  an exact pasted ISO `yyyy-MM-dd` / `yyyy-MM` to the field's order. `validateDateInput` and
  `validateMonthInput` return `DateInputValidation` / `MonthInputValidation` against min/max
  bounds and `DisabledDates`. Input is bounded (64 characters scanned) and drops control and
  bidi characters. The Compose fields that use it follow in a later PR.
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
