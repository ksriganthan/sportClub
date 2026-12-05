package org.fhnw.sport.sportclub.config;

import jakarta.transaction.Transactional;
import org.fhnw.sport.sportclub.Coach.Coach;
import org.fhnw.sport.sportclub.Coach.CoachRepository;
import org.fhnw.sport.sportclub.Player.Player;
import org.fhnw.sport.sportclub.Player.PlayerRepository;
import org.fhnw.sport.sportclub.PlayerSkill.PlayerSkill;
import org.fhnw.sport.sportclub.PlayerSkill.PlayerSkillRepository;
import org.fhnw.sport.sportclub.Skill.Skill;
import org.fhnw.sport.sportclub.Skill.SkillRepository;
import org.fhnw.sport.sportclub.Skill.SkillType;
import org.fhnw.sport.sportclub.Stadium.Stadium;
import org.fhnw.sport.sportclub.Stadium.StadiumRepository;
import org.fhnw.sport.sportclub.Team.Team;
import org.fhnw.sport.sportclub.Team.TeamRepository;
import org.fhnw.sport.sportclub.config.LaLigaSeeds.Seed;
import org.fhnw.sport.sportclub.config.LaLigaSeeds.TeamSeed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Befuellt eine leere Datenbank einmalig mit den La-Liga-Teams 2014/15 aus {@link LaLigaSeeds}.
 * Sind schon Teams vorhanden (PostgreSQL nach dem ersten Start), passiert nichts, damit
 * Aenderungen wie Transfers erhalten bleiben.
 */
@Component
public class LoadDatabase implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(LoadDatabase.class);

    @Autowired
    private CoachRepository coachRepository;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private StadiumRepository stadiumRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private PlayerSkillRepository playerSkillRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (teamRepository.count() > 0) {
            log.info("Datenbank enthaelt bereits {} Teams, Testdaten werden nicht geladen", teamRepository.count());
            return;
        }
        Map<SkillType, Skill> skills = new EnumMap<>(SkillType.class);
        for (SkillType type : List.of(SkillType.Attack, SkillType.Defence, SkillType.Keeper,
                SkillType.Mental, SkillType.Technic, SkillType.Physic)) {
            skills.put(type, skillRepository.save(new Skill(type)));
        }

        Map<String, PlayerImage> images = loadImages();
        int players = 0;
        int ratings = 0;
        for (TeamSeed seed : LaLigaSeeds.TEAMS) {
            Team team = new Team(seed.name(), seed.netWorth());
            team.setStadium(stadiumRepository.save(new Stadium(seed.stadium(), seed.city())));
            Coach coach = new Coach(seed.coach());
            coach.getTeams().add(team);
            team.getCoaches().add(coach);
            teamRepository.save(team);

            for (Seed playerSeed : seed.players()) {
                Player player = new Player(playerSeed.name());
                PlayerImage image = images.get(playerSeed.name());
                if (image != null) {
                    player.setImageUrl(image.image());
                    player.setImageSource(image.page());
                }
                player.setCurrentTeam(team);
                team.getPlayers().add(player);
                player.setCoach(coach);
                coach.getPlayers().add(player);
                Integer playerId = playerRepository.save(player).getPlayerID();
                ratings += saveSkills(playerSeed, playerId, skills);
                players++;
            }
            coachRepository.save(coach);
        }
        log.info("Testdaten geladen: {} Teams, {} Spieler, {} Ratings", LaLigaSeeds.TEAMS.size(), players, ratings);
    }

    /** Eintrag aus data/player-images.json (erzeugt mit tools/fetch-player-images.mjs). */
    record PlayerImage(String image, String page) {
    }

    static final String IMAGES_FILE = "data/player-images.json";

    private Map<String, PlayerImage> loadImages() {
        try (InputStream in = new ClassPathResource(IMAGES_FILE).getInputStream()) {
            return objectMapper.readValue(in, new TypeReference<Map<String, PlayerImage>>() {
            });
        } catch (IOException e) {
            // Ohne Bilddatei startet die App trotzdem; die UI zeigt dann Initialen
            log.warn("Spielerbilder nicht geladen ({}): {}", IMAGES_FILE, e.getMessage());
            return Map.of();
        }
    }

    private int saveSkills(Seed seed, Integer playerId, Map<SkillType, Skill> skills) {
        Map<SkillType, Integer> levels = new EnumMap<>(SkillType.class);
        levels.put(SkillType.Attack, seed.attack());
        levels.put(SkillType.Defence, seed.defence());
        levels.put(SkillType.Keeper, seed.keeper());
        levels.put(SkillType.Mental, seed.mental());
        levels.put(SkillType.Technic, seed.technic());
        levels.put(SkillType.Physic, seed.physic());
        int count = 0;
        for (Map.Entry<SkillType, Integer> e : levels.entrySet()) {
            if (e.getValue() != null) {
                playerSkillRepository.save(new PlayerSkill(skills.get(e.getKey()).getSkillID(), playerId, e.getValue()));
                count++;
            }
        }
        return count;
    }
}
