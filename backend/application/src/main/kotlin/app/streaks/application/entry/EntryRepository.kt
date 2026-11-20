package app.streaks.application.entry

import app.streaks.domain.entry.Entry
import app.streaks.domain.shared.HabitId
import app.streaks.domain.shared.UserId
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Registros por dia. Toda operação recebe o dono: um hábito de outro usuário não tem registros visíveis,
 * e gravar nele lança `DomainError.NotFound`.
 */
interface EntryRepository {
    fun list(user: UserId, habit: HabitId, from: LocalDate? = null, to: LocalDate? = null): List<Entry>
    /** Os registros de vários hábitos; com [from], só a partir dessa data. */
    fun listForHabits(user: UserId, habits: Collection<HabitId>, from: LocalDate? = null): Map<HabitId, List<Entry>>

    /** O dia do primeiro registro de cada hábito (só os que têm algum registro). */
    fun firstDays(user: UserId, habits: Collection<HabitId>): Map<HabitId, LocalDate>
    fun put(user: UserId, habit: HabitId, entry: Entry)

    /** Soma [by] ao valor do dia de forma atômica (cria o registro se não existir), sem passar de [cap] quando houver. */
    fun increment(user: UserId, habit: HabitId, day: LocalDate, by: BigDecimal, cap: BigDecimal?): Entry
    fun delete(user: UserId, habit: HabitId, day: LocalDate): Boolean
}
