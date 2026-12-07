package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name = "voice_audit") @Getter @Setter
public class VoiceAudit {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private Long patientId;
    private Long actorId;
    private String action;
    private String reference;
    private Instant createdAt;
}
