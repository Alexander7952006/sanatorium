package ru.sanatorium.entity;

/**
 * Статус брони номера.
 */
public enum BookingStatus {
    NEW("Новая", "warning"),
    CONFIRMED("Подтверждена", "success"),
    CANCELLED("Отменена", "secondary");

    private final String title;
    /** CSS-класс цвета бейджа Bootstrap. */
    private final String badge;

    BookingStatus(String title, String badge) {
        this.title = title;
        this.badge = badge;
    }

    public String getTitle() {
        return title;
    }

    public String getBadge() {
        return badge;
    }
}
