package org.fhnw.sport.sportclub.User;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Benutzerverwaltung fuer Admins: anlegen, Rolle aendern, loeschen.
 * Schutzregeln: kein Admin kann sich selbst die Admin-Rolle entziehen oder sich selbst loeschen,
 * und der letzte Admin bleibt immer erhalten.
 */
@Service
@Transactional
public class UserService {

    static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,50}");
    static final int MIN_PASSWORD_LENGTH = 8;
    static final int MAX_PASSWORD_LENGTH = 72; // BCrypt beruecksichtigt nur die ersten 72 Bytes

    public record UserView(Integer id, String username, Role role) {
        static UserView of(AppUser u) {
            return new UserView(u.getUserID(), u.getUsername(), u.getRole());
        }
    }

    public record CreateUserRequest(String username, String password, Role role) {
    }

    public record RoleRequest(Role role) {
    }

    public static class UserNotFoundException extends RuntimeException {
        public UserNotFoundException(Integer id) {
            super("Benutzer nicht gefunden: " + id);
        }
    }

    /** 409: Konflikt mit bestehenden Daten oder einer Schutzregel. */
    public static class UserConflictException extends RuntimeException {
        public UserConflictException(String message) {
            super(message);
        }
    }

    /** 400: ungueltige Eingabe. */
    public static class InvalidUserException extends RuntimeException {
        public InvalidUserException(String message) {
            super(message);
        }
    }

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final SessionRegistry sessionRegistry;

    public UserService(AppUserRepository repository, PasswordEncoder passwordEncoder,
                       SessionRegistry sessionRegistry) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.sessionRegistry = sessionRegistry;
    }

    /** Beendet alle Sessions eines Benutzers; sein naechster Aufruf bekommt 401 und er meldet sich neu an. */
    void expireSessions(String username) {
        for (Object principal : sessionRegistry.getAllPrincipals()) {
            if (principal instanceof UserDetails details && details.getUsername().equals(username)) {
                sessionRegistry.getAllSessions(principal, false).forEach(SessionInformation::expireNow);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<UserView> list() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(AppUser::getUsername, String.CASE_INSENSITIVE_ORDER))
                .map(UserView::of)
                .toList();
    }

    public UserView create(CreateUserRequest request) {
        if (request == null || request.username() == null || !USERNAME.matcher(request.username().trim()).matches()) {
            throw new InvalidUserException("Benutzername: 3–50 Zeichen, nur Buchstaben, Ziffern, Punkt, - und _");
        }
        String password = request.password();
        if (password == null || password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
            throw new InvalidUserException("Passwort: " + MIN_PASSWORD_LENGTH + " bis " + MAX_PASSWORD_LENGTH + " Zeichen");
        }
        if (request.role() == null) {
            throw new InvalidUserException("Rolle fehlt (ADMIN oder USER)");
        }
        String username = request.username().trim();
        if (repository.existsByUsernameIgnoreCase(username)) {
            throw new UserConflictException("Benutzername ist schon vergeben: " + username);
        }
        return UserView.of(repository.save(new AppUser(username, passwordEncoder.encode(password), request.role())));
    }

    public UserView changeRole(Integer id, Role role, String currentUser) {
        if (role == null) {
            throw new InvalidUserException("Rolle fehlt (ADMIN oder USER)");
        }
        AppUser user = repository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
        if (user.getRole() == Role.ADMIN && role != Role.ADMIN) {
            if (user.getUsername().equals(currentUser)) {
                throw new UserConflictException("Du kannst dir die Admin-Rolle nicht selbst entziehen");
            }
            requireAnotherAdmin();
        }
        if (user.getRole() != role) {
            user.setRole(role);
            // Neue Rechte gelten sofort: alte Session (mit alter Rolle) beenden
            expireSessions(user.getUsername());
        }
        return UserView.of(user);
    }

    public void delete(Integer id, String currentUser) {
        AppUser user = repository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
        if (user.getUsername().equals(currentUser)) {
            throw new UserConflictException("Du kannst dich nicht selbst löschen");
        }
        if (user.getRole() == Role.ADMIN) {
            requireAnotherAdmin();
        }
        repository.delete(user);
        expireSessions(user.getUsername());
    }

    private void requireAnotherAdmin() {
        if (repository.countByRole(Role.ADMIN) <= 1) {
            throw new UserConflictException("Der letzte Admin kann nicht entfernt werden");
        }
    }
}
