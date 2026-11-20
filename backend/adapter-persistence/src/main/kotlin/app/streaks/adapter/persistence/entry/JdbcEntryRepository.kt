package app.streaks.adapter.persistence.entry

import app.streaks.adapter.persistence.jdbc.date
import app.streaks.adapter.persistence.jdbc.normalized
import app.streaks.adapter.persistence.jdbc.query
import app.streaks.adapter.persistence.jdbc.textArray
import app.streaks.adapter.persistence.jdbc.update
import app.streaks.adapter.persistence.jdbc.uuid
import app.streaks.application.entry.EntryRepository
import app.streaks.domain.entry.Entry
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.SubstepId
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import java.math.BigDecimal
import java.sql.ResultSet
import java.sql.SQLTransientException
import java.time.LocalDate
import javax.sql.DataSource
import org.eclipse.microprofile.faulttolerance.Retry
import org.eclipse.microprofile.faulttolerance.Timeout

@ApplicationScoped
@Transactional
@Timeout(2000)
class JdbcEntryRepository(private val ds: DataSource) : EntryRepository {

    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun list(habit: HabitId, from: LocalDate?, to: LocalDate?): List<Entry> = ds.query(
        "SELECT * FROM entries WHERE habit_id = ? AND (?::date IS NULL OR day >= ?::date) " +
            "AND (?::date IS NULL OR day <= ?::date) ORDER BY day",
        habit.value, from, from, to, to, map = ::map,
    )

    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun listForHabits(habits: Collection<HabitId>): Map<HabitId, List<Entry>> {
        if (habits.isEmpty()) return emptyMap()
        val rows = ds.query(
            "SELECT * FROM entries WHERE habit_id = ANY(?::uuid[]) ORDER BY day",
            habits.map { it.value.toString() }.toTypedArray(),
        ) { rs -> HabitId(rs.uuid("habit_id")) to map(rs) }
        val grouped = rows.groupBy({ it.first }, { it.second })
        return habits.associateWith { grouped[it].orEmpty() }
    }

    override fun put(habit: HabitId, entry: Entry) {
        ds.update(
            """INSERT INTO entries (habit_id, day, value, steps) VALUES (?, ?, ?, ?)
               ON CONFLICT (habit_id, day) DO UPDATE SET value = EXCLUDED.value, steps = EXCLUDED.steps,
               logged_at = now()""",
            habit.value, entry.day, entry.value, entry.steps.map { it.value }.toTypedArray(),
        )
    }

    override fun increment(habit: HabitId, day: LocalDate, by: BigDecimal, cap: BigDecimal?): Entry = ds.query(
        """INSERT INTO entries (habit_id, day, value) VALUES (?, ?, LEAST(?::numeric, COALESCE(?::numeric, ?::numeric)))
           ON CONFLICT (habit_id, day) DO UPDATE
           SET value = LEAST(entries.value + ?::numeric, COALESCE(?::numeric, entries.value + ?::numeric)), logged_at = now()
           RETURNING *""",
        habit.value, day, by, cap, by, by, cap, by, map = ::map,
    ).single()

    override fun delete(habit: HabitId, day: LocalDate): Boolean =
        ds.update("DELETE FROM entries WHERE habit_id = ? AND day = ?", habit.value, day) > 0

    private fun map(rs: ResultSet) = Entry(
        day = rs.date("day"),
        value = rs.getBigDecimal("value").normalized(),
        steps = rs.textArray("steps").map { SubstepId(it) }.toSet(),
    )
}
