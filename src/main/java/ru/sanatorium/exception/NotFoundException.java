package ru.sanatorium.exception;

/**
 * Запрошенный объект не найден в базе данных (показывается страница 404).
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
