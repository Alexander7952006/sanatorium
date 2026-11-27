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

public interface BookingRepository extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> {

    /**
     * Есть ли у номера действующая (не отменённая) бронь, пересекающаяся с периодом [checkIn; checkOut).
     * Два интервала пересекаются, если начало одного раньше конца другого и наоборот.
     * Параметр excludeId позволяет не учитывать редактируемую бронь (для новой брони передаётся -1).
     * Запрос параметризованный - значения не подставляются в текст SQL (защита от SQL-инъекций).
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
     */
    @Query("select case when count(b) > 0 then true else false end from Booking b " +
           "where b.user.id = :userId and b.status = :status " +
           "and b.checkIn <= :day and b.checkOut >= :day")
    boolean existsStayOn(@Param("userId") Long userId,
                         @Param("day") LocalDate day,
                         @Param("status") BookingStatus status);

    /** Первая бронь гостя в указанном статусе, которая покрывает день (от заезда до выезда включительно). */
    Optional<Booking> findFirstByUserIdAndStatusAndCheckInLessThanEqualAndCheckOutGreaterThanEqualOrderByIdAsc(
            Long userId, BookingStatus status, LocalDate checkInBefore, LocalDate checkOutAfter);

    /** Брони в статусе status с датой заезда раньше указанного дня (для автоотмены неподтверждённых). */
    List<Booking> findByStatusAndCheckInBefore(BookingStatus status, LocalDate day);

    boolean existsByRoomId(Long roomId);

    /** Есть ли у номера брони не в этом статусе (для удаления: мешают действующие брони). */
    boolean existsByRoomIdAndStatusNot(Long roomId, BookingStatus status);

    List<Booking> findByRoomId(Long roomId);

    /** Ближайшая текущая или будущая бронь отдыхающего (статус не равен указанному, выезд не раньше даты). */
    Optional<Booking> findFirstByUserIdAndStatusNotAndCheckOutGreaterThanEqualOrderByCheckInAsc(
            Long userId, BookingStatus status, LocalDate day);

    /** Текущие и будущие брони отдыхающего: статус не равен указанному и выезд не раньше даты. */
    Page<Booking> findByUserIdAndStatusNotAndCheckOutGreaterThanEqual(Long userId, BookingStatus status,
                                                                      LocalDate day, Pageable pageable);

    /** Число броней с заданным статусом по каждому номеру: [id номера, количество]. */
    @Query("select b.room.id, count(b) from Booking b where b.status = :status group by b.room.id")
    List<Object[]> countByRoomWithStatus(@Param("status") BookingStatus status);

    long countByStatus(BookingStatus status);

    List<Booking> findByStatusAndConfirmedAtIsNotNull(BookingStatus status);

    List<Booking> findByCreatedAtGreaterThanEqual(LocalDateTime from);

    /** Сколько гостей проживает сегодня (подтверждённые брони, которые идут сейчас). */
    @Query("select count(b) from Booking b where b.status = :status and b.checkIn <= :today and b.checkOut > :today")
    long countActiveOn(@Param("today") LocalDate today, @Param("status") BookingStatus status);
}
