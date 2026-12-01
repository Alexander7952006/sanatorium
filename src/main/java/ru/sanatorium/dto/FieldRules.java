package ru.sanatorium.dto;

/**
 * Регулярные выражения и сообщения для проверки полей форм (аннотация {@code @Pattern}).
 * Каждое выражение начинается с варианта «пусто или одни пробелы» ({@code ^\s*$|...}): на пустом поле
 * срабатывает только {@code @NotBlank} («Введите ...»), а не сразу несколько сообщений. Длина логина
 * и пароля тоже проверяется через {@code @Pattern} по той же причине ({@code @Size} сработал бы и на пустом поле).
 * Собраны в одном месте, чтобы регистрация, профиль и добавление сотрудника проверялись одинаково.
 */
public final class FieldRules {

    /** ФИО: только буквы (русские и латинские), пробелы, дефис и точка; не менее 2 букв. */
    public static final String FULL_NAME = "^\\s*$|^(?=(?:.*[A-Za-zА-Яа-яЁё]){2})[A-Za-zА-Яа-яЁё .\\-]+$";
    public static final String FULL_NAME_MESSAGE =
            "ФИО: только буквы (русские или латинские), пробелы, дефис и точка; не менее 2 букв";

    /** Телефон (необязательный): 5-20 символов - цифры, +, -, скобки, пробелы; не менее 5 цифр. */
    public static final String PHONE = "^$|^(?=(?:\\D*\\d){5})[0-9+()\\- ]{5,20}$";
    public static final String PHONE_MESSAGE =
            "Телефон: от 5 до 20 символов (цифры, +, -, скобки, пробелы), в нём должно быть не менее 5 цифр";

    /**
     * Номер комнаты: только латинские буквы, цифры и дефис.
     * Русские буквы не допускаются: «А-1» (русская) и «A-1» (латинская) на экране выглядят одинаково.
     */
    public static final String ROOM_NUMBER = "^\\s*$|^\\s*[A-Za-z0-9-]+\\s*$";
    public static final String ROOM_NUMBER_MESSAGE = "Номер комнаты: только латинские буквы, цифры и дефис";

    /** Логин: от 3 до 50 символов - латинские буквы, цифры, точка и _. */
    public static final String LOGIN_LENGTH = "^\\s*$|^.{3,50}$";
    public static final String LOGIN_LENGTH_MESSAGE = "Логин: от 3 до 50 символов";
    public static final String LOGIN_CHARS = "^\\s*$|^[A-Za-z0-9_.]+$";
    public static final String LOGIN_CHARS_MESSAGE = "Логин может содержать только латинские буквы, цифры, точку и _";

    /** Пароль: от 6 до 50 символов и не более 72 байт в UTF-8 (предел BCrypt). */
    public static final String PASSWORD_LENGTH = "^\\s*$|^.{6,50}$";
    public static final String PASSWORD_MESSAGE = "Пароль: от 6 до 50 символов";
    /** Новый пароль в профиле (необязательный): пусто - пароль не меняется; не только из пробелов. */
    public static final String NEW_PASSWORD = "^$|^(?=.*\\S).{6,50}$";
    public static final String NEW_PASSWORD_MESSAGE = "Пароль: от 6 до 50 символов, не только из пробелов";
    /** Предел BCrypt в байтах - проверяется аннотацией {@link MaxUtf8Bytes}. */
    public static final int PASSWORD_MAX_BYTES = 72;
    public static final String PASSWORD_BYTES_MESSAGE =
            "Пароль слишком длинный: русская буква занимает 2 байта, допускается не более 72 байт "
            + "(например, 36 русских букв или 50 латинских)";

    private FieldRules() {
    }
}
