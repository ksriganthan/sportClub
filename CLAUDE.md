# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Befehle

Spring Boot 3.5.7, Java 25, Maven Wrapper (unter Windows `mvnw.cmd`).

`JAVA_HOME` muss auf `C:\Users\kapis\.jdks\openjdk-25.0.2` gesetzt sein, sonst bricht `mvnw` ab.

- Starten unter Windows am einfachsten mit `.\start.cmd` bzw. `.\start.cmd -H2`. Das Skript (`start.ps1`) setzt `JAVA_HOME`, startet bei Bedarf Docker Desktop und baut ein fehlendes Frontend.
- Manuell: `./mvnw spring-boot:run` (Port **27000**). Startet PostgreSQL über `compose.yaml` automatisch (Docker muss laufen). Ohne Docker: `-Dspring-boot.run.profiles=h2`.
- Alle Tests: `./mvnw test`. `EndToEndTest` und `PostgresMigrationTest` brauchen Docker (Testcontainers) und werden sonst übersprungen.
- Einzelner Test: `./mvnw test -Dtest=StatsServiceTest#limitBegrenztDieRangliste`
- JAR bauen inklusive Frontend: `./mvnw -Pfrontend clean package`
- Frontend (in `frontend/`):
  - `npm run build` schreibt nach `src/main/resources/static`. Der Ordner ist gitignored und muss vor dem Backend-Start gebaut sein, sonst liefert `/` 404.
  - `npm run dev` startet Vite auf 5173 mit Proxy zu 27000.
  - `npm test` (Vitest) und `npm run typecheck`.
- DB zurücksetzen: `docker compose down -v`

Nützliche URLs: Web-UI `/` (React-App mit Login), Swagger UI `/swagger-ui.html` (springdoc 2.9.1, die 2.x-Linie passt zu Boot 3), H2-Console `/h2-console` (nur im Profil `h2`). Swagger und H2-Console nur nach Anmeldung als Admin.

Entwicklungs-Logins: `admin:admin` (ADMIN), `user:user` (USER).

## Architektur

Ein einzelnes Maven-Modul, Basispaket `org.fhnw.sport.sportclub`. Pakete sind **nach Entity gruppiert** (mit Grossbuchstaben, z. B. `Player/`, `Team/`): je Entity eine Entity-Klasse, ein `JpaRepository`, ein REST-Controller und eine `*NotFoundException`. `PlayerSkill` hat nur Entity, Composite-Key (`PlayerSkillKey`) und Repository, keinen Controller. `Pet/` ist ein Überbleibsel ohne Bezug zum Rest des Domänenmodells.

- **Datenmodell**: Coach 1:n Player, Coach m:n Team, Player n:1 Team, Team 1:1 Stadium, Player m:n Skill über `PlayerSkill` (Attribut: Rating 0–100). Bidirektionale Beziehungen werden per Jackson (`@JsonIdentityInfo`, `@JsonManagedReference`) serialisiert.
- **Datenbank**:
  - PostgreSQL 17 (`compose.yaml`, spring-boot-docker-compose mit `start-only`).
  - Das Schema kommt aus Flyway (`db/migration/V1__schema.sql`); Hibernate validiert nur (`ddl-auto=validate`).
  - Schemaänderungen immer als neue Migration `V2__...`, nie eine angewendete ändern (Checksummen-Fehler).
  - Spaltennamen enthalten Leerzeichen (`"player id"`) und sind darum in SQL gequotet.
  - Die Enum-`SkillType` ist als Ordinal gespeichert, die Reihenfolge darf sich nicht ändern.
  - Abfragen in Controllern sortieren explizit (`Sort.by(...)`), weil PostgreSQL nach Updates eine andere Reihenfolge liefert.
- **Daten**: `config/LoadDatabase` (`CommandLineRunner`) befüllt die DB **nur wenn sie leer ist** mit allen 20 La-Liga-Teams der Saison 2014/15 aus `config/LaLigaSeeds` (je Team Stadion und Trainer). Barcelona (20 Spieler) und Real Madrid (21) mit einzeln geschätzten Ratings, die übrigen 18 Teams mit Startelf und Ratings aus Position und Stärke (`gk`/`df`/`mf`/`fw`). Torhüter haben keinen Attack-, Feldspieler keinen Keeper-Skill.
- **Spielerbilder**: `Player.imageUrl` / `imageSource` (Wikimedia-Vorschaubild und Wikipedia-Seite als Quelle) kommen aus `resources/data/player-images.json`, die `LoadDatabase` beim Start liest. Die Datei wird einmalig mit `node tools/fetch-player-images.mjs [--review]` erzeugt (gebündelte Wikipedia-Abfragen, mehrdeutige Namen über die `TITLES`-Tabelle, jeder Treffer muss laut Beschreibung ein Fussballer sein). Zur Laufzeit gibt es keine Wikipedia-Abfragen; ohne Bild zeigt die UI Initialen. `PlayerImagesTest` prüft, dass jeder Eintrag zu einem Spieler gehört.
- **Spieler-CRUD**: `PlayerService`.
  - `POST /players` legt an: Team ist Pflicht, Trainer wird der erste Trainer des Teams.
  - `PUT /players/{id}` ändert nur Name, Bild und Skills; das Team ändert sich nur per Transfer.
  - `DELETE /players/{id}` löscht.
  - Bild-URLs nur `https://*.wikimedia.org` (passend zur CSP); Ratings 0–100. Ungültige Eingaben ergeben 400 (`InvalidPlayerException`).
- **Transfer**: `POST /players/{id}/transfer` (`TransferService` im Paket `Player/`) bucht die Ablösesumme zwischen `netWorth` der Teams um und setzt den Spieler zum ersten Trainer des Zielteams. 400 bei fehlender/negativer Summe, 409 bei zu wenig `netWorth` oder Transfer ins eigene Team, 404 bei unbekanntem Spieler/Team.
- **Stats-Paket** (`Stats/`): `StatsController` (`/stats/players?limit=`, `/stats/teams`, `/stats/skills`, `/stats/summary`) → `StatsService` (Aggregationen, als Records `PlayerRanking`/`TeamStats`/`SkillStats`) und `SummaryService`.
- **KI-Zusammenfassung**: `SummaryService` ruft die Anthropic Java SDK (`anthropic-java`) mit den Stats als Prompt auf. Der Client wird lazy per `AnthropicOkHttpClient.fromEnv()` gebaut, damit die App ohne Zugangsdaten startet; es wird `ANTHROPIC_API_KEY` in der Umgebung erwartet. Fehler führen im Controller zu HTTP 503 statt zu einem Absturz.
- **Agent mit Tool-Calling** (`Agent/`): `POST /agent/ask` mit `{"question": "..."}` → `AgentService` führt eine manuelle Tool-Use-Schleife über die Messages API aus (höchstens `sportclub.agent.max-turns` Runden). `AgentTools` stellt nur lesende Tools bereit (`get_player_ranking`, `get_team_stats`, `get_skill_stats`, `find_player`). Modell: `claude-haiku-5-5` (konfigurierbar). Fehlercodes:
  - 400 bei leerer oder zu langer Frage (> 500 Zeichen) oder mehr als 5 `history`-Einträgen (`{question, answer}`).
  - 429 ab `sportclub.agent.requests-per-minute` (10) Anfragen pro Benutzer und Minute (`AgentRateLimiter`).
  - 503 bei API-Fehlern.

  `POST /agent/stream` liefert dieselbe Antwort als Server-Sent Events (`thinking`, `tool_call`, `tool_result`, `answer`, `error`).
- **Frontend** (`frontend/`, React 19 + Vite + TypeScript + TanStack Query):
  - Hash-Routing in `App.tsx` (Übersicht, Spieler, Teams, Benutzer nur für Admins).
  - `api/client.ts` setzt das CSRF-Token und reicht 401 an `AuthContext` weiter (zeigt dann das Login).
  - `components/ChatWidget.tsx` ist der aufklappbare Assistent-Chat mit Live-Trace über `lib/sse.ts`.
  - `lib/markdown.tsx` rendert ohne `innerHTML`.
  - Die UI-Texte sind deutsch.
- **Sicherheit** (Spring Security, `config/SecurityConfig`):
  - **Filterketten**: zwei Ketten. Eine eigene für `/h2-console/**` (Frames, kein CSRF, nur ADMIN), dazu die Hauptkette.
  - **Öffentlich**: die React-Dateien (`/`, `/assets/**`) und `GET /auth/csrf`.
  - **Login**:
    - `POST /login` per fetch, die Antwort ist JSON: 200, 401 oder 429.
    - HTML-Aufrufe ohne Anmeldung werden auf `/` umgeleitet, API-Aufrufe bekommen 401.
  - **Rollen**:
    - **USER**: alle GETs und `POST /agent/**`.
    - **ADMIN**: zusätzlich alles Ändernde, `/users/**` (auch GET), Swagger und H2-Console.
  - **CSRF**: POST/PUT/DELETE brauchen den Header `X-CSRF-TOKEN`; die UI holt das Token über `GET /auth/me`.
  - **Login-Sperre** (`User/LoginAttemptService`): nach 5 Fehlversuchen 5 Minuten. Sie gilt auch für unbekannte Namen, gegen User-Enumeration.
  - **Sessions**: Sie liegen im `SessionRegistry`. `UserService` beendet sie beim Rollenwechsel und beim Löschen sofort.
  - **Header**: CSP (`CONTENT_SECURITY_POLICY`: Skripte nur `'self'`, Bilder auch `*.wikimedia.org`), Frame-Deny, Referrer- und Permissions-Policy.
  - **Fehler** als `ProblemDetail` über `config/ApiExceptionHandler`.
  - **Benutzer**:
    - Gespeichert in der DB (`User/AppUser`, Passwort als `{bcrypt}`-Hash), angelegt von `config/LoadUsers`.
    - Startpasswörter aus `sportclub.security.admin-password` / `user-password`.
    - Verwaltung über `/users` (`UserService`): Selbst-Degradierung, Selbst-Löschung und das Entfernen des letzten Admins geben 409.

## Tests

Tests, die Daten verändern (z. B. `TransferServiceTest`), laufen mit `@Transactional` (Rollback), damit `StatsServiceTest` die Ausgangsdaten sieht. `StatsServiceTest` ist ein `@SpringBootTest` und prüft konkrete Zahlen aus den `LoadDatabase`-Testdaten (z. B. Messi Total 409 an der Spitze vor Ronaldo 403, 20 Teams, 239 Spieler). Wer die Testdaten ändert, muss diese Assertions anpassen.

Testprofil:
- Die Tests laufen gegen H2. `src/test/resources/config/application.properties` überschreibt die PostgreSQL-Einstellungen (Flyway aus, `create-drop`, Agent-Limit 1000/min).
- `PostgresMigrationTest` und `EndToEndTest` nutzen Testcontainers mit `@ServiceConnection`. Testcontainers ist auf 1.21.4 gepinnt, weil 1.21.3 mit Docker 29 nicht funktioniert.

`EndToEndTest` spricht die App über echtes HTTP an (Cookies, CSRF) und mockt nur `AgentService`.

Im Frontend liegen die Tests unter `frontend/src/**/*.test.tsx` (Vitest, jsdom, fetch-Mock in `src/test/fetchMock.ts`).

MockMvc-Tests brauchen wegen Spring Security einen Benutzer (`@WithMockUser`, für Änderungen `roles = "ADMIN"`) und bei POST/PUT/DELETE `.with(csrf())`. `User/SecurityTest` prüft Login, Rollen, CSRF und das Hashen der Passwörter.

## Arbeitsregeln

- Nach jeder Code-Änderung `./mvnw test` ausführen.
- Jede neue Funktion bekommt mindestens einen Test.
- Nichts committen, ohne vorher zu fragen.
- Keine Kundendaten oder API-Schlüssel in Code oder Prompts.
