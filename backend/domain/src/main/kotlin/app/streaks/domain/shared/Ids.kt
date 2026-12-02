package app.streaks.domain.shared

import java.util.UUID

@JvmInline value class HabitId(val value: UUID)

@JvmInline value class UserId(val value: UUID)

@JvmInline value class SubstepId(val value: String)

@JvmInline value class SessionId(val value: UUID)
