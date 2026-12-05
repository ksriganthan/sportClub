package org.fhnw.sport.sportclub.config;

import org.fhnw.sport.sportclub.Coach.CoachNotFoundException;
import org.fhnw.sport.sportclub.Pet.PetNotFoundException;
import org.fhnw.sport.sportclub.Player.InvalidPlayerException;
import org.fhnw.sport.sportclub.Player.InvalidTransferException;
import org.fhnw.sport.sportclub.Player.PlayerNotFoundException;
import org.fhnw.sport.sportclub.Player.TransferRejectedException;
import org.fhnw.sport.sportclub.Skill.SkillNotFoundException;
import org.fhnw.sport.sportclub.Stadium.StadiumNotFoundException;
import org.fhnw.sport.sportclub.Team.TeamNotFoundException;
import org.fhnw.sport.sportclub.User.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Fachliche Fehler als RFC 9457 Problem Details mit lesbarer Meldung ({@code detail}),
 * damit die UI z. B. den Grund fuer einen abgelehnten Transfer anzeigen kann.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler({PlayerNotFoundException.class, TeamNotFoundException.class, CoachNotFoundException.class,
            StadiumNotFoundException.class, SkillNotFoundException.class, PetNotFoundException.class,
            UserService.UserNotFoundException.class})
    public ProblemDetail notFound(RuntimeException e) {
        return problem(HttpStatus.NOT_FOUND, e);
    }

    @ExceptionHandler({InvalidTransferException.class, InvalidPlayerException.class,
            UserService.InvalidUserException.class})
    public ProblemDetail badRequest(RuntimeException e) {
        return problem(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler({TransferRejectedException.class, UserService.UserConflictException.class})
    public ProblemDetail conflict(RuntimeException e) {
        return problem(HttpStatus.CONFLICT, e);
    }

    private static ProblemDetail problem(HttpStatus status, RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(status, e.getMessage());
    }
}
