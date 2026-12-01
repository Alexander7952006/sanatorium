package ru.sanatorium.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import ru.sanatorium.util.Plural;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Номер санатория.
 */
@Entity
@Table(name = "rooms")
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Номер комнаты, например «101» или «2-05». */
    @Column(nullable = false, unique = true, length = 10)
    private String number;

    /** Категория: стандарт, полулюкс, люкс. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RoomCategory category;

    /** Вместимость (мест). */
    @Column(nullable = false)
    private Integer capacity;

    /** Текущая цена за сутки. В уже оформленных бронях хранится своя цена - на момент брони. */
    @Column(name = "price_per_night", nullable = false, precision = 10, scale = 2)
    private BigDecimal pricePerNight;

    @Column(length = 1000)
    private String description;

    /** 1:N - брони номера. */
    @OneToMany(mappedBy = "room")
    private List<Booking> bookings = new ArrayList<>();

    public Room() {
    }

    /**
     * @param number        номер комнаты
     * @param category      категория
     * @param capacity      число мест
     * @param pricePerNight цена за сутки
     * @param description   описание (может быть пустым)
     */
    public Room(String number, RoomCategory category, Integer capacity, BigDecimal pricePerNight, String description) {
        this.number = number;
        this.category = category;
        this.capacity = capacity;
        this.pricePerNight = pricePerNight;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public RoomCategory getCategory() {
        return category;
    }

    public void setCategory(RoomCategory category) {
        this.category = category;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    /** @return вместимость с правильным окончанием: «1 место», «2 места», «5 мест» */
    public String getCapacityText() {
        return capacity == null ? "" : Plural.places(capacity);
    }

    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    public void setPricePerNight(BigDecimal pricePerNight) {
        this.pricePerNight = pricePerNight;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<Booking> getBookings() {
        return bookings;
    }
}
