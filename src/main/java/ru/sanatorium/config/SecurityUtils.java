package ru.sanatorium.config;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * Вспомогательные проверки ролей текущего пользователя.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * @param auth текущий пользователь (может быть null, если никто не вошёл)
     * @param role роль без префикса: GUEST, STAFF или ADMIN
     * @return true, если у пользователя есть эта роль
     */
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

    /**
     * @param auth текущий пользователь
     * @return true для сотрудника и администратора
     */
    public static boolean isStaff(Authentication auth) {
        return hasRole(auth, "STAFF") || hasRole(auth, "ADMIN");
    }

    /**
     * @param auth текущий пользователь
     * @return true только для администратора
     */
    public static boolean isAdmin(Authentication auth) {
        return hasRole(auth, "ADMIN");
    }
}
