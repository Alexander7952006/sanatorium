package ru.sanatorium.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/**
 * Общие бины приложения. {@code @EnableScheduling} включает задания по расписанию (автоотмена броней).
 */
@Configuration
@EnableScheduling
public class AppConfig {

    /**
     * Системные часы. Вынесены в бин, чтобы в тестах можно было подставить фиксированное время.
     *
     * @return часы в часовом поясе сервера
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
