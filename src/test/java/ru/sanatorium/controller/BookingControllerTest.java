package ru.sanatorium.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.entity.Booking;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.User;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Брони через веб-интерфейс: список, форма, создание, изменение, подтверждение, отмена, удаление.
 */
class BookingControllerTest extends IntegrationTest {

    private User guest;
    private User staff;
    private Room room;

    @BeforeEach
    void setUp() {
        guest = newGuest();
        staff = userRepository.findByUsername("staff").orElseThrow();
        room = newRoom("2500");
    }

    @Test
    @DisplayName("Список броней: гость видит только свои, сотрудник - все, с фильтрами и сортировкой")
    void list() throws Exception {
        Booking mine = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.NEW);
        mvc.perform(get("/bookings").with(as(guest)))
                .andExpect(status().isOk())
                .andExpect(view().name("bookings/list"))
                .andExpect(model().attribute("page",
                        org.hamcrest.Matchers.hasProperty("totalElements", org.hamcrest.Matchers.is(1L))));
        mvc.perform(get("/bookings").with(as(staff))
                        .param("status", "NEW").param("guest", guest.getUsername()).param("room", room.getNumber())
                        .param("from", TODAY.toString()).param("to", TODAY.plusDays(5).toString())
                        .param("sort", "room").param("dir", "asc"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(room.getNumber())));
        // Последняя страница вместо пустой; ошибка периода показывается над списком
        mvc.perform(get("/bookings").with(as(staff)).param("page", "9999").param("sort", "guest"))
                .andExpect(status().isOk());
        mvc.perform(get("/bookings").with(as(staff)).param("from", TODAY.toString())
                        .param("to", TODAY.minusDays(1).toString()))
                .andExpect(model().attributeExists("searchError"));
        assertThat(mine.getId()).isNotNull();
    }

    @Test
    @DisplayName("Гость оформляет бронь из каталога; при ошибке форма показывается снова")
    void createByGuest() throws Exception {
        mvc.perform(get("/bookings/new").with(as(guest)).param("roomId", room.getId().toString())
                        .param("from", TODAY.plusDays(1).toString()).param("to", TODAY.plusDays(4).toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("bookings/form"));

        mvc.perform(post("/bookings").with(as(guest)).with(csrf())
                        .param("roomId", room.getId().toString())
                        .param("checkIn", TODAY.plusDays(1).toString())
                        .param("checkOut", TODAY.plusDays(4).toString()))
                .andExpect(redirectedUrl("/bookings"))
                .andExpect(flash().attribute("successMessage", containsString("3 ночи")));

        // Номер уже занят на эти даты
        mvc.perform(post("/bookings").with(as(newGuest())).with(csrf())
                        .param("roomId", room.getId().toString())
                        .param("checkIn", TODAY.plusDays(2).toString())
                        .param("checkOut", TODAY.plusDays(3).toString()))
                .andExpect(view().name("bookings/form"))
                .andExpect(content().string(containsString("уже забронирован")));

        // Пустые поля
        mvc.perform(post("/bookings").with(as(guest)).with(csrf()))
                .andExpect(view().name("bookings/form"))
                .andExpect(model().attributeHasFieldErrors("form", "roomId", "checkIn", "checkOut"));
    }

    @Test
    @DisplayName("Сотрудник обязан выбрать гостя")
    void createByStaff() throws Exception {
        mvc.perform(get("/bookings/new").with(as(staff))).andExpect(model().attributeExists("guests"));
        mvc.perform(post("/bookings").with(as(staff)).with(csrf())
                        .param("roomId", room.getId().toString())
                        .param("checkIn", TODAY.plusDays(1).toString())
                        .param("checkOut", TODAY.plusDays(2).toString()))
                .andExpect(model().attributeHasFieldErrors("form", "userId"));
        mvc.perform(post("/bookings").with(as(staff)).with(csrf())
                        .param("userId", guest.getId().toString())
                        .param("roomId", room.getId().toString())
                        .param("checkIn", TODAY.plusDays(1).toString())
                        .param("checkOut", TODAY.plusDays(2).toString()))
                .andExpect(redirectedUrl("/bookings"));
    }

    @Test
    @DisplayName("Изменение брони сотрудником: форма, сохранение, ошибка правила, завершённая бронь")
    void edit() throws Exception {
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.CONFIRMED);
        mvc.perform(get("/bookings/" + b.getId() + "/edit").with(as(staff)))
                .andExpect(view().name("bookings/form"))
                .andExpect(model().attribute("confirmed", true));

        mvc.perform(post("/bookings/" + b.getId()).with(as(staff)).with(csrf())
                        .param("roomId", room.getId().toString())
                        .param("checkIn", TODAY.plusDays(1).toString())
                        .param("checkOut", TODAY.plusDays(5).toString())
                        .param("status", "CONFIRMED"))
                .andExpect(redirectedUrl("/bookings"))
                .andExpect(flash().attribute("successMessage", "Бронь №" + b.getId() + " сохранена"));

        mvc.perform(post("/bookings/" + b.getId()).with(as(staff)).with(csrf())
                        .param("roomId", room.getId().toString())
                        .param("checkIn", TODAY.plusDays(1).toString())
                        .param("checkOut", TODAY.plusDays(5).toString())
                        .param("status", "NEW"))
                .andExpect(view().name("bookings/form"))
                .andExpect(content().string(containsString("нельзя вернуть")));

        mvc.perform(post("/bookings/" + b.getId()).with(as(staff)).with(csrf()))
                .andExpect(view().name("bookings/form"));

        Booking finished = newBooking(guest, room, TODAY.minusDays(9), TODAY.minusDays(5), BookingStatus.CONFIRMED);
        mvc.perform(get("/bookings/" + finished.getId() + "/edit").with(as(staff)))
                .andExpect(redirectedUrl("/bookings"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    @DisplayName("Восстановление отменённой брони: предупреждение, что записи не восстанавливаются")
    void restore() throws Exception {
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.CANCELLED);
        mvc.perform(post("/bookings/" + b.getId()).with(as(staff)).with(csrf())
                        .param("roomId", room.getId().toString())
                        .param("checkIn", TODAY.plusDays(1).toString())
                        .param("checkOut", TODAY.plusDays(3).toString())
                        .param("status", "CONFIRMED"))
                .andExpect(flash().attribute("successMessage", containsString("не восстанавливаются")));
    }

    @Test
    @DisplayName("Подтверждение, отмена с записями и удаление брони")
    void actions() throws Exception {
        Booking b = newBooking(guest, room, TODAY.plusDays(1), TODAY.plusDays(3), BookingStatus.NEW);
        mvc.perform(post("/bookings/" + b.getId() + "/confirm").with(as(staff)).with(csrf()))
                .andExpect(flash().attribute("successMessage", "Бронь №" + b.getId() + " подтверждена"));

        newAppointment(guest, newTreatment(30), TODAY.plusDays(2).atTime(10, 0),
                ru.sanatorium.entity.AppointmentStatus.SCHEDULED);
        mvc.perform(post("/bookings/" + b.getId() + "/cancel").with(as(guest)).with(csrf()))
                .andExpect(flash().attribute("successMessage", containsString("отменено записей на процедуры: 1")));

        mvc.perform(post("/bookings/" + b.getId() + "/delete").with(as(staff)).with(csrf()))
                .andExpect(flash().attribute("successMessage", "Бронь №" + b.getId() + " удалена"));

        // Чужую бронь гость отменить не может
        Booking other = newBooking(newGuest(), room, TODAY.plusDays(5), TODAY.plusDays(6), BookingStatus.NEW);
        mvc.perform(post("/bookings/" + other.getId() + "/cancel").with(as(guest)).with(csrf()))
                .andExpect(status().isForbidden());
    }
}
