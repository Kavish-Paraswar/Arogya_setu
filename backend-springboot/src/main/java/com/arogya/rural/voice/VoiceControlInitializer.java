package com.arogya.rural.voice;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ensures the singleton calling-control row exists (migration 003 seeds it, but
 * databases whose tables were created by Hibernate lack it). The row starts disabled;
 * an administrator still switches calling on.
 */
@Component @RequiredArgsConstructor
public class VoiceControlInitializer implements ApplicationRunner {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(VoiceControlInitializer.class);
    private final JdbcTemplate jdbc;

    @Override public void run(ApplicationArguments args) {
        try {
            int inserted=jdbc.update("INSERT INTO voice_control (id,enabled,reserved_today,version) "
                    +"SELECT 1,false,0,0 WHERE NOT EXISTS (SELECT 1 FROM voice_control WHERE id=1)");
            if (inserted>0) LOG.info("Created disabled calling control row");
        } catch (RuntimeException e) {
            LOG.warn("Calling control row not initialized: {}", e.getClass().getSimpleName());
        }
    }
}
