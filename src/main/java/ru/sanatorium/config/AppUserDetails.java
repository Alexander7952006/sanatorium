package ru.sanatorium.config;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/**
 * Данные вошедшего пользователя в сессии: к логину, паролю и роли добавлен id из базы.
 * По id фильтр UserStateFilter отличает старую сессию удалённого пользователя от нового
 * пользователя, зарегистрированного позже с тем же логином.
 */
public class AppUserDetails extends User {

    private final Long id;

    /**
     * @param id          id пользователя в базе
     * @param username    логин
     * @param password    хеш пароля
     * @param authorities роль пользователя в виде ROLE_GUEST, ROLE_STAFF или ROLE_ADMIN
     */
    public AppUserDetails(Long id, String username, String password,
                          Collection<? extends GrantedAuthority> authorities) {
        super(username, password, authorities);
        this.id = id;
    }

    /** @return id пользователя в базе на момент входа */
    public Long getId() {
        return id;
    }
}
