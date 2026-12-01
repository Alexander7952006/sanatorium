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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Бронь номера отдыхающим.
 */
@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** N:1 - кто бронирует. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** N:1 - какой номер. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    /** Дата заезда - первая ночь проживания. */
    @Column(name = "check_in", nullable = false)
    private LocalDate checkIn;

    /** Дата выезда - в эту ночь гость уже не живёт, номер можно бронировать с этого дня. */
    @Column(name = "check_out", nullable = false)
    private LocalDate checkOut;

    /** Хранимый статус: «Новая», «Подтверждена» или «Отменена». «Проживает» и «Завершена» - {@link #stageOn}. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private BookingStatus status;

    /** Когда оформлена бронь. */
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /**
     * Цена номера за сутки на момент брони. Хранится в самой брони, чтобы смена цены номера
     * не меняла задним числом суммы уже оформленных броней.
     */
    @Column(name = "price_per_night", nullable = false, precision = 10, scale = 2)
    private BigDecimal pricePerNight;

    /** Момент подтверждения сотрудником - нужен для статистики времени ожидания. */
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    public Booking() {
    }

    /** Значения по умолчанию перед первым сохранением. */
    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = BookingStatus.NEW;
        }
    }

    /**
     * Состояние брони для показа: «Подтверждена», «Проживает», «Завершена» и т.д.
     *
     * @param today сегодняшний день
     * @return состояние на этот день (см. {@link BookingStage})
     */
    public BookingStage stageOn(LocalDate today) {
        return BookingStage.of(status, checkIn, checkOut, today);
    }

    /** @return количество ночей проживания (разница между выездом и заездом) */
    public long getNights() {
        if (checkIn == null || checkOut == null) {
            return 0;
        }
        return ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    /** @return полная стоимость проживания: цена за сутки на момент брони × число ночей */
    public BigDecimal getTotalPrice() {
        if (pricePerNight == null) {
            return BigDecimal.ZERO;
        }
        return pricePerNight.multiply(BigDecimal.valueOf(getNights()));
    }

    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    public void setPricePerNight(BigDecimal pricePerNight) {
        this.pricePerNight = pricePerNight;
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

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public void setCheckIn(LocalDate checkIn) {
        this.checkIn = checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public void setCheckOut(LocalDate checkOut) {
        this.checkOut = checkOut;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(LocalDateTime confirmedAt) {
        this.confirmedAt = confirmedAt;
    }
}
