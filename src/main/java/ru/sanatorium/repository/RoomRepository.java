package ru.sanatorium.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.sanatorium.entity.Room;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long>, JpaSpecificationExecutor<Room> {

    /** Проверка номера на повтор без учёта регистра (T2 и t2 - один номер). */
    boolean existsByNumberIgnoreCase(String number);

    boolean existsByNumberIgnoreCaseAndIdNot(String number, Long id);

    List<Room> findAllByOrderByNumberAsc();

    /**
     * Номер с блокировкой строки до конца транзакции (SELECT ... FOR UPDATE).
     * Пока одна транзакция проверяет пересечение и сохраняет бронь, другая бронь этого же номера ждёт -
     * так одновременные запросы не создадут две брони одного номера на одни даты.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);
}
