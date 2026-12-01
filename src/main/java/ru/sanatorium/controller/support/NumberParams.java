package ru.sanatorium.controller.support;

import ru.sanatorium.exception.BusinessRuleException;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Разбор числовых полей фильтров поиска.
 * Принимается только обычная запись числа (3500, 3500.50, 3500,50): запись вида 1e3 отклоняется.
 * Отрицательные значения в фильтрах не имеют смысла - показывается понятная ошибка.
 */
public final class NumberParams {

    /** Обычная запись десятичного числа: цифры, необязательный знак минус, дробная часть через точку или запятую. */
    public static final Pattern PLAIN_DECIMAL = Pattern.compile("^-?\\d{1,12}([.,]\\d{1,2})?$");
    private static final Pattern PLAIN_INTEGER = Pattern.compile("^-?\\d{1,9}$");

    private NumberParams() {
    }

    /**
     * @param value текст из поля фильтра
     * @param field название поля для сообщения об ошибке
     * @return неотрицательное число или null, если поле пустое
     * @throws ru.sanatorium.exception.BusinessRuleException если это не число или число отрицательное
     */
    public static BigDecimal decimal(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim();
        if (!PLAIN_DECIMAL.matcher(v).matches()) {
            throw new BusinessRuleException("Поле «" + field + "»: введите число, например 3500 или 3500.50");
        }
        BigDecimal number = new BigDecimal(v.replace(',', '.'));
        checkNotNegative(number.signum(), field);
        return number;
    }

    /**
     * @param value текст из поля фильтра
     * @param field название поля для сообщения об ошибке
     * @return неотрицательное целое число или null, если поле пустое
     * @throws ru.sanatorium.exception.BusinessRuleException если это не целое число или число отрицательное
     */
    public static Integer integer(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim();
        if (!PLAIN_INTEGER.matcher(v).matches()) {
            throw new BusinessRuleException("Поле «" + field + "»: введите целое число");
        }
        int number = Integer.parseInt(v);
        checkNotNegative(Integer.signum(number), field);
        return number;
    }

    private static void checkNotNegative(int signum, String field) {
        if (signum < 0) {
            throw new BusinessRuleException("Поле «" + field + "» не может быть отрицательным");
        }
    }
}
