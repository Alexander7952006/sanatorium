package ru.sanatorium;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Фиксированное время для тестов: «сейчас» всегда 15.06.2026 10:00.
 * Демо-данные и все проверки дат считаются от этого момента, поэтому результат тестов не зависит
 * от дня, в который их запускают.
 */
@TestConfiguration
public class TestClockConfig {

    public static final LocalDateTime NOW = LocalDateTime.of(2026, 6, 15, 10, 0);

    @Bean
    @Primary
    public Clock fixedClock() {
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(NOW.atZone(zone).toInstant(), zone);
    }
}
