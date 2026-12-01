package app.streaks.adapter.persistence.habit

import app.streaks.adapter.persistence.jdbc.batch
import app.streaks.adapter.persistence.jdbc.date
import app.streaks.adapter.persistence.jdbc.normalized
import app.streaks.adapter.persistence.jdbc.query
import app.streaks.adapter.persistence.jdbc.update
import app.streaks.adapter.persistence.jdbc.uuid
import app.streaks.application.habit.HabitRepository
import app.streaks.domain.habit.Checklist
import app.streaks.domain.habit.Goal
import app.streaks.domain.habit.GoalChange
import app.streaks.domain.habit.GoalMode
import app.streaks.domain.habit.Habit
import app.streaks.domain.habit.HabitKind
import app.streaks.domain.habit.Substep
import app.streaks.domain.habit.TimeSlot
import app.streaks.domain.shared.DomainError
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.SubstepId
import app.streaks.domain.shared.UserId
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional
import java.sql.ResultSet
import java.sql.SQLTransientException
import java.sql.Timestamp
import java.time.LocalTime
import java.util.UUID
import javax.sql.DataSource
import org.eclipse.microprofile.faulttolerance.Retry
import org.eclipse.microprofile.faulttolerance.Timeout

@ApplicationScoped
@Transactional
@Timeout(2000)
class JdbcHabitRepository(private val ds: DataSource, mapper: ObjectMapper) : HabitRepository {
    private val schedules = ScheduleJson(mapper)

    // Leitura sem transação própria (junta-se a uma que já exista): assim a nova tentativa não cai
    // numa transação que o Postgres já abortou depois do primeiro erro.
    @Transactional(Transactional.TxType.SUPPORTS)
    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun find(user: UserId, id: HabitId): Habit? =
        load("SELECT $HABIT_COLUMNS FROM habits WHERE id = ? AND user_id = ?", id.value, user.value).firstOrNull()

    // Leitura sem transação própria (junta-se a uma que já exista): assim a nova tentativa não cai
    // numa transação que o Postgres já abortou depois do primeiro erro.
    @Transactional(Transactional.TxType.SUPPORTS)
    @Retry(maxRetries = 2, delay = 100, retryOn = [SQLTransientException::class])
    override fun list(user: UserId, includeArchived: Boolean): List<Habit> = load(
        "SELECT $HABIT_COLUMNS FROM habits WHERE user_id = ? " +
            (if (includeArchived) "" else "AND archived_at IS NULL ") + "ORDER BY sort_order, created_at",
        user.value,
    )

    override fun insert(habit: Habit) {
        val (type, params) = schedules.write(habit.schedule)
        ds.update(
            """INSERT INTO habits (id, user_id, name, icon, color, category, kind, sort_order, schedule_type,
               schedule_params, goal_target, goal_unit, goal_increment, goal_mode, checklist_required, created_on,
               archived_at, version, description, allow_extra) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            habit.id.value, habit.userId.value, habit.name, habit.icon, habit.color, habit.category, habit.kind.name,
            habit.sortOrder, type, params, habit.goal.target, habit.goal.unit, habit.goal.increment,
            habit.goal.mode.name, habit.checklist?.required, habit.createdOn,
            habit.archivedAt?.let { Timestamp.from(it) }, habit.version, habit.description, habit.allowExtra,
        )
        writeChildren(habit)
    }

    override fun update(habit: Habit): Habit {
        val (type, params) = schedules.write(habit.schedule)
        val changed = ds.update(
            """UPDATE habits SET name = ?, icon = ?, color = ?, category = ?, kind = ?, sort_order = ?,
               schedule_type = ?, schedule_params = ?::jsonb, goal_target = ?, goal_unit = ?, goal_increment = ?,
               goal_mode = ?, checklist_required = ?, archived_at = ?, description = ?, allow_extra = ?,
               version = version + 1
               WHERE id = ? AND user_id = ? AND version = ?""",
            habit.name, habit.icon, habit.color, habit.category, habit.kind.name, habit.sortOrder, type, params,
            habit.goal.target, habit.goal.unit, habit.goal.increment, habit.goal.mode.name,
            habit.checklist?.required, habit.archivedAt?.let { Timestamp.from(it) }, habit.description, habit.allowExtra,
            habit.id.value, habit.userId.value, habit.version,
        )
        if (changed == 0) {
            if (find(habit.userId, habit.id) == null) throw DomainError.NotFound("habit")
            throw DomainError.Conflict("habit was changed by someone else")
        }
        ds.update("DELETE FROM habit_substeps WHERE habit_id = ?", habit.id.value)
        ds.update("DELETE FROM habit_times WHERE habit_id = ?", habit.id.value)
        ds.update("DELETE FROM habit_goal_history WHERE habit_id = ?", habit.id.value)
        writeChildren(habit)
        return habit.copy(version = habit.version + 1)
    }

    override fun delete(user: UserId, id: HabitId): Boolean =
        ds.update("DELETE FROM habits WHERE id = ? AND user_id = ?", id.value, user.value) > 0

    override fun reorder(user: UserId, ids: List<HabitId>) {
        ds.batch(
            "UPDATE habits SET sort_order = ? WHERE id = ? AND user_id = ?",
            ids.mapIndexed { i, id -> listOf(i, id.value, user.value) },
        )
    }

    private fun writeChildren(habit: Habit) {
        ds.batch(
            "INSERT INTO habit_substeps (habit_id, id, title, position, start_time, duration_minutes) VALUES (?, ?, ?, ?, ?, ?)",
            habit.checklist?.steps.orEmpty().mapIndexed { i, s ->
                listOf(habit.id.value, s.id.value, s.title, i, s.time?.start, s.time?.durationMinutes)
            },
        )
        ds.batch(
            "INSERT INTO habit_times (habit_id, position, start_time, duration_minutes) VALUES (?, ?, ?, ?)",
            habit.times.sortedBy { it.start }.mapIndexed { i, t -> listOf(habit.id.value, i, t.start, t.durationMinutes) },
        )
        ds.batch(
            "INSERT INTO habit_goal_history (habit_id, valid_from, target, previous_target) VALUES (?, ?, ?, ?)",
            habit.goalHistory.map { listOf(habit.id.value, it.validFrom, it.target, it.previousTarget) },
        )
    }

    private fun load(sql: String, vararg params: Any?): List<Habit> {
        val rows = ds.query(sql, *params) { rs -> readRow(rs) }
        if (rows.isEmpty()) return emptyList()
        val ids = rows.map { it.id }.toTypedArray()
        val steps = ds.query(
            "SELECT habit_id, id, title, start_time, duration_minutes FROM habit_substeps WHERE habit_id = ANY(?::uuid[]) ORDER BY position",
            ids.map { it.toString() }.toTypedArray(),
        ) { rs -> rs.uuid("habit_id") to Substep(SubstepId(rs.getString("id")), rs.getString("title"), rs.slot()) }
            .groupBy({ it.first }, { it.second })
        val times = ds.query(
            "SELECT habit_id, start_time, duration_minutes FROM habit_times WHERE habit_id = ANY(?::uuid[]) ORDER BY position",
            ids.map { it.toString() }.toTypedArray(),
        ) { rs -> rs.uuid("habit_id") to rs.slot()!! }.groupBy({ it.first }, { it.second })
        val history = ds.query(
            "SELECT habit_id, valid_from, target, previous_target FROM habit_goal_history WHERE habit_id = ANY(?::uuid[]) ORDER BY valid_from",
            ids.map { it.toString() }.toTypedArray(),
        ) { rs ->
            rs.uuid("habit_id") to GoalChange(
                rs.date("valid_from"),
                rs.getBigDecimal("target").normalized(),
                rs.getBigDecimal("previous_target").normalized(),
            )
        }.groupBy({ it.first }, { it.second })
        // Com checklist, os horários moram nas etapas. Sobra em habit_times (um pod antigo que regravou as etapas
        // sem limpá-la) é ignorada aqui, para o hábito continuar abrindo; o próximo update a apaga.
        return rows.map { row ->
            val habitTimes = if (steps.containsKey(row.id)) emptyList() else times[row.id].orEmpty()
            row.toHabit(steps[row.id], history[row.id].orEmpty(), habitTimes)
        }
    }

    private inner class HabitRow(rs: ResultSet) {
        val id: UUID = rs.uuid("id")
        val userId: UUID = rs.uuid("user_id")
        val name: String = rs.getString("name")
        val icon: String = rs.getString("icon")
        val color: String = rs.getString("color")
        val category: String = rs.getString("category")
        val kind = HabitKind.valueOf(rs.getString("kind"))
        val sortOrder = rs.getInt("sort_order")
        val schedule = schedules.read(rs.getString("schedule_type"), rs.getString("schedule_params"))
        val goal = Goal(
            rs.getBigDecimal("goal_target").normalized(),
            rs.getString("goal_unit"),
            rs.getBigDecimal("goal_increment").normalized(),
            GoalMode.valueOf(rs.getString("goal_mode")),
        )
        val required: Int? = rs.getInt("checklist_required").takeUnless { rs.wasNull() }
        val createdOn = rs.date("created_on")
        val archivedAt = rs.getTimestamp("archived_at")?.toInstant()
        val version = rs.getLong("version")
        val description: String = rs.getString("description")
        val allowExtra = rs.getBoolean("allow_extra")

        fun toHabit(steps: List<Substep>?, history: List<GoalChange>, times: List<TimeSlot>) = Habit(
            id = HabitId(id), userId = UserId(userId), name = name, icon = icon, color = color,
            category = category, kind = kind, schedule = schedule, goal = goal,
            checklist = steps?.let { Checklist(it, required) }, goalHistory = history, sortOrder = sortOrder,
            createdOn = createdOn, archivedAt = archivedAt, version = version,
            description = description, allowExtra = allowExtra, times = times,
        )
    }

    private fun ResultSet.slot(): TimeSlot? = getObject("start_time", LocalTime::class.java)?.let { start ->
        TimeSlot(start, getInt("duration_minutes").takeUnless { wasNull() })
    }

    private fun readRow(rs: ResultSet) = HabitRow(rs)

    private companion object {
        /** As colunas que [HabitRow] lê, por nome: uma coluna renomeada quebra a consulta, não o mapeamento. */
        const val HABIT_COLUMNS = "id, user_id, name, icon, color, category, kind, sort_order, schedule_type, schedule_params, " +
            "goal_target, goal_unit, goal_increment, goal_mode, checklist_required, created_on, archived_at, version, " +
            "description, allow_extra"
    }
}
