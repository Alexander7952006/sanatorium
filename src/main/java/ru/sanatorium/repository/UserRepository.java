package ru.sanatorium.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.sanatorium.entity.Role;
import ru.sanatorium.entity.User;

import java.util.List;
import java.util.Optional;

/**
 * Доступ к пользователям. Поиск с фильтрами - через {@link ru.sanatorium.repository.spec.UserSpecifications}.
 */
public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    /**
     * @param username логин (с учётом регистра)
     * @return пользователь или пусто
     */
    Optional<User> findByUsername(String username);

    /**
     * Пользователь с блокировкой строки до конца транзакции (SELECT ... FOR UPDATE).
     * Записи одного гостя оформляются по очереди - одновременные запросы не создадут пересекающиеся записи.
     *
     * @param id id пользователя
     * @return пользователь или пусто
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    /**
     * Проверка логина на повтор по точному совпадению (admin и Admin - разные логины).
     *
     * @param username логин
     * @return true, если логин занят
     */
    boolean existsByUsername(String username);

    /**
     * @param role роль
     * @return число пользователей с этой ролью - для статистики
     */
    long countByRole(Role role);

    /**
     * @param role роль
     * @return пользователи с этой ролью по алфавиту - для выбора гостя в формах сотрудника
     */
    List<User> findByRoleOrderByFullNameAsc(Role role);
}
