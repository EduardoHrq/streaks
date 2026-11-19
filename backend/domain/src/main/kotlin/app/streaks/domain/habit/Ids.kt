package app.streaks.domain.habit

import java.util.UUID

@JvmInline value class HabitId(val value: UUID)

@JvmInline value class UserId(val value: UUID)

@JvmInline value class SubstepId(val value: String)
