package ru.sanatorium.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.sanatorium.entity.User;

/**
 * Данные формы «Мой профиль». Новый пароль необязателен.
 */
public class ProfileForm {

    @NotBlank(message = "Введите ФИО")
    @Size(max = 150, message = "ФИО: не более 150 символов")
    @Pattern(regexp = FieldRules.FULL_NAME, message = FieldRules.FULL_NAME_MESSAGE)
    private String fullName;

    @Pattern(regexp = FieldRules.PHONE, message = FieldRules.PHONE_MESSAGE)
    private String phone;

    /** Текущий пароль - обязателен, только если меняется пароль. */
    private String currentPassword;

    @Pattern(regexp = FieldRules.NEW_PASSWORD, message = FieldRules.NEW_PASSWORD_MESSAGE)
    @MaxUtf8Bytes(value = FieldRules.PASSWORD_MAX_BYTES, message = FieldRules.PASSWORD_BYTES_MESSAGE)
    private String newPassword;

    /** Повтор нового пароля - сверяется с новым паролем. */
    private String confirmPassword;

    public String getCurrentPassword() {
        return currentPassword;
    }

    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = currentPassword;
    }

    /**
     * @param user текущий пользователь
     * @return форма с его ФИО и телефоном (поля паролей пустые)
     */
    public static ProfileForm from(User user) {
        ProfileForm f = new ProfileForm();
        f.setFullName(user.getFullName());
        f.setPhone(user.getPhone());
        return f;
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

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }
}
