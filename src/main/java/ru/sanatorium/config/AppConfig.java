package ru.sanatorium.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/**
 * Общие бины приложения. @EnableScheduling включает задания по расписанию (автоотмена броней).
 */
@Configuration
@EnableScheduling
public class AppConfig {

    /** Системные часы вынесены в бин, чтобы в тестах можно было подставить фиксированное время. */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
