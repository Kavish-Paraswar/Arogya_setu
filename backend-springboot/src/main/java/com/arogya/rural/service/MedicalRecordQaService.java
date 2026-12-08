package com.arogya.rural.service;

import com.arogya.rural.dto.request.MedicalRecordQuestionRequest;
import com.arogya.rural.dto.response.MedicalRecordQaResponse;
import com.arogya.rural.entity.Doctor;
import com.arogya.rural.entity.MedicalRecord;
import com.arogya.rural.entity.Patient;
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
import com.arogya.rural.config.AiLimitsProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MedicalRecordQaService {

    static final String TRUNCATED_MARKER = "\n[truncated]";

    private final FastApiMedicalRecordRagClient ragClient;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final AppointmentRepository appointmentRepository;
    private final int maxDocuments;
    private final int maxDocumentChars;

    @Autowired
    public MedicalRecordQaService(FastApiMedicalRecordRagClient ragClient, PatientRepository patientRepository,
                                  DoctorRepository doctorRepository, MedicalRecordRepository medicalRecordRepository,
                                  PrescriptionRepository prescriptionRepository,
                                  AppointmentRepository appointmentRepository, AiLimitsProperties limits) {
        this.ragClient = ragClient;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.appointmentRepository = appointmentRepository;
        this.maxDocuments = limits.getRag().getMaxDocuments();
        this.maxDocumentChars = limits.getRag().getMaxDocumentChars();
    }

    /** Default limits; used by unit tests. */
    public MedicalRecordQaService(FastApiMedicalRecordRagClient ragClient, PatientRepository patientRepository,
                                  DoctorRepository doctorRepository, MedicalRecordRepository medicalRecordRepository,
                                  PrescriptionRepository prescriptionRepository,
                                  AppointmentRepository appointmentRepository) {
        this(ragClient, patientRepository, doctorRepository, medicalRecordRepository, prescriptionRepository,
                appointmentRepository, new AiLimitsProperties());
    }

    @Transactional(readOnly = true)
    public MedicalRecordQaResponse ask(
            UserPrincipal currentUser,
            Long patientId,
            MedicalRecordQuestionRequest request
    ) {
        Doctor doctor = resolveDoctor(currentUser);
        Patient patient = patientRepository.findByIdWithUser(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        ensureDoctorCanAccessPatient(doctor.getId(), patient.getId());

        String question = normalizeQuestion(request.getQuestion());
        List<MedicalRecord> records = medicalRecordRepository.search(patient.getId(), doctor.getId(), null, null);
        if (records.isEmpty()) {
            throw new ResourceNotFoundException("No medical records are available for this patient");
        }

        List<FastApiMedicalRecordRagClient.RagDocument> documents = buildDocuments(records);
        if (documents.isEmpty()) {
            throw new ResourceNotFoundException("No medical record content is available for this patient");
        }

        return ragClient.ask(patient.getId(), question, documents);
    }

    private Doctor resolveDoctor(UserPrincipal currentUser) {
        if (currentUser == null || currentUser.getRole() != Role.DOCTOR) {
            throw new AccessDeniedException("Only doctors can ask questions about medical records");
        }

        return doctorRepository.findByUserIdWithDetails(currentUser.getId())
                .orElseThrow(() -> new BadRequestException("Doctor profile not found"));
    }

    private void ensureDoctorCanAccessPatient(Long doctorId, Long patientId) {
        boolean hasRecord = medicalRecordRepository.existsByDoctorIdAndPatientId(doctorId, patientId);
        boolean hasAppointment = appointmentRepository.existsByDoctorIdAndPatientId(doctorId, patientId);
        if (!hasRecord && !hasAppointment) {
            throw new AccessDeniedException("Doctor is not authorized to access this patient's medical records");
        }
    }

    /**
     * Builds de-identified documents for the AI service: no patient or doctor names are included,
     * because answering record questions does not need them. Prescriptions load in one query.
     * Records arrive newest first; at most ai.rag.max-documents documents are sent (older ones are left out)
     * and text longer than ai.rag.max-document-chars is cut with a "[truncated]" marker.
     */
    List<FastApiMedicalRecordRagClient.RagDocument> buildDocuments(List<MedicalRecord> records) {
        List<Long> recordIds = records.stream().map(MedicalRecord::getId).toList();
        Map<Long, List<Prescription>> prescriptionsByRecord = prescriptionRepository.findByMedicalRecordIdIn(recordIds)
                .stream()
                .sorted(java.util.Comparator.comparing(Prescription::getId))
                .collect(java.util.stream.Collectors.groupingBy(
                        prescription -> prescription.getMedicalRecord().getId(),
                        LinkedHashMap::new,
                        java.util.stream.Collectors.toList()));

        List<FastApiMedicalRecordRagClient.RagDocument> documents = new ArrayList<>();
        for (MedicalRecord record : records) {
            documents.add(medicalRecordDocument(record));
            for (Prescription prescription : prescriptionsByRecord.getOrDefault(record.getId(), List.of())) {
                documents.add(prescriptionDocument(record, prescription));
            }
        }
        return documents.stream().limit(maxDocuments).map(this::bounded).toList();
    }

    private FastApiMedicalRecordRagClient.RagDocument bounded(FastApiMedicalRecordRagClient.RagDocument document) {
        String text = document.text();
        if (text.length() <= maxDocumentChars) {
            return document;
        }
        String cut = text.substring(0, Math.max(0, maxDocumentChars - TRUNCATED_MARKER.length())) + TRUNCATED_MARKER;
        return new FastApiMedicalRecordRagClient.RagDocument(document.id(), document.type(), cut, document.metadata());
    }

    private FastApiMedicalRecordRagClient.RagDocument medicalRecordDocument(MedicalRecord record) {
        String visitDate = record.getVisitDate() == null ? "" : record.getVisitDate().toString();
        String text = String.join("\n",
                "Medical Visit",
                "Medical Record ID: " + record.getId(),
                "Visit Date: " + valueOrMissing(visitDate),
                "Diagnosis: " + valueOrMissing(record.getDiagnosis()),
                "Treatment: " + valueOrMissing(record.getTreatment()),
                "Notes: " + valueOrMissing(record.getNotes())
        );

        return new FastApiMedicalRecordRagClient.RagDocument(
                "medical-record-" + record.getId(),
                "MEDICAL_RECORD",
                text,
                metadata(record.getPatient().getId(), record.getId(), null, visitDate, "MEDICAL_RECORD")
        );
    }

    private FastApiMedicalRecordRagClient.RagDocument prescriptionDocument(
            MedicalRecord record,
            Prescription prescription
    ) {
        String visitDate = record.getVisitDate() == null ? "" : record.getVisitDate().toString();
        String text = String.join("\n",
                "Prescription",
                "Prescription ID: " + prescription.getId(),
                "Medical Record ID: " + record.getId(),
                "Visit Date: " + valueOrMissing(visitDate),
                "Medicines: " + valueOrMissing(prescription.getMedicines()),
                "Dosage Instructions: " + valueOrMissing(prescription.getDosageInstructions())
        );

        return new FastApiMedicalRecordRagClient.RagDocument(
                "prescription-" + prescription.getId(),
                "PRESCRIPTION",
                text,
                metadata(record.getPatient().getId(), record.getId(), prescription.getId(), visitDate, "PRESCRIPTION")
        );
    }

    private Map<String, Object> metadata(
            Long patientId,
            Long medicalRecordId,
            Long prescriptionId,
            String visitDate,
            String recordType
    ) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("patientId", patientId);
        metadata.put("medicalRecordId", medicalRecordId);
        if (prescriptionId != null) {
            metadata.put("prescriptionId", prescriptionId);
        }
        metadata.put("visitDate", visitDate);
        metadata.put("recordType", recordType);
        return metadata;
    }

    private String normalizeQuestion(String value) {
        String trimmed = trimNullable(value);
        if (trimmed == null || trimmed.length() < 3) {
            throw new BadRequestException("Question must contain at least 3 characters");
        }
        return trimmed;
    }

    private String valueOrMissing(String value) {
        String trimmed = trimNullable(value);
        return trimmed == null ? "Not recorded" : trimmed;
    }

    private String trimNullable(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}
