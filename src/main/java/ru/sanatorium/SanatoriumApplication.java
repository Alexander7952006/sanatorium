package ru.sanatorium;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Точка входа веб-приложения «Информационно-справочная система санаторно-курортного комплекса».
 */
@SpringBootApplication
public class SanatoriumApplication {

    /**
     * Запуск приложения: встроенный сервер Tomcat, подключение к базе, миграции и демо-данные.
     *
     * @param args аргументы командной строки (передаются в Spring Boot, например {@code --server.port=8081})
     */
    public static void main(String[] args) {
        SpringApplication.run(SanatoriumApplication.class, args);
    }
}
