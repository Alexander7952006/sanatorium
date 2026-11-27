package ru.sanatorium;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ru.sanatorium.config.AppUserDetails;
import org.springframework.transaction.annotation.Transactional;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Role;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.RoomCategory;
import ru.sanatorium.entity.Treatment;
import ru.sanatorium.entity.User;
import ru.sanatorium.repository.AppointmentRepository;
import ru.sanatorium.repository.BookingRepository;
import ru.sanatorium.repository.RoomRepository;
import ru.sanatorium.repository.TreatmentRepository;
import ru.sanatorium.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Основа интеграционных тестов: запускается всё приложение целиком (контроллеры, сервисы, репозитории,
 * Spring Security, шаблоны Thymeleaf) с базой H2 и фиксированным временем ({@link TestClockConfig}).
 * Каждый тест выполняется в транзакции, которая в конце откатывается, - тесты не влияют друг на друга.
 * Чтобы не зависеть от демо-данных, тесты создают свои номера, процедуры и гостей (методы ниже).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
@Transactional
public abstract class IntegrationTest {

    /** Сегодня по часам тестов. */
    protected static final LocalDate TODAY = TestClockConfig.NOW.toLocalDate();
    protected static final LocalDateTime NOW = TestClockConfig.NOW;

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected RoomRepository roomRepository;
    @Autowired
    protected TreatmentRepository treatmentRepository;
    @Autowired
    protected BookingRepository bookingRepository;
    @Autowired
    protected AppointmentRepository appointmentRepository;

    @PersistenceContext
    protected EntityManager entityManager;

    private static int counter;

    /**
     * Записать изменения в базу и очистить кэш Hibernate: дальше сущности загружаются заново,
     * как в отдельном запросе пользователя (например, со списком броней пользователя).
     */
    protected void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    /** Запрос от имени пользователя из базы (как после входа: логин, id и роль в сессии). */
    protected static RequestPostProcessor as(User u) {
        return SecurityMockMvcRequestPostProcessors.user(new AppUserDetails(u.getId(), u.getUsername(),
                u.getPasswordHash(), List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name()))));
    }

    /** Новый отдыхающий (пароль не нужен для входа - в тестах вход без пароля, методом as). */
    protected User newGuest() {
        counter++;
        return userRepository.save(new User("test_guest" + counter, "{noop}x", "Тестов Гость", null, Role.GUEST));
    }

    protected Room newRoom(String price) {
        counter++;
        return roomRepository.save(new Room("T" + counter, RoomCategory.STANDARD, 2, new BigDecimal(price), "Тестовый"));
    }

    protected Treatment newTreatment(int minutes) {
        counter++;
        return treatmentRepository.save(new Treatment("Тестовая процедура " + counter, "Тест", minutes,
                new BigDecimal("1000"), null));
    }

    protected Booking newBooking(User guest, Room room, LocalDate checkIn, LocalDate checkOut, BookingStatus status) {
        Booking b = new Booking();
        b.setUser(guest);
        b.setRoom(room);
        b.setCheckIn(checkIn);
        b.setCheckOut(checkOut);
        b.setStatus(status);
        b.setPricePerNight(room.getPricePerNight());
        b.setCreatedAt(NOW.minusDays(5));
        if (status == BookingStatus.CONFIRMED) {
            b.setConfirmedAt(NOW.minusDays(4));
        }
        return bookingRepository.save(b);
    }

    protected Appointment newAppointment(User guest, Treatment t, LocalDateTime start, AppointmentStatus status) {
        Appointment a = new Appointment();
        a.setUser(guest);
        a.setTreatment(t);
        a.setDurationMinutes(t.getDurationMinutes());
        a.setDateTime(start);
        a.setStatus(status);
        a.setCreatedAt(NOW.minusDays(3));
        return appointmentRepository.save(a);
    }
}
