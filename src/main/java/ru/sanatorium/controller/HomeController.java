package ru.sanatorium.controller;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import ru.sanatorium.config.SecurityUtils;
import ru.sanatorium.entity.BookingStage;
import ru.sanatorium.entity.User;
import ru.sanatorium.service.AppointmentService;
import ru.sanatorium.service.BookingService;
import ru.sanatorium.service.UserService;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Главная страница, «Об авторе» и страница «Доступ запрещён».
 */
@Controller
public class HomeController {

    private final UserService userService;
    private final BookingService bookingService;
    private final AppointmentService appointmentService;
    private final Clock clock;

    /**
     * @param userService        текущий пользователь
     * @param bookingService     брони для главной страницы
     * @param appointmentService записи для главной страницы
     * @param clock              текущее время
     */
    public HomeController(UserService userService, BookingService bookingService,
                          AppointmentService appointmentService, Clock clock) {
        this.userService = userService;
        this.bookingService = bookingService;
        this.appointmentService = appointmentService;
        this.clock = clock;
    }

    /**
     * Главная: у сотрудника - новые брони и процедуры на сегодня, у отдыхающего - свои брони и ближайшие процедуры.
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/")
    public String index(Authentication auth, Model model) {
        User user = userService.getByUsername(auth.getName());
        model.addAttribute("user", user);
        LocalDate today = LocalDate.now(clock);
        if (SecurityUtils.isStaff(auth)) {
            model.addAttribute("newBookings", bookingService.search(null, BookingStage.NEW, null, null, null, null,
                    PageRequest.of(0, 5, Sort.by("checkIn"))));
            model.addAttribute("todayAppointments", appointmentService.notCancelledOn(today,
                    PageRequest.of(0, 5, Sort.by("dateTime"))));
        } else {
            model.addAttribute("myBookings", bookingService.currentAndUpcomingFor(user.getId(),
                    PageRequest.of(0, 5, Sort.by("checkIn"))));
            model.addAttribute("myAppointments", appointmentService.upcomingFor(user.getId(),
                    PageRequest.of(0, 5, Sort.by("dateTime"))));
        }
        return "index";
    }

    /**
     * Страница «Об авторе».
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/about")
    public String about() {
        return "about";
    }

    /**
     * Сюда Spring Security перенаправляет при нехватке прав (обрабатываются все HTTP-методы).
     *
     * @return страница 403
     */
    @RequestMapping("/access-denied")
    public String accessDenied(HttpServletResponse response, Model model) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        model.addAttribute("status", 403);
        model.addAttribute("message", "У вас нет прав для просмотра этой страницы.");
        return "error/403";
    }
}
