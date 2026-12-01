package ru.sanatorium.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.sanatorium.entity.Treatment;

import java.math.BigDecimal;

/**
 * Данные формы добавления и редактирования процедуры.
 */
public class TreatmentForm {

    @NotBlank(message = "Укажите название процедуры")
    @Size(max = 100, message = "Название: не более 100 символов")
    private String name;

    @NotBlank(message = "Укажите тип процедуры")
    @Size(max = 50, message = "Тип: не более 50 символов")
    private String type;

    @NotNull(message = "Укажите длительность")
    @Min(value = 5, message = "Длительность: не менее 5 минут")
    @Max(value = 240, message = "Длительность: не более 240 минут")
    private Integer durationMinutes;

    @NotNull(message = "Укажите цену")
    @DecimalMin(value = "0.00", message = "Цена не может быть отрицательной")
    @Digits(integer = 8, fraction = 2, message = "Цена: не более 8 цифр до запятой и 2 после")
    private BigDecimal price;

    @Size(max = 1000, message = "Противопоказания: не более 1000 символов")
    private String contraindications;

    /**
     * @param t процедура из базы
     * @return форма, заполненная данными процедуры (для страницы «Изменить»)
     */
    public static TreatmentForm from(Treatment t) {
        TreatmentForm f = new TreatmentForm();
        f.setName(t.getName());
        f.setType(t.getType());
        f.setDurationMinutes(t.getDurationMinutes());
        f.setPrice(t.getPrice());
        f.setContraindications(t.getContraindications());
        return f;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getContraindications() {
        return contraindications;
    }

    public void setContraindications(String contraindications) {
        this.contraindications = contraindications;
    }
}
