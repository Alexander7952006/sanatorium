package ru.sanatorium.repository.spec;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.sanatorium.entity.Role;
import ru.sanatorium.entity.User;

import java.util.ArrayList;
import java.util.List;

/**
 * Поиск пользователей по роли и по строке (ФИО, логин или телефон).
 */
public final class UserSpecifications {

    private UserSpecifications() {
    }

    /**
     * Условия поиска пользователей.
     *
     * @param role роль (null - все роли)
     * @param q    часть ФИО, логина или телефона (пусто - без ограничения)
     * @return условие для {@code findAll}
     */
    public static Specification<User> filter(Role role, String q) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (role != null) {
                ps.add(cb.equal(root.get("role"), role));
            }
            if (SpecUtils.hasText(q)) {
                ps.add(cb.or(
                        SpecUtils.containsIgnoreCase(cb, root.<String>get("fullName"), q),
                        SpecUtils.containsIgnoreCase(cb, root.<String>get("username"), q),
                        SpecUtils.containsIgnoreCase(cb, root.<String>get("phone"), q)));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
