package app.streaks.application.user

import app.streaks.domain.shared.SessionId
import app.streaks.domain.shared.UserId

interface TokenIssuer {
    /** Token assinado do [user], amarrado à [session]: encerrar a sessão invalida o token. */
    fun issue(user: UserId, session: SessionId): String
}
