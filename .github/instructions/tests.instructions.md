---
applyTo: "src/test/**/*.java"
---

# Regeln für Tests

- JUnit 5 mit den Assertions aus `org.junit.jupiter.api.Assertions`, keine zusätzlichen Test-Bibliotheken.
- Tests, die Daten verändern, laufen mit `@Transactional`, damit andere Tests die Ausgangsdaten sehen.
- Pro Test genau ein Verhalten prüfen. Der Methodenname sagt auf Deutsch, was erwartet wird, etwa `transferOhneAblösesummeWirdAbgelehnt`.
- Zu jedem Fehlerfall einen eigenen Test, also 400, 404 und 409.
- Nur die Testdaten aus `LoadDatabase` verwenden, keine erfundenen Personen.