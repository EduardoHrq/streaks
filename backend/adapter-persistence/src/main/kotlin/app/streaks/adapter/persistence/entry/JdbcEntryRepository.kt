package app.streaks.adapter.persistence.entry

import app.streaks.adapter.persistence.jdbc.normalized
import app.streaks.adapter.persistence.jdbc.query
import app.streaks.adapter.persistence.jdbc.textArray
import app.streaks.adapter.persistence.jdbc.update
import app.streaks.adapter.persistence.jdbc.uuid
import app.streaks.adapter.persistence.jdbc.date
import app.streaks.application.entry.EntryRepository
import app.streaks.domain.entry.Entry
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.SubstepId
import app.streaks.domain.shared.UserId
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import org.eclipse.microprofile.faulttolerance.Retry
import org.eclipse.microprofile.faulttolerance.Timeout
import java.math.BigDecimal
import java.sql.ResultSet
import java.sql.SQLTransientException
import java.time.LocalDate
import javax.sql.DataSource

/** Toda consulta passa pelo dono do hábito (`habits.user_id`), não só pelo id do hábito. */
@ApplicationScoped
@Transactional
@Timeout(2000)
class JdbcEntryRepository(private val ds: DataSource) : EntryRepository {

    // Leitura sem transação própria (junta-se a uma que já exista): assim a nova tentativa não cai
    // numa transação que o Postgres já abortou depois do primeiro erro.
    @Transactional(Transactional.TxType.SUPPORTS)
    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun list(user: UserId, habit: HabitId, from: LocalDate?, to: LocalDate?): List<Entry> = ds.query(
        """SELECT $COLUMNS FROM entries e JOIN habits h ON h.id = e.habit_id
           WHERE e.habit_id = ? AND h.user_id = ?
             AND (?::date IS NULL OR e.day >= ?::date) AND (?::date IS NULL OR e.day <= ?::date)
           ORDER BY e.day""",
        habit.value, user.value, from, from, to, to, map = ::map,
    )

    // Leitura sem transação própria (junta-se a uma que já exista): assim a nova tentativa não cai
    // numa transação que o Postgres já abortou depois do primeiro erro.
    @Transactional(Transactional.TxType.SUPPORTS)
    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun listForHabits(user: UserId, habits: Collection<HabitId>, from: LocalDate?): Map<HabitId, List<Entry>> {
        if (habits.isEmpty()) return emptyMap()
        val rows = ds.query(
            """SELECT $COLUMNS FROM entries e JOIN habits h ON h.id = e.habit_id
               WHERE e.habit_id = ANY(?::uuid[]) AND h.user_id = ? AND (?::date IS NULL OR e.day >= ?::date)
               ORDER BY e.day""",
            habits.map { it.value.toString() }.toTypedArray(), user.value, from, from,
        ) { rs -> HabitId(rs.uuid("habit_id")) to map(rs) }
        val grouped = rows.groupBy({ it.first }, { it.second })
        return habits.associateWith { grouped[it].orEmpty() }
    }

    // Leitura sem transação própria (junta-se a uma que já exista).
    @Transactional(Transactional.TxType.SUPPORTS)
    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun firstDays(user: UserId, habits: Collection<HabitId>): Map<HabitId, LocalDate> {
        if (habits.isEmpty()) return emptyMap()
        return ds.query(
            """SELECT e.habit_id, min(e.day) AS first_day FROM entries e JOIN habits h ON h.id = e.habit_id
               WHERE e.habit_id = ANY(?::uuid[]) AND h.user_id = ?
               GROUP BY e.habit_id""",
            habits.map { it.value.toString() }.toTypedArray(), user.value,
        ) { rs -> HabitId(rs.uuid("habit_id")) to rs.date("first_day") }.toMap()
    }

    override fun put(user: UserId, habit: HabitId, entry: Entry) {
        val written = ds.update(
            """INSERT INTO entries (habit_id, day, value, steps)
               SELECT h.id, ?, ?, ? FROM habits h WHERE h.id = ? AND h.user_id = ?
               ON CONFLICT (habit_id, day) DO UPDATE SET value = EXCLUDED.value, steps = EXCLUDED.steps, logged_at = now()""",
            entry.day, entry.value, entry.steps.map { it.value }.toTypedArray(), habit.value, user.value,
        )
        if (written == 0) throw DomainError.NotFound("habit")
    }

    override fun increment(user: UserId, habit: HabitId, day: LocalDate, by: BigDecimal, cap: BigDecimal?): Entry = ds.query(
        """INSERT INTO entries (habit_id, day, value)
           SELECT h.id, ?, LEAST(?::numeric, COALESCE(?::numeric, ?::numeric)) FROM habits h WHERE h.id = ? AND h.user_id = ?
           ON CONFLICT (habit_id, day) DO UPDATE
           SET value = LEAST(entries.value + ?::numeric, COALESCE(?::numeric, entries.value + ?::numeric)), logged_at = now()
           RETURNING habit_id, day, value, steps""",
        day, by, cap, by, habit.value, user.value, by, cap, by, map = ::map,
    ).singleOrNull() ?: throw DomainError.NotFound("habit")

    override fun delete(user: UserId, habit: HabitId, day: LocalDate): Boolean = ds.update(
        "DELETE FROM entries e USING habits h WHERE e.habit_id = h.id AND h.user_id = ? AND e.habit_id = ? AND e.day = ?",
        user.value, habit.value, day,
    ) > 0

    private fun map(rs: ResultSet) = Entry(
        day = rs.date("day"),
        value = rs.getBigDecimal("value").normalized(),
        steps = rs.textArray("steps").map(::SubstepId).toSet(),
    )

    private companion object {
        const val COLUMNS = "e.habit_id, e.day, e.value, e.steps"
    }
}
