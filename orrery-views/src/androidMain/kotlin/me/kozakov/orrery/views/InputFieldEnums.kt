package me.kozakov.orrery.views

import me.kozakov.orrery.ExperimentalOrreryApi

/**
 * The text field look of an [OrreryDateInputView] or [OrreryMonthInputView]; XML attribute
 * `orreryFieldStyle`.
 *
 * New entries may be added in a minor release: do not rely on an exhaustive `when`. Entries are
 * append-only: an existing entry is never removed or renamed and keeps its XML value, which is
 * fixed per entry and does not depend on declaration order.
 */
@ExperimentalOrreryApi
public enum class OrreryFieldStyle {
    /** A Material 3 outlined text field (`OrreryOutlinedDateField`), the default. */
    Outlined,

    /** A Material 3 filled text field (`OrreryDateField`). */
    Filled,
}

/**
 * The action key the soft keyboard shows for an [OrreryDateInputView] or [OrreryMonthInputView];
 * XML attribute `orreryImeAction`. Pressing it validates the field first, like Enter.
 *
 * New entries may be added in a minor release: do not rely on an exhaustive `when`. Entries are
 * append-only: an existing entry is never removed or renamed and keeps its XML value, which is
 * fixed per entry and does not depend on declaration order.
 */
@ExperimentalOrreryApi
public enum class OrreryImeAction {
    /** "Done": closes the keyboard unless a listener handles it. The default. */
    Done,

    /** "Next": moves focus to the next field unless a listener handles it. */
    Next,

    /** The keyboard's own default action. */
    Unspecified,
}

/** The `orreryFieldStyle` XML value of this style. */
@ExperimentalOrreryApi
internal val OrreryFieldStyle.xmlValue: Int
    get() =
        when (this) {
            OrreryFieldStyle.Outlined -> 0
            OrreryFieldStyle.Filled -> 1
        }

/** The `orreryImeAction` XML value of this action. */
@ExperimentalOrreryApi
internal val OrreryImeAction.xmlValue: Int
    get() =
        when (this) {
            OrreryImeAction.Done -> 0
            OrreryImeAction.Next -> 1
            OrreryImeAction.Unspecified -> 2
        }
