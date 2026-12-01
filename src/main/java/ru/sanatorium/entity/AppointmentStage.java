package ru.sanatorium.entity;

import java.time.LocalDateTime;

/**
 * Состояние записи для показа в списках и для фильтра. В базе не хранится: не отменённая запись
 * показывается как «Запланирована», пока время процедуры не наступило, и как «Проведена» - после этого.
 * Если гость не пришёл, сотрудник отменяет запись.
 */
public enum AppointmentStage {
    SCHEDULED("Запланирована", "primary"),
    DONE("Проведена", "success"),
    CANCELLED("Отменена", "secondary");

    private final String title;
    /** CSS-класс цвета бейджа Bootstrap. */
    private final String badge;

    AppointmentStage(String title, String badge) {
        this.title = title;
        this.badge = badge;
    }

    /**
     * Состояние записи на указанный момент.
     *
     * @param status хранимый статус записи
     * @param start  время начала процедуры
     * @param now    текущий момент
     * @return «Отменена» для отменённой, иначе «Запланирована» до начала и «Проведена» с момента начала
     */
    public static AppointmentStage of(AppointmentStatus status, LocalDateTime start, LocalDateTime now) {
        if (status == AppointmentStatus.CANCELLED) {
            return CANCELLED;
        }
        return start.isAfter(now) ? SCHEDULED : DONE;
    }

    public String getTitle() {
        return title;
    }

    public String getBadge() {
        return badge;
    }
}
