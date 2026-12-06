package com.arogya.rural.service;

import com.arogya.rural.config.ClinicTime;
import com.arogya.rural.dto.request.CreateAppointmentRequest;
import com.arogya.rural.entity.Patient;
import com.arogya.rural.entity.User;
import com.arogya.rural.enums.Role;
import com.arogya.rural.exception.BadRequestException;
import com.arogya.rural.exception.ResourceNotFoundException;
import com.arogya.rural.mapper.ResponseMapper;
import com.arogya.rural.repository.AppointmentRepository;
import com.arogya.rural.repository.DoctorAvailabilityRepository;
import com.arogya.rural.repository.DoctorRepository;
import com.arogya.rural.repository.NotificationRepository;
import com.arogya.rural.repository.PatientRepository;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.voice.VoiceWorkflow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AppointmentClinicTimeTest {

    // 23:00 UTC on 5 Dec 2026 is 04:30 on 6 Dec 2026 in India.
    private static final Clock FIXED_INDIA = Clock.fixed(Instant.parse("2026-12-05T23:00:00Z"), ZoneId.of("Asia/Kolkata"));

    private PatientRepository patientRepository;
    private DoctorRepository doctorRepository;
    private AppointmentService service;

    @BeforeEach
    void setUp() {
        patientRepository = mock(PatientRepository.class);
        doctorRepository = mock(DoctorRepository.class);
        service = new AppointmentService(mock(AppointmentRepository.class), patientRepository, doctorRepository,
                mock(DoctorAvailabilityRepository.class), mock(NotificationRepository.class), mock(ResponseMapper.class),
                mock(InvoiceService.class), mock(VoiceWorkflow.class), new ClinicTime(FIXED_INDIA));
        Patient patient = new Patient();
        patient.setId(7L);
        when(patientRepository.findByUserId(any())).thenReturn(Optional.of(patient));
        when(patientRepository.findById(7L)).thenReturn(Optional.empty());
    }

    @Test
    void clinicTimeReportsIndiaDate() {
        assertThat(new ClinicTime(FIXED_INDIA).today()).isEqualTo(LocalDate.of(2026, 12, 6));
    }

    @Test
    void slotEarlierTodayInIndiaIsRejectedEvenThoughServerUtcDateIsYesterday() {
        assertThatThrownBy(() -> service.bookAppointment(patient(), request(LocalDate.of(2026, 12, 6), LocalTime.of(3, 0))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past");
    }

    @Test
    void slotLaterTodayInIndiaPassesThePastCheck() {
        // Passes the time check, then stops at the (mocked) missing patient lookup.
        assertThatThrownBy(() -> service.bookAppointment(patient(), request(LocalDate.of(2026, 12, 6), LocalTime.of(10, 0))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private CreateAppointmentRequest request(LocalDate date, LocalTime time) {
        CreateAppointmentRequest request = new CreateAppointmentRequest();
        request.setDoctorId(3L);
        request.setAppointmentDate(date);
        request.setAppointmentTime(time);
        return request;
    }

    private UserPrincipal patient() {
        User user = new User("Patient", "patient@example.com", "password", Role.PATIENT);
        user.setId(1L);
        return new UserPrincipal(user);
    }
}
