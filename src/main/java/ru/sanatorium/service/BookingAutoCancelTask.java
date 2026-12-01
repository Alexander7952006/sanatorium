package ru.sanatorium.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Автоотмена неподтверждённых броней ({@link BookingService#cancelExpiredNew()}).
 * Запускается при старте приложения (после заполнения демо-данных - событие {@code ApplicationReadyEvent}
 * приходит, когда все {@code CommandLineRunner} уже отработали) и каждый день в 00:05.
 */
@Component
public class BookingAutoCancelTask {

    private static final Logger log = LoggerFactory.getLogger(BookingAutoCancelTask.class);

    private final BookingService bookingService;

    /** @param bookingService выполняет саму отмену */
    public BookingAutoCancelTask(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /** Проверка при запуске приложения. */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run();
    }

    /** Ежедневная проверка в 00:05 (секунды, минуты, часы, день, месяц, день недели). */
    @Scheduled(cron = "0 5 0 * * *")
    public void daily() {
        run();
    }

    /** Отмена и запись в лог, сколько броней отменено. */
    private void run() {
        int cancelled = bookingService.cancelExpiredNew();
        log.info("Автоотмена неподтверждённых броней с прошедшей датой заезда: отменено {}", cancelled);
    }
}
