package com.arogya.rural.voice;

import com.arogya.rural.entity.*;
import com.arogya.rural.enums.Role;
import com.arogya.rural.repository.*;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import java.time.*;
import java.math.BigDecimal;

@Component @Profile("voice-demo") @RequiredArgsConstructor
public class VoiceDemoBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final SpecializationRepository specializations;
    private final AppointmentRepository appointments;
    private final DoctorAvailabilityRepository availability;
    private final PasswordEncoder passwords;
    private final VoicePreferenceService preferences;
    private final VoiceWorkflow workflow;
    private final VoiceControlRepository controls;
    private final VoiceSettings settings;
    @Value("${spring.datasource.url}") private String database;
    @Override @Transactional public void run(ApplicationArguments args) {
        if(!database.equals("jdbc:mysql://127.0.0.1:13307/voice_agent_demo?serverTimezone=UTC") || !settings.simulationAllowed())
            throw new IllegalStateException("Demo requires isolated loopback database and mock provider");
        if(users.findByEmailIgnoreCase("voice.patient@example.test").isPresent()) return;
        var patientUser=users.save(new User("Synthetic Voice Patient","voice.patient@example.test",passwords.encode("VoiceDemo2026!"),Role.PATIENT));
        var patient=patients.save(new Patient(patientUser));
        var doctorUser=users.save(new User("Synthetic Voice Doctor","voice.doctor@example.test",passwords.encode("VoiceDemo2026!"),Role.DOCTOR));
        var doctor=new Doctor(doctorUser,specializations.save(new Specialization("General Medicine")));doctor.setVerificationStatus("verified");doctor.setInternalRegistrationId("SYNTHETIC-VOICE-DOCTOR");doctor.setConsultationFee(BigDecimal.ZERO);doctor=doctors.save(doctor);
        users.save(new User("Synthetic Voice Admin","voice.admin@example.test",passwords.encode("VoiceDemo2026!"),Role.ADMIN));
        var control=new VoiceControl();control.setId(1L);control.setEnabled(true);controls.save(control);
        var principal=new UserPrincipal(patientUser);
        preferences.update(principal,new VoicePreferenceService.Update("+14155552671","mr","Asia/Kolkata",LocalTime.MIDNIGHT,LocalTime.of(23,59),true));
        preferences.simulateVerification(principal);
        LocalDate date=LocalDate.now(ZoneId.of("Asia/Kolkata"));
        var appointment=new Appointment();appointment.setPatient(patient);appointment.setDoctor(doctor);appointment.setAppointmentDate(date.plusDays(1));appointment.setAppointmentTime(LocalTime.of(9,0));appointment.setVillage("Synthetic Village");appointments.save(appointment);
        var slot=new DoctorAvailability();slot.setDoctor(doctor);slot.setAvailableDate(date.plusDays(2));slot.setStartTime(LocalTime.of(10,0));slot.setEndTime(LocalTime.of(10,30));slot.setVillage("Synthetic Village");availability.save(slot);
        workflow.appointmentChanged(appointment,false);
        workflow.createFollowup(patient.getId(),doctor.getId(),doctorUser.getId(),date,"Synthetic approved follow-up. No real patient information.",appointment.getId(),null);
    }
}
