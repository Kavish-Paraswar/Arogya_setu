package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name="voice_jobs") @Getter @Setter
public class CallJob {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    private Long patientId;
    private Long doctorId;
    private Long appointmentId;
    private Long followUpTaskId;
    private String purpose;
    private String executionMode;
    private Instant scheduledAt;
    private Instant expiresAt;
    private String state = "PENDING";
    private int attemptCount;
    private int maxAttempts;
    @Column(unique=true, nullable=false) private String deduplicationKey;
    private String appointmentFingerprint;
    private Instant leaseExpiresAt;
    private String leaseToken;
    private String cancellationReason;
    private Instant createdAt;
    @Version private long version;
}

