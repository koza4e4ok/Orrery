package me.kozakov.orrery.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.core.CalendarPages

/**
 * Month navigation header: previous/next buttons around an animated
 * month/year title. Place it above a [HorizontalCalendar] sharing the
 * same [CalendarState]; buttons disable at the state's month range
 * bounds. When [onTitleClick] is set the title becomes clickable and
 * shows a dropdown affordance — the hook for hosting [MonthYearPicker].
 *
 * With [showTodayButton] a compact [todayLabel] text button appears after
 * the next-month chevron while the visible month differs from [today]
 * (and [today] lies within the state's month range); clicking it animates
 * the calendar back to [today].
 *
 * The title area is a polite live region, so screen readers announce the new
 * month after paging. While the title animates, only the incoming month's
 * [title] is in the semantics tree, so the outgoing one is not read with it.
 *
 * @param expanded Whether the picker opened by [onTitleClick] is showing; the
 *   default title's dropdown triangle rotates to point up while it is, and the
 *   clickable title reports it to accessibility services as expanded or collapsed.
 *   When you set [onTitleClick], pass this too: it defaults to `false`, so the
 *   title is announced as collapsed even while your picker is open.
 */
@Suppress("LongParameterList")
@Composable
public fun CalendarNavHeader(
    state: CalendarState,
    modifier: Modifier = Modifier,
    onTitleClick: (() -> Unit)? = null,
    previousMonthContentDescription: String = orreryString(OrreryString.PreviousMonth),
    nextMonthContentDescription: String = orreryString(OrreryString.NextMonth),
    showTodayButton: Boolean = false,
    today: YearMonth = currentYearMonth(),
    todayLabel: String = orreryString(OrreryString.Today),
    expanded: Boolean = false,
    title: @Composable (YearMonth) -> Unit = { month ->
        NavHeaderTitle(month, showDropdown = onTitleClick != null, expanded = expanded)
    },
) {
    val scope = rememberCoroutineScope()
    // The target of a running scroll, so the title changes with the tap instead of when the page lands.
    val visibleMonth = state.headerMonth
    val startBound = state.startMonth
    val endBound = state.endMonth
    val todayInRange = (startBound == null || today >= startBound) && (endBound == null || today <= endBound)
    val titleState =
        when {
            onTitleClick == null -> null
            expanded -> orreryString(OrreryString.NavHeaderExpanded)
            else -> orreryString(OrreryString.NavHeaderCollapsed)
        }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                scope.launch { state.animateScrollToMonth(CalendarPages.monthAt(state.headerMonth, -1)) }
            },
            enabled = startBound == null || visibleMonth > startBound,
        ) {
            NavChevron(forward = false, contentDescription = previousMonthContentDescription)
        }
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    // Paging changes the title, so screen readers announce the new month. Merging
                    // makes this node carry the title text (the clickable merges it anyway).
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        if (titleState != null) stateDescription = titleState
                    }.then(
                        if (onTitleClick != null) {
                            // The clickable's own layout is at least 48 dp tall (the text alone is
                            // about 32 dp). The ripple is drawn on that same node, so it starts
                            // under the finger and covers the whole target.
                            Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable(role = Role.Button, onClick = onTitleClick)
                                .minimumInteractiveComponentSize()
                        } else {
                            Modifier
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val currentTitle by rememberUpdatedState(title)
            CompositionLocalProvider(LocalNavHeaderExpanded provides expanded) {
                AnimatedContent(
                    targetState = visibleMonth,
                    transitionSpec = {
                        val forward = (targetState > initialState) != isRtl
                        val sign = if (forward) 1 else -1
                        (slideInHorizontally { (it / 2) * sign } + fadeIn())
                            .togetherWith(slideOutHorizontally { -(it / 2) * sign } + fadeOut())
                    },
                    label = "navHeaderTitle",
                ) { month ->
                    // During the transition both titles are composed. Only the target month stays
                    // in the semantics tree, so the live region reads one title, not "July, August".
                    Box(if (month == visibleMonth) Modifier else Modifier.clearAndSetSemantics {}) {
                        currentTitle(month)
                    }
                }
            }
        }
        IconButton(
            onClick = {
                scope.launch { state.animateScrollToMonth(CalendarPages.monthAt(state.headerMonth, 1)) }
            },
            enabled = endBound == null || visibleMonth < endBound,
        ) {
            NavChevron(forward = true, contentDescription = nextMonthContentDescription)
        }
        AnimatedVisibility(visible = showTodayButton && todayInRange && visibleMonth != today) {
            TextButton(
                onClick = { scope.launch { state.animateScrollToMonth(today) } },
                contentPadding = TodayButtonPadding,
            ) {
                Text(todayLabel, maxLines = 1)
            }
        }
    }
}

private val LocalNavHeaderExpanded = compositionLocalOf { false }

internal val TodayButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)

@Composable
private fun NavHeaderTitle(
    month: YearMonth,
    showDropdown: Boolean,
    expanded: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            PlatformDateFormat.yearMonthTitle(month),
            // Weighted so a long (or 200 %) title wraps instead of pushing the triangle out.
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        if (showDropdown) {
            DropdownTriangle(expanded || LocalNavHeaderExpanded.current)
        }
    }
}

/** Canvas chevron — material3 1.4 no longer bundles material-icons. */
@Composable
internal fun NavChevron(
    forward: Boolean,
    contentDescription: String,
) {
    val color = LocalContentColor.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pointsRight = forward != isRtl
    Canvas(
        Modifier
            .size(24.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        val tipX = if (pointsRight) size.width * 0.6f else size.width * 0.4f
        val baseX = if (pointsRight) size.width * 0.4f else size.width * 0.6f
        val stroke = 2.dp.toPx()
        drawLine(color, Offset(baseX, size.height * 0.3f), Offset(tipX, size.height * 0.5f), stroke, StrokeCap.Round)
        drawLine(color, Offset(tipX, size.height * 0.5f), Offset(baseX, size.height * 0.7f), stroke, StrokeCap.Round)
    }
}

/** Current rotation of the title's dropdown triangle in degrees; exposed for tests. */
internal val DropdownRotationKey = SemanticsPropertyKey<Float>("DropdownRotation")
private var SemanticsPropertyReceiver.dropdownRotation by DropdownRotationKey

private const val DROPDOWN_ROTATION_MILLIS = 200

@Composable
private fun DropdownTriangle(expanded: Boolean) {
    val color = LocalContentColor.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = DROPDOWN_ROTATION_MILLIS),
        label = "DropdownTriangleRotation",
    )
    val currentRotation = rotation
    Canvas(
        Modifier
            .padding(start = 4.dp)
            .size(12.dp)
            .semantics { dropdownRotation = currentRotation }
            .graphicsLayer { rotationZ = rotation },
    ) {
        val path =
            Path().apply {
                moveTo(size.width * 0.2f, size.height * 0.35f)
                lineTo(size.width * 0.8f, size.height * 0.35f)
                lineTo(size.width * 0.5f, size.height * 0.7f)
                close()
            }
        drawPath(path, color)
    }
}
