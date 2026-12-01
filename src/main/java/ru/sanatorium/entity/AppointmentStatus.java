package ru.sanatorium.entity;

/**
 * Статус записи на процедуру (хранится в базе). «Проведена» отдельно не хранится:
 * не отменённая запись, время которой наступило, считается проведённой (см. {@link AppointmentStage}).
 */
public enum AppointmentStatus {
    SCHEDULED("Запланирована", "primary"),
    CANCELLED("Отменена", "secondary");

    private final String title;
    /** CSS-класс цвета бейджа Bootstrap. */
    private final String badge;

    AppointmentStatus(String title, String badge) {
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
