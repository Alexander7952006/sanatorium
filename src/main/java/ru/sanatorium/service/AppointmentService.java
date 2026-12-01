package ru.sanatorium.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sanatorium.dto.AppointmentForm;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStage;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.Treatment;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.exception.NotFoundException;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.repository.AppointmentRepository;
import ru.sanatorium.repository.BookingRepository;
import ru.sanatorium.repository.spec.AppointmentSpecifications;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Запись на лечебные процедуры.
 * Бизнес-правила:
 * 1) отдыхающий не может быть записан на две процедуры, пересекающиеся по времени (с учётом длительности);
 * 2) процедуры проводятся с 08:00 до 20:00 и должны закончиться в тот же день;
 * 3) запланированная запись - только на будущее время (при создании, изменении и восстановлении
 *    из «Отменена»); записываться можно не дальше чем на 1 год вперёд;
 * 4) время начала - только с шагом 15 минут (:00, :15, :30, :45);
 * 5) записаться можно только на день, когда гость проживает в санатории
 *    (есть подтверждённая бронь, день от заезда до выезда включительно); по новой брони записаться нельзя,
 *    пока её не подтвердит сотрудник;
 * 6) запись оформляется только на отдыхающего (роль GUEST);
 * 7) «Проведена» отдельно не хранится: не отменённая запись, время которой наступило, считается проведённой
 *    ({@link AppointmentStage}); такую запись нельзя изменить, только отменить (гость не пришёл);
 *    отменённую по ошибке прошедшую запись сотрудник может вернуть в «Проведена» ({@link #markDone(Long)});
 * 8) отдыхающий отменяет только свою запись и только до её начала; сотрудник - любую не отменённую.
 */
@Service
@Transactional(readOnly = true)
public class AppointmentService {

    /** Начало рабочего дня процедурного отделения. */
    public static final LocalTime WORK_START = LocalTime.of(8, 0);
    /** Конец рабочего дня: к этому времени процедура должна закончиться. */
    public static final LocalTime WORK_END = LocalTime.of(20, 0);
    /** Шаг времени записи, минут. */
    public static final int STEP_MINUTES = 15;
    /** На сколько лет вперёд можно записываться. */
    public static final int MAX_YEARS_AHEAD = 1;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final AppointmentRepository appointmentRepository;
    private final BookingRepository bookingRepository;
    private final TreatmentService treatmentService;
    private final UserService userService;
    private final Clock clock;

    /**
     * @param appointmentRepository записи на процедуры
     * @param bookingRepository     брони (проверка дня проживания)
     * @param treatmentService      процедуры
     * @param userService           пользователи (проверка роли и блокировка строки гостя)
     * @param clock                 текущее время
     */
    public AppointmentService(AppointmentRepository appointmentRepository, BookingRepository bookingRepository,
                              TreatmentService treatmentService, UserService userService, Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.bookingRepository = bookingRepository;
        this.treatmentService = treatmentService;
        this.userService = userService;
        this.clock = clock;
    }

    /**
     * @param id номер записи
     * @return запись
     * @throws NotFoundException если записи нет
     */
    public Appointment getById(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Запись №" + id + " не найдена"));
    }

    /**
     * Поиск записей для списка с фильтрами.
     *
     * @param ownerId     если задан - только записи этого пользователя (режим отдыхающего)
     * @param stage       состояние: «Запланирована», «Проведена», «Отменена»
     * @param guest       часть ФИО или логина гостя
     * @param treatmentId процедура
     * @param date        день процедуры
     * @param pageable    страница и сортировка
     * @return страница записей
     */
    public Page<Appointment> search(Long ownerId, AppointmentStage stage, String guest, Long treatmentId,
                                    LocalDate date, Pageable pageable) {
        return appointmentRepository.findAll(AppointmentSpecifications.filter(
                ownerId, stage, LocalDateTime.now(clock), guest, treatmentId, date), pageable);
    }

    /**
     * Все не отменённые записи на указанный день (и прошедшие, и предстоящие) - для главной сотрудника.
     *
     * @param day      день
     * @param pageable сколько записей и в каком порядке
     * @return страница записей
     */
    public Page<Appointment> notCancelledOn(LocalDate day, Pageable pageable) {
        return appointmentRepository.findByStatusAndDateTimeGreaterThanEqualAndDateTimeLessThan(
                AppointmentStatus.SCHEDULED, day.atStartOfDay(), day.plusDays(1).atStartOfDay(), pageable);
    }

    /**
     * Ближайшие процедуры отдыхающего: не отменённые, время начала позже текущего момента.
     *
     * @param userId   id гостя
     * @param pageable сколько записей и в каком порядке
     * @return страница записей
     */
    public Page<Appointment> upcomingFor(Long userId, Pageable pageable) {
        return appointmentRepository.findByUserIdAndStatusAndDateTimeAfter(
                userId, AppointmentStatus.SCHEDULED, LocalDateTime.now(clock), pageable);
    }

    /**
     * Новая запись со статусом «Запланирована». Гость записывается на себя, сотрудник выбирает гостя.
     * Длительность процедуры сохраняется в записи.
     *
     * @param form  процедура, дата и время, гость
     * @param actor текущий пользователь
     * @param staff сотрудник ли он
     * @return сохранённая запись
     * @throws BusinessRuleException если нарушено правило времени, проживания или пересечения
     */
    @Transactional
    public Appointment create(AppointmentForm form, User actor, boolean staff) {
        User guest = (staff && form.getUserId() != null) ? userService.getGuestById(form.getUserId()) : actor;
        Treatment treatment = treatmentService.getById(form.getTreatmentId());
        int duration = treatment.getDurationMinutes();
        validateTime(form.getDateTime(), treatment, duration, true);
        checkGuestStays(guest, form.getDateTime().toLocalDate(), staff);
        // Блокировка строки гостя: одновременные записи одного гостя проверяются и сохраняются по очереди
        userService.lockById(guest.getId());
        checkNoOverlap(guest, duration, form.getDateTime(), null);

        Appointment a = new Appointment();
        a.setUser(guest);
        a.setTreatment(treatment);
        a.setDurationMinutes(duration);
        a.setDateTime(form.getDateTime());
        a.setStatus(AppointmentStatus.SCHEDULED);
        a.setCreatedAt(LocalDateTime.now(clock));
        return appointmentRepository.save(a);
    }

    /**
     * Редактирование записи сотрудником: гость, процедура, время, статус («Запланирована» или «Отменена»).
     * Прошедшую (проведённую) запись изменить нельзя - только отменить. Итоговая «Запланирована» - только
     * на будущее время; остальные правила (08:00-20:00, шаг 15 минут, день проживания, пересечения) проверяются
     * для любого статуса, кроме «Отменена».
     *
     * @param id   номер записи
     * @param form новые гость, процедура, время и статус
     * @return сохранённая запись
     * @throws BusinessRuleException если запись уже прошла или нарушено правило
     */
    @Transactional
    public Appointment update(Long id, AppointmentForm form) {
        Appointment a = getById(id);
        checkNotPassed(a);
        Treatment treatment = treatmentService.getById(form.getTreatmentId());
        User guest = form.getUserId() != null ? userService.getGuestById(form.getUserId()) : a.getUser();
        AppointmentStatus newStatus = form.getStatus() != null ? form.getStatus() : a.getStatus();
        LocalDateTime start = form.getDateTime();
        if (start == null) {
            throw new BusinessRuleException("Укажите дату и время процедуры");
        }
        boolean treatmentChanged = !treatment.getId().equals(a.getTreatment().getId());
        boolean restored = a.getStatus() == AppointmentStatus.CANCELLED && newStatus == AppointmentStatus.SCHEDULED;
        if (restored && !start.isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Время " + start.format(TIME) + " уже прошло - запланировать запись нельзя. "
                    + "Если процедура на самом деле прошла, нажмите «Проведена» в списке записей.");
        }
        // Длительность: при смене процедуры или восстановлении записи - текущая длительность процедуры,
        // иначе - сохранённая в записи (смена длительности процедуры не меняет старые записи)
        int duration = (treatmentChanged || restored || a.getDurationMinutes() == null)
                ? treatment.getDurationMinutes() : a.getDurationMinutes();
        boolean scheduled = newStatus == AppointmentStatus.SCHEDULED;
        validateTime(start, treatment, duration, scheduled);
        if (scheduled) {
            checkGuestStays(guest, start.toLocalDate(), true);
            userService.lockById(guest.getId());
            checkNoOverlap(guest, duration, start, a.getId());
        }
        a.setUser(guest);
        a.setTreatment(treatment);
        a.setDurationMinutes(duration);
        a.setDateTime(start);
        a.setStatus(newStatus);
        return appointmentRepository.save(a);
    }

    /**
     * Возврат в «Проведена» прошедшей записи, которую отменили по ошибке. Запись снова становится
     * не отменённой, и так как её время уже наступило, показывается как «Проведена». Проверяются те же
     * правила, что при записи: в этот день у гостя есть подтверждённая бронь, нет пересечения с другими записями.
     *
     * @param id номер записи
     * @return запись, которая снова не отменена
     * @throws BusinessRuleException если запись не отменена, её время ещё не наступило или нарушено правило
     */
    @Transactional
    public Appointment markDone(Long id) {
        Appointment a = getById(id);
        if (a.getStatus() != AppointmentStatus.CANCELLED) {
            throw new BusinessRuleException("Запись №" + id + " не отменена - «Проведена» она станет сама, "
                    + "когда наступит время процедуры.");
        }
        if (a.getDateTime().isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Процедура назначена на " + a.getDateTime().format(TIME)
                    + " - время ещё не наступило. Чтобы вернуть запись, измените её статус на «Запланирована».");
        }
        int duration = a.getDurationMinutes() != null ? a.getDurationMinutes() : a.getTreatment().getDurationMinutes();
        checkGuestStays(a.getUser(), a.getDateTime().toLocalDate(), true);
        userService.lockById(a.getUser().getId());
        checkNoOverlap(a.getUser(), duration, a.getDateTime(), a.getId());
        a.setStatus(AppointmentStatus.SCHEDULED);
        return appointmentRepository.save(a);
    }

    /**
     * @param a запись
     * @return true, если запись прошла: не отменена и время процедуры наступило (показывается как «Проведена»)
     */
    public boolean isPassed(Appointment a) {
        return a.getStatus() == AppointmentStatus.SCHEDULED && !a.getDateTime().isAfter(LocalDateTime.now(clock));
    }

    /** Прошедшую (проведённую) запись изменить нельзя - только отменить, если гость не пришёл. */
    void checkNotPassed(Appointment a) {
        if (isPassed(a)) {
            throw new BusinessRuleException("Процедура «" + a.getTreatment().getName() + "» " + a.getDateTime().format(TIME)
                    + " уже прошла - изменить запись нельзя. Если гость не пришёл, отмените запись.");
        }
    }

    /**
     * Отмена записи. Гость отменяет только свою запись и только до её начала, сотрудник - любую
     * не отменённую, в том числе после её времени (гость не пришёл).
     *
     * @param id    номер записи
     * @param actor текущий пользователь
     * @param staff сотрудник ли он
     * @return отменённая запись
     * @throws BusinessRuleException если запись уже отменена или гость опоздал с отменой
     */
    @Transactional
    public Appointment cancel(Long id, User actor, boolean staff) {
        Appointment a = getById(id);
        if (!staff && !a.getUser().getId().equals(actor.getId())) {
            throw new AccessDeniedException("Это чужая запись");
        }
        if (a.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BusinessRuleException("Запись уже отменена");
        }
        if (!staff && !a.getDateTime().isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Процедура уже началась - отменить запись нельзя. Обратитесь к сотруднику.");
        }
        a.setStatus(AppointmentStatus.CANCELLED);
        return appointmentRepository.save(a);
    }

    /**
     * Удаление записи сотрудником.
     *
     * @param id номер записи
     */
    @Transactional
    public void delete(Long id) {
        appointmentRepository.delete(getById(id));
    }

    /**
     * Проверка времени записи: указано, не дальше года вперёд, шаг 15 минут, 08:00-20:00 с учётом длительности.
     *
     * @param requireFuture время не может быть в прошлом (для записи со статусом «Запланирована»)
     */
    void validateTime(LocalDateTime start, Treatment treatment, int duration, boolean requireFuture) {
        if (start == null) {
            throw new BusinessRuleException("Укажите дату и время процедуры");
        }
        if (requireFuture && !start.isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Нельзя назначить процедуру на прошедшее время");
        }
        LocalDate maxDate = maxAppointmentDate();
        if (start.toLocalDate().isAfter(maxDate)) {
            throw new BusinessRuleException("Записаться можно не дальше чем на 1 год вперёд - не позже "
                    + maxDate.format(DATE));
        }
        if (start.getMinute() % STEP_MINUTES != 0 || start.getSecond() != 0 || start.getNano() != 0) {
            throw new BusinessRuleException("Время записи выбирается с шагом 15 минут: :00, :15, :30 или :45");
        }
        if (start.toLocalTime().isBefore(WORK_START)) {
            throw new BusinessRuleException("Процедуры проводятся с 08:00 до 20:00 - выберите время не раньше 08:00.");
        }
        LocalDateTime end = start.plusMinutes(duration);
        boolean sameDay = end.toLocalDate().equals(start.toLocalDate());
        if (!sameDay || end.toLocalTime().isAfter(WORK_END)) {
            throw new BusinessRuleException("Процедуры проводятся с 08:00 до 20:00. Процедура «"
                    + treatment.getName() + "» длится " + duration
                    + " мин. и должна закончиться не позже 20:00 - выберите более раннее время.");
        }
    }

    /** @return самая поздняя допустимая дата записи: сегодня + 1 год */
    public LocalDate maxAppointmentDate() {
        return LocalDate.now(clock).plusYears(MAX_YEARS_AHEAD);
    }

    /**
     * Записаться на процедуру можно только на день проживания: у гостя есть подтверждённая бронь,
     * и день процедуры попадает в период от даты заезда до даты выезда включительно.
     * Если на этот день есть только новая (ещё не подтверждённая) бронь - отдельное сообщение.
     */
    void checkGuestStays(User guest, LocalDate day, boolean byStaff) {
        if (bookingRepository.existsStayOn(guest.getId(), day, BookingStatus.CONFIRMED)) {
            return;
        }
        Optional<Booking> notConfirmed = bookingRepository
                .findFirstByUserIdAndStatusAndCheckInLessThanEqualAndCheckOutGreaterThanEqualOrderByIdAsc(
                        guest.getId(), BookingStatus.NEW, day, day);
        if (notConfirmed.isPresent()) {
            throw new BusinessRuleException("Бронь №" + notConfirmed.get().getId() + " на эти дни ещё не подтверждена - "
                    + "записаться на процедуры можно после подтверждения сотрудником.");
        }
        if (byStaff) {
            throw new BusinessRuleException("В этот день (" + day.format(DATE) + ") у гостя " + guest.getFullName()
                    + " нет проживания в санатории. Записать можно только на дни, когда гость проживает.");
        }
        throw new BusinessRuleException("В этот день у вас нет проживания в санатории. "
                + "Записаться можно только на дни, когда вы проживаете.");
    }

    /**
     * Проверка, что у отдыхающего нет другой записи, пересекающейся по времени.
     * Интервалы [s1; e1) и [s2; e2) пересекаются, если s1 < e2 и s2 < e1.
     */
    void checkNoOverlap(User guest, int duration, LocalDateTime start, Long excludeId) {
        LocalDateTime end = start.plusMinutes(duration);
        List<Appointment> nearby = appointmentRepository.findByUserIdAndStatusNotAndDateTimeBetween(
                guest.getId(), AppointmentStatus.CANCELLED, start.minusDays(1), end);
        Optional<Appointment> conflict = nearby.stream()
                .filter(a -> excludeId == null || !a.getId().equals(excludeId))
                .filter(a -> a.getDateTime().isBefore(end) && a.getEndTime().isAfter(start))
                .findFirst();
        if (conflict.isPresent()) {
            Appointment c = conflict.get();
            throw new BusinessRuleException("На это время уже есть запись: «" + c.getTreatment().getName()
                    + "» " + c.getDateTime().format(TIME) + " - " + c.getEndTime().toLocalTime()
                    + ". Выберите другое время.");
        }
    }
}
