package ru.sanatorium.controller.support;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Помощник для шаблонов (вызывается как {@code ${@urls.sort('price')}}): строит ссылки сортировки
 * и пагинации, сохраняя текущие параметры поиска в адресе.
 */
@Component("urls")
public class UrlHelper {

    /**
     * @param page номер страницы (с нуля)
     * @return адрес текущей страницы с этим номером и прежними параметрами поиска
     */
    public String page(int page) {
        return build(current().replaceQueryParam("page", page));
    }

    /**
     * Ссылка сортировки по полю: повторное нажатие меняет направление, страница сбрасывается на первую.
     *
     * @param field ключ сортировки
     * @return адрес с параметрами sort и dir
     */
    public String sort(String field) {
        HttpServletRequest req = request();
        boolean sameAsc = field.equals(req.getParameter("sort")) && "asc".equalsIgnoreCase(req.getParameter("dir"));
        return build(current()
                .replaceQueryParam("sort", field)
                .replaceQueryParam("dir", sameAsc ? "desc" : "asc")
                .replaceQueryParam("page"));
    }

    /**
     * @param field ключ сортировки столбца
     * @return стрелка ▲ или ▼, если сейчас сортировка по этому столбцу, иначе пустая строка
     */
    public String sortIcon(String field) {
        HttpServletRequest req = request();
        if (!field.equals(req.getParameter("sort"))) {
            return "";
        }
        return "desc".equalsIgnoreCase(req.getParameter("dir")) ? " ▼" : " ▲";
    }

    private static UriComponentsBuilder current() {
        HttpServletRequest req = request();
        return UriComponentsBuilder.fromPath(req.getRequestURI()).query(req.getQueryString());
    }

    private static String build(UriComponentsBuilder b) {
        try {
            // Параметры из адресной строки уже закодированы - повторно не кодируем
            return b.build(true).toUriString();
        } catch (IllegalArgumentException e) {
            return b.build().encode().toUriString();
        }
    }

    private static HttpServletRequest request() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
    }
}
