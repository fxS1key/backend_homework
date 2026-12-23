package org.example.backend_homework

import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository

data class Booking(val id: Long, val slotId: Long, val name: String, val status: String)

@Repository
class BookingRepository(private val db: JdbcClient) {
    private val mapper = RowMapper { row, _ ->
        Booking(row.getLong("id"), row.getLong("slot_id"), row.getString("name"), row.getString("status"))
    }

    fun create(slotId: Long, name: String): Booking =
        db.sql("INSERT INTO bookings(slot_id, name) VALUES (:slot, :name) RETURNING *")
            .param("slot", slotId)
            .param("name", name)
            .query(mapper).single()

    fun find(id: Long): Booking? =
        db.sql("SELECT * FROM bookings WHERE id = :id")
            .param("id", id)
            .query(mapper).optional().orElse(null)

    fun list(status: String?, limit: Int, offset: Long): List<Booking> =
        db.sql("""
            SELECT * FROM bookings
            WHERE status = COALESCE(:status, status)
            ORDER BY id LIMIT :limit OFFSET :offset
        """.trimIndent())
            .param("status", status, java.sql.Types.VARCHAR)
            .param("limit", limit)
            .param("offset", offset)
            .query(mapper).list()

    fun cancel(id: Long): Booking? =
        db.sql("""
            UPDATE bookings SET status = 'CANCELLED'
            WHERE id = :id AND status = 'ACTIVE' RETURNING *
        """.trimIndent())
            .param("id", id)
            .query(mapper).optional().orElse(null)
}
