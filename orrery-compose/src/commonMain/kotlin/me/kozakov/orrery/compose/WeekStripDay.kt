package me.kozakov.orrery.compose

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.core.CalendarDay
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Colors used by [WeekStripDay]. Build one with [CalendarDefaults.weekStripDayColors].
 *
 * @property weekdayColor Weekday name of an available, unselected day.
 * @property contentColor Day number of an available, unselected day.
 * @property todayContentColor Weekday name and day number of today while it is not selected.
 * @property selectedContainerColor Fill of the pill behind a selected day.
 * @property selectedBorderColor Outline of the pill around a selected day.
 * @property selectedWeekdayColor Weekday name of a selected day.
 * @property selectedContentColor Day number of a selected day.
 * @property progressColor Progress arc.
 * @property trackColor Full ring under the progress arc, drawn on every day.
 * @property unavailableContentColor Weekday name and day number of a disabled (unavailable) day.
 * @property focusedBorderColor Keyboard / D-pad focus ring around the pill shape.
 * @property hoverContainerColor Fill of the pill shape while a pointer hovers an available,
 *   unselected day.
 */
@Immutable
public class WeekStripDayColors(
    public val weekdayColor: Color,
    public val contentColor: Color,
    public val todayContentColor: Color,
    public val selectedContainerColor: Color,
    public val selectedBorderColor: Color,
    public val selectedWeekdayColor: Color,
    public val selectedContentColor: Color,
    public val progressColor: Color,
    public val trackColor: Color,
    public val unavailableContentColor: Color,
    public val focusedBorderColor: Color,
    public val hoverContainerColor: Color,
)

/**
 * Day cell for a week strip: the short weekday name above the day number, a progress ring
 * around the number, and a pill around both on a selected day. Use it as the `dayContent` of a
 * [WeekCalendar] without a week header, because the cell already names its weekday:
 *
 * ```
 * WeekCalendar(state = state, weekHeader = null) { day ->
 *     WeekStripDay(day = day, progress = { date -> habit[date] }, selectionState = selection)
 * }
 * ```
 *
 * It is for week strips only: it does not treat out-of-month days differently and has no holiday
 * info or decorators. Use [DefaultDay] for those, and for month grids.
 *
 * [progress] is read while drawing, so the lookup of [rememberAnimatedDayValues] animates the
 * ring without recomposing the cell. The arc starts at 12 o'clock and runs clockwise, in
 * right-to-left layouts too. Every day draws the track; null and 0 draw no arc.
 *
 * Today's weekday name is bold and, like its number, uses [WeekStripDayColors.todayContentColor].
 * A selected range shows one separate pill per day, endpoints and days between them alike, with no
 * band joining them. Dates disabled via the selection state's DisabledDates, or [enabled] = false,
 * use the unavailable color with a dimmed ring and are not clickable. While the cell has keyboard /
 * D-pad focus, a ring outlines [pillShape].
 *
 * When a short weekday name does not fit the column (narrow width, large font scale), the cells
 * show the narrow names ("M"), the whole week alike. The ring grows with the font size up to the
 * column width. It is sized for the widest two-digit number, so all rings of a week match. In a
 * column too narrow for that, the ring strokes thin to half their width before the number shrinks.
 *
 * Accessibility: the content description is the full date, which includes the weekday, followed by
 * the progress in percent ("Monday, November 23, 2026, Progress: 40%"); a null progress is not
 * announced. The visible weekday name is hidden from accessibility services, so it is not read
 * twice. The states and the selected flag are those of [DefaultDay].
 *
 * @param progress Progress of a date, 0f..1f (values outside are clamped), or null for none.
 * @param pillShape Shape of the selected pill, the hover fill, the ripple and the focus ring.
 * @param selectedBorderWidth Outline width of the selected pill; 0.dp draws no outline.
 * @param progressStrokeWidth Stroke width of the progress arc.
 * @param trackStrokeWidth Stroke width of the track, which shares the arc's center line.
 * @param progressDescription Template of the announced progress; `%1$d` is the percentage and
 *   `%%` a percent sign. Any other `%` is kept as it is.
 * @param describeDay Replaces the content description, as in [DefaultDay]. Its
 *   [DayAnnouncement.contentDescription] is the default text including the progress. It must be
 *   cheap, because it runs again whenever the progress changes.
 * @param onClick Runs after the selection state has handled the tap.
 */
@Composable
public fun WeekStripDay(
    day: CalendarDay,
    progress: (LocalDate) -> Float?,
    modifier: Modifier = Modifier,
    selectionState: CalendarSelectionState? = null,
    today: LocalDate = currentDate(),
    colors: WeekStripDayColors = CalendarDefaults.weekStripDayColors(),
    pillShape: Shape = MaterialTheme.shapes.large,
    selectedBorderWidth: Dp = 2.dp,
    progressStrokeWidth: Dp = 4.dp,
    trackStrokeWidth: Dp = 3.dp,
    enabled: Boolean = true,
    animateSelection: Boolean = true,
    hapticsEnabled: Boolean = true,
    strings: CalendarDayStrings = CalendarDefaults.dayStrings(),
    progressDescription: String = CalendarDefaults.weekStripProgressDescription(),
    describeDay: ((DayAnnouncement) -> String)? = null,
    onClick: ((CalendarDay) -> Unit)? = null,
) {
    val date = day.date
    val isToday = date == today
    val available = enabled && selectionState?.isDisabled(date) != true
    val isSelected = selectionState?.isSelected(date) == true
    val isInRange = selectionState?.isInRange(date) == true
    val isRangeStart = selectionState?.isRangeStart(date) == true
    val isRangeEnd = selectionState?.isRangeEnd(date) == true
    val showPill = isSelected || isInRange
    val dateText = remember(date, Locale.current) { PlatformDateFormat.formatDate(date, DateFormattingStyle.Full) }

    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    // The ripple shows presses only; hover and focus have their own fill and ring.
    val pressInteractions = remember(interactionSource) { PressOnlyInteractionSource(interactionSource) }

    val pillAlpha by animateFloatAsState(
        targetValue = if (showPill) 1f else 0f,
        animationSpec = if (animateSelection) tween(durationMillis = 150) else snap(),
        label = "WeekStripDayPillAlpha",
    )
    val hoverAlpha by animateFloatAsState(
        targetValue = if (isHovered && available && !showPill) 1f else 0f,
        animationSpec = if (animateSelection) tween(durationMillis = 150) else snap(),
        label = "WeekStripDayHoverAlpha",
    )
    val contentColor by animateColorAsState(
        targetValue =
            when {
                !available -> colors.unavailableContentColor
                showPill -> colors.selectedContentColor
                isToday -> colors.todayContentColor
                else -> colors.contentColor
            },
        animationSpec = if (animateSelection) tween(durationMillis = 150) else snap(),
        label = "WeekStripDayContentColor",
    )
    val weekdayColor by animateColorAsState(
        targetValue =
            when {
                !available -> colors.unavailableContentColor
                showPill -> colors.selectedWeekdayColor
                isToday -> colors.todayContentColor
                else -> colors.weekdayColor
            },
        animationSpec = if (animateSelection) tween(durationMillis = 150) else snap(),
        label = "WeekStripDayWeekdayColor",
    )

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                // The full cell is the touch target; only the pill inside it is drawn.
                .selectable(
                    selected = isSelected,
                    enabled = available,
                    interactionSource = interactionSource,
                    role = Role.Button,
                    indication = null,
                    onClick = {
                        selectionState?.click(date)
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onClick?.invoke(day)
                    },
                ).semantics {
                    // Read here and not in composition: an animated progress only updates the semantics.
                    val percent = progressFraction(progress(date))?.let { (it * 100).roundToInt() }
                    val announcement =
                        dayAnnouncement(
                            date = date,
                            position = day.position,
                            dateText =
                                if (percent == null) {
                                    dateText
                                } else {
                                    "$dateText, ${progressText(progressDescription, percent)}"
                                },
                            isToday = isToday,
                            isSelected = isSelected,
                            isRangeStart = isRangeStart,
                            isRangeEnd = isRangeEnd,
                            isInRange = isInRange,
                            isAvailable = available,
                            info = null,
                            labelVisible = false,
                            eventCount = 0,
                            strings = strings,
                        )
                    contentDescription = describeDay?.invoke(announcement) ?: announcement.contentDescription
                    val state = announcement.stateDescription
                    if (state.isNotEmpty()) stateDescription = state
                },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    // Room for the focus ring, which is drawn just outside the pill.
                    .padding(horizontal = PillFocusRingWidth, vertical = 3.dp)
                    .widthIn(max = MaxPillWidth)
                    .fillMaxWidth()
                    .focusRing(
                        focused = isFocused && available,
                        color = colors.focusedBorderColor,
                        width = PillFocusRingWidth,
                        shape = pillShape,
                        placement = FocusRingPlacement.Outside,
                    ).focusRing(
                        focused = pillAlpha > 0f && selectedBorderWidth > 0.dp,
                        color = colors.selectedBorderColor.fade(pillAlpha),
                        width = selectedBorderWidth,
                        shape = pillShape,
                        placement = FocusRingPlacement.Inside,
                    ).clip(pillShape)
                    .background(colors.hoverContainerColor.fade(hoverAlpha))
                    .background(colors.selectedContainerColor.fade(pillAlpha))
                    .indication(pressInteractions, ripple())
                    .padding(horizontal = selectedBorderWidth.coerceAtLeast(0.dp), vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WeekdayLabel(date.dayOfWeek, weekdayColor, if (isToday) FontWeight.Bold else null)
            RingedDayNumber(
                number = date.day.toString(),
                numberColor = contentColor,
                progressColor = if (available) colors.progressColor else colors.progressColor.fade(UNAVAILABLE_ALPHA),
                trackColor = if (available) colors.trackColor else colors.trackColor.fade(UNAVAILABLE_ALPHA),
                progressStrokeWidth = progressStrokeWidth,
                trackStrokeWidth = trackStrokeWidth,
                progress = { progressFraction(progress(date)) },
            )
        }
    }
}

/** Short weekday name, or the narrow one when any short name of the week is wider than the cell. */
@Composable
private fun WeekdayLabel(
    dayOfWeek: DayOfWeek,
    color: Color,
    fontWeight: FontWeight?,
) {
    val style = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    val locale = Locale.current
    val shortNames =
        remember(locale) {
            DayOfWeek.entries.map { capitalizeFirst(PlatformDateFormat.weekdayName(it, narrow = false)) }
        }
    val narrowName =
        remember(locale, dayOfWeek) { capitalizeFirst(PlatformDateFormat.weekdayName(dayOfWeek, narrow = true)) }
    // Measured in bold, the widest case, and over the whole week, so all cells switch together.
    val widestShortName =
        remember(shortNames, style, textMeasurer) {
            val bold = style.copy(fontWeight = FontWeight.Bold)
            shortNames.maxOf { textMeasurer.measure(it, bold, maxLines = 1, softWrap = false).size.width }
        }
    Layout(
        content = {
            listOf(shortNames[dayOfWeek.ordinal], narrowName).forEach { name ->
                Text(
                    text = name,
                    color = color,
                    fontWeight = fontWeight,
                    style = style,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        // The cell's description already starts with the full weekday name.
        modifier = Modifier.padding(horizontal = 2.dp).clearAndSetSemantics {},
    ) { measurables, constraints ->
        val chosen = if (widestShortName <= constraints.maxWidth) 0 else 1
        val label = measurables[chosen].measure(Constraints())
        layout(label.width.coerceAtMost(constraints.maxWidth), label.height) {
            label.place((label.width.coerceAtMost(constraints.maxWidth) - label.width) / 2, 0)
        }
    }
}

/**
 * Bold day number inside the progress ring. The ring is at least [MinRingSize] and grows with the
 * font size up to the available width. There the strokes and the gap thin first, to
 * [MIN_STROKE_SCALE]; then the number shrinks to stay inside. Everything is sized for the widest
 * two-digit number and not for [number], so the rings and digits of a week match.
 */
@Composable
private fun RingedDayNumber(
    number: String,
    numberColor: Color,
    progressColor: Color,
    trackColor: Color,
    progressStrokeWidth: Dp,
    trackStrokeWidth: Dp,
    progress: () -> Float?,
) {
    val ringWidth = maxOf(progressStrokeWidth, trackStrokeWidth, 0.dp)
    val style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
    val textMeasurer = rememberTextMeasurer()
    // Digits fill about half of the line height, so this is the diagonal of the visible number.
    val diagonal =
        remember(style, textMeasurer) {
            (0..9).maxOf { digit ->
                val size = textMeasurer.measure("$digit$digit", style, maxLines = 1, softWrap = false).size
                hypot(size.width.toFloat(), size.height / 2f)
            }
        }
    Layout(
        content = {
            Text(
                text = number,
                color = numberColor,
                style = style,
                maxLines = 1,
                softWrap = false,
            )
        },
        modifier =
            Modifier.drawBehind {
                val strokeScale = ringStrokeScale(size.minDimension, diagonal, ringInset(ringWidth))
                val side = size.minDimension - ringWidth.toPx() * strokeScale
                drawProgressRing(
                    // Zero progress draws no arc: a round cap would leave a dot at 12 o'clock.
                    value = progress()?.takeIf { it > 0f },
                    topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f),
                    side = side,
                    color = progressColor,
                    strokeWidth = progressStrokeWidth.toPx() * strokeScale,
                    trackColor = trackColor,
                    trackStrokeWidth = trackStrokeWidth.toPx() * strokeScale,
                )
            },
    ) { measurables, constraints ->
        val text = measurables.single().measure(Constraints())
        val inset = ringInset(ringWidth)
        val side = ceil(maxOf(MinRingSize.toPx(), diagonal + inset)).toInt().coerceAtMost(constraints.maxWidth)
        val strokeScale = ringStrokeScale(side.toFloat(), diagonal, inset)
        val scale = ((side - inset * strokeScale) / diagonal).coerceIn(0f, 1f)
        layout(side, side) {
            text.placeWithLayer((side - text.width) / 2, (side - text.height) / 2) {
                scaleX = scale
                scaleY = scale
            }
        }
    }
}

/** Unthinned width in px that both sides of the ring and its gap take from the ring's diameter. */
private fun Density.ringInset(ringWidth: Dp): Float = 2 * (ringWidth + RingNumberGap).toPx()

/** How far the strokes and the gap thin so that a number of [diagonal] px fits a ring of [side] px. */
private fun ringStrokeScale(
    side: Float,
    diagonal: Float,
    inset: Float,
): Float = ((side - diagonal) / inset).coerceIn(MIN_STROKE_SCALE, 1f)

/**
 * [template] with `%1$d` (or `%d` if it has no `%1$d`) replaced by [percent] and `%%` by a percent
 * sign. Any other `%` stays, so a stray one can neither throw nor swallow the text after it, as it
 * can in the platform formatters.
 */
internal fun progressText(
    template: String,
    percent: Int,
): String {
    val number = if ("%1\$d" in template) "%1\$d" else "%d"
    return Regex("%%|" + Regex.escape(number)).replace(template) { if (it.value == "%%") "%" else percent.toString() }
}

/** [value] clamped to 0..1; null for null and NaN. */
internal fun progressFraction(value: Float?): Float? = value?.takeUnless { it.isNaN() }?.coerceIn(0f, 1f)

private fun Color.fade(alpha: Float): Color = copy(alpha = this.alpha * alpha)

/** Material's disabled-content alpha, applied to the ring of an unavailable day. */
private const val UNAVAILABLE_ALPHA = 0.38f

/** Thinnest ring strokes in a narrow column, relative to the requested widths. */
private const val MIN_STROKE_SCALE = 0.5f

private val PillFocusRingWidth = 2.dp

/** Keeps the pill taller than wide in wide windows. */
private val MaxPillWidth = 64.dp
private val MinRingSize = 36.dp
private val RingNumberGap = 1.dp
