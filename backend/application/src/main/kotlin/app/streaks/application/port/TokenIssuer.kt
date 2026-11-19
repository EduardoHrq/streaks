package app.streaks.application.port

import app.streaks.domain.habit.UserId

interface TokenIssuer {
    fun issue(user: UserId): String
}
