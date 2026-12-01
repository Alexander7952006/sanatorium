package ru.sanatorium.controller;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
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
import ru.sanatorium.dto.BookingForm;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStage;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.User;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.service.BookingService;
import ru.sanatorium.service.RoomService;
import ru.sanatorium.service.UserService;
import ru.sanatorium.util.Plural;

import java.time.LocalDate;
import java.util.Map;

/**
 * Брони номеров. Отдыхающий видит и отменяет свои брони;
 * сотрудник видит все, подтверждает, редактирует и удаляет.
 */
@Controller
@RequestMapping("/bookings")
public class BookingController {

    private static final Map<String, String> SORTS = Map.of(
            "id", "id",
            "checkIn", "checkIn",
            "checkOut", "checkOut",
            "status", "status",
            "created", "createdAt",
            "room", "room.number",
            "guest", "user.fullName");

    private final BookingService bookingService;
    private final RoomService roomService;
    private final UserService userService;

    /**
     * @param bookingService брони
     * @param roomService    номера (для выпадающего списка)
     * @param userService    пользователи (текущий пользователь и список гостей)
     */
    public BookingController(BookingService bookingService, RoomService roomService, UserService userService) {
        this.bookingService = bookingService;
        this.roomService = roomService;
        this.userService = userService;
    }

    /** Статусы для формы изменения брони (хранятся в базе). */
    @ModelAttribute("statuses")
    public BookingStatus[] statuses() {
        return BookingStatus.values();
    }

    /** Состояния для фильтра в списке: статусы + «Проживает» и «Завершена». */
    @ModelAttribute("stages")
    public BookingStage[] stages() {
        return BookingStage.values();
    }

    /**
     * Список броней с фильтрами: у отдыхающего - только свои, у сотрудника - все.
     *
     * @return имя шаблона страницы
     */
    @GetMapping
    public String list(@RequestParam(required = false) BookingStage status,
                       @RequestParam(required = false) String guest,
                       @RequestParam(required = false) String room,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) String sort,
                       @RequestParam(required = false) String dir,
                       Authentication auth, Model model) {
        boolean staff = SecurityUtils.isStaff(auth);
        Long ownerId = staff ? null : currentUser(auth).getId();
        Pageable pageable = Paging.of(page, sort, dir, SORTS, "created", "desc");
        Page<Booking> bookings;
        try {
            String guestFilter = staff ? guest : null;
            bookings = Paging.fetch(pageable,
                    p -> bookingService.search(ownerId, status, guestFilter, room, from, to, p));
        } catch (BusinessRuleException e) {
            model.addAttribute("searchError", e.getMessage());
            bookings = Page.empty(pageable);
        }
        model.addAttribute("page", bookings);
        model.addAttribute("status", status);
        model.addAttribute("guest", guest);
        model.addAttribute("room", room);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        return "bookings/list";
    }

    /**
     * Форма новой брони; номер и даты можно передать из каталога номеров.
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/new")
    public String createForm(@RequestParam(required = false) Long roomId,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                             Authentication auth, Model model) {
        BookingForm form = new BookingForm();
        form.setRoomId(roomId);
        form.setCheckIn(from);
        form.setCheckOut(to);
        model.addAttribute("form", form);
        fillFormModel(model, auth, null);
        return "bookings/form";
    }

    /**
     * Оформление брони; при ошибке форма показывается снова с сообщением.
     *
     * @return перенаправление на список или снова форма с ошибками
     */
    @PostMapping
    public String create(@Valid @ModelAttribute("form") BookingForm form, BindingResult result,
                         Authentication auth, Model model, RedirectAttributes ra) {
        boolean staff = SecurityUtils.isStaff(auth);
        if (staff && form.getUserId() == null) {
            result.rejectValue("userId", "required", "Выберите гостя");
        }
        if (result.hasErrors()) {
            fillFormModel(model, auth, null);
            return "bookings/form";
        }
        try {
            Booking b = bookingService.create(form, currentUser(auth), staff);
            ra.addFlashAttribute("successMessage", "Бронь №" + b.getId() + " создана. Номер «"
                    + b.getRoom().getNumber() + "», " + Plural.nights(b.getNights()) + ". Ожидает подтверждения сотрудником.");
            return "redirect:/bookings";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            fillFormModel(model, auth, null);
            return "bookings/form";
        }
    }

    /**
     * Форма изменения брони (сотрудник). Завершённую бронь изменить нельзя - возврат к списку.
     *
     * @return имя шаблона формы или перенаправление на список
     */
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Authentication auth, Model model, RedirectAttributes ra) {
        Booking booking = bookingService.getById(id);
        if (bookingService.isFinished(booking)) {
            ra.addFlashAttribute("errorMessage", "Бронь №" + id + " завершена - изменить её нельзя.");
            return "redirect:/bookings";
        }
        model.addAttribute("form", BookingForm.from(booking));
        fillFormModel(model, auth, id);
        return "bookings/form";
    }

    /**
     * Сохранение изменений брони; в сообщении - сколько записей на процедуры отменено.
     *
     * @return перенаправление на список или снова форма с ошибками
     */
    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") BookingForm form, BindingResult result,
                         Authentication auth, Model model, RedirectAttributes ra) {
        if (result.hasErrors()) {
            fillFormModel(model, auth, id);
            return "bookings/form";
        }
        try {
            BookingService.BookingChange change = bookingService.update(id, form);
            String message = "Бронь №" + id + " сохранена" + cancelledText(change.cancelledAppointments());
            if (change.restored()) {
                message += ". Записи на процедуры, отменённые вместе с бронью, не восстанавливаются - оформите их заново.";
            }
            ra.addFlashAttribute("successMessage", message);
            return "redirect:/bookings";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            fillFormModel(model, auth, id);
            return "bookings/form";
        }
    }

    /**
     * Подтверждение новой брони (сотрудник).
     *
     * @return перенаправление на список с сообщением
     */
    @PostMapping("/{id}/confirm")
    public String confirm(@PathVariable Long id, RedirectAttributes ra) {
        bookingService.confirm(id);
        ra.addFlashAttribute("successMessage", "Бронь №" + id + " подтверждена");
        return "redirect:/bookings";
    }

    /**
     * Отмена брони; в сообщении - сколько записей на процедуры отменено.
     *
     * @return перенаправление на список с сообщением
     */
    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, Authentication auth, RedirectAttributes ra) {
        BookingService.BookingChange change = bookingService.cancel(id, currentUser(auth), SecurityUtils.isStaff(auth));
        ra.addFlashAttribute("successMessage", "Бронь №" + id + " отменена"
                + cancelledText(change.cancelledAppointments()));
        return "redirect:/bookings";
    }

    /**
     * Удаление брони (сотрудник).
     *
     * @return перенаправление на список с сообщением
     */
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        int cancelled = bookingService.delete(id);
        ra.addFlashAttribute("successMessage", "Бронь №" + id + " удалена" + cancelledText(cancelled));
        return "redirect:/bookings";
    }

    /** Данные для формы брони: номера, пределы дат, у сотрудника - список гостей. */
    private void fillFormModel(Model model, Authentication auth, Long bookingId) {
        model.addAttribute("bookingId", bookingId);
        Booking existing = bookingId != null ? bookingService.getById(bookingId) : null;
        // Подтверждённую бронь нельзя вернуть в «Новая» - статус «Новая» в списке не показывается
        model.addAttribute("confirmed", existing != null && existing.getStatus() == BookingStatus.CONFIRMED);
        model.addAttribute("rooms", roomService.listAll());
        // Верхняя граница дат для календаря в браузере (на сервере проверяется отдельно)
        LocalDate maxDate = bookingService.maxBookingDate();
        model.addAttribute("maxCheckOut", maxDate);
        model.addAttribute("maxCheckIn", maxDate.minusDays(1));
        if (SecurityUtils.isStaff(auth)) {
            model.addAttribute("guests", userService.listGuests());
        }
    }

    /** Добавка к сообщению: сколько записей на процедуры отменено вместе с бронью. */
    private static String cancelledText(int count) {
        return count > 0 ? ", отменено записей на процедуры: " + count : "";
    }

    private User currentUser(Authentication auth) {
        return userService.getByUsername(auth.getName());
    }
}
