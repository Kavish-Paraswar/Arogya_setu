package com.arogya.rural.service;

import com.arogya.rural.config.ClinicTime;
import com.arogya.rural.config.FeatureFlags;
import com.arogya.rural.dto.response.AiTriageAssessmentResponse;
import com.arogya.rural.entity.Patient;
import com.arogya.rural.entity.TriageEvent;
import com.arogya.rural.repository.PatientRepository;
import com.arogya.rural.repository.TriageEventRepository;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Records an anonymous triage outcome when the triage trends flag is on. Never fails the triage itself. */
@Slf4j
@Component
@RequiredArgsConstructor
public class TriageEventRecorder {

    private final FeatureFlags flags;
    private final TriageEventRepository events;
    private final PatientRepository patients;
    private final ClinicTime clinicTime;

    public void record(UserPrincipal patientUser, AiTriageAssessmentResponse assessment, String language) {
        if (!flags.isTriageTrendsEnabled() || assessment == null || assessment.getUrgency() == null) {
            return;
        }
        try {
            String village = patients.findByUserId(patientUser.getId()).map(Patient::getVillage).map(String::trim)
                    .filter(value -> !value.isEmpty()).orElse(null);
            events.save(new TriageEvent(clinicTime.today(), limit(village), limit(assessment.getRecommendedSpecialization()),
                    String.valueOf(assessment.getUrgency()), language));
        } catch (RuntimeException exception) {
            log.warn("Could not record anonymous triage event: {}", exception.getClass().getSimpleName());
        }
    }

    private static String limit(String value) {
        return value == null ? null : value.length() > 120 ? value.substring(0, 120) : value;
    }
}
