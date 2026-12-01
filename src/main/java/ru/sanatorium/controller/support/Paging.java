package ru.sanatorium.controller.support;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;
import java.util.function.Function;

/**
 * Построение параметров постраничного вывода и сортировки из параметров запроса.
 * Сортировать можно только по разрешённым полям (белый список) - неизвестное поле игнорируется,
 * поэтому подмена параметра sort в адресной строке не вызывает ошибку.
 */
public final class Paging {

    /** Сколько строк показывается на одной странице таблицы. */
    public static final int PAGE_SIZE = 10;

    private Paging() {
    }

    /**
     * @param page       номер страницы из адреса (с нуля; отрицательный считается нулём)
     * @param sort       ключ сортировки из адреса
     * @param dir        направление из адреса: asc или desc
     * @param allowed    соответствие «ключ в URL → свойство сущности»
     * @param defaultKey ключ сортировки по умолчанию
     * @param defaultDir направление по умолчанию ("asc" или "desc")
     * @return страница и сортировка для запроса к базе
     */
    public static Pageable of(int page, String sort, String dir, Map<String, String> allowed,
                              String defaultKey, String defaultDir) {
        boolean known = sort != null && allowed.containsKey(sort);
        String property = allowed.get(known ? sort : defaultKey);
        String direction = known ? dir : (dir != null ? dir : defaultDir);
        Sort.Direction d = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Sort order = Sort.by(d, property);
        if (!"id".equals(property)) {
            order = order.and(Sort.by(Sort.Direction.ASC, "id"));
        }
        return PageRequest.of(Math.max(page, 0), PAGE_SIZE, order);
    }

    /**
     * Выполняет поиск; если номер страницы больше последней (например, page=99999 в адресе),
     * показывается последняя страница, а не «Ничего не найдено».
     *
     * @param pageable запрошенная страница
     * @param query    поиск с этой страницей
     * @param <T>      тип строк таблицы
     * @return найденная страница
     */
    public static <T> Page<T> fetch(Pageable pageable, Function<Pageable, Page<T>> query) {
        Page<T> result = query.apply(pageable);
        if (result.getContent().isEmpty() && pageable.getPageNumber() > 0 && result.getTotalPages() > 0) {
            return query.apply(pageable.withPage(result.getTotalPages() - 1));
        }
        return result;
    }
}
