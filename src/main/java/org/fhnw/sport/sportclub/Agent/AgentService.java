package org.fhnw.sport.sportclub.Agent;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.ThinkingConfigAdaptive;
import com.anthropic.models.messages.ToolResultBlockParam;
import com.anthropic.models.messages.ToolUseBlock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Agent mit Tool-Calling: Claude entscheidet selbst, welche Statistik-Tools es aufruft,
 * bis es die Frage beantworten kann. Die Schleife ist hart begrenzt, damit keine Tokens verbrannt werden.
 */
@Service
public class AgentService {

    private static final String SYSTEM_PROMPT = """
            Du bist der Datenassistent eines Fussballvereins. Beantworte Fragen zu Spielern, Teams und Skills.
            Hole dir Zahlen ausschliesslich ueber die Tools und erfinde nichts. Wenn die Tools die Frage
            nicht beantworten koennen, sag das. Antworte auf Deutsch, knapp, in hoechstens vier Saetzen.""";

    private final AgentTools tools;
    private final String model;
    private final long maxTokens;
    private final int maxTurns;
    private AnthropicClient client;

    public AgentService(AgentTools tools,
                        @Value("${sportclub.agent.model}") String model,
                        @Value("${sportclub.agent.max-tokens}") long maxTokens,
                        @Value("${sportclub.agent.max-turns}") int maxTurns) {
        this.tools = tools;
        this.model = model;
        this.maxTokens = maxTokens;
        this.maxTurns = maxTurns;
    }

    // Client wird erst bei der ersten Anfrage gebaut, damit die App auch ohne Zugangsdaten startet
    private synchronized AnthropicClient client() {
        if (client == null) {
            client = AnthropicOkHttpClient.fromEnv();
        }
        return client;
    }

    public AgentAnswer ask(String question) {
        return ask(question, List.of(), AgentListener.NONE);
    }

    /**
     * Beantwortet eine Frage im Kontext frueherer Chat-Runden. Frueherer Verlauf geht nur als Text mit
     * (ohne Tool-Ergebnisse), damit der Tokenverbrauch pro Frage klein bleibt.
     */
    public AgentAnswer ask(String question, List<AgentExchange> history, AgentListener listener) {
        MessageCreateParams.Builder request = MessageCreateParams.builder()
                .model(model)
                .maxTokens(maxTokens)
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                // Zusammengefasstes Thinking kostet nicht mehr, macht aber in der UI sichtbar, was der Agent ueberlegt
                .thinking(ThinkingConfigAdaptive.builder().display(ThinkingConfigAdaptive.Display.SUMMARIZED).build())
                .system(SYSTEM_PROMPT);
        tools.definitions().forEach(request::addTool);
        for (AgentExchange exchange : history) {
            request.addUserMessage(exchange.question());
            request.addAssistantMessage(exchange.answer());
        }
        request.addUserMessage(question);

        List<AgentToolCall> toolCalls = new ArrayList<>();
        long inputTokens = 0;
        long outputTokens = 0;
        for (int turn = 0; turn < maxTurns; turn++) {
            Message response = client().messages().create(request.build());
            inputTokens += response.usage().inputTokens();
            outputTokens += response.usage().outputTokens();
            // Komplette Antwort (inkl. Thinking- und Tool-Use-Bloecke) zurueckgeben, sonst verliert Claude den Kontext
            request.addMessage(response);

            response.content().stream()
                    .flatMap(b -> b.thinking().stream())
                    .map(t -> t.thinking())
                    .filter(t -> !t.isBlank())
                    .forEach(listener::onThinking);

            if (!response.stopReason().map(StopReason.TOOL_USE::equals).orElse(false)) {
                return new AgentAnswer(textOf(response), toolCalls, inputTokens, outputTokens);
            }

            List<ContentBlockParam> results = new ArrayList<>();
            for (ToolUseBlock toolUse : response.content().stream().flatMap(b -> b.toolUse().stream()).toList()) {
                AgentToolCall call = runTool(toolUse, listener);
                toolCalls.add(call);
                results.add(ContentBlockParam.ofToolResult(ToolResultBlockParam.builder()
                        .toolUseId(toolUse.id())
                        .content(call.result())
                        .isError(call.error())
                        .build()));
            }
            // Alle Tool-Ergebnisse in einer einzigen User-Nachricht zurueckgeben
            request.addUserMessageOfContentBlockParams(results);
        }
        throw new IllegalStateException("Agent hat nach " + maxTurns + " Runden keine Antwort geliefert");
    }

    @SuppressWarnings("unchecked")
    private AgentToolCall runTool(ToolUseBlock toolUse, AgentListener listener) {
        Map<String, Object> input;
        try {
            input = toolUse._input().convert(Map.class);
        } catch (RuntimeException e) {
            input = null;
        }
        if (input == null) {
            input = Map.of();
        }
        listener.onToolCall(toolUse.id(), toolUse.name(), input);

        String result;
        boolean error = false;
        try {
            result = tools.execute(toolUse.name(), input);
        } catch (RuntimeException e) {
            // Fehler gehen als is_error an Claude zurueck, damit es reagieren kann statt abzubrechen
            result = "Fehler: " + e.getMessage();
            error = true;
        }
        listener.onToolResult(toolUse.id(), toolUse.name(), result, error);
        return new AgentToolCall(toolUse.name(), input, result, error);
    }

    private static String textOf(Message response) {
        String text = response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining())
                .trim();
        if (text.isEmpty()) {
            throw new IllegalStateException("Keine Antwort erhalten (stop_reason: "
                    + response.stopReason().map(Object::toString).orElse("unbekannt") + ")");
        }
        return text;
    }
}
