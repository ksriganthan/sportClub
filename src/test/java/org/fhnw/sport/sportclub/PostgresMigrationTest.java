package org.fhnw.sport.sportclub;

import org.fhnw.sport.sportclub.Player.PlayerRepository;
import org.fhnw.sport.sportclub.Team.TeamRepository;
import org.fhnw.sport.sportclub.User.AppUserRepository;
import org.fhnw.sport.sportclub.config.LoadDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prueft die Flyway-Migrationen gegen ein echtes PostgreSQL (wie im Betrieb): Schema wird angelegt,
 * Hibernate validiert es, die Testdaten werden genau einmal geladen.
 * Laeuft nur, wenn Docker verfuegbar ist; sonst wird der Test uebersprungen.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.h2.console.enabled=false"
})
class PostgresMigrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private LoadDatabase loadDatabase;

    @Test
    void flywayLegtSchemaAnUndTestdatenSindGeladen() {
        Integer version = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success and version = '1'", Integer.class);
        assertThat(version).isEqualTo(1);
        assertThat(jdbc.queryForObject("select version()", String.class)).startsWith("PostgreSQL 17");
        assertThat(teamRepository.count()).isEqualTo(20);
        assertThat(playerRepository.count()).isEqualTo(239);
        assertThat(userRepository.findByUsername("admin")).isPresent();
    }

    @Test
    void zweiterStartLaedtKeineDatenNach() throws Exception {
        loadDatabase.run();
        assertThat(teamRepository.count()).isEqualTo(20);
        assertThat(playerRepository.count()).isEqualTo(239);
    }
}
