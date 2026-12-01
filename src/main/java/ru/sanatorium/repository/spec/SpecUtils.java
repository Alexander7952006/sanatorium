package ru.sanatorium.repository.spec;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import ru.sanatorium.entity.User;

/**
 * Вспомогательные методы для построения условий поиска через Criteria API.
 * Все значения передаются в запрос как параметры, а не склеиваются в строку SQL.
 */
final class SpecUtils {

    /** Символ экранирования для LIKE. */
    private static final char ESCAPE = '\\';

    private SpecUtils() {
    }

    /** Заполнен ли параметр поиска: не null и не одни пробелы. */
    static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /** Регистронезависимый поиск подстроки; символы % и _ из ввода экранируются. */
    static Predicate containsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String value) {
        String escaped = value.trim().toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return cb.like(cb.lower(field), "%" + escaped + "%", ESCAPE);
    }

    /** Поиск гостя по ФИО или логину (подстрока без учёта регистра). */
    static Predicate guestMatches(CriteriaBuilder cb, Path<User> user, String value) {
        return cb.or(containsIgnoreCase(cb, user.get("fullName"), value),
                containsIgnoreCase(cb, user.get("username"), value));
    }
}
