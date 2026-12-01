package ru.sanatorium.controller;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.sanatorium.controller.support.NumberParams;
import ru.sanatorium.controller.support.Paging;
import ru.sanatorium.dto.TreatmentForm;
import ru.sanatorium.entity.Treatment;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.service.TreatmentService;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Каталог процедур (все роли) и управление процедурами (сотрудник, администратор).
 */
@Controller
@RequestMapping("/treatments")
public class TreatmentController {

    private static final Map<String, String> SORTS = Map.of(
            "name", "name",
            "type", "type",
            "duration", "durationMinutes",
            "price", "price");

    private final TreatmentService treatmentService;

    /** @param treatmentService процедуры */
    public TreatmentController(TreatmentService treatmentService) {
        this.treatmentService = treatmentService;
    }

    /**
     * Каталог процедур с фильтрами по названию, типу и цене.
     *
     * @return имя шаблона страницы
     */
    @GetMapping
    public String list(@RequestParam(required = false) String name,
                       @RequestParam(required = false) String type,
                       @RequestParam(required = false) String maxPrice,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) String sort,
                       @RequestParam(required = false) String dir,
                       Model model) {
        Pageable pageable = Paging.of(page, sort, dir, SORTS, "name", "asc");
        Page<Treatment> treatments;
        try {
            BigDecimal max = NumberParams.decimal(maxPrice, "Цена до");
            treatments = Paging.fetch(pageable, p -> treatmentService.search(name, type, max, p));
        } catch (BusinessRuleException e) {
            model.addAttribute("searchError", e.getMessage());
            treatments = Page.empty(pageable);
        }
        model.addAttribute("page", treatments);
        model.addAttribute("cancelledAppointments", treatmentService.cancelledAppointmentCounts());
        model.addAttribute("types", treatmentService.listTypes());
        model.addAttribute("name", name);
        model.addAttribute("type", type);
        model.addAttribute("maxPrice", maxPrice);
        return "treatments/list";
    }

    /**
     * Форма добавления процедуры (сотрудник).
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("form", new TreatmentForm());
        model.addAttribute("treatmentId", null);
        return "treatments/form";
    }

    /**
     * Сохранение новой процедуры.
     *
     * @return перенаправление на каталог или снова форма с ошибками
     */
    @PostMapping
    public String create(@Valid @ModelAttribute("form") TreatmentForm form, BindingResult result,
                         Model model, RedirectAttributes ra) {
        model.addAttribute("treatmentId", null);
        if (result.hasErrors()) {
            return "treatments/form";
        }
        try {
            Treatment t = treatmentService.create(form);
            ra.addFlashAttribute("successMessage", "Процедура «" + t.getName() + "» добавлена");
            return "redirect:/treatments";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            return "treatments/form";
        }
    }

    /**
     * Форма изменения процедуры (сотрудник).
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", TreatmentForm.from(treatmentService.getById(id)));
        model.addAttribute("treatmentId", id);
        return "treatments/form";
    }

    /**
     * Сохранение изменений процедуры.
     *
     * @return перенаправление на каталог или снова форма с ошибками
     */
    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") TreatmentForm form,
                         BindingResult result, Model model, RedirectAttributes ra) {
        model.addAttribute("treatmentId", id);
        if (result.hasErrors()) {
            return "treatments/form";
        }
        try {
            Treatment t = treatmentService.update(id, form);
            ra.addFlashAttribute("successMessage", "Процедура «" + t.getName() + "» сохранена");
            return "redirect:/treatments";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            return "treatments/form";
        }
    }

    /**
     * Удаление процедуры вместе с её отменёнными записями.
     *
     * @return перенаправление на каталог с сообщением
     */
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        String name = treatmentService.getById(id).getName();
        int removed = treatmentService.delete(id);
        ra.addFlashAttribute("successMessage", "Процедура «" + name + "» удалена"
                + (removed > 0 ? ", удалено отменённых записей: " + removed : ""));
        return "redirect:/treatments";
    }
}
