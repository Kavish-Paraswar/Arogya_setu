package com.arogya.rural.voice;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.*;

@Entity @Table(name="voice_proposals") @Getter @Setter
public class VoiceProposal {
    @Id private String id;
    private String conversationId;
    private Long patientId;
    private Long appointmentId;
    private Long doctorId;
    private Long slotId;
    private String sourceFingerprint;
    private String slotFingerprint;
    private LocalDate targetDate;
    private LocalTime targetTime;
    @Column(length=500) private String location;
    private Instant expiresAt;
    private String state = "PENDING";
    private Instant confirmedAt;
    @Version private long version;
}
