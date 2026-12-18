package me.kozakov.orrery.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import me.kozakov.orrery.compose.CalendarDayColors
import me.kozakov.orrery.compose.CalendarDayShapes
import me.kozakov.orrery.compose.CalendarDefaults
import me.kozakov.orrery.compose.CalendarRowHeight
import me.kozakov.orrery.compose.CalendarSelectionState
import me.kozakov.orrery.compose.CalendarState
import me.kozakov.orrery.compose.DayDecorator
import me.kozakov.orrery.compose.DecoratorLayer
import me.kozakov.orrery.compose.DefaultDay
import me.kozakov.orrery.compose.HorizontalCalendar
import me.kozakov.orrery.compose.TodayIndicator
import me.kozakov.orrery.core.CalendarDay
import me.kozakov.orrery.core.CalendarEvent
import me.kozakov.orrery.core.DayInfo
import me.kozakov.orrery.core.DayInfoProvider
import me.kozakov.orrery.core.DayPosition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// The Galaxy and Full-screen colourful Almanac styles from the Android sample (#143,
// sample/.../AlmanacCalendarStyles.kt), ported to the web demo with public API only. The demo
// always uses the light colour scheme, so only the light palettes are here, and dates are
// formatted with kotlinx-datetime instead of java.time.

/** WCAG AA palette of the Galaxy (solar orbit) style: Material Teal 800 with white (6.68:1). */
@Immutable
internal data class GalaxyPalette(
    val surface: Color,
    val onSurface: Color,
    val accent: Color,
    val selectedContainer: Color,
    val selectedContent: Color,
    val inRangeContainer: Color,
    val planetColors: List<Color>,
)

internal val GalaxyLightPalette =
    GalaxyPalette(
        surface = Color(0xFF00695C),
        onSurface = Color.White,
        accent = Color(0xFFB2DFDB),
        selectedContainer = Color.White,
        selectedContent = Color(0xFF00695C),
        inRangeContainer = Color.White.copy(alpha = 0.22f),
        // All three planet hues exceed 3.0:1 non-text contrast against #00695C (4.95, 4.15, 4.10).
        planetColors = listOf(Color(0xFFDCE775), Color(0xFF80D8FF), Color(0xFFF8BBD0)),
    )

private val GalaxyPlanetAnglesDegrees: FloatArray = floatArrayOf(-10f, -140f, 100f)

private val FullScreenSchemePalette =
    listOf(
        Color(0xFF2E7D32),
        Color(0xFFE65100),
        Color(0xFFC2185B),
        Color(0xFF1565C0),
        Color(0xFF6A1B9A),
        Color(0xFF00838F),
    )

private val FullScreenCellMinHeight: Dp = 56.dp

/** English full date, for example "Wednesday, July 8, 2026". */
private val FullDateFormat =
    LocalDate.Format {
        dayOfWeek(DayOfWeekNames.ENGLISH_FULL)
        chars(", ")
        monthName(MonthNames.ENGLISH_FULL)
        char(' ')
        day(padding = Padding.NONE)
        chars(", ")
        year()
    }

/** English medium date, for example "Jul 8, 2026". */
private val CompactDateFormat =
    LocalDate.Format {
        monthName(MonthNames.ENGLISH_ABBREVIATED)
        char(' ')
        day(padding = Padding.NONE)
        chars(", ")
        year()
    }

@Composable
private fun galaxyDayColors(palette: GalaxyPalette): CalendarDayColors =
    CalendarDefaults.dayColors(
        containerColor = Color.Transparent,
        contentColor = palette.onSurface,
        todayContentColor = palette.onSurface,
        todayIndicatorColor = palette.accent,
        selectedContainerColor = palette.selectedContainer,
        selectedContentColor = palette.selectedContent,
        inRangeContainerColor = palette.inRangeContainer,
        inRangeContentColor = palette.onSurface,
        outDateContentColor = palette.onSurface.copy(alpha = 0f),
        unavailableContentColor = palette.onSurface.copy(alpha = 0.38f),
        labelColor = palette.onSurface.copy(alpha = 0.85f),
        holidayLabelColor = palette.accent,
        focusedBorderColor = palette.onSurface,
        hoverContainerColor = palette.onSurface.copy(alpha = 0.12f),
        weekendContentColor = palette.onSurface,
    )

private val GalaxyDayShapes: CalendarDayShapes =
    CalendarDefaults.dayShapes(
        dayShape = CircleShape,
        selectedShape = CircleShape,
        todayIndicator = TodayIndicator.None,
    )

/**
 * 0..3 planet colours for [date]: one per event (up to three), otherwise fixed showcase
 * highlights so the month shows 1-, 2- and 3-planet orbits.
 */
internal fun galaxyPlanetsFor(
    date: LocalDate,
    events: Map<LocalDate, List<CalendarEvent<Nothing>>>,
    palette: GalaxyPalette,
): List<Color> {
    val eventCount = events[date].orEmpty().size
    val count =
        when {
            eventCount > 0 -> eventCount.coerceAtMost(GalaxyPlanetAnglesDegrees.size)
            date.day % 9 == 0 -> 3
            date.day % 5 == 0 -> 2
            date.day % 4 == 0 -> 1
            else -> 0
        }
    return palette.planetColors.take(count)
}

/**
 * An orbit ring with up to three planets at -10°, -140° and +100°, drawn in [DefaultDay]'s
 * unclipped [DecoratorLayer.Over] pass. Skipped on selected days so the selection pill stays clean.
 */
internal fun galaxyOrbitDecorator(
    isSelected: (LocalDate) -> Boolean,
    planetsFor: (LocalDate) -> List<Color>,
    orbitColor: Color,
    haloColor: Color,
    orbitStrokeWidth: Dp = 1.2.dp,
    planetRadius: Dp = 3.6.dp,
    haloStrokeWidth: Dp = 0.75.dp,
): DayDecorator =
    object : DayDecorator {
        override val layer: DecoratorLayer = DecoratorLayer.Over

        override fun DrawScope.draw(day: CalendarDay) {
            if (day.position != DayPosition.MonthDate || isSelected(day.date)) return
            val planets = planetsFor(day.date)
            if (planets.isEmpty()) return

            val diameter = min(size.width, size.height)
            val planetRadiusPx = planetRadius.toPx()
            val haloPx = haloStrokeWidth.toPx()
            val maxRadius = (diameter / 2f - planetRadiusPx - haloPx).coerceAtLeast(0f)
            val orbitRadius = (diameter * 0.40f).coerceAtMost(maxRadius)
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = orbitColor,
                radius = orbitRadius,
                center = center,
                style = Stroke(width = orbitStrokeWidth.toPx()),
            )
            planets.take(GalaxyPlanetAnglesDegrees.size).forEachIndexed { index, planetColor ->
                val radians = GalaxyPlanetAnglesDegrees[index] * (PI / 180.0)
                val planetCenter =
                    Offset(
                        center.x + (orbitRadius * cos(radians)).toFloat(),
                        center.y + (orbitRadius * sin(radians)).toFloat(),
                    )
                drawCircle(color = haloColor, radius = planetRadiusPx + haloPx, center = planetCenter)
                drawCircle(color = planetColor, radius = planetRadiusPx, center = planetCenter)
            }
        }
    }

@Composable
@Suppress("LongParameterList")
internal fun GalaxyDayCell(
    day: CalendarDay,
    today: LocalDate,
    selection: CalendarSelectionState,
    info: DayInfo?,
    palette: GalaxyPalette,
    planets: List<Color>,
    decorators: List<DayDecorator>,
    onClick: (CalendarDay) -> Unit,
) {
    val markerSuffix =
        when (planets.size) {
            0 -> ""
            1 -> ", 1 marker"
            else -> ", ${planets.size} markers"
        }
    DefaultDay(
        day = day,
        selectionState = selection,
        today = today,
        colors = galaxyDayColors(palette),
        shapes = GalaxyDayShapes,
        info = info,
        showOutDates = false,
        decorators = decorators,
        onClick = onClick,
        describeDay = { announcement -> announcement.contentDescription + markerSuffix },
    )
}

/** 0..3 scheme bar colours for [date]: the events' own colours, else fixed showcase highlights. */
internal fun fullScreenSchemeColorsFor(
    date: LocalDate,
    events: Map<LocalDate, List<CalendarEvent<Nothing>>>,
): List<Color> {
    val palette = FullScreenSchemePalette
    val dayEvents = events[date].orEmpty()
    if (dayEvents.isNotEmpty()) {
        return dayEvents.take(3).mapIndexed { index, event ->
            event.colorArgb?.let(::Color) ?: palette[(date.day + index) % palette.size]
        }
    }
    val count =
        when {
            date.day % 9 == 0 -> 3
            date.day % 5 == 0 -> 2
            date.day % 3 == 0 -> 1
            else -> 0
        }
    if (count == 0) return emptyList()
    val offset = date.day % palette.size
    return List(count) { idx -> palette[(offset + idx) % palette.size] }
}

/**
 * A viewport-filling six-row month grid after CalendarView's Full-screen colourful calendar:
 * hairline cell borders, the day number over its almanac or holiday label, and up to three
 * colour bars in the bottom-right corner. Needs a bounded height.
 */
@Composable
internal fun FullScreenColorfulCalendar(
    state: CalendarState,
    today: LocalDate,
    selection: CalendarSelectionState,
    provider: DayInfoProvider,
    events: Map<LocalDate, List<CalendarEvent<Nothing>>>,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalCalendar(
        state = state,
        modifier = modifier.fillMaxSize(),
        rowHeight = CalendarRowHeight.FillViewport(minRowHeight = FullScreenCellMinHeight),
        dayContent = { day ->
            val info = remember(day.date, provider) { provider.info(day.date) }
            val schemeColors = remember(day.date, events) { fullScreenSchemeColorsFor(day.date, events) }
            FullScreenColorfulDayCell(
                day = day,
                today = today,
                selection = selection,
                info = info,
                schemeColors = schemeColors,
                onClick = onDayClick,
            )
        },
    )
}

@Composable
private fun FullScreenColorfulDayCell(
    day: CalendarDay,
    today: LocalDate,
    selection: CalendarSelectionState,
    info: DayInfo?,
    schemeColors: List<Color>,
    onClick: (LocalDate) -> Unit,
) {
    val inMonth = day.position == DayPosition.MonthDate
    val isToday = day.date == today
    val isSelected = selection.isSelected(day.date)
    val isInRange = selection.isInRange(day.date)
    val available = !selection.isDisabled(day.date)
    val scheme = MaterialTheme.colorScheme

    val containerColor =
        when {
            isSelected -> scheme.secondaryContainer
            isInRange -> scheme.secondaryContainer.copy(alpha = 0.45f)
            isToday && inMonth -> scheme.primaryContainer.copy(alpha = 0.35f)
            else -> Color.Transparent
        }
    val primaryTextColor =
        when {
            !available -> scheme.onSurface.copy(alpha = 0.38f)
            !inMonth -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
            isSelected -> scheme.onSecondaryContainer
            isToday -> scheme.primary
            else -> scheme.onSurface
        }
    val subtitleColor =
        when {
            !available -> scheme.onSurface.copy(alpha = 0.30f)
            !inMonth -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
            info?.isHoliday == true -> scheme.tertiary
            isSelected -> scheme.onSecondaryContainer.copy(alpha = 0.85f)
            else -> scheme.onSurfaceVariant
        }
    val borderColor = scheme.outlineVariant.copy(alpha = 0.5f)

    val description =
        remember(day.date, info, schemeColors.size) {
            buildFullScreenDayDescription(day.date, info, schemeColors.size)
        }
    val stateText =
        remember(isSelected, isToday, info?.isHoliday, available) {
            buildList {
                if (isSelected) add("Selected")
                if (isToday) add("Today")
                if (info?.isHoliday == true) add("Holiday")
                if (!available) add("Unavailable")
            }.joinToString(", ")
        }

    Box(
        Modifier
            .fillMaxSize()
            .border(width = 0.5.dp, color = borderColor, shape = RectangleShape)
            .background(containerColor)
            .selectable(
                selected = isSelected,
                enabled = available,
                role = Role.Button,
                onClick = {
                    selection.click(day.date)
                    onClick(day.date)
                },
            ).semantics(mergeDescendants = true) {
                contentDescription = description
                if (stateText.isNotEmpty()) stateDescription = stateText
                if (!available) disabled()
            }.padding(horizontal = 3.dp, vertical = 4.dp),
    ) {
        Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = day.date.day.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                color = primaryTextColor,
                maxLines = 1,
            )
            val subtitle = info?.label
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (schemeColors.isNotEmpty()) {
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.End,
            ) {
                schemeColors.take(3).forEach { barColor ->
                    Box(
                        Modifier
                            .width(14.dp)
                            .height(4.dp)
                            .background(
                                color = if (inMonth) barColor else barColor.copy(alpha = 0.38f),
                                shape = RoundedCornerShape(1.dp),
                            ),
                    )
                }
            }
        }
    }
}

private fun buildFullScreenDayDescription(
    date: LocalDate,
    info: DayInfo?,
    markerCount: Int,
): String =
    buildList {
        add(FullDateFormat.format(date))
        info?.label?.takeIf { it.isNotBlank() }?.let(::add)
        when (markerCount) {
            0 -> Unit
            1 -> add("1 marker")
            else -> add("$markerCount markers")
        }
    }.joinToString(", ")

/** One line under the full-screen grid: the active date, its label and its event count. */
@Composable
internal fun FullScreenSummaryBar(
    activeDate: LocalDate,
    info: DayInfo?,
    eventCount: Int,
    selection: String,
) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider()
            val extra =
                buildList {
                    info?.label?.takeIf { it.isNotBlank() }?.let(::add)
                    if (eventCount > 0) add(if (eventCount == 1) "1 event" else "$eventCount events")
                }.joinToString(" · ")
            val dateLabel = CompactDateFormat.format(activeDate)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text(
                    text = if (extra.isNotEmpty()) "$dateLabel · $extra" else dateLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    selection,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
