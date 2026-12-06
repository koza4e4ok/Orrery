@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.compose

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.compose.internal.DefaultYearMonthCell

/**
 * A [YearCalendar] that zooms into a month when a mini-month cell is tapped, and back out
 * to the year on [YearMonthTransitionState.closeMonth] or the `onBack` of [monthContent].
 *
 * [monthContent] is the month layer: put a [HorizontalCalendar] (or any month composable)
 * with your own [CalendarState] in it and scroll that state to the given month, for example
 * in a `LaunchedEffect(month)`. It is laid out once at the host's full size and zoomed from
 * the tapped cell's bounds with layer transforms only, so a running transition recomposes
 * and re-lays out nothing per frame. Hoist [state] to open or close a month from elsewhere;
 * a request while a transition runs reverses or retargets it from where it is.
 *
 * `onBack` zooms back into the cell of [YearMonthTransitionState.month], the month last
 * opened. If the month layer pages to another month, close with
 * [YearMonthTransitionState.closeMonth] and that month instead, so the zoom ends on its cell.
 *
 * With reduced motion ([reducedMotionPolicy]) the layers swap at once, with no frames in
 * between.
 *
 * Accessibility: only the layer being opened or returned to is visible to accessibility
 * services, from the start of its transition on; the other one is hidden from them. Each change
 * of level is announced as a pane title ("Showing July 2026", "Showing year 2026"). If
 * keyboard focus was inside the host, it moves to the month layer on open and back to the
 * month's cell on close. Closing into a month of a year the overview does not show scrolls
 * [yearState] to that year first, so the month's cell is there to return to. The Escape key
 * and, on Android, the system back zoom back to the year while a month is open. iOS has no
 * system back: show a visible control in [monthContent] that calls `onBack`.
 *
 * ```
 * val zoom = rememberYearMonthTransitionState()
 * YearMonthTransitionHost(state = zoom, modifier = Modifier.fillMaxSize()) { month, onBack ->
 *     // Your own month state, created at the opened month.
 *     val calendarState = rememberCalendarState(firstVisibleMonth = month)
 *     LaunchedEffect(month) {
 *         if (calendarState.firstVisibleMonth != month) calendarState.scrollToMonth(month)
 *     }
 *     // Opaque, so the fading year overview does not show through.
 *     Surface(Modifier.fillMaxSize()) {
 *         Column {
 *             TextButton(onClick = onBack) { Text("Year") }
 *             HorizontalCalendar(state = calendarState) { day -> DefaultDay(day) }
 *         }
 *     }
 * }
 * ```
 *
 * @param state the level, month and progress of the transition.
 * @param yearState the state of the year overview, passed to [YearCalendar].
 * @param modifier applied to the host; both layers fill it.
 * @param columns the month columns of the year overview, as in [YearCalendar].
 * @param reducedMotionPolicy whether the platform's reduce-motion setting applies.
 * @param animationSpec the zoom from the year into a month.
 * @param closeAnimationSpec the zoom from a month back to the year.
 * @param yearMonthContent a mini-month cell of the year overview, as in [YearCalendar].
 * @param monthContent the month layer for a month; calling `onBack` zooms back to the year.
 */
@ExperimentalOrreryApi
@Composable
public fun YearMonthTransitionHost(
    state: YearMonthTransitionState = rememberYearMonthTransitionState(),
    yearState: YearCalendarState = rememberYearCalendarState(),
    modifier: Modifier = Modifier,
    columns: Int = 3,
    reducedMotionPolicy: ReducedMotionPolicy = ReducedMotionPolicy.FollowSystem,
    animationSpec: AnimationSpec<Float> = YearMonthTransitionDefaults.openSpec,
    closeAnimationSpec: AnimationSpec<Float> = YearMonthTransitionDefaults.closeSpec,
    yearMonthContent: @Composable BoxScope.(YearMonth) -> Unit = DefaultYearMonthCell,
    monthContent: @Composable (month: YearMonth, onBack: () -> Unit) -> Unit,
) {
    state.BindTransitionMotion(reducedMotionPolicy, animationSpec, closeAnimationSpec)
    val scope = rememberCoroutineScope()
    val geometry = remember { YearMonthTransitionGeometry() }
    // A tap captures its cell before its request; this covers requests made through the
    // state, and every close. Each level and month is captured once.
    LaunchedEffect(state, geometry) {
        snapshotFlow { state.level to state.month }.collectLatest { (level, month) ->
            geometry.capture(level, month)
            // A close from the settled month places the year layer again in the next layout;
            // its cells only have live bounds after that, so read the cell again then.
            while (level == YearMonthLevel.Year && !geometry.yearPlaced) withFrameNanos { }
            geometry.recapture(level, month)
        }
    }
    val onMonthClick =
        remember<(YearMonth) -> Unit>(state, geometry, scope) {
            { month ->
                // The month layer blocks taps while shown; this also ignores keyboard clicks then.
                if (state.level == YearMonthLevel.Year) {
                    geometry.capture(YearMonthLevel.Month, month)
                    scope.launch { state.openMonth(month) }
                }
            }
        }
    val onBack = remember<() -> Unit>(state, scope) { { scope.launch { state.closeMonth() } } }
    val focus = remember { YearMonthTransitionFocus() }
    // Set once a month was opened, so the year is only announced when the host returns to it.
    var yearAnnounced by remember { mutableStateOf(false) }
    LaunchedEffect(state, focus, yearState, geometry) {
        snapshotFlow { state.level to state.month }.drop(1).collectLatest { (level, month) ->
            if (level == YearMonthLevel.Month) yearAnnounced = true
            // Read now: closing removes the focused month layer at the end of the zoom.
            val hadFocus = focus.inside
            if (level == YearMonthLevel.Month) {
                // The month layer is composed and placed in the next frame.
                withFrameNanos { }
            } else {
                // The month view may have paged to another year, or the overview was scrolled
                // away under it: bring the month's year back, so its cell is composed.
                val year = month.year
                if (year in yearState.startYear..yearState.endYear && yearState.firstVisibleYear != year) {
                    yearState.scrollToYear(year)
                }
                geometry.awaitPlacedCell(month)
            }
            if (hadFocus) focus.moveTo(level, month)
        }
    }
    val cellContent: @Composable BoxScope.(YearMonth) -> Unit = { month ->
        yearMonthContent(month)
        // Measured after the content at the cell's size, so it never changes the cell.
        Spacer(Modifier.matchParentSize().onPlaced { geometry.cells[month] = it })
        DisposableEffect(geometry, month) { onDispose { geometry.cells.remove(month) } }
    }
    // Each flips once per transition: the host recomposes at its start and end only.
    val yearHidden by remember(state) {
        derivedStateOf { state.level == YearMonthLevel.Month && state.progress >= 1f }
    }
    val monthShown by remember(state) {
        derivedStateOf { state.level == YearMonthLevel.Month || state.progress > 0f }
    }
    // Each layer is hidden from accessibility as soon as the transition away from it starts.
    // Not cleared: its nodes keep their bounds for tests and stay out of screen readers.
    val monthOpen by remember(state) { derivedStateOf { state.level == YearMonthLevel.Month } }
    PlatformBackHandler(enabled = monthOpen, onBack = onBack)
    val escape = remember { EscapeKey() }
    // A press held while the month closes another way must not close a month opened later.
    LaunchedEffect(escape, monthOpen) { if (!monthOpen) escape.disarm() }
    val monthPane =
        orreryString(OrreryString.YearMonthOpened).formatTemplate(PlatformDateFormat.yearMonthTitle(state.month))
    val yearPane = orreryString(OrreryString.YearMonthClosed).formatTemplate(state.month.year)

    Box(
        modifier
            .onFocusChanged { focus.inside = it.hasFocus }
            .onKeyEvent { escape.handle(it.key == Key.Escape, it.type, monthOpen, onBack) },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    when {
                        monthOpen -> Modifier.semantics { hideFromAccessibility() }
                        yearAnnounced -> Modifier.semantics { paneTitle = yearPane }
                        else -> Modifier
                    },
                ).placedUnless(yearHidden, geometry)
                .graphicsLayer {
                    val progress = state.progress
                    val scale = 1f + YEAR_SCALE_GAIN * progress
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - progress
                    val source = geometry.source
                    transformOrigin =
                        if (source != null && size.width > 0f && size.height > 0f) {
                            TransformOrigin(source.center.x / size.width, source.center.y / size.height)
                        } else {
                            TransformOrigin.Center
                        }
                }.onPlaced { geometry.yearLayer = it },
        ) {
            YearCalendarPages(
                state = yearState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = true,
                columns = columns,
                onMonthClick = onMonthClick,
                cellFocus = { focus.cell(it) },
                monthContent = cellContent,
            )
        }
        if (monthShown) {
            Box(
                Modifier
                    .matchParentSize()
                    // Before the layer transform, so it blocks the whole year layer mid-zoom too.
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                    .then(
                        if (monthOpen) {
                            Modifier.semantics { paneTitle = monthPane }
                        } else {
                            Modifier.semantics { hideFromAccessibility() }
                        },
                    )
                    // Keyboard focus lands on the layer itself; Tab moves on into its content.
                    .focusRequester(focus.month)
                    .focusable()
                    .graphicsLayer {
                        val width = size.width
                        val height = size.height
                        if (width > 0f && height > 0f) {
                            val progress = state.progress
                            val source = geometry.source
                            val inset = (1f - FALLBACK_SCALE) / 2f
                            val left = lerpPx(source?.left ?: (width * inset), 0f, progress)
                            val top = lerpPx(source?.top ?: (height * inset), 0f, progress)
                            val right = lerpPx(source?.right ?: (width - width * inset), width, progress)
                            val bottom = lerpPx(source?.bottom ?: (height - height * inset), height, progress)
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = (right - left) / width
                            scaleY = (bottom - top) / height
                            translationX = left
                            translationY = top
                            alpha = (progress / MONTH_FADE_END).coerceIn(0f, 1f)
                        }
                    },
            ) {
                monthContent(state.month, onBack)
            }
        }
    }
}

/** Where keyboard focus goes when the level changes; see [moveTo]. */
internal class YearMonthTransitionFocus {
    /** The month layer. */
    val month: FocusRequester = FocusRequester()

    /** Whether focus is inside the host; only then does a level change move it. */
    var inside: Boolean = false

    /** Only the composed cells: a cell drops its entry when it leaves the composition. */
    private val cells = HashMap<YearMonth, FocusRequester>()

    /** The months whose cells are composed and hold a requester. */
    val cellMonths: Set<YearMonth>
        get() = cells.keys

    /** The requester of [month]'s cell in the year overview, held while the cell is composed. */
    @Composable
    fun cell(month: YearMonth): FocusRequester {
        val requester = remember(month) { FocusRequester() }
        DisposableEffect(month, requester) {
            cells[month] = requester
            onDispose { if (cells[month] === requester) cells.remove(month) }
        }
        return requester
    }

    /** Focuses the month layer, or [month]'s cell when back at the year. */
    fun moveTo(
        level: YearMonthLevel,
        month: YearMonth,
    ) {
        val target = if (level == YearMonthLevel.Month) this.month else cells[month] ?: return
        // A cell scrolled out of composition, or not focusable in touch mode, keeps focus where it is.
        runCatching { target.requestFocus() }
    }
}

/**
 * Escape zooms back to the year. The key-down is consumed and the close runs on the key-up,
 * so a dialog or window around the host never sees a key-up it did not get the key-down for.
 * If the month closes another way while Escape is held, the key-up is still consumed but
 * closes nothing.
 */
private class EscapeKey {
    /** The key-down was consumed, so its key-up is too. */
    private var pressed = false

    /** The key-up closes the month; cleared by [disarm] when the month closes another way. */
    private var armed = false

    fun disarm() {
        armed = false
    }

    fun handle(
        isEscape: Boolean,
        type: KeyEventType,
        monthOpen: Boolean,
        onBack: () -> Unit,
    ): Boolean {
        if (!isEscape) return false
        return when (type) {
            KeyEventType.KeyDown -> {
                pressed = monthOpen
                armed = monthOpen
                monthOpen
            }

            KeyEventType.KeyUp -> {
                val consumed = pressed
                val close = armed && monthOpen
                pressed = false
                armed = false
                if (close) onBack()
                consumed
            }

            else -> {
                false
            }
        }
    }
}

/**
 * Where the zoom starts: the cell's bounds in the year layer, captured once per request and
 * clamped to the layer. Only the layer phase reads [source].
 *
 * A close reads the cell once the year layer is placed again, so the zoom ends where the cell
 * is now, after a resize too. Until then, and when the cell is not composed, it keeps the
 * bounds from the open if it closes into the same month at the same layer size.
 */
@Stable
internal class YearMonthTransitionGeometry {
    /** The year layer inside its own transform. */
    var yearLayer: LayoutCoordinates? = null

    /** The placed mini-month cells of the composed year pages. */
    val cells: MutableMap<YearMonth, LayoutCoordinates> = HashMap()

    /** Whether the last layout placed the year layer; unplaced, its cells keep stale bounds. */
    var yearPlaced: Boolean = false

    /** The year layer's size in the last measure, placed or not. */
    var layerSize: IntSize = IntSize.Zero

    /** The zoom's source rect in year-layer pixels; null zooms from the centre instead. */
    var source: Rect? by mutableStateOf(null)
        private set

    private var capturedLevel: YearMonthLevel? = null
    private var capturedMonth: YearMonth? = null
    private var capturedSize: IntSize = IntSize.Zero

    /** Captures the cell of a new request; a repeat of the last request keeps its bounds. */
    fun capture(
        level: YearMonthLevel,
        month: YearMonth,
    ) {
        if (level == capturedLevel && month == capturedMonth) return
        val fallback = sameCellSource(month)
        capturedLevel = level
        capturedMonth = month
        capturedSize = layerSize
        source = cellBounds(month) ?: fallback
    }

    /** Reads the current request's cell again, now that the year layer is placed. */
    fun recapture(
        level: YearMonthLevel,
        month: YearMonth,
    ) {
        if (level != capturedLevel || month != capturedMonth) return
        val live = cellBounds(month)
        source = live ?: sameCellSource(month)
        if (live != null) capturedSize = layerSize
    }

    /**
     * Waits for the next frame, then until the year layer and [month]'s cell are placed, for
     * at most [CELL_WAIT_FRAMES] frames: a month outside the year range never gets a cell.
     */
    suspend fun awaitPlacedCell(month: YearMonth) {
        repeat(CELL_WAIT_FRAMES) {
            withFrameNanos { }
            if (yearPlaced && cells[month]?.isAttached == true) return
        }
    }

    /** The current bounds if they are for [month]'s cell at the current layer size. */
    private fun sameCellSource(month: YearMonth): Rect? =
        source.takeIf { month == capturedMonth && layerSize == capturedSize }

    private fun cellBounds(month: YearMonth): Rect? {
        if (!yearPlaced) return null
        val layer = yearLayer?.takeIf { it.isAttached } ?: return null
        val cell = cells[month]?.takeIf { it.isAttached } ?: return null
        // Both coordinates are inside the year layer's transform, so its scale does not skew this.
        val bounds =
            layer
                .localBoundingBoxOf(cell, clipBounds = true)
                .intersect(Rect(Offset.Zero, layer.size.toSize()))
        return bounds.takeIf { it.width > 0f && it.height > 0f }
    }
}

/**
 * Places the year layer unless [hidden]; unplaced, it is neither drawn, hit nor read out.
 * Records its size and placement in [geometry].
 */
private fun Modifier.placedUnless(
    hidden: Boolean,
    geometry: YearMonthTransitionGeometry,
): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        geometry.layerSize = IntSize(placeable.width, placeable.height)
        layout(placeable.width, placeable.height) {
            geometry.yearPlaced = !hidden
            if (!hidden) placeable.place(0, 0)
        }
    }

private fun lerpPx(
    start: Float,
    stop: Float,
    fraction: Float,
): Float = start + (stop - start) * fraction

/** How many frames a close waits for the year layer to place the month's cell. */
private const val CELL_WAIT_FRAMES = 10

/** The year layer grows by this fraction while it fades out behind the month. */
private const val YEAR_SCALE_GAIN = 0.05f

/** The month layer is opaque from this progress on. */
private const val MONTH_FADE_END = 0.4f

/** Without a source cell, the month zooms from this fraction of the host, centred. */
private const val FALLBACK_SCALE = 0.6f
