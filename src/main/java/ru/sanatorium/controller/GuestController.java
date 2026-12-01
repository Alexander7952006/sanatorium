package ru.sanatorium.controller;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.sanatorium.controller.support.Paging;
import ru.sanatorium.dto.RegistrationForm;
import ru.sanatorium.entity.Role;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.service.UserService;

import java.util.Map;

/**
 * База отдыхающих для сотрудника: поиск по ФИО, логину и телефону, регистрация нового отдыхающего
 * (например, гость пришёл или позвонил, а сам на сайте не зарегистрирован).
 */
@Controller
@RequestMapping("/guests")
public class GuestController {

    private static final Map<String, String> SORTS = Map.of(
            "fullName", "fullName",
            "username", "username",
            "created", "createdAt");

    private final UserService userService;

    /** @param userService поиск и регистрация отдыхающих */
    public GuestController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Список отдыхающих с поиском по ФИО, логину и телефону.
     *
     * @return имя шаблона страницы
     */
    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) String sort,
                       @RequestParam(required = false) String dir,
                       Model model) {
        model.addAttribute("page", Paging.fetch(Paging.of(page, sort, dir, SORTS, "fullName", "asc"),
                p -> userService.search(Role.GUEST, q, p)));
        model.addAttribute("q", q);
        return "guests/list";
    }

    /**
     * Форма регистрации отдыхающего сотрудником - те же поля и правила, что при самостоятельной регистрации.
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("form", new RegistrationForm());
        return "guests/form";
    }

    /**
     * Регистрация отдыхающего сотрудником; после неё - список гостей с сообщением.
     *
     * @return перенаправление на список или снова форма с ошибками
     */
    @PostMapping
    public String create(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult result,
                         RedirectAttributes ra) {
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirmPassword())
                && !result.hasFieldErrors("confirmPassword")) {
            result.rejectValue("confirmPassword", "mismatch", "Пароли не совпадают");
        }
        if (result.hasErrors()) {
            return "guests/form";
        }
        try {
            User guest = userService.register(form);
            ra.addFlashAttribute("successMessage", "Отдыхающий " + guest.getFullName() + " (" + guest.getUsername()
                    + ") зарегистрирован - теперь на него можно оформить бронь.");
            return "redirect:/guests";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            return "guests/form";
        }
    }
}
