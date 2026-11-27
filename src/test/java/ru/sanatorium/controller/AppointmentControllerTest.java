package ru.sanatorium.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Treatment;
import ru.sanatorium.entity.User;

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
 * Записи на процедуры через веб-интерфейс: список, запись, изменение, «Проведена», отмена, удаление.
 */
class AppointmentControllerTest extends IntegrationTest {

    private User guest;
    private User staff;
    private Treatment treatment;
    private String tomorrow10;

    @BeforeEach
    void setUp() {
        guest = newGuest();
        staff = userRepository.findByUsername("staff").orElseThrow();
        treatment = newTreatment(30);
        newBooking(guest, newRoom("2000"), TODAY.minusDays(2), TODAY.plusDays(5), BookingStatus.CONFIRMED);
        tomorrow10 = TODAY.plusDays(1) + "T10:00";
    }

    @Test
    @DisplayName("Список записей с фильтрами у гостя и у сотрудника")
    void list() throws Exception {
        newAppointment(guest, treatment, TODAY.plusDays(1).atTime(10, 0), AppointmentStatus.SCHEDULED);
        mvc.perform(get("/appointments").with(as(guest)))
                .andExpect(status().isOk())
                .andExpect(view().name("appointments/list"))
                .andExpect(content().string(containsString(treatment.getName())));
        mvc.perform(get("/appointments").with(as(staff)).param("status", "SCHEDULED")
                        .param("guest", guest.getUsername()).param("treatmentId", treatment.getId().toString())
                        .param("date", TODAY.plusDays(1).toString()).param("sort", "treatment").param("dir", "desc"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(guest.getUsername())));
    }

    @Test
    @DisplayName("Гость записывается на процедуру; ошибки правил и пустые поля показываются в форме")
    void createByGuest() throws Exception {
        mvc.perform(get("/appointments/new").with(as(guest)).param("treatmentId", treatment.getId().toString()))
                .andExpect(view().name("appointments/form"));
        mvc.perform(post("/appointments").with(as(guest)).with(csrf())
                        .param("treatmentId", treatment.getId().toString()).param("dateTime", tomorrow10))
                .andExpect(redirectedUrl("/appointments"))
                .andExpect(flash().attribute("successMessage", containsString("оформлена")));
        mvc.perform(post("/appointments").with(as(guest)).with(csrf())
                        .param("treatmentId", treatment.getId().toString()).param("dateTime", tomorrow10))
                .andExpect(view().name("appointments/form"))
                .andExpect(content().string(containsString("уже есть запись")));
        mvc.perform(post("/appointments").with(as(guest)).with(csrf()))
                .andExpect(model().attributeHasFieldErrors("form", "treatmentId", "dateTime"));
    }

    @Test
    @DisplayName("Сотрудник обязан выбрать гостя")
    void createByStaff() throws Exception {
        mvc.perform(get("/appointments/new").with(as(staff))).andExpect(model().attributeExists("guests"));
        mvc.perform(post("/appointments").with(as(staff)).with(csrf())
                        .param("treatmentId", treatment.getId().toString()).param("dateTime", tomorrow10))
                .andExpect(model().attributeHasFieldErrors("form", "userId"));
        mvc.perform(post("/appointments").with(as(staff)).with(csrf()).param("userId", guest.getId().toString())
                        .param("treatmentId", treatment.getId().toString()).param("dateTime", tomorrow10))
                .andExpect(redirectedUrl("/appointments"));
    }

    @Test
    @DisplayName("Изменение записи: форма, сохранение, ошибка правила; прошедшую изменить нельзя")
    void edit() throws Exception {
        Appointment a = newAppointment(guest, treatment, TODAY.plusDays(1).atTime(10, 0), AppointmentStatus.SCHEDULED);
        mvc.perform(get("/appointments/" + a.getId() + "/edit").with(as(staff)))
                .andExpect(view().name("appointments/form"));
        mvc.perform(post("/appointments/" + a.getId()).with(as(staff)).with(csrf())
                        .param("treatmentId", treatment.getId().toString())
                        .param("dateTime", TODAY.plusDays(1) + "T11:00").param("status", "SCHEDULED"))
                .andExpect(redirectedUrl("/appointments"));
        mvc.perform(post("/appointments/" + a.getId()).with(as(staff)).with(csrf())
                        .param("treatmentId", treatment.getId().toString())
                        .param("dateTime", TODAY.plusDays(1) + "T07:00").param("status", "SCHEDULED"))
                .andExpect(view().name("appointments/form"))
                .andExpect(content().string(containsString("не раньше 08:00")));
        mvc.perform(post("/appointments/" + a.getId()).with(as(staff)).with(csrf()))
                .andExpect(view().name("appointments/form"));

        Appointment past = newAppointment(guest, treatment, TODAY.atTime(8, 0), AppointmentStatus.SCHEDULED);
        mvc.perform(get("/appointments/" + past.getId() + "/edit").with(as(staff)))
                .andExpect(redirectedUrl("/appointments"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    @DisplayName("«Проведена», отмена и удаление записи")
    void actions() throws Exception {
        Appointment past = newAppointment(guest, treatment, TODAY.atTime(8, 0), AppointmentStatus.CANCELLED);
        mvc.perform(post("/appointments/" + past.getId() + "/done").with(as(staff)).with(csrf()))
                .andExpect(flash().attribute("successMessage", containsString("проведённая")));
        mvc.perform(post("/appointments/" + past.getId() + "/done").with(as(staff)).with(csrf()))
                .andExpect(flash().attribute("errorMessage", containsString("не отменена")));

        Appointment next = newAppointment(guest, treatment, TODAY.plusDays(1).atTime(10, 0), AppointmentStatus.SCHEDULED);
        mvc.perform(post("/appointments/" + next.getId() + "/cancel").with(as(guest)).with(csrf()))
                .andExpect(flash().attribute("successMessage", "Запись №" + next.getId() + " отменена"));
        mvc.perform(post("/appointments/" + next.getId() + "/delete").with(as(staff)).with(csrf()))
                .andExpect(flash().attribute("successMessage", "Запись №" + next.getId() + " удалена"));
    }
}
