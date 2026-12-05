package org.fhnw.sport.sportclub.Stats;

import org.springframework.data.domain.Sort;
import org.fhnw.sport.sportclub.Player.Player;
import org.fhnw.sport.sportclub.Player.PlayerRepository;
import org.fhnw.sport.sportclub.PlayerSkill.PlayerSkill;
import org.fhnw.sport.sportclub.Skill.SkillRepository;
import org.fhnw.sport.sportclub.Team.Team;
import org.fhnw.sport.sportclub.Team.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class StatsService {

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final SkillRepository skillRepository;

    public StatsService(PlayerRepository playerRepository, TeamRepository teamRepository,
                        SkillRepository skillRepository) {
        this.playerRepository = playerRepository;
        this.teamRepository = teamRepository;
        this.skillRepository = skillRepository;
    }

    public List<PlayerRanking> playerRanking(Integer limit) {
        List<Team> teams = teamRepository.findAll();
        List<PlayerRanking> ranking = playerRepository.findAll().stream()
                .map(p -> new PlayerRanking(p.getPlayerID(), p.getName(), teamNameOf(p, teams),
                        total(p), average(p)))
                .sorted(Comparator.comparingInt(PlayerRanking::totalSkill).reversed()
                        .thenComparing(PlayerRanking::name))
                .toList();
        return limit == null || limit >= ranking.size() ? ranking : ranking.subList(0, Math.max(limit, 0));
    }

    public List<TeamStats> teamStats() {
        return teamRepository.findAll(Sort.by("teamID")).stream().map(t -> {
            List<Player> players = t.getPlayers();
            double avg = round(players.stream().mapToDouble(StatsService::average).average().orElse(0));
            String best = players.stream().max(Comparator.comparingInt(StatsService::total))
                    .map(Player::getName).orElse(null);
            return new TeamStats(t.getTeamID(), t.getName(), players.size(), avg, t.getNetWorth(), best);
        }).toList();
    }

    public List<SkillStats> skillStats() {
        List<Player> players = playerRepository.findAll();
        return skillRepository.findAll(Sort.by("skillID")).stream().map(s -> {
            List<Entry> entries = players.stream()
                    .flatMap(p -> p.getSkills().stream()
                            .filter(ps -> s.getSkillID().equals(ps.getKey().getSkillID()))
                            .map(ps -> new Entry(p.getName(), level(ps))))
                    .toList();
            Optional<Entry> best = entries.stream().max(Comparator.comparingInt(Entry::level));
            double avg = round(entries.stream().mapToInt(Entry::level).average().orElse(0));
            return new SkillStats(s.getSkillID(), s.getSkill(), entries.size(), avg,
                    best.map(Entry::level).orElse(null), best.map(Entry::player).orElse(null));
        }).toList();
    }

    private record Entry(String player, int level) {
    }

    // Player.currentTeam ist per @JsonBackReference nicht im JSON, in Java aber verfuegbar
    private static String teamNameOf(Player p, List<Team> teams) {
        return teams.stream().filter(t -> t.getPlayers().contains(p)).map(Team::getName).findFirst().orElse(null);
    }

    private static int level(PlayerSkill ps) {
        return ps.getSkillLevel() == null ? 0 : ps.getSkillLevel();
    }

    private static int total(Player p) {
        return p.getSkills().stream().mapToInt(StatsService::level).sum();
    }

    private static double average(Player p) {
        return round(p.getSkills().stream().mapToInt(StatsService::level).average().orElse(0));
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
