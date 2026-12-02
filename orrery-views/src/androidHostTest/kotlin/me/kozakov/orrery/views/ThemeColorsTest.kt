package me.kozakov.orrery.views

import android.content.Context
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The scheme a theme maps to. The test app has no Material Components attributes, so the
 * platform's `android:colorPrimary` and `android:colorBackground` stand in for them.
 */
@RunWith(AndroidJUnit4::class)
class ThemeColorsTest {
    private val app: Context = ApplicationProvider.getApplicationContext()

    private fun themed(theme: Int) = ContextThemeWrapper(app, theme)

    private val noAttrs: (String) -> Int = { 0 }

    private val platformAttrs: (String) -> Int = {
        when (it) {
            "colorPrimary" -> android.R.attr.colorPrimary
            "colorSurface" -> android.R.attr.colorBackground
            else -> 0
        }
    }

    private fun Context.color(attr: Int): Color {
        val value = TypedValue()
        theme.resolveAttribute(attr, value, true)
        return Color(if (value.resourceId != 0) getColor(value.resourceId) else value.data)
    }

    @Test
    fun lightThemeUsesTheLightBaseline() {
        val scheme = themeColorScheme(themed(android.R.style.Theme_Material_Light), noAttrs)
        assertEquals(lightColorScheme().surface, scheme.surface)
    }

    @Test
    fun darkThemeUsesTheDarkBaseline() {
        val scheme = themeColorScheme(themed(android.R.style.Theme_Material), noAttrs)
        assertEquals(darkColorScheme().surface, scheme.surface)
    }

    @Test
    @Config(qualifiers = "night")
    fun dayNightThemeInNightModeIsDark() {
        val scheme = themeColorScheme(themed(android.R.style.Theme_DeviceDefault_DayNight), noAttrs)
        assertEquals(darkColorScheme().surface, scheme.surface)
    }

    @Test
    @Config(qualifiers = "notnight")
    fun dayNightThemeInDayModeIsLight() {
        val scheme = themeColorScheme(themed(android.R.style.Theme_DeviceDefault_DayNight), noAttrs)
        assertEquals(lightColorScheme().surface, scheme.surface)
    }

    @Test
    fun themeColorsReplaceTheirRoles() {
        val context = themed(android.R.style.Theme_Material_Light)
        val scheme = themeColorScheme(context, platformAttrs)
        assertEquals(context.color(android.R.attr.colorPrimary), scheme.primary)
        assertEquals(context.color(android.R.attr.colorBackground), scheme.surface)
        assertEquals(context.color(android.R.attr.colorBackground), scheme.background)
        assertEquals(lightColorScheme().secondary, scheme.secondary)
    }

    @Test
    fun darkThemeOverlayOnALightThemeIsDark() {
        val light = themed(android.R.style.Theme_Material_Light)
        val overlaid = ContextThemeWrapper(light, android.R.style.ThemeOverlay_Material_Dark)
        val scheme = themeColorScheme(overlaid, platformAttrs)
        assertEquals(darkColorScheme().secondary, scheme.secondary)
        assertEquals(overlaid.color(android.R.attr.colorBackground), scheme.surface)
        assertNotEquals(light.color(android.R.attr.colorBackground), scheme.surface)
    }

    @Test
    fun appWithoutMaterialComponentsGetsTheBaseline() {
        val scheme = themeColorScheme(themed(android.R.style.Theme_Material_Light))
        assertEquals(lightColorScheme().primary, scheme.primary)
    }
}
