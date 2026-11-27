package ru.sanatorium.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.dto.AppointmentForm;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStage;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Treatment;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.BusinessRuleException;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Бизнес-правила записи на процедуры (AppointmentService) на настоящей базе.
 * У тестового гостя есть подтверждённая бронь с позавчера по TODAY + 5 дней.
 */
class AppointmentServiceTest extends IntegrationTest {

    @Autowired
    private AppointmentService appointmentService;

    private User guest;
    private User staff;
    private Treatment treatment;
    private LocalDate tomorrow;

    @BeforeEach
    void setUp() {
        guest = newGuest();
        staff = userRepository.findByUsername("staff").orElseThrow();
        treatment = newTreatment(60);
        newBooking(guest, newRoom("2000"), TODAY.minusDays(2), TODAY.plusDays(5), BookingStatus.CONFIRMED);
        tomorrow = TODAY.plusDays(1);
    }

    private AppointmentForm form(LocalDateTime start) {
        AppointmentForm f = new AppointmentForm();
        f.setTreatmentId(treatment.getId());
        f.setDateTime(start);
        return f;
    }

    // ---------- Создание ----------

    @Test
    @DisplayName("Гость записывается на день проживания: длительность берётся из процедуры")
    void createByGuest() {
        Appointment a = appointmentService.create(form(tomorrow.atTime(10, 15)), guest, false);
        assertThat(a.getStatus()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(a.getDurationMinutes()).isEqualTo(60);
        assertThat(a.getEndTime()).isEqualTo(tomorrow.atTime(11, 15));
        assertThat(a.getCreatedAt()).isEqualTo(NOW);
        assertThat(a.stageAt(NOW)).isEqualTo(AppointmentStage.SCHEDULED);
    }

    @Test
    @DisplayName("Сотрудник записывает гостя; на сотрудника записать нельзя")
    void createByStaff() {
        AppointmentForm f = form(tomorrow.atTime(12, 0));
        f.setUserId(guest.getId());
        assertThat(appointmentService.create(f, staff, true).getUser().getId()).isEqualTo(guest.getId());

        AppointmentForm toStaff = form(tomorrow.atTime(14, 0));
        toStaff.setUserId(staff.getId());
        assertThatThrownBy(() -> appointmentService.create(toStaff, staff, true))
                .hasMessageContaining("только на отдыхающего");
    }

    @Test
    @DisplayName("Время: с 08:00 до 20:00, шаг 15 минут, не в прошлом, не дальше года")
    void timeRules() {
        assertThatThrownBy(() -> appointmentService.create(form(null), guest, false))
                .hasMessageContaining("Укажите дату и время");
        assertThatThrownBy(() -> appointmentService.create(form(TODAY.atTime(9, 0)), guest, false))
                .hasMessageContaining("прошедшее время");
        assertThatThrownBy(() -> appointmentService.create(form(tomorrow.atTime(10, 10)), guest, false))
                .hasMessageContaining("шагом 15 минут");
        assertThatThrownBy(() -> appointmentService.create(form(tomorrow.atTime(7, 45)), guest, false))
                .hasMessageContaining("не раньше 08:00");
        assertThatThrownBy(() -> appointmentService.create(form(tomorrow.atTime(19, 15)), guest, false))
                .hasMessageContaining("не позже 20:00");
        assertThatThrownBy(() -> appointmentService.create(form(TODAY.plusYears(1).plusDays(1).atTime(10, 0)),
                guest, false))
                .hasMessageContaining("1 год");
        // Ровно до 20:00 - можно
        assertThat(appointmentService.create(form(tomorrow.atTime(19, 0)), guest, false)).isNotNull();
    }

    @Test
    @DisplayName("Записаться можно только на день подтверждённой брони")
    void onlyDuringConfirmedStay() {
        // Дней проживания нет
        assertThatThrownBy(() -> appointmentService.create(form(TODAY.plusDays(10).atTime(10, 0)), guest, false))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("у вас нет проживания");
        AppointmentForm f = form(TODAY.plusDays(10).atTime(10, 0));
        f.setUserId(guest.getId());
        assertThatThrownBy(() -> appointmentService.create(f, staff, true))
                .hasMessageContaining("у гостя");

        // Есть только новая (не подтверждённая) бронь
        Booking pending = newBooking(guest, newRoom("100"), TODAY.plusDays(9), TODAY.plusDays(12), BookingStatus.NEW);
        assertThatThrownBy(() -> appointmentService.create(form(TODAY.plusDays(10).atTime(10, 0)), guest, false))
                .hasMessageContaining("Бронь №" + pending.getId() + " на эти дни ещё не подтверждена");

        // День выезда - ещё день проживания
        assertThat(appointmentService.create(form(TODAY.plusDays(5).atTime(9, 0)), guest, false)).isNotNull();
    }

    @Test
    @DisplayName("Записи одного гостя не пересекаются по времени, впритык - можно")
    void noOverlap() {
        newAppointment(guest, treatment, tomorrow.atTime(10, 0), AppointmentStatus.SCHEDULED);
        assertThatThrownBy(() -> appointmentService.create(form(tomorrow.atTime(10, 45)), guest, false))
                .hasMessageContaining("уже есть запись");
        assertThatThrownBy(() -> appointmentService.create(form(tomorrow.atTime(9, 15)), guest, false))
                .hasMessageContaining("уже есть запись");
        assertThat(appointmentService.create(form(tomorrow.atTime(11, 0)), guest, false)).isNotNull();
        assertThat(appointmentService.create(form(tomorrow.atTime(9, 0)), guest, false)).isNotNull();
    }

    // ---------- Изменение ----------

    @Test
    @DisplayName("Прошедшую запись изменить нельзя")
    void updatePassed() {
        Appointment past = newAppointment(guest, treatment, TODAY.atTime(8, 0), AppointmentStatus.SCHEDULED);
        assertThat(appointmentService.isPassed(past)).isTrue();
        assertThat(past.stageAt(NOW)).isEqualTo(AppointmentStage.DONE);
        assertThatThrownBy(() -> appointmentService.update(past.getId(), form(tomorrow.atTime(10, 0))))
                .hasMessageContaining("уже прошла");
    }

    @Test
    @DisplayName("Смена процедуры берёт новую длительность; без смены - длительность из записи")
    void updateDuration() {
        Appointment a = newAppointment(guest, treatment, tomorrow.atTime(10, 0), AppointmentStatus.SCHEDULED);
        treatment.setDurationMinutes(90);

        Appointment same = appointmentService.update(a.getId(), form(tomorrow.atTime(12, 0)));
        assertThat(same.getDurationMinutes()).isEqualTo(60);

        Treatment other = newTreatment(45);
        AppointmentForm f = form(tomorrow.atTime(12, 0));
        f.setTreatmentId(other.getId());
        f.setUserId(guest.getId());
        f.setStatus(AppointmentStatus.SCHEDULED);
        Appointment changed = appointmentService.update(a.getId(), f);
        assertThat(changed.getDurationMinutes()).isEqualTo(45);
        assertThat(changed.getTreatment().getId()).isEqualTo(other.getId());
    }

    @Test
    @DisplayName("Отменённую запись можно вернуть в «Запланирована» только на будущее время")
    void restoreCancelled() {
        Appointment a = newAppointment(guest, treatment, TODAY.atTime(8, 0), AppointmentStatus.CANCELLED);
        AppointmentForm f = form(TODAY.atTime(8, 0));
        f.setStatus(AppointmentStatus.SCHEDULED);
        assertThatThrownBy(() -> appointmentService.update(a.getId(), f))
                .hasMessageContaining("уже прошло");

        AppointmentForm future = form(tomorrow.atTime(15, 0));
        future.setStatus(AppointmentStatus.SCHEDULED);
        assertThat(appointmentService.update(a.getId(), future).getStatus()).isEqualTo(AppointmentStatus.SCHEDULED);
    }

    @Test
    @DisplayName("Отменённая запись не проверяется на проживание и пересечения; время обязательно")
    void updateCancelledSkipsChecks() {
        Appointment a = newAppointment(guest, treatment, tomorrow.atTime(10, 0), AppointmentStatus.SCHEDULED);
        AppointmentForm f = form(TODAY.plusDays(20).atTime(10, 0));
        f.setStatus(AppointmentStatus.CANCELLED);
        assertThat(appointmentService.update(a.getId(), f).getStatus()).isEqualTo(AppointmentStatus.CANCELLED);

        assertThatThrownBy(() -> appointmentService.update(a.getId(), form(null)))
                .hasMessageContaining("Укажите дату и время");
    }

    // ---------- «Проведена» ----------

    @Test
    @DisplayName("Отменённую прошедшую запись можно вернуть в «Проведена»")
    void markDone() {
        Appointment notCancelled = newAppointment(guest, treatment, TODAY.atTime(8, 0), AppointmentStatus.SCHEDULED);
        assertThatThrownBy(() -> appointmentService.markDone(notCancelled.getId()))
                .hasMessageContaining("не отменена");

        Appointment future = newAppointment(guest, treatment, tomorrow.atTime(8, 0), AppointmentStatus.CANCELLED);
        assertThatThrownBy(() -> appointmentService.markDone(future.getId()))
                .hasMessageContaining("ещё не наступило");

        Appointment past = newAppointment(guest, treatment, TODAY.minusDays(1).atTime(8, 0), AppointmentStatus.CANCELLED);
        Appointment done = appointmentService.markDone(past.getId());
        assertThat(done.getStatus()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(done.stageAt(NOW)).isEqualTo(AppointmentStage.DONE);
    }

    // ---------- Отмена и удаление ----------

    @Test
    @DisplayName("Гость отменяет только свою запись и только до начала; сотрудник - любую")
    void cancel() {
        Appointment a = newAppointment(guest, treatment, tomorrow.atTime(10, 0), AppointmentStatus.SCHEDULED);
        assertThatThrownBy(() -> appointmentService.cancel(a.getId(), newGuest(), false))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(appointmentService.cancel(a.getId(), guest, false).getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);
        assertThatThrownBy(() -> appointmentService.cancel(a.getId(), guest, false))
                .hasMessageContaining("уже отменена");

        Appointment started = newAppointment(guest, treatment, TODAY.atTime(9, 30), AppointmentStatus.SCHEDULED);
        assertThatThrownBy(() -> appointmentService.cancel(started.getId(), guest, false))
                .hasMessageContaining("уже началась");
        assertThat(appointmentService.cancel(started.getId(), staff, true).getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);
    }

    @Test
    @DisplayName("Удаление записи и списки: на день, ближайшие, поиск по состоянию")
    void deleteAndLists() {
        Appointment today = newAppointment(guest, treatment, TODAY.atTime(15, 0), AppointmentStatus.SCHEDULED);
        Appointment next = newAppointment(guest, treatment, tomorrow.atTime(15, 0), AppointmentStatus.SCHEDULED);

        assertThat(appointmentService.notCancelledOn(TODAY, PageRequest.of(0, 50)).getContent())
                .extracting(Appointment::getId).contains(today.getId());
        assertThat(appointmentService.upcomingFor(guest.getId(), PageRequest.of(0, 5)).getTotalElements())
                .isEqualTo(2);
        for (AppointmentStage stage : AppointmentStage.values()) {
            assertThat(appointmentService.search(guest.getId(), stage, guest.getUsername(), treatment.getId(),
                    tomorrow, PageRequest.of(0, 10))).isNotNull();
        }
        assertThat(appointmentService.search(guest.getId(), AppointmentStage.SCHEDULED, null, null, null,
                PageRequest.of(0, 10)).getTotalElements()).isEqualTo(2);

        appointmentService.delete(next.getId());
        assertThat(appointmentRepository.findById(next.getId())).isEmpty();
        assertThatThrownBy(() -> appointmentService.getById(next.getId()))
                .hasMessageContaining("не найдена");
    }
}
