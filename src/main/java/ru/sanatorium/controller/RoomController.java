package ru.sanatorium.controller;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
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
import ru.sanatorium.dto.RoomForm;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.RoomCategory;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.service.RoomService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Каталог номеров (все роли) и управление номерами (сотрудник, администратор).
 */
@Controller
@RequestMapping("/rooms")
public class RoomController {

    private static final Map<String, String> SORTS = Map.of(
            "number", "number",
            "category", "category",
            "capacity", "capacity",
            "price", "pricePerNight");

    private final RoomService roomService;

    /** @param roomService номера */
    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    /** @return категории номеров - для фильтра и формы */
    @ModelAttribute("categories")
    public RoomCategory[] categories() {
        return RoomCategory.values();
    }

    /**
     * Каталог номеров с фильтрами по номеру, категории, цене, вместимости и свободным датам.
     *
     * @return имя шаблона страницы
     */
    @GetMapping
    public String list(@RequestParam(required = false) String number,
                       @RequestParam(required = false) RoomCategory category,
                       @RequestParam(required = false) String minPrice,
                       @RequestParam(required = false) String maxPrice,
                       @RequestParam(required = false) String minCapacity,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) String sort,
                       @RequestParam(required = false) String dir,
                       Model model) {
        Pageable pageable = Paging.of(page, sort, dir, SORTS, "number", "asc");
        Page<Room> rooms;
        try {
            BigDecimal min = NumberParams.decimal(minPrice, "Цена от");
            BigDecimal max = NumberParams.decimal(maxPrice, "Цена до");
            Integer capacity = NumberParams.integer(minCapacity, "Мест от");
            rooms = Paging.fetch(pageable, p -> roomService.search(number, category, min, max, capacity, from, to, p));
        } catch (BusinessRuleException e) {
            model.addAttribute("searchError", e.getMessage());
            rooms = Page.empty(pageable);
        }
        model.addAttribute("page", rooms);
        model.addAttribute("cancelledBookings", roomService.cancelledBookingCounts());
        model.addAttribute("number", number);
        model.addAttribute("category", category);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("minCapacity", minCapacity);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        return "rooms/list";
    }

    /**
     * Форма добавления номера (сотрудник).
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("form", new RoomForm());
        model.addAttribute("roomId", null);
        return "rooms/form";
    }

    /**
     * Сохранение нового номера.
     *
     * @return перенаправление на каталог или снова форма с ошибками
     */
    @PostMapping
    public String create(@Valid @ModelAttribute("form") RoomForm form, BindingResult result,
                         Model model, RedirectAttributes ra) {
        if (result.hasErrors()) {
            model.addAttribute("roomId", null);
            return "rooms/form";
        }
        try {
            Room room = roomService.create(form);
            ra.addFlashAttribute("successMessage", "Номер «" + room.getNumber() + "» добавлен");
            return "redirect:/rooms";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            model.addAttribute("roomId", null);
            return "rooms/form";
        }
    }

    /**
     * Форма изменения номера (сотрудник).
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", RoomForm.from(roomService.getById(id)));
        model.addAttribute("roomId", id);
        return "rooms/form";
    }

    /**
     * Сохранение изменений номера.
     *
     * @return перенаправление на каталог или снова форма с ошибками
     */
    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") RoomForm form, BindingResult result,
                         Model model, RedirectAttributes ra) {
        model.addAttribute("roomId", id);
        if (result.hasErrors()) {
            return "rooms/form";
        }
        try {
            Room room = roomService.update(id, form);
            ra.addFlashAttribute("successMessage", "Номер «" + room.getNumber() + "» сохранён");
            return "redirect:/rooms";
        } catch (BusinessRuleException e) {
            result.reject("business", e.getMessage());
            return "rooms/form";
        }
    }

    /**
     * Удаление номера вместе с его отменёнными бронями.
     *
     * @return перенаправление на каталог с сообщением
     */
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        String number = roomService.getById(id).getNumber();
        int removed = roomService.delete(id);
        ra.addFlashAttribute("successMessage", "Номер «" + number + "» удалён"
                + (removed > 0 ? ", удалено отменённых броней: " + removed : ""));
        return "redirect:/rooms";
    }
}
