package org.fhnw.sport.sportclub;

import org.fhnw.sport.sportclub.Stats.PlayerRanking;
import org.fhnw.sport.sportclub.Stats.SkillStats;
import org.fhnw.sport.sportclub.Stats.StatsService;
import org.fhnw.sport.sportclub.Stats.TeamStats;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class StatsServiceTest {

    @Autowired
    private StatsService service;

    @Test
    void playerRankingIstAbsteigendSortiert() {
        List<PlayerRanking> ranking = service.playerRanking(null);
        assertEquals("Lionel Messi", ranking.get(0).name());
        assertEquals(409, ranking.get(0).totalSkill());
        assertEquals(81.8, ranking.get(0).averageSkill());
        assertEquals("FC Barcelona", ranking.get(0).team());
        assertEquals("Cristiano Ronaldo", ranking.get(1).name());
        assertEquals(403, ranking.get(1).totalSkill());
        assertEquals(239, ranking.size());
    }

    @Test
    void alleLaLigaTeamsSindGeladen() {
        List<TeamStats> teams = service.teamStats();
        assertEquals(20, teams.size());
        assertTrue(teams.stream().allMatch(t -> t.playerCount() >= 11), "jedes Team hat mindestens eine Startelf");
        TeamStats atletico = teams.stream().filter(t -> t.name().equals("Atlético Madrid")).findFirst().orElseThrow();
        assertEquals(11, atletico.playerCount());
    }

    @Test
    void limitBegrenztDieRangliste() {
        assertEquals(1, service.playerRanking(1).size());
    }

    @Test
    void teamStatsEnthaeltBestenSpieler() {
        TeamStats barca = service.teamStats().stream().filter(t -> t.name().equals("FC Barcelona")).findFirst().orElseThrow();
        assertEquals(20, barca.playerCount());
        assertEquals("Lionel Messi", barca.bestPlayer());
    }

    @Test
    void skillStatsBerechnetBestwert() {
        SkillStats keeper = service.skillStats().stream().filter(s -> s.skill().name().equals("Keeper")).findFirst().orElseThrow();
        assertEquals(86, keeper.bestLevel());
        assertEquals("Iker Casillas", keeper.bestPlayer());
    }
}
