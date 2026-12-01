package ru.sanatorium.dto;

import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;

import java.time.LocalDate;

/**
 * Данные формы брони. Гостя ({@code userId}) и статус ({@code status}) выбирает только сотрудник,
 * отдыхающий бронирует на себя.
 */
public class BookingForm {

    /** Гость, на которого оформляется бронь (выбирает сотрудник). */
    private Long userId;

    @NotNull(message = "Выберите номер")
    private Long roomId;

    @NotNull(message = "Укажите дату заезда")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate checkIn;

    @NotNull(message = "Укажите дату выезда")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate checkOut;

    /** Статус - только в форме «Изменить» у сотрудника. */
    private BookingStatus status;

    /**
     * @param b бронь из базы
     * @return форма, заполненная данными брони (для страницы «Изменить»)
     */
    public static BookingForm from(Booking b) {
        BookingForm f = new BookingForm();
        f.setUserId(b.getUser().getId());
        f.setRoomId(b.getRoom().getId());
        f.setCheckIn(b.getCheckIn());
        f.setCheckOut(b.getCheckOut());
        f.setStatus(b.getStatus());
        return f;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public void setCheckIn(LocalDate checkIn) {
        this.checkIn = checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public void setCheckOut(LocalDate checkOut) {
        this.checkOut = checkOut;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }
}
