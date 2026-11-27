package ru.sanatorium.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.sanatorium.dto.ProfileForm;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.service.UserService;

/**
 * «Мой профиль»: просмотр и изменение личных данных и пароля.
 */
@Controller
@RequestMapping("/profile")
public class ProfileController {

    private final UserService userService;

    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String view(Authentication auth, Model model) {
        model.addAttribute("user", userService.getByUsername(auth.getName()));
        model.addAttribute("form", ProfileForm.from(userService.getByUsername(auth.getName())));
        return "profile";
    }

    @PostMapping
    public String update(@Valid @ModelAttribute("form") ProfileForm form, BindingResult result,
                         Authentication auth, Model model, RedirectAttributes ra) {
        model.addAttribute("user", userService.getByUsername(auth.getName()));
        boolean changesPassword = form.getNewPassword() != null && !form.getNewPassword().isEmpty();
        if (changesPassword && !result.hasFieldErrors("currentPassword")) {
            if (form.getCurrentPassword() == null || form.getCurrentPassword().isEmpty()) {
                result.rejectValue("currentPassword", "required", "Введите текущий пароль, чтобы сменить его");
            } else if (!userService.passwordMatches(auth.getName(), form.getCurrentPassword())) {
                result.rejectValue("currentPassword", "wrong", "Текущий пароль указан неверно");
            }
        }
        if (result.hasErrors()) {
            return "profile";
        }
        try {
            userService.updateProfile(auth.getName(), form);
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            return "profile";
        }
        ra.addFlashAttribute("successMessage", "Профиль сохранён");
        return "redirect:/profile";
    }
}
