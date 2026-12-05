package org.fhnw.sport.sportclub.Skill;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class SkillControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private SkillRepository repository;

    @Test
    void getSkillsLiefertAlleSkills() throws Exception {
        mvc.perform(get("/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6));
    }

    @Test
    void getSkillLiefertVorhandenenSkill() throws Exception {
        Skill attack = repository.findAll().stream()
                .filter(skill -> skill.getSkill() == SkillType.Attack)
                .findFirst()
                .orElseThrow();

        mvc.perform(get("/skills/" + attack.getSkillID()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skill").value("Attack"));
    }

    @Test
    void getSkillMitUnbekannterIdWirdMit404Abgelehnt() throws Exception {
        mvc.perform(get("/skills/-1"))
                .andExpect(status().isNotFound());
    }
}
