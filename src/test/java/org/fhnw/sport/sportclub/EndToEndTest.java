package org.fhnw.sport.sportclub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.fhnw.sport.sportclub.Agent.AgentAnswer;
import org.fhnw.sport.sportclub.Agent.AgentListener;
import org.fhnw.sport.sportclub.Agent.AgentService;
import org.fhnw.sport.sportclub.Agent.AgentToolCall;
import org.fhnw.sport.sportclub.config.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Durchgehender Test des ganzen Systems: echte App auf zufaelligem Port, echtes PostgreSQL mit Flyway,
 * echte HTTP-Aufrufe mit Session-Cookie und CSRF-Token wie im Browser. Nur der Claude-Aufruf ist gemockt.
 * Jeder Test arbeitet mit eigenen Daten, damit die Reihenfolge keine Rolle spielt.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.h2.console.enabled=false"
})
class EndToEndTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper json;

    @MockitoBean
    private AgentService agentService;

    /** Ein Browser-aehnlicher Client: eigener Cookie-Speicher, merkt sich das CSRF-Token. */
    private final class Session {
        private final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        private String csrfHeader;
        private String csrfToken;

        HttpResponse<String> send(String method, String path, String body, Map<String, String> headers) throws Exception {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            headers.forEach(b::header);
            if (csrfToken != null && !method.equals("GET")) {
                b.header(csrfHeader, csrfToken);
            }
            return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> get(String path) throws Exception {
            return send("GET", path, null, Map.of("Accept", "application/json"));
        }

        HttpResponse<String> sendJson(String method, String path, Object body) throws Exception {
            return send(method, path, body == null ? null : json.writeValueAsString(body),
                    Map.of("Content-Type", "application/json", "Accept", "application/json"));
        }

        JsonNode read(HttpResponse<String> r) throws Exception {
            return json.readTree(r.body());
        }

        /** Login wie die React-UI: CSRF holen, Formular posten, danach /auth/me fuer das neue Token. */
        int login(String user, String password) throws Exception {
            JsonNode csrf = read(get("/auth/csrf"));
            String form = "username=" + enc(user) + "&password=" + enc(password)
                    + "&" + csrf.get("parameterName").asText() + "=" + enc(csrf.get("token").asText());
            HttpResponse<String> r = send("POST", "/login", form,
                    Map.of("Content-Type", "application/x-www-form-urlencoded", "Accept", "application/json"));
            if (r.statusCode() == 200) {
                JsonNode me = read(get("/auth/me"));
                csrfHeader = me.get("csrf").get("headerName").asText();
                csrfToken = me.get("csrf").get("token").asText();
            }
            return r.statusCode();
        }

        int logout() throws Exception {
            int status = send("POST", "/logout", null, Map.of()).statusCode();
            csrfToken = null;
            return status;
        }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private Session admin;

    @BeforeEach
    void loginAdmin() throws Exception {
        admin = new Session();
        assertThat(admin.login("admin", "admin")).isEqualTo(200);
    }

    private int teamId(String name) throws Exception {
        for (JsonNode t : admin.read(admin.get("/teams"))) {
            if (t.get("name").asText().equals(name)) {
                return t.get("teamID").asInt();
            }
        }
        throw new AssertionError("Team fehlt: " + name);
    }

    private JsonNode ranking(String playerName) throws Exception {
        for (JsonNode p : admin.read(admin.get("/stats/players"))) {
            if (p.get("name").asText().equals(playerName)) {
                return p;
            }
        }
        return null;
    }

    @Test
    void anmeldungUndSchutzWieImBrowser() throws Exception {
        Session anonym = new Session();
        assertThat(anonym.get("/players").statusCode()).isEqualTo(401);
        assertThat(anonym.get("/auth/csrf").statusCode()).isEqualTo(200);
        // Swagger ohne Login im Browser: Umleitung auf die Startseite mit dem Login
        HttpResponse<String> swagger = anonym.send("GET", "/swagger-ui.html", null, Map.of("Accept", "text/html"));
        assertThat(swagger.statusCode()).isEqualTo(302);
        assertThat(swagger.headers().firstValue("Location").orElse("")).endsWith("/");

        assertThat(new Session().login("admin", "falsch")).isEqualTo(401);
        assertThat(new Session().login("niemand", "admin")).isEqualTo(401);

        // Security-Header auf echten Antworten
        HttpResponse<String> r = admin.get("/teams");
        assertThat(r.headers().firstValue("Content-Security-Policy")).hasValue(SecurityConfig.CONTENT_SECURITY_POLICY);
        assertThat(r.headers().firstValue("X-Frame-Options")).hasValue("DENY");
        assertThat(r.headers().firstValue("Set-Cookie")).isEmpty(); // Session-Cookie nur beim Login

        // POST ohne CSRF-Token wird abgelehnt, auch fuer Admins
        HttpResponse<String> ohneToken = admin.http.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/players"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"X\"}")).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(ohneToken.statusCode()).isEqualTo(403);

        assertThat(admin.logout()).isEqualTo(200);
        assertThat(admin.get("/players").statusCode()).isEqualTo(401);
    }

    @Test
    void datenAusPostgresSindVollstaendig() throws Exception {
        assertThat(admin.read(admin.get("/teams"))).hasSize(20);
        assertThat(admin.read(admin.get("/skills"))).hasSize(6);
        assertThat(admin.read(admin.get("/stadiums"))).hasSize(20);

        JsonNode players = admin.read(admin.get("/players"));
        assertThat(players.size()).isGreaterThanOrEqualTo(239);
        // Feste Reihenfolge nach ID
        for (int i = 1; i < players.size(); i++) {
            assertThat(players.get(i).get("playerID").asInt()).isGreaterThan(players.get(i - 1).get("playerID").asInt());
        }

        JsonNode top = admin.read(admin.get("/stats/players?limit=2"));
        assertThat(top.get(0).get("name").asText()).isEqualTo("Lionel Messi");
        assertThat(top.get(1).get("name").asText()).isEqualTo("Cristiano Ronaldo");
        assertThat(admin.read(admin.get("/stats/teams"))).hasSize(20);
        assertThat(admin.read(admin.get("/stats/skills"))).hasSize(6);

        JsonNode notFound = admin.read(admin.get("/players/999999"));
        assertThat(notFound.get("status").asInt()).isEqualTo(404);
        assertThat(notFound.get("detail").asText()).contains("999999");
    }

    @Test
    void adminVerwaltetSpielerVonAnlegenBisLoeschen() throws Exception {
        int getafe = teamId("Getafe CF");
        int sevilla = teamId("Sevilla FC");

        // Anlegen
        HttpResponse<String> created = admin.sendJson("POST", "/players", Map.of(
                "name", "E2E Stuermer", "teamId", getafe,
                "imageUrl", "https://upload.wikimedia.org/wikipedia/commons/a.jpg",
                "skills", Map.of("Attack", 80, "Technic", 70)));
        assertThat(created.statusCode()).isEqualTo(201);
        int id = admin.read(created).get("playerID").asInt();
        assertThat(ranking("E2E Stuermer").get("totalSkill").asInt()).isEqualTo(150);
        assertThat(ranking("E2E Stuermer").get("team").asText()).isEqualTo("Getafe CF");

        // Bearbeiten: Name und Skills, ein Skill faellt weg
        HttpResponse<String> updated = admin.sendJson("PUT", "/players/" + id, Map.of(
                "name", "E2E Sturmtank", "skills", Map.of("Attack", 90, "Physic", 85)));
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(ranking("E2E Stuermer")).isNull();
        assertThat(ranking("E2E Sturmtank").get("totalSkill").asInt()).isEqualTo(175);

        // Transfer: Ablose + 2 % Gebuehr, Team und Trainer wechseln
        JsonNode teamsBefore = admin.read(admin.get("/stats/teams"));
        HttpResponse<String> transfer = admin.sendJson("POST", "/players/" + id + "/transfer",
                Map.of("targetTeamId", sevilla, "fee", 10));
        assertThat(transfer.statusCode()).isEqualTo(200);
        assertThat(ranking("E2E Sturmtank").get("team").asText()).isEqualTo("Sevilla FC");
        JsonNode teamsAfter = admin.read(admin.get("/stats/teams"));
        assertThat(worth(teamsAfter, sevilla)).isEqualByComparingTo(worth(teamsBefore, sevilla).subtract(new java.math.BigDecimal("10.20")));
        assertThat(worth(teamsAfter, getafe)).isEqualByComparingTo(worth(teamsBefore, getafe).add(new java.math.BigDecimal("10")));

        // Abgelehnter Transfer nennt den Grund
        HttpResponse<String> rejected = admin.sendJson("POST", "/players/" + id + "/transfer",
                Map.of("targetTeamId", getafe, "fee", 1_000_000));
        assertThat(rejected.statusCode()).isEqualTo(409);
        assertThat(admin.read(rejected).get("detail").asText()).contains("netWorth");

        // Loeschen
        assertThat(admin.send("DELETE", "/players/" + id, null, Map.of()).statusCode()).isEqualTo(204);
        assertThat(admin.get("/players/" + id).statusCode()).isEqualTo(404);
        assertThat(ranking("E2E Sturmtank")).isNull();
    }

    private static java.math.BigDecimal worth(JsonNode teamStats, int teamId) {
        for (JsonNode t : teamStats) {
            if (t.get("teamID").asInt() == teamId) {
                return t.get("netWorth").decimalValue();
            }
        }
        throw new AssertionError("Team fehlt: " + teamId);
    }

    @Test
    void adminLegtBenutzerAnUndRollenGreifen() throws Exception {
        HttpResponse<String> created = admin.sendJson("POST", "/users",
                Map.of("username", "e2e.scout", "password", "scoutpass1", "role", "USER"));
        assertThat(created.statusCode()).isEqualTo(201);
        int id = admin.read(created).get("id").asInt();
        assertThat(admin.get("/users").body()).contains("e2e.scout").doesNotContain("bcrypt");

        // Neuer Benutzer kann lesen und den Assistenten fragen, aber nichts aendern
        Session scout = new Session();
        assertThat(scout.login("e2e.scout", "scoutpass1")).isEqualTo(200);
        assertThat(scout.get("/players").statusCode()).isEqualTo(200);
        assertThat(scout.get("/users").statusCode()).isEqualTo(403);
        assertThat(scout.sendJson("POST", "/players", Map.of("name", "X", "teamId", 1)).statusCode()).isEqualTo(403);
        assertThat(scout.sendJson("PUT", "/users/" + id + "/role", Map.of("role", "ADMIN")).statusCode()).isEqualTo(403);
        assertThat(scout.get("/v3/api-docs").statusCode()).isEqualTo(403);

        // Zum Admin befoerdert: die alte Session (noch mit Rolle USER) endet sofort, neue Rolle nach erneutem Login
        assertThat(admin.sendJson("PUT", "/users/" + id + "/role", Map.of("role", "ADMIN")).statusCode()).isEqualTo(200);
        assertThat(scout.get("/players").statusCode()).isEqualTo(401);
        Session promoted = new Session();
        assertThat(promoted.login("e2e.scout", "scoutpass1")).isEqualTo(200);
        assertThat(promoted.read(promoted.get("/auth/me")).get("roles").get(0).asText()).isEqualTo("ADMIN");
        assertThat(promoted.get("/users").statusCode()).isEqualTo(200);

        // Selbst-Aussperren ist nicht moeglich, Loeschen durch einen anderen Admin schon
        assertThat(promoted.send("DELETE", "/users/" + id, null, Map.of()).statusCode()).isEqualTo(409);
        assertThat(admin.send("DELETE", "/users/" + id, null, Map.of()).statusCode()).isEqualTo(204);
        // Geloeschter Benutzer: laufende Session endet sofort, neue Anmeldung scheitert
        assertThat(promoted.get("/players").statusCode()).isEqualTo(401);
        assertThat(new Session().login("e2e.scout", "scoutpass1")).isEqualTo(401);
    }

    @Test
    void agentStreamtToolSchritteUeberEchtesHttp() throws Exception {
        when(agentService.ask(anyString(), anyList(), any())).thenAnswer(inv -> {
            AgentListener listener = inv.getArgument(2);
            listener.onToolCall("t1", "get_player_ranking", Map.of("limit", 1));
            listener.onToolResult("t1", "get_player_ranking", "[{\"name\":\"Lionel Messi\"}]", false);
            return new AgentAnswer("Lionel Messi.", List.of(new AgentToolCall("get_player_ranking", Map.of("limit", 1),
                    "[...]", false)), 100, 10);
        });
        Session user = new Session();
        assertThat(user.login("user", "user")).isEqualTo(200);

        HttpResponse<String> r = user.send("POST", "/agent/stream", "{\"question\":\"Wer ist der Beste?\"}",
                Map.of("Content-Type", "application/json", "Accept", "text/event-stream"));
        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.headers().firstValue("Content-Type").orElse("")).startsWith("text/event-stream");
        assertThat(r.body()).containsSubsequence("event:tool_call", "event:tool_result", "event:answer")
                .contains("Lionel Messi.");

        HttpResponse<String> empty = user.sendJson("POST", "/agent/ask", Map.of("question", " "));
        assertThat(empty.statusCode()).isEqualTo(400);
    }
}
