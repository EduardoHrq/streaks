package app.streaks.application.entry

import app.streaks.domain.entry.Entry
import app.streaks.domain.shared.HabitId
import java.math.BigDecimal
import java.time.LocalDate

interface EntryRepository {
    fun list(habit: HabitId, from: LocalDate? = null, to: LocalDate? = null): List<Entry>
    fun listForHabits(habits: Collection<HabitId>): Map<HabitId, List<Entry>>
    fun put(habit: HabitId, entry: Entry)

    /** Soma [by] ao valor do dia de forma atômica (cria o registro se não existir), sem passar de [cap] quando houver. */
    fun increment(habit: HabitId, day: LocalDate, by: BigDecimal, cap: BigDecimal?): Entry
    fun delete(habit: HabitId, day: LocalDate): Boolean
}
