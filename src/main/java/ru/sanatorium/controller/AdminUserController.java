package ru.sanatorium.controller;

import jakarta.validation.Valid;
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
import ru.sanatorium.controller.support.Paging;
import ru.sanatorium.dto.StaffForm;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.entity.Role;
import ru.sanatorium.entity.User;
import ru.sanatorium.service.UserService;

import java.util.Map;

/**
 * Управление пользователями: смена роли и удаление. Раздел доступен только администратору
 * (ограничение задано в SecurityConfig по адресу /admin/**).
 */
@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

    private static final Map<String, String> SORTS = Map.of(
            "id", "id",
            "username", "username",
            "fullName", "fullName",
            "role", "role",
            "created", "createdAt");

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @ModelAttribute("roles")
    public Role[] roles() {
        return Role.values();
    }

    @GetMapping
    public String list(@RequestParam(required = false) Role role,
                       @RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) String sort,
                       @RequestParam(required = false) String dir,
                       Model model) {
        model.addAttribute("page", Paging.fetch(Paging.of(page, sort, dir, SORTS, "id", "asc"),
                p -> userService.search(role, q, p)));
        model.addAttribute("role", role);
        model.addAttribute("q", q);
        return "admin/users";
    }

    /** Роли персонала - для выбора в форме «Добавить сотрудника» и в списке пользователей. */
    @ModelAttribute("staffRoles")
    public Role[] staffRoles() {
        return new Role[]{Role.STAFF, Role.ADMIN};
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("form", new StaffForm());
        return "admin/user-form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") StaffForm form, BindingResult result, RedirectAttributes ra) {
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirmPassword())
                && !result.hasFieldErrors("confirmPassword")) {
            result.rejectValue("confirmPassword", "mismatch", "Пароли не совпадают");
        }
        if (result.hasErrors()) {
            return "admin/user-form";
        }
        try {
            User user = userService.createStaff(form);
            ra.addFlashAttribute("successMessage", "Добавлен пользователь «" + user.getUsername()
                    + "» с ролью «" + user.getRole().getTitle() + "»");
            return "redirect:/admin/users";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            return "admin/user-form";
        }
    }

    @PostMapping("/{id}/role")
    public String changeRole(@PathVariable Long id, @RequestParam Role role, Authentication auth,
                             RedirectAttributes ra) {
        User user = userService.changeRole(id, role, auth.getName());
        ra.addFlashAttribute("successMessage", "Пользователю «" + user.getUsername()
                + "» назначена роль «" + role.getTitle() + "»");
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        userService.delete(id, auth.getName());
        ra.addFlashAttribute("successMessage", "Пользователь удалён вместе с его бронями и записями");
        return "redirect:/admin/users";
    }
}
