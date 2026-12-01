package ru.sanatorium.service;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import ru.sanatorium.config.AppUserDetails;
import ru.sanatorium.entity.User;
import ru.sanatorium.repository.UserRepository;

import java.util.List;

/**
 * Загрузка пользователя из БД для Spring Security.
 * Роль пользователя превращается в полномочие ROLE_GUEST / ROLE_STAFF / ROLE_ADMIN,
 * id пользователя запоминается в сессии (AppUserDetails).
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    /** @param userRepository откуда загружается пользователь */
    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * @param username логин из формы входа (с учётом регистра)
     * @return данные для проверки пароля и роли
     * @throws UsernameNotFoundException если такого логина нет
     */
    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден: " + username));
        return new AppUserDetails(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
    }
}
