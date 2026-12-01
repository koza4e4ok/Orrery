package me.kozakov.orrery.views

/**
 * How taps on an [OrreryCalendarView] change its selection; XML attribute `orrerySelectionMode`.
 *
 * New entries may be added in a minor release: do not rely on an exhaustive `when`. Entries are
 * append-only: an existing entry is never removed or renamed and keeps its XML value, which is
 * fixed per entry and does not depend on declaration order.
 */
public enum class OrrerySelectionMode {
    /** Taps select nothing. */
    None,

    /** One day ([me.kozakov.orrery.core.Selection.single]). */
    Single,

    /** A start and end day ([me.kozakov.orrery.core.Selection.range]). */
    Range,

    /** Any set of days ([me.kozakov.orrery.core.Selection.multi]). */
    Multi,

    /** The whole week containing the tapped day, stored as a range. */
    Week,

    /** The whole month containing the tapped day, stored as a range. */
    Month,
}

/**
 * The look of the day cells of an [OrreryCalendarView]; XML attribute `orreryStylePreset`.
 *
 * New entries may be added in a minor release: do not rely on an exhaustive `when`. Entries are
 * append-only: an existing entry is never removed or renamed and keeps its XML value, which is
 * fixed per entry and does not depend on declaration order.
 */
public enum class OrreryStylePreset {
    /** Circular selected days with a flat range band (the Compose default style). */
    MaterialCircle,

    /** Rounded-square day cells. */
    RoundedSquare,

    /** Rounded segments that join into one pill across a range. */
    SegmentedRange,

    /** Outlined card cells with a raised selected day. */
    BorderedCard,
}

/**
 * The minimum day-cell height of an [OrreryCalendarView]; XML attribute `orreryDensity`.
 *
 * New entries may be added in a minor release: do not rely on an exhaustive `when`. Entries are
 * append-only: an existing entry is never removed or renamed and keeps its XML value, which is
 * fixed per entry and does not depend on declaration order.
 */
public enum class OrreryDensity {
    /** 36 dp rows. */
    Compact,

    /** 48 dp rows (the default). */
    Comfortable,

    /** 56 dp rows. */
    Expanded,
}

/**
 * The first column of each week row of an [OrreryCalendarView]; XML attribute `orreryFirstDayOfWeek`.
 *
 * New entries may be added in a minor release: do not rely on an exhaustive `when`. Entries are
 * append-only: an existing entry is never removed or renamed and keeps its XML value, which is
 * fixed per entry and does not depend on declaration order.
 */
public enum class OrreryFirstDayOfWeek {
    /** The first day of week of the device locale (the default). */
    Locale,

    /** Weeks start on Monday. */
    Monday,

    /** Weeks start on Tuesday. */
    Tuesday,

    /** Weeks start on Wednesday. */
    Wednesday,

    /** Weeks start on Thursday. */
    Thursday,

    /** Weeks start on Friday. */
    Friday,

    /** Weeks start on Saturday. */
    Saturday,

    /** Weeks start on Sunday. */
    Sunday,
}

// Stable XML values of the enums above, as declared in res/values/attrs.xml. They are explicit
// rather than ordinals so reordering entries can never change what an XML layout means; new
// entries take a new value. XmlEnumMappingTest checks attrs.xml against these tables.

/** The `orrerySelectionMode` XML value of this mode. */
internal val OrrerySelectionMode.xmlValue: Int
    get() =
        when (this) {
            OrrerySelectionMode.None -> 0
            OrrerySelectionMode.Single -> 1
            OrrerySelectionMode.Range -> 2
            OrrerySelectionMode.Multi -> 3
            OrrerySelectionMode.Week -> 4
            OrrerySelectionMode.Month -> 5
        }

/** The `orreryStylePreset` XML value of this preset. */
internal val OrreryStylePreset.xmlValue: Int
    get() =
        when (this) {
            OrreryStylePreset.MaterialCircle -> 0
            OrreryStylePreset.RoundedSquare -> 1
            OrreryStylePreset.SegmentedRange -> 2
            OrreryStylePreset.BorderedCard -> 3
        }

/** The `orreryDensity` XML value of this density. */
internal val OrreryDensity.xmlValue: Int
    get() =
        when (this) {
            OrreryDensity.Compact -> 0
            OrreryDensity.Comfortable -> 1
            OrreryDensity.Expanded -> 2
        }

/** The `orreryFirstDayOfWeek` XML value of this setting. */
internal val OrreryFirstDayOfWeek.xmlValue: Int
    get() =
        when (this) {
            OrreryFirstDayOfWeek.Locale -> 0
            OrreryFirstDayOfWeek.Monday -> 1
            OrreryFirstDayOfWeek.Tuesday -> 2
            OrreryFirstDayOfWeek.Wednesday -> 3
            OrreryFirstDayOfWeek.Thursday -> 4
            OrreryFirstDayOfWeek.Friday -> 5
            OrreryFirstDayOfWeek.Saturday -> 6
            OrreryFirstDayOfWeek.Sunday -> 7
        }
