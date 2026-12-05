package org.fhnw.sport.sportclub.Player;

import org.fhnw.sport.sportclub.Coach.Coach;
import org.fhnw.sport.sportclub.PlayerSkill.PlayerSkill;
import org.fhnw.sport.sportclub.Skill.Skill;
import org.fhnw.sport.sportclub.Skill.SkillRepository;
import org.fhnw.sport.sportclub.Skill.SkillType;
import org.fhnw.sport.sportclub.Team.Team;
import org.fhnw.sport.sportclub.Team.TeamNotFoundException;
import org.fhnw.sport.sportclub.Team.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.Map;

/**
 * Spieler anlegen, bearbeiten und loeschen (nur ADMIN, siehe SecurityConfig).
 * Ein Teamwechsel nach dem Anlegen laeuft ueber den Transfer, damit die Abloesesumme verbucht wird.
 */
@Service
@Transactional
public class PlayerService {

    static final int MAX_NAME_LENGTH = 100;
    /** Die Content-Security-Policy der UI erlaubt nur Bilder von Wikimedia (upload./thumb.wikimedia.org). */
    static final String IMAGE_HOST_SUFFIX = ".wikimedia.org";

    /**
     * Eingabe fuer Anlegen/Bearbeiten. {@code skills}: Level 0–100 je Skill; fehlender Skill = hat der Spieler nicht.
     * {@code teamId} wird nur beim Anlegen beachtet.
     */
    public record PlayerRequest(String name, Integer teamId, String imageUrl, String imageSource,
                                Map<SkillType, Integer> skills) {
    }

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final SkillRepository skillRepository;

    public PlayerService(PlayerRepository playerRepository, TeamRepository teamRepository,
                         SkillRepository skillRepository) {
        this.playerRepository = playerRepository;
        this.teamRepository = teamRepository;
        this.skillRepository = skillRepository;
    }

    public Player create(PlayerRequest request) {
        validate(request);
        if (request.teamId() == null) {
            throw new InvalidPlayerException("Team fehlt");
        }
        Team team = teamRepository.findById(request.teamId())
                .orElseThrow(() -> new TeamNotFoundException(request.teamId()));
        Player player = new Player(request.name().trim());
        applyImage(player, request);
        player.setCurrentTeam(team);
        team.getPlayers().add(player);
        // Neuer Spieler bekommt den (ersten) Trainer seines Teams
        if (!team.getCoaches().isEmpty()) {
            Coach coach = team.getCoaches().getFirst();
            player.setCoach(coach);
            coach.getPlayers().add(player);
        }
        Player saved = playerRepository.saveAndFlush(player);
        applySkills(saved, request.skills());
        return saved;
    }

    public Player update(Integer id, PlayerRequest request) {
        validate(request);
        Player player = playerRepository.findById(id).orElseThrow(() -> new PlayerNotFoundException(id));
        player.setName(request.name().trim());
        applyImage(player, request);
        applySkills(player, request.skills());
        return player;
    }

    public void delete(Integer id) {
        Player player = playerRepository.findById(id).orElseThrow(() -> new PlayerNotFoundException(id));
        if (player.getCurrentTeam() != null) {
            player.getCurrentTeam().getPlayers().remove(player);
        }
        if (player.getCoach() != null) {
            player.getCoach().getPlayers().remove(player);
        }
        // Skills haengen per cascade/orphanRemoval am Spieler und werden mitgeloescht
        playerRepository.delete(player);
    }

    private static void validate(PlayerRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new InvalidPlayerException("Name fehlt");
        }
        if (request.name().trim().length() > MAX_NAME_LENGTH) {
            throw new InvalidPlayerException("Name darf hoechstens " + MAX_NAME_LENGTH + " Zeichen haben");
        }
        String image = request.imageUrl();
        if (image != null && !image.isBlank() && (!isWikimediaImage(image.trim()) || image.length() > 1000)) {
            throw new InvalidPlayerException("Bild-URL muss eine https-Adresse auf *" + IMAGE_HOST_SUFFIX + " sein");
        }
        String source = request.imageSource();
        if (source != null && !source.isBlank() && (!source.startsWith("https://") || source.length() > 500)) {
            throw new InvalidPlayerException("Bildquelle muss eine https-Adresse sein");
        }
        if (request.skills() != null) {
            for (Map.Entry<SkillType, Integer> e : request.skills().entrySet()) {
                if (e.getKey() == null || e.getValue() == null || e.getValue() < 0 || e.getValue() > 100) {
                    throw new InvalidPlayerException("Skill-Level muessen zwischen 0 und 100 liegen");
                }
            }
        }
    }

    static boolean isWikimediaImage(String url) {
        try {
            java.net.URI uri = new java.net.URI(url);
            return "https".equals(uri.getScheme()) && uri.getHost() != null
                    && uri.getHost().endsWith(IMAGE_HOST_SUFFIX) && uri.getUserInfo() == null && uri.getPort() == -1;
        } catch (java.net.URISyntaxException e) {
            return false;
        }
    }

    private static void applyImage(Player player, PlayerRequest request) {
        player.setImageUrl(blankToNull(request.imageUrl()));
        player.setImageSource(blankToNull(request.imageSource()));
    }

    /** Gleicht die Skills des Spielers mit der Eingabe ab: aendern, neu anlegen, entfernen. */
    private void applySkills(Player player, Map<SkillType, Integer> wanted) {
        Map<SkillType, Integer> levels = new EnumMap<>(SkillType.class);
        if (wanted != null) {
            levels.putAll(wanted);
        }
        Map<Integer, Skill> skillsById = new java.util.HashMap<>();
        Map<SkillType, Skill> skillsByType = new EnumMap<>(SkillType.class);
        for (Skill s : skillRepository.findAll()) {
            skillsById.put(s.getSkillID(), s);
            skillsByType.put(s.getSkill(), s);
        }

        player.getSkills().removeIf(ps -> {
            Skill skill = skillsById.get(ps.getKey().getSkillID());
            return skill == null || !levels.containsKey(skill.getSkill());
        });
        for (PlayerSkill ps : player.getSkills()) {
            SkillType type = skillsById.get(ps.getKey().getSkillID()).getSkill();
            ps.setSkillLevel(levels.remove(type));
        }
        // Uebrig sind die neuen Skills
        for (Map.Entry<SkillType, Integer> e : levels.entrySet()) {
            Skill skill = skillsByType.get(e.getKey());
            if (skill == null) {
                throw new InvalidPlayerException("Unbekannter Skill: " + e.getKey());
            }
            PlayerSkill ps = new PlayerSkill(skill.getSkillID(), player.getPlayerID(), e.getValue());
            ps.setPlayer(player);
            ps.setSkill(skill);
            player.getSkills().add(ps);
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
