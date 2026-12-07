package com.arogya.rural.config;

import com.arogya.rural.entity.Specialization;
import com.arogya.rural.repository.SpecializationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Seeds the standard specializations into an empty table so a fresh deployment can register doctors
 * against real IDs and the AI symptom checker has specializations to route to. Does nothing once any
 * specialization exists. The order matches frontend/src/data/specializations.js, so on an empty table
 * the generated IDs (1-6) line up with the frontend's bundled fallback list.
 */
@Component @RequiredArgsConstructor @org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class SpecializationSeeder implements ApplicationRunner {
    static final List<String> DEFAULTS = List.of("Cardiology", "Neurology", "Pediatrics", "Orthopedics", "Dermatology", "General Medicine");
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(SpecializationSeeder.class);
    private final SpecializationRepository specializations;

    @Override @Transactional
    public void run(ApplicationArguments args) {
        if (specializations.count() > 0) return;
        DEFAULTS.forEach(name -> specializations.save(new Specialization(name)));
        LOG.info("Seeded {} default specializations", DEFAULTS.size());
    }
}
