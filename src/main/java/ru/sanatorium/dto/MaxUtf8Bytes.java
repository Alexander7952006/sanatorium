package ru.sanatorium.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/**
 * Ограничение длины строки в байтах UTF-8.
 * Нужно для паролей: BCrypt учитывает только первые 72 байта, остальное отбрасывает.
 * Латинская буква и цифра - 1 байт, русская буква - 2 байта. Пустая строка и null проходят.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MaxUtf8Bytes.Validator.class)
public @interface MaxUtf8Bytes {

    /** @return сколько байт UTF-8 допускается */
    int value();

    /** @return сообщение при нарушении */
    String message() default "Слишком длинное значение";

    /** @return группы проверки (стандартный параметр Bean Validation) */
    Class<?>[] groups() default {};

    /** @return дополнительные данные (стандартный параметр Bean Validation) */
    Class<? extends Payload>[] payload() default {};

    /** Проверка: длина строки в байтах UTF-8 не больше заданной. */
    class Validator implements ConstraintValidator<MaxUtf8Bytes, String> {

        private int max;

        @Override
        public void initialize(MaxUtf8Bytes annotation) {
            this.max = annotation.value();
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || value.getBytes(StandardCharsets.UTF_8).length <= max;
        }
    }
}
