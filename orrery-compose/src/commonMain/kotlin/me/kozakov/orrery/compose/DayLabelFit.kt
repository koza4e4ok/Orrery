package me.kozakov.orrery.compose

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

/**
 * The visible text, in columns, below which a clipped day label is hidden instead: three
 * Latin or Cyrillic letters, or two CJK ideographs (a wide character takes two columns).
 */
private const val MIN_VISIBLE_LABEL_COLUMNS = 3

/** East Asian wide ranges in the BMP (Hangul Jamo, CJK and kana, Hangul, compatibility and fullwidth forms). */
private val WIDE_CHAR_RANGES =
    listOf(
        '\u1100'..'\u115F',
        '\u2E80'..'\uA4CF',
        '\uAC00'..'\uD7A3',
        '\uF900'..'\uFAFF',
        '\uFE30'..'\uFE4F',
        '\uFF00'..'\uFF60',
        '\uFFE0'..'\uFFE6',
    )

/**
 * The shortest prefix of [label] worth drawing: the whole label when it fits in
 * [MIN_VISIBLE_LABEL_COLUMNS] columns, otherwise the first characters that fill them and an
 * ellipsis. A wide character, or a surrogate pair (supplementary ideographs, emoji), takes two
 * columns; a surrogate pair is never split.
 */
internal fun minimumVisibleLabel(label: String): String {
    var end = 0
    var columns = 0
    while (end < label.length && columns < MIN_VISIBLE_LABEL_COLUMNS) {
        val char = label[end]
        if (char.isHighSurrogate() && end + 1 < label.length) {
            end += 2
            columns += 2
        } else {
            end += 1
            columns += if (WIDE_CHAR_RANGES.any { char in it }) 2 else 1
        }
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
