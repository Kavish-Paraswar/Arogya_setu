package com.arogya.rural.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
@Entity @Table(name="doctor_verification_documents") @Getter @Setter @NoArgsConstructor
public class DoctorVerificationDocument {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="doctor_id",nullable=false) @com.fasterxml.jackson.annotation.JsonIgnore
    private Doctor doctor;
    private String documentType;
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String storedFileName;
    private String originalFileName;
    private String mimeType;
    private long fileSize;
    private LocalDateTime uploadedAt = LocalDateTime.now();
}
