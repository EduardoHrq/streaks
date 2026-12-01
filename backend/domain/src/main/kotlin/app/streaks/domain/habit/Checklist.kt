package app.streaks.domain.habit

import app.streaks.domain.shared.ErrorCode
import app.streaks.domain.shared.SubstepId
import app.streaks.domain.shared.check

data class Substep(val id: SubstepId, val title: String, val time: TimeSlot? = null) {
    init { check(title.isNotBlank() && title.length <= 80, "checklist.steps", ErrorCode.CHECKLIST_STEP_TITLE) { "step title must be 1..80 chars" } }
}

data class Checklist(val steps: List<Substep>, val required: Int?) {
    init {
        check(steps.size in 1..20, "checklist.steps", ErrorCode.CHECKLIST_STEPS_COUNT) { "checklist must have 1..20 steps" }
        check(required == null || required in 1..steps.size, "checklist.required", ErrorCode.CHECKLIST_REQUIRED_RANGE) { "required must be 1..${steps.size}" }
        steps.forEachIndexed { i, step ->
            check(TimeSlot.isValidDuration(step.time?.durationMinutes), "checklist.steps[$i].time.durationMinutes", ErrorCode.TIME_DURATION_RANGE) {
                "duration must be 1..${TimeSlot.MAX_DURATION_MINUTES} minutes"
            }
        }
        check(steps.map { it.id }.toSet().size == steps.size, "checklist.steps", ErrorCode.CHECKLIST_STEPS_DUPLICATE_ID) { "duplicate step ids" }
    }

    val needed: Int get() = required ?: steps.size
}
