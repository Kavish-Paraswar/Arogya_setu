package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** No speech, clinical history, or raw authorization token is persisted. */
@Entity @Table(name="voice_conversations") @Getter @Setter
public class VoiceConversation {
    @Id private String id;
    @Column(nullable=false, unique=true, length=64) private String tokenHash;
    @Column(nullable=false, unique=true) private Long attemptId;
    private Long patientId;
    private String providerCallSid;
    private String purpose;
    private String language;
    private String assurance = "RECIPIENT_ACKNOWLEDGED";
    private String state = "ISSUED";
    private Instant expiresAt;
    private int toolCalls;
    private int turnNumber;
    private int lastMeasuredTurn;
    @Version private long version;
}
