package ru.sanatorium.repository.spec;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.RoomCategory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Поиск номеров по категории, цене, вместимости и свободным датам.
 */
public final class RoomSpecifications {

    private RoomSpecifications() {
    }

    /**
     * Условия поиска номеров. Незаполненный параметр (null или пустая строка) не ограничивает поиск.
     *
     * @param number      часть номера комнаты
     * @param category    категория
     * @param minPrice    цена за сутки от
     * @param maxPrice    цена за сутки до
     * @param minCapacity не меньше стольких мест
     * @param freeFrom    свободен с (вместе с freeTo)
     * @param freeTo      свободен по - дата выезда
     * @return условие для {@code findAll}
     */
    public static Specification<Room> filter(String number, RoomCategory category, BigDecimal minPrice,
                                             BigDecimal maxPrice, Integer minCapacity,
                                             LocalDate freeFrom, LocalDate freeTo) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (SpecUtils.hasText(number)) {
                ps.add(SpecUtils.containsIgnoreCase(cb, root.<String>get("number"), number));
            }
            if (category != null) {
                ps.add(cb.equal(root.get("category"), category));
            }
            if (minPrice != null) {
                ps.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("pricePerNight"), minPrice));
            }
            if (maxPrice != null) {
                ps.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("pricePerNight"), maxPrice));
            }
            if (minCapacity != null) {
                ps.add(cb.greaterThanOrEqualTo(root.<Integer>get("capacity"), minCapacity));
            }
            // Только номера, свободные на весь период: нет действующей брони, пересекающейся с ним
            if (freeFrom != null && freeTo != null && freeTo.isAfter(freeFrom)) {
                Subquery<Long> sq = query.subquery(Long.class);
                Root<Booking> b = sq.from(Booking.class);
                sq.select(b.<Long>get("id")).where(
                        cb.equal(b.get("room"), root),
                        cb.notEqual(b.get("status"), BookingStatus.CANCELLED),
                        cb.lessThan(b.<LocalDate>get("checkIn"), freeTo),
                        cb.greaterThan(b.<LocalDate>get("checkOut"), freeFrom));
                ps.add(cb.not(cb.exists(sq)));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
