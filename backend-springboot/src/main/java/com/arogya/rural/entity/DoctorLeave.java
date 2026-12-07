package com.arogya.rural.entity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="doctor_leave") @Getter @Setter @NoArgsConstructor
public class DoctorLeave {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="doctor_id",nullable=false) private Doctor doctor;
    private java.time.LocalDate fromDate;
    private java.time.LocalDate toDate;
    private String reason;
    private Long createdBy;
    private java.time.LocalDateTime createdAt=java.time.LocalDateTime.now();
}
