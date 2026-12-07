package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.*;

@Entity @Table(name = "voice_preferences") @Getter @Setter
public class VoicePreference {
    @Id private Long patientId;
    @Column(length = 20) private String phone;
    @Column(nullable = false, length = 8) private String language = "en";
    @Column(nullable = false, length = 64) private String timezone = "Asia/Kolkata";
    @Column(nullable = false) private LocalTime windowStart = LocalTime.of(9, 0);
    @Column(nullable = false) private LocalTime windowEnd = LocalTime.of(18, 0);
    private boolean consent;
    private Instant consentAt;
    private String consentVersion;
    private String consentSource;
    private Instant optedOutAt;
    private Instant verifiedAt;
    private String verificationMethod;
    private Instant updatedAt;
    @Version private long version;
}
