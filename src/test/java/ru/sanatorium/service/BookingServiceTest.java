package ru.sanatorium.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.dto.BookingForm;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStage;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.Treatment;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.exception.NotFoundException;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Бизнес-правила бронирования номеров (BookingService) на настоящей базе.
 */
class BookingServiceTest extends IntegrationTest {

    @Autowired
    private BookingService bookingService;

    private User guest;
    private User staff;
    private Room room;

    @BeforeEach
    void setUp() {
        guest = newGuest();
        staff = userRepository.findByUsername("staff").orElseThrow();
        room = newRoom("3000");
    }

    private BookingForm form(Room r, LocalDate in, LocalDate out) {
        BookingForm f = new BookingForm();
        f.setRoomId(r.getId());
        f.setCheckIn(in);
        f.setCheckOut(out);
        return f;
    }

    private BookingForm editForm(Booking b, LocalDate in, LocalDate out, BookingStatus status) {
        BookingForm f = form(b.getRoom(), in, out);
        f.setStatus(status);
        return f;
    }

    // ---------- Создание ----------

    @Test
    @DisplayName("Гость бронирует номер: статус «Новая», цена номера фиксируется в брони")
    void createByGuest() {
        Booking b = bookingService.create(form(room, TODAY.plusDays(3), TODAY.plusDays(6)), guest, false);

        assertThat(b.getId()).isNotNull();
        assertThat(b.getUser().getId()).isEqualTo(guest.getId());
        assertThat(b.getStatus()).isEqualTo(BookingStatus.NEW);
        assertThat(b.getPricePerNight()).isEqualByComparingTo("3000");
        assertThat(b.getNights()).isEqualTo(3);
        assertThat(b.getTotalPrice()).isEqualByComparingTo("9000");
        assertThat(b.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("Сотрудник оформляет бронь на гостя, но не на сотрудника")
    void createByStaffForGuestOnly() {
        BookingForm f = form(room, TODAY.plusDays(1), TODAY.plusDays(2));
        f.setUserId(guest.getId());
        assertThat(bookingService.create(f, staff, true).getUser().getId()).isEqualTo(guest.getId());

        BookingForm f2 = form(newRoom("100"), TODAY.plusDays(1), TODAY.plusDays(2));
        f2.setUserId(staff.getId());
        assertThatThrownBy(() -> bookingService.create(f2, staff, true))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("только на отдыхающего");
    }

    @Test
    @DisplayName("Проверка дат: выезд после заезда, не в прошлом, не больше 60 суток, не дальше года")
    void createDateRules() {
        assertThatThrownBy(() -> bookingService.create(form(room, null, TODAY), guest, false))
                .hasMessageContaining("Укажите даты");
        assertThatThrownBy(() -> bookingService.create(form(room, TODAY.plusDays(5), TODAY.plusDays(5)), guest, false))
                .hasMessageContaining("позже даты заезда");
        assertThatThrownBy(() -> bookingService.create(form(room, TODAY.minusDays(1), TODAY.plusDays(2)), guest, false))
                .hasMessageContaining("в прошлом");
        assertThatThrownBy(() -> bookingService.create(form(room, TODAY, TODAY.plusDays(61)), guest, false))
                .hasMessageContaining("60 суток");
        assertThatThrownBy(() -> bookingService.create(
                form(room, TODAY.plusYears(1).minusDays(2), TODAY.plusYears(1).plusDays(1)), guest, false))
                .hasMessageContaining("1 год");
        // Ровно 60 суток с сегодняшнего дня - можно
        assertThat(bookingService.create(form(room, TODAY, TODAY.plusDays(60)), guest, false).getNights())
                .isEqualTo(60);
    }

    @Test
    @DisplayName("Пересечение с действующей бронью номера запрещено, отменённая бронь не мешает")
    void overlap() {
        newBooking(guest, room, TODAY.plusDays(10), TODAY.plusDays(15), BookingStatus.CONFIRMED);
        newBooking(guest, room, TODAY.plusDays(20), TODAY.plusDays(25), BookingStatus.CANCELLED);
        User other = newGuest();

        assertThatThrownBy(() -> bookingService.create(form(room, TODAY.plusDays(14), TODAY.plusDays(16)), other, false))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("уже забронирован");
        // Заезд в день выезда предыдущего гостя - не пересечение
        assertThat(bookingService.create(form(room, TODAY.plusDays(15), TODAY.plusDays(17)), other, false)).isNotNull();
        // На даты отменённой брони - можно
        assertThat(bookingService.create(form(room, TODAY.plusDays(20), TODAY.plusDays(22)), other, false)).isNotNull();
    }

    @Test
    @DisplayName("Несуществующий номер и несуществующая бронь - ошибка «не найден»")
    void notFound() {
        BookingForm f = new BookingForm();
        f.setRoomId(-5L);
        f.setCheckIn(TODAY.plusDays(1));
        f.setCheckOut(TODAY.plusDays(2));
        assertThatThrownBy(() -> bookingService.create(f, guest, false)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> bookingService.getById(-1L)).isInstanceOf(NotFoundException.class);
    }

    // ---------- Подтверждение ----------

    @Test
    @DisplayName("Подтверждение новой брони фиксирует время; подтвердить повторно нельзя")
    void confirm() {
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.NEW);
        Booking confirmed = bookingService.confirm(b.getId());
        assertThat(confirmed.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(confirmed.getConfirmedAt()).isEqualTo(NOW);

        assertThatThrownBy(() -> bookingService.confirm(b.getId()))
                .hasMessageContaining("только новую бронь");
    }

    // ---------- Изменение ----------

    @Test
    @DisplayName("Подтверждённую бронь нельзя вернуть в «Новая»")
    void confirmedCannotBecomeNew() {
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.CONFIRMED);
        assertThatThrownBy(() -> bookingService.update(b.getId(),
                editForm(b, b.getCheckIn(), b.getCheckOut(), BookingStatus.NEW)))
                .hasMessageContaining("нельзя вернуть в статус «Новая»");
    }

    @Test
    @DisplayName("Бронь с прошедшей датой заезда нельзя сделать «Новая», в сам день заезда можно")
    void newStatusWithPastCheckIn() {
        Booking past = newBooking(guest, room, TODAY.minusDays(2), TODAY.plusDays(2), BookingStatus.CANCELLED);
        assertThatThrownBy(() -> bookingService.update(past.getId(),
                editForm(past, past.getCheckIn(), past.getCheckOut(), BookingStatus.NEW)))
                .hasMessageContaining("уже прошла");

        Booking today = newBooking(guest, newRoom("500"), TODAY, TODAY.plusDays(2), BookingStatus.CANCELLED);
        BookingService.BookingChange change = bookingService.update(today.getId(),
                editForm(today, today.getCheckIn(), today.getCheckOut(), BookingStatus.NEW));
        assertThat(change.booking().getStatus()).isEqualTo(BookingStatus.NEW);
        assertThat(change.restored()).isTrue();
    }

    @Test
    @DisplayName("Изменённые даты нельзя перенести в прошлое; неизменённая прошедшая дата заезда допустима")
    void changedDatesNotPast() {
        Booking living = newBooking(guest, room, TODAY.minusDays(3), TODAY.plusDays(3), BookingStatus.CONFIRMED);
        assertThatThrownBy(() -> bookingService.update(living.getId(),
                editForm(living, TODAY.minusDays(4), living.getCheckOut(), BookingStatus.CONFIRMED)))
                .hasMessageContaining("Дату заезда нельзя перенести в прошлое");
        assertThatThrownBy(() -> bookingService.update(living.getId(),
                editForm(living, living.getCheckIn(), TODAY.minusDays(1), BookingStatus.CONFIRMED)))
                .hasMessageContaining("Дату выезда нельзя перенести в прошлое");

        // Продление проживания: дата заезда в прошлом, но не меняется
        BookingService.BookingChange change = bookingService.update(living.getId(),
                editForm(living, living.getCheckIn(), TODAY.plusDays(5), null));
        assertThat(change.booking().getCheckOut()).isEqualTo(TODAY.plusDays(5));
        assertThat(change.restored()).isFalse();
    }

    @Test
    @DisplayName("Смена номера берёт цену нового номера, смена дат цену не меняет; гостя можно сменить")
    void updatePriceAndGuest() {
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.NEW);
        room.setPricePerNight(new BigDecimal("9999"));

        BookingForm sameRoom = editForm(b, TODAY.plusDays(2), TODAY.plusDays(4), BookingStatus.NEW);
        assertThat(bookingService.update(b.getId(), sameRoom).booking().getPricePerNight()).isEqualByComparingTo("3000");

        Room other = newRoom("4500");
        BookingForm f = form(other, TODAY.plusDays(2), TODAY.plusDays(4));
        User newGuest = newGuest();
        f.setUserId(newGuest.getId());
        Booking saved = bookingService.update(b.getId(), f).booking();
        assertThat(saved.getPricePerNight()).isEqualByComparingTo("4500");
        assertThat(saved.getUser().getId()).isEqualTo(newGuest.getId());
    }

    @Test
    @DisplayName("Изменение брони проверяет занятость номера (кроме отмены)")
    void updateChecksOverlap() {
        newBooking(newGuest(), room, TODAY.plusDays(10), TODAY.plusDays(12), BookingStatus.NEW);
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.NEW);
        assertThatThrownBy(() -> bookingService.update(b.getId(),
                editForm(b, TODAY.plusDays(9), TODAY.plusDays(11), BookingStatus.NEW)))
                .hasMessageContaining("уже забронирован");
        // Отмена на эти же даты - номер не проверяется
        assertThat(bookingService.update(b.getId(),
                editForm(b, TODAY.plusDays(9), TODAY.plusDays(11), BookingStatus.CANCELLED)).booking().getStatus())
                .isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    @DisplayName("Завершённую бронь нельзя изменить и отменить")
    void finishedBooking() {
        Booking b = newBooking(guest, room, TODAY.minusDays(10), TODAY.minusDays(1), BookingStatus.CONFIRMED);
        assertThat(bookingService.isFinished(b)).isTrue();
        assertThatThrownBy(() -> bookingService.update(b.getId(),
                editForm(b, b.getCheckIn(), b.getCheckOut(), BookingStatus.CANCELLED)))
                .hasMessageContaining("завершена");
        assertThatThrownBy(() -> bookingService.cancel(b.getId(), staff, true))
                .hasMessageContaining("завершена");
        // В день выезда бронь ещё не завершена
        Booking lastDay = newBooking(guest, newRoom("100"), TODAY.minusDays(3), TODAY, BookingStatus.CONFIRMED);
        assertThat(bookingService.isFinished(lastDay)).isFalse();
    }

    @Test
    @DisplayName("Перенос дат отменяет записи гостя, которые больше не попадают в дни проживания")
    void updateCancelsAppointmentsOutsideStay() {
        Treatment t = newTreatment(30);
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(5), BookingStatus.CONFIRMED);
        Appointment inside = newAppointment(guest, t, TODAY.plusDays(2).atTime(9, 0), AppointmentStatus.SCHEDULED);
        Appointment outside = newAppointment(guest, t, TODAY.plusDays(5).atTime(9, 0), AppointmentStatus.SCHEDULED);

        BookingService.BookingChange change = bookingService.update(b.getId(),
                editForm(b, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.CONFIRMED));

        assertThat(change.cancelledAppointments()).isEqualTo(1);
        assertThat(appointmentRepository.findById(inside.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(appointmentRepository.findById(outside.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);
    }

    // ---------- Отмена ----------

    @Test
    @DisplayName("Гость отменяет свою бронь только до заезда, чужую - нельзя")
    void cancelByGuest() {
        Booking future = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.NEW);
        assertThatThrownBy(() -> bookingService.cancel(future.getId(), newGuest(), false))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> bookingService.getForUser(future.getId(), newGuest(), false))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(bookingService.getForUser(future.getId(), guest, false).getId()).isEqualTo(future.getId());

        assertThat(bookingService.cancel(future.getId(), guest, false).booking().getStatus())
                .isEqualTo(BookingStatus.CANCELLED);
        assertThatThrownBy(() -> bookingService.cancel(future.getId(), guest, false))
                .hasMessageContaining("уже отменена");

        Booking started = newBooking(guest, newRoom("100"), TODAY, TODAY.plusDays(3), BookingStatus.CONFIRMED);
        assertThatThrownBy(() -> bookingService.cancel(started.getId(), guest, false))
                .hasMessageContaining("только до даты заезда");
    }

    @Test
    @DisplayName("Отмена брони отменяет предстоящие записи; прошедшая и запись в дни другой брони остаются")
    void cancelWithAppointments() {
        Treatment t = newTreatment(30);
        Booking b = newBooking(guest, room, TODAY.minusDays(1), TODAY.plusDays(4), BookingStatus.CONFIRMED);
        newBooking(guest, newRoom("100"), TODAY.plusDays(3), TODAY.plusDays(6), BookingStatus.CONFIRMED);
        Appointment lost = newAppointment(guest, t, TODAY.plusDays(1).atTime(9, 0), AppointmentStatus.SCHEDULED);
        Appointment kept = newAppointment(guest, t, TODAY.plusDays(4).atTime(9, 0), AppointmentStatus.SCHEDULED);
        Appointment done = newAppointment(guest, t, TODAY.minusDays(1).atTime(9, 0), AppointmentStatus.SCHEDULED);

        BookingService.BookingChange change = bookingService.cancel(b.getId(), staff, true);

        assertThat(change.cancelledAppointments()).isEqualTo(1);
        assertThat(appointmentRepository.findById(done.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(appointmentRepository.findById(lost.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(appointmentRepository.findById(kept.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.SCHEDULED);
    }

    @Test
    @DisplayName("Удаление брони удаляет её и отменяет записи гостя на эти дни")
    void delete() {
        Treatment t = newTreatment(30);
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.CONFIRMED);
        newAppointment(guest, t, TODAY.plusDays(2).atTime(11, 0), AppointmentStatus.SCHEDULED);

        assertThat(bookingService.delete(b.getId())).isEqualTo(1);
        assertThat(bookingRepository.findById(b.getId())).isEmpty();
    }

    // ---------- Автоотмена ----------

    @Test
    @DisplayName("Автоотмена: «Новая» бронь с заездом раньше сегодня отменяется, в день заезда - нет")
    void cancelExpiredNew() {
        Booking expired = newBooking(guest, room, TODAY.minusDays(1), TODAY.plusDays(2), BookingStatus.NEW);
        Booking today = newBooking(guest, newRoom("100"), TODAY, TODAY.plusDays(2), BookingStatus.NEW);

        assertThat(bookingService.cancelExpiredNew()).isEqualTo(1);
        assertThat(bookingRepository.findById(expired.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.CANCELLED);
        assertThat(bookingRepository.findById(today.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.NEW);
    }

    // ---------- Поиск ----------

    @Test
    @DisplayName("Поиск: по состоянию «Проживает», по гостю и номеру; конец периода раньше начала - ошибка")
    void search() {
        Booking living = newBooking(guest, room, TODAY.minusDays(1), TODAY.plusDays(2), BookingStatus.CONFIRMED);
        assertThat(living.stageOn(TODAY)).isEqualTo(BookingStage.LIVING);

        var page = bookingService.search(guest.getId(), BookingStage.LIVING, guest.getUsername(), room.getNumber(),
                TODAY.minusDays(5), TODAY.plusDays(5), PageRequest.of(0, 10));
        assertThat(page.getContent()).extracting(Booking::getId).containsExactly(living.getId());

        for (BookingStage stage : BookingStage.values()) {
            assertThat(bookingService.search(null, stage, null, null, null, null, PageRequest.of(0, 10))).isNotNull();
        }
        assertThatThrownBy(() -> bookingService.search(null, null, null, null, TODAY, TODAY.minusDays(1),
                PageRequest.of(0, 10))).hasMessageContaining("Конец периода");

        assertThat(bookingService.currentAndUpcomingFor(guest.getId(), PageRequest.of(0, 5)).getTotalElements())
                .isEqualTo(1);
    }
}
