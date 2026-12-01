package ru.sanatorium.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Заполняет пустую базу демонстрационными данными при первом запуске: пользователи, номера, процедуры,
 * брони и записи на процедуры. Данные строятся от текущей даты, поэтому в любой день есть текущие,
 * прошлые и будущие брони. Случайные числа - с постоянным начальным значением (42), так что набор
 * получается одинаковым по составу.
 * Учётные записи: admin/admin123, staff/staff123, guest/guest123 (остальные гости - тоже guest123).
 * Отключается свойством {@code app.demo-data=false}.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    /** Больше этого числа броней одному гостю не даётся. */
    private static final int MAX_BOOKINGS_PER_GUEST = 5;

    private final UserRepository userRepository;
    private final RoomRepository roomRepository;
    private final TreatmentRepository treatmentRepository;
    private final BookingRepository bookingRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final boolean enabled;

    /**
     * @param userRepository        пользователи
     * @param roomRepository        номера
     * @param treatmentRepository   процедуры
     * @param bookingRepository     брони
     * @param appointmentRepository записи на процедуры
     * @param passwordEncoder       шифрование паролей демо-пользователей
     * @param clock                 текущее время (в тестах подменяется)
     * @param enabled               заполнять ли базу ({@code app.demo-data}, по умолчанию true)
     */
    public DataInitializer(UserRepository userRepository, RoomRepository roomRepository,
                           TreatmentRepository treatmentRepository, BookingRepository bookingRepository,
                           AppointmentRepository appointmentRepository, PasswordEncoder passwordEncoder,
                           Clock clock, @Value("${app.demo-data:true}") boolean enabled) {
        this.userRepository = userRepository;
        this.roomRepository = roomRepository;
        this.treatmentRepository = treatmentRepository;
        this.bookingRepository = bookingRepository;
        this.appointmentRepository = appointmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.enabled = enabled;
    }

    /**
     * Создаёт демо-данные, если база пустая (нет ни одного пользователя). Всё создаётся в одной транзакции:
     * при ошибке база остаётся пустой.
     *
     * @param args аргументы командной строки (не используются)
     */
    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled || userRepository.count() > 0) {
            return;
        }
        log.info("База пуста - создаю демонстрационные данные");
        Random rnd = new Random(42);
        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);

        // ---------- Пользователи ----------
        String guestPass = passwordEncoder.encode("guest123");
        userRepository.save(new User("admin", passwordEncoder.encode("admin123"),
                "Орлов Дмитрий Сергеевич", "+7 (900) 100-00-01", Role.ADMIN));
        userRepository.save(new User("staff", passwordEncoder.encode("staff123"),
                "Смирнова Елена Викторовна", "+7 (900) 100-00-02", Role.STAFF));
        userRepository.save(new User("petrova", passwordEncoder.encode("staff123"),
                "Петрова Анна Игоревна", "+7 (900) 100-00-03", Role.STAFF));

        // ---------- Отдыхающие (20) ----------
        // Демо-гость guest и 19 гостей из списка фамилий. ФИО собираются из списков фамилий, имён и отчеств
        // (мужские и женские формы), логин - фамилия латиницей.
        String[][] surnames = {
                {"Кузнецов", "kuznetsov"}, {"Соколов", "sokolov"}, {"Попов", "popov"}, {"Лебедев", "lebedev"},
                {"Козлов", "kozlov"}, {"Новиков", "novikov"}, {"Морозов", "morozov"}, {"Волков", "volkov"},
                {"Фёдоров", "fedorov"}, {"Михайлов", "mikhailov"}, {"Беляев", "belyaev"}, {"Тарасов", "tarasov"},
                {"Белов", "belov"}, {"Комаров", "komarov"}, {"Киселёв", "kiselev"}, {"Макаров", "makarov"},
                {"Андреев", "andreev"}, {"Ковалёв", "kovalev"}, {"Ильин", "ilyin"}
        };
        String[] maleNames = {"Александр", "Дмитрий", "Сергей", "Андрей", "Алексей", "Павел",
                "Михаил", "Николай", "Игорь", "Владимир", "Евгений", "Максим"};
        String[] femaleNames = {"Мария", "Ольга", "Татьяна", "Наталья", "Ирина", "Елена",
                "Анна", "Светлана", "Екатерина", "Юлия", "Марина", "Галина"};
        String[][] patronymics = {
                {"Иванович", "Ивановна"}, {"Петрович", "Петровна"}, {"Сергеевич", "Сергеевна"},
                {"Андреевич", "Андреевна"}, {"Николаевич", "Николаевна"}, {"Александрович", "Александровна"},
                {"Дмитриевич", "Дмитриевна"}, {"Олегович", "Олеговна"}, {"Владимирович", "Владимировна"},
                {"Юрьевич", "Юрьевна"}
        };
        List<User> guests = new ArrayList<>();
        // Демо-гость guest всегда первый - для входа под отдыхающим
        guests.add(saveGuest("guest", "Иванов Иван Иванович", guestPass, now, rnd));
        for (int i = 0; i < surnames.length; i++) {
            boolean female = i % 2 == 0;
            String surname = surnames[i][0] + (female ? "а" : "");
            String name = female ? femaleNames[rnd.nextInt(femaleNames.length)] : maleNames[rnd.nextInt(maleNames.length)];
            String patronymic = patronymics[rnd.nextInt(patronymics.length)][female ? 1 : 0];
            String username = surnames[i][1] + (female ? "a" : "");
            guests.add(saveGuest(username, surname + " " + name + " " + patronymic, guestPass, now, rnd));
        }

        // ---------- Номера ----------
        List<Room> rooms = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            rooms.add(new Room("10" + i, RoomCategory.STANDARD, 2, BigDecimal.valueOf(3200 + i * 100L),
                    "Двухместный номер: две кровати, душ, телевизор, вид на парк."));
        }
        for (int i = 1; i <= 4; i++) {
            rooms.add(new Room("20" + i, RoomCategory.SEMI_LUX, i % 2 == 0 ? 3 : 2, BigDecimal.valueOf(5200 + i * 200L),
                    "Полулюкс: гостиная зона, балкон, мини-холодильник, ванна."));
        }
        rooms.add(new Room("301", RoomCategory.LUX, 2, BigDecimal.valueOf(8900),
                "Люкс: две комнаты, большая кровать, панорамный вид на море, кофемашина."));
        rooms.add(new Room("302", RoomCategory.LUX, 4, BigDecimal.valueOf(9900),
                "Семейный люкс: две спальни, гостиная, две ванные комнаты, терраса."));
        rooms = roomRepository.saveAll(rooms);

        // ---------- Процедуры ----------
        List<Treatment> treatments = treatmentRepository.saveAll(List.of(
                new Treatment("Классический массаж спины", "Массаж", 30, BigDecimal.valueOf(1500),
                        "Острые воспалительные процессы, кожные заболевания, тромбоз"),
                new Treatment("Общий массаж", "Массаж", 60, BigDecimal.valueOf(2800),
                        "Острые воспалительные процессы, онкологические заболевания"),
                new Treatment("Жемчужная ванна", "Водолечение", 20, BigDecimal.valueOf(1200),
                        "Гипертония III степени, онкологические заболевания"),
                new Treatment("Циркулярный душ", "Водолечение", 15, BigDecimal.valueOf(900),
                        "Гипертония, мочекаменная болезнь"),
                new Treatment("Грязевые аппликации", "Грязелечение", 30, BigDecimal.valueOf(1800),
                        "Беременность, туберкулёз, сердечная недостаточность"),
                new Treatment("Магнитотерапия", "Физиотерапия", 20, BigDecimal.valueOf(1000),
                        "Наличие кардиостимулятора, беременность"),
                new Treatment("Электрофорез", "Физиотерапия", 15, BigDecimal.valueOf(800),
                        "Индивидуальная непереносимость тока, кожные повреждения"),
                new Treatment("Ингаляция", "Физиотерапия", 10, BigDecimal.valueOf(600),
                        "Лёгочные кровотечения"),
                new Treatment("Лечебная физкультура", "ЛФК", 45, BigDecimal.valueOf(700),
                        "Острый период заболеваний"),
                new Treatment("Галотерапия (соляная пещера)", "Галотерапия", 40, BigDecimal.valueOf(900),
                        "Острые инфекции, клаустрофобия")));

        // ---------- Брони ----------
        // Период: 6 месяцев назад - 2 месяца вперёд. По каждому номеру брони идут с перерывами
        // (проживание 7-16 суток, перерыв 13-39 суток) - номера заняты примерно на 25-35 %.
        // У гостя нет двух не отменённых броней на одни даты, у одного гостя 2-5 броней.
        // Статусы: прошедшие - подтверждённые или отменённые; текущие - подтверждённые; будущие - новые,
        // подтверждённые или отменённые. «Новых» броней с прошедшей датой заезда нет (их отменила бы автоотмена).
        // Дата оформления - за 3-60 дней до заезда и не позже текущего момента: если для будущей брони она
        // получается позже текущего момента, ставится случайный момент за последние 1-45 дней.
        // Демо-гость guest: 1 текущая подтверждённая бронь (в первом номере одна бронь обязательно идёт сегодня),
        // 1-2 будущие и 1-2 прошлые.
        List<Booking> bookings = new ArrayList<>();
        Map<Long, List<LocalDate[]>> staysByGuest = new HashMap<>();
        Map<Long, Integer> bookingCount = new HashMap<>();
        User demoGuest = guests.get(0);
        List<User> otherGuests = guests.subList(1, guests.size());
        boolean demoGuestLivesNow = false;
        int demoGuestPast = 0;
        int demoGuestPastTarget = 1 + rnd.nextInt(2);
        int demoGuestFuture = 0;
        int demoGuestFutureTarget = 1 + rnd.nextInt(2);
        LocalDate periodStart = today.minusMonths(6);
        LocalDate horizon = today.plusMonths(2);
        for (int r = 0; r < rooms.size(); r++) {
            Room room = rooms.get(r);
            LocalDate prevCheckOut = periodStart;
            LocalDate cursor = periodStart.plusDays(rnd.nextInt(25));
            while (true) {
                LocalDate plannedIn = cursor;
                // Первый номер: если перерыв «перепрыгнул» сегодняшний день, бронь сдвигается на сегодня
                // (заезд 0-2 дня назад, но не раньше выезда предыдущей брони) - её получит демо-гость
                if (r == 0 && !demoGuestLivesNow && plannedIn.isAfter(today)) {
                    LocalDate shifted = today.minusDays(rnd.nextInt(3));
                    plannedIn = shifted.isBefore(prevCheckOut) ? prevCheckOut : shifted;
                }
                final LocalDate checkIn = plannedIn;
                if (!checkIn.isBefore(horizon)) {
                    break;
                }
                LocalDate checkOut = checkIn.plusDays(7L + rnd.nextInt(10));
                cursor = checkOut.plusDays(13L + rnd.nextInt(27));
                prevCheckOut = checkOut;

                boolean past = !checkOut.isAfter(today);
                boolean current = !past && !checkIn.isAfter(today);
                boolean future = checkIn.isAfter(today);
                LocalDateTime created = checkIn.minusDays(3L + rnd.nextInt(58)).atTime(8 + rnd.nextInt(12), rnd.nextInt(60));
                if (created.isAfter(now)) {
                    created = now.minusDays(1L + rnd.nextInt(45)).minusMinutes(rnd.nextInt(600));
                }

                User guest;
                BookingStatus status;
                boolean demoFree = isFree(staysByGuest, demoGuest, checkIn, checkOut);
                boolean demoWanted = demoFree && ((current && !demoGuestLivesNow)
                        || (past && demoGuestPast < demoGuestPastTarget)
                        || (future && demoGuestFuture < demoGuestFutureTarget));
                if (demoWanted) {
                    guest = demoGuest;
                    status = future && rnd.nextBoolean() ? BookingStatus.NEW : BookingStatus.CONFIRMED;
                    if (current) {
                        demoGuestLivesNow = true;
                    } else if (past) {
                        demoGuestPast++;
                    } else {
                        demoGuestFuture++;
                    }
                } else {
                    int p = rnd.nextInt(100);
                    if (past) {
                        status = p < 90 ? BookingStatus.CONFIRMED : BookingStatus.CANCELLED;
                    } else if (current) {
                        status = BookingStatus.CONFIRMED;
                    } else {
                        status = p < 50 ? BookingStatus.NEW : (p < 90 ? BookingStatus.CONFIRMED : BookingStatus.CANCELLED);
                    }
                    List<User> candidates = status == BookingStatus.CANCELLED ? otherGuests : otherGuests.stream()
                            .filter(g -> isFree(staysByGuest, g, checkIn, checkOut))
                            .toList();
                    guest = leastBusy(candidates, bookingCount, rnd);
                    if (guest == null) {
                        continue; // все подходящие гости в эти даты заняты - номер остаётся свободным
                    }
                }
                if (status != BookingStatus.CANCELLED) {
                    staysByGuest.computeIfAbsent(guest.getId(), id -> new ArrayList<>())
                            .add(new LocalDate[]{checkIn, checkOut});
                }
                bookingCount.merge(guest.getId(), 1, Integer::sum);

                // Подтверждение - после оформления и не позже текущего момента (в пределах 1-72 часов)
                LocalDateTime confirmed = null;
                if (status == BookingStatus.CONFIRMED) {
                    long window = Math.min(72 * 60, ChronoUnit.MINUTES.between(created, now));
                    if (window < 60) {
                        status = BookingStatus.NEW; // оформлена только что (будущая бронь) - ещё не успели подтвердить
                    } else {
                        confirmed = created.plusMinutes(60 + rnd.nextInt((int) (window - 60) + 1));
                    }
                }

                Booking b = new Booking();
                b.setRoom(room);
                b.setPricePerNight(room.getPricePerNight());
                b.setUser(guest);
                b.setCheckIn(checkIn);
                b.setCheckOut(checkOut);
                b.setCreatedAt(created);
                b.setStatus(status);
                b.setConfirmedAt(confirmed);
                bookings.add(b);
            }
        }
        bookingRepository.saveAll(bookings);

        // ---------- Записи на процедуры: только в дни подтверждённых броней ----------
        // Правило системы: записаться можно только на день, когда у гостя есть подтверждённая бронь
        // (от дня заезда до дня выезда включительно). У гостя не больше одной процедуры в день -
        // так записи не пересекаются по времени. Запись оформлена после подтверждения брони.
        List<Appointment> appointments = new ArrayList<>();
        Map<Long, Set<LocalDate>> usedDays = new HashMap<>();

        // 1) Записи на сегодня - для блока «Процедуры на сегодня» на главной (гости, которые сейчас проживают;
        //    демо-гость guest - первым)
        List<Booking> livingToday = new ArrayList<>(bookings.stream().filter(b -> livesOn(b, today)).toList());
        livingToday.sort(Comparator.comparing(b -> b.getUser() != demoGuest));
        LocalTime[] todayTimes = {LocalTime.of(9, 30), LocalTime.of(13, 0), LocalTime.of(17, 30)};
        int todayCount = 0;
        for (Booking b : livingToday) {
            if (todayCount == todayTimes.length) {
                break;
            }
            if (!dayIsFree(usedDays, b.getUser(), today)) {
                continue;
            }
            Treatment t = treatments.get(rnd.nextInt(treatments.size()));
            LocalDateTime start = today.atTime(todayTimes[todayCount++]);
            LocalDateTime created = appointmentCreated(start.minusHours(2L + rnd.nextInt(48)), b, now);
            appointments.add(appointment(b.getUser(), t, start, created, AppointmentStatus.SCHEDULED));
        }

        // 2) Остальные записи: в дни каждой подтверждённой брони за последние 2 месяца и на месяц вперёд.
        //    У демо-гостя - до 4 процедур на бронь, у остальных - 1-3.
        LocalDate firstDay = today.minusMonths(2);
        LocalDate lastDay = today.plusMonths(1);
        for (Booking b : bookings) {
            if (b.getStatus() != BookingStatus.CONFIRMED) {
                continue;
            }
            LocalDate from = b.getCheckIn().isBefore(firstDay) ? firstDay : b.getCheckIn();
            LocalDate to = b.getCheckOut().isAfter(lastDay) ? lastDay : b.getCheckOut();
            if (from.isAfter(to)) {
                continue;
            }
            int days = (int) ChronoUnit.DAYS.between(from, to) + 1;
            int count = b.getUser() == demoGuest ? 4 : 1 + rnd.nextInt(3);
            for (int i = 0; i < count; i++) {
                LocalDate day = from.plusDays(rnd.nextInt(days));
                if (day.equals(today) || !dayIsFree(usedDays, b.getUser(), day)) {
                    continue;
                }
                Treatment t = treatments.get(rnd.nextInt(treatments.size()));
                LocalDateTime start = day.atTime(9 + rnd.nextInt(8), rnd.nextBoolean() ? 0 : 30);
                LocalDateTime created = appointmentCreated(
                        start.minusDays(1L + rnd.nextInt(10)).minusHours(rnd.nextInt(5)), b, now);
                AppointmentStatus status;
                if (start.isBefore(now)) {
                    // Прошедшая не отменённая запись показывается как «Проведена», отменённая - гость не пришёл
                    status = rnd.nextInt(100) < 85 ? AppointmentStatus.SCHEDULED : AppointmentStatus.CANCELLED;
                } else {
                    status = rnd.nextInt(100) < 90 ? AppointmentStatus.SCHEDULED : AppointmentStatus.CANCELLED;
                }
                appointments.add(appointment(b.getUser(), t, start, created, status));
            }
        }
        appointmentRepository.saveAll(appointments);

        log.info("Демо-данные созданы: пользователей {}, номеров {}, процедур {}, броней {}, записей {}",
                userRepository.count(), rooms.size(), treatments.size(), bookings.size(), appointments.size());
    }

    /**
     * Сохраняет демо-гостя со случайным телефоном. Дата регистрации - 260-320 дней назад, то есть раньше
     * самой ранней брони (брони оформлены не раньше чем за ~250 дней).
     */
    private User saveGuest(String username, String fullName, String passwordHash, LocalDateTime now, Random rnd) {
        String phone = String.format("+7 (9%02d) %03d-%02d-%02d",
                10 + rnd.nextInt(80), rnd.nextInt(1000), rnd.nextInt(100), rnd.nextInt(100));
        User g = new User(username, passwordHash, fullName, phone, Role.GUEST);
        g.setCreatedAt(now.minusDays(260L + rnd.nextInt(61)));
        return userRepository.save(g);
    }

    /**
     * Гость с наименьшим числом броней (из подходящих; при равенстве - случайный): брони распределяются
     * ровно, у каждого гостя получается 2-5 броней. Гости, у которых уже MAX_BOOKINGS_PER_GUEST броней,
     * не выбираются. null - подходящих гостей нет.
     */
    private static User leastBusy(List<User> candidates, Map<Long, Integer> counts, Random rnd) {
        User best = null;
        int bestCount = Integer.MAX_VALUE;
        int offset = candidates.isEmpty() ? 0 : rnd.nextInt(candidates.size());
        for (int k = 0; k < candidates.size(); k++) {
            User candidate = candidates.get((offset + k) % candidates.size());
            int count = counts.getOrDefault(candidate.getId(), 0);
            if (count < MAX_BOOKINGS_PER_GUEST && count < bestCount) {
                best = candidate;
                bestCount = count;
            }
        }
        return best;
    }

    /**
     * Дата записи на процедуру: не раньше чем через 30 минут после подтверждения брони и не позже текущего
     * момента (если желаемая дата позже - берётся середина между подтверждением и текущим моментом).
     */
    private static LocalDateTime appointmentCreated(LocalDateTime wanted, Booking b, LocalDateTime now) {
        LocalDateTime earliest = b.getConfirmedAt().plusMinutes(30);
        LocalDateTime created = wanted.isBefore(earliest) ? earliest : wanted;
        if (created.isAfter(now)) {
            created = b.getConfirmedAt().plusSeconds(ChronoUnit.SECONDS.between(b.getConfirmedAt(), now) / 2);
        }
        return created;
    }

    /** У гостя нет другой не отменённой брони, пересекающейся с периодом [checkIn; checkOut). */
    private static boolean isFree(Map<Long, List<LocalDate[]>> staysByGuest, User guest,
                                  LocalDate checkIn, LocalDate checkOut) {
        for (LocalDate[] stay : staysByGuest.getOrDefault(guest.getId(), List.of())) {
            if (stay[0].isBefore(checkOut) && checkIn.isBefore(stay[1])) {
                return false;
            }
        }
        return true;
    }

    /** Гость по брони проживает в этот день: бронь подтверждена, день от заезда до выезда включительно. */
    private static boolean livesOn(Booking b, LocalDate day) {
        return b.getStatus() == BookingStatus.CONFIRMED
                && !day.isBefore(b.getCheckIn()) && !day.isAfter(b.getCheckOut());
    }

    /** Занимает день у гостя; false - если в этот день у него уже есть запись. */
    private static boolean dayIsFree(Map<Long, Set<LocalDate>> usedDays, User guest, LocalDate day) {
        return usedDays.computeIfAbsent(guest.getId(), id -> new HashSet<>()).add(day);
    }

    private static Appointment appointment(User guest, Treatment treatment, LocalDateTime start,
                                           LocalDateTime created, AppointmentStatus status) {
        Appointment a = new Appointment();
        a.setUser(guest);
        a.setTreatment(treatment);
        a.setDurationMinutes(treatment.getDurationMinutes());
        a.setDateTime(start);
        a.setCreatedAt(created);
        a.setStatus(status);
        return a;
    }
}
