package me.kozakov.orrery.compose.internal

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.compose.CalendarDefaults
import me.kozakov.orrery.compose.MiniMonth

/**
 * The default year cell of the year/month transition host. It lives here because the
 * holder class the Compose compiler generates for it is public on the JVM, and this
 * package stays out of the ABI dumps.
 */
internal val DefaultYearMonthCell: @Composable BoxScope.(YearMonth) -> Unit = { CalendarDefaults.MiniMonth(it) }
