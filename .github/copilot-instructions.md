# Regeln für GitHub Copilot im Projekt sportClub

Spring Boot 3.5.7, Java 25, Maven Wrapper. Pakete sind nach Entity gruppiert, etwa `Player/` oder `Team/`. Befehle, Architektur und Testdaten stehen in `AGENTS.md`.

## Code

- Geldbeträge immer als `BigDecimal`, nie als `double` oder `Double`.
- Fehler über eigene Exceptions mit passendem HTTP-Status, so wie `TransferRejectedException` mit 409.
- Keine neuen Abhängigkeiten in `pom.xml` ohne Rückfrage.

## Sicherheit

- Keine API-Schlüssel, Passwörter oder echten Personendaten in Code, Tests oder Kommentaren.
- Schlüssel nur aus Umgebungsvariablen lesen, etwa `ANTHROPIC_API_KEY`.

## Lieferung

- Jede Änderung bekommt mindestens einen Test.
- Nach jeder Änderung `./mvnw test` ausführen.
- Antworten und Kommentare auf Deutsch.