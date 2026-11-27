package ru.sanatorium.entity;

/**
 * Категория номера.
 */
public enum RoomCategory {
    STANDARD("Стандарт"),
    SEMI_LUX("Полулюкс"),
    LUX("Люкс");

    private final String title;

    RoomCategory(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
