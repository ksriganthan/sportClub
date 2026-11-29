package org.fhnw.sport.sportclub.Stats;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/stats")
public class StatsController {

    private final StatsService service;
    private final SummaryService summaryService;

    public StatsController(StatsService service, SummaryService summaryService) {
        this.service = service;
        this.summaryService = summaryService;
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, String>> getSummary() {
        try {
            return ResponseEntity.ok(Map.of("summary", summaryService.summarize()));
        } catch (RuntimeException e) {
            // z. B. fehlender API-Key oder Netzwerkfehler
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Zusammenfassung nicht verfuegbar: " + e.getMessage()));
        }
    }

    @GetMapping("/players")
    public List<PlayerRanking> getPlayerRanking(@RequestParam(required = false) Integer limit) {
        return service.playerRanking(limit);
    }

    @GetMapping("/teams")
    public List<TeamStats> getTeamStats() {
        return service.teamStats();
    }

    @GetMapping("/skills")
    public List<SkillStats> getSkillStats() {
        return service.skillStats();
    }
}
