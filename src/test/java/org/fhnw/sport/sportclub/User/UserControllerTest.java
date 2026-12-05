package org.fhnw.sport.sportclub.User;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AppUserRepository repository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Integer idOf(String username) {
        return repository.findByUsername(username).orElseThrow().getUserID();
    }

    private Integer createUser(String body) throws Exception {
        String json = mvc.perform(post("/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminListetBenutzerOhnePasswortHash() throws Exception {
        mvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username", hasItem("admin")))
                .andExpect(jsonPath("$[0].role").exists())
                .andExpect(content().string(not(org.hamcrest.Matchers.containsString("bcrypt"))))
                .andExpect(content().string(not(org.hamcrest.Matchers.containsString("password"))));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminLegtBenutzerMitRolleAn() throws Exception {
        createUser("{\"username\":\"trainerin\",\"password\":\"geheim123\",\"role\":\"ADMIN\"}");

        AppUser created = repository.findByUsername("trainerin").orElseThrow();
        assertThat(created.getRole()).isEqualTo(Role.ADMIN);
        assertThat(created.getPasswordHash()).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches("geheim123", created.getPasswordHash())).isTrue();
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void ungueltigeOderDoppelteBenutzerWerdenAbgelehnt() throws Exception {
        String[] invalid = {
                "{\"username\":\"ab\",\"password\":\"geheim123\",\"role\":\"USER\"}",          // zu kurz
                "{\"username\":\"<script>\",\"password\":\"geheim123\",\"role\":\"USER\"}",    // Sonderzeichen
                "{\"username\":\"neuling\",\"password\":\"kurz\",\"role\":\"USER\"}",          // Passwort zu kurz
                "{\"username\":\"neuling\",\"password\":\"geheim123\"}"                        // Rolle fehlt
        };
        for (String body : invalid) {
            mvc.perform(post("/users").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").isNotEmpty());
        }
        mvc.perform(post("/users").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ADMIN\",\"password\":\"geheim123\",\"role\":\"USER\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminAendertRolleUndLoeschtBenutzer() throws Exception {
        Integer id = createUser("{\"username\":\"scout\",\"password\":\"geheim123\",\"role\":\"USER\"}");

        mvc.perform(put("/users/" + id + "/role").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
        assertThat(repository.findByUsername("scout").orElseThrow().getRole()).isEqualTo(Role.ADMIN);

        mvc.perform(delete("/users/" + id).with(csrf())).andExpect(status().isNoContent());
        assertThat(repository.findByUsername("scout")).isEmpty();
        mvc.perform(delete("/users/" + id).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminKannSichNichtSelbstAussperren() throws Exception {
        Integer self = idOf("admin");
        mvc.perform(put("/users/" + self + "/role").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"USER\"}"))
                .andExpect(status().isConflict());
        mvc.perform(delete("/users/" + self).with(csrf())).andExpect(status().isConflict());
        assertThat(repository.findByUsername("admin").orElseThrow().getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    @WithMockUser(username = "chef", roles = "ADMIN")
    void letzterAdminBleibtErhalten() throws Exception {
        // "chef" ist kein Benutzer in der DB; "admin" ist der einzige Admin
        mvc.perform(put("/users/" + idOf("admin") + "/role").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"USER\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Der letzte Admin kann nicht entfernt werden"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void userDarfBenutzerverwaltungNichtNutzen() throws Exception {
        mvc.perform(get("/users")).andExpect(status().isForbidden());
        mvc.perform(post("/users").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"hacker\",\"password\":\"geheim123\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/users/" + idOf("user") + "/role").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
    }
}
