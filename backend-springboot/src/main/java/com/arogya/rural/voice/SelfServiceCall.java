package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** No plaintext verification code or clinical text is persisted here. */
@Entity @Table(name="voice_self_service_calls") @Getter @Setter
public class SelfServiceCall {
    @Id private Long jobId;
    @Column(nullable=false) private Long patientId;
    private Long attemptId;
    @Column(length=100) private String codeHash;
    private Instant expiresAt;
    private Instant verifiedAt;
    private int failedChecks;
    private int step;
    private int invalidInputs;
    private int page;
    private String state="VERIFY";
    @Column(length=1000) private String optionIds="";
    private Long selectedSlotId;
    @Column(length=1000) private String slotFingerprint;
    private Long bookedAppointmentId;
    @Version private long version;
}
