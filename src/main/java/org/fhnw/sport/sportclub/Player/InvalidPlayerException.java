package org.fhnw.sport.sportclub.Player;

/** Ungueltige Eingabe beim Anlegen oder Bearbeiten eines Spielers (HTTP 400). */
public class InvalidPlayerException extends RuntimeException {
    public InvalidPlayerException(String message) {
        super(message);
    }
}
