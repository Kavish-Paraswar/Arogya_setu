package com.arogya.rural.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * One anonymous symptom-check outcome, recorded only when features.triage-trends-enabled is true.
 * Deliberately holds no patient id, no symptom text and no time of day.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "triage_events", indexes = @Index(name = "idx_triage_event_date", columnList = "event_date"))
public class TriageEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;

    @Column(length = 120)
    private String village;

    @Column(length = 120)
    private String specialization;

    @Column(length = 20, nullable = false)
    private String urgency;

    @Column(length = 10)
    private String language;

    public TriageEvent(LocalDate eventDate, String village, String specialization, String urgency, String language) {
        this.eventDate = eventDate;
        this.village = village;
        this.specialization = specialization;
        this.urgency = urgency;
        this.language = language;
    }
}
