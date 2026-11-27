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

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByUsername(String username);

    /**
     * Пользователь с блокировкой строки до конца транзакции (SELECT ... FOR UPDATE).
     * Записи одного гостя оформляются по очереди - одновременные запросы не создадут пересекающиеся записи.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    /** Проверка логина на повтор по точному совпадению (admin и Admin - разные логины). */
    boolean existsByUsername(String username);

    long countByRole(Role role);

    List<User> findByRoleOrderByFullNameAsc(Role role);
}
