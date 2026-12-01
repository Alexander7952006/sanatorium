package ru.sanatorium.controller;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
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
import ru.sanatorium.config.SecurityUtils;
import ru.sanatorium.controller.support.Paging;
import ru.sanatorium.dto.AppointmentForm;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStage;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.service.AppointmentService;
import ru.sanatorium.service.TreatmentService;
import ru.sanatorium.service.UserService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Записи на процедуры. Отдыхающий записывается и отменяет свои записи;
 * сотрудник видит все, редактирует, отменяет и удаляет. «Проведена» ставится сама, когда время процедуры наступило.
 */
@Controller
@RequestMapping("/appointments")
public class AppointmentController {

    private static final Map<String, String> SORTS = Map.of(
            "dateTime", "dateTime",
            "status", "status",
            "created", "createdAt",
            "treatment", "treatment.name",
            "guest", "user.fullName");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final AppointmentService appointmentService;
    private final TreatmentService treatmentService;
    private final UserService userService;

    /**
     * @param appointmentService записи на процедуры
     * @param treatmentService   процедуры (для выпадающих списков)
     * @param userService        пользователи (текущий пользователь и список гостей)
     */
    public AppointmentController(AppointmentService appointmentService, TreatmentService treatmentService,
                                 UserService userService) {
        this.appointmentService = appointmentService;
        this.treatmentService = treatmentService;
        this.userService = userService;
    }

    /** Статусы для формы изменения записи (хранятся в базе). */
    @ModelAttribute("statuses")
    public AppointmentStatus[] statuses() {
        return AppointmentStatus.values();
    }

    /** Состояния для фильтра в списке: «Запланирована», «Проведена», «Отменена». */
    @ModelAttribute("stages")
    public AppointmentStage[] stages() {
        return AppointmentStage.values();
    }

    /**
     * Список записей с фильтрами: у отдыхающего - только свои, у сотрудника - все.
     *
     * @return имя шаблона страницы
     */
    @GetMapping
    public String list(@RequestParam(required = false) AppointmentStage status,
                       @RequestParam(required = false) String guest,
                       @RequestParam(required = false) Long treatmentId,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) String sort,
                       @RequestParam(required = false) String dir,
                       Authentication auth, Model model) {
        boolean staff = SecurityUtils.isStaff(auth);
        Long ownerId = staff ? null : currentUser(auth).getId();
        Pageable pageable = Paging.of(page, sort, dir, SORTS, "dateTime", "desc");
        String guestFilter = staff ? guest : null;
        model.addAttribute("page", Paging.fetch(pageable,
                p -> appointmentService.search(ownerId, status, guestFilter, treatmentId, date, p)));
        model.addAttribute("treatments", treatmentService.listAll());
        model.addAttribute("status", status);
        model.addAttribute("guest", guest);
        model.addAttribute("treatmentId", treatmentId);
        model.addAttribute("date", date);
        return "appointments/list";
    }

    /**
     * Форма новой записи; процедуру можно передать из каталога процедур.
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/new")
    public String createForm(@RequestParam(required = false) Long treatmentId, Authentication auth, Model model) {
        AppointmentForm form = new AppointmentForm();
        form.setTreatmentId(treatmentId);
        model.addAttribute("form", form);
        fillFormModel(model, auth, null);
        return "appointments/form";
    }

    /**
     * Оформление записи; при ошибке форма показывается снова с сообщением.
     *
     * @return перенаправление на список или снова форма с ошибками
     */
    @PostMapping
    public String create(@Valid @ModelAttribute("form") AppointmentForm form, BindingResult result,
                         Authentication auth, Model model, RedirectAttributes ra) {
        boolean staff = SecurityUtils.isStaff(auth);
        if (staff && form.getUserId() == null) {
            result.rejectValue("userId", "required", "Выберите гостя");
        }
        if (result.hasErrors()) {
            fillFormModel(model, auth, null);
            return "appointments/form";
        }
        try {
            Appointment a = appointmentService.create(form, currentUser(auth), staff);
            ra.addFlashAttribute("successMessage", "Запись на «" + a.getTreatment().getName() + "» "
                    + a.getDateTime().format(FMT) + " оформлена");
            return "redirect:/appointments";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            fillFormModel(model, auth, null);
            return "appointments/form";
        }
    }

    /**
     * Форма изменения записи (сотрудник). Прошедшую запись изменить нельзя - возврат к списку.
     *
     * @return имя шаблона формы или перенаправление на список
     */
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Authentication auth, Model model, RedirectAttributes ra) {
        Appointment appointment = appointmentService.getById(id);
        if (appointmentService.isPassed(appointment)) {
            ra.addFlashAttribute("errorMessage", "Запись №" + id + " уже прошла - изменить её нельзя, только отменить.");
            return "redirect:/appointments";
        }
        model.addAttribute("form", AppointmentForm.from(appointment));
        fillFormModel(model, auth, id);
        return "appointments/form";
    }

    /**
     * Сохранение изменений записи; при ошибке форма показывается снова.
     *
     * @return перенаправление на список или снова форма с ошибками
     */
    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") AppointmentForm form,
                         BindingResult result, Authentication auth, Model model, RedirectAttributes ra) {
        if (result.hasErrors()) {
            fillFormModel(model, auth, id);
            return "appointments/form";
        }
        try {
            appointmentService.update(id, form);
            ra.addFlashAttribute("successMessage", "Запись №" + id + " сохранена");
            return "redirect:/appointments";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            fillFormModel(model, auth, id);
            return "appointments/form";
        }
    }

    /**
     * Возврат в «Проведена» прошедшей записи, отменённой по ошибке.
     *
     * @return перенаправление на список с сообщением
     */
    @PostMapping("/{id}/done")
    public String markDone(@PathVariable Long id, RedirectAttributes ra) {
        try {
            appointmentService.markDone(id);
            ra.addFlashAttribute("successMessage", "Запись №" + id + " снова отмечена как проведённая");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/appointments";
    }

    /**
     * Отмена записи: гость - своей и до начала, сотрудник - любой не отменённой.
     *
     * @return перенаправление на список с сообщением
     */
    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        appointmentService.cancel(id, currentUser(auth), SecurityUtils.isStaff(auth));
        ra.addFlashAttribute("successMessage", "Запись №" + id + " отменена");
        return "redirect:/appointments";
    }

    /**
     * Удаление записи (сотрудник).
     *
     * @return перенаправление на список с сообщением
     */
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        appointmentService.delete(id);
        ra.addFlashAttribute("successMessage", "Запись №" + id + " удалена");
        return "redirect:/appointments";
    }

    /** Данные для формы записи: процедуры, предел даты, у сотрудника - список гостей. */
    private void fillFormModel(Model model, Authentication auth, Long appointmentId) {
        model.addAttribute("appointmentId", appointmentId);
        model.addAttribute("treatments", treatmentService.listAll());
        // Верхняя граница даты и времени для поля в браузере (на сервере проверяется отдельно)
        model.addAttribute("maxDateTime", appointmentService.maxAppointmentDate() + "T19:45");
        if (SecurityUtils.isStaff(auth)) {
            model.addAttribute("guests", userService.listGuests());
        }
    }

    private User currentUser(Authentication auth) {
        return userService.getByUsername(auth.getName());
    }
}
