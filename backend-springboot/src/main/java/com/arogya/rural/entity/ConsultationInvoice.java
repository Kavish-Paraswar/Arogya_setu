package com.arogya.rural.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
@Entity @Table(name="consultation_invoices") @Getter @Setter @NoArgsConstructor
public class ConsultationInvoice {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="appointment_id",nullable=false,unique=true) @com.fasterxml.jackson.annotation.JsonIgnore
    private Appointment appointment;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="doctor_id",nullable=false) @com.fasterxml.jackson.annotation.JsonIgnore
    private Doctor doctor;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="patient_id",nullable=false) @com.fasterxml.jackson.annotation.JsonIgnore
    private Patient patient;
    @Column(unique=true,nullable=false) private String invoiceNumber;
    private String doctorProviderIdSnapshot;
    @Column(precision=10,scale=2) private java.math.BigDecimal consultationFeeSnapshot;
    @Column(precision=10,scale=2) private java.math.BigDecimal amount;
    private String paymentStatus = "unpaid";
    private LocalDateTime generatedAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();
}
