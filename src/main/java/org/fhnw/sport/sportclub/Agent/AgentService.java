package org.fhnw.sport.sportclub.Agent;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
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
        MessageCreateParams.Builder request = MessageCreateParams.builder()
                .model(model)
                .maxTokens(maxTokens)
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .system(SYSTEM_PROMPT)
                .addUserMessage(question);
        tools.definitions().forEach(request::addTool);

        List<String> toolCalls = new ArrayList<>();
        for (int turn = 0; turn < maxTurns; turn++) {
            Message response = client().messages().create(request.build());
            // Komplette Antwort (inkl. Thinking- und Tool-Use-Bloecke) zurueckgeben, sonst verliert Claude den Kontext
            request.addMessage(response);

            if (!response.stopReason().map(StopReason.TOOL_USE::equals).orElse(false)) {
                return new AgentAnswer(textOf(response), toolCalls);
            }

            List<ContentBlockParam> results = new ArrayList<>();
            for (ToolUseBlock toolUse : response.content().stream().flatMap(b -> b.toolUse().stream()).toList()) {
                toolCalls.add(toolUse.name());
                results.add(ContentBlockParam.ofToolResult(runTool(toolUse)));
            }
            // Alle Tool-Ergebnisse in einer einzigen User-Nachricht zurueckgeben
            request.addUserMessageOfContentBlockParams(results);
        }
        throw new IllegalStateException("Agent hat nach " + maxTurns + " Runden keine Antwort geliefert");
    }

    @SuppressWarnings("unchecked")
    private ToolResultBlockParam runTool(ToolUseBlock toolUse) {
        ToolResultBlockParam.Builder result = ToolResultBlockParam.builder().toolUseId(toolUse.id());
        try {
            Map<String, Object> input = toolUse._input().convert(Map.class);
            return result.content(tools.execute(toolUse.name(), input == null ? Map.of() : input)).build();
        } catch (RuntimeException e) {
            // Fehler gehen als is_error an Claude zurueck, damit es reagieren kann statt abzubrechen
            return result.content("Fehler: " + e.getMessage()).isError(true).build();
        }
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
