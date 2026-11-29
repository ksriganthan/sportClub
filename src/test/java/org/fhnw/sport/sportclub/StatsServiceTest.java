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

@SpringBootTest
class StatsServiceTest {

    @Autowired
    private StatsService service;

    @Test
    void playerRankingIstAbsteigendSortiert() {
        List<PlayerRanking> ranking = service.playerRanking(null);
        assertEquals("Lionel Messi", ranking.get(0).name());
        assertEquals(247, ranking.get(0).totalSkill());
        assertEquals(82.3, ranking.get(0).averageSkill());
        assertEquals("FC Barcelona", ranking.get(0).team());
        assertEquals(190, ranking.get(1).totalSkill());
    }

    @Test
    void limitBegrenztDieRangliste() {
        assertEquals(1, service.playerRanking(1).size());
    }

    @Test
    void teamStatsEnthaeltBestenSpieler() {
        TeamStats barca = service.teamStats().stream().filter(t -> t.name().equals("FC Barcelona")).findFirst().orElseThrow();
        assertEquals(1, barca.playerCount());
        assertEquals("Lionel Messi", barca.bestPlayer());
    }

    @Test
    void skillStatsBerechnetBestwert() {
        SkillStats keeper = service.skillStats().stream().filter(s -> s.skill().name().equals("Keeper")).findFirst().orElseThrow();
        assertEquals(100, keeper.bestLevel());
        assertEquals("Lionel Messi", keeper.bestPlayer());
    }
}
