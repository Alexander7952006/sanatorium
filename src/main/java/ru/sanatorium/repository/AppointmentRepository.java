package ru.sanatorium.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStatus;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    boolean existsByTreatmentId(Long treatmentId);

    /** Есть ли на процедуру записи не в этом статусе (для удаления: мешают все не отменённые). */
    boolean existsByTreatmentIdAndStatusNot(Long treatmentId, AppointmentStatus status);

    List<Appointment> findByTreatmentId(Long treatmentId);

    /** Ближайшие записи отдыхающего: с заданным статусом и временем начала позже указанного момента. */
    Page<Appointment> findByUserIdAndStatusAndDateTimeAfter(Long userId, AppointmentStatus status,
                                                            LocalDateTime after, Pageable pageable);

    /** Число записей с заданным статусом по каждой процедуре: [id процедуры, количество]. */
    @Query("select a.treatment.id, count(a) from Appointment a where a.status = :status group by a.treatment.id")
    List<Object[]> countByTreatmentWithStatus(@Param("status") AppointmentStatus status);

    /** Записи отдыхающего в заданном окне времени (для проверки пересечений). */
    List<Appointment> findByUserIdAndStatusNotAndDateTimeBetween(Long userId,
                                                                 AppointmentStatus status,
                                                                 LocalDateTime from,
                                                                 LocalDateTime to);

    /** Записи отдыхающего с заданным статусом в периоде (для отмены записей вне дней проживания). */
    List<Appointment> findByUserIdAndStatusAndDateTimeBetween(Long userId,
                                                              AppointmentStatus status,
                                                              LocalDateTime from,
                                                              LocalDateTime to);

    List<Appointment> findByStatusNot(AppointmentStatus status);

    /** Сколько записей с заданным статусом и временем начала позже указанного момента (предстоящие). */
    long countByStatusAndDateTimeAfter(AppointmentStatus status, LocalDateTime after);

    /** Записи с заданным статусом в периоде [from; to) - для блока «Процедуры на сегодня». */
    Page<Appointment> findByStatusAndDateTimeGreaterThanEqualAndDateTimeLessThan(AppointmentStatus status,
                                                                                 LocalDateTime from,
                                                                                 LocalDateTime to,
                                                                                 Pageable pageable);

    /** Самые востребованные процедуры: [название, количество записей]. */
    @Query("select a.treatment.name, count(a) from Appointment a where a.status <> :cancelled " +
           "group by a.treatment.name order by count(a) desc")
    List<Object[]> findTopTreatments(@Param("cancelled") AppointmentStatus cancelled, Pageable pageable);
}
