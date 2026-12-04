package me.kozakov.orrery.compose

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

/** The visible character count below which a clipped day label is hidden instead. */
private const val MIN_VISIBLE_LABEL_CHARS = 3

/**
 * The shortest prefix of [label] worth drawing: the whole label when it has at most
 * [MIN_VISIBLE_LABEL_CHARS] characters, otherwise that many characters and an ellipsis.
 * A surrogate pair counts as one character and is never split.
 */
internal fun minimumVisibleLabel(label: String): String {
    var end = 0
    var chars = 0
    while (end < label.length && chars < MIN_VISIBLE_LABEL_CHARS) {
        end += if (label[end].isHighSurrogate() && end + 1 < label.length) 2 else 1
        chars++
    }
    return if (end >= label.length) label else label.substring(0, end) + "\u2026"
}

/**
 * Measures and places the content unchanged, or takes no space and places nothing when
 * the incoming maximum width is below [minWidth] pixels.
 */
internal fun Modifier.hideWhenNarrowerThan(minWidth: Int): Modifier =
    layout { measurable, constraints ->
        if (constraints.hasBoundedWidth && constraints.maxWidth < minWidth) {
            layout(0, 0) {}
        } else {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
    }
