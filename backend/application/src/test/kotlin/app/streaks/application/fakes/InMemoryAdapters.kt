package app.streaks.application.fakes

import app.streaks.application.entry.EntryRepository
import app.streaks.application.entry.IdempotencyStore
import app.streaks.application.habit.HabitRepository
import app.streaks.application.habit.user
import app.streaks.application.user.PasswordHasher
import app.streaks.application.user.LoginFailures
import app.streaks.application.user.SessionStore
import app.streaks.application.user.TokenIssuer
import app.streaks.application.user.UserRepository
import app.streaks.domain.entry.Entry
import app.streaks.domain.habit.Habit
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.SessionId
import app.streaks.domain.shared.UserId
import app.streaks.domain.user.User
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

class InMemoryHabitRepository : HabitRepository {
    val items = linkedMapOf<HabitId, Habit>()
    override fun find(user: UserId, id: HabitId) = items[id]?.takeIf { it.userId == user }
    override fun list(user: UserId, includeArchived: Boolean) =
        items.values.filter { it.userId == user && (includeArchived || it.archivedAt == null) }.sortedBy { it.sortOrder }
    override fun insert(habit: Habit) { items[habit.id] = habit }
    override fun update(habit: Habit): Habit {
        val current = find(habit.userId, habit.id) ?: throw DomainError.NotFound("habit")
        if (current.version != habit.version) throw DomainError.Conflict("stale version")
        return habit.copy(version = habit.version + 1).also { items[it.id] = it }
    }
    override fun delete(user: UserId, id: HabitId) = find(user, id)?.let { items.remove(id) } != null
    override fun reorder(user: UserId, ids: List<HabitId>) {
        ids.forEachIndexed { i, id -> find(user, id)?.let { items[id] = it.copy(sortOrder = i) } }
    }
}

class InMemoryEntryRepository(private val habits: InMemoryHabitRepository) : EntryRepository {
    val items = mutableMapOf<Pair<HabitId, LocalDate>, Entry>()
    /** Quantas vezes o histórico completo de um hábito foi lido (sem limite de datas). */
    var fullLoads = 0
    private fun owns(user: UserId, habit: HabitId) = habits.find(user, habit) != null
    override fun list(user: UserId, habit: HabitId, from: LocalDate?, to: LocalDate?): List<Entry> {
        if (from == null && to == null) fullLoads++
        return slice(user, habit, from, to)
    }
    private fun slice(user: UserId, habit: HabitId, from: LocalDate?, to: LocalDate?) =
        if (!owns(user, habit)) emptyList()
        else items.filterKeys { it.first == habit }.values
            .filter { (from == null || !it.day.isBefore(from)) && (to == null || !it.day.isAfter(to)) }.sortedBy { it.day }
    override fun listForHabits(user: UserId, habits: Collection<HabitId>, from: LocalDate?) =
        habits.associateWith { slice(user, it, from, null) }
    override fun firstDays(user: UserId, habits: Collection<HabitId>) =
        habits.mapNotNull { h -> slice(user, h, null, null).firstOrNull()?.let { h to it.day } }.toMap()
    override fun put(user: UserId, habit: HabitId, entry: Entry) {
        if (!owns(user, habit)) throw DomainError.NotFound("habit")
        items[habit to entry.day] = entry
    }
    @Synchronized
    override fun increment(user: UserId, habit: HabitId, day: LocalDate, by: BigDecimal, cap: BigDecimal?): Entry {
        if (!owns(user, habit)) throw DomainError.NotFound("habit")
        val current = items[habit to day]
        val sum = (current?.value ?: BigDecimal.ZERO) + by
        val value = if (cap != null) sum.min(cap) else sum
        return (current?.copy(value = value) ?: Entry(day, value)).also { items[habit to day] = it }
    }
    override fun delete(user: UserId, habit: HabitId, day: LocalDate) = owns(user, habit) && items.remove(habit to day) != null
}

class InMemoryUserRepository : UserRepository {
    val items = linkedMapOf<UserId, User>()
    override fun findByEmail(email: String) = items.values.firstOrNull { it.email == email.lowercase() }
    override fun find(id: UserId) = items[id]
    override fun insert(user: User) { items[user.id] = user }
    override fun update(user: User) { items[user.id] = user }
    override fun count() = items.size.toLong()
}

class InMemoryIdempotencyStore : IdempotencyStore {
    private val seen = mutableSetOf<Pair<UserId, String>>()
    @Synchronized
    override fun <T> once(user: UserId, key: String, action: () -> T, replay: () -> T): T =
        if ((user to key) in seen) replay() else action().also { seen += user to key }
}

class PlainPasswordHasher : PasswordHasher {
    override fun hash(raw: String) = "plain:$raw"
    override fun matches(raw: String, hash: String) = hash == "plain:$raw"
}

class FixedTokenIssuer : TokenIssuer {
    override fun issue(user: UserId, session: SessionId) = "token-${user.value}-${session.value}"
}

/** Conta as comparações de senha: o login tem de comparar mesmo quando o e-mail não existe. */
class CountingPasswordHasher(private val inner: PasswordHasher = PlainPasswordHasher()) : PasswordHasher by inner {
    var matches = 0
    override fun matches(raw: String, hash: String) = inner.matches(raw, hash).also { matches++ }
}

class InMemorySessionStore : SessionStore {
    private data class Row(val user: UserId, var expiresAt: Instant)
    private val rows = mutableMapOf<SessionId, Row>()

    override fun create(user: UserId, expiresAt: Instant) = SessionId(UUID.randomUUID()).also { rows[it] = Row(user, expiresAt) }
    override fun isActive(user: UserId, session: SessionId, now: Instant) = rows[session]?.let { it.user == user && it.expiresAt > now } == true
    override fun extend(user: UserId, session: SessionId, now: Instant, expiresAt: Instant): Boolean {
        if (!isActive(user, session, now)) return false
        rows.getValue(session).expiresAt = expiresAt
        return true
    }
    override fun revoke(user: UserId, session: SessionId) { if (rows[session]?.user == user) rows.remove(session) }
    override fun revokeAll(user: UserId) { rows.values.removeIf { it.user == user } }
    fun expiresAt(session: SessionId) = rows[session]?.expiresAt
}

class InMemoryLoginFailures : LoginFailures {
    private val rows = mutableListOf<Pair<String, Instant>>()
    override fun countSince(email: String, since: Instant) = rows.count { it.first == email && it.second > since }
    override fun record(email: String, at: Instant) { rows += email to at }
    override fun clear(email: String) { rows.removeIf { it.first == email } }
}

/** Relógio que o teste adianta. */
class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = now
    fun advance(d: Duration) { now = now.plus(d) }
}
