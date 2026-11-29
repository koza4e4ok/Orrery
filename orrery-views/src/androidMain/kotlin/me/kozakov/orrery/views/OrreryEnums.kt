package me.kozakov.orrery.views

/**
 * How taps on an [OrreryCalendarView] change its selection; XML attribute `orrerySelectionMode`.
 *
 * New entries may be added in a minor release: do not rely on an exhaustive `when`.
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
 * New entries may be added in a minor release: do not rely on an exhaustive `when`.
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
 * New entries may be added in a minor release: do not rely on an exhaustive `when`.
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
 * New entries may be added in a minor release: do not rely on an exhaustive `when`.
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
