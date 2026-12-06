package com.arogya.rural.service;

import com.arogya.rural.config.FeatureFlags;
import com.arogya.rural.dto.request.AiExplainRequest;
import com.arogya.rural.dto.response.AiExplainResponse;
import com.arogya.rural.dto.response.PreVisitSummaryResponse;
import com.arogya.rural.entity.Appointment;
import com.arogya.rural.entity.MedicalRecord;
import com.arogya.rural.entity.Prescription;
import com.arogya.rural.enums.Role;
import com.arogya.rural.exception.BadRequestException;
import com.arogya.rural.exception.ResourceNotFoundException;
import com.arogya.rural.repository.AppointmentRepository;
import com.arogya.rural.repository.DoctorRepository;
import com.arogya.rural.repository.MedicalRecordRepository;
import com.arogya.rural.repository.PatientRepository;
import com.arogya.rural.repository.PrescriptionRepository;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Opt-in AI helpers (features.explain-enabled, features.previsit-summary-enabled). Both are read-only:
 * they never change a record, prescription or appointment.
 */
@Service
@RequiredArgsConstructor
public class AiInsightsService {

    private final FeatureFlags flags;
    private final FastApiInsightsClient client;
    private final MedicalRecordQaService documents;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final AppointmentRepository appointmentRepository;

    /** A patient asks for a plain-language explanation of one of their own records or prescriptions. */
    @Transactional(readOnly = true)
    public AiExplainResponse explain(UserPrincipal currentUser, AiExplainRequest request) {
        FeatureFlags.require(flags.isExplainEnabled());
        if (currentUser == null || currentUser.getRole() != Role.PATIENT) {
            throw new AccessDeniedException("Only patients can request explanations of their records");
        }
        Long patientId = patientRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new BadRequestException("Patient profile not found")).getId();
        String language = request.getLanguage() == null ? "en" : request.getLanguage();

        if ("prescription".equals(request.getKind())) {
            Prescription prescription = prescriptionRepository.findById(request.getId())
                    .filter(p -> p.getPatient() != null && Objects.equals(p.getPatient().getId(), patientId))
                    .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
            return client.explain(new FastApiInsightsClient.ExplainPayload("prescription", "", "",
                    text(prescription.getMedicines()), text(prescription.getDosageInstructions()), language));
        }
        MedicalRecord record = medicalRecordRepository.findById(request.getId())
                .filter(r -> r.getPatient() != null && Objects.equals(r.getPatient().getId(), patientId))
                .orElseThrow(() -> new ResourceNotFoundException("Medical record not found"));
        return client.explain(new FastApiInsightsClient.ExplainPayload("record",
                text(record.getDiagnosis()), text(record.getTreatment()), "", "", language));
    }

    /** The appointment's doctor gets a short summary of the records they can already see for this patient. */
    @Transactional(readOnly = true)
    public PreVisitSummaryResponse preVisitSummary(UserPrincipal currentUser, Long appointmentId) {
        FeatureFlags.require(flags.isPrevisitSummaryEnabled());
        if (currentUser == null || currentUser.getRole() != Role.DOCTOR) {
            throw new AccessDeniedException("Only doctors can view visit summaries");
        }
        Long doctorId = doctorRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new BadRequestException("Doctor profile not found")).getId();
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        if (!Objects.equals(appointment.getDoctor().getId(), doctorId)) {
            throw new AccessDeniedException("You can only view summaries for your own appointments");
        }
        // Same scope as record Q&A: only records this doctor wrote for this patient.
        List<MedicalRecord> records = medicalRecordRepository.search(appointment.getPatient().getId(), doctorId, null, null);
        if (records.isEmpty()) {
            return new PreVisitSummaryResponse();
        }
        return client.summarize(documents.buildDocuments(records));
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }
}
