package org.fhnw.sport.sportclub;

import com.jayway.jsonpath.JsonPath;
import org.fhnw.sport.sportclub.Player.PlayerRepository;
import org.fhnw.sport.sportclub.Team.TeamRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;


import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Spieler anlegen, bearbeiten, loeschen. @Transactional: alles wird zurueckgerollt (StatsServiceTest). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PlayerCrudTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private PlayerRepository playerRepository;

    private Integer teamId() {
        return teamRepository.findAll().stream()
                .filter(t -> t.getName().equals("Getafe CF")).findFirst().orElseThrow().getTeamID();
    }

    private Integer create(String name, String skills) throws Exception {
        String json = mvc.perform(post("/players").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"teamId\":" + teamId() + ",\"skills\":" + skills + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.playerID");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminLegtSpielerMitTeamTrainerUndSkillsAn() throws Exception {
        long before = playerRepository.count();
        Integer id = create("Nachwuchs Talent", "{\"Attack\":70,\"Technic\":75,\"Physic\":60}");

        assertThat(playerRepository.count()).isEqualTo(before + 1);
        var player = playerRepository.findById(id).orElseThrow();
        assertThat(player.getCurrentTeam().getName()).isEqualTo("Getafe CF");
        assertThat(player.getCoach()).isNotNull();
        assertThat(player.getSkills()).hasSize(3);

        // Taucht in der Rangliste mit Summe 205 auf
        mvc.perform(get("/stats/players"))
                .andExpect(jsonPath("$[?(@.name == 'Nachwuchs Talent')].totalSkill").value(org.hamcrest.Matchers.contains(205)));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminBearbeitetNameUndSkills() throws Exception {
        Integer id = create("Alter Name", "{\"Attack\":50,\"Defence\":40}");

        mvc.perform(put("/players/" + id).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Neuer Name\",\"skills\":{\"Attack\":90,\"Mental\":80}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Neuer Name"));

        var player = playerRepository.findById(id).orElseThrow();
        assertThat(player.getName()).isEqualTo("Neuer Name");
        // Defence entfernt, Attack geaendert, Mental neu
        assertThat(player.getSkills()).extracting(ps -> ps.getSkillLevel()).containsExactlyInAnyOrder(90, 80);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminLoeschtSpieler() throws Exception {
        Integer id = create("Kurzzeit Profi", "{\"Attack\":50}");

        mvc.perform(delete("/players/" + id).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/players/" + id)).andExpect(status().isNotFound());
        mvc.perform(delete("/players/" + id).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void ungueltigeEingabenGeben400() throws Exception {
        String[] invalid = {
                "{\"teamId\":" + teamId() + "}",                                                   // Name fehlt
                "{\"name\":\"Ohne Team\"}",                                                         // Team fehlt
                "{\"name\":\"X\",\"teamId\":" + teamId() + ",\"skills\":{\"Attack\":101}}",          // Level > 100
                "{\"name\":\"X\",\"teamId\":" + teamId() + ",\"imageUrl\":\"javascript:alert(1)\"}"  // fremde Bild-URL
        };
        for (String body : invalid) {
            mvc.perform(post("/players").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").isNotEmpty());
        }
        mvc.perform(post("/players").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"teamId\":-1}"))
                .andExpect(status().isNotFound());
        // Wikimedia-Bilder (upload. und thumb.) sind erlaubt, aehnlich klingende fremde Hosts nicht
        mvc.perform(post("/players").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mit Bild\",\"teamId\":" + teamId()
                                + ",\"imageUrl\":\"https://thumb.wikimedia.org/x/250px-a.jpg\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/players").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"teamId\":" + teamId()
                                + ",\"imageUrl\":\"https://evilwikimedia.org.attacker.com/a.jpg\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "USER")
    void userDarfSpielerNichtAendern() throws Exception {
        mvc.perform(post("/players").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"teamId\":" + teamId() + "}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/players/1").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/players/1").with(csrf())).andExpect(status().isForbidden());
    }
}
