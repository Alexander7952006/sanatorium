package ru.sanatorium.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.sanatorium.entity.User;
import ru.sanatorium.repository.UserRepository;

import java.io.IOException;
import java.util.Optional;

/**
 * Сверка вошедшего пользователя с базой при каждом запросе.
 * Роль запоминается в сессии при входе, поэтому без этой проверки смена роли и удаление
 * учётной записи действовали бы только после выхода. Если пользователь удалён (в том числе если
 * под тем же логином уже зарегистрирован другой человек - у него другой id) или его роль изменилась,
 * сессия завершается и он попадает на страницу входа с объяснением.
 */
public class UserStateFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

    /** @param userRepository откуда берётся актуальное состояние пользователя */
    public UserStateFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** Статические файлы (CSS, JS, иконка) не проверяются - для них сверка с базой не нужна. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/webjars/")
                || path.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            Optional<User> user = userRepository.findByUsername(auth.getName());
            String reason = null;
            if (user.isEmpty() || !sameId(auth, user.get())) {
                reason = "deleted";
            } else if (!SecurityUtils.hasRole(auth, user.get().getRole().name())) {
                reason = "roleChanged";
            }
            if (reason != null) {
                logoutHandler.logout(request, response, auth);
                response.sendRedirect(request.getContextPath() + "/login?" + reason);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    /** id из сессии совпадает с id пользователя в базе (другой id - это уже другой человек с тем же логином). */
    private static boolean sameId(Authentication auth, User user) {
        return !(auth.getPrincipal() instanceof AppUserDetails details) || details.getId().equals(user.getId());
    }
}
