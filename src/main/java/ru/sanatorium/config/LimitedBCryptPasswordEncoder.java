package ru.sanatorium.config;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

/**
 * BCrypt с защитой от обрезки длинных паролей.
 * BCrypt учитывает только первые 72 байта пароля: без этой проверки пароль из 80 символов
 * пустил бы и при неверном «хвосте». Поэтому пароль длиннее 72 байт в UTF-8 не сохраняется
 * и никогда не считается совпавшим при входе.
 */
public class LimitedBCryptPasswordEncoder implements PasswordEncoder {

    public static final int MAX_BYTES = 72;

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    @Override
    public String encode(CharSequence rawPassword) {
        if (tooLong(rawPassword)) {
            throw new IllegalArgumentException("Пароль длиннее " + MAX_BYTES + " байт");
        }
        return bcrypt.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return !tooLong(rawPassword) && bcrypt.matches(rawPassword, encodedPassword);
    }

    private static boolean tooLong(CharSequence raw) {
        return raw != null && raw.toString().getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
