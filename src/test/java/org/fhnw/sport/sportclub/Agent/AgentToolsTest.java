package org.fhnw.sport.sportclub.Agent;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class AgentToolsTest {

    @Autowired
    private AgentTools tools;

    @Test
    void definitionenEnthaltenAlleVierTools() {
        assertThat(tools.definitions()).extracting(t -> t.name()).containsExactlyInAnyOrder(
                AgentTools.PLAYER_RANKING, AgentTools.TEAM_STATS, AgentTools.SKILL_STATS, AgentTools.FIND_PLAYER);
    }

    @Test
    void findPlayerSuchtOhneGrossKleinschreibung() {
        String json = tools.execute(AgentTools.FIND_PLAYER, Map.of("name", "messi"));
        assertThat(json).contains("Lionel Messi").contains("409").doesNotContain("Ronaldo");
    }

    @Test
    void playerRankingBeachtetLimit() {
        String json = tools.execute(AgentTools.PLAYER_RANKING, Map.of("limit", 1));
        assertThat(json).startsWith("[{").doesNotContain("},{");
    }

    @Test
    void ungueltigesLimitWirdAbgelehnt() {
        assertThatThrownBy(() -> tools.execute(AgentTools.PLAYER_RANKING, Map.of("limit", 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fehlenderNameWirdAbgelehnt() {
        assertThatThrownBy(() -> tools.execute(AgentTools.FIND_PLAYER, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unbekanntesToolWirdAbgelehnt() {
        assertThatThrownBy(() -> tools.execute("delete_everything", Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
