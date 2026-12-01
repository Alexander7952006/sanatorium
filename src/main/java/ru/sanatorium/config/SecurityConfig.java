package ru.sanatorium.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import ru.sanatorium.repository.UserRepository;

/**
 * Настройка безопасности.
 * Права проверяются на сервере по адресам (URL): даже если пользователь знает адрес,
 * без нужной роли он получит страницу 403. CSRF-защита включена (токен добавляет Thymeleaf).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Роли персонала: всё, что разрешено сотруднику, разрешено и администратору. */
    private static final String[] STAFF = {"STAFF", "ADMIN"};

    /**
     * Шифрование паролей: BCrypt с запретом паролей длиннее 72 байт (BCrypt молча обрезает лишнее).
     *
     * @return кодировщик паролей
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new LimitedBCryptPasswordEncoder();
    }

    /**
     * Правила доступа по адресам, страницы входа и выхода, обработка отказа в доступе.
     *
     * @param http           настройщик безопасности Spring
     * @param userRepository нужен фильтру {@link UserStateFilter} для сверки пользователя с базой
     * @return цепочка фильтров безопасности
     * @throws Exception если настройку не удалось собрать
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, UserRepository userRepository) throws Exception {
        http
            // Сверка вошедшего пользователя с базой до проверки прав: удалённый или сменивший роль
            // пользователь сразу выходит из системы, а не после окончания сессии
            .addFilterBefore(new UserStateFilter(userRepository), AuthorizationFilter.class)
            .authorizeHttpRequests(auth -> auth
                // Доступно без входа: вход, регистрация, статические файлы, страницы ошибок
                .requestMatchers("/login", "/register", "/css/**", "/js/**", "/webjars/**",
                        "/favicon.ico", "/error", "/access-denied", "/logout").permitAll()
                // Только администратор
                .requestMatchers("/admin/**", "/stats/**").hasRole("ADMIN")
                // Сотрудник и администратор
                .requestMatchers("/guests/**").hasAnyRole(STAFF)
                .requestMatchers("/rooms/new", "/rooms/*/edit", "/rooms/*/delete").hasAnyRole(STAFF)
                .requestMatchers(HttpMethod.POST, "/rooms", "/rooms/*").hasAnyRole(STAFF)
                .requestMatchers("/treatments/new", "/treatments/*/edit", "/treatments/*/delete").hasAnyRole(STAFF)
                .requestMatchers(HttpMethod.POST, "/treatments", "/treatments/*").hasAnyRole(STAFF)
                .requestMatchers("/bookings/*/edit", "/bookings/*/confirm", "/bookings/*/delete").hasAnyRole(STAFF)
                .requestMatchers(HttpMethod.POST, "/bookings/*").hasAnyRole(STAFF)
                .requestMatchers("/appointments/*/edit", "/appointments/*/done", "/appointments/*/delete").hasAnyRole(STAFF)
                .requestMatchers(HttpMethod.POST, "/appointments/*").hasAnyRole(STAFF)
                // Всё остальное - любому вошедшему пользователю
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .defaultSuccessUrl("/", true)
                .failureUrl("/login?error")
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll())
            // Устаревший CSRF-токен (давно открытая форма) - на вход с сообщением, иначе страница 403
            .exceptionHandling(ex -> ex.accessDeniedHandler(new CsrfAwareAccessDeniedHandler("/access-denied")));
        return http.build();
    }
}
