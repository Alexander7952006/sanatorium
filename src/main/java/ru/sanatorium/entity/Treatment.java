package ru.sanatorium.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Лечебная процедура.
 */
@Entity
@Table(name = "treatments")
public class Treatment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Название, уникально в каталоге. */
    @Column(nullable = false, unique = true, length = 100)
    private String name;

    /** Тип процедуры: массаж, физиотерапия, водолечение и т.п. */
    @Column(nullable = false, length = 50)
    private String type;

    /** Длительность в минутах. Для новых записей берётся отсюда, у оформленных записей хранится своя. */
    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** Противопоказания - показываются в каталоге процедур. */
    @Column(length = 1000)
    private String contraindications;

    /** 1:N - записи на процедуру. */
    @OneToMany(mappedBy = "treatment")
    private List<Appointment> appointments = new ArrayList<>();

    public Treatment() {
    }

    /**
     * @param name              название
     * @param type              тип процедуры
     * @param durationMinutes   длительность в минутах
     * @param price             цена
     * @param contraindications противопоказания (может быть пустым)
     */
    public Treatment(String name, String type, Integer durationMinutes, BigDecimal price, String contraindications) {
        this.name = name;
        this.type = type;
        this.durationMinutes = durationMinutes;
        this.price = price;
        this.contraindications = contraindications;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getContraindications() {
        return contraindications;
    }

    public void setContraindications(String contraindications) {
        this.contraindications = contraindications;
    }

    public List<Appointment> getAppointments() {
        return appointments;
    }
}
