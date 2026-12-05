package org.fhnw.sport.sportclub.config;

import org.fhnw.sport.sportclub.User.AppUser;
import org.fhnw.sport.sportclub.User.AppUserRepository;
import org.fhnw.sport.sportclub.User.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Legt beim Start die Benutzer admin (ADMIN) und user (USER) an.
 * Die Passwoerter kommen aus der Konfiguration (Standard admin/user, nur fuer die Entwicklung gedacht).
 */
@Component
public class LoadUsers implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(LoadUsers.class);

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final String adminPassword;
    private final String userPassword;

    public LoadUsers(AppUserRepository repository, PasswordEncoder passwordEncoder,
                     @Value("${sportclub.security.admin-password}") String adminPassword,
                     @Value("${sportclub.security.user-password}") String userPassword) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.adminPassword = adminPassword;
        this.userPassword = userPassword;
    }

    @Override
    public void run(String... args) {
        create("admin", adminPassword, Role.ADMIN);
        create("user", userPassword, Role.USER);
        if ("admin".equals(adminPassword)) {
            log.warn("Admin nutzt das Entwicklungspasswort 'admin'. Ausserhalb der Entwicklung "
                    + "SPORTCLUB_SECURITY_ADMIN_PASSWORD setzen (wirkt nur, solange der Benutzer noch nicht existiert).");
        }
    }

    private void create(String username, String password, Role role) {
        if (repository.findByUsername(username).isEmpty()) {
            repository.save(new AppUser(username, passwordEncoder.encode(password), role));
            log.info("Benutzer angelegt: {} ({})", username, role);
        }
    }
}
