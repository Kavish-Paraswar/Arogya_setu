package com.arogya.rural.controller;

import com.arogya.rural.entity.Specialization;
import com.arogya.rural.repository.SpecializationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class SpecializationControllerTest {
    @Autowired MockMvc mvc;
    @Autowired SpecializationRepository specializations;

    @Test
    void listIsPublicAndReturnsIdAndName() throws Exception {
        Specialization saved = specializations.findByNameIgnoreCase("Neonatology")
                .orElseGet(() -> specializations.save(new Specialization("Neonatology")));

        mvc.perform(get("/api/specializations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Neonatology")))
                .andExpect(jsonPath("$[*].id", hasItem(saved.getId().intValue())));
    }

    @Test
    void onlyGetIsPublic() throws Exception {
        mvc.perform(post("/api/specializations")).andExpect(status().isUnauthorized());
    }
}
