package org.fhnw.sport.sportclub.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

/**
 * Authentifizierung per Formular-Login mit Session, Autorisierung ueber Rollen:
 * USER darf lesen und den Assistenten nutzen, ADMIN darf zusaetzlich Daten aendern
 * sowie H2-Console und Swagger oeffnen.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String LOGIN_PAGE = "/login.html";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        // Browser-Seitenaufrufe werden zur Login-Seite umgeleitet, API-Aufrufe bekommen 401
        MediaTypeRequestMatcher htmlRequest = new MediaTypeRequestMatcher(MediaType.TEXT_HTML);
        htmlRequest.setIgnoredMediaTypes(Set.of(MediaType.ALL));

        http
                .authorizeHttpRequests(auth -> auth
                        // Async-Dispatch (Server-Sent Events) und Fehlerseiten wurden bereits beim Request geprueft
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers(LOGIN_PAGE, "/auth/csrf", "/favicon.ico").permitAll()
                        .requestMatchers(PathRequest.toH2Console()).hasRole("ADMIN")
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/agent/**").authenticated()
                        // alles Aendernde (Transfer, Stadion, Pets, ...) nur fuer Admins
                        .anyRequest().hasRole("ADMIN"))
                .formLogin(form -> form
                        .loginPage(LOGIN_PAGE)
                        .loginProcessingUrl("/login")
                        // Die Login-Seite schickt das Formular per fetch und erwartet JSON statt Redirects
                        .successHandler((request, response, authentication) ->
                                writeJson(response, objectMapper, HttpStatus.OK,
                                        Map.of("username", authentication.getName())))
                        .failureHandler((request, response, exception) ->
                                writeJson(response, objectMapper, HttpStatus.UNAUTHORIZED,
                                        Map.of("error", "Benutzername oder Passwort falsch")))
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler()))
                .exceptionHandling(e -> e
                        .defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint(LOGIN_PAGE), htmlRequest)
                        .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                                AnyRequestMatcher.INSTANCE))
                // Die H2-Console schickt keine CSRF-Tokens und laeuft in Frames
                .csrf(csrf -> csrf.ignoringRequestMatchers(PathRequest.toH2Console()))
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Standard ist BCrypt; das Praefix {bcrypt} im Hash erlaubt spaeter einen Wechsel des Verfahrens
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    private static void writeJson(HttpServletResponse response, ObjectMapper objectMapper, HttpStatus status,
                                  Object body) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), body);
    }
}
