package ru.sanatorium.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithUserDetails;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.entity.Role;
import ru.sanatorium.entity.User;

import org.springframework.web.servlet.support.SessionFlashMapManager;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasToString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Права доступа по ролям, вход и выход, сверка пользователя с базой, устаревшие формы.
 */
class SecurityTest extends IntegrationTest {

    @Test
    @DisplayName("Без входа открыты только вход и регистрация, остальное ведёт на страницу входа")
    void anonymous() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(view().name("auth/login"));
        mvc.perform(get("/register")).andExpect(status().isOk()).andExpect(view().name("auth/register"));
        mvc.perform(get("/logout")).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/")).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/bookings")).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("Вход с верным паролем - на главную, с неверным - ошибка; выход - на страницу входа")
    void loginAndLogout() throws Exception {
        mvc.perform(formLogin("/login").user("admin").password("admin123")).andExpect(redirectedUrl("/"));
        mvc.perform(formLogin("/login").user("admin").password("wrong")).andExpect(redirectedUrl("/login?error"));
        // Логин чувствителен к регистру
        mvc.perform(formLogin("/login").user("ADMIN").password("admin123")).andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/logout").with(csrf()).with(as(userRepository.findByUsername("guest").orElseThrow())))
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    @WithUserDetails("guest")
    @DisplayName("Отдыхающему закрыты страницы сотрудника и администратора")
    void guestRights() throws Exception {
        mvc.perform(get("/login")).andExpect(redirectedUrl("/"));
        mvc.perform(get("/register")).andExpect(redirectedUrl("/"));
        mvc.perform(get("/guests")).andExpect(status().isForbidden());
        mvc.perform(get("/rooms/new")).andExpect(status().isForbidden());
        mvc.perform(get("/treatments/new")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/users")).andExpect(status().isForbidden());
        mvc.perform(get("/stats")).andExpect(status().isForbidden());
        mvc.perform(post("/bookings/1/confirm").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/appointments/1/delete").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/access-denied")).andExpect(status().isForbidden()).andExpect(view().name("error/403"));
    }

    @Test
    @WithUserDetails("staff")
    @DisplayName("Сотруднику закрыты /admin/** и /stats, открыт раздел «Гости»")
    void staffRights() throws Exception {
        mvc.perform(get("/admin/users")).andExpect(status().isForbidden());
        mvc.perform(get("/stats")).andExpect(status().isForbidden());
        mvc.perform(get("/guests")).andExpect(status().isOk());
    }

    @Test
    @WithUserDetails("admin")
    @DisplayName("Администратору открыты все разделы")
    void adminRights() throws Exception {
        mvc.perform(get("/admin/users")).andExpect(status().isOk());
        mvc.perform(get("/stats")).andExpect(status().isOk()).andExpect(view().name("stats"));
        mvc.perform(get("/guests")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Удалённый пользователь и пользователь со сменённой ролью сразу выходят из системы")
    void userStateFilter() throws Exception {
        User guest = newGuest();
        var session = as(guest);
        mvc.perform(get("/").with(session)).andExpect(status().isOk());

        guest.setRole(Role.STAFF);
        mvc.perform(get("/").with(session)).andExpect(redirectedUrl("/login?roleChanged"));

        userRepository.delete(guest);
        mvc.perform(get("/").with(session)).andExpect(redirectedUrl("/login?deleted"));
        // Статические файлы фильтр не проверяет
        mvc.perform(get("/css/missing.css").with(session)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Устаревшая форма (нет CSRF-токена): гость - на вход, вошедший - на главную с сообщением")
    void expiredForm() throws Exception {
        mvc.perform(post("/register")).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(post("/bookings/1/cancel").with(as(userRepository.findByUsername("guest").orElseThrow())))
                .andExpect(redirectedUrl("/"))
                // Сообщение сохраняется в сессии и показывается на главной после перехода
                .andExpect(request().sessionAttribute(SessionFlashMapManager.class.getName() + ".FLASH_MAPS",
                        hasToString(containsString("Страница устарела - повторите действие."))));
    }

    @Test
    @WithUserDetails("staff")
    @DisplayName("Ошибки: нет страницы - 404, неверный параметр - 400, не тот метод - 405")
    void errorPages() throws Exception {
        mvc.perform(get("/no-such-page")).andExpect(status().isNotFound()).andExpect(view().name("error/404"));
        mvc.perform(get("/rooms/999999/edit")).andExpect(status().isNotFound());
        mvc.perform(get("/bookings").param("from", "abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/bookings/1/cancel")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    @WithUserDetails("staff")
    @DisplayName("Нарушение правила при действии - возврат на прежнюю страницу (только путь) с сообщением")
    void businessErrorRedirect() throws Exception {
        User guest = newGuest();
        var booking = newBooking(guest, newRoom("100"), TODAY.plusDays(1), TODAY.plusDays(2),
                ru.sanatorium.entity.BookingStatus.CONFIRMED);
        mvc.perform(post("/bookings/" + booking.getId() + "/confirm").with(csrf())
                        .header("Referer", "http://evil.example.com/bookings?page=2"))
                .andExpect(redirectedUrl("/bookings?page=2"))
                .andExpect(flash().attributeExists("errorMessage"));
        mvc.perform(post("/bookings/" + booking.getId() + "/confirm").with(csrf()).header("Referer", "//evil"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(post("/bookings/" + booking.getId() + "/confirm").with(csrf()))
                .andExpect(redirectedUrl("/"));
        mvc.perform(post("/bookings/" + booking.getId() + "/confirm").with(csrf()).header("Referer", "http://a b"))
                .andExpect(redirectedUrl("/"));
    }
}
