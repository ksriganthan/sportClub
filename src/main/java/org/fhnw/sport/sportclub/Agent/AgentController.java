package org.fhnw.sport.sportclub.Agent;

import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.NoCredentialsException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/agent")
public class AgentController {

    // Begrenzt die Eingabe, damit niemand riesige Prompts (und Token-Kosten) einschleusen kann
    static final int MAX_QUESTION_LENGTH = 500;
    static final int MAX_HISTORY = 5;
    static final int MAX_ANSWER_LENGTH = 2000;
    private static final long STREAM_TIMEOUT_MS = 120_000;

    private final AgentService agentService;
    private final AgentRateLimiter rateLimiter;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public AgentController(AgentService agentService, AgentRateLimiter rateLimiter) {
        this.agentService = agentService;
        this.rateLimiter = rateLimiter;
    }

    public record AgentRequest(String question, List<AgentExchange> history) {
    }

    /** Beantwortet eine Frage und liefert das Ergebnis am Stueck. */
    @PostMapping("/ask")
    public ResponseEntity<?> ask(@RequestBody(required = false) AgentRequest request, Principal principal) {
        String invalid = validate(request);
        if (invalid != null) {
            return ResponseEntity.badRequest().body(Map.of("error", invalid));
        }
        if (!rateLimiter.tryAcquire(principal.getName())) {
            return tooManyRequests();
        }
        try {
            return ResponseEntity.ok(agentService.ask(request.question().trim(), historyOf(request), AgentListener.NONE));
        } catch (RuntimeException e) {
            // z. B. fehlender API-Key, Netzwerkfehler oder zu viele Tool-Runden
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", errorMessage(e)));
        }
    }

    /**
     * Wie /ask, streamt aber jeden Schritt als Server-Sent Event, damit die UI live zeigt, was der Agent macht.
     * Events: thinking, tool_call, tool_result, answer (Endergebnis) oder error.
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<?> stream(@RequestBody(required = false) AgentRequest request, Principal principal) {
        String invalid = validate(request);
        if (invalid != null) {
            return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(Map.of("error", invalid));
        }
        if (!rateLimiter.tryAcquire(principal.getName())) {
            return tooManyRequests();
        }
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        String question = request.question().trim();
        List<AgentExchange> history = historyOf(request);
        executor.execute(() -> {
            try {
                AgentAnswer answer = agentService.ask(question, history, new AgentListener() {
                    @Override
                    public void onThinking(String text) {
                        send(emitter, "thinking", Map.of("text", text));
                    }

                    @Override
                    public void onToolCall(String id, String tool, Map<String, Object> input) {
                        send(emitter, "tool_call", Map.of("id", id, "tool", tool, "input", input));
                    }

                    @Override
                    public void onToolResult(String id, String tool, String result, boolean error) {
                        send(emitter, "tool_result", Map.of("id", id, "tool", tool, "result", result, "error", error));
                    }
                });
                send(emitter, "answer", answer);
                emitter.complete();
            } catch (RuntimeException e) {
                send(emitter, "error", Map.of("error", errorMessage(e)));
                emitter.complete();
            }
        });
        return ResponseEntity.ok().contentType(MediaType.TEXT_EVENT_STREAM).body(emitter);
    }

    private ResponseEntity<?> tooManyRequests() {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Retry-After", String.valueOf(AgentRateLimiter.WINDOW.toSeconds()))
                .body(Map.of("error", "Zu viele Fragen: hoechstens " + rateLimiter.limit()
                        + " pro Minute. Bitte kurz warten."));
    }

    private static void send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            // Client hat die Verbindung geschlossen; der Agent-Lauf endet trotzdem regulaer
        }
    }

    /** Uebersetzt SDK-Fehler in eine verstaendliche Meldung statt rohem API-JSON. */
    static String errorMessage(RuntimeException e) {
        String reason = switch (e) {
            case NoCredentialsException x -> "kein API-Schluessel konfiguriert (ANTHROPIC_API_KEY setzen)";
            case UnauthorizedException x -> "API-Schluessel fehlt oder ist ungueltig (ANTHROPIC_API_KEY pruefen)";
            case PermissionDeniedException x -> "keine Berechtigung fuer das konfigurierte Modell";
            case RateLimitException x -> "zu viele Anfragen, bitte kurz warten";
            case AnthropicIoException x -> "Claude-API nicht erreichbar";
            case AnthropicServiceException x -> "Claude-API meldet Fehler " + x.statusCode();
            default -> e.getMessage();
        };
        return "Agent nicht verfuegbar: " + reason;
    }

    private static String validate(AgentRequest request) {
        String question = request == null ? null : request.question();
        if (question == null || question.isBlank()) {
            return "question fehlt";
        }
        if (question.length() > MAX_QUESTION_LENGTH) {
            return "question darf hoechstens " + MAX_QUESTION_LENGTH + " Zeichen haben";
        }
        List<AgentExchange> history = historyOf(request);
        if (history.size() > MAX_HISTORY) {
            return "history darf hoechstens " + MAX_HISTORY + " Eintraege haben";
        }
        for (AgentExchange e : history) {
            if (e == null || e.question() == null || e.question().isBlank()
                    || e.answer() == null || e.answer().isBlank()) {
                return "history enthaelt unvollstaendige Eintraege";
            }
            if (e.question().length() > MAX_QUESTION_LENGTH || e.answer().length() > MAX_ANSWER_LENGTH) {
                return "history enthaelt zu lange Eintraege";
            }
        }
        return null;
    }

    private static List<AgentExchange> historyOf(AgentRequest request) {
        return request.history() == null ? List.of() : request.history();
    }
}
