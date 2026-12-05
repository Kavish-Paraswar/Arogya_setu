package com.arogya.rural.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "doctors", uniqueConstraints = @jakarta.persistence.UniqueConstraint(name="uk_doctor_council", columnNames={"medical_council_name", "medical_council_registration_number"}))
@Getter
@Setter
@NoArgsConstructor
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "specialization_id", nullable = false)
    private Specialization specialization;


    private String medicalCouncilName;
    private String medicalCouncilRegistrationNumber;
    private String registrationState;
    private Integer registrationYear;
    @Column(nullable=false, columnDefinition="varchar(20) default 'pending'")
    private String verificationStatus = "pending";
    private java.time.LocalDateTime verificationSubmittedAt;
    private java.time.LocalDateTime verifiedAt;
    private Long verifiedBy;
    @Column(length=2000)
    private String verificationNote;
    @Column(length=2000)
    private String rejectionReason;
    private String verificationSourceUrl;
    @Column(unique=true)
    private String internalRegistrationId;
    private String qualification;

    @Column(name = "experience_years")
    private Integer experienceYears;

    @Column(name = "consultation_fee", precision = 10, scale = 2)
    private BigDecimal consultationFee;

    public Doctor(User user, Specialization specialization) {
        this.user = user;
        this.specialization = specialization;
    }
}
