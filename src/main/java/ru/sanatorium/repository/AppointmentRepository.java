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

/**
 * Доступ к записям на процедуры. Простые запросы Spring Data строит по имени метода,
 * сложные заданы в {@code @Query}; поиск с фильтрами - через {@link ru.sanatorium.repository.spec.AppointmentSpecifications}.
 */
public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    /**
     * @param treatmentId id процедуры
     * @return true, если на процедуру есть хоть одна запись
     */
    boolean existsByTreatmentId(Long treatmentId);

    /**
     * Есть ли на процедуру записи не в этом статусе. Для удаления процедуры: мешают все не отменённые записи.
     *
     * @param treatmentId id процедуры
     * @param status      статус, который не учитывается (передаётся «Отменена»)
     * @return true, если такие записи есть
     */
    boolean existsByTreatmentIdAndStatusNot(Long treatmentId, AppointmentStatus status);

    /**
     * @param treatmentId id процедуры
     * @return все записи на процедуру (при её удалении удаляются отменённые записи)
     */
    List<Appointment> findByTreatmentId(Long treatmentId);

    /**
     * Ближайшие записи отдыхающего - для блока «Мои ближайшие процедуры».
     *
     * @param userId   id гостя
     * @param status   статус («Запланирована»)
     * @param after    момент, после которого начинается процедура (текущее время)
     * @param pageable страница и сортировка
     * @return страница записей
     */
    Page<Appointment> findByUserIdAndStatusAndDateTimeAfter(Long userId, AppointmentStatus status,
                                                            LocalDateTime after, Pageable pageable);

    /**
     * Число записей с заданным статусом по каждой процедуре.
     *
     * @param status статус записей
     * @return строки [id процедуры, количество]
     */
    @Query("select a.treatment.id, count(a) from Appointment a where a.status = :status group by a.treatment.id")
    List<Object[]> countByTreatmentWithStatus(@Param("status") AppointmentStatus status);

    /**
     * Записи отдыхающего в заданном окне времени - для проверки пересечения по времени.
     *
     * @param userId id гостя
     * @param status статус, который не учитывается («Отменена»)
     * @param from   начало окна
     * @param to     конец окна
     * @return записи с началом в этом окне
     */
    List<Appointment> findByUserIdAndStatusNotAndDateTimeBetween(Long userId,
                                                                 AppointmentStatus status,
                                                                 LocalDateTime from,
                                                                 LocalDateTime to);

    /**
     * Записи отдыхающего с заданным статусом в периоде - для отмены записей вне дней проживания.
     *
     * @param userId id гостя
     * @param status статус записей («Запланирована»)
     * @param from   начало периода
     * @param to     конец периода
     * @return записи с началом в периоде
     */
    List<Appointment> findByUserIdAndStatusAndDateTimeBetween(Long userId,
                                                              AppointmentStatus status,
                                                              LocalDateTime from,
                                                              LocalDateTime to);

    /**
     * @param status статус, который не учитывается
     * @return все записи в других статусах (для статистики времени ожидания процедуры)
     */
    List<Appointment> findByStatusNot(AppointmentStatus status);

    /**
     * Сколько предстоящих записей: с заданным статусом и временем начала позже указанного момента.
     *
     * @param status статус («Запланирована»)
     * @param after  текущий момент
     * @return число записей
     */
    long countByStatusAndDateTimeAfter(AppointmentStatus status, LocalDateTime after);

    /**
     * Записи с заданным статусом в периоде [from; to) - для блока «Процедуры на сегодня».
     *
     * @param status   статус записей
     * @param from     начало периода (включительно)
     * @param to       конец периода (не включается)
     * @param pageable страница и сортировка
     * @return страница записей
     */
    Page<Appointment> findByStatusAndDateTimeGreaterThanEqualAndDateTimeLessThan(AppointmentStatus status,
                                                                                 LocalDateTime from,
                                                                                 LocalDateTime to,
                                                                                 Pageable pageable);

    /**
     * Самые востребованные процедуры - для графика в статистике.
     *
     * @param cancelled статус, который не учитывается («Отменена»)
     * @param pageable  сколько процедур взять
     * @return строки [название, количество записей] по убыванию количества
     */
    @Query("select a.treatment.name, count(a) from Appointment a where a.status <> :cancelled " +
           "group by a.treatment.name order by count(a) desc")
    List<Object[]> findTopTreatments(@Param("cancelled") AppointmentStatus cancelled, Pageable pageable);
}
