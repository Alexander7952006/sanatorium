package ru.sanatorium.entity;

import java.time.LocalDate;

/**
 * Состояние брони для показа в списках и для фильтра. В базе не хранится: считается по статусу
 * брони ({@link BookingStatus}) и датам относительно сегодняшнего дня. Подтверждённая бронь показывается как
 * «Подтверждена» до заезда, «Проживает» - от дня заезда до дня выезда включительно, «Завершена» - после
 * дня выезда. На правила системы это не влияет - только для удобства.
 */
public enum BookingStage {
    NEW("Новая", "warning"),
    CONFIRMED("Подтверждена", "success"),
    LIVING("Проживает", "primary"),
    FINISHED("Завершена", "dark"),
    CANCELLED("Отменена", "secondary");

    private final String title;
    /** CSS-класс цвета бейджа Bootstrap. */
    private final String badge;

    BookingStage(String title, String badge) {
        this.title = title;
        this.badge = badge;
    }

    /**
     * Состояние брони на указанный день.
     *
     * @param status   хранимый статус брони
     * @param checkIn  дата заезда
     * @param checkOut дата выезда
     * @param today    сегодняшний день
     * @return для подтверждённой брони - «Подтверждена», «Проживает» или «Завершена» по датам,
     *         для новой и отменённой - их статус
     */
    public static BookingStage of(BookingStatus status, LocalDate checkIn, LocalDate checkOut, LocalDate today) {
        return switch (status) {
            case NEW -> NEW;
            case CANCELLED -> CANCELLED;
            case CONFIRMED -> {
                if (checkOut.isBefore(today)) {
                    yield FINISHED;
                }
                yield checkIn.isAfter(today) ? CONFIRMED : LIVING;
            }
        };
    }

    public String getTitle() {
        return title;
    }

    public String getBadge() {
        return badge;
    }
}
