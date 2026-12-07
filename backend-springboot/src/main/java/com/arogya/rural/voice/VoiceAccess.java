package com.arogya.rural.voice;

import com.arogya.rural.enums.Role;
import com.arogya.rural.repository.*;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.service.ProviderGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;

@Service @RequiredArgsConstructor
public class VoiceAccess {
    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final MedicalRecordRepository records;

    public Long patient(UserPrincipal user) {
        if (user == null || user.getRole() != Role.PATIENT) throw new AccessDeniedException("Patient access required");
        return patients.findByUserId(user.getId()).orElseThrow(() -> new AccessDeniedException("Patient profile required")).getId();
    }
    public Long doctor(UserPrincipal user) {
        if (user == null || user.getRole() != Role.DOCTOR) throw new AccessDeniedException("Doctor access required");
        var doctor = doctors.findByUserId(user.getId()).orElseThrow(() -> new AccessDeniedException("Doctor profile required"));
        ProviderGuard.requireActive(doctor);
        return doctor.getId();
    }
    public void requirePatientScope(UserPrincipal user, Long patientId) {
        if (user == null || !user.isEnabled()) throw new AccessDeniedException("Active account required");
        if (user.getRole() == Role.ADMIN) return;
        if (user.getRole() == Role.PATIENT && patient(user).equals(patientId)) return;
        if (user.getRole() == Role.DOCTOR) {
            Long doctorId = doctor(user);
            if (appointments.existsByDoctorIdAndPatientId(doctorId, patientId)
                    || records.existsByDoctorIdAndPatientId(doctorId, patientId)) return;
        }
        throw new AccessDeniedException("Patient access denied");
    }
    public void admin(UserPrincipal user) {
        if (user == null || !user.isEnabled() || user.getRole() != Role.ADMIN) throw new AccessDeniedException("Administrator access required");
    }
}
