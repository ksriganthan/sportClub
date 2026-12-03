---
description: Schreibt Unit-Tests für die ausgewählte Klasse nach den Regeln des Projekts
agent: agent
---

Schreibe Tests für die Klasse in der aktuell geöffneten Datei.

1. Lies zuerst die Klasse und finde alle öffentlichen Methoden.
2. Schreibe für jede Methode einen Test für den normalen Fall.
3. Schreibe für jeden Fehlerfall einen eigenen Test, mit dem erwarteten HTTP-Status oder der erwarteten Exception.
4. Halte dich an die Regeln in `.github/instructions/tests.instructions.md`.
5. Lege die Tests im passenden Paket unter `src/test/java` ab.
6. Führe danach `./mvnw test` aus und behebe Fehler in den neuen Tests.

Am Schluss: Liste die neuen Tests mit je einem Satz, was sie prüfen.