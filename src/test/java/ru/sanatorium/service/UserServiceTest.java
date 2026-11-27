package ru.sanatorium.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.dto.ProfileForm;
import ru.sanatorium.dto.RegistrationForm;
import ru.sanatorium.dto.StaffForm;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Role;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Регистрация, профиль, персонал, смена ролей и удаление пользователей (UserService).
 */
class UserServiceTest extends IntegrationTest {

    @Autowired
    private UserService userService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private RegistrationForm registration(String username, String password, String confirm) {
        RegistrationForm f = new RegistrationForm();
        f.setUsername(username);
        f.setPassword(password);
        f.setConfirmPassword(confirm);
        f.setFullName("  Новиков Пётр  ");
        f.setPhone(" ");
        return f;
    }

    private StaffForm staffForm(String username, Role role) {
        StaffForm f = new StaffForm();
        f.setUsername(username);
        f.setPassword("secret1");
        f.setConfirmPassword("secret1");
        f.setFullName("Сотрудник Новый");
        f.setPhone("+7 900 123-45-67");
        f.setRole(role);
        return f;
    }

    @Test
    @DisplayName("Регистрация: роль «Отдыхающий», пароль хранится хешем, логин с учётом регистра")
    void register() {
        User u = userService.register(registration(" newbie ", "secret1", "secret1"));
        assertThat(u.getUsername()).isEqualTo("newbie");
        assertThat(u.getRole()).isEqualTo(Role.GUEST);
        assertThat(u.getFullName()).isEqualTo("Новиков Пётр");
        assertThat(u.getPhone()).isNull();
        assertThat(passwordEncoder.matches("secret1", u.getPasswordHash())).isTrue();

        assertThatThrownBy(() -> userService.register(registration("newbie", "secret1", "secret1")))
                .hasMessageContaining("уже существует");
        assertThatThrownBy(() -> userService.register(registration("other", "secret1", "secret2")))
                .hasMessageContaining("не совпадают");
        // Admin и admin - разные логины
        assertThat(userService.register(registration("Admin", "secret1", "secret1")).getId()).isNotNull();
    }

    @Test
    @DisplayName("Профиль: смена пароля только с верным текущим паролем и совпадающим повтором")
    void updateProfile() {
        userService.register(registration("profileuser", "oldpass", "oldpass"));
        ProfileForm f = new ProfileForm();
        f.setFullName("Новое Имя");
        f.setPhone("12345");
        f.setNewPassword("newpass");
        f.setConfirmPassword("newpass");

        f.setCurrentPassword("wrong");
        assertThatThrownBy(() -> userService.updateProfile("profileuser", f)).hasMessageContaining("неверно");
        f.setCurrentPassword(null);
        assertThatThrownBy(() -> userService.updateProfile("profileuser", f)).hasMessageContaining("неверно");

        f.setCurrentPassword("oldpass");
        f.setConfirmPassword("other");
        assertThatThrownBy(() -> userService.updateProfile("profileuser", f)).hasMessageContaining("не совпадают");

        f.setConfirmPassword("newpass");
        User saved = userService.updateProfile("profileuser", f);
        assertThat(saved.getFullName()).isEqualTo("Новое Имя");
        assertThat(saved.getPhone()).isEqualTo("12345");
        assertThat(userService.passwordMatches("profileuser", "newpass")).isTrue();
        assertThat(userService.passwordMatches("profileuser", null)).isFalse();

        // Без нового пароля меняются только данные
        ProfileForm onlyName = new ProfileForm();
        onlyName.setFullName("Ещё Имя");
        assertThat(userService.updateProfile("profileuser", onlyName).getFullName()).isEqualTo("Ещё Имя");
    }

    @Test
    @DisplayName("Добавление персонала: только сотрудник или администратор, без повторов логина")
    void createStaff() {
        assertThat(userService.createStaff(staffForm("worker", Role.STAFF)).getRole()).isEqualTo(Role.STAFF);
        assertThatThrownBy(() -> userService.createStaff(staffForm("worker", Role.ADMIN)))
                .hasMessageContaining("уже существует");
        assertThatThrownBy(() -> userService.createStaff(staffForm("guesty", Role.GUEST)))
                .hasMessageContaining("только сотрудника или администратора");
        StaffForm mismatch = staffForm("worker2", Role.STAFF);
        mismatch.setConfirmPassword("other1");
        assertThatThrownBy(() -> userService.createStaff(mismatch)).hasMessageContaining("не совпадают");
    }

    @Test
    @DisplayName("Смена роли: только внутри персонала, не себе")
    void changeRole() {
        User worker = userService.createStaff(staffForm("worker", Role.STAFF));
        User guest = newGuest();

        assertThatThrownBy(() -> userService.changeRole(worker.getId(), null, "admin"))
                .hasMessageContaining("Выберите роль");
        assertThatThrownBy(() -> userService.changeRole(worker.getId(), Role.ADMIN, "worker"))
                .hasMessageContaining("собственную роль");
        assertThatThrownBy(() -> userService.changeRole(guest.getId(), Role.STAFF, "admin"))
                .hasMessageContaining("Роль отдыхающего");
        assertThatThrownBy(() -> userService.changeRole(worker.getId(), Role.GUEST, "admin"))
                .hasMessageContaining("в отдыхающие");
        assertThat(userService.changeRole(worker.getId(), Role.ADMIN, "admin").getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    @DisplayName("Удаление: не себя; гостя - только без текущих и будущих броней")
    void delete() {
        User admin = userService.getByUsername("admin");
        assertThatThrownBy(() -> userService.delete(admin.getId(), "admin"))
                .hasMessageContaining("собственную");

        User guest = newGuest();
        newBooking(guest, newRoom("100"), TODAY.minusDays(1), TODAY.plusDays(2), BookingStatus.CONFIRMED);
        assertThatThrownBy(() -> userService.delete(guest.getId(), "admin"))
                .hasMessageContaining("текущая или будущая бронь");

        User oldGuest = newGuest();
        newBooking(oldGuest, newRoom("100"), TODAY.minusDays(10), TODAY.minusDays(5), BookingStatus.CONFIRMED);
        newAppointment(oldGuest, newTreatment(30), TODAY.minusDays(7).atTime(10, 0), AppointmentStatus.SCHEDULED);
        flushAndClear();
        userService.delete(oldGuest.getId(), "admin");
        assertThat(bookingRepository.findAll()).noneMatch(b -> b.getUser().getId().equals(oldGuest.getId()));
        assertThat(userRepository.findById(oldGuest.getId())).isEmpty();

        User worker = userService.createStaff(staffForm("worker", Role.STAFF));
        userService.delete(worker.getId(), "admin");
        assertThat(userRepository.findById(worker.getId())).isEmpty();
    }

    @Test
    @DisplayName("Поиск и получение пользователей")
    void lookups() {
        assertThatThrownBy(() -> userService.getById(-1L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> userService.getByUsername("nobody")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> userService.lockById(-1L)).isInstanceOf(NotFoundException.class);
        assertThat(userService.getGuestById(userService.getByUsername("guest").getId()).getRole()).isEqualTo(Role.GUEST);
        assertThat(userService.listGuests()).allMatch(u -> u.getRole() == Role.GUEST);
        assertThat(userService.search(Role.GUEST, "guest", PageRequest.of(0, 10)).getContent())
                .extracting(User::getUsername).contains("guest");
        assertThat(userService.search(null, "Иванов", PageRequest.of(0, 10)).getTotalElements()).isPositive();
    }
}
