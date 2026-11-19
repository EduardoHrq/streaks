package app.streaks.domain.habit

data class Substep(val id: SubstepId, val title: String) {
    init { check(title.isNotBlank() && title.length <= 80, "checklist") { "step title must be 1..80 chars" } }
}

data class Checklist(val steps: List<Substep>, val required: Int?) {
    init {
        check(steps.size in 1..20, "checklist") { "checklist must have 1..20 steps" }
        check(required == null || required in 1..steps.size, "checklist") { "required must be 1..${steps.size}" }
        check(steps.map { it.id }.toSet().size == steps.size, "checklist") { "duplicate step ids" }
    }

    val needed: Int get() = required ?: steps.size
}
