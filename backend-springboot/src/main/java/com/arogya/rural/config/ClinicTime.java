package com.arogya.rural.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * The clinic's wall-clock time (default Asia/Kolkata), used to compare against appointment and slot
 * dates, which are stored as local India dates and times. The server itself may run in UTC.
 *
 * <p>This is deliberately not a {@link Clock} bean: the voice module already injects a UTC Clock by
 * type, and a second Clock bean would make that injection ambiguous.</p>
 */
@Component
public class ClinicTime {

    private final Clock clock;

    @Autowired
    public ClinicTime(@Value("${app.timezone:Asia/Kolkata}") String zone) {
        this(Clock.system(ZoneId.of(zone)));
    }

    public ClinicTime(Clock clock) {
        this.clock = clock;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public ZoneId zone() {
        return clock.getZone();
    }
}
