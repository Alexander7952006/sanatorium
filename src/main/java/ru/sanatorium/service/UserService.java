package ru.sanatorium.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sanatorium.dto.ProfileForm;
import ru.sanatorium.dto.RegistrationForm;
import ru.sanatorium.dto.StaffForm;
import ru.sanatorium.entity.Role;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.exception.NotFoundException;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.repository.BookingRepository;
import ru.sanatorium.repository.UserRepository;
import ru.sanatorium.repository.spec.UserSpecifications;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Регистрация, профиль, поиск пользователей, смена ролей и удаление.
 */
@Service
@Transactional(readOnly = true)
public class UserService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(UserRepository userRepository, BookingRepository bookingRepository,
                       PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public User getById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Пользователь с id=" + id + " не найден"));
    }

    public User getByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("Пользователь «" + username + "» не найден"));
    }

    public Page<User> search(Role role, String q, Pageable pageable) {
        return userRepository.findAll(UserSpecifications.filter(role, q), pageable);
    }

    /**
     * Отдыхающий по id. Используется, когда сотрудник оформляет бронь или запись на гостя:
     * даже при подмене запроса нельзя оформить их на сотрудника или администратора.
     */
    public User getGuestById(Long id) {
        User user = getById(id);
        if (user.getRole() != Role.GUEST) {
            throw new BusinessRuleException("Оформить бронь или запись можно только на отдыхающего. "
                    + "Пользователь «" + user.getUsername() + "» - " + user.getRole().getTitle().toLowerCase() + ".");
        }
        return user;
    }

    /** Пользователь с блокировкой строки - вызывается внутри транзакции оформления записи. */
    @Transactional
    public User lockById(Long id) {
        return userRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Пользователь с id=" + id + " не найден"));
    }

    public List<User> listGuests() {
        return userRepository.findByRoleOrderByFullNameAsc(Role.GUEST);
    }

    /**
     * Регистрация нового отдыхающего - самим гостем на странице регистрации или сотрудником в разделе «Гости».
     * Пароль сохраняется в виде BCrypt-хеша.
     */
    @Transactional
    public User register(RegistrationForm form) {
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new BusinessRuleException("Пароли не совпадают");
        }
        String username = form.getUsername().trim();
        // Повтор логина проверяется по точному совпадению: admin и Admin - разные логины
        if (userRepository.existsByUsername(username)) {
            throw new BusinessRuleException("Пользователь с логином «" + username + "» уже существует");
        }
        User user = new User(username, passwordEncoder.encode(form.getPassword()),
                form.getFullName().trim(), blankToNull(form.getPhone()), Role.GUEST);
        return userRepository.save(user);
    }

    @Transactional
    public User updateProfile(String username, ProfileForm form) {
        User user = getByUsername(username);
        String newPassword = form.getNewPassword();
        if (newPassword != null && !newPassword.isEmpty()) {
            if (form.getCurrentPassword() == null
                    || !passwordEncoder.matches(form.getCurrentPassword(), user.getPasswordHash())) {
                throw new BusinessRuleException("Текущий пароль указан неверно");
            }
            if (!newPassword.equals(form.getConfirmPassword())) {
                throw new BusinessRuleException("Новый пароль и его повтор не совпадают");
            }
            user.setPasswordHash(passwordEncoder.encode(newPassword));
        }
        user.setFullName(form.getFullName().trim());
        user.setPhone(blankToNull(form.getPhone()));
        return userRepository.save(user);
    }

    /**
     * Создание учётной записи персонала администратором (раздел «Пользователи» - «Добавить сотрудника»).
     * Отдыхающие так не создаются - только через регистрацию ({@link #register}).
     */
    @Transactional
    public User createStaff(StaffForm form) {
        if (!form.getRole().isStaff()) {
            throw new BusinessRuleException("Через эту форму можно добавить только сотрудника или администратора");
        }
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new BusinessRuleException("Пароли не совпадают");
        }
        String username = form.getUsername().trim();
        if (userRepository.existsByUsername(username)) {
            throw new BusinessRuleException("Пользователь с логином «" + username + "» уже существует");
        }
        User user = new User(username, passwordEncoder.encode(form.getPassword()),
                form.getFullName().trim(), blankToNull(form.getPhone()), form.getRole());
        return userRepository.save(user);
    }

    /** Совпадает ли пароль с паролем пользователя (для смены пароля в профиле). */
    public boolean passwordMatches(String username, String rawPassword) {
        return rawPassword != null && passwordEncoder.matches(rawPassword, getByUsername(username).getPasswordHash());
    }

    /**
     * Смена роли - доступна только администратору. Свою роль менять нельзя.
     * Роли делятся на две группы: отдыхающие (только через регистрацию, роль не меняется)
     * и персонал (сотрудник и администратор - можно повышать и понижать друг в друга).
     * Переводить отдыхающего в персонал и персонал в отдыхающие нельзя.
     */
    @Transactional
    public User changeRole(Long id, Role newRole, String currentUsername) {
        if (newRole == null) {
            throw new BusinessRuleException("Выберите роль");
        }
        User user = getById(id);
        if (user.getUsername().equals(currentUsername)) {
            throw new BusinessRuleException("Нельзя изменить собственную роль");
        }
        if (user.getRole() == Role.GUEST && newRole != Role.GUEST) {
            throw new BusinessRuleException("Роль отдыхающего изменить нельзя");
        }
        if (user.getRole().isStaff() && !newRole.isStaff()) {
            throw new BusinessRuleException("Сотрудника нельзя перевести в отдыхающие");
        }
        user.setRole(newRole);
        return userRepository.save(user);
    }

    /**
     * Удаление пользователя вместе с его бронями и записями. Себя удалить нельзя.
     * Отдыхающего нельзя удалить, пока у него есть текущая или будущая бронь (не отменённая, выезд сегодня
     * или позже): иначе номер в каталоге стал бы «свободным», хотя гость в нём живёт или собирается жить.
     * Прошлые и отменённые брони и записи удаляются вместе с отдыхающим. Персонала это правило не касается.
     */
    @Transactional
    public void delete(Long id, String currentUsername) {
        User user = getById(id);
        if (user.getUsername().equals(currentUsername)) {
            throw new BusinessRuleException("Нельзя удалить собственную учётную запись");
        }
        if (user.getRole() == Role.GUEST) {
            bookingRepository.findFirstByUserIdAndStatusNotAndCheckOutGreaterThanEqualOrderByCheckInAsc(
                    user.getId(), BookingStatus.CANCELLED, LocalDate.now(clock)).ifPresent(b -> {
                        throw new BusinessRuleException("Нельзя удалить отдыхающего «" + user.getFullName()
                                + "»: у него есть текущая или будущая бронь №" + b.getId() + " ("
                                + b.getCheckIn().format(DATE) + " - " + b.getCheckOut().format(DATE)
                                + "). Сначала отмените брони гостя.");
                    });
        }
        userRepository.delete(user);
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
