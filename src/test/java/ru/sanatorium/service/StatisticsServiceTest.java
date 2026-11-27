package ru.sanatorium.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.dto.StatisticsView;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Role;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Статистика (StatisticsService) по демо-данным и по добавленным в тесте броням и записям.
 */
class StatisticsServiceTest extends IntegrationTest {

    @Autowired
    private StatisticsService statisticsService;

    @Test
    @DisplayName("Статистика: число пользователей по ролям, брони за 6 месяцев, популярные процедуры")
    void collect() {
        StatisticsView s = statisticsService.collect();
        assertThat(s.totalUsers()).isEqualTo(userRepository.count());
        assertThat(s.guests()).isEqualTo(userRepository.countByRole(Role.GUEST));
        assertThat(s.monthLabels()).hasSize(6);
        assertThat(s.monthCounts()).hasSize(6);
        assertThat(s.topTreatmentNames()).isNotEmpty().hasSizeLessThanOrEqualTo(5);
        assertThat(s.avgConfirmHours()).isNotNull();
        assertThat(s.avgAppointmentLeadDays()).isNotNull();
    }

    @Test
    @DisplayName("Среднее время подтверждения брони считается в часах; нет данных - null")
    void averageConfirmation() {
        bookingRepository.deleteAll(bookingRepository.findByStatusAndConfirmedAtIsNotNull(BookingStatus.CONFIRMED));
        assertThat(statisticsService.averageConfirmationHours()).isNull();

        Booking b = newBooking(newGuest(), newRoom("100"), TODAY.plusDays(1), TODAY.plusDays(2), BookingStatus.CONFIRMED);
        b.setCreatedAt(NOW.minusHours(5));
        b.setConfirmedAt(NOW.minusHours(2));
        assertThat(statisticsService.averageConfirmationHours()).isEqualTo(3.0);
    }

    @Test
    @DisplayName("Среднее время ожидания процедуры считается в сутках; нет данных - null")
    void averageLead() {
        appointmentRepository.deleteAll();
        assertThat(statisticsService.averageAppointmentLeadDays()).isNull();
        newAppointment(newGuest(), newTreatment(30), NOW.plusDays(1), AppointmentStatus.SCHEDULED);
        // Запись создана за 3 суток до «сейчас», процедура - через сутки после: 4 суток
        assertThat(statisticsService.averageAppointmentLeadDays()).isEqualTo(4.0);
    }
}
