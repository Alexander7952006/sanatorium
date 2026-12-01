package ru.sanatorium.entity;

/**
 * Роли пользователей системы.
 */
public enum Role {
    GUEST("Отдыхающий"),
    STAFF("Сотрудник"),
    ADMIN("Администратор");

    private final String title;

    Role(String title) {
        this.title = title;
    }

    /** @return true для персонала: сотрудника и администратора */
    public boolean isStaff() {
        return this == STAFF || this == ADMIN;
    }

    public String getTitle() {
        return title;
    }
}
