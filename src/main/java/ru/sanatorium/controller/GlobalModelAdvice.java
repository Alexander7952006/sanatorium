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
 * Атрибуты, доступные во всех шаблонах: isStaff (сотрудник или администратор) и isAdmin.
 * Здесь же общая настройка привязки полей форм: цены принимаются только в обычной записи числа,
 * из текстовых значений удаляется символ NUL.
 */
@ControllerAdvice
public class GlobalModelAdvice {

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

    @ModelAttribute("isStaff")
    public boolean isStaff(Authentication auth) {
        return SecurityUtils.isStaff(auth);
    }

    @ModelAttribute("isAdmin")
    public boolean isAdmin(Authentication auth) {
        return SecurityUtils.isAdmin(auth);
    }
}
