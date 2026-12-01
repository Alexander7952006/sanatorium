package ru.sanatorium.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import ru.sanatorium.service.StatisticsService;

/**
 * Страница статистики (только администратор).
 */
@Controller
public class StatisticsController {

    private final StatisticsService statisticsService;

    /** @param statisticsService расчёт показателей */
    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    /**
     * Показатели и графики.
     *
     * @return имя шаблона страницы
     */
    @GetMapping("/stats")
    public String stats(Model model) {
        model.addAttribute("stats", statisticsService.collect());
        return "stats";
    }
}
