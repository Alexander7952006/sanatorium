package ru.sanatorium.controller;

import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.sanatorium.dto.RegistrationForm;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.service.UserService;

/**
 * Вход, самостоятельная регистрация отдыхающего и выход.
 */
@Controller
public class AuthController {

    private final UserService userService;

    /** @param userService регистрация пользователя */
    public AuthController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Страница входа; уже вошедший пользователь попадает на главную.
     *
     * @return имя шаблона или перенаправление на главную
     */
    @GetMapping("/login")
    public String login(Authentication auth) {
        if (isLoggedIn(auth)) {
            return "redirect:/";
        }
        return "auth/login";
    }

    /**
     * Страница регистрации; уже вошедший пользователь попадает на главную.
     *
     * @return имя шаблона или перенаправление на главную
     */
    @GetMapping("/register")
    public String registerForm(Authentication auth, Model model) {
        if (isLoggedIn(auth)) {
            return "redirect:/";
        }
        model.addAttribute("form", new RegistrationForm());
        return "auth/register";
    }

    /**
     * Регистрация отдыхающего; после неё - страница входа с сообщением.
     *
     * @return перенаправление на вход или снова форма с ошибками
     */
    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult result,
                           Authentication auth, RedirectAttributes ra) {
        if (isLoggedIn(auth)) {
            return "redirect:/";
        }
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirmPassword())
                && !result.hasFieldErrors("confirmPassword")) {
            result.rejectValue("confirmPassword", "mismatch", "Пароли не совпадают");
        }
        if (result.hasErrors()) {
            return "auth/register";
        }
        try {
            userService.register(form);
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            return "auth/register";
        }
        ra.addFlashAttribute("successMessage", "Регистрация прошла успешно. Войдите с вашим логином и паролем.");
        return "redirect:/login";
    }

    /**
     * Выход выполняется формой (POST /logout с CSRF-токеном). Адрес /logout, открытый вручную,
     * просто ведёт на страницу входа, а не на «404».
     *
     * @return перенаправление на страницу входа
     */
    @GetMapping("/logout")
    public String logoutPage() {
        return "redirect:/login";
    }

    /** Пользователь уже вошёл (не аноним). */
    private static boolean isLoggedIn(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }
}
