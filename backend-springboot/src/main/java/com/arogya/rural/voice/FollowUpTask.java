package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name="voice_followups") @Getter @Setter
public class FollowUpTask {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    private Long patientId;
    private Long doctorId;
    private Long createdBy;
    private Long sourceMedicalRecordId;
    private Long sourceAppointmentId;
    @Column(unique=true, length=64) private String approvalKey;
    private Instant dueAt;
    @Column(length=500) private String approvedMessage;
    private String status = "SCHEDULED";
    private Instant createdAt;
    @Version private long version;
}

