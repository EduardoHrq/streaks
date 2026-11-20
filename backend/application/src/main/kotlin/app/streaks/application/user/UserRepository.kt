package app.streaks.application.user

import app.streaks.domain.shared.UserId
import app.streaks.domain.user.User

interface UserRepository {
    fun findByEmail(email: String): User?
    fun find(id: UserId): User?
    fun insert(user: User)
    fun update(user: User)
    fun count(): Long
}
