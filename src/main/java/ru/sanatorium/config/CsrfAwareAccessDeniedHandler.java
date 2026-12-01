package ru.sanatorium.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.SessionFlashMapManager;

import java.io.IOException;

/**
 * Обработка отказа в доступе.
 * Если форма была открыта давно (например, страница входа висела во вкладке, а сессия истекла),
 * её CSRF-токен устаревает и Spring Security отклоняет отправку. Вместо страницы «403 Доступ запрещён»
 * гость (не вошедший) возвращается на страницу входа с сообщением «Страница устарела, войдите ещё раз»,
 * а вошедший пользователь - на главную с сообщением «Страница устарела - повторите действие».
 * Остальные случаи (не хватает прав роли) - обычная страница 403.
 */
public class CsrfAwareAccessDeniedHandler implements AccessDeniedHandler {

    private final AccessDeniedHandlerImpl defaultHandler = new AccessDeniedHandlerImpl();
    private final SessionFlashMapManager flashMapManager = new SessionFlashMapManager();

    /** @param errorPage адрес страницы «Доступ запрещён» для случаев, когда не хватает прав роли */
    public CsrfAwareAccessDeniedHandler(String errorPage) {
        defaultHandler.setErrorPage(errorPage);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException ex) throws IOException, ServletException {
        if (ex instanceof CsrfException && !response.isCommitted()) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                // Вошедший пользователь отправил давно открытую форму - на главную с сообщением
                FlashMap flash = new FlashMap();
                flash.put("errorMessage", "Страница устарела - повторите действие.");
                flash.setTargetRequestPath(request.getContextPath() + "/");
                flashMapManager.saveOutputFlashMap(flash, request, response);
                response.sendRedirect(request.getContextPath() + "/");
            } else {
                response.sendRedirect(request.getContextPath() + "/login?expired");
            }
            return;
        }
        defaultHandler.handle(request, response, ex);
    }
}
