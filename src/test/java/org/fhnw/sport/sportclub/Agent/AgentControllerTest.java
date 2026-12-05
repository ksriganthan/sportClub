package org.fhnw.sport.sportclub.Agent;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// AgentService ist gemockt: die Tests rufen nie die echte API auf und brauchen keinen Schluessel
@SpringBootTest
@AutoConfigureMockMvc
class AgentControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AgentService agentService;

    @Test
    void frageWirdBeantwortet() throws Exception {
        when(agentService.ask("Wer ist der beste Spieler?"))
                .thenReturn(new AgentAnswer("Messi.", List.of(AgentTools.PLAYER_RANKING)));

        mvc.perform(post("/agent/ask").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Wer ist der beste Spieler?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Messi."))
                .andExpect(jsonPath("$.toolCalls[0]").value(AgentTools.PLAYER_RANKING));
    }

    @Test
    void leereFrageWirdMit400Abgelehnt() throws Exception {
        mvc.perform(post("/agent/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void zuLangeFrageWirdMit400Abgelehnt() throws Exception {
        String question = "x".repeat(AgentController.MAX_QUESTION_LENGTH + 1);
        mvc.perform(post("/agent/ask").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + question + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fehlerImAgentenFuehrtZu503() throws Exception {
        when(agentService.ask("Frage")).thenThrow(new IllegalStateException("kein API-Key"));

        mvc.perform(post("/agent/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"Frage\"}"))
                .andExpect(status().isServiceUnavailable());
    }
}
