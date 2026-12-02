package app.streaks.application.user

import app.streaks.application.fakes.CountingPasswordHasher
import app.streaks.application.fakes.FixedTokenIssuer
import app.streaks.application.fakes.InMemoryLoginFailures
import app.streaks.application.fakes.InMemorySessionStore
import app.streaks.application.fakes.InMemoryUserRepository
import app.streaks.application.fakes.MutableClock
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.SessionId
import app.streaks.domain.shared.UserId
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionUseCasesTest {
    private val clock = MutableClock(Instant.parse("2026-12-02T12:00:00Z"))
    private val users = InMemoryUserRepository()
    private val hasher = CountingPasswordHasher()
    private val sessions = InMemorySessionStore()
    private val failures = InMemoryLoginFailures()
    private val login = Login(users, hasher, FixedTokenIssuer(), sessions, failures, clock)
    private val check = CheckSession(sessions, clock)
    private val renew = RenewSession(sessions, FixedTokenIssuer(), clock)
    private val logout = Logout(sessions)
    private val logoutEverywhere = LogoutEverywhere(sessions)

    private val email = "dev@streaks.local"
    private val password = "uma-senha-longa"
    private val user: UserId = EnsureInitialUser(users, hasher)(email, password).let { users.items.values.single().id }

    /** O id da sessão que o login pôs no token ("token-<usuário>-<sessão>"). */
    private fun sessionOf(token: String) = SessionId(UUID.fromString(token.removePrefix("token-${user.value}-")))

    private fun wrong() = assertFailsWith<DomainError.Unauthorized> { login(email, "errada-errada") }

    @Test
    fun `e-mail inexistente tambem compara a senha, para o tempo nao revelar quem existe`() {
        assertFailsWith<DomainError.Unauthorized> { login("ninguem@streaks.local", password) }
        assertEquals(1, hasher.matches)
    }

    @Test
    fun `cinco falhas seguidas bloqueiam o e-mail, ate com a senha certa`() {
        repeat(SessionPolicy.MAX_FAILURES) { wrong() }
        val blocked = assertFailsWith<DomainError.TooManyAttempts> { login(email, password) }
        assertEquals(SessionPolicy.FAILURE_WINDOW.seconds, blocked.retryAfterSeconds)
    }

    @Test
    fun `bloqueado nem compara a senha`() {
        repeat(SessionPolicy.MAX_FAILURES) { wrong() }
        val before = hasher.matches
        assertFailsWith<DomainError.TooManyAttempts> { login(email, "errada-errada") }
        assertEquals(before, hasher.matches)
    }

    @Test
    fun `e-mail inexistente e bloqueado igual, para nao revelar quem existe`() {
        repeat(SessionPolicy.MAX_FAILURES) { assertFailsWith<DomainError.Unauthorized> { login("ninguem@streaks.local", "x") } }
        assertFailsWith<DomainError.TooManyAttempts> { login("NINGUEM@streaks.local ", "x") }
    }

    @Test
    fun `falhas mais velhas que a janela nao contam`() {
        repeat(SessionPolicy.MAX_FAILURES) { wrong() }
        clock.advance(SessionPolicy.FAILURE_WINDOW)
        login(email, password)
    }

    @Test
    fun `login certo zera as falhas`() {
        repeat(SessionPolicy.MAX_FAILURES - 1) { wrong() }
        login(email, password)
        repeat(SessionPolicy.MAX_FAILURES - 1) { wrong() }
        login(email, password)
    }

    @Test
    fun `login abre uma sessao que vale por 12 horas`() {
        val session = sessionOf(login(email, password))
        assertTrue(check(user, session))
        clock.advance(SessionPolicy.TTL)
        assertFalse(check(user, session))
    }

    @Test
    fun `sessao de um usuario nao vale para outro`() {
        val session = sessionOf(login(email, password))
        assertFalse(check(UserId(UUID.randomUUID()), session))
    }

    @Test
    fun `sair encerra so a sessao deste aparelho`() {
        val phone = sessionOf(login(email, password))
        val laptop = sessionOf(login(email, password))
        logout(user, phone)
        assertFalse(check(user, phone))
        assertTrue(check(user, laptop))
    }

    @Test
    fun `sair de todos os aparelhos encerra todas as sessoes`() {
        val phone = sessionOf(login(email, password))
        val laptop = sessionOf(login(email, password))
        logoutEverywhere(user)
        assertFalse(check(user, phone))
        assertFalse(check(user, laptop))
    }

    @Test
    fun `renovar estende a sessao ativa e devolve token da mesma sessao`() {
        val session = sessionOf(login(email, password))
        clock.advance(Duration.ofHours(7))
        assertEquals("token-${user.value}-${session.value}", renew(user, session))
        assertEquals(clock.now.plus(SessionPolicy.TTL), sessions.expiresAt(session))
    }

    @Test
    fun `sessao encerrada ou vencida nao e renovada`() {
        val closed = sessionOf(login(email, password))
        logout(user, closed)
        assertNull(renew(user, closed))
        val expired = sessionOf(login(email, password))
        clock.advance(SessionPolicy.TTL)
        assertNull(renew(user, expired))
        assertNotNull(sessionOf(login(email, password)).let { renew(user, it) })
    }
}
