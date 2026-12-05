package org.fhnw.sport.sportclub.User;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Infos fuer die Web-UI: wer ist angemeldet und welches CSRF-Token gehoert zu POST-Anfragen. */
@RestController
@RequestMapping("/auth")
public class AuthController {

    public record CsrfInfo(String headerName, String parameterName, String token) {
        static CsrfInfo of(CsrfToken token) {
            return new CsrfInfo(token.getHeaderName(), token.getParameterName(), token.getToken());
        }
    }

    public record Me(String username, List<String> roles, CsrfInfo csrf) {
    }

    /** Oeffentlich: die Login-Seite braucht das Token fuer POST /login. */
    @GetMapping("/csrf")
    public CsrfInfo csrf(CsrfToken token) {
        return CsrfInfo.of(token);
    }

    @GetMapping("/me")
    public Me me(Authentication authentication, CsrfToken token) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .toList();
        return new Me(authentication.getName(), roles, CsrfInfo.of(token));
    }
}
