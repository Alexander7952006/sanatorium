package ru.sanatorium.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import ru.sanatorium.IntegrationTest;
import ru.sanatorium.dto.RoomForm;
import ru.sanatorium.entity.BookingStatus;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.RoomCategory;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Номерной фонд (RoomService): поиск свободных номеров и уникальность номера.
 */
class RoomServiceTest extends IntegrationTest {

    @Autowired
    private RoomService roomService;

    private RoomForm form(String number) {
        RoomForm f = new RoomForm();
        f.setNumber(number);
        f.setCategory(RoomCategory.LUX);
        f.setCapacity(3);
        f.setPricePerNight(new BigDecimal("7000"));
        f.setDescription("  С видом на море  ");
        return f;
    }

    @Test
    @DisplayName("Номер комнаты уникален без учёта регистра")
    void createAndUpdate() {
        Room r = roomService.create(form(" Z-1 "));
        assertThat(r.getNumber()).isEqualTo("Z-1");
        assertThat(r.getDescription()).isEqualTo("С видом на море");
        assertThatThrownBy(() -> roomService.create(form("z-1"))).hasMessageContaining("уже существует");

        Room other = roomService.create(form("Z-2"));
        assertThatThrownBy(() -> roomService.update(other.getId(), form("Z-1"))).hasMessageContaining("уже существует");
        RoomForm f = form("Z-3");
        f.setDescription(null);
        assertThat(roomService.update(other.getId(), f).getNumber()).isEqualTo("Z-3");
    }

    @Test
    @DisplayName("Поиск свободных номеров: обе даты, не в прошлом, «по» позже «с»; цена от не больше цены до")
    void searchRules() {
        PageRequest p = PageRequest.of(0, 10);
        assertThatThrownBy(() -> roomService.search(null, null, new BigDecimal("10"), new BigDecimal("5"),
                null, null, null, p)).hasMessageContaining("Минимальная цена");
        assertThatThrownBy(() -> roomService.search(null, null, null, null, null, TODAY, null, p))
                .hasMessageContaining("обе даты");
        assertThatThrownBy(() -> roomService.search(null, null, null, null, null, TODAY.minusDays(1), TODAY, p))
                .hasMessageContaining("в прошлом");
        assertThatThrownBy(() -> roomService.search(null, null, null, null, null, TODAY, TODAY, p))
                .hasMessageContaining("позже");

        Room busy = newRoom("1500");
        Room free = newRoom("1500");
        newBooking(newGuest(), busy, TODAY.plusDays(1), TODAY.plusDays(4), BookingStatus.CONFIRMED);
        var found = roomService.search("T", RoomCategory.STANDARD, new BigDecimal("1000"), new BigDecimal("2000"),
                2, TODAY.plusDays(2), TODAY.plusDays(3), PageRequest.of(0, 100));
        assertThat(found.getContent()).extracting(Room::getId).contains(free.getId()).doesNotContain(busy.getId());
    }
}
