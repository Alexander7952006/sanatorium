package ru.sanatorium.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.net.URI;

/**
 * Централизованная обработка ошибок: любое исключение превращается в понятное сообщение
 * или страницу ошибки, приложение не завершается аварийно.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Нарушение бизнес-правила при действии (подтвердить, отменить, удалить): возврат на ту же страницу
     * с уведомлением.
     *
     * @param ex      нарушенное правило с текстом для пользователя
     * @param request запрос - из него берётся адрес возврата
     * @return перенаправление назад
     */
    @ExceptionHandler(BusinessRuleException.class)
    public String handleBusiness(BusinessRuleException ex, HttpServletRequest request) {
        RequestContextUtils.getOutputFlashMap(request).put("errorMessage", ex.getMessage());
        return "redirect:" + safeBackUrl(request);
    }

    /**
     * Объект не найден (например, бронь по неверному номеру).
     *
     * @param ex исключение с текстом для пользователя
     * @return страница 404
     */
    @ExceptionHandler(NotFoundException.class)
    public ModelAndView handleNotFound(NotFoundException ex) {
        return page("error/404", HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * Несуществующий адрес.
     *
     * @param ex исключение Spring
     * @return страница 404
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ModelAndView handleNoResource(NoResourceFoundException ex) {
        return page("error/404", HttpStatus.NOT_FOUND, "Страница не найдена. Проверьте адрес или вернитесь на главную.");
    }

    /**
     * Действие с чужими данными, например отмена чужой брони.
     *
     * @param ex исключение безопасности
     * @return страница 403
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleAccessDenied(AccessDeniedException ex) {
        return page("error/403", HttpStatus.FORBIDDEN, "У вас нет прав на это действие.");
    }

    /**
     * Неверные параметры в адресе: буквы вместо числа, неправильная дата, нет обязательного параметра.
     *
     * @param ex исключение Spring
     * @return страница ошибки 400
     */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ModelAndView handleBadRequest(Exception ex) {
        return page("error/error", HttpStatus.BAD_REQUEST,
                "Некорректные параметры запроса. Проверьте введённые значения (например, числа и даты).");
    }

    /**
     * Неподходящий тип запроса, например открытие адреса действия вручную вместо нажатия кнопки.
     *
     * @param ex исключение Spring
     * @return страница ошибки 405
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ModelAndView handleMethod(HttpRequestMethodNotSupportedException ex) {
        return page("error/error", HttpStatus.METHOD_NOT_ALLOWED,
                "Это действие нельзя выполнить таким способом. Воспользуйтесь кнопками в интерфейсе.");
    }

    /**
     * Нарушение ограничений базы (повтор уникального значения, ссылка на удаляемую строку),
     * которое не перехватили проверки в сервисах.
     *
     * @param ex исключение базы данных
     * @return страница ошибки 409
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ModelAndView handleIntegrity(DataIntegrityViolationException ex) {
        log.warn("Нарушение целостности данных: {}", ex.getMostSpecificCause().getMessage());
        return page("error/error", HttpStatus.CONFLICT,
                "Операция нарушает целостность данных (например, запись уже существует или на неё есть ссылки).");
    }

    /**
     * Любая непредвиденная ошибка - страница 500 вместо аварийного завершения. Подробности пишутся в лог.
     *
     * @param ex исключение
     * @return страница 500
     */
    @ExceptionHandler(Exception.class)
    public ModelAndView handleAny(Exception ex) {
        log.error("Непредвиденная ошибка", ex);
        return page("error/500", HttpStatus.INTERNAL_SERVER_ERROR,
                "Внутренняя ошибка сервера. Попробуйте повторить действие позже.");
    }

    /** Страница ошибки с кодом ответа и сообщением для пользователя. */
    private static ModelAndView page(String view, HttpStatus status, String message) {
        ModelAndView mav = new ModelAndView(view);
        mav.setStatus(status);
        mav.addObject("status", status.value());
        mav.addObject("message", message);
        return mav;
    }

    /** Адрес возврата берётся из Referer, но только путь - чтобы нельзя было увести на чужой сайт. */
    static String safeBackUrl(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null || referer.isBlank()) {
            return "/";
        }
        try {
            URI uri = URI.create(referer);
            String path = uri.getRawPath();
            if (path == null || path.isEmpty() || !path.startsWith("/") || path.startsWith("//")) {
                return "/";
            }
            return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
        } catch (IllegalArgumentException e) {
            return "/";
        }
    }
}
