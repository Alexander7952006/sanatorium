package ru.sanatorium.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.sanatorium.entity.Role;

/**
 * Данные формы «Добавить сотрудника» (раздел «Пользователи», только администратор).
 * Правила полей те же, что при регистрации; роль - «Сотрудник» или «Администратор».
 */
public class StaffForm {

    @NotBlank(message = "Введите логин")
    @Pattern(regexp = FieldRules.LOGIN_LENGTH, message = FieldRules.LOGIN_LENGTH_MESSAGE)
    @Pattern(regexp = FieldRules.LOGIN_CHARS, message = FieldRules.LOGIN_CHARS_MESSAGE)
    private String username;

    @NotBlank(message = "Введите пароль")
    @Pattern(regexp = FieldRules.PASSWORD_LENGTH, message = FieldRules.PASSWORD_MESSAGE)
    @MaxUtf8Bytes(value = FieldRules.PASSWORD_MAX_BYTES, message = FieldRules.PASSWORD_BYTES_MESSAGE)
    private String password;

    @NotBlank(message = "Повторите пароль")
    private String confirmPassword;

    @NotBlank(message = "Введите ФИО")
    @Size(max = 150, message = "ФИО: не более 150 символов")
    @Pattern(regexp = FieldRules.FULL_NAME, message = FieldRules.FULL_NAME_MESSAGE)
    private String fullName;

    @Pattern(regexp = FieldRules.PHONE, message = FieldRules.PHONE_MESSAGE)
    private String phone;

    /** По умолчанию в форме выбран «Сотрудник». */
    @NotNull(message = "Выберите роль")
    private Role role = Role.STAFF;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}
