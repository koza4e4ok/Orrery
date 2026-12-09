# Year ↔ month zoom

> **Experimental (#142, since 1.1.0).** Everything on this page lives in `orrery-compose`
> (package `me.kozakov.orrery.compose`) and is marked `@ExperimentalOrreryApi`: it can change
> or disappear in any release, without a deprecation cycle. Graduation to stable is considered
> for 1.2. See [API stability](../API-STABILITY.md).

`YearMonthTransitionHost` shows a `YearCalendar` overview and zooms into a month when one of
its mini-month cells is tapped (or clicked from the keyboard). The tapped cell grows into the
month view, and closing zooms the month back into its cell. The zoom works the same on Android,
iOS, desktop and the web (wasmJs).

| Declaration | What it is |
| --- | --- |
| `YearMonthTransitionHost` | The composable: the year overview, the month layer you supply, and the zoom between them |
| `YearMonthTransitionState` / `rememberYearMonthTransitionState` | Hoisted, saveable state: the current `level`, `month` and animated `progress`; `openMonth` / `closeMonth` |
| `YearMonthLevel` | `Year` or `Month` |
| `ReducedMotionPolicy` | `FollowSystem` (default), `Always` or `Never` |
| `YearMonthTransitionDefaults` | The default zoom specs: `openSpec` (300 ms) and `closeSpec` (250 ms) |

Pinch-to-zoom is not part of 1.1: the zoom opens on a tap or a keyboard click and closes
through the state, the back gestures and keys below, or your own back control.

## Setup

Opt in per file (or with the `-opt-in` compiler flag for the whole module):

```kotlin
@file:OptIn(ExperimentalOrreryApi::class) // import me.kozakov.orrery.ExperimentalOrreryApi
```

## Usage

The host owns the year overview. You supply the month layer in `monthContent`: any month
composable with **your own** `CalendarState`. It receives the month to show and an `onBack`
that zooms back to the year.

```kotlin
@Composable
fun YearWithZoom() {
    val zoom = rememberYearMonthTransitionState()
    YearMonthTransitionHost(state = zoom, modifier = Modifier.fillMaxSize()) { month, onBack ->
        // Composed once per open, already at the tapped month.
        val calendarState = rememberCalendarState(firstVisibleMonth = month)
        // Follow a month opened while this layer is still composed.
        LaunchedEffect(month) {
            if (calendarState.firstVisibleMonth != month) calendarState.scrollToMonth(month)
        }
        // Opaque, so the fading year overview does not show through.
        Surface(Modifier.fillMaxSize()) {
            Column {
                TextButton(onClick = onBack) { Text("← Year") }
                HorizontalCalendar(state = calendarState) { day -> DefaultDay(day = day) }
            }
        }
    }
}
```

Things to know about the month layer:

- It is laid out once, at the host's full size, and zoomed from the tapped cell with layer
  transforms only. A running zoom recomposes and re-lays out nothing per frame.
- Give it an opaque background (a `Surface`), or the year overview shows through while it fades.
- Create the `CalendarState` with `firstVisibleMonth = month`, so the zoom never shows another
  month first. A close reversed into a new open before it ends keeps the remembered state, so
  follow `month` in a `LaunchedEffect`.
- `yearMonthContent` replaces the mini-month cell of the overview, as in `YearCalendar`; the
  host measures each cell's bounds around it without changing its size.

## State hoisting

`rememberYearMonthTransitionState(initialLevel, initialMonth)` returns a saveable state;
pass it to the host and keep it where the rest of the screen can see it.

- `level` and `month` switch **as soon as** `openMonth` or `closeMonth` is called; `progress`
  then animates from 0f (year) to 1f (month) or back. Use `level` for UI that should react at
  once (for example disabling year arrows above the host while a month is open), and
  `progress` / `isAnimating` only if you need the zoom itself.
- `openMonth(month)` and `closeMonth(month)` are `suspend` functions that return when the
  zoom settles. A new request while a zoom runs cancels it (the earlier call throws a
  `CancellationException`) and continues from the current progress; requests are never queued.
- `closeMonth()` without an argument zooms back into the month last opened. If your month
  layer pages to another month, close with that month, so the zoom ends on its cell; if it is
  in another year, the host scrolls the overview there first:

  ```kotlin
  TextButton(onClick = { scope.launch { zoom.closeMonth(calendarState.firstVisibleMonth) } }) {
      Text("← Year")
  }
  ```

- `YearMonthTransitionState.Saver` keeps `level` and `month` across configuration changes
  and process death. A state saved mid-zoom is restored settled at its `level`, never halfway.
- Pass your own `YearCalendarState` as `yearState` to control which year the overview shows.

## Back handling per platform

| Platform | What closes an open month |
| --- | --- |
| Android | The system back (button or gesture), through the activity's `OnBackPressedDispatcher`, while a month is open. Plain back only: predictive-back scrubbing is not supported in 1.1. Escape on a hardware keyboard works too. |
| Desktop (JVM) | The Escape key, while keyboard focus is inside the host. |
| Web (wasmJs) | The Escape key, while keyboard focus is inside the host. The browser back button and history are **not** wired; add that in your app if you need it. |
| iOS | Nothing built in: iOS has no system back for in-screen navigation. **Show a visible back control** in the month layer that calls `onBack` or `closeMonth`. |

Show a visible back control on every platform anyway: it is the only way back on iOS, and the
only discoverable one with a mouse or a touch screen on desktop and the web. The sample app and
the web demo both have one.

## Accessibility

- Only one layer is visible to accessibility services (TalkBack, VoiceOver, desktop and
  browser screen readers): the layer being left is hidden from them as soon as its transition
  starts.
- Each change of level is announced as a pane title: "Showing July 2026" when a month opens,
  "Showing year 2026" when the host returns to the year. The strings are localized in every
  locale `orrery-compose` ships (English, German, Spanish, Japanese, Ukrainian and Simplified
  Chinese).
- If keyboard focus was inside the host, it moves to the month layer on open (Tab continues
  into your content) and back to the month's cell in the overview on close.
- Give your back control a text label (the sample uses "Year"), not an icon alone.
- With reduced motion (below), the announcements and focus moves stay the same, without the
  animation.

## Reduced motion

`reducedMotionPolicy` decides whether the platform's reduce-motion setting applies. With
reduced motion the layers swap at once, with no frames in between (no zoom and no cross-fade);
if the setting turns on during a zoom, the zoom jumps to its end.

| Platform | `ReducedMotionPolicy.FollowSystem` follows |
| --- | --- |
| Android | "Remove animations" (animator duration scale 0) |
| iOS | Settings › Accessibility › Motion › Reduce Motion |
| Web (wasmJs) | `prefers-reduced-motion: reduce` |
| Desktop (JVM) | Nothing: there is no portable setting, so motion is **never** reduced by default |

On desktop, reduced motion is override-only: if your app has its own setting, pass it in.

```kotlin
YearMonthTransitionHost(
    state = zoom,
    reducedMotionPolicy = if (reduceMotion) ReducedMotionPolicy.Always else ReducedMotionPolicy.FollowSystem,
) { month, onBack -> /* the month layer */ }
```

`ReducedMotionPolicy.Never` always animates. `animationSpec` and `closeAnimationSpec` change
the zoom's timing; the defaults are `YearMonthTransitionDefaults.openSpec` and `closeSpec`.

## Full example from the sample app

The Android sample's Zoom tab and the iOS sample app ([`iosApp/`](../../iosApp/README.md)) share
[`YearZoomScreen.kt`](../../sample-shared/src/commonMain/kotlin/me/kozakov/orrery/sample/YearZoomScreen.kt);
it and the web demo's Zoom tab
([`DemoZoomTab.kt`](../../demo/src/wasmJsMain/kotlin/me/kozakov/orrery/demo/DemoZoomTab.kt))
show the zoom end to end. This is the sample's month layer, copied from it (CI checks that it
matches): a visible "Year" button that closes into the month paged to, over a paged month grid.

<!-- snippet: sample-shared/src/commonMain/kotlin/me/kozakov/orrery/sample/YearZoomScreen.kt -->
```kotlin
@Composable
private fun ZoomMonthLayer(
    month: YearMonth,
    today: LocalDate,
    provider: DayInfoProvider,
    transition: YearMonthTransitionState,
) {
    val scope = rememberCoroutineScope()
    // Composed once per open, already at the tapped month, so the zoom never shows another one.
    val calendarState = rememberCalendarState(firstVisibleMonth = month, firstDayOfWeek = ZoomFirstDayOfWeek)
    // A month opened while this layer is still composed (a close retargeted before it ended)
    // keeps the remembered state: follow it, as YearMonthTransitionHost documents.
    LaunchedEffect(month) {
        if (calendarState.firstVisibleMonth != month) calendarState.scrollToMonth(month)
    }
    // Opaque, so the fading year overview does not show through the month.
    Surface(Modifier.fillMaxSize()) {
        Column {
            TextButton(
                onClick = { scope.launch { transition.closeMonth(calendarState.firstVisibleMonth) } },
                modifier = Modifier.testTag(ZOOM_BACK_TAG),
            ) {
                // The label names the target; an icon description would be read twice.
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Year")
            }
            CalendarNavHeader(state = calendarState)
            HorizontalCalendar(state = calendarState, modifier = Modifier.fillMaxWidth()) { day ->
                DefaultDay(day = day, today = today, info = provider.info(day.date))
            }
        }
    }
}
```

The sample's `:baselineprofile` module measures this screen with a macrobenchmark
(`YearMonthZoomBenchmark`, `FrameTimingMetric`). It needs a device, so it does not run in CI.
