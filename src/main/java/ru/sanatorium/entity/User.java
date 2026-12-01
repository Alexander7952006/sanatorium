package ru.sanatorium.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Пользователь системы (отдыхающий, сотрудник или администратор).
 * Таблица называется users, так как user - зарезервированное слово PostgreSQL.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Логин - уникален с учётом регистра (admin и Admin - разные логины). */
    @Column(nullable = false, unique = true, length = 50)
    private String username;

    /** Пароль хранится только в виде BCrypt-хеша. */
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role;

    /** Дата регистрации. */
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** 1:N - брони пользователя; удаляются вместе с пользователем. */
    @OneToMany(mappedBy = "user", cascade = CascadeType.REMOVE)
    private List<Booking> bookings = new ArrayList<>();

    /** 1:N - записи на процедуры; удаляются вместе с пользователем. */
    @OneToMany(mappedBy = "user", cascade = CascadeType.REMOVE)
    private List<Appointment> appointments = new ArrayList<>();

    public User() {
    }

    /**
     * @param username     логин
     * @param passwordHash BCrypt-хеш пароля
     * @param fullName     ФИО
     * @param phone        телефон (может быть пустым)
     * @param role         роль
     */
    public User(String username, String passwordHash, String fullName, String phone, Role role) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.phone = phone;
        this.role = role;
    }

    /** Дата регистрации по умолчанию - момент сохранения. */
    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<Booking> getBookings() {
        return bookings;
    }

    public List<Appointment> getAppointments() {
        return appointments;
    }
}
