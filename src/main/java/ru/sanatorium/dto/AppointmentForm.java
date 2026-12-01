package ru.sanatorium.dto;

import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStatus;

import java.time.LocalDateTime;

/**
 * Данные формы записи на процедуру. Гостя ({@code userId}) и статус ({@code status}) выбирает только сотрудник,
 * отдыхающий записывается на себя.
 */
public class AppointmentForm {

    /** Гость, которого записывает сотрудник. */
    private Long userId;

    @NotNull(message = "Выберите процедуру")
    private Long treatmentId;

    /** Формат совпадает с полем input type="datetime-local". */
    @NotNull(message = "Укажите дату и время")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime dateTime;

    /** Статус - только в форме «Изменить» у сотрудника. */
    private AppointmentStatus status;

    /**
     * @param a запись из базы
     * @return форма, заполненная данными записи (для страницы «Изменить»)
     */
    public static AppointmentForm from(Appointment a) {
        AppointmentForm f = new AppointmentForm();
        f.setUserId(a.getUser().getId());
        f.setTreatmentId(a.getTreatment().getId());
        f.setDateTime(a.getDateTime());
        f.setStatus(a.getStatus());
        return f;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getTreatmentId() {
        return treatmentId;
    }

    public void setTreatmentId(Long treatmentId) {
        this.treatmentId = treatmentId;
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public void setDateTime(LocalDateTime dateTime) {
        this.dateTime = dateTime;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }
}
