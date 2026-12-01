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

/**
 * Доступ к номерам. Поиск с фильтрами - через {@link ru.sanatorium.repository.spec.RoomSpecifications}.
 */
public interface RoomRepository extends JpaRepository<Room, Long>, JpaSpecificationExecutor<Room> {

    /**
     * Проверка номера на повтор без учёта регистра (T2 и t2 - один номер).
     *
     * @param number номер комнаты
     * @return true, если такой номер уже есть
     */
    boolean existsByNumberIgnoreCase(String number);

    /**
     * То же при редактировании: сам редактируемый номер не учитывается.
     *
     * @param number номер комнаты
     * @param id     id редактируемого номера
     * @return true, если такой номер есть у другой комнаты
     */
    boolean existsByNumberIgnoreCaseAndIdNot(String number, Long id);

    /** @return все номера по порядку - для выпадающего списка в форме брони */
    List<Room> findAllByOrderByNumberAsc();

    /**
     * Номер с блокировкой строки до конца транзакции (SELECT ... FOR UPDATE).
     * Пока одна транзакция проверяет пересечение и сохраняет бронь, другая бронь этого же номера ждёт -
     * так одновременные запросы не создадут две брони одного номера на одни даты.
     *
     * @param id id номера
     * @return номер или пусто
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);
}
