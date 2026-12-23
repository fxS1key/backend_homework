package org.example.backend_homework

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BookingPageTests {
    private val rows = (1L..3L).map { Booking(it, it, "Анна", "ACTIVE") }

    @Test
    fun nextPage() {
        val page = PageRequest(0, 2).result(rows)
        assertEquals(rows.take(2), page.items)
        assertTrue(page.hasNext)
        assertEquals(2L, PageRequest(1, 2).offset)
    }

    @Test
    fun fullLastPage() {
        val page = PageRequest(0, 3).result(rows)
        assertEquals(rows, page.items)
        assertFalse(page.hasNext)
    }

    @Test
    fun invalidSize() {
        for (size in listOf(0, -1, 101)) {
            assertFailsWith<IllegalArgumentException> { PageRequest(0, size) }
        }
    }
}
