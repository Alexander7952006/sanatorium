package ru.sanatorium.exception;

/**
 * Нарушение бизнес-правила предметной области
 * (пересечение броней, выезд раньше заезда, двойная запись на процедуры и т.п.).
 * Сообщение показывается пользователю как есть, поэтому пишется по-русски и понятно.
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
