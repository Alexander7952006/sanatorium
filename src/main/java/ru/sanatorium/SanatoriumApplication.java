package ru.sanatorium;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Точка входа веб-приложения «Информационно-справочная система санаторно-курортного комплекса».
 */
@SpringBootApplication
public class SanatoriumApplication {

    public static void main(String[] args) {
        SpringApplication.run(SanatoriumApplication.class, args);
    }
}
