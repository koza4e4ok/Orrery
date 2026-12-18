package me.kozakov.orrery.sample

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { SampleApp() }
    }
}

private enum class Destination(
    val label: String,
    val icon: ImageVector,
) {
    Agenda("Agenda", Icons.Filled.DateRange),
    Trips("Trips", Icons.Filled.Place),
    Habits("Habits", Icons.Filled.CheckCircle),
    Almanac("Almanac", Icons.Filled.Star),
    Pickers("Pickers", Icons.Filled.Edit),

    // The experimental masked date and month input fields (#198).
    Inputs("Inputs", Icons.Filled.Create),
    Zoom("Zoom", Icons.Filled.Search),

    // Opens ViewsDemoActivity: OrreryCalendarView in an XML layout (#141).
    ViewsXml("Views (XML)", Icons.AutoMirrored.Filled.List),
}

@Composable
private fun SampleApp() {
    val darkTheme = isSystemInDarkTheme()
    val context = LocalContext.current
    val colorScheme =
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> {
                darkColorScheme()
            }

            else -> {
                lightColorScheme()
            }
        }
    MaterialTheme(colorScheme = colorScheme) {
        var screen by rememberSaveable { mutableIntStateOf(0) }
        Scaffold(
            // Exposes testTags as resource ids so the :baselineprofile UiAutomator journeys can find them.
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            bottomBar = {
                NavigationBar {
                    Destination.entries.forEachIndexed { index, destination ->
                        NavigationBarItem(
                            selected = screen == index,
                            onClick = {
                                if (destination == Destination.ViewsXml) {
                                    context.startActivity(Intent(context, ViewsDemoActivity::class.java))
                                } else {
                                    screen = index
                                }
                            },
                            // The label names the tab; an icon description would make TalkBack say it twice.
                            icon = { Icon(destination.icon, contentDescription = null) },
                            // One line that shrinks at large font scales instead of breaking mid-word.
                            label = {
                                Text(
                                    destination.label,
                                    maxLines = 1,
                                    autoSize =
                                        TextAutoSize.StepBased(
                                            minFontSize = 8.sp,
                                            maxFontSize = LocalTextStyle.current.fontSize,
                                        ),
                                )
                            },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (screen) {
                    0 -> AgendaScreen()
                    1 -> TripsScreen()
                    2 -> HabitsScreen()
                    3 -> AlmanacScreen()
                    4 -> PickersScreen()
                    5 -> InputFieldsScreen()
                    else -> YearZoomScreen()
                }
            }
        }
    }
}
