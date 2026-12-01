package ru.sanatorium.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sanatorium.dto.StatisticsView;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Role;
import ru.sanatorium.repository.AppointmentRepository;
import ru.sanatorium.repository.BookingRepository;
import ru.sanatorium.repository.RoomRepository;
import ru.sanatorium.repository.TreatmentRepository;
import ru.sanatorium.repository.UserRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

/**
 * Расчёт статистики: количество пользователей, среднее время ожидания,
 * распределение броней по месяцам, популярные процедуры.
 */
@Service
@Transactional(readOnly = true)
public class StatisticsService {

    /** За сколько месяцев строится график «Брони по месяцам». */
    static final int MONTHS = 6;
    private static final DateTimeFormatter MONTH_LABEL =
            DateTimeFormatter.ofPattern("LLL yyyy", Locale.forLanguageTag("ru"));

    private final UserRepository userRepository;
    private final RoomRepository roomRepository;
    private final TreatmentRepository treatmentRepository;
    private final BookingRepository bookingRepository;
    private final AppointmentRepository appointmentRepository;
    private final Clock clock;

    /**
     * @param userRepository        пользователи
     * @param roomRepository        номера
     * @param treatmentRepository   процедуры
     * @param bookingRepository     брони
     * @param appointmentRepository записи на процедуры
     * @param clock                 текущее время
     */
    public StatisticsService(UserRepository userRepository, RoomRepository roomRepository,
                             TreatmentRepository treatmentRepository, BookingRepository bookingRepository,
                             AppointmentRepository appointmentRepository, Clock clock) {
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
        this.treatmentRepository = treatmentRepository;
        this.bookingRepository = bookingRepository;
        this.appointmentRepository = appointmentRepository;
        this.clock = clock;
    }

    /** @return все показатели страницы «Статистика» */
    public StatisticsView collect() {
        LocalDate today = LocalDate.now(clock);

        // Брони по месяцам создания за последние 6 месяцев (включая текущий)
        YearMonth current = YearMonth.from(today);
        YearMonth first = current.minusMonths(MONTHS - 1L);
        Map<YearMonth, Long> perMonth = new LinkedHashMap<>();
        for (int i = 0; i < MONTHS; i++) {
            perMonth.put(first.plusMonths(i), 0L);
        }
        for (Booking b : bookingRepository.findByCreatedAtGreaterThanEqual(first.atDay(1).atStartOfDay())) {
            perMonth.computeIfPresent(YearMonth.from(b.getCreatedAt()), (k, v) -> v + 1);
        }
        List<String> labels = new ArrayList<>();
        List<Long> counts = new ArrayList<>();
        perMonth.forEach((month, count) -> {
            labels.add(month.format(MONTH_LABEL));
            counts.add(count);
        });

        // Популярные процедуры
        List<String> topNames = new ArrayList<>();
        List<Long> topCounts = new ArrayList<>();
        for (Object[] row : appointmentRepository.findTopTreatments(AppointmentStatus.CANCELLED, PageRequest.of(0, 5))) {
            topNames.add((String) row[0]);
            topCounts.add(((Number) row[1]).longValue());
        }

        return new StatisticsView(
                userRepository.count(),
                userRepository.countByRole(Role.GUEST),
                userRepository.countByRole(Role.STAFF),
                userRepository.countByRole(Role.ADMIN),
                roomRepository.count(),
                treatmentRepository.count(),
                bookingRepository.count(),
                bookingRepository.countByStatus(BookingStatus.NEW),
                bookingRepository.countActiveOn(today, BookingStatus.CONFIRMED),
                appointmentRepository.count(),
                appointmentRepository.countByStatusAndDateTimeAfter(AppointmentStatus.SCHEDULED, LocalDateTime.now(clock)),
                averageConfirmationHours(),
                averageAppointmentLeadDays(),
                labels, counts, topNames, topCounts);
    }

    /** @return среднее время от оформления брони до её подтверждения сотрудником, в часах (null - нет данных) */
    Double averageConfirmationHours() {
        List<Booking> confirmed = bookingRepository.findByStatusAndConfirmedAtIsNotNull(BookingStatus.CONFIRMED);
        OptionalDouble avg = confirmed.stream()
                .mapToLong(b -> Duration.between(b.getCreatedAt(), b.getConfirmedAt()).toMinutes())
                .average();
        return avg.isPresent() ? round1(avg.getAsDouble() / 60.0) : null;
    }

    /** @return среднее время ожидания процедуры: от момента записи до начала процедуры, в сутках (null - нет данных) */
    Double averageAppointmentLeadDays() {
        List<Appointment> list = appointmentRepository.findByStatusNot(AppointmentStatus.CANCELLED);
        OptionalDouble avg = list.stream()
                .mapToLong(a -> Duration.between(a.getCreatedAt(), a.getDateTime()).toMinutes())
                .filter(m -> m >= 0)
                .average();
        return avg.isPresent() ? round1(avg.getAsDouble() / (60.0 * 24)) : null;
    }

    /** Округление до одного знака после запятой. */
    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
