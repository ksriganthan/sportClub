# Sport Club Management System

Spring-Boot-Anwendung zur Verwaltung eines Fussball-Ligabetriebs (La Liga 2014/15) mit React-Oberfläche, PostgreSQL, Rollen-basiertem Login und einem KI-Assistenten (Claude) mit Tool-Calling.

## Funktionen

- **Übersicht**: Kennzahlen, Top-10-Rangliste, Skill-Statistik, Teamvergleich und eine KI-Zusammenfassung der Liga
- **Spieler**: Tabelle mit Suche und Filter, Detailansicht mit Skill-Profil und Bild (Wikimedia, sonst Initialen)
- **Teams**: Kader, Trainer, Stadion und Budget je Team
- **Transfers**: Spieler zwischen Teams verschieben; die Ablösesumme wird zwischen den Budgets umgebucht
- **Admin**: Spieler anlegen, bearbeiten und löschen, Benutzer anlegen, Rollen vergeben und Benutzer löschen
- **Assistent**: aufklappbarer Chat unten rechts. Er beantwortet Fragen zu den Daten über lesende Tools und zeigt jeden Tool-Aufruf live (Server-Sent Events). Der Verlauf umfasst die letzten 5 Fragen.

## Technologie

| Bereich | Stack |
|---|---|
| Backend | Java 25, Spring Boot 3.5.7, Spring Data JPA, Spring Security, springdoc-openapi 2.9 |
| Datenbank | PostgreSQL 17 (Docker Compose), Flyway-Migrationen; H2 für Tests und Profil `h2` |
| Frontend | React 19, TypeScript, Vite, TanStack Query, lucide-react |
| KI | Anthropic Java SDK, Modell `claude-haiku-5-5` |
| Tests | JUnit 5, MockMvc, Testcontainers (PostgreSQL), Vitest + Testing Library |

## Schnellstart

Voraussetzungen: JDK 25, Docker (Desktop) und Node.js 22 (nur für die Frontend-Entwicklung).

**Windows** (PowerShell oder Eingabeaufforderung, im Projektordner):

```powershell
.\start.cmd          # mit PostgreSQL (Docker), Daten bleiben erhalten
.\start.cmd -H2      # ohne Docker, Daten nur im Speicher
```

`start.cmd` erledigt die einzelnen Schritte selbst:
- Es setzt `JAVA_HOME`, falls nötig.
- Es startet Docker Desktop, wenn es nicht läuft, und wartet, bis es bereit ist.
- Es baut beim ersten Mal das Frontend.
- Danach startet es die App.

Beenden mit `Strg+C`.

**Manuell** (macOS/Linux, sinngemäss auch Windows):

```bash
# Docker muss laufen
cd frontend
npm ci
npm run build        # legt die Dateien in src/main/resources/static ab
cd ..
./mvnw spring-boot:run    # Windows PowerShell: .\mvnw.cmd spring-boot:run
```

In Windows PowerShell 5.1 funktioniert `&&` nicht, die Befehle darum einzeln ausführen.

Danach unter **http://localhost:27000** anmelden:

| Benutzer | Passwort | Rolle |
|---|---|---|
| `admin` | `admin` | ADMIN |
| `user` | `user` | USER |

Frontend und Backend lassen sich auch in einem Schritt bauen. Node wird dabei lokal installiert, die Frontend-Tests laufen mit:

```bash
./mvnw -Pfrontend clean package
java -jar target/sportClub-0.0.1-SNAPSHOT.jar
```

### Frontend-Entwicklung

```bash
./mvnw spring-boot:run      # Backend auf 27000
cd frontend && npm run dev  # Vite auf http://localhost:5173, leitet API-Aufrufe an 27000 weiter
```

`npm test` startet die Frontend-Tests, `npm run typecheck` die Typprüfung.

## Datenbank

- **PostgreSQL** läuft über `compose.yaml` (`postgres:17-alpine`, Datenbank, Benutzer und Passwort `sportclub`, nur an `127.0.0.1:5432` gebunden, Volume `sportclub-db`). Spring Boot startet den Container beim Hochfahren, stoppt ihn aber nicht (`lifecycle-management=start-only`).
- **Schema** über Flyway (`src/main/resources/db/migration`). Hibernate validiert nur (`ddl-auto=validate`). Schemaänderungen kommen als neue Datei `V2__...sql`, eine bereits angewendete Migration wird nie geändert.
- **Startdaten**: `LoadDatabase` befüllt die DB nur, wenn sie leer ist. Geladen werden 20 Teams mit Stadion und Trainer, 239 Spieler und die Skill-Ratings. Danach bleiben alle Änderungen über Neustarts hinweg erhalten.
- **Zurücksetzen**: `docker compose down -v` löscht das Volume, beim nächsten Start wird neu befüllt.
- **Ohne Docker**: `./mvnw spring-boot:run -Dspring-boot.run.profiles=h2` nutzt H2 im Speicher und befüllt die Daten bei jedem Start neu. Die H2-Console liegt dann unter `/h2-console` (nur Admin).

### Konfiguration über Umgebungsvariablen

| Variable | Standard | Zweck |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/sportclub` | JDBC-URL |
| `DB_USER` / `DB_PASSWORD` | `sportclub` / `sportclub` | DB-Zugang, `DB_PASSWORD` gilt auch für `compose.yaml` |
| `SPORTCLUB_SECURITY_ADMIN_PASSWORD` | `admin` | Startpasswort des Admins (nur beim ersten Anlegen) |
| `SPORTCLUB_SECURITY_USER_PASSWORD` | `user` | Startpasswort des Users (nur beim ersten Anlegen) |
| `ANTHROPIC_API_KEY` | – | Für Zusammenfassung und Assistent. Ohne Schlüssel startet die App trotzdem, diese beiden Funktionen antworten dann mit 503. |

## Sicherheit

- **Login**: Formular-Login mit Session-Cookie (`HttpOnly`, `SameSite=Lax`, 30 min). Die React-App schickt `POST /login` per fetch und bekommt JSON (200, 401 oder 429) zurück. Passwörter liegen als `{bcrypt}`-Hash in der Tabelle `app_user`.
- **Rollen**:
  - **USER** darf alle GETs und den Assistenten (`POST /agent/**`).
  - **ADMIN** darf zusätzlich alles Ändernde, die Benutzerverwaltung (`/users`), Swagger und die H2-Console.
  - Die Oberfläche selbst ist öffentlich, sie enthält keine Daten.
- **CSRF**: Alle POST-, PUT- und DELETE-Aufrufe brauchen den Header `X-CSRF-TOKEN`. Die UI holt das Token über `GET /auth/me` bzw. `GET /auth/csrf`.
- **Brute-Force-Schutz**: Nach 5 Fehlversuchen ist ein Benutzername 5 Minuten gesperrt (429). Das gilt auch für unbekannte Namen, damit sich nicht erraten lässt, welche Benutzer existieren.
- **Rate-Limit Assistent**: 10 Anfragen pro Minute und Benutzer, darüber 429 mit `Retry-After`. Einstellbar über `sportclub.agent.requests-per-minute`.
- **Sessions**: Ändert ein Admin die Rolle eines Benutzers oder löscht ihn, endet dessen laufende Session sofort (401).
- **Schutzregeln**: Ein Admin kann sich weder selbst die Admin-Rolle entziehen noch sich selbst löschen. Der letzte Admin bleibt immer erhalten (409).
- **Header**:
  - Content-Security-Policy: nur eigene Skripte, Bilder zusätzlich von `*.wikimedia.org`.
  - `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`.
- **Fehler** kommen als RFC-7807-`ProblemDetail`, ohne Stacktraces.

**Für einen produktiven Betrieb**:
- Startpasswörter und `DB_PASSWORD` setzen.
- HTTPS vor die App stellen und `server.servlet.session.cookie.secure=true` setzen.
- Swagger abschalten mit `springdoc.api-docs.enabled=false` und `springdoc.swagger-ui.enabled=false`.

## API

Die vollständige Dokumentation gibt es in Swagger UI unter `/swagger-ui.html` (als Admin angemeldet).

| Methode & Pfad | Rolle | Beschreibung |
|---|---|---|
| `GET /players`, `/players/{id}` | USER | Spieler mit Skills |
| `POST /players` | ADMIN | Spieler anlegen: `{name, teamId, imageUrl?, imageSource?, skills: {Technic: 80, ...}}` |
| `PUT /players/{id}` | ADMIN | Name, Bild und Skills ändern (das Team wird per Transfer geändert) |
| `DELETE /players/{id}` | ADMIN | Spieler löschen |
| `POST /players/{id}/transfer` | ADMIN | `{targetTeamId, fee}`. Fehlercodes: 400 bei ungültiger Summe, 409 bei zu wenig Budget oder gleichem Team, 404 bei unbekanntem Spieler oder Team. |
| `GET /teams`, `/coaches`, `/stadiums`, `/skills` | USER | Stammdaten |
| `PUT /stadiums/{id}` | ADMIN | Stadion ändern |
| `GET /stats/players?limit=`, `/stats/teams`, `/stats/skills` | USER | Ranglisten und Aggregationen |
| `GET /stats/summary` | USER | KI-Zusammenfassung (503 ohne API-Zugang) |
| `POST /agent/ask` | USER | `{question, history?}`: Antwort des Assistenten |
| `POST /agent/stream` | USER | Dieselbe Antwort als SSE (`thinking`, `tool_call`, `tool_result`, `answer`, `error`) |
| `GET /users` | ADMIN | Benutzer auflisten (ohne Passwort-Hash) |
| `POST /users` | ADMIN | `{username, password, role}`: Name mit 3–50 Zeichen, Passwort mit 8–72 Zeichen |
| `PUT /users/{id}/role` | ADMIN | `{role: "ADMIN" \| "USER"}` |
| `DELETE /users/{id}` | ADMIN | Benutzer löschen |
| `GET /auth/me` | angemeldet | Benutzer, Rollen und CSRF-Token |
| `POST /login`, `POST /logout` | – | An- und Abmelden |

## Datenmodell

Coach 1:n Player, Coach m:n Team, Player n:1 Team, Team 1:1 Stadium, Player m:n Skill über `PlayerSkill` (Rating 0–100). Die Skills sind Technic, Physic, Mental, Defence, Attack und Keeper. Torhüter haben keinen Attack-Skill, Feldspieler keinen Keeper-Skill.

## Projektstruktur

```
compose.yaml                  PostgreSQL für die Entwicklung
frontend/                     React-App (Vite); Build landet in src/main/resources/static
  src/api/                    fetch-Client (CSRF, Fehler), React-Query-Hooks
  src/pages/                  Übersicht, Spieler, Teams, Benutzer, Login
  src/components/             Chat-Widget, Spieler-Drawer, UI-Bausteine
src/main/java/org/fhnw/sport/sportclub/
  Player/ Team/ Coach/ ...    je Entity: Entity, Repository, Controller, NotFoundException
  Player/PlayerService        Anlegen/Ändern/Löschen; TransferService für Transfers
  Stats/                      Ranglisten, Aggregationen, KI-Zusammenfassung
  Agent/                      Assistent mit Tool-Use-Schleife, Tools, Rate-Limit
  User/                       Benutzer, Login-Sperre, Benutzerverwaltung
  config/                     SecurityConfig, ApiExceptionHandler, LoadDatabase, LoadUsers
src/main/resources/db/migration/   Flyway-Skripte
tools/fetch-player-images.mjs      erzeugt einmalig data/player-images.json
```

## Tests

```bash
./mvnw test                   # Backend
cd frontend && npm test       # Frontend
```

- Die meisten Backend-Tests laufen gegen H2 (`src/test/resources/config/application.properties`).
- `EndToEndTest` und `PostgresMigrationTest` starten über Testcontainers ein echtes PostgreSQL. Ohne laufendes Docker werden sie übersprungen.
- `EndToEndTest` spricht die App über echtes HTTP an, mit Cookies und CSRF wie ein Browser. Abgedeckt sind:
  - Login und Rollen
  - Spieler-CRUD und Transfer
  - Benutzerverwaltung inklusive sofort beendeter Sessions
  - der SSE-Stream des Assistenten

## Lizenz

Lern- und Demonstrationsprojekt der FHNW.
