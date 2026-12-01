package ru.sanatorium.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import ru.sanatorium.config.SecurityUtils;
import ru.sanatorium.controller.support.PlainDecimalEditor;

import java.beans.PropertyEditorSupport;
import java.math.BigDecimal;

/**
 * Атрибуты, доступные во всех шаблонах: {@code isStaff} (сотрудник или администратор) и {@code isAdmin}.
 * Здесь же общая настройка привязки полей форм: цены принимаются только в обычной записи числа,
 * из текстовых значений удаляется символ NUL.
 */
@ControllerAdvice
public class GlobalModelAdvice {

    /**
     * Общая настройка привязки полей форм ко всем контроллерам.
     *
     * @param binder привязка данных запроса к объектам
     */
    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(BigDecimal.class, new PlainDecimalEditor());
        // Символ NUL (\u0000) из подделанного запроса PostgreSQL не принимает - убираем его из всех строк
        binder.registerCustomEditor(String.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                setValue(text == null ? null : text.replace("\u0000", ""));
            }
        });
    }

    /**
     * @param auth текущий пользователь
     * @return true для сотрудника и администратора - шаблоны показывают кнопки персонала
     */
    @ModelAttribute("isStaff")
    public boolean isStaff(Authentication auth) {
        return SecurityUtils.isStaff(auth);
    }

    /**
     * @param auth текущий пользователь
     * @return true для администратора - шаблоны показывают разделы «Пользователи» и «Статистика»
     */
    @ModelAttribute("isAdmin")
    public boolean isAdmin(Authentication auth) {
        return SecurityUtils.isAdmin(auth);
    }
}
