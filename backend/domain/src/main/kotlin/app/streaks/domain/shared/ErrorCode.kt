package app.streaks.domain.shared

/**
 * Códigos estáveis de erro, devolvidos pela API em `ErrorDto.code`.
 * O front tem um texto em pt-BR para cada um; renomear um código quebra essa tabela.
 */
object ErrorCode {
    const val HABIT_NAME_LENGTH = "habit.name.length"
    const val HABIT_CATEGORY_LENGTH = "habit.category.length"
    const val HABIT_DESCRIPTION_LENGTH = "habit.description.length"
    const val HABIT_COLOR_FORMAT = "habit.color.format"
    const val HABIT_ICON_FORMAT = "habit.icon.format"
    const val HABIT_CHECKLIST_KIND = "habit.checklist.kind"
    const val HABIT_NEGATIVE_GOAL = "habit.negative.goal"
    const val HABIT_ALLOW_EXTRA_MODE = "habit.allowExtra.mode"
    const val HABIT_VERSION_CONFLICT = "habit.versionConflict"
    const val HABIT_TIMES_COUNT = "habit.times.count"
    const val HABIT_TIMES_DUPLICATE = "habit.times.duplicate"
    const val HABIT_TIMES_CHECKLIST = "habit.times.checklist"
    const val TIME_DURATION_RANGE = "time.duration.range"

    const val GOAL_TARGET_POSITIVE = "goal.target.positive"
    const val GOAL_TARGET_NEGATIVE = "goal.target.negative"
    const val GOAL_INCREMENT_POSITIVE = "goal.increment.positive"
    const val GOAL_UNIT_LENGTH = "goal.unit.length"
    const val AMOUNT_FORMAT = "amount.format"

    const val CHECKLIST_STEP_TITLE = "checklist.step.title"
    const val CHECKLIST_STEPS_COUNT = "checklist.steps.count"
    const val CHECKLIST_STEPS_DUPLICATE_ID = "checklist.steps.duplicateId"
    const val CHECKLIST_STEPS_UNKNOWN_ID = "checklist.steps.unknownId"
    const val CHECKLIST_REQUIRED_RANGE = "checklist.required.range"

    const val SCHEDULE_TIMES_PER_WEEK_RANGE = "schedule.timesPerWeek.range"
    const val SCHEDULE_TIMES_PER_MONTH_RANGE = "schedule.timesPerMonth.range"
    const val SCHEDULE_WEEKDAYS_EMPTY = "schedule.weekdays.empty"
    const val SCHEDULE_EVERY_MIN = "schedule.every.min"
    const val SCHEDULE_MONTH_WEEKDAY_UNIT = "schedule.monthWeekday.unit"

    const val ENTRY_VALUE_INVALID = "entry.value.invalid"
    const val ENTRY_STEPS_UNKNOWN = "entry.steps.unknown"
    const val ENTRY_IDEMPOTENCY_KEY_LENGTH = "entry.idempotencyKey.length"
    const val ENTRY_FUTURE_DATE = "entry.futureDate"
    const val ENTRY_LIMIT_REACHED = "entry.limitReached"

    const val HISTORY_RANGE = "history.range"
    const val SETTINGS_TIMEZONE_UNKNOWN = "settings.timezone.unknown"
    const val SETTINGS_WEEK_START_INVALID = "settings.weekStart.invalid"
    const val USER_PASSWORD_LENGTH = "user.password.length"

    const val REQUEST_REQUIRED = "request.required"
    const val REQUEST_UNKNOWN_VALUE = "request.unknownValue"
    const val REQUEST_DATE_FORMAT = "request.dateFormat"
    const val REQUEST_TIME_FORMAT = "request.timeFormat"
    const val REQUEST_MALFORMED = "request.malformed"
    const val REQUEST_CROSS_ORIGIN = "request.crossOrigin"

    const val NOT_FOUND = "notFound"
    const val AUTH_INVALID_CREDENTIALS = "auth.invalidCredentials"
    const val AUTH_TOO_MANY_ATTEMPTS = "auth.tooManyAttempts"
}
