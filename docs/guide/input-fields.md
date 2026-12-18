# Date and month input fields

> **Experimental in 1.1 (`@ExperimentalOrreryApi`, #198).** The fields, their state and the
> input engine below can change in any release, see [API stability](../API-STABILITY.md).
> Opt in once per file with `@file:OptIn(ExperimentalOrreryApi::class)` (or the
> `-opt-in=me.kozakov.orrery.ExperimentalOrreryApi` compiler flag).

Masked text fields for typing a date or a month with the keyboard, for forms where opening a
calendar is slower than typing: a date of birth, a card expiry, a booking form. The user types
digits only; the field inserts the separators of the locale's numeric format, validates the
result against min/max bounds and `DisabledDates`, and has a calendar button that opens the
matching Orrery picker dialog.

| Module | Date | Month |
| --- | --- | --- |
| `orrery-compose` (Outlined) | `OrreryOutlinedDateField` | `OrreryOutlinedMonthField` |
| `orrery-compose` (Filled) | `OrreryDateField` | `OrreryMonthField` |
| `orrery-views` (XML, Android) | `OrreryDateInputView` | `OrreryMonthInputView` |
| `orrery-core` (engine) | `DateInputPattern`, `validateDateInput` | `MonthInputPattern`, `validateMonthInput` |

All snippets come from the sample app: the **Inputs** tab
([`InputFieldsScreen.kt`](../../sample/src/main/kotlin/me/kozakov/orrery/sample/InputFieldsScreen.kt))
and the XML screen opened from the Views (XML) screen
([`InputViewsDemoActivity.kt`](../../sample/src/main/kotlin/me/kozakov/orrery/sample/InputViewsDemoActivity.kt),
[`activity_input_views_demo.xml`](../../sample/src/main/res/layout/activity_input_views_demo.xml)).

## Compose

### A field and its state

The state is the single source of truth. `rememberOrreryDateFieldState` takes
`initialDate`, `minDate`, `maxDate`, `disabledDates` and `pattern` (null, the default,
follows the locale) and survives configuration changes and process death:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/InputFieldsScreen.kt -->
```kotlin
    val birthDate = rememberOrreryDateFieldState(maxDate = today)
    InputCard("Date of birth", "Locale pattern, not after today") {
        OrreryOutlinedDateField(
            state = birthDate,
            modifier = Modifier.fillMaxWidth().testTag("input-birth-date"),
            label = { Text("Date of birth") },
        )
        Status(describe(birthDate.validation))
```

Read the result from the state:

| Member | Meaning |
| --- | --- |
| `value` | The `LocalDate`, or null while the input is empty, incomplete, invalid, out of range or disabled |
| `validation` | A `DateInputValidation`: `Empty`, `Incomplete(digitsEntered, expectedDigits)`, `InvalidDate`, `OutOfRange(date, minDate, maxDate)`, `Disabled(date)` or `Valid(date)` |
| `isError` | Whether the field shows an error now (an incomplete date counts only after `validate()`, Enter or focus loss) |
| `rawDigits` | The typed digits without separators |
| `setDate(date)` / `clear()` | Write the field from code |
| `validate()` | Shows an unfinished date as an error and returns whether the value is valid; call it on submit |

`minDate`, `maxDate`, `disabledDates` and `pattern` are also mutable properties of the state.
`DateInputValidation` and `MonthInputValidation` may gain subtypes in a minor release, so
keep an `else` branch in a `when` over them:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/InputFieldsScreen.kt -->
```kotlin
private fun describe(validation: DateInputValidation): String =
    when (validation) {
        is DateInputValidation.Valid -> "Valid: ${validation.date}"
        is DateInputValidation.Incomplete -> "${validation.digitsEntered} of ${validation.expectedDigits} digits"
        is DateInputValidation.OutOfRange -> "Out of range: ${validation.date}"
        is DateInputValidation.Disabled -> "Disabled: ${validation.date}"
        DateInputValidation.InvalidDate -> "Not a real date"
        DateInputValidation.Empty -> "Empty"
        else -> "Not accepted"
    }
```

### Bounds and disabled dates

`DisabledDates` is the same DSL as for the calendars ([selection guide](selection.md#disabled-dates)).
A disabled or out-of-range date is an error in the field, and the built-in picker greys the same
days out. `onDateChange` reports every change of `value`:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/InputFieldsScreen.kt -->
```kotlin
    val weekdaysOnly = remember { DisabledDates { daysOfWeek(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) } }
    val appointment =
        rememberOrreryDateFieldState(
            minDate = today,
            maxDate = today.plus(90, DateTimeUnit.DAY),
            disabledDates = weekdaysOnly,
        )
```

### External errors and your own picker

`externalError` shows an error that comes from outside the field, such as a form-level rule
across two fields; the field's own error wins when both exist. `onPickerClick` replaces the
built-in picker dialog, and `showPickerButton = false` hides the calendar button:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/InputFieldsScreen.kt -->
```kotlin
        OrreryOutlinedDateField(
            state = checkOut,
            modifier = Modifier.fillMaxWidth().testTag("input-check-out"),
            label = { Text("Check-out") },
            externalError = rangeError,
            onPickerClick = { ownPicker = true },
        )
```

A date from your own picker goes in with `checkOut.setDate(picked)`; the field still checks it
against its bounds.

### State hoisting and a fixed pattern

Pass a pattern when the locale's format is not what you want, for example ISO for a technical
form. Buttons, a view model or a form library can drive the field through its state:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/InputFieldsScreen.kt -->
```kotlin
    val due = rememberOrreryDateFieldState(pattern = DateInputPattern.Iso)
    var checked by rememberSaveable { mutableStateOf<Boolean?>(null) }
    InputCard("Hoisted state", "ISO yyyy-MM-dd, no picker button; buttons write the state") {
        OrreryOutlinedDateField(
            state = due,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Due date") },
            showPickerButton = false,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { due.setDate(today) }) { Text("Today") }
            OutlinedButton(onClick = { due.clear() }) { Text("Clear") }
            // validate() turns an unfinished date into an error, as Enter and focus loss do.
            OutlinedButton(onClick = { checked = due.validate() }) { Text("Validate") }
        }
```

Ready-made patterns: `DateInputPattern.Iso` (`yyyy-MM-dd`), `Us` (`MM/dd/yyyy`),
`European` (`dd.MM.yyyy`), `SlashDmy` (`dd/MM/yyyy`) and `Japanese` (`yyyy/MM/dd`).
`DateInputPattern.parse("dd-MM-yyyy")` takes any numeric java.time style pattern and throws
`IllegalArgumentException` for an invalid one; `parseOrNull` returns null instead.

### Month fields

`OrreryOutlinedMonthField` / `OrreryMonthField` work the same with
`rememberOrreryMonthFieldState(initialMonth, minMonth, maxMonth, pattern)`, `onMonthChange`,
`setMonth` and `MonthInputValidation` (`InvalidMonth` instead of `InvalidDate`, no disabled
months). The picker button opens `OrreryMonthPickerDialog`. A card expiry:

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/InputFieldsScreen.kt -->
```kotlin
        rememberOrreryMonthFieldState(
            minMonth = thisMonth,
            maxMonth = YearMonth(today.year + 10, today.month),
            pattern = MonthInputPattern.MmYy,
        )
```

Month patterns: `MonthInputPattern.MmYyyy` (`MM/yyyy`), `MmYy` (`MM/yy`) and `Iso`
(`yyyy-MM`), or `MonthInputPattern.parse(pattern, twoDigitYearBase)`. A two-digit year is read
in the century window that starts at `twoDigitYearBase`.

### Customising

Every field also takes `enabled`, `readOnly`, `label`, `placeholder`, `supportingText`
(the format hint by default; pass null to hide a slot), `keyboardOptions`
(`DateFieldDefaults.keyboardOptions(imeAction)`, a number keyboard), `keyboardActions`,
`colors`, `shape`, `strings` / `pickerStrings` and `today`. `DateFieldDefaults.strings()`
and `monthStrings()` return the built-in `DateFieldStrings` / `MonthFieldStrings` (label,
picker button description, format hint, error messages) for you to change one of them. The
built-in picker covers `DateFieldDefaults.PickerYearRange` (1900..2100).

For a completely custom text field, `DateMaskVisualTransformation(pattern)` draws the
separators over the raw digits of a `BasicTextField` or `TextField`, and the core functions
`validateDateInput` / `validateMonthInput` (`orrery-core`) validate them against the same
bounds and `DisabledDates`.

## Views (XML layouts)

`orrery-views` wraps the Compose fields in `OrreryDateInputView` and `OrreryMonthInputView`,
which take their colours from the context's theme like `OrreryCalendarView`:

<!-- snippet: sample/src/main/res/layout/activity_input_views_demo.xml -->
```xml
        <me.kozakov.orrery.views.OrreryDateInputView
            android:id="@+id/departure"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            app:orreryLabel="@string/inputs_departure"
            app:orreryMinDate="2026-01-01"
            app:orreryMaxDate="2027-12-31"
            app:orreryFieldStyle="outlined"
            app:orreryImeAction="next" />
```

<!-- snippet: sample/src/main/res/layout/activity_input_views_demo.xml -->
```xml
        <me.kozakov.orrery.views.OrreryMonthInputView
            android:id="@+id/card_expiry"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="8dp"
            app:orreryLabel="@string/inputs_card_expiry"
            app:orreryPattern="MM/yy"
            app:orreryMinMonth="2026-01"
            app:orreryMaxMonth="2036-12"
            app:orreryShowPickerButton="false"
            app:orreryImeAction="done" />
```

Give each field an `android:id`: with it, the typed digits and an open picker survive
configuration changes.

### XML attributes

| Attribute | Views | Values | Default | Code |
| --- | --- | --- | --- | --- |
| `orreryLabel` | both | string | built-in "Date" / "Month" label | `label` |
| `orreryPattern` | both | java.time style numeric pattern, e.g. `dd.MM.yyyy`, `MM/yy` | the locale's format | `pattern` |
| `orreryMinDate` / `orreryMaxDate` | date | strict ISO `yyyy-MM-dd` | no limit | `minDate` / `maxDate`, `setMinDate(y, m, d)`, `setDateRange` |
| `orreryMinMonth` / `orreryMaxMonth` | month | `yyyy-MM` | no limit | `minMonth` / `maxMonth`, `setMinMonth(y, m)`, `setMonthRange` |
| `orreryShowPickerButton` | both | boolean | `true` | `showPickerButton` |
| `orreryFieldStyle` | both | `outlined`, `filled` | `outlined` | `fieldStyle` (`OrreryFieldStyle`) |
| `orreryInputEnabled` | both | boolean | `true` | `inputEnabled` |
| `orreryImeAction` | both | `done`, `next`, `unspecified` | `done` | `imeAction` (`OrreryImeAction`) |

A malformed value fails inflation with an `IllegalArgumentException` that names the
attribute. `disabledDates` and `externalError` are set from code only.

### Listeners and methods (Kotlin)

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/InputViewsDemoActivity.kt -->
```kotlin
        departure.disabledDates = DisabledDates { daysOfWeek(DayOfWeek.SUNDAY) }

        departure.onDateChangedListener =
            OrreryDateInputView.OnDateChangedListener { view, date ->
                status.text = date?.let { getString(R.string.inputs_status_departure, it) } ?: describe(view)
                checkStay()
            }
```

<!-- snippet: sample/src/main/kotlin/me/kozakov/orrery/sample/InputViewsDemoActivity.kt -->
```kotlin
    private fun checkStay() {
        val from = departure.date
        val to = returnDate.date
        returnDate.externalError =
            if (from != null && to != null && to <= from) getString(R.string.inputs_error_return) else null
    }
```

Both views have `date` / `month` (null while not valid), `validation`, `validate()`, `clear()`,
`openPicker()`, `dismissPicker()` and `isPickerOpen`, and three `fun interface` listeners:
`OnDateChangedListener` / `OnMonthChangedListener`, `OnPickerClickListener` (replaces the
built-in picker) and `OnImeActionListener` (the keyboard's action key, after the field has
validated itself). Listeners run on the main thread.

### Java

The listeners are lambdas, and every `LocalDate` / `YearMonth` setter has an
`(year, month, dayOfMonth)` / `(year, month)` overload:

<!-- snippet: sample/src/main/java/me/kozakov/orrery/sample/JavaInputFields.java -->
```java
        date.setMinDate(2026, 1, 1);
        date.setMaxDate(2027, 12, 31);
        date.setPattern("dd.MM.yyyy");
        date.setFieldStyle(OrreryFieldStyle.Filled);
        date.setImeAction(OrreryImeAction.Next);
        date.setOnDateChangedListener((view, value) ->
                status.setText(value == null ? "No valid date" : value.toString()));
        date.setOnImeActionListener(view -> expiry.requestFocus());
```

Java does not check Kotlin's opt-in, so no annotation is needed there; the API is experimental
all the same.

## Locale patterns

Without a pattern, a field uses the locale's short numeric date format, widened so that the day
and month have two digits and the year four:

| Locale | Date field |
| --- | --- |
| en-US | `MM/dd/yyyy` |
| de-DE, uk-UA | `dd.MM.yyyy` |
| ja-JP, zh-CN | `yyyy/MM/dd` |

Exact separators follow the platform's locale data. A month field uses the locale's numeric
year-month format the same way. A locale whose short format is not numeric falls back to
`yyyy-MM-dd` / `yyyy-MM`. A month field widens a two-digit locale year
to four digits so it never guesses a century; you get `MM/yy` only by asking for it
(`MonthInputPattern.MmYy` or `orreryPattern="MM/yy"`).

When the locale changes while the field is shown, a complete date is rewritten in the new
order; partial digits are kept only if the field order stays the same, never transposed.

## Typing and pasting

- Only digits are taken. Separators appear by themselves and the caret skips over them.
- Pasting a value in the field's own format works as typing does. Pasting an exact ISO
  `yyyy-MM-dd` (or `yyyy-MM` in a month field) is reordered into the field's format, so
  `2026-07-08` becomes `07/08/2026` in an en-US field. Whitespace and invisible format
  characters around it (LRM/RLM, zero-width spaces, the BOM, as copied from RTL apps or
  spreadsheets) are trimmed. Anything else is not read as ISO.
- Input is bounded: at most 64 characters are scanned, and control and bidi characters are
  dropped.

## Accessibility

- The full date, written out, is the field's state description, so a screen reader does not
  read the digits and separators one by one.
- The error message is exposed with `error()` semantics, and the format hint is the default
  supporting text.
- The calendar button is a 48 dp `IconButton` with a localized description.
- The text is laid out left to right even in RTL locales, so the digits keep their order.
- No placeholder characters are drawn into the text; the pattern (e.g. `MM/DD/YYYY`) is
  shown as the placeholder instead.
- An incomplete date becomes an error only on Enter, the IME action, focus loss or
  `validate()`, not while the user is still typing.

Built-in strings come in English, Ukrainian, German, Spanish, Simplified Chinese and Japanese.

## Not in 1.1

Range input (two dates in one field), time input and date-time input are deferred to 1.2. For
a range today, compose two date fields and check them with `externalError`, as the Stay card in
the sample does.
