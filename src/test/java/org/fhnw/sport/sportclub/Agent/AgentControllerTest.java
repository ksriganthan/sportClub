package org.fhnw.sport.sportclub.Agent;

import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.NoCredentialsException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// AgentService ist gemockt: die Tests rufen nie die echte API auf und brauchen keinen Schluessel
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class AgentControllerTest {

    private static final AgentAnswer ANSWER = new AgentAnswer("Messi.",
            List.of(new AgentToolCall(AgentTools.PLAYER_RANKING, Map.of("limit", 1), "[...]", false)), 120, 30);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AgentService agentService;

    @Test
    void frageWirdBeantwortet() throws Exception {
        when(agentService.ask(eq("Wer ist der beste Spieler?"), anyList(), any())).thenReturn(ANSWER);

        mvc.perform(post("/agent/ask").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Wer ist der beste Spieler?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Messi."))
                .andExpect(jsonPath("$.toolCalls[0].tool").value(AgentTools.PLAYER_RANKING))
                .andExpect(jsonPath("$.inputTokens").value(120));
    }

    @Test
    void verlaufWirdAnDenAgentenWeitergegeben() throws Exception {
        when(agentService.ask(eq("Und sein Team?"),
                argThat(h -> h.size() == 1 && h.getFirst().question().equals("Wer ist der Beste?")), any()))
                .thenReturn(ANSWER);

        mvc.perform(post("/agent/ask").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"question":"Und sein Team?",
                         "history":[{"question":"Wer ist der Beste?","answer":"Messi."}]}"""))
                .andExpect(status().isOk());
    }

    @Test
    void leereFrageWirdMit400Abgelehnt() throws Exception {
        mvc.perform(post("/agent/ask").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void zuLangeFrageWirdMit400Abgelehnt() throws Exception {
        String question = "x".repeat(AgentController.MAX_QUESTION_LENGTH + 1);
        mvc.perform(post("/agent/ask").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + question + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void zuLangerVerlaufWirdMit400Abgelehnt() throws Exception {
        String entry = "{\"question\":\"q\",\"answer\":\"a\"}";
        String history = String.join(",", java.util.Collections.nCopies(AgentController.MAX_HISTORY + 1, entry));
        mvc.perform(post("/agent/ask").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Frage\",\"history\":[" + history + "]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unvollstaendigerVerlaufWirdMit400Abgelehnt() throws Exception {
        mvc.perform(post("/agent/ask").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Frage\",\"history\":[{\"question\":\"q\"}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fehlerImAgentenFuehrtZu503() throws Exception {
        when(agentService.ask(eq("Frage"), anyList(), any())).thenThrow(new IllegalStateException("kein API-Key"));

        mvc.perform(post("/agent/ask").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"Frage\"}"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void sdkFehlerWerdenVerstaendlichUebersetzt() {
        assertThat(AgentController.errorMessage(new NoCredentialsException(List.of())))
                .contains("ANTHROPIC_API_KEY");
        assertThat(AgentController.errorMessage(new AnthropicIoException("timeout")))
                .contains("nicht erreichbar");
        assertThat(AgentController.errorMessage(new IllegalStateException("zu viele Runden")))
                .isEqualTo("Agent nicht verfuegbar: zu viele Runden");
    }

    @Test
    void streamSendetToolSchritteUndAntwort() throws Exception {
        when(agentService.ask(eq("Wer ist der Beste?"), anyList(), any())).thenAnswer(inv -> {
            AgentListener listener = inv.getArgument(2);
            listener.onThinking("Ich brauche die Rangliste.");
            listener.onToolCall("t1", AgentTools.PLAYER_RANKING, Map.of("limit", 1));
            listener.onToolResult("t1", AgentTools.PLAYER_RANKING, "[...]", false);
            return ANSWER;
        });

        MvcResult result = mvc.perform(post("/agent/stream").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Wer ist der Beste?\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(5000);

        String body = result.getResponse().getContentAsString();
        assertThat(body).containsSubsequence("event:thinking", "event:tool_call", "event:tool_result", "event:answer");
        assertThat(body).contains("\"tool\":\"get_player_ranking\"").contains("\"answer\":\"Messi.\"");
    }

    @Test
    void streamMeldetFehlerAlsEvent() throws Exception {
        when(agentService.ask(eq("Frage"), anyList(), any())).thenThrow(new IllegalStateException("kein API-Key"));

        MvcResult result = mvc.perform(post("/agent/stream").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Frage\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(5000);

        assertThat(result.getResponse().getContentAsString()).contains("event:error").contains("kein API-Key");
    }

    @Test
    void streamLehntLeereFrageMit400Ab() throws Exception {
        mvc.perform(post("/agent/stream").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
