package com.arogya.rural.service;

import com.arogya.rural.config.FeatureFlags;
import com.arogya.rural.dto.request.AiExplainRequest;
import com.arogya.rural.dto.response.AiExplainResponse;
import com.arogya.rural.dto.response.PreVisitSummaryResponse;
import com.arogya.rural.entity.Appointment;
import com.arogya.rural.entity.Doctor;
import com.arogya.rural.entity.MedicalRecord;
import com.arogya.rural.entity.Patient;
import com.arogya.rural.entity.Prescription;
import com.arogya.rural.entity.User;
import com.arogya.rural.enums.Role;
import com.arogya.rural.exception.ResourceNotFoundException;
import com.arogya.rural.repository.AppointmentRepository;
import com.arogya.rural.repository.DoctorRepository;
import com.arogya.rural.repository.MedicalRecordRepository;
import com.arogya.rural.repository.PatientRepository;
import com.arogya.rural.repository.PrescriptionRepository;
import com.arogya.rural.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AiInsightsServiceTest {

    private FeatureFlags flags;
    private FastApiInsightsClient client;
    private PatientRepository patients;
    private DoctorRepository doctors;
    private MedicalRecordRepository records;
    private PrescriptionRepository prescriptions;
    private AppointmentRepository appointments;
    private AiInsightsService service;

    @BeforeEach
    void setUp() {
        flags = new FeatureFlags();
        client = mock(FastApiInsightsClient.class);
        patients = mock(PatientRepository.class);
        doctors = mock(DoctorRepository.class);
        records = mock(MedicalRecordRepository.class);
        prescriptions = mock(PrescriptionRepository.class);
        appointments = mock(AppointmentRepository.class);
        MedicalRecordQaService documents = new MedicalRecordQaService(
                mock(FastApiMedicalRecordRagClient.class), patients, doctors, records, prescriptions, appointments);
        service = new AiInsightsService(flags, client, documents, patients, doctors, records, prescriptions, appointments);
    }

    @Test
    void explainIsNotFoundWhileFlagIsOff() {
        assertThatThrownBy(() -> service.explain(principal(Role.PATIENT, 44L), request("prescription", 14L)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(client);
    }

    @Test
    void explainSendsOnlyClinicalTextOfOwnPrescription() {
        flags.setExplainEnabled(true);
        Patient patient = patient(12L);
        when(patients.findByUserId(44L)).thenReturn(Optional.of(patient));
        Prescription prescription = new Prescription();
        prescription.setId(14L);
        prescription.setPatient(patient);
        prescription.setMedicines("Paracetamol 500mg");
        prescription.setDosageInstructions("Twice daily");
        when(prescriptions.findById(14L)).thenReturn(Optional.of(prescription));
        when(client.explain(any())).thenReturn(new AiExplainResponse("Take one tablet twice a day."));
        AiExplainRequest request = request("prescription", 14L);
        request.setLanguage("hi");

        AiExplainResponse response = service.explain(principal(Role.PATIENT, 44L), request);

        ArgumentCaptor<FastApiInsightsClient.ExplainPayload> payload = ArgumentCaptor.captor();
        verify(client).explain(payload.capture());
        assertThat(response.getExplanation()).isEqualTo("Take one tablet twice a day.");
        assertThat(payload.getValue()).isEqualTo(new FastApiInsightsClient.ExplainPayload(
                "prescription", "", "", "Paracetamol 500mg", "Twice daily", "hi"));
    }

    @Test
    void explainHidesOtherPatientsRecords() {
        flags.setExplainEnabled(true);
        when(patients.findByUserId(44L)).thenReturn(Optional.of(patient(12L)));
        MedicalRecord someoneElse = new MedicalRecord();
        someoneElse.setId(21L);
        someoneElse.setPatient(patient(99L));
        when(records.findById(21L)).thenReturn(Optional.of(someoneElse));

        assertThatThrownBy(() -> service.explain(principal(Role.PATIENT, 44L), request("record", 21L)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(client);
    }

    @Test
    void explainIsForPatientsOnly() {
        flags.setExplainEnabled(true);
        assertThatThrownBy(() -> service.explain(principal(Role.DOCTOR, 88L), request("record", 21L)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void summaryIsNotFoundWhileFlagIsOff() {
        assertThatThrownBy(() -> service.preVisitSummary(principal(Role.DOCTOR, 88L), 5L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void summaryWithoutRecordsSkipsTheAiService() {
        flags.setPrevisitSummaryEnabled(true);
        Appointment appointment = appointment(doctor(7L), patient(12L));
        when(doctors.findByUserId(88L)).thenReturn(Optional.of(doctor(7L)));
        when(appointments.findByIdWithDetails(5L)).thenReturn(Optional.of(appointment));
        when(records.search(12L, 7L, null, null)).thenReturn(List.of());

        PreVisitSummaryResponse response = service.preVisitSummary(principal(Role.DOCTOR, 88L), 5L);

        assertThat(response.getGeneratedBy()).isEqualTo("none");
        assertThat(response.getBullets()).isEmpty();
        verify(client, never()).summarize(anyList());
    }

    @Test
    void summarySendsDeidentifiedDocumentsForOwnAppointment() {
        flags.setPrevisitSummaryEnabled(true);
        Doctor doctor = doctor(7L);
        Patient patient = patient(12L);
        MedicalRecord record = new MedicalRecord();
        record.setId(21L);
        record.setPatient(patient);
        record.setDoctor(doctor);
        record.setVisitDate(LocalDate.of(2026, 8, 12));
        record.setDiagnosis("Hypertension");
        when(doctors.findByUserId(88L)).thenReturn(Optional.of(doctor));
        when(appointments.findByIdWithDetails(5L)).thenReturn(Optional.of(appointment(doctor, patient)));
        when(records.search(12L, 7L, null, null)).thenReturn(List.of(record));
        when(prescriptions.findByMedicalRecordIdIn(List.of(21L))).thenReturn(List.of());
        PreVisitSummaryResponse expected = new PreVisitSummaryResponse();
        expected.setGeneratedBy("ai");
        when(client.summarize(anyList())).thenReturn(expected);

        assertThat(service.preVisitSummary(principal(Role.DOCTOR, 88L), 5L)).isSameAs(expected);

        ArgumentCaptor<List<FastApiMedicalRecordRagClient.RagDocument>> sent = ArgumentCaptor.captor();
        verify(client).summarize(sent.capture());
        assertThat(sent.getValue()).singleElement().satisfies(document -> assertThat(document.text())
                .contains("Diagnosis: Hypertension").doesNotContain(patient.getUser().getName()));
    }

    @Test
    void summaryRejectsAnotherDoctorsAppointment() {
        flags.setPrevisitSummaryEnabled(true);
        when(doctors.findByUserId(88L)).thenReturn(Optional.of(doctor(7L)));
        when(appointments.findByIdWithDetails(5L)).thenReturn(Optional.of(appointment(doctor(8L), patient(12L))));

        assertThatThrownBy(() -> service.preVisitSummary(principal(Role.DOCTOR, 88L), 5L))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(client);
    }

    private AiExplainRequest request(String kind, Long id) {
        AiExplainRequest request = new AiExplainRequest();
        request.setKind(kind);
        request.setId(id);
        return request;
    }

    private Appointment appointment(Doctor doctor, Patient patient) {
        Appointment appointment = new Appointment();
        appointment.setId(5L);
        appointment.setDoctor(doctor);
        appointment.setPatient(patient);
        return appointment;
    }

    private Doctor doctor(Long id) {
        Doctor doctor = new Doctor();
        doctor.setId(id);
        return doctor;
    }

    private Patient patient(Long id) {
        User user = new User("Synthetic Patient", "patient@example.invalid", "password", Role.PATIENT);
        user.setId(44L);
        Patient patient = new Patient();
        patient.setId(id);
        patient.setUser(user);
        return patient;
    }

    private UserPrincipal principal(Role role, Long id) {
        User user = new User("Test User", "user@example.invalid", "password", role);
        user.setId(id);
        return new UserPrincipal(user);
    }
}
