package com.arogya.rural.controller;

import com.arogya.rural.config.FeatureFlags;
import com.arogya.rural.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class FeatureControllerTest {
    @Autowired MockMvc mvc;

    @Test
    @WithMockUser
    void everyFeatureIsOffByDefault() throws Exception {
        mvc.perform(get("/api/features"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.explain").value(false))
                .andExpect(jsonPath("$.previsitSummary").value(false))
                .andExpect(jsonPath("$.noShow").value(false))
                .andExpect(jsonPath("$.demandForecast").value(false))
                .andExpect(jsonPath("$.triageTrends").value(false))
                .andExpect(jsonPath("$.allergyCheck").value(false));
    }

    @Test
    void requiresSignIn() throws Exception {
        mvc.perform(get("/api/features")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void disabledAdminInsightsAnswerNotFound() throws Exception {
        mvc.perform(get("/api/admin/insights/no-show")).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/forecast/villages")).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/insights/triage-trends")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "PATIENT")
    void adminInsightsAreForAdminsOnly() throws Exception {
        mvc.perform(get("/api/admin/forecast/villages")).andExpect(status().isForbidden());
    }

    @Test
    void requireThrowsNotFoundWhenOff() {
        assertThatThrownBy(() -> FeatureFlags.require(false)).isInstanceOf(ResourceNotFoundException.class);
        assertThatCode(() -> FeatureFlags.require(true)).doesNotThrowAnyException();
    }
}
