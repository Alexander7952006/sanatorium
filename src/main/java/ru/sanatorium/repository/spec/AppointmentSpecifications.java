package ru.sanatorium.repository.spec;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStage;
import ru.sanatorium.entity.AppointmentStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Поиск записей на процедуры: по владельцу, состоянию, ФИО или логину гостя, процедуре и дате.
 */
public final class AppointmentSpecifications {

    private AppointmentSpecifications() {
    }

    /**
     * Условия поиска записей. Незаполненный параметр (null или пустая строка) не ограничивает поиск.
     *
     * @param ownerId     если задан - только записи этого пользователя (режим отдыхающего)
     * @param stage       состояние записи на текущий момент (статус + время, см. {@link AppointmentStage})
     * @param now         текущий момент - от него считается «Проведена»
     * @param guest       часть ФИО или логина гостя
     * @param treatmentId процедура
     * @param date        день процедуры
     * @return условие для {@code findAll}
     */
    public static Specification<Appointment> filter(Long ownerId, AppointmentStage stage, LocalDateTime now,
                                                    String guest, Long treatmentId, LocalDate date) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (ownerId != null) {
                ps.add(cb.equal(root.get("user").get("id"), ownerId));
            }
            if (stage != null) {
                Path<LocalDateTime> start = root.get("dateTime");
                switch (stage) {
                    case CANCELLED -> ps.add(cb.equal(root.get("status"), AppointmentStatus.CANCELLED));
                    case SCHEDULED -> {
                        ps.add(cb.equal(root.get("status"), AppointmentStatus.SCHEDULED));
                        ps.add(cb.greaterThan(start, now));
                    }
                    case DONE -> {
                        ps.add(cb.equal(root.get("status"), AppointmentStatus.SCHEDULED));
                        ps.add(cb.lessThanOrEqualTo(start, now));
                    }
                }
            }
            if (SpecUtils.hasText(guest)) {
                ps.add(SpecUtils.guestMatches(cb, root.get("user"), guest));
            }
            if (treatmentId != null) {
                ps.add(cb.equal(root.get("treatment").get("id"), treatmentId));
            }
            if (date != null) {
                LocalDateTime dayStart = date.atStartOfDay();
                ps.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("dateTime"), dayStart));
                ps.add(cb.lessThan(root.<LocalDateTime>get("dateTime"), dayStart.plusDays(1)));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
