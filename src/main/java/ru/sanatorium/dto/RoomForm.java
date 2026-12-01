package ru.sanatorium.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.sanatorium.entity.Room;
import ru.sanatorium.entity.RoomCategory;

import java.math.BigDecimal;

/**
 * Данные формы добавления и редактирования номера.
 */
public class RoomForm {

    @NotBlank(message = "Укажите номер комнаты")
    @Size(max = 10, message = "Номер комнаты: не более 10 символов")
    @Pattern(regexp = FieldRules.ROOM_NUMBER, message = FieldRules.ROOM_NUMBER_MESSAGE)
    private String number;

    @NotNull(message = "Выберите категорию")
    private RoomCategory category;

    @NotNull(message = "Укажите вместимость")
    @Min(value = 1, message = "Вместимость: не менее 1 места")
    @Max(value = 10, message = "Вместимость: не более 10 мест")
    private Integer capacity;

    @NotNull(message = "Укажите цену за сутки")
    @DecimalMin(value = "0.01", message = "Цена должна быть больше нуля")
    @Digits(integer = 8, fraction = 2, message = "Цена: не более 8 цифр до запятой и 2 после")
    private BigDecimal pricePerNight;

    @Size(max = 1000, message = "Описание: не более 1000 символов")
    private String description;

    /**
     * @param room номер из базы
     * @return форма, заполненная данными номера (для страницы «Изменить»)
     */
    public static RoomForm from(Room room) {
        RoomForm f = new RoomForm();
        f.setNumber(room.getNumber());
        f.setCategory(room.getCategory());
        f.setCapacity(room.getCapacity());
        f.setPricePerNight(room.getPricePerNight());
        f.setDescription(room.getDescription());
        return f;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public RoomCategory getCategory() {
        return category;
    }

    public void setCategory(RoomCategory category) {
        this.category = category;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public BigDecimal getPricePerNight() {
        return pricePerNight;
    }

    public void setPricePerNight(BigDecimal pricePerNight) {
        this.pricePerNight = pricePerNight;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
