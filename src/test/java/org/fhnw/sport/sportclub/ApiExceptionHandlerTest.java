package org.fhnw.sport.sportclub;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fachliche Fehler kommen als Problem Details mit Status und lesbarer Meldung. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApiExceptionHandlerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @WithMockUser
    void unbekannteEntitaetenLiefern404MitMeldung() throws Exception {
        for (String path : new String[]{"/players/-1", "/teams/-1", "/coaches/-1", "/stadiums/-1", "/skills/-1"}) {
            mvc.perform(get(path))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("not found")));
        }
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void abgelehnterTransferNenntDenGrund() throws Exception {
        // Spieler 1 ins eigene Team (Barcelona = erstes Team) ist nicht erlaubt -> 409 mit Begruendung
        String body = mvc.perform(get("/teams")).andReturn().getResponse().getContentAsString();
        Integer teamId = com.jayway.jsonpath.JsonPath.read(body, "$[0].teamID");
        Integer playerId = com.jayway.jsonpath.JsonPath.read(body, "$[0].players[0].playerID");

        mvc.perform(post("/players/" + playerId + "/transfer").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetTeamId\":" + teamId + ",\"fee\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Transfer ins eigene Team ist nicht erlaubt"));

        mvc.perform(post("/players/" + playerId + "/transfer").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetTeamId\":" + teamId + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Abloesesumme fehlt oder ist negativ"));
    }
}
