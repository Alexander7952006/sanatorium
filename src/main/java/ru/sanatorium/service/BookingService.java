package ru.sanatorium.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sanatorium.dto.BookingForm;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStage;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.exception.NotFoundException;
import ru.sanatorium.repository.AppointmentRepository;
import ru.sanatorium.repository.BookingRepository;
import ru.sanatorium.repository.spec.BookingSpecifications;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Бронирование номеров.
 * Бизнес-правила:
 * 1) дата выезда строго позже даты заезда;
 * 2) нельзя забронировать номер на даты, пересекающиеся с действующей бронью;
 * 3) новая бронь не может начинаться в прошлом; срок проживания не более 60 суток;
 *    при редактировании изменённые даты тоже нельзя переносить в прошлое;
 * 4) бронировать можно не дальше чем на 1 год вперёд (дата выезда не позже сегодня + 1 год);
 * 5) отдыхающий отменяет только свою бронь и только до даты заезда;
 * 6) бронь оформляется только на отдыхающего (роль GUEST);
 * 7) бронь, у которой дата заезда уже прошла, не может иметь статус «Новая» (в сам день заезда - может:
 *    гость приехал, сотрудник подтверждает бронь на месте); подтверждённую бронь нельзя вернуть
 *    в «Новая» - ненужную бронь отменяют;
 * 8) днями проживания считаются только дни подтверждённой брони (от заезда до выезда включительно);
 *    при отмене, удалении или изменении брони (даты, гость) предстоящие записи на процедуры,
 *    которые больше не попадают в дни проживания гостя, отменяются автоматически (прошедшие - остаются);
 * 9) цена за сутки фиксируется в брони при оформлении и меняется, только если сменили номер;
 * 10) завершённую бронь (дата выезда прошла) нельзя ни изменить, ни отменить - это история; если гость
 *     не приехал, бронь отменяют до дня выезда включительно;
 * 11) строка номера блокируется до конца транзакции - одновременные брони одного номера проверяются по очереди;
 * 12) новая бронь, которую не подтвердили до дня заезда включительно, отменяется автоматически на следующий день
 *     (гость не заехал): проверка при запуске приложения и каждый день в 00:05 ({@link #cancelExpiredNew()}).
 */
@Service
@Transactional(readOnly = true)
public class BookingService {

    /** Наибольший срок проживания, суток. */
    public static final int MAX_NIGHTS = 60;
    /** На сколько лет вперёд можно бронировать. */
    public static final int MAX_YEARS_AHEAD = 1;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final BookingRepository bookingRepository;
    private final AppointmentRepository appointmentRepository;
    private final RoomService roomService;
    private final UserService userService;
    private final Clock clock;

    /**
     * Результат изменения брони - по нему контроллер составляет сообщение пользователю.
     *
     * @param booking               сохранённая бронь
     * @param cancelledAppointments сколько записей на процедуры отменено автоматически, потому что
     *                              они больше не попадают в дни проживания гостя
     * @param restored              бронь вернули из «Отменена» (отменённые вместе с ней записи не восстанавливаются)
     */
    public record BookingChange(Booking booking, int cancelledAppointments, boolean restored) {
    }

    /**
     * @param bookingRepository     брони
     * @param appointmentRepository записи на процедуры (отменяются вместе с бронью)
     * @param roomService           номера (с блокировкой строки)
     * @param userService           пользователи (проверка, что бронь оформляется на отдыхающего)
     * @param clock                 текущее время
     */
    public BookingService(BookingRepository bookingRepository, AppointmentRepository appointmentRepository,
                          RoomService roomService, UserService userService, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.appointmentRepository = appointmentRepository;
        this.roomService = roomService;
        this.userService = userService;
        this.clock = clock;
    }

    /**
     * @param id номер брони
     * @return бронь
     * @throws NotFoundException если брони нет
     */
    public Booking getById(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Бронь №" + id + " не найдена"));
    }

    /**
     * Бронь, доступная текущему пользователю: сотрудник видит любую, гость - только свою.
     *
     * @param id    номер брони
     * @param actor текущий пользователь
     * @param staff сотрудник ли он
     * @return бронь
     * @throws AccessDeniedException если гость открывает чужую бронь
     */
    public Booking getForUser(Long id, User actor, boolean staff) {
        Booking b = getById(id);
        checkOwner(b, actor, staff);
        return b;
    }

    /**
     * Поиск броней для списка с фильтрами.
     *
     * @param ownerId    если задан - только брони этого пользователя (режим отдыхающего)
     * @param stage      состояние: «Новая», «Подтверждена», «Проживает», «Завершена», «Отменена»
     * @param guest      часть ФИО или логина гостя
     * @param roomNumber часть номера комнаты
     * @param from       начало периода проживания
     * @param to         конец периода проживания
     * @param pageable   страница и сортировка
     * @return страница броней
     * @throws BusinessRuleException если конец периода раньше начала
     */
    public Page<Booking> search(Long ownerId, BookingStage stage, String guest, String roomNumber,
                                LocalDate from, LocalDate to, Pageable pageable) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new BusinessRuleException("Конец периода не может быть раньше начала");
        }
        return bookingRepository.findAll(BookingSpecifications.filter(
                ownerId, stage, LocalDate.now(clock), guest, roomNumber, from, to), pageable);
    }

    /**
     * Создание брони со статусом «Новая». Гость бронирует на себя; сотрудник выбирает гостя в форме.
     * Цена за сутки берётся из номера и сохраняется в брони.
     *
     * @param form  номер, даты и гость
     * @param actor текущий пользователь
     * @param staff сотрудник ли он
     * @return сохранённая бронь
     * @throws BusinessRuleException если нарушено правило дат или номер занят
     */
    @Transactional
    public Booking create(BookingForm form, User actor, boolean staff) {
        User guest = (staff && form.getUserId() != null) ? userService.getGuestById(form.getUserId()) : actor;
        // Блокировка строки номера: проверка пересечения и сохранение идут без вмешательства других броней
        Room room = roomService.getByIdForUpdate(form.getRoomId());
        validateDates(form.getCheckIn(), form.getCheckOut(), true);
        checkRoomIsFree(room, form.getCheckIn(), form.getCheckOut(), null);

        Booking b = new Booking();
        b.setUser(guest);
        b.setRoom(room);
        b.setCheckIn(form.getCheckIn());
        b.setCheckOut(form.getCheckOut());
        b.setPricePerNight(room.getPricePerNight());
        b.setStatus(BookingStatus.NEW);
        b.setCreatedAt(LocalDateTime.now(clock));
        return bookingRepository.save(b);
    }

    /**
     * Редактирование брони сотрудником: номер, даты, гость, статус.
     * Если гость больше не проживает в какие-то дни прежней брони (перенос дат, смена гостя, отмена),
     * его запланированные записи на эти дни отменяются.
     *
     * @param id   номер брони
     * @param form новые номер, даты, гость и статус
     * @return сохранённая бронь, число отменённых записей и признак восстановления из «Отменена»
     * @throws BusinessRuleException если бронь завершена или нарушено правило дат, статуса или занятости номера
     */
    @Transactional
    public BookingChange update(Long id, BookingForm form) {
        Booking b = getById(id);
        checkNotFinished(b);
        User oldGuest = b.getUser();
        LocalDate oldCheckIn = b.getCheckIn();
        LocalDate oldCheckOut = b.getCheckOut();
        boolean wasCancelled = b.getStatus() == BookingStatus.CANCELLED;
        Room room = roomService.getByIdForUpdate(form.getRoomId());
        BookingStatus newStatus = form.getStatus() != null ? form.getStatus() : b.getStatus();
        validateDates(form.getCheckIn(), form.getCheckOut(), false);
        validateChangedDatesNotPast(b, form.getCheckIn(), form.getCheckOut());
        // Подтверждённую бронь в «Новая» не возвращают: если бронь не нужна, её отменяют
        if (b.getStatus() == BookingStatus.CONFIRMED && newStatus == BookingStatus.NEW) {
            throw new BusinessRuleException("Подтверждённую бронь нельзя вернуть в статус «Новая». "
                    + "Если бронь не нужна, отмените её.");
        }
        // Новая бронь с прошедшей датой заезда сразу попала бы под автоотмену (восстановление из «Отменена»)
        if (newStatus == BookingStatus.NEW && form.getCheckIn().isBefore(LocalDate.now(clock))) {
            throw new BusinessRuleException("Дата заезда по этой брони уже прошла - статус «Новая» поставить нельзя. "
                    + "Выберите статус «Подтверждена» или «Отменена».");
        }
        if (newStatus != BookingStatus.CANCELLED) {
            checkRoomIsFree(room, form.getCheckIn(), form.getCheckOut(), b.getId());
        }
        if (form.getUserId() != null) {
            b.setUser(userService.getGuestById(form.getUserId()));
        }
        if (!room.getId().equals(b.getRoom().getId())) {
            // Сменили номер - берётся цена нового номера; при смене только дат или статуса цена не меняется
            b.setPricePerNight(room.getPricePerNight());
        }
        b.setRoom(room);
        b.setCheckIn(form.getCheckIn());
        b.setCheckOut(form.getCheckOut());
        applyStatus(b, newStatus);
        Booking saved = bookingRepository.saveAndFlush(b);
        int cancelled = cancelAppointmentsOutsideStay(oldGuest, oldCheckIn, oldCheckOut);
        boolean restored = wasCancelled && newStatus != BookingStatus.CANCELLED;
        return new BookingChange(saved, cancelled, restored);
    }

    /**
     * Подтверждение новой брони сотрудником; фиксируется время подтверждения (для статистики).
     *
     * @param id номер брони
     * @return подтверждённая бронь
     * @throws BusinessRuleException если бронь не в статусе «Новая»
     */
    @Transactional
    public Booking confirm(Long id) {
        Booking b = getById(id);
        if (b.getStatus() != BookingStatus.NEW) {
            throw new BusinessRuleException("Подтвердить можно только новую бронь (текущий статус: "
                    + b.getStatus().getTitle() + ")");
        }
        applyStatus(b, BookingStatus.CONFIRMED);
        return bookingRepository.save(b);
    }

    /**
     * Отмена брони; записи гостя на дни, когда он больше не проживает, тоже отменяются.
     * Гость отменяет только свою бронь и только до дня заезда; завершённую бронь не отменяет никто.
     *
     * @param id    номер брони
     * @param actor текущий пользователь
     * @param staff сотрудник ли он
     * @return отменённая бронь и число отменённых записей
     * @throws BusinessRuleException если бронь уже отменена, завершена или гость опоздал с отменой
     */
    @Transactional
    public BookingChange cancel(Long id, User actor, boolean staff) {
        Booking b = getById(id);
        checkOwner(b, actor, staff);
        if (b.getStatus() == BookingStatus.CANCELLED) {
            throw new BusinessRuleException("Бронь уже отменена");
        }
        checkNotFinished(b);
        if (!staff && !LocalDate.now(clock).isBefore(b.getCheckIn())) {
            throw new BusinessRuleException("Отменить бронь можно только до даты заезда. Обратитесь к сотруднику.");
        }
        b.setStatus(BookingStatus.CANCELLED);
        Booking saved = bookingRepository.saveAndFlush(b);
        int cancelled = cancelAppointmentsOutsideStay(b.getUser(), b.getCheckIn(), b.getCheckOut());
        return new BookingChange(saved, cancelled, false);
    }

    /**
     * Удаление брони; записи гостя на дни, когда он больше не проживает, отменяются.
     *
     * @param id номер брони
     * @return сколько записей на процедуры отменено
     */
    @Transactional
    public int delete(Long id) {
        Booking b = getById(id);
        User guest = b.getUser();
        LocalDate checkIn = b.getCheckIn();
        LocalDate checkOut = b.getCheckOut();
        bookingRepository.delete(b);
        bookingRepository.flush();
        return cancelAppointmentsOutsideStay(guest, checkIn, checkOut);
    }

    /**
     * Автоотмена неподтверждённых броней: «Новая» бронь, у которой дата заезда раньше сегодняшнего дня,
     * отменяется - никто её не подтвердил, гость не заехал. В сам день заезда бронь не трогается.
     * Отмена такая же, как обычная: статус «Отменена», записи гостя на эти дни отменяются.
     *
     * @return сколько броней отменено
     */
    @Transactional
    public int cancelExpiredNew() {
        List<Booking> expired = bookingRepository.findByStatusAndCheckInBefore(BookingStatus.NEW, LocalDate.now(clock));
        for (Booking b : expired) {
            b.setStatus(BookingStatus.CANCELLED);
            bookingRepository.saveAndFlush(b);
            cancelAppointmentsOutsideStay(b.getUser(), b.getCheckIn(), b.getCheckOut());
        }
        return expired.size();
    }

    /**
     * Поддержка правила «запись только на день проживания» после изменения брони.
     * Просматриваются предстоящие записи гостя (время ещё не наступило) в периоде прежней брони
     * (от заезда до выезда включительно); запись отменяется, если в её день у гостя не осталось ни одной
     * подтверждённой брони (другая подтверждённая бронь на эти же дни запись сохраняет).
     * Прошедшие записи не трогаются: процедура уже прошла, это история (в списке - «Проведена»).
     *
     * @param guest гость прежней брони
     * @param from  дата заезда прежней брони
     * @param to    дата выезда прежней брони
     * @return сколько записей отменено
     */
    int cancelAppointmentsOutsideStay(User guest, LocalDate from, LocalDate to) {
        List<Appointment> scheduled = appointmentRepository.findByUserIdAndStatusAndDateTimeBetween(
                guest.getId(), AppointmentStatus.SCHEDULED, from.atStartOfDay(), to.atTime(LocalTime.MAX));
        LocalDateTime now = LocalDateTime.now(clock);
        int cancelled = 0;
        for (Appointment a : scheduled) {
            if (!a.getDateTime().isAfter(now)) {
                continue;
            }
            LocalDate day = a.getDateTime().toLocalDate();
            if (!bookingRepository.existsStayOn(guest.getId(), day, BookingStatus.CONFIRMED)) {
                a.setStatus(AppointmentStatus.CANCELLED);
                appointmentRepository.save(a);
                cancelled++;
            }
        }
        return cancelled;
    }

    /**
     * @param b бронь
     * @return true, если бронь завершена: дата выезда уже прошла
     */
    public boolean isFinished(Booking b) {
        return b.getCheckOut().isBefore(LocalDate.now(clock));
    }

    /**
     * Завершённую бронь нельзя ни изменить, ни отменить - это история (удалить её может только сотрудник).
     *
     * @param b бронь
     * @throws BusinessRuleException если бронь завершена
     */
    public void checkNotFinished(Booking b) {
        if (isFinished(b)) {
            throw new BusinessRuleException("Бронь №" + b.getId() + " завершена (выезд " + b.getCheckOut().format(DATE)
                    + ") - изменить или отменить её нельзя.");
        }
    }

    /**
     * Текущие и будущие брони отдыхающего (без отменённых) - для главной страницы.
     *
     * @param userId   id гостя
     * @param pageable сколько броней и в каком порядке
     * @return страница броней
     */
    public Page<Booking> currentAndUpcomingFor(Long userId, Pageable pageable) {
        return bookingRepository.findByUserIdAndStatusNotAndCheckOutGreaterThanEqual(
                userId, BookingStatus.CANCELLED, LocalDate.now(clock), pageable);
    }

    /**
     * Проверка дат проживания: обе даты указаны, выезд позже заезда, не больше 60 суток, не дальше года вперёд.
     *
     * @param requireFuture для новой брони заезд не может быть в прошлом
     */
    void validateDates(LocalDate checkIn, LocalDate checkOut, boolean requireFuture) {
        if (checkIn == null || checkOut == null) {
            throw new BusinessRuleException("Укажите даты заезда и выезда");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new BusinessRuleException("Дата выезда должна быть позже даты заезда");
        }
        if (requireFuture && checkIn.isBefore(LocalDate.now(clock))) {
            throw new BusinessRuleException("Дата заезда не может быть в прошлом");
        }
        if (ChronoUnit.DAYS.between(checkIn, checkOut) > MAX_NIGHTS) {
            throw new BusinessRuleException("Максимальный срок проживания - " + MAX_NIGHTS + " суток");
        }
        LocalDate maxDate = maxBookingDate();
        if (checkOut.isAfter(maxDate)) {
            throw new BusinessRuleException("Бронировать можно не дальше чем на 1 год вперёд: дата выезда - не позже "
                    + maxDate.format(DATE));
        }
    }

    /** @return самая поздняя допустимая дата выезда: сегодня + 1 год */
    public LocalDate maxBookingDate() {
        return LocalDate.now(clock).plusYears(MAX_YEARS_AHEAD);
    }

    /**
     * При редактировании изменённую дату нельзя поставить в прошлое.
     * Неизменённые даты не проверяются: у гостя, который уже проживает, дата заезда
     * законно находится в прошлом, и сотрудник должен иметь возможность сменить статус брони.
     */
    void validateChangedDatesNotPast(Booking b, LocalDate checkIn, LocalDate checkOut) {
        LocalDate today = LocalDate.now(clock);
        if (!checkIn.equals(b.getCheckIn()) && checkIn.isBefore(today)) {
            throw new BusinessRuleException("Дату заезда нельзя перенести в прошлое");
        }
        if (!checkOut.equals(b.getCheckOut()) && checkOut.isBefore(today)) {
            throw new BusinessRuleException("Дату выезда нельзя перенести в прошлое");
        }
    }

    /**
     * Номер свободен, если нет действующей брони с пересекающимися датами.
     *
     * @param excludeBookingId редактируемая бронь, которая не мешает сама себе (null для новой)
     */
    void checkRoomIsFree(Room room, LocalDate checkIn, LocalDate checkOut, Long excludeBookingId) {
        long exclude = excludeBookingId == null ? -1L : excludeBookingId;
        if (bookingRepository.existsOverlap(room.getId(), checkIn, checkOut, exclude, BookingStatus.CANCELLED)) {
            throw new BusinessRuleException("Номер «" + room.getNumber()
                    + "» уже забронирован на выбранные даты. Выберите другие даты или другой номер.");
        }
    }

    /** Смена статуса: при подтверждении запоминается время, при возврате в «Новая» оно стирается. */
    private void applyStatus(Booking b, BookingStatus status) {
        b.setStatus(status);
        if (status == BookingStatus.CONFIRMED && b.getConfirmedAt() == null) {
            b.setConfirmedAt(LocalDateTime.now(clock));
        } else if (status == BookingStatus.NEW) {
            b.setConfirmedAt(null);
        }
    }

    /** Гость работает только со своими бронями, сотрудник - с любыми. */
    private static void checkOwner(Booking b, User actor, boolean staff) {
        if (!staff && !b.getUser().getId().equals(actor.getId())) {
            throw new AccessDeniedException("Это чужая бронь");
        }
    }
}
