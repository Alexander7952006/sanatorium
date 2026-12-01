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

    /** Сколько байт пароля учитывает BCrypt. */
    public static final int MAX_BYTES = 72;

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    /**
     * Хеш пароля BCrypt.
     *
     * @param rawPassword пароль в открытом виде
     * @return хеш для хранения в базе
     * @throws IllegalArgumentException если пароль длиннее 72 байт (обычно до этого не доходит: формы проверяют длину сами)
     */
    @Override
    public String encode(CharSequence rawPassword) {
        if (tooLong(rawPassword)) {
            throw new IllegalArgumentException("Пароль длиннее " + MAX_BYTES + " байт");
        }
        return bcrypt.encode(rawPassword);
    }

    /**
     * Проверка пароля при входе. Пароль длиннее 72 байт никогда не совпадает.
     *
     * @param rawPassword     введённый пароль
     * @param encodedPassword хеш из базы
     * @return true, если пароль верный
     */
    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return !tooLong(rawPassword) && bcrypt.matches(rawPassword, encodedPassword);
    }

    private static boolean tooLong(CharSequence raw) {
        return raw != null && raw.toString().getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
