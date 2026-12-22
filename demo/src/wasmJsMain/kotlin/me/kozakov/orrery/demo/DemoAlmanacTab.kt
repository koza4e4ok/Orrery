package me.kozakov.orrery.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import me.kozakov.orrery.calendars.hijri.HijriDate
import me.kozakov.orrery.calendars.hijri.HijriDayInfoProvider
import me.kozakov.orrery.calendars.hijri.HijriStrings
import me.kozakov.orrery.calendars.persian.PersianDate
import me.kozakov.orrery.calendars.persian.PersianDayInfoProvider
import me.kozakov.orrery.calendars.persian.PersianStrings
import me.kozakov.orrery.compose.CalendarDefaults
import me.kozakov.orrery.compose.CalendarNavHeader
import me.kozakov.orrery.compose.DefaultDay
import me.kozakov.orrery.compose.HorizontalCalendar
import me.kozakov.orrery.compose.MonthYearPicker
import me.kozakov.orrery.compose.rememberCalendarSelectionState
import me.kozakov.orrery.compose.rememberCalendarState
import me.kozakov.orrery.core.CalendarEvent
import me.kozakov.orrery.core.DayInfoProvider
import me.kozakov.orrery.core.OutDateStyle
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionMode
import me.kozakov.orrery.core.payloadAs
import me.kozakov.orrery.lunar.ChineseVariant
import me.kozakov.orrery.lunar.LunarDayInfoProvider
import me.kozakov.orrery.lunar.LunarDayMetadata
import me.kozakov.orrery.lunar.displayName

internal enum class AlmanacSystem(
    val label: String,
) {
    Lunar("Lunar"),
    Hijri("Hijri"),
    Persian("Persian"),
}

/** How the Almanac month grid is drawn: Galaxy and Full-screen come from the Android sample (#143). */
internal enum class AlmanacStyle(
    val label: String,
) {
    Default("Default"),
    Galaxy("Galaxy"),
    FullScreen("Full-screen"),
}

internal enum class AlmanacSelection(
    val label: String,
    val mode: SelectionMode,
) {
    Single("Single", SelectionMode.Single()),
    Multi("Multiple", SelectionMode.Multi()),
    Range("Range", SelectionMode.Range()),
    Week("Week", SelectionMode.Week()),
    Month("Month", SelectionMode.Month()),
}

/**
 * A month grid labelled with Chinese lunar dates and solar terms, Hijri or Persian dates and
 * US holidays, every selection mode, a month-and-year jump, and the default, Galaxy (orbiting
 * event planets) or Full-screen colourful (viewport-filling grid with colour bars) style.
 */
@Composable
internal fun AlmanacTab(
    ui: DemoUiState,
    events: Map<LocalDate, List<CalendarEvent<Nothing>>>,
) {
    val scope = rememberCoroutineScope()
    val provider =
        remember(ui.almanacSystem) {
            when (ui.almanacSystem) {
                AlmanacSystem.Lunar -> LunarDayInfoProvider()
                AlmanacSystem.Hijri -> HijriDayInfoProvider()
                AlmanacSystem.Persian -> PersianDayInfoProvider()
            }
        }
    val labels = remember(provider) { dayInfo + provider }
    val calendarState = rememberCalendarState(firstVisibleMonth = YearMonth(ui.today.year, ui.today.month))
    val selection = rememberCalendarSelectionState(mode = ui.almanacMode.mode)
    SideEffect { TourHooks.almanac = selection }
    var activeDate by remember { mutableStateOf(ui.today) }
    var showJump by remember { mutableStateOf(false) }
    val fullScreen = ui.almanacStyle == AlmanacStyle.FullScreen
    // The full-screen grid always shows six rows, so it fills the same height every month.
    LaunchedEffect(fullScreen) {
        calendarState.outDateStyle = if (fullScreen) OutDateStyle.EndOfGrid else OutDateStyle.EndOfRow
    }

    // FillViewport needs a bounded height, so the full-screen grid takes the rest of the tab
    // instead of scrolling with it.
    val scroll = if (fullScreen) Modifier else Modifier.verticalScroll(rememberScrollState())
    Column(Modifier.fillMaxSize().then(scroll)) {
        Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ChipRow(AlmanacSystem.entries, ui.almanacSystem, { it.label }) { ui.almanacSystem = it }
            ChipRow(AlmanacSelection.entries, ui.almanacMode, { it.label }) { ui.almanacMode = it }
            ChipRow(AlmanacStyle.entries, ui.almanacStyle, { it.label }) { ui.almanacStyle = it }
        }
        val header: @Composable () -> Unit = {
            CalendarNavHeader(
                state = calendarState,
                onTitleClick = { showJump = true },
                expanded = showJump,
                showTodayButton = true,
            )
        }
        when (ui.almanacStyle) {
            AlmanacStyle.Default -> {
                header()
                HorizontalCalendar(state = calendarState) { day ->
                    DefaultDay(
                        day = day,
                        selectionState = selection,
                        today = ui.today,
                        info = labels.info(day.date),
                        onClick = { activeDate = it.date },
                    )
                }
            }
            AlmanacStyle.Galaxy -> {
                val decorators =
                    remember(events, selection) {
                        listOf(
                            galaxyOrbitDecorator(
                                isSelected = { date -> selection.isSelected(date) },
                                planetsFor = { date -> galaxyPlanetsFor(date, events, GalaxyLightPalette) },
                                orbitColor = GalaxyLightPalette.onSurface,
                                haloColor = GalaxyLightPalette.surface,
                            ),
                        )
                    }
                Surface(color = GalaxyLightPalette.surface, contentColor = GalaxyLightPalette.onSurface) {
                    Column {
                        header()
                        HorizontalCalendar(
                            state = calendarState,
                            weekHeader = { days ->
                                CalendarDefaults.WeekHeader(days, contentColor = GalaxyLightPalette.onSurface)
                            },
                        ) { day ->
                            GalaxyDayCell(
                                day = day,
                                today = ui.today,
                                selection = selection,
                                info = labels.info(day.date),
                                palette = GalaxyLightPalette,
                                planets =
                                    remember(day.date, events) {
                                        galaxyPlanetsFor(day.date, events, GalaxyLightPalette)
                                    },
                                decorators = decorators,
                                onClick = { activeDate = it.date },
                            )
                        }
                    }
                }
            }
            AlmanacStyle.FullScreen -> {
                header()
                FullScreenColorfulCalendar(
                    state = calendarState,
                    today = ui.today,
                    selection = selection,
                    provider = labels,
                    events = events,
                    onDayClick = { activeDate = it },
                    modifier = Modifier.weight(1f),
                )
                FullScreenSummaryBar(
                    activeDate = activeDate,
                    info = labels.info(activeDate),
                    eventCount = events[activeDate].orEmpty().size,
                    selection = selection.selection.describe(),
                )
            }
        }
        if (!fullScreen) {
            AlmanacDetails(activeDate, ui.almanacSystem, provider, selection.selection.describe())
        }
    }

    if (showJump) {
        Dialog(onDismissRequest = { showJump = false }) {
            Surface(shape = RoundedCornerShape(24.dp), tonalElevation = 6.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("Jump to month", style = MaterialTheme.typography.titleMedium)
                    val base = YearMonth(ui.today.year, ui.today.month)
                    MonthYearPicker(
                        current = calendarState.firstVisibleMonth,
                        range = base.minus(50, DateTimeUnit.YEAR)..base.plus(50, DateTimeUnit.YEAR),
                        onSelect = { month ->
                            showJump = false
                            scope.launch { calendarState.animateScrollToMonth(month) }
                        },
                        modifier = Modifier.height(300.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlmanacDetails(
    date: LocalDate,
    system: AlmanacSystem,
    provider: DayInfoProvider,
    selection: String,
) {
    val info = provider.info(date)
    val line =
        when (system) {
            AlmanacSystem.Lunar ->
                info?.payloadAs<LunarDayMetadata>()?.let { metadata ->
                    val lunar = metadata.lunarDate
                    val leap = if (lunar.isLeapMonth) " (leap month)" else ""
                    val term = metadata.solarTerm?.let { " · ${it.displayName(ChineseVariant.SIMPLIFIED)}" }.orEmpty()
                    "Lunar month ${lunar.month}$leap, day ${lunar.day} · ${moonPhase(lunar.day)}$term"
                }
            AlmanacSystem.Hijri ->
                info?.payloadAs<HijriDate>()?.let {
                    "Hijri: ${it.day} ${HijriStrings.English.monthNames[it.month - 1]} ${it.year} AH"
                }
            AlmanacSystem.Persian ->
                info?.payloadAs<PersianDate>()?.let {
                    "Persian: ${it.day} ${PersianStrings.English.monthNames[it.month - 1]} ${it.year} AP"
                }
        }
    val holiday = dayInfo.info(date)?.label
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(date.toString(), style = MaterialTheme.typography.titleMedium)
            Text(
                line ?: "Outside the ${system.label} calendar's supported years",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (holiday != null) {
                Text(holiday, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                selection,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun moonPhase(lunarDay: Int): String =
    when (lunarDay) {
        1 -> "new moon"
        in 2..7 -> "waxing crescent"
        8 -> "first quarter"
        in 9..14 -> "waxing gibbous"
        15, 16 -> "full moon"
        in 17..22 -> "waning gibbous"
        23 -> "last quarter"
        else -> "waning crescent"
    }

private fun Selection.describe(): String {
    val start = rangeStart
    val end = rangeEnd
    val picked = single
    return when {
        multi.isNotEmpty() -> "${multi.size} date${if (multi.size == 1) "" else "s"} selected"
        start != null && end != null -> "Selected $start → $end"
        start != null -> "Range starts $start: tap an end date"
        picked != null -> "Selected $picked"
        else -> "Nothing selected"
    }
}
