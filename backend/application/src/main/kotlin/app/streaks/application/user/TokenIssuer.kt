package app.streaks.application.user

import app.streaks.domain.shared.UserId

interface TokenIssuer {
    fun issue(user: UserId): String
}
