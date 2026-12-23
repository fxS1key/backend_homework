package org.example.backend_homework

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI

data class CreateBooking(val slotId: Long, val name: String)
data class BookingPage(val items: List<Booking>, val hasNext: Boolean)

class PageRequest(page: Int, val size: Int) {
    init {
        require(page >= 0 && size in 1..100)
    }

    val offset = page.toLong() * size

    // Запрашиваем одну дополнительную строку, чтобы обойтись без COUNT(*).
    fun result(rows: List<Booking>) = BookingPage(rows.take(size), rows.size > size)
}

@RestController
@RequestMapping("/bookings")
class BookingController(private val bookings: BookingRepository) {
    @PostMapping
    fun create(@RequestBody request: CreateBooking): ResponseEntity<Booking> {
        require(request.slotId > 0 && request.name.isNotBlank() && request.name.length <= 80)
        val booking = bookings.create(request.slotId, request.name)
        return ResponseEntity.created(URI.create("/bookings/${booking.id}")).body(booking)
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): Booking {
        require(id > 0)
        return bookings.find(id) ?: throw BookingMissing()
    }

    @GetMapping
    fun list(
        @RequestParam(required = false) status: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ): BookingPage {
        require(status == null || status == "ACTIVE" || status == "CANCELLED")
        val paging = PageRequest(page, size)
        return paging.result(bookings.list(status, size + 1, paging.offset))
    }

    @PostMapping("/{id}/cancellations")
    fun cancel(@PathVariable id: Long): Booking {
        require(id > 0)
        bookings.cancel(id)?.let { return it }
        if (bookings.find(id) == null) throw BookingMissing()
        throw AlreadyCancelled()
    }
}
