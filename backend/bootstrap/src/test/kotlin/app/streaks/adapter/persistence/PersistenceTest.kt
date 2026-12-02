package app.streaks.adapter.persistence

import app.streaks.adapter.web.newUser
import app.streaks.application.entry.EntryRepository
import app.streaks.application.entry.IdempotencyStore
import app.streaks.application.habit.HabitRepository
import app.streaks.application.user.LoginFailures
import app.streaks.application.user.SessionStore
import app.streaks.application.user.UserRepository
import app.streaks.domain.entry.Entry
import app.streaks.domain.habit.Checklist
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.ScheduleUnit
import app.streaks.domain.habit.Substep
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.SubstepId
import app.streaks.domain.shared.UserId
import app.streaks.domain.user.User
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@QuarkusTest
class PersistenceTest {
    @Inject lateinit var users: UserRepository
    @Inject lateinit var habits: HabitRepository
    @Inject lateinit var entries: EntryRepository
    @Inject lateinit var idempotency: IdempotencyStore
    @Inject lateinit var dataSource: DataSource
    @Inject lateinit var sessions: SessionStore
    @Inject lateinit var loginFailures: LoginFailures

    private fun d(iso: String) = LocalDate.parse(iso)

    private fun newUser(): User = User(
        UserId(UUID.randomUUID()), "u-${UUID.randomUUID()}@streaks.local", "hash",
        ZoneId.of("America/Sao_Paulo"), DayOfWeek.MONDAY,
    ).also { users.insert(it) }

    private fun newHabit(user: User, schedule: Schedule = Schedule.Daily, kind: HabitKind = HabitKind.POSITIVE,
                         goal: Goal = Goal.SINGLE, checklist: Checklist? = null) =
        Habit.create(HabitId(UUID.randomUUID()), user.id, "Hábito", "drop", "#fff", "saúde", kind, schedule,
            goal, checklist, 0, d("2026-11-01"))

    @Test
    fun `ida e volta com cada agenda, checklist e historico de meta`() {
        val user = newUser()
        val schedules = listOf(
            Schedule.Daily,
            Schedule.TimesPerWeek(3),
            Schedule.TimesPerMonth(10),
            Schedule.Weekdays(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
            Schedule.EveryN(2, ScheduleUnit.MONTHS, d("2026-11-02"), fromLastDone = true, monthWeekday = true),
        )
        schedules.forEach { s ->
            val h = newHabit(user, s, checklist = Checklist(listOf(Substep(SubstepId("a"), "A"), Substep(SubstepId("b"), "B")), 1))
            habits.insert(h)
            assertEquals(h, habits.find(user.id, h.id))
        }
        val q = newHabit(user, kind = HabitKind.QUANTITATIVE, goal = Goal(BigDecimal("8"), "copos", BigDecimal("0.5"), GoalMode.AT_MOST))
            .changeTarget(BigDecimal("10"), d("2026-11-10"))
        habits.insert(q)
        assertEquals(q, habits.find(user.id, q.id))
    }

    @Test
    fun `grava e le descricao e allowExtra`() {
        val user = newUser()
        val h = Habit.create(HabitId(UUID.randomUUID()), user.id, "Água", "droplet", "#60a5fa", "", HabitKind.QUANTITATIVE,
            Schedule.Daily, Goal(BigDecimal("2000"), "ml", BigDecimal("250"), GoalMode.REACH), null, 0, d("2026-11-01"),
            description = "Uma garrafa de manhã", allowExtra = true)
        habits.insert(h)
        assertEquals(h, habits.find(user.id, h.id))
        habits.update(h.copy(description = "", allowExtra = false))
        val again = habits.find(user.id, h.id)!!
        assertEquals("", again.description)
        assertEquals(false, again.allowExtra)
    }

    @Test
    fun `grava e le horarios do habito e das etapas`() {
        val user = newUser()
        val h = newHabit(user).copy(times = listOf(TimeSlot(LocalTime.of(10, 0)), TimeSlot(LocalTime.of(22, 0), 30)))
        habits.insert(h)
        assertEquals(h.times, habits.find(user.id, h.id)!!.times)
        val updated = habits.update(h.copy(times = listOf(TimeSlot(LocalTime.of(8, 0)))))
        assertEquals(listOf(TimeSlot(LocalTime.of(8, 0))), habits.find(user.id, h.id)!!.times)
        assertEquals(updated.times, habits.find(user.id, h.id)!!.times)

        val c = newHabit(user, checklist = Checklist(listOf(
            Substep(SubstepId("a"), "A", TimeSlot(LocalTime.of(10, 0), 15)),
            Substep(SubstepId("b"), "B"),
        ), null))
        habits.insert(c)
        val loaded = habits.find(user.id, c.id)!!
        assertEquals(c, loaded)
        assertEquals(TimeSlot(LocalTime.of(10, 0), 15), loaded.checklist!!.steps[0].time)
        assertNull(loaded.checklist!!.steps[1].time)
    }

    @Test
    fun `checklist com sobra de horarios do habito carrega sem os horarios do habito`() {
        // Um pod antigo pode regravar as etapas sem limpar habit_times: o hábito tem de continuar abrindo.
        val user = newUser()
        val c = newHabit(user, checklist = Checklist(listOf(Substep(SubstepId("a"), "A", TimeSlot(LocalTime.of(10, 0)))), null))
        habits.insert(c)
        val other = newHabit(user).also { habits.insert(it) }
        dataSource.connection.use { conn ->
            conn.prepareStatement("INSERT INTO habit_times (habit_id, position, start_time, duration_minutes) VALUES (?, 0, ?, NULL)").use { st ->
                st.setObject(1, c.id.value)
                st.setObject(2, LocalTime.of(22, 0))
                st.executeUpdate()
            }
        }
        assertEquals(c, habits.find(user.id, c.id))
        assertEquals(setOf(c.id, other.id), habits.list(user.id, true).map { it.id }.toSet())
    }

    @Test
    fun `horarios de outro usuario nao vazam no list`() {
        val a = newUser()
        val b = newUser()
        val ha = newHabit(a).also { habits.insert(it) }
        val hb = newHabit(b).copy(times = listOf(TimeSlot(LocalTime.of(9, 30)))).also { habits.insert(it) }
        assertEquals(listOf(ha.id), habits.list(a.id, true).map { it.id })
        assertTrue(habits.list(a.id, true).single().times.isEmpty())
        assertEquals(hb.times, habits.list(b.id, true).single().times)
    }

    @Test
    fun `update com versao errada da conflito`() {
        val user = newUser()
        val h = newHabit(user).also { habits.insert(it) }
        val saved = habits.update(h.copy(name = "Novo"))
        assertEquals(1, saved.version)
        assertEquals("Novo", habits.find(user.id, h.id)!!.name)
        assertFailsWith<DomainError.Conflict> { habits.update(h.copy(name = "Velho")) }
    }

    @Test
    fun `reordenar e listar`() {
        val user = newUser()
        val a = newHabit(user).also { habits.insert(it) }
        val b = newHabit(user).copy(sortOrder = 1).also { habits.insert(it) }
        habits.reorder(user.id, listOf(b.id, a.id))
        assertEquals(listOf(b.id, a.id), habits.list(user.id).map { it.id })
    }

    @Test
    fun `incremento atomico em paralelo`() {
        val user = newUser()
        val h = newHabit(user, kind = HabitKind.QUANTITATIVE, goal = Goal(BigDecimal("8"), "", BigDecimal.ONE, GoalMode.REACH))
            .also { habits.insert(it) }
        val pool = Executors.newFixedThreadPool(8)
        repeat(20) { pool.submit { entries.increment(user.id, h.id, d("2026-11-19"), BigDecimal.ONE, null) } }
        pool.shutdown()
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS))
        assertEquals(0, BigDecimal("20").compareTo(entries.list(user.id, h.id).single().value))
    }

    @Test
    fun `increment com cap nao passa do cap`() {
        val user = newUser()
        val h = newHabit(user, kind = HabitKind.QUANTITATIVE, goal = Goal(BigDecimal("2000"), "ml", BigDecimal("250"), GoalMode.REACH))
            .also { habits.insert(it) }
        repeat(10) { entries.increment(user.id, h.id, d("2026-11-19"), BigDecimal("250"), BigDecimal("1900")) }
        assertEquals(0, BigDecimal("1900").compareTo(entries.list(user.id, h.id).single().value))
        entries.increment(user.id, h.id, d("2026-11-18"), BigDecimal("2500"), BigDecimal("1900"))
        assertEquals(0, BigDecimal("1900").compareTo(entries.list(user.id, h.id).first().value))
    }

    @Test
    fun `registros com etapas e filtros de data`() {
        val user = newUser()
        val h = newHabit(user).also { habits.insert(it) }
        entries.put(user.id, h.id, Entry(d("2026-11-18"), BigDecimal("1"), setOf(SubstepId("a"))))
        entries.put(user.id, h.id, Entry(d("2026-11-19"), BigDecimal("0.5")))
        assertEquals(listOf(Entry(d("2026-11-18"), BigDecimal("1"), setOf(SubstepId("a")))), entries.list(user.id, h.id, to = d("2026-11-18")))
        assertEquals(2, entries.listForHabits(user.id, listOf(h.id))[h.id]!!.size)
        assertTrue(entries.delete(user.id, h.id, d("2026-11-19")))
        assertEquals(1, entries.list(user.id, h.id).size)
    }

    @Test
    fun `idempotencia executa a acao uma vez e depois so repete a leitura`() {
        val user = newUser()
        val actions = AtomicInteger()
        val replays = AtomicInteger()
        repeat(2) { idempotency.once(user.id, "k1", action = { actions.incrementAndGet() }, replay = { replays.incrementAndGet() }) }
        assertEquals(1, actions.get())
        assertEquals(1, replays.get())
    }

    @Test
    fun `mesma chave em paralelo soma uma vez so`() {
        val user = newUser()
        val h = newHabit(user, kind = HabitKind.QUANTITATIVE, goal = Goal(BigDecimal("8"), "", BigDecimal.ONE, GoalMode.REACH))
            .also { habits.insert(it) }
        val pool = Executors.newFixedThreadPool(8)
        repeat(10) {
            pool.submit {
                idempotency.once(user.id, "same",
                    action = { entries.increment(user.id, h.id, d("2026-11-19"), BigDecimal.ONE, null) },
                    replay = { entries.list(user.id, h.id).single() })
            }
        }
        pool.shutdown()
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS))
        assertEquals(0, BigDecimal.ONE.compareTo(entries.list(user.id, h.id).single().value))
    }

    @Test
    fun `falha na acao nao registra a chave`() {
        val user = newUser()
        assertFailsWith<IllegalStateException> {
            idempotency.once(user.id, "boom", action = { error("falhou") }, replay = { 0 })
        }
        assertEquals(7, idempotency.once(user.id, "boom", action = { 7 }, replay = { 0 }))
    }

    @Test
    fun `isolamento por usuario e exclusao em cascata`() {
        val user = newUser()
        val h = newHabit(user).also { habits.insert(it) }
        entries.put(user.id, h.id, Entry(d("2026-11-19"), BigDecimal.ONE))
        assertNull(habits.find(newUser().id, h.id))
        assertTrue(habits.delete(user.id, h.id))
        assertTrue(entries.list(user.id, h.id).isEmpty())
    }

    @Test
    fun `usuario por email`() {
        val user = newUser()
        assertEquals(user, users.findByEmail(user.email))
        assertEquals(user, users.find(user.id))
        users.update(user.copy(weekStart = DayOfWeek.SUNDAY))
        assertEquals(DayOfWeek.SUNDAY, users.find(user.id)!!.weekStart)
        assertTrue(users.count() >= 1)
    }

    @Test
    fun `registros de outro usuario nao sao lidos nem alterados`() {
        val owner = newUser()
        val other = newUser()
        val h = newHabit(owner, kind = HabitKind.QUANTITATIVE, goal = Goal(BigDecimal("2000"), "ml", BigDecimal("250"), GoalMode.REACH))
            .also { habits.insert(it) }
        val day = d("2026-11-19")
        entries.put(owner.id, h.id, Entry(day, BigDecimal("500")))

        assertTrue(entries.list(other.id, h.id).isEmpty())
        assertTrue(entries.listForHabits(other.id, listOf(h.id))[h.id].orEmpty().isEmpty())
        assertFailsWith<DomainError.NotFound> { entries.put(other.id, h.id, Entry(day, BigDecimal("1"))) }
        assertFailsWith<DomainError.NotFound> { entries.increment(other.id, h.id, day, BigDecimal("250"), null) }
        assertEquals(false, entries.delete(other.id, h.id, day))

        assertEquals(0, BigDecimal("500").compareTo(entries.list(owner.id, h.id).single().value))
    }

    @Test
    fun `janela de registros e primeiro dia de cada habito`() {
        val user = newUser()
        val h = newHabit(user).also { habits.insert(it) }
        listOf("2026-11-01", "2026-11-10", "2026-11-19").forEach { entries.put(user.id, h.id, Entry(d(it), BigDecimal.ONE)) }
        assertEquals(listOf(d("2026-11-10"), d("2026-11-19")), entries.listForHabits(user.id, listOf(h.id), d("2026-11-05"))[h.id]!!.map { it.day })
        assertEquals(mapOf(h.id to d("2026-11-01")), entries.firstDays(user.id, listOf(h.id)))
        assertTrue(entries.firstDays(newUser().id, listOf(h.id)).isEmpty())
    }

    @Test
    fun `sessao vale so para o dono e ate vencer`() {
        val me = newUser()
        val other = newUser()
        val now = Instant.now()
        val session = sessions.create(me.id, now.plusSeconds(3600))
        assertTrue(sessions.isActive(me.id, session, now))
        assertEquals(false, sessions.isActive(other.id, session, now))
        assertEquals(false, sessions.isActive(me.id, session, now.plusSeconds(3600)))
        assertEquals(false, sessions.extend(other.id, session, now, now.plusSeconds(7200)))
        assertTrue(sessions.extend(me.id, session, now, now.plusSeconds(7200)))
        assertTrue(sessions.isActive(me.id, session, now.plusSeconds(5000)))
    }

    @Test
    fun `encerrar sessao respeita o dono e sair de todos encerra so as do usuario`() {
        val me = newUser()
        val other = newUser()
        val now = Instant.now()
        val a = sessions.create(me.id, now.plusSeconds(3600))
        val b = sessions.create(me.id, now.plusSeconds(3600))
        val theirs = sessions.create(other.id, now.plusSeconds(3600))
        sessions.revoke(other.id, a)
        assertTrue(sessions.isActive(me.id, a, now))
        sessions.revoke(me.id, a)
        assertEquals(false, sessions.isActive(me.id, a, now))
        assertTrue(sessions.isActive(me.id, b, now))
        sessions.revokeAll(me.id)
        assertEquals(false, sessions.isActive(me.id, b, now))
        assertTrue(sessions.isActive(other.id, theirs, now))
    }

    @Test
    fun `falhas de login contam por e-mail dentro da janela e somem ao limpar`() {
        val email = "falha-${UUID.randomUUID()}@streaks.local"
        val now = Instant.now()
        loginFailures.record(email, now.minus(Duration.ofMinutes(20)))
        loginFailures.record(email, now.minusSeconds(60))
        loginFailures.record(email, now)
        loginFailures.record("outro-$email", now)
        assertEquals(2, loginFailures.countSince(email, now.minus(Duration.ofMinutes(15))))
        loginFailures.clear(email)
        assertEquals(0, loginFailures.countSince(email, now.minus(Duration.ofMinutes(15))))
        assertEquals(1, loginFailures.countSince("outro-$email", now.minus(Duration.ofMinutes(15))))
    }
}
