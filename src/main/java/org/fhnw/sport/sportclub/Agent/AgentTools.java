package org.fhnw.sport.sportclub.Agent;

import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.Tool;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.fhnw.sport.sportclub.Stats.PlayerRanking;
import org.fhnw.sport.sportclub.Stats.StatsService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Werkzeuge, die der Agent aufrufen darf. Alle Tools sind rein lesend,
 * damit das Modell keine Daten (z. B. Transfers) veraendern kann.
 */
@Component
public class AgentTools {

    static final String PLAYER_RANKING = "get_player_ranking";
    static final String TEAM_STATS = "get_team_stats";
    static final String SKILL_STATS = "get_skill_stats";
    static final String FIND_PLAYER = "find_player";

    private final StatsService statsService;
    private final ObjectMapper objectMapper;

    public AgentTools(StatsService statsService, ObjectMapper objectMapper) {
        this.statsService = statsService;
        this.objectMapper = objectMapper;
    }

    public List<Tool> definitions() {
        return List.of(
                tool(PLAYER_RANKING,
                        "Rangliste der Spieler nach Summe ihrer Skill-Ratings (absteigend), mit Team und Durchschnitt.",
                        Map.of("limit", Map.of("type", "integer", "minimum", 1,
                                "description", "Maximale Anzahl Spieler; weglassen fuer alle")),
                        List.of()),
                tool(TEAM_STATS,
                        "Kennzahlen pro Team: Anzahl Spieler, Durchschnittsrating, netWorth und bester Spieler.",
                        Map.of(), List.of()),
                tool(SKILL_STATS,
                        "Kennzahlen pro Skill: Anzahl Spieler, Durchschnittsrating und bester Spieler.",
                        Map.of(), List.of()),
                tool(FIND_PLAYER,
                        "Sucht Spieler, deren Name den Suchbegriff enthaelt (Gross-/Kleinschreibung egal).",
                        Map.of("name", Map.of("type", "string", "description", "Name oder Namensteil")),
                        List.of("name")));
    }

    /**
     * Fuehrt ein Tool aus und liefert das Ergebnis als JSON-String.
     * Ungueltige Eingaben fuehren zu einer IllegalArgumentException, die der Agent als Tool-Fehler zurueckbekommt.
     */
    public String execute(String name, Map<String, Object> input) {
        Object result = switch (name) {
            case PLAYER_RANKING -> statsService.playerRanking(optionalPositiveInt(input, "limit"));
            case TEAM_STATS -> statsService.teamStats();
            case SKILL_STATS -> statsService.skillStats();
            case FIND_PLAYER -> findPlayer(requiredString(input, "name"));
            default -> throw new IllegalArgumentException("Unbekanntes Tool: " + name);
        };
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Tool-Ergebnis nicht serialisierbar", e);
        }
    }

    private List<PlayerRanking> findPlayer(String query) {
        String q = query.toLowerCase(Locale.ROOT);
        return statsService.playerRanking(null).stream()
                .filter(p -> p.name() != null && p.name().toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    private static Integer optionalPositiveInt(Map<String, Object> input, String key) {
        Object value = input.get(key);
        if (value == null) {
            return null;
        }
        if (!(value instanceof Number n) || n.intValue() < 1) {
            throw new IllegalArgumentException(key + " muss eine positive ganze Zahl sein");
        }
        return n.intValue();
    }

    private static String requiredString(Map<String, Object> input, String key) {
        Object value = input.get(key);
        if (!(value instanceof String s) || s.isBlank()) {
            throw new IllegalArgumentException(key + " fehlt");
        }
        return s.trim();
    }

    private static Tool tool(String name, String description, Map<String, Object> properties, List<String> required) {
        Tool.InputSchema.Properties.Builder props = Tool.InputSchema.Properties.builder();
        properties.forEach((key, schema) -> props.putAdditionalProperty(key, JsonValue.from(schema)));
        return Tool.builder()
                .name(name)
                .description(description)
                .inputSchema(Tool.InputSchema.builder()
                        .properties(props.build())
                        .required(required)
                        .build())
                .build();
    }
}
