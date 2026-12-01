package ru.sanatorium.repository.spec;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.sanatorium.entity.Treatment;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Поиск процедур по названию, типу и максимальной цене.
 */
public final class TreatmentSpecifications {

    private TreatmentSpecifications() {
    }

    /**
     * Условия поиска процедур. Незаполненный параметр (null или пустая строка) не ограничивает поиск.
     *
     * @param name     часть названия
     * @param type     тип процедуры (точное совпадение - выбирается из списка)
     * @param maxPrice цена не выше
     * @return условие для {@code findAll}
     */
    public static Specification<Treatment> filter(String name, String type, BigDecimal maxPrice) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (SpecUtils.hasText(name)) {
                ps.add(SpecUtils.containsIgnoreCase(cb, root.<String>get("name"), name));
            }
            if (SpecUtils.hasText(type)) {
                ps.add(cb.equal(root.get("type"), type.trim()));
            }
            if (maxPrice != null) {
                ps.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("price"), maxPrice));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
