# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Befehle

Spring Boot 3.5.7, Java 25, Maven Wrapper (unter Windows `mvnw.cmd`).

`JAVA_HOME` muss auf `C:\Users\kapis\.jdks\openjdk-25.0.2` gesetzt sein, sonst bricht `mvnw` ab.

- Starten: `./mvnw spring-boot:run` (Port **27000**, siehe `application.properties`; die README nennt fälschlich 8080)
- Alle Tests: `./mvnw test`
- Einzelner Test: `./mvnw test -Dtest=StatsServiceTest#limitBegrenztDieRangliste`
- JAR bauen: `./mvnw clean package`

Nützliche URLs: Web-UI `/` (`static/index.html`), Swagger UI `/swagger-ui.html` (springdoc 2.9.1, 2.x-Linie passt zu Boot 3), H2-Console `/h2-console` (JDBC-URL `jdbc:h2:mem:sportClub`).

## Architektur

Ein einzelnes Maven-Modul, Basispaket `org.fhnw.sport.sportclub`. Pakete sind **nach Entity gruppiert** (mit Grossbuchstaben, z. B. `Player/`, `Team/`): je Entity eine Entity-Klasse, ein `JpaRepository`, ein REST-Controller und eine `*NotFoundException`. `PlayerSkill` hat nur Entity, Composite-Key (`PlayerSkillKey`) und Repository, keinen Controller. `Pet/` ist ein Überbleibsel ohne Bezug zum Rest des Domänenmodells.

- **Datenmodell**: Coach 1:n Player, Coach m:n Team, Player n:1 Team, Team 1:1 Stadium, Player m:n Skill über `PlayerSkill` (Attribut: Rating 0–100). Bidirektionale Beziehungen werden per Jackson (`@JsonIdentityInfo`, `@JsonManagedReference`) serialisiert.
- **Daten**: In-Memory-H2; `config/LoadDatabase` (`CommandLineRunner`) befüllt die DB bei jedem Start mit allen 20 La-Liga-Teams der Saison 2014/15 aus `config/LaLigaSeeds` (je Team Stadion und Trainer). Barcelona (20 Spieler) und Real Madrid (21) mit einzeln geschätzten Ratings, die übrigen 18 Teams mit Startelf und Ratings aus Position und Stärke (`gk`/`df`/`mf`/`fw`). Torhüter haben keinen Attack-, Feldspieler keinen Keeper-Skill.
- **Transfer**: `POST /players/{id}/transfer` (`TransferService` im Paket `Player/`) bucht die Ablösesumme zwischen `netWorth` der Teams um. 400 bei fehlender/negativer Summe, 409 bei zu wenig `netWorth` oder Transfer ins eigene Team, 404 bei unbekanntem Spieler/Team.
- **Stats-Paket** (`Stats/`): `StatsController` (`/stats/players?limit=`, `/stats/teams`, `/stats/skills`, `/stats/summary`) → `StatsService` (Aggregationen, als Records `PlayerRanking`/`TeamStats`/`SkillStats`) und `SummaryService`.
- **KI-Zusammenfassung**: `SummaryService` ruft die Anthropic Java SDK (`anthropic-java`) mit den Stats als Prompt auf. Der Client wird lazy per `AnthropicOkHttpClient.fromEnv()` gebaut, damit die App ohne Zugangsdaten startet; es wird `ANTHROPIC_API_KEY` in der Umgebung erwartet. Fehler führen im Controller zu HTTP 503 statt zu einem Absturz.
- **Agent mit Tool-Calling** (`Agent/`): `POST /agent/ask` mit `{"question": "..."}` → `AgentService` führt eine manuelle Tool-Use-Schleife über die Messages API aus (höchstens `sportclub.agent.max-turns` Runden). `AgentTools` stellt nur lesende Tools bereit (`get_player_ranking`, `get_team_stats`, `get_skill_stats`, `find_player`). Modell: `claude-haiku-5-5` (konfigurierbar). 400 bei leerer oder zu langer Frage (> 500 Zeichen) bzw. mehr als 5 `history`-Einträgen (`{question, answer}`), 503 bei API-Fehlern. `POST /agent/stream` liefert dieselbe Antwort als Server-Sent Events (`thinking`, `tool_call`, `tool_result`, `answer`, `error`); die Web-UI (Tab „Assistent“ in `index.html`) zeigt damit den Agent-Verlauf live.

## Tests

Tests, die Daten verändern (z. B. `TransferServiceTest`), laufen mit `@Transactional` (Rollback), damit `StatsServiceTest` die Ausgangsdaten sieht. `StatsServiceTest` ist ein `@SpringBootTest` und prüft konkrete Zahlen aus den `LoadDatabase`-Testdaten (z. B. Messi Total 409 an der Spitze vor Ronaldo 403, 20 Teams, 239 Spieler). Wer die Testdaten ändert, muss diese Assertions anpassen.

## Arbeitsregeln

- Nach jeder Code-Änderung `./mvnw test` ausführen.
- Jede neue Funktion bekommt mindestens einen Test.
- Nichts committen, ohne vorher zu fragen.
- Keine Kundendaten oder API-Schlüssel in Code oder Prompts.
