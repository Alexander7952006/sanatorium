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

    public AppUserDetails(Long id, String username, String password,
                          Collection<? extends GrantedAuthority> authorities) {
        super(username, password, authorities);
        this.id = id;
    }

    public Long getId() {
        return id;
    }
}
