package ru.sanatorium.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * Вспомогательные проверки ролей текущего пользователя.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static boolean hasRole(Authentication auth, String role) {
        if (auth == null) {
            return false;
        }
        String authority = "ROLE_" + role;
        for (GrantedAuthority a : auth.getAuthorities()) {
            if (authority.equals(a.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    /** Сотрудник или администратор. */
    public static boolean isStaff(Authentication auth) {
        return hasRole(auth, "STAFF") || hasRole(auth, "ADMIN");
    }

    public static boolean isAdmin(Authentication auth) {
        return hasRole(auth, "ADMIN");
    }
}
