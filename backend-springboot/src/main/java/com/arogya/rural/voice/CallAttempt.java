package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name="voice_attempts") @Getter @Setter
public class CallAttempt {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    private Long jobId;
    private Long patientId;
    private String executionMode;
    @Column(unique=true) private String providerCallSid;
    private int attemptNumber;
    @Column(unique=true, nullable=false) private String correlation;
    private String transportStatus = "CREATED";
    private String outcome = "NO_RESPONSE";
    private String phone;
    private String language;
    private Instant startedAt;
    private Instant answeredAt;
    private Instant endedAt;
    private Integer durationSeconds;
    private long responseLatencyTotalMs;
    private int measuredResponses;
    private String errorCode;
    private int interactionStep;
    private int reprompts;
    private boolean recipientAcknowledged;
    @Version private long version;
}

