package com.arogya.rural.entity;

import com.arogya.rural.enums.AppointmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "appointments",
        uniqueConstraints=@jakarta.persistence.UniqueConstraint(name="uk_appointment_live_slot",columnNames={"doctor_id","appointment_date","appointment_time","active_slot_marker"}),
        indexes = {
                @Index(name = "idx_appointments_doctor", columnList = "doctor_id"),
                @Index(name = "idx_appointments_patient", columnList = "patient_id"),
                @Index(name = "idx_appointments_date", columnList = "appointment_date"),
                @Index(name = "idx_appointments_status", columnList = "status")
        }
)
@org.hibernate.annotations.Check(constraints="(status <> 'cancelled' and active_slot_marker is not null and active_slot_marker = 1) or (status = 'cancelled' and active_slot_marker is null)")
public class Appointment {
    @Column(name="active_slot_marker")
    private Integer activeSlotMarker = 1;
    @jakarta.persistence.PreUpdate
    public void maintainSlotInvariant() { activeSlotMarker = status == AppointmentStatus.CANCELLED ? null : 1; }


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate appointmentDate;

    @Column(name = "appointment_time", nullable = false)
    private LocalTime appointmentTime;

    @Column(nullable = false, length = 20)
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    private String reason;
    private String state;
    private String district;
    private String taluka;
    private String village;
    private java.time.LocalDateTime createdAt;
    @jakarta.persistence.PrePersist
    public void onCreate() { createdAt = java.time.LocalDateTime.now(); maintainSlotInvariant(); }

}
