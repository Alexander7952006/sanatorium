package ru.sanatorium.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Доступ к броням. Проверки пересечения дат и проживания заданы в {@code @Query};
 * поиск с фильтрами - через {@link ru.sanatorium.repository.spec.BookingSpecifications}.
 */
public interface BookingRepository extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> {

    /**
     * Есть ли у номера действующая (не отменённая) бронь, пересекающаяся с периодом [checkIn; checkOut).
     * Два интервала пересекаются, если начало одного раньше конца другого и наоборот.
     * Параметр excludeId позволяет не учитывать редактируемую бронь (для новой брони передаётся -1).
     * Запрос параметризованный - значения не подставляются в текст SQL (защита от SQL-инъекций).
     *
     * @param roomId    id номера
     * @param checkIn   дата заезда новой брони
     * @param checkOut  дата выезда новой брони
     * @param excludeId id брони, которую не учитывать (-1 для новой брони)
     * @param cancelled статус «Отменена» - отменённые брони номер не занимают
     * @return true, если номер на эти даты уже занят
     */
    @Query("select case when count(b) > 0 then true else false end from Booking b " +
           "where b.room.id = :roomId and b.status <> :cancelled and b.id <> :excludeId " +
           "and b.checkIn < :checkOut and b.checkOut > :checkIn")
    boolean existsOverlap(@Param("roomId") Long roomId,
                          @Param("checkIn") LocalDate checkIn,
                          @Param("checkOut") LocalDate checkOut,
                          @Param("excludeId") Long excludeId,
                          @Param("cancelled") BookingStatus cancelled);

    /**
     * Есть ли у гостя бронь в указанном статусе, которая покрывает день: день попадает в период
     * от даты заезда до даты выезда включительно. Для правила «запись только на день проживания»
     * передаётся статус «Подтверждена».
     *
     * @param userId id гостя
     * @param day    проверяемый день
     * @param status статус брони
     * @return true, если такая бронь есть
     */
    @Query("select case when count(b) > 0 then true else false end from Booking b " +
           "where b.user.id = :userId and b.status = :status " +
           "and b.checkIn <= :day and b.checkOut >= :day")
    boolean existsStayOn(@Param("userId") Long userId,
                         @Param("day") LocalDate day,
                         @Param("status") BookingStatus status);

    /**
     * Первая бронь гостя в указанном статусе, которая покрывает день (от заезда до выезда включительно).
     * Нужна для сообщения «Бронь №N на эти дни ещё не подтверждена».
     *
     * @param userId        id гостя
     * @param status        статус брони («Новая»)
     * @param checkInBefore день: заезд не позже него
     * @param checkOutAfter тот же день: выезд не раньше него
     * @return бронь или пусто
     */
    Optional<Booking> findFirstByUserIdAndStatusAndCheckInLessThanEqualAndCheckOutGreaterThanEqualOrderByIdAsc(
            Long userId, BookingStatus status, LocalDate checkInBefore, LocalDate checkOutAfter);

    /**
     * Брони в заданном статусе с датой заезда раньше указанного дня - для автоотмены неподтверждённых.
     *
     * @param status статус («Новая»)
     * @param day    сегодняшний день
     * @return найденные брони
     */
    List<Booking> findByStatusAndCheckInBefore(BookingStatus status, LocalDate day);

    /**
     * @param roomId id номера
     * @return true, если у номера есть хоть одна бронь
     */
    boolean existsByRoomId(Long roomId);

    /**
     * Есть ли у номера брони не в этом статусе. Для удаления номера: мешают все не отменённые брони.
     *
     * @param roomId id номера
     * @param status статус, который не учитывается («Отменена»)
     * @return true, если такие брони есть
     */
    boolean existsByRoomIdAndStatusNot(Long roomId, BookingStatus status);

    /**
     * @param roomId id номера
     * @return все брони номера (при его удалении удаляются отменённые брони)
     */
    List<Booking> findByRoomId(Long roomId);

    /**
     * Ближайшая текущая или будущая бронь отдыхающего. Мешает удалить гостя.
     *
     * @param userId id гостя
     * @param status статус, который не учитывается («Отменена»)
     * @param day    сегодняшний день: выезд не раньше него
     * @return бронь с самым ранним заездом или пусто
     */
    Optional<Booking> findFirstByUserIdAndStatusNotAndCheckOutGreaterThanEqualOrderByCheckInAsc(
            Long userId, BookingStatus status, LocalDate day);

    /**
     * Текущие и будущие брони отдыхающего - для главной страницы гостя.
     *
     * @param userId   id гостя
     * @param status   статус, который не учитывается («Отменена»)
     * @param day      сегодняшний день: выезд не раньше него
     * @param pageable страница и сортировка
     * @return страница броней
     */
    Page<Booking> findByUserIdAndStatusNotAndCheckOutGreaterThanEqual(Long userId, BookingStatus status,
                                                                      LocalDate day, Pageable pageable);

    /**
     * Число броней с заданным статусом по каждому номеру.
     *
     * @param status статус броней
     * @return строки [id номера, количество]
     */
    @Query("select b.room.id, count(b) from Booking b where b.status = :status group by b.room.id")
    List<Object[]> countByRoomWithStatus(@Param("status") BookingStatus status);

    /**
     * @param status статус
     * @return число броней в этом статусе
     */
    long countByStatus(BookingStatus status);

    /**
     * @param status статус («Подтверждена»)
     * @return брони с известным временем подтверждения - для статистики времени ожидания
     */
    List<Booking> findByStatusAndConfirmedAtIsNotNull(BookingStatus status);

    /**
     * @param from начало периода
     * @return брони, оформленные с этого момента - для графика «Брони по месяцам»
     */
    List<Booking> findByCreatedAtGreaterThanEqual(LocalDateTime from);

    /**
     * Сколько гостей проживает сегодня: подтверждённые брони, в которых гость проводит эту ночь
     * (день выезда не считается - в этот день в номер может заехать следующий гость).
     *
     * @param today  сегодняшний день
     * @param status статус («Подтверждена»)
     * @return число броней
     */
    @Query("select count(b) from Booking b where b.status = :status and b.checkIn <= :today and b.checkOut > :today")
    long countActiveOn(@Param("today") LocalDate today, @Param("status") BookingStatus status);
}
