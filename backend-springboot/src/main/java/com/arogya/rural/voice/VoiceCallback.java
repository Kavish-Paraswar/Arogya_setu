package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name="voice_callbacks") @Getter @Setter
public class VoiceCallback {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    private Long patientId;
    private Long doctorId;
    @Column(unique=true) private Long attemptId;
    private Long assignedUserId;
    private String reason;
    private String status = "OPEN";
    private Instant requestedAt;
    private Instant resolvedAt;
    @Column(length=500) private String resolutionNote;
    @Version private long version;
}

