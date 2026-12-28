# Orrery guides

Everything in these guides ships in `orrery-compose` unless marked otherwise. All dates are
[`kotlinx-datetime`](https://github.com/Kotlin/kotlinx-datetime) types (`LocalDate`,
`YearMonth`, `DayOfWeek`).

| Guide | Covers |
| --- | --- |
| [Calendars and navigation](calendars.md) | `HorizontalCalendar`, `VerticalCalendar`, `WeekCalendar`, `YearCalendar`, `CollapsibleCalendarScaffold`, calendar state, scrolling, `CalendarNavHeader`, `MonthYearPicker`, Flow observation, utilities |
| [Year ↔ month zoom](year-month-zoom.md) | Experimental `YearMonthTransitionHost`: a year overview that zooms into a tapped month and back, state hoisting, back handling per platform, accessibility, reduced motion |
| [Selection and disabled dates](selection.md) | Single, range, multi, week and month selection, drag-to-select, presets, booking guardrails, `DisabledDates` |
| [Day cells, decorators and heatmaps](day-cells.md) | `DefaultDay`, colors and shapes, event dots, progress rings, badges, custom `DayDecorator`s, `HeatmapCalendar`, `HeatmapMonth` |
| [Schedules and agenda](schedules.md) | `DaySchedule`, `WeekSchedule`, overlapping events, `Agenda` |
| [Date picker dialogs](pickers.md) | Date, date range (with presets), date-time and month pickers |
| [Date, date range and month input fields](input-fields.md) | Experimental masked text fields: `OrreryOutlinedDateField` / `OrreryDateField`, the date range and month variants, `OrreryDateInputView` / `OrreryMonthInputView` for XML; bounds, `DisabledDates`, external errors, locale patterns, ISO paste, accessibility |
| [Calendar systems and holidays](calendar-systems.md) | `DayInfoProvider`, Chinese lunar calendar, Hijri, Persian, public holidays |
| [Widgets and snapshots](widgets-and-snapshots.md) | Experimental `orrery-widget`: calendar bitmaps for home-screen widgets (Glance), share images and in-app previews; sizing, dark mode, update cadence, content descriptions |
| [Using orrery-core without Compose](core-without-compose.md) | Grid math and the selection engine for View-based UIs or servers |

Not covered here yet: the 0.8.0 and 0.9.0 additions (two-week and work-week modes,
`WeekEventBanners`, hospitality range endpoints, `EventOverlapMode`, schedule hour
windows and `CalendarStyle` presets). See the [API reference](https://koza4e4ok.github.io/Orrery/)
and the [CHANGELOG](../../CHANGELOG.md) for those.

Coming from CalendarView? See the [migration guide](../migration/from-calendarview.md), or
[the one for XML layouts](../migration/from-calendarview-views.md) if you stay with Views.
