package me.kozakov.orrery.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.core.CalendarDay
import me.kozakov.orrery.core.DayInfo
import me.kozakov.orrery.core.DayPosition
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.OutDateStyle
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class StylesSnapshotTest {
    @get:Rule val rule = createComposeRule()

    private fun setThemedContent(
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            MaterialTheme(
                colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
            ) {
                Surface {
                    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                        content()
                    }
                }
            }
        }
    }

    @Composable
    private fun july(): CalendarState =
        rememberCalendarState(
            startMonth = YearMonth(2026, 7),
            endMonth = YearMonth(2026, 7),
            firstVisibleMonth = YearMonth(2026, 7),
            firstDayOfWeek = DayOfWeek.MONDAY,
        )

    @Suppress("TestFunctionName")
    @Composable
    private fun UnavailableCalendar() {
        val selection =
            rememberCalendarSelectionState(
                mode = SelectionMode.Range(),
                initialSelection =
                    Selection(
                        rangeStart = LocalDate(2026, 7, 6),
                        rangeEnd = LocalDate(2026, 7, 10),
                    ),
                disabled =
                    DisabledDates {
                        daysOfWeek(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                        range(LocalDate(2026, 7, 20)..LocalDate(2026, 7, 24))
                    },
            )
        HorizontalCalendar(
            state = july(),
            dayContent = { day ->
                DefaultDay(
                    day = day,
                    selectionState = selection,
                    today = LocalDate(2026, 7, 15),
                    animateSelection = false,
                )
            },
        )
    }

    @Suppress("TestFunctionName")
    @Composable
    private fun StyledCalendar(shapes: CalendarDayShapes) {
        val selection =
            rememberCalendarSelectionState(
                mode = SelectionMode.Single(),
                initialSelection = Selection(single = LocalDate(2026, 7, 8)),
            )
        HorizontalCalendar(
            state = july(),
            dayContent = { day ->
                DefaultDay(
                    day = day,
                    selectionState = selection,
                    shapes = shapes,
                    today = LocalDate(2026, 7, 15),
                    animateSelection = false,
                )
            },
        )
    }

    @Test
    fun unavailableLight() {
        setThemedContent { UnavailableCalendar() }
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "+night")
    fun unavailableDark() {
        setThemedContent { UnavailableCalendar() }
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun unavailableRtl() {
        setThemedContent(layoutDirection = LayoutDirection.Rtl) { UnavailableCalendar() }
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun roundedShapes() {
        setThemedContent {
            StyledCalendar(
                CalendarDefaults.dayShapes(
                    dayShape = RoundedCornerShape(12.dp),
                    selectedShape = RoundedCornerShape(8.dp),
                ),
            )
        }
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun todayFilledCircle() {
        setThemedContent {
            StyledCalendar(CalendarDefaults.dayShapes(todayIndicator = TodayIndicator.FilledCircle))
        }
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun todayUnderline() {
        setThemedContent {
            StyledCalendar(CalendarDefaults.dayShapes(todayIndicator = TodayIndicator.Underline))
        }
        rule.onRoot().captureRoboImage()
    }

    @Suppress("TestFunctionName")
    @Composable
    private fun GalaxyStyleSample() {
        val dark = isSystemInDarkTheme()
        val surface = if (dark) Color(0xFF003D33) else Color(0xFF00695C)
        val onSurface = if (dark) Color(0xFFE0F2F1) else Color.White
        val accent = if (dark) Color(0xFF80CBC4) else Color(0xFFB2DFDB)
        val selectedContainer = if (dark) Color(0xFF80CBC4) else Color.White
        val selectedContent = if (dark) Color(0xFF00251A) else Color(0xFF00695C)
        val planetsPalette =
            if (dark) {
                listOf(Color(0xFFE6EE9C), Color(0xFF80D8FF), Color(0xFFF8BBD0))
            } else {
                listOf(Color(0xFFDCE775), Color(0xFF80D8FF), Color(0xFFF48FB1))
            }
        val schemeCounts = mapOf(3 to 1, 6 to 2, 9 to 3, 13 to 1, 14 to 2, 15 to 3, 18 to 3, 25 to 2, 27 to 3)
        val angles = floatArrayOf(-10f, -140f, 100f)
        val selectedDate = LocalDate(2026, 3, 18)
        val selection =
            rememberCalendarSelectionState(
                mode = SelectionMode.Single(),
                initialSelection = Selection(single = selectedDate),
            )
        val orbitDecorator =
            object : DayDecorator {
                override val layer: DecoratorLayer = DecoratorLayer.Over

                override fun DrawScope.draw(day: CalendarDay) {
                    if (day.position != DayPosition.MonthDate || selection.isSelected(day.date)) return
                    val count = schemeCounts[day.date.day] ?: return
                    val diameter = min(size.width, size.height)
                    val planetRadiusPx = 3.6.dp.toPx()
                    val haloPx = 0.75.dp.toPx()
                    val orbitRadius = (diameter * 0.40f).coerceAtMost(diameter / 2f - planetRadiusPx - haloPx)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = onSurface,
                        radius = orbitRadius,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                    planetsPalette.take(count).forEachIndexed { index, planetColor ->
                        val rad = angles[index] * (PI / 180.0)
                        val pos =
                            Offset(
                                center.x + (orbitRadius * cos(rad)).toFloat(),
                                center.y + (orbitRadius * sin(rad)).toFloat(),
                            )
                        drawCircle(color = surface, radius = planetRadiusPx + haloPx, center = pos)
                        drawCircle(color = planetColor, radius = planetRadiusPx, center = pos)
                    }
                }
            }
        val colors =
            CalendarDefaults.dayColors(
                containerColor = Color.Transparent,
                contentColor = onSurface,
                todayContentColor = onSurface,
                todayIndicatorColor = accent,
                selectedContainerColor = selectedContainer,
                selectedContentColor = selectedContent,
                outDateContentColor = onSurface.copy(alpha = 0f),
                labelColor = onSurface.copy(alpha = 0.85f),
                holidayLabelColor = accent,
                weekendContentColor = onSurface,
            )
        val shapes =
            CalendarDefaults.dayShapes(
                dayShape = CircleShape,
                selectedShape = CircleShape,
                todayIndicator = TodayIndicator.None,
            )
        Surface(
            modifier = Modifier.width(360.dp),
            color = surface,
            contentColor = onSurface,
        ) {
            HorizontalCalendar(
                state =
                    rememberCalendarState(
                        startMonth = YearMonth(2026, 3),
                        endMonth = YearMonth(2026, 3),
                        firstVisibleMonth = YearMonth(2026, 3),
                        firstDayOfWeek = DayOfWeek.SUNDAY,
                    ),
                weekHeader = { days ->
                    CalendarDefaults.WeekHeader(daysOfWeek = days, contentColor = onSurface)
                },
                dayContent = { day ->
                    DefaultDay(
                        day = day,
                        selectionState = selection,
                        today = LocalDate(2026, 3, 15),
                        colors = colors,
                        shapes = shapes,
                        showOutDates = false,
                        animateSelection = false,
                        decorators = listOf(orbitDecorator),
                    )
                },
            )
        }
    }

    @Suppress("TestFunctionName")
    @Composable
    private fun FullScreenColorfulStyleSample() {
        val dark = isSystemInDarkTheme()
        val scheme = MaterialTheme.colorScheme
        val barPalette =
            if (dark) {
                listOf(Color(0xFF81C784), Color(0xFFFFB74D), Color(0xFFF48FB1), Color(0xFF64B5F6))
            } else {
                listOf(Color(0xFF2E7D32), Color(0xFFE65100), Color(0xFFC2185B), Color(0xFF1565C0))
            }
        val schemeCounts = mapOf(3 to 1, 6 to 2, 9 to 3, 13 to 1, 14 to 2, 15 to 3, 18 to 3, 25 to 2, 27 to 3)
        val subtitles =
            mapOf(
                3 to DayInfo(label = "元宵", isHoliday = true),
                6 to DayInfo(label = "惊蛰"),
                15 to DayInfo(label = "廿七"),
                18 to DayInfo(label = "三十"),
                20 to DayInfo(label = "春分", isHoliday = true),
                25 to DayInfo(label = "初七"),
                27 to DayInfo(label = "初九"),
            )
        val today = LocalDate(2026, 3, 15)
        val selectedDate = LocalDate(2026, 3, 18)
        HorizontalCalendar(
            state =
                rememberCalendarState(
                    startMonth = YearMonth(2026, 3),
                    endMonth = YearMonth(2026, 3),
                    firstVisibleMonth = YearMonth(2026, 3),
                    firstDayOfWeek = DayOfWeek.SUNDAY,
                    outDateStyle = OutDateStyle.EndOfGrid,
                ),
            modifier = Modifier.width(360.dp).height(640.dp),
            rowHeight = CalendarRowHeight.FillViewport(minRowHeight = 56.dp),
            dayContent = { day ->
                val inMonth = day.position == DayPosition.MonthDate
                val isToday = day.date == today
                val isSelected = day.date == selectedDate
                val info =
                    if (inMonth) {
                        subtitles[day.date.day] ?: DayInfo(
                            label = "初${(day.date.day % 9) + 1}",
                        )
                    } else {
                        DayInfo(label = "初一")
                    }
                val bars = if (inMonth) barPalette.take(schemeCounts[day.date.day] ?: 0) else emptyList()
                val containerColor =
                    when {
                        isSelected -> scheme.secondaryContainer
                        isToday && inMonth -> scheme.primaryContainer.copy(alpha = 0.35f)
                        else -> Color.Transparent
                    }
                val numberColor =
                    when {
                        !inMonth -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
                        isSelected -> scheme.onSecondaryContainer
                        isToday -> scheme.primary
                        else -> scheme.onSurface
                    }
                val subtitleColor =
                    when {
                        !inMonth -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
                        info.isHoliday -> scheme.tertiary
                        isSelected -> scheme.onSecondaryContainer.copy(alpha = 0.85f)
                        else -> scheme.onSurfaceVariant
                    }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .border(
                                0.5.dp,
                                scheme.outlineVariant.copy(alpha = if (dark) 0.45f else 0.5f),
                                RectangleShape,
                            ).background(containerColor)
                            .padding(horizontal = 3.dp, vertical = 4.dp),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.TopCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = day.date.day.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = numberColor,
                            maxLines = 1,
                        )
                        info.label?.let { subtitle ->
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (bars.isNotEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            bars.forEach { barColor ->
                                Box(
                                    modifier =
                                        Modifier
                                            .width(14.dp)
                                            .height(4.dp)
                                            .background(barColor, RoundedCornerShape(1.dp)),
                                )
                            }
                        }
                    }
                }
            },
        )
    }

    @Test
    fun galaxyStyleLight() {
        setThemedContent { GalaxyStyleSample() }
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "+night")
    fun galaxyStyleDark() {
        setThemedContent { GalaxyStyleSample() }
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(fontScale = 1.5f)
    fun galaxyStyleLargeFont() {
        setThemedContent { GalaxyStyleSample() }
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun fullScreenColorfulStyleLight() {
        setThemedContent { FullScreenColorfulStyleSample() }
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "+night")
    fun fullScreenColorfulStyleDark() {
        setThemedContent { FullScreenColorfulStyleSample() }
        rule.onRoot().captureRoboImage()
    }

    @Test
    @Config(fontScale = 1.3f)
    fun fullScreenColorfulStyleLargeFont() {
        setThemedContent { FullScreenColorfulStyleSample() }
        rule.onRoot().captureRoboImage()
    }
}
