package org.fhnw.sport.sportclub.User;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityTest {

    private static final String TRANSFER = "/players/-1/transfer";
    private static final String TRANSFER_BODY = "{\"targetTeamId\":1,\"fee\":1}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AppUserRepository repository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // ---------- Authentifizierung ----------

    @Test
    void apiOhneAnmeldungLiefert401() throws Exception {
        mvc.perform(get("/players").accept(MediaType.APPLICATION_JSON)).andExpect(status().isUnauthorized());
    }

    @Test
    void seiteOhneAnmeldungLeitetZumLoginUm() throws Exception {
        mvc.perform(get("/").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login.html"));
    }

    @Test
    void loginSeiteUndCsrfTokenSindOeffentlich() throws Exception {
        mvc.perform(get("/login.html")).andExpect(status().isOk());
        mvc.perform(get("/auth/csrf")).andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void adminKannSichAnmelden() throws Exception {
        mvc.perform(formLogin("/login").user("admin").password("admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(authenticated().withUsername("admin").withRoles("ADMIN"));
    }

    @Test
    void userKannSichAnmelden() throws Exception {
        mvc.perform(formLogin("/login").user("user").password("user"))
                .andExpect(status().isOk())
                .andExpect(authenticated().withUsername("user").withRoles("USER"));
    }

    @Test
    void falschesPasswortWirdAbgelehnt() throws Exception {
        mvc.perform(formLogin("/login").user("admin").password("falsch"))
                .andExpect(status().isUnauthorized())
                .andExpect(unauthenticated());
        mvc.perform(formLogin("/login").user("niemand").password("admin"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwoerterSindGehasht() {
        AppUser admin = repository.findByUsername("admin").orElseThrow();
        assertThat(admin.getPasswordHash()).startsWith("{bcrypt}").doesNotContain("admin");
        assertThat(passwordEncoder.matches("admin", admin.getPasswordHash())).isTrue();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void meLiefertBenutzerRollenUndCsrfToken() throws Exception {
        mvc.perform(get("/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$.csrf.headerName").value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.csrf.token").isNotEmpty());
    }

    // ---------- Autorisierung ----------

    @Test
    @WithMockUser(roles = "USER")
    void userDarfLesen() throws Exception {
        mvc.perform(get("/players")).andExpect(status().isOk());
        mvc.perform(get("/stats/teams")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "USER")
    void userDarfNichtsAendern() throws Exception {
        mvc.perform(post(TRANSFER).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(TRANSFER_BODY))
                .andExpect(status().isForbidden());
        mvc.perform(put("/stadiums/1").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "USER")
    void userDarfKeineAdminWerkzeuge() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isForbidden());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminDarfAendernUndAdminWerkzeuge() throws Exception {
        // Kommt an der Sicherheit vorbei bis zum Controller: unbekannter Spieler -> 404
        mvc.perform(post(TRANSFER).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(TRANSFER_BODY))
                .andExpect(status().isNotFound());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void postOhneCsrfTokenWirdAbgelehnt() throws Exception {
        mvc.perform(post(TRANSFER).contentType(MediaType.APPLICATION_JSON).content(TRANSFER_BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void abmeldenFunktioniert() throws Exception {
        mvc.perform(post("/logout").with(csrf())).andExpect(status().isOk());
    }
}
