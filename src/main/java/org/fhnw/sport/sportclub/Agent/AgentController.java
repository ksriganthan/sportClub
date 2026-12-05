package org.fhnw.sport.sportclub.Agent;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/agent")
public class AgentController {

    // Begrenzt die Eingabe, damit niemand riesige Prompts (und Token-Kosten) einschleusen kann
    static final int MAX_QUESTION_LENGTH = 500;

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    public record AgentRequest(String question) {
    }

    @PostMapping("/ask")
    public ResponseEntity<?> ask(@RequestBody(required = false) AgentRequest request) {
        String question = request == null ? null : request.question();
        if (question == null || question.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "question fehlt"));
        }
        if (question.length() > MAX_QUESTION_LENGTH) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "question darf hoechstens " + MAX_QUESTION_LENGTH + " Zeichen haben"));
        }
        try {
            return ResponseEntity.ok(agentService.ask(question.trim()));
        } catch (RuntimeException e) {
            // z. B. fehlender API-Key, Netzwerkfehler oder zu viele Tool-Runden
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Agent nicht verfuegbar: " + e.getMessage()));
        }
    }
}
