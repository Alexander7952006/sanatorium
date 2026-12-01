package ru.sanatorium.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sanatorium.dto.RoomForm;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.RoomCategory;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.exception.NotFoundException;
import ru.sanatorium.repository.BookingRepository;
import ru.sanatorium.repository.RoomRepository;
import ru.sanatorium.repository.spec.RoomSpecifications;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Номерной фонд: поиск, добавление, редактирование, удаление.
 */
@Service
@Transactional(readOnly = true)
public class RoomService {

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    /**
     * @param roomRepository    номера
     * @param bookingRepository брони (проверка перед удалением)
     * @param clock             текущее время (проверка периода «Свободен с / по»)
     */
    public RoomService(RoomRepository roomRepository, BookingRepository bookingRepository, Clock clock) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    /**
     * @param id id номера
     * @return номер
     * @throws NotFoundException если номера нет
     */
    public Room getById(Long id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Номер с id=" + id + " не найден"));
    }

    /**
     * Номер с блокировкой строки - вызывается внутри транзакции создания или изменения брони.
     *
     * @param id id номера
     * @return номер, строка которого заблокирована до конца транзакции
     * @throws NotFoundException если номера нет
     */
    @Transactional
    public Room getByIdForUpdate(Long id) {
        return roomRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Номер с id=" + id + " не найден"));
    }

    /** @return все номера по порядку */
    public List<Room> listAll() {
        return roomRepository.findAllByOrderByNumberAsc();
    }

    /**
     * Поиск номеров для каталога.
     *
     * @param number      часть номера комнаты
     * @param category    категория
     * @param minPrice    цена от
     * @param maxPrice    цена до
     * @param minCapacity не меньше стольких мест
     * @param freeFrom    свободен с
     * @param freeTo      свободен по
     * @param pageable    страница и сортировка
     * @return страница номеров
     * @throws BusinessRuleException если период «Свободен с / по» задан неверно или цена «от» больше цены «до»
     */
    public Page<Room> search(String number, RoomCategory category, BigDecimal minPrice, BigDecimal maxPrice,
                             Integer minCapacity, LocalDate freeFrom, LocalDate freeTo, Pageable pageable) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BusinessRuleException("Минимальная цена не может быть больше максимальной");
        }
        validateFreePeriod(freeFrom, freeTo);
        return roomRepository.findAll(
                RoomSpecifications.filter(number, category, minPrice, maxPrice, minCapacity, freeFrom, freeTo),
                pageable);
    }

    /**
     * Проверка периода «Свободен с / по»: обе даты указаны вместе, не в прошлом,
     * дата «по» позже даты «с».
     */
    void validateFreePeriod(LocalDate freeFrom, LocalDate freeTo) {
        if (freeFrom == null && freeTo == null) {
            return;
        }
        if (freeFrom == null || freeTo == null) {
            throw new BusinessRuleException("Для поиска свободных номеров укажите обе даты: «Свободен с» и «по»");
        }
        LocalDate today = LocalDate.now(clock);
        if (freeFrom.isBefore(today)) {
            throw new BusinessRuleException("Дата «Свободен с» не может быть в прошлом");
        }
        if (!freeTo.isAfter(freeFrom)) {
            throw new BusinessRuleException("Дата «по» должна быть позже даты «Свободен с»");
        }
    }

    /**
     * @param form данные номера
     * @return новый номер
     * @throws BusinessRuleException если такой номер комнаты уже есть
     */
    @Transactional
    public Room create(RoomForm form) {
        String number = form.getNumber().trim();
        if (roomRepository.existsByNumberIgnoreCase(number)) {
            throw new BusinessRuleException("Номер «" + number + "» уже существует");
        }
        Room room = new Room();
        apply(room, form, number);
        return roomRepository.save(room);
    }

    /**
     * @param id   id номера
     * @param form новые данные номера
     * @return сохранённый номер
     * @throws BusinessRuleException если такой номер комнаты уже есть у другой комнаты
     */
    @Transactional
    public Room update(Long id, RoomForm form) {
        Room room = getById(id);
        String number = form.getNumber().trim();
        if (roomRepository.existsByNumberIgnoreCaseAndIdNot(number, id)) {
            throw new BusinessRuleException("Номер «" + number + "» уже существует");
        }
        apply(room, form, number);
        return roomRepository.save(room);
    }

    /**
     * Удаление номера. Если по нему есть действующие (не отменённые) брони - удалять нельзя.
     * Если все брони номера отменены, они удаляются вместе с номером.
     *
     * @param id id номера
     * @return сколько отменённых броней удалено
     */
    @Transactional
    public int delete(Long id) {
        Room room = getById(id);
        if (bookingRepository.existsByRoomIdAndStatusNot(id, BookingStatus.CANCELLED)) {
            throw new BusinessRuleException("Нельзя удалить номер: по нему есть брони (действующие или завершённые). "
                    + "Удалить можно, только если все брони номера отменены.");
        }
        List<Booking> cancelled = bookingRepository.findByRoomId(id);
        bookingRepository.deleteAll(cancelled);
        roomRepository.delete(room);
        return cancelled.size();
    }

    /** @return число отменённых броней по каждому номеру: id номера -> количество (для подтверждения удаления) */
    public Map<Long, Long> cancelledBookingCounts() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : bookingRepository.countByRoomWithStatus(BookingStatus.CANCELLED)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    /** Перенос полей формы в номер; номер комнаты передаётся уже без пробелов по краям, описание обрезается здесь. */
    private static void apply(Room room, RoomForm form, String number) {
        room.setNumber(number);
        room.setCategory(form.getCategory());
        room.setCapacity(form.getCapacity());
        room.setPricePerNight(form.getPricePerNight());
        room.setDescription(form.getDescription() == null ? null : form.getDescription().trim());
    }
}
