package ru.sanatorium.exception;

/**
 * Запрошенный объект не найден в базе данных (показывается страница 404).
 */
public class NotFoundException extends RuntimeException {

    /** @param message текст для пользователя, например «Бронь №5 не найдена» */
    public NotFoundException(String message) {
        super(message);
    }
}
