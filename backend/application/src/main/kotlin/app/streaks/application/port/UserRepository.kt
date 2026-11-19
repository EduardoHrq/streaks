package app.streaks.application.port

import app.streaks.domain.habit.UserId
import app.streaks.domain.user.User

interface UserRepository {
    fun findByEmail(email: String): User?
    fun find(id: UserId): User?
    fun insert(user: User)
    fun update(user: User)
    fun count(): Long
}
