package me.kozakov.orrery.views

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.util.TypedValue
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The Material 3 color scheme of [context]'s theme: each role whose Material Components
 * attribute (looked up by name, so the module needs no Material Components dependency) the
 * theme sets, the Material 3 baseline for the others. The baseline is dark when the theme's
 * `isLightTheme` (AppCompat's, else the platform's on API 29+) is false, or without either
 * attribute when [context] is in night mode.
 *
 * A Material Components 2 or AppCompat theme defines only some of these attributes (e.g.
 * `colorPrimary`, `colorSecondary`, `colorSurface`), so only those roles change; the others
 * keep the baseline's values.
 *
 * [attrId] maps an attribute name to its id, 0 when the app has none; tests replace it. The
 * names are kept through resource shrinking by `res/raw/orrery_views_keep.xml`, which must list
 * every name of [THEME_ATTR_NAMES].
 */
internal fun themeColorScheme(
    context: Context,
    attrId: (String) -> Int = context::appAttrId,
): ColorScheme {
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    val light =
        context.themeBoolean(attrId(IS_LIGHT_THEME))
            ?: context.platformIsLightTheme()
            ?: (night != Configuration.UI_MODE_NIGHT_YES)
    val baseline = if (light) lightColorScheme() else darkColorScheme()
    return COLOR_ROLES.fold(baseline) { scheme, (name, role) ->
        context.themeColor(attrId(name))?.let { scheme.role(it) } ?: scheme
    }
}

internal const val IS_LIGHT_THEME = "isLightTheme"

/** Material Components theme attributes and the color scheme role each one sets. */
private val COLOR_ROLES: List<Pair<String, ColorScheme.(Color) -> ColorScheme>> =
    listOf(
        "colorPrimary" to { copy(primary = it) },
        "colorOnPrimary" to { copy(onPrimary = it) },
        "colorPrimaryContainer" to { copy(primaryContainer = it) },
        "colorOnPrimaryContainer" to { copy(onPrimaryContainer = it) },
        "colorPrimaryInverse" to { copy(inversePrimary = it) },
        "colorSecondary" to { copy(secondary = it) },
        "colorOnSecondary" to { copy(onSecondary = it) },
        "colorSecondaryContainer" to { copy(secondaryContainer = it) },
        "colorOnSecondaryContainer" to { copy(onSecondaryContainer = it) },
        "colorTertiary" to { copy(tertiary = it) },
        "colorOnTertiary" to { copy(onTertiary = it) },
        "colorTertiaryContainer" to { copy(tertiaryContainer = it) },
        "colorOnTertiaryContainer" to { copy(onTertiaryContainer = it) },
        "colorOnBackground" to { copy(onBackground = it) },
        "colorSurface" to { copy(surface = it, background = it) },
        "colorOnSurface" to { copy(onSurface = it) },
        "colorSurfaceVariant" to { copy(surfaceVariant = it) },
        "colorOnSurfaceVariant" to { copy(onSurfaceVariant = it) },
        "colorSurfaceInverse" to { copy(inverseSurface = it) },
        "colorOnSurfaceInverse" to { copy(inverseOnSurface = it) },
        "colorSurfaceBright" to { copy(surfaceBright = it) },
        "colorSurfaceDim" to { copy(surfaceDim = it) },
        "colorSurfaceContainerLowest" to { copy(surfaceContainerLowest = it) },
        "colorSurfaceContainerLow" to { copy(surfaceContainerLow = it) },
        "colorSurfaceContainer" to { copy(surfaceContainer = it) },
        "colorSurfaceContainerHigh" to { copy(surfaceContainerHigh = it) },
        "colorSurfaceContainerHighest" to { copy(surfaceContainerHighest = it) },
        "colorError" to { copy(error = it) },
        "colorOnError" to { copy(onError = it) },
        "colorErrorContainer" to { copy(errorContainer = it) },
        "colorOnErrorContainer" to { copy(onErrorContainer = it) },
        "colorOutline" to { copy(outline = it) },
        "colorOutlineVariant" to { copy(outlineVariant = it) },
    )

/** Every theme attribute [themeColorScheme] looks up by name. */
internal val THEME_ATTR_NAMES: List<String> = listOf(IS_LIGHT_THEME) + COLOR_ROLES.map { it.first }

/** The colour the theme sets for the attribute [id], or null when it has none. */
private fun Context.themeColor(id: Int): Color? {
    val value = resolveAttribute(id) ?: return null
    return when {
        value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT -> {
            Color(value.data)
        }

        value.resourceId != 0 -> {
            try {
                Color(resources.getColorStateList(value.resourceId, theme).defaultColor)
            } catch (_: Resources.NotFoundException) {
                null
            }
        }

        else -> {
            null
        }
    }
}

private fun Context.themeBoolean(id: Int): Boolean? =
    resolveAttribute(id)?.takeIf { it.type == TypedValue.TYPE_INT_BOOLEAN }?.let { it.data != 0 }

private fun Context.platformIsLightTheme(): Boolean? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) themeBoolean(android.R.attr.isLightTheme) else null

private fun Context.resolveAttribute(id: Int): TypedValue? {
    if (id == 0) return null
    val value = TypedValue()
    return value.takeIf { theme.resolveAttribute(id, it, true) }
}

// The names are the fixed constants above. Looking them up by name keeps Material Components
// an optional dependency of the app instead of a required one of this library. The library's
// res/raw/orrery_views_keep.xml keeps these attributes and their names when the app shrinks
// resources.
@SuppressLint("DiscouragedApi")
private fun Context.appAttrId(name: String): Int = resources.getIdentifier(name, "attr", packageName)
