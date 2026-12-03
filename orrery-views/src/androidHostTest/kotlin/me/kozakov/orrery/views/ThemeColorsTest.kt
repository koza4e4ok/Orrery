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
import java.io.File
import me.kozakov.orrery.views.testtheme.R as TestR

/**
 * The scheme a theme maps to. The test app declares some Material Components attributes itself
 * (module `:orrery-views:test-theme`, no Material Components dependency), so the lookup by name
 * runs as in an app; for the others, the platform's `android:colorPrimary` and
 * `android:colorBackground` stand in through an injected lookup.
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
    fun darkThemeOverlayColorsReplaceTheLightThemes() {
        val light = themed(android.R.style.Theme_Material_Light)
        val overlaid = ContextThemeWrapper(light, android.R.style.ThemeOverlay_Material_Dark)
        val scheme = themeColorScheme(overlaid, platformAttrs)
        assertEquals(overlaid.color(android.R.attr.colorBackground), scheme.surface)
        assertNotEquals(light.color(android.R.attr.colorBackground), scheme.surface)
    }

    @Test
    fun themeWithoutMaterialComponentsAttributesGetsTheBaseline() {
        val scheme = themeColorScheme(themed(android.R.style.Theme_Material_Light))
        assertEquals(lightColorScheme().primary, scheme.primary)
    }

    @Test
    fun appAttributesAreFoundByName() {
        listOf(IS_LIGHT_THEME, "colorPrimary", "colorSurface").forEach { name ->
            assertNotEquals(name, 0, app.resources.getIdentifier(name, "attr", app.packageName))
        }
    }

    @Test
    fun appThemeColorsReplaceTheirRolesByName() {
        // A dark platform parent, made light by the app's isLightTheme.
        val scheme = themeColorScheme(themed(TestR.style.Theme_OrreryTest_Mdc))
        assertEquals(TEAL, scheme.primary)
        assertEquals(CREAM, scheme.surface)
        assertEquals(CREAM, scheme.background)
        assertEquals(lightColorScheme().secondary, scheme.secondary)
        assertEquals(lightColorScheme().onPrimary, scheme.onPrimary)
    }

    @Test
    fun themeOverlayChangesOnlyThePrimary() {
        val base = themed(android.R.style.Theme_Material_Light)
        val scheme = themeColorScheme(ContextThemeWrapper(base, TestR.style.ThemeOverlay_OrreryTest_TealPrimary))
        assertEquals(TEAL, scheme.primary)
        assertNotEquals(lightColorScheme().primary, scheme.primary)
        assertEquals(lightColorScheme().secondary, scheme.secondary)
        assertEquals(lightColorScheme().surface, scheme.surface)
    }

    // Gradle runs the host tests in the module directory.
    @Test
    fun keepFileListsEveryAttributeLookedUpByName() {
        val xml = File("src/androidMain/res/raw/orrery_views_keep.xml").readText()
        val kept =
            Regex("""tools:keep="([^"]*)"""")
                .find(xml)
                ?.groupValues
                ?.get(1)
                .orEmpty()
                .split(',')
                .map { it.trim().removePrefix("@attr/") }
        assertEquals(THEME_ATTR_NAMES.sorted(), kept.sorted())
    }

    private companion object {
        // The colours of the test-theme module's themes.
        val TEAL = Color(0xFF00796B)
        val CREAM = Color(0xFFFFF8E1)
    }
}
