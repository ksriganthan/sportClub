package org.fhnw.sport.sportclub.User;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Laedt Benutzer fuer den Login aus der Datenbank. */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final AppUserRepository repository;
    private final LoginAttemptService loginAttempts;

    public AppUserDetailsService(AppUserRepository repository, LoginAttemptService loginAttempts) {
        this.repository = repository;
        this.loginAttempts = loginAttempts;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        AppUser user = repository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Unbekannter Benutzer"));
        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .roles(user.getRole().name())
                // Gesperrt nach zu vielen Fehlversuchen; Spring prueft das vor dem Passwort
                .accountLocked(loginAttempts.isBlocked(username))
                .build();
    }
}
