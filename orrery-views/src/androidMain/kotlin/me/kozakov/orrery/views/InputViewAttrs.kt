@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.views

import android.content.Context
import android.content.res.TypedArray
import android.util.AttributeSet
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi

/** The XML attributes shared by [OrreryDateInputView] and [OrreryMonthInputView]. */
internal class InputViewAttrs(
    val label: String? = null,
    val pattern: String? = null,
    val min: String? = null,
    val max: String? = null,
    val showPickerButton: Boolean = true,
    val fieldStyle: OrreryFieldStyle = OrreryFieldStyle.Outlined,
    val inputEnabled: Boolean = true,
    val imeAction: OrreryImeAction = OrreryImeAction.Done,
)

/** Styleable indices of one input view; the two views declare the same attributes. */
internal class InputStyleable(
    val styleable: IntArray,
    val label: Int,
    val pattern: Int,
    val min: Int,
    val max: Int,
    val showPickerButton: Int,
    val fieldStyle: Int,
    val inputEnabled: Int,
    val imeAction: Int,
)

internal val DateInputStyleable =
    InputStyleable(
        R.styleable.OrreryDateInputView,
        label = R.styleable.OrreryDateInputView_orreryLabel,
        pattern = R.styleable.OrreryDateInputView_orreryPattern,
        min = R.styleable.OrreryDateInputView_orreryMinDate,
        max = R.styleable.OrreryDateInputView_orreryMaxDate,
        showPickerButton = R.styleable.OrreryDateInputView_orreryShowPickerButton,
        fieldStyle = R.styleable.OrreryDateInputView_orreryFieldStyle,
        inputEnabled = R.styleable.OrreryDateInputView_orreryInputEnabled,
        imeAction = R.styleable.OrreryDateInputView_orreryImeAction,
    )

internal val MonthInputStyleable =
    InputStyleable(
        R.styleable.OrreryMonthInputView,
        label = R.styleable.OrreryMonthInputView_orreryLabel,
        pattern = R.styleable.OrreryMonthInputView_orreryPattern,
        min = R.styleable.OrreryMonthInputView_orreryMinMonth,
        max = R.styleable.OrreryMonthInputView_orreryMaxMonth,
        showPickerButton = R.styleable.OrreryMonthInputView_orreryShowPickerButton,
        fieldStyle = R.styleable.OrreryMonthInputView_orreryFieldStyle,
        inputEnabled = R.styleable.OrreryMonthInputView_orreryInputEnabled,
        imeAction = R.styleable.OrreryMonthInputView_orreryImeAction,
    )

/** Reads the raw attributes; the views parse and check the strings and name the attribute on errors. */
internal fun readInputViewAttrs(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int,
    s: InputStyleable,
    viewName: String,
): InputViewAttrs {
    if (attrs == null && defStyleAttr == 0) return InputViewAttrs()
    val a = context.obtainStyledAttributes(attrs, s.styleable, defStyleAttr, 0)
    try {
        val defaults = InputViewAttrs()
        return InputViewAttrs(
            label = a.getString(s.label),
            pattern = a.getString(s.pattern),
            min = a.getString(s.min),
            max = a.getString(s.max),
            showPickerButton = a.getBoolean(s.showPickerButton, defaults.showPickerButton),
            fieldStyle =
                a.inputEnumAttr(s.fieldStyle, "orreryFieldStyle", OrreryFieldStyle.entries) { it.xmlValue }
                    ?: defaults.fieldStyle,
            inputEnabled = a.getBoolean(s.inputEnabled, defaults.inputEnabled),
            imeAction =
                a.inputEnumAttr(s.imeAction, "orreryImeAction", OrreryImeAction.entries) { it.xmlValue }
                    ?: defaults.imeAction,
        )
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("$viewName XML attributes: ${e.message}", e)
    } finally {
        a.recycle()
    }
}

/** Runs [block], prefixing an [IllegalArgumentException] with the view name like attribute errors. */
internal inline fun <T> xmlAttribute(
    viewName: String,
    block: () -> T,
): T =
    try {
        block()
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("$viewName XML attributes: ${e.message}", e)
    }

private val ISO_MONTH = Regex("""\d{4}-\d{2}""")

/** Strict ISO `yyyy-MM`, e.g. `2026-07`; anything else fails with the attribute name. */
internal fun parseIsoMonth(
    value: String,
    attribute: String,
): YearMonth {
    val month =
        if (ISO_MONTH.matches(value)) {
            runCatching { YearMonth(value.substring(0, 4).toInt(), value.substring(5).toInt()) }.getOrNull()
        } else {
            null
        }
    return requireNotNull(month) { "$attribute: expected an ISO month yyyy-MM, got \"$value\"" }
}

private inline fun <E : Enum<E>> TypedArray.inputEnumAttr(
    index: Int,
    attribute: String,
    entries: List<E>,
    xmlValue: (E) -> Int,
): E? {
    if (!hasValue(index)) return null
    val value = getInt(index, 0)
    return requireNotNull(entries.firstOrNull { xmlValue(it) == value }) { "$attribute: unknown value $value" }
}
