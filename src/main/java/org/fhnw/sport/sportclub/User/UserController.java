package org.fhnw.sport.sportclub.User;

import org.fhnw.sport.sportclub.User.UserService.CreateUserRequest;
import org.fhnw.sport.sportclub.User.UserService.RoleRequest;
import org.fhnw.sport.sportclub.User.UserService.UserView;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

/**
 * Benutzerverwaltung, nur fuer ADMIN (siehe SecurityConfig). Passwort-Hashes verlassen den Server nie.
 * Eine geaenderte Rolle gilt fuer den betroffenen Benutzer ab seiner naechsten Anmeldung.
 */
@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    public List<UserView> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserView create(@RequestBody(required = false) CreateUserRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}/role")
    public UserView changeRole(@PathVariable Integer id, @RequestBody(required = false) RoleRequest request,
                               Principal principal) {
        return service.changeRole(id, request == null ? null : request.role(), principal.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, Principal principal) {
        service.delete(id, principal.getName());
    }
}
