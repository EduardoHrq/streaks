package app.streaks.application.user

import app.streaks.application.fakes.FixedTokenIssuer
import app.streaks.application.fakes.InMemoryLoginFailures
import app.streaks.application.fakes.InMemorySessionStore
import app.streaks.application.fakes.InMemoryUserRepository
import app.streaks.application.fakes.MutableClock
import app.streaks.application.fakes.PlainPasswordHasher
import app.streaks.domain.shared.DomainError
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UserUseCasesTest {
    private val users = InMemoryUserRepository()
    private val hasher = PlainPasswordHasher()
    private val ensure = EnsureInitialUser(users, hasher)
    private val login = Login(users, hasher, FixedTokenIssuer(), InMemorySessionStore(), InMemoryLoginFailures(),
        MutableClock(Instant.parse("2026-12-02T12:00:00Z")))
    private val getMe = GetMe(users)
    private val settings = UpdateSettings(users)

    private fun seeded() = ensure("Dev@Streaks.local", "uma-senha-longa").let { users.items.values.single() }

    @Test
    fun `cria o primeiro usuario com padroes`() {
        val u = seeded()
        assertEquals("dev@streaks.local", u.email)
        assertEquals(ZoneId.of("America/Sao_Paulo"), u.timezone)
        assertEquals(DayOfWeek.MONDAY, u.weekStart)
        assertEquals("plain:uma-senha-longa", u.passwordHash)
    }

    @Test
    fun `nao cria se ja existe usuario ou faltam dados`() {
        ensure(null, "uma-senha-longa")
        assertEquals(0, users.count())
        seeded()
        ensure("outro@streaks.local", "outra-senha-longa")
        assertEquals(1, users.count())
    }

    @Test
    fun `senha curta e recusada`() {
        val error = assertFailsWith<DomainError.Invalid> { ensure("dev@streaks.local", "curta") }
        assertEquals("password", error.field)
    }

    @Test
    fun `login devolve token e falhas sao indistinguiveis`() {
        val u = seeded()
        assertTrue(login("DEV@streaks.local", "uma-senha-longa").startsWith("token-${u.id.value}-"))
        assertFailsWith<DomainError.Unauthorized> { login("dev@streaks.local", "errada-errada") }
        assertFailsWith<DomainError.Unauthorized> { login("ninguem@streaks.local", "uma-senha-longa") }
    }

    @Test
    fun `me e configuracoes`() {
        val u = seeded()
        assertEquals(u, getMe(u.id))
        val changed = settings(u.id, "Europe/Lisbon", DayOfWeek.SUNDAY)
        assertEquals(ZoneId.of("Europe/Lisbon"), changed.timezone)
        assertEquals(DayOfWeek.SUNDAY, getMe(u.id).weekStart)
        assertEquals("timezone", assertFailsWith<DomainError.Invalid> { settings(u.id, "Marte/Base", null) }.field)
        assertEquals("weekStart", assertFailsWith<DomainError.Invalid> { settings(u.id, null, DayOfWeek.TUESDAY) }.field)
        assertTrue(settings(u.id, null, null) == getMe(u.id))
    }
}
