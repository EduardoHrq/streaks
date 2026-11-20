package app.streaks.adapter.persistence.habit

import app.streaks.domain.habit.Schedule
import app.streaks.domain.habit.ScheduleUnit
import com.fasterxml.jackson.databind.ObjectMapper
import java.time.DayOfWeek
import java.time.LocalDate

/** Converte [Schedule] para (schedule_type, schedule_params jsonb) e de volta. */
internal class ScheduleJson(private val mapper: ObjectMapper) {

    fun write(schedule: Schedule): Pair<String, String> {
        val (type, params) = when (schedule) {
            Schedule.Daily -> "DAILY" to emptyMap<String, Any>()
            is Schedule.TimesPerWeek -> "TIMES_PER_WEEK" to mapOf("times" to schedule.times)
            is Schedule.TimesPerMonth -> "TIMES_PER_MONTH" to mapOf("times" to schedule.times)
            is Schedule.Weekdays -> "WEEKDAYS" to mapOf("days" to schedule.days.sorted().map { it.name })
            is Schedule.EveryN -> "EVERY_N" to mapOf(
                "every" to schedule.every,
                "unit" to schedule.unit.name,
                "start" to schedule.start.toString(),
                "fromLastDone" to schedule.fromLastDone,
                "monthWeekday" to schedule.monthWeekday,
            )
        }
        return type to mapper.writeValueAsString(params)
    }

    fun read(type: String, json: String): Schedule {
        val p = mapper.readTree(json)
        return when (type) {
            "DAILY" -> Schedule.Daily
            "TIMES_PER_WEEK" -> Schedule.TimesPerWeek(p["times"].asInt())
            "TIMES_PER_MONTH" -> Schedule.TimesPerMonth(p["times"].asInt())
            "WEEKDAYS" -> Schedule.Weekdays(p["days"].map { DayOfWeek.valueOf(it.asText()) }.toSet())
            "EVERY_N" -> Schedule.EveryN(
                every = p["every"].asInt(),
                unit = ScheduleUnit.valueOf(p["unit"].asText()),
                start = LocalDate.parse(p["start"].asText()),
                fromLastDone = p["fromLastDone"].asBoolean(),
                monthWeekday = p["monthWeekday"].asBoolean(),
            )
            else -> error("unknown schedule type $type")
        }
    }
}
