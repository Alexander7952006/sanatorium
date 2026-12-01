package ru.sanatorium.repository.spec;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStage;
import ru.sanatorium.entity.BookingStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Поиск броней: по владельцу, состоянию (статус и даты), ФИО или логину гостя, номеру комнаты и периоду.
 */
public final class BookingSpecifications {

    private BookingSpecifications() {
    }

    /**
     * Условия поиска броней. Незаполненный параметр (null или пустая строка) не ограничивает поиск.
     *
     * @param ownerId    если задан - только брони этого пользователя (режим отдыхающего)
     * @param stage      состояние брони на сегодня (статус + даты, см. {@link BookingStage})
     * @param today      сегодняшний день - от него считаются «Проживает» и «Завершена»
     * @param guest      часть ФИО или логина гостя
     * @param roomNumber часть номера комнаты
     * @param from       начало периода: бронь с хотя бы одной ночью в периоде
     * @param to         конец периода (включительно)
     * @return условие для {@code findAll}
     */
    public static Specification<Booking> filter(Long ownerId, BookingStage stage, LocalDate today, String guest,
                                                String roomNumber, LocalDate from, LocalDate to) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (ownerId != null) {
                ps.add(cb.equal(root.get("user").get("id"), ownerId));
            }
            if (stage != null) {
                Path<LocalDate> checkIn = root.get("checkIn");
                Path<LocalDate> checkOut = root.get("checkOut");
                switch (stage) {
                    case NEW -> ps.add(cb.equal(root.get("status"), BookingStatus.NEW));
                    case CANCELLED -> ps.add(cb.equal(root.get("status"), BookingStatus.CANCELLED));
                    case CONFIRMED -> {
                        ps.add(cb.equal(root.get("status"), BookingStatus.CONFIRMED));
                        ps.add(cb.greaterThan(checkIn, today));
                    }
                    case LIVING -> {
                        ps.add(cb.equal(root.get("status"), BookingStatus.CONFIRMED));
                        ps.add(cb.lessThanOrEqualTo(checkIn, today));
                        ps.add(cb.greaterThanOrEqualTo(checkOut, today));
                    }
                    case FINISHED -> {
                        ps.add(cb.equal(root.get("status"), BookingStatus.CONFIRMED));
                        ps.add(cb.lessThan(checkOut, today));
                    }
                }
            }
            if (SpecUtils.hasText(guest)) {
                ps.add(SpecUtils.guestMatches(cb, root.get("user"), guest));
            }
            if (SpecUtils.hasText(roomNumber)) {
                ps.add(SpecUtils.containsIgnoreCase(cb, root.get("room").<String>get("number"), roomNumber));
            }
            // Брони, у которых хотя бы одна ночь попадает в дни [from; to]: выезд позже начала, заезд не позже конца
            if (from != null) {
                ps.add(cb.greaterThan(root.<LocalDate>get("checkOut"), from));
            }
            if (to != null) {
                ps.add(cb.lessThanOrEqualTo(root.<LocalDate>get("checkIn"), to));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
