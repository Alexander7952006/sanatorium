package ru.sanatorium.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Запись отдыхающего на лечебную процедуру.
 */
@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** N:1 - кто записан. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** N:1 - на какую процедуру. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "treatment_id", nullable = false)
    private Treatment treatment;

    /** Дата и время начала процедуры. */
    @Column(name = "date_time", nullable = false)
    private LocalDateTime dateTime;

    /**
     * Длительность процедуры в минутах на момент записи. Хранится в самой записи,
     * чтобы смена длительности процедуры не меняла время уже проведённых записей.
     */
    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    /** Хранимый статус: «Запланирована» или «Отменена». «Проведена» считается по времени - {@link #stageAt}. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AppointmentStatus status;

    /** Когда оформлена запись - нужно для статистики времени ожидания процедуры. */
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public Appointment() {
    }

    /** Значения по умолчанию перед первым сохранением. */
    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = AppointmentStatus.SCHEDULED;
        }
    }

    /**
     * Состояние записи для показа: «Запланирована», «Проведена» или «Отменена».
     *
     * @param now текущий момент
     * @return состояние на этот момент (см. {@link AppointmentStage})
     */
    public AppointmentStage stageAt(LocalDateTime now) {
        return AppointmentStage.of(status, dateTime, now);
    }

    /** @return время окончания процедуры: начало + длительность, сохранённая в записи */
    public LocalDateTime getEndTime() {
        if (dateTime == null || durationMinutes == null) {
            return dateTime;
        }
        return dateTime.plusMinutes(durationMinutes);
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Treatment getTreatment() {
        return treatment;
    }

    public void setTreatment(Treatment treatment) {
        this.treatment = treatment;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
