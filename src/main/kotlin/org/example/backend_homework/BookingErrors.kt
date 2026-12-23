package org.example.backend_homework

import jakarta.servlet.http.HttpServletRequest
import org.postgresql.util.PSQLException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import java.net.URI

class BookingMissing : RuntimeException()
class AlreadyCancelled : RuntimeException()

@RestControllerAdvice
class BookingErrors {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(Exception::class)
    fun handle(error: Exception, request: HttpServletRequest): ProblemDetail {
        fun problem(status: HttpStatus, code: String, detail: String) =
            ProblemDetail.forStatusAndDetail(status, detail).apply {
                this.type = URI.create("/problems/$code")
                instance = URI.create(request.requestURI)
            }

        fun internal(): ProblemDetail {
            log.error("Ошибка обработки запроса", error)
            return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", "Внутренняя ошибка")
        }

        return when (error) {
            is IllegalArgumentException, is HttpMessageNotReadableException, is MethodArgumentTypeMismatchException ->
                problem(HttpStatus.BAD_REQUEST, "invalid-request", "Неверные данные")
            is BookingMissing -> problem(HttpStatus.NOT_FOUND, "booking-not-found", "Заявка не найдена")
            is AlreadyCancelled -> problem(HttpStatus.CONFLICT, "already-cancelled", "Заявка уже отменена")
            is DataIntegrityViolationException -> {
                val cause = error.mostSpecificCause as? PSQLException
                when (cause?.serverErrorMessage?.constraint) {
                    "fk_booking_slot" -> problem(HttpStatus.NOT_FOUND, "slot-not-found", "Слот не найден")
                    "one_active_booking" -> problem(HttpStatus.CONFLICT, "slot-busy", "Слот занят")
                    else -> internal()
                }
            }
            else -> internal()
        }
    }
}
