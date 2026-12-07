package com.arogya.rural.service;

import com.arogya.rural.dto.response.ReportSummaryResponse;
import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.repository.AppointmentRepository;
import com.arogya.rural.repository.DoctorRepository;
import com.arogya.rural.repository.MedicalRecordRepository;
import com.arogya.rural.repository.SpecializationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReportServiceTest {

    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);

    private AppointmentRepository appointments;
    private MedicalRecordRepository records;
    private ReportService service;

    @BeforeEach
    void setUp() {
        appointments = mock(AppointmentRepository.class);
        records = mock(MedicalRecordRepository.class);
        SpecializationRepository specializations = mock(SpecializationRepository.class);
        when(specializations.findAllOrdered()).thenReturn(List.of());
        service = new ReportService(appointments, records, specializations, mock(DoctorRepository.class));
        when(records.count()).thenReturn(100L);
        when(appointments.countByStatus(any())).thenReturn(1L);
        when(appointments.countByStatusAndAppointmentDateBetween(any(), any(), any())).thenReturn(2L);
        when(appointments.countByStatusAndAppointmentDateGreaterThanEqual(any(), any())).thenReturn(3L);
        when(appointments.countByStatusAndAppointmentDateLessThanEqual(any(), any())).thenReturn(4L);
        when(records.countByVisitDateBetween(FROM, TO)).thenReturn(20L);
        when(records.countByVisitDateGreaterThanEqual(FROM)).thenReturn(30L);
        when(records.countByVisitDateLessThanEqual(TO)).thenReturn(40L);
    }

    @Test
    void noBoundsKeepsAllTimeCountsAndOmitsRangedRecords() {
        ReportSummaryResponse response = service.summary(null, null);
        assertThat(response.getAppointments()).containsEntry("booked", 1L);
        assertThat(response.getTotalRecords()).isEqualTo(100L);
        assertThat(response.getMedicalRecordsInRange()).isNull();
    }

    @Test
    void bothBoundsUseBetween() {
        ReportSummaryResponse response = service.summary(FROM, TO);
        assertThat(response.getAppointments()).containsEntry("completed", 2L);
        assertThat(response.getMedicalRecordsInRange()).isEqualTo(20L);
        assertThat(response.getTotalRecords()).isEqualTo(100L);
    }

    @Test
    void fromOnlyIsHonoured() {
        ReportSummaryResponse response = service.summary(FROM, null);
        assertThat(response.getAppointments()).containsEntry("cancelled", 3L);
        assertThat(response.getMedicalRecordsInRange()).isEqualTo(30L);
    }

    @Test
    void toOnlyIsHonoured() {
        ReportSummaryResponse response = service.summary(null, TO);
        assertThat(response.getAppointments()).containsEntry("booked", 4L);
        assertThat(response.getMedicalRecordsInRange()).isEqualTo(40L);
    }
}
