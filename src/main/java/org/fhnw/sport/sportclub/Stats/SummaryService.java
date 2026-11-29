package org.fhnw.sport.sportclub.Stats;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

@Service
public class SummaryService {

    private final StatsService statsService;
    private AnthropicClient client;

    public SummaryService(StatsService statsService) {
        this.statsService = statsService;
    }

    // Client wird erst bei der ersten Anfrage gebaut, damit die App auch ohne Zugangsdaten startet
    private synchronized AnthropicClient client() {
        if (client == null) {
            client = AnthropicOkHttpClient.fromEnv();
        }
        return client;
    }

    public String summarize() {
        String data = "Spieler: " + statsService.playerRanking(null)
                + "\nTeams: " + statsService.teamStats()
                + "\nSkills: " + statsService.skillStats();

        MessageCreateParams params = MessageCreateParams.builder()
                .model("claude-opus-5-5")
                .maxTokens(16000L)
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .system("Du bist Sportanalyst eines Vereins. Antworte auf Deutsch, in hoechstens vier Saetzen, "
                        + "ohne Aufzaehlungen. Stuetze dich nur auf die gelieferten Daten.")
                .addUserMessage("Kommentiere diese Vereinsstatistik:\n" + data)
                .build();

        Message response = client().messages().create(params);
        return response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining());
    }
}
