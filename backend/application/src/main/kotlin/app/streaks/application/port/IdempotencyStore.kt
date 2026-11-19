package app.streaks.application.port

import app.streaks.domain.habit.UserId

interface IdempotencyStore {
    /** Executa [action] uma única vez por ([user], [key]); repetições devolvem a resposta salva. */
    fun <T : Any> once(user: UserId, key: String, type: Class<T>, action: () -> T): T
}
