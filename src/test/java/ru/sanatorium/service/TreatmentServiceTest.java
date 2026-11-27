package ru.sanatorium.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.dto.TreatmentForm;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Treatment;
import ru.sanatorium.exception.NotFoundException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Справочник процедур (TreatmentService): уникальность названия, удаление, типы.
 */
class TreatmentServiceTest extends IntegrationTest {

    @Autowired
    private TreatmentService treatmentService;

    private TreatmentForm form(String name) {
        TreatmentForm f = new TreatmentForm();
        f.setName(name);
        f.setType(" Массаж ");
        f.setDurationMinutes(40);
        f.setPrice(new BigDecimal("1500"));
        f.setContraindications(" Нет ");
        return f;
    }

    @Test
    @DisplayName("Название процедуры уникально без учёта регистра")
    void createAndUpdate() {
        Treatment t = treatmentService.create(form("Тест-массаж"));
        assertThat(t.getType()).isEqualTo("Массаж");
        assertThat(t.getContraindications()).isEqualTo("Нет");
        assertThatThrownBy(() -> treatmentService.create(form("тест-МАССАЖ"))).hasMessageContaining("уже существует");

        Treatment other = treatmentService.create(form("Другая"));
        assertThatThrownBy(() -> treatmentService.update(other.getId(), form("Тест-массаж")))
                .hasMessageContaining("уже существует");
        TreatmentForm f = form("Третья");
        f.setContraindications(null);
        f.setDurationMinutes(90);
        assertThat(treatmentService.update(other.getId(), f).getDurationMinutes()).isEqualTo(90);
        assertThat(treatmentService.listTypes()).contains("Массаж");
        assertThat(treatmentService.search("Трет", "Массаж", new BigDecimal("2000"), PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Процедуру с не отменёнными записями удалить нельзя; отменённые записи удаляются вместе с ней")
    void delete() {
        Treatment used = newTreatment(30);
        newAppointment(newGuest(), used, TODAY.minusDays(3).atTime(10, 0), AppointmentStatus.SCHEDULED);
        assertThatThrownBy(() -> treatmentService.delete(used.getId())).hasMessageContaining("Нельзя удалить процедуру");

        Treatment cancelled = newTreatment(30);
        newAppointment(newGuest(), cancelled, TODAY.plusDays(3).atTime(10, 0), AppointmentStatus.CANCELLED);
        assertThat(treatmentService.cancelledAppointmentCounts()).containsEntry(cancelled.getId(), 1L);
        assertThat(treatmentService.delete(cancelled.getId())).isEqualTo(1);
        assertThatThrownBy(() -> treatmentService.getById(cancelled.getId())).isInstanceOf(NotFoundException.class);
        assertThat(treatmentService.listAll()).isNotEmpty();
    }
}
