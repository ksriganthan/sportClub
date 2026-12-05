package org.fhnw.sport.sportclub.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.fhnw.sport.sportclub.User.LoginAttemptService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

/**
 * Authentifizierung per Formular-Login mit Session, Autorisierung ueber Rollen:
 * USER darf lesen und den Assistenten nutzen, ADMIN darf zusaetzlich Daten aendern
 * sowie Swagger und (im Profil h2) die H2-Console oeffnen.
 * <p>
 * Die React-Oberflaeche selbst ist oeffentlich (sie enthaelt keine Daten); sie zeigt das
 * Login-Formular, solange {@code GET /auth/me} mit 401 antwortet.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Statische Dateien der React-App (Vite legt die Bundles unter /assets ab). */
    static final String[] PUBLIC_UI = {"/", "/index.html", "/assets/**", "/favicon.svg", "/favicon.ico"};

    static final String H2_CONSOLE = "/h2-console/**";

    /** Nur eigene Skripte; Bilder zusaetzlich von Wikimedia (Spielerfotos auf upload./thumb.wikimedia.org). */
    public static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self' 'unsafe-inline'",
            "img-src 'self' data: https://*.wikimedia.org",
            "connect-src 'self'",
            "font-src 'self' data:",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    /**
     * Eigene Kette fuer die H2-Console (nur im Profil h2 aktiv): sie laeuft in Frames und schickt
     * keine CSRF-Tokens, darum gelten diese Lockerungen nur fuer ihren Pfad und nur fuer Admins.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain h2ConsoleChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher(H2_CONSOLE)
                .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("ADMIN"))
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .exceptionHandling(e -> e.authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint("/")));
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper,
                                                   LoginAttemptService loginAttempts,
                                                   SessionRegistry sessionRegistry) throws Exception {
        // Browser-Seitenaufrufe (z. B. Swagger ohne Login) gehen zur Startseite mit dem Login,
        // API-Aufrufe bekommen 401
        MediaTypeRequestMatcher htmlRequest = new MediaTypeRequestMatcher(MediaType.TEXT_HTML);
        htmlRequest.setIgnoredMediaTypes(Set.of(MediaType.ALL));

        http
                .authorizeHttpRequests(auth -> auth
                        // Async-Dispatch (Server-Sent Events) und Fehlerseiten wurden bereits beim Request geprueft
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_UI).permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/csrf").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").hasRole("ADMIN")
                        // Benutzerverwaltung komplett (auch Lesen) nur fuer Admins
                        .requestMatchers("/users", "/users/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/agent/**").authenticated()
                        // alles Aendernde (Transfer, Stadion, Pets, ...) nur fuer Admins
                        .anyRequest().hasRole("ADMIN"))
                .formLogin(form -> form
                        .loginPage("/")
                        .loginProcessingUrl("/login")
                        // Die UI schickt das Formular per fetch und erwartet JSON statt Redirects
                        .successHandler((request, response, authentication) -> {
                            loginAttempts.loginSucceeded(authentication.getName());
                            writeJson(response, objectMapper, HttpStatus.OK,
                                    Map.of("username", authentication.getName()));
                        })
                        .failureHandler((request, response, exception) -> {
                            String username = request.getParameter("username");
                            // Gesperrt wird jeder Name, auch unbekannte: sonst verriete die Sperre,
                            // welche Benutzernamen existieren
                            if (exception instanceof LockedException || loginAttempts.isBlocked(username)) {
                                writeJson(response, objectMapper, HttpStatus.TOO_MANY_REQUESTS,
                                        Map.of("error", "Zu viele Fehlversuche. Bitte in "
                                                + LoginAttemptService.LOCK_DURATION.toMinutes()
                                                + " Minuten erneut versuchen."));
                                return;
                            }
                            loginAttempts.loginFailed(username);
                            // Gleiche Meldung fuer unbekannten Benutzer und falsches Passwort
                            writeJson(response, objectMapper, HttpStatus.UNAUTHORIZED,
                                    Map.of("error", "Benutzername oder Passwort falsch"));
                        })
                        .permitAll())
                // Sessions im Register, damit geaenderte Rollen und geloeschte Benutzer sofort wirken
                // (UserService beendet deren Sessions); Anzahl paralleler Sessions unbegrenzt
                .sessionManagement(session -> session
                        .maximumSessions(-1)
                        .sessionRegistry(sessionRegistry)
                        .expiredSessionStrategy(event -> writeJson(event.getResponse(), objectMapper,
                                HttpStatus.UNAUTHORIZED,
                                Map.of("error", "Sitzung beendet, bitte neu anmelden"))))
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler()))
                .exceptionHandling(e -> e
                        .defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/"), htmlRequest)
                        .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                                AnyRequestMatcher.INSTANCE))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                                "camera=(), microphone=(), geolocation=()")));
        return http.build();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    /** Meldet dem SessionRegistry beendete Sessions (Logout, Timeout), damit es nicht waechst. */
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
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
