package app.streaks.adapter.persistence.jdbc

import java.math.BigDecimal
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.time.LocalDate
import java.util.UUID
import javax.sql.DataSource

internal fun <T> DataSource.query(sql: String, vararg params: Any?, map: (ResultSet) -> T): List<T> =
    connection.use { c ->
        c.prepare(sql, params).use { st -> st.executeQuery().use { rs -> buildList { while (rs.next()) add(map(rs)) } } }
    }

internal fun DataSource.update(sql: String, vararg params: Any?): Int =
    connection.use { c -> c.prepare(sql, params).use { it.executeUpdate() } }

internal fun DataSource.batch(sql: String, rows: List<List<Any?>>) {
    if (rows.isEmpty()) return
    connection.use { c ->
        c.prepareStatement(sql).use { st ->
            rows.forEach { row -> row.forEachIndexed { i, v -> st.bind(c, i + 1, v) }; st.addBatch() }
            st.executeBatch()
        }
    }
}

private fun Connection.prepare(sql: String, params: Array<out Any?>): PreparedStatement =
    prepareStatement(sql).also { st -> params.forEachIndexed { i, v -> st.bind(this, i + 1, v) } }

private fun PreparedStatement.bind(c: Connection, index: Int, value: Any?) {
    when (value) {
        null -> setObject(index, null)
        is LocalDate -> setObject(index, value)
        is UUID -> setObject(index, value)
        is Array<*> -> setArray(index, c.createArrayOf("text", value))
        else -> setObject(index, value)
    }
}

internal fun ResultSet.uuid(column: String): UUID = getObject(column, UUID::class.java)
internal fun ResultSet.date(column: String): LocalDate = getObject(column, LocalDate::class.java)

@Suppress("UNCHECKED_CAST")
internal fun ResultSet.textArray(column: String): List<String> =
    (getArray(column)?.array as? Array<String>)?.toList().orEmpty()

/** numeric(12,3) volta como 8.000; normaliza para a menor escala não negativa (8, 0.5, 250). */
internal fun BigDecimal.normalized(): BigDecimal =
    stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
