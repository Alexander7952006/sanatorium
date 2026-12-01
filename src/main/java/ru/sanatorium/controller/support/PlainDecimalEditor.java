package ru.sanatorium.controller.support;

import java.beans.PropertyEditorSupport;
import java.math.BigDecimal;

/**
 * Преобразование текста из формы в {@code BigDecimal} только для обычной записи числа.
 * Стандартный конвертер принимает и «1e3» (= 1000) - такая запись в цене сбивает с толку,
 * поэтому она отклоняется, и пользователь видит ошибку typeMismatch у поля.
 */
public class PlainDecimalEditor extends PropertyEditorSupport {

    @Override
    public void setAsText(String text) {
        if (text == null || text.isBlank()) {
            setValue(null);
            return;
        }
        String v = text.trim();
        if (!NumberParams.PLAIN_DECIMAL.matcher(v).matches()) {
            throw new IllegalArgumentException("Не число в обычной записи: " + v);
        }
        setValue(new BigDecimal(v.replace(',', '.')));
    }

    @Override
    public String getAsText() {
        Object value = getValue();
        return value == null ? "" : ((BigDecimal) value).toPlainString();
    }
}
