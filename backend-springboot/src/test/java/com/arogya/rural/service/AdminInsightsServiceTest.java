package com.arogya.rural.service;

import com.arogya.rural.config.ClinicTime;
import com.arogya.rural.config.FeatureFlags;
import com.arogya.rural.config.InsightsProperties;
import com.arogya.rural.dto.response.AiTriageAssessmentResponse;
import com.arogya.rural.entity.Appointment;
import com.arogya.rural.entity.Doctor;
import com.arogya.rural.entity.DoctorAvailability;
import com.arogya.rural.entity.Patient;
import com.arogya.rural.entity.Specialization;
import com.arogya.rural.entity.TriageEvent;
import com.arogya.rural.entity.User;
import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.enums.Role;
import com.arogya.rural.exception.ResourceNotFoundException;
import com.arogya.rural.repository.AppointmentRepository;
import com.arogya.rural.repository.DoctorAvailabilityRepository;
import com.arogya.rural.repository.PatientRepository;
import com.arogya.rural.repository.TriageEventRepository;
import com.arogya.rural.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

class AdminInsightsServiceTest {

    // Wednesday 2 December 2026 in India; the current week starts Monday 30 November.
    private static final ClinicTime CLINIC = new ClinicTime(
            Clock.fixed(Instant.parse("2026-12-02T06:00:00Z"), ZoneId.of("Asia/Kolkata")));
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);
    private static final LocalDate THIS_WEEK = LocalDate.of(2026, 11, 30);

    private FeatureFlags flags;
    private AppointmentRepository appointments;
    private DoctorAvailabilityRepository availability;
    private TriageEventRepository events;
    private FastApiNoShowClient noShow;
    private AdminInsightsService service;

    @BeforeEach
    void setUp() {
        flags = new FeatureFlags();
        appointments = mock(AppointmentRepository.class);
        availability = mock(DoctorAvailabilityRepository.class);
        events = mock(TriageEventRepository.class);
        noShow = mock(FastApiNoShowClient.class);
        service = new AdminInsightsService(flags, CLINIC, appointments, availability, events, noShow);
    }

    @Test
    void everyInsightIsNotFoundWhileItsFlagIsOff() {
        assertThatThrownBy(() -> service.noShowRisk()).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.villageForecast(4)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.triageTrends(12)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(appointments, availability, events, noShow);
    }

    @Test
    void noShowBuildsProxyLabelsAndPriorRatesWithoutIdentities() {
        flags.setNoShowEnabled(true);
        Patient patient = patient(1L, "Wadi");
        List<Appointment> window = List.of(
                appointment(10L, patient, TODAY.minusDays(30), AppointmentStatus.COMPLETED, null),
                appointment(11L, patient, TODAY.minusDays(20), AppointmentStatus.BOOKED, null),   // proxy: missed
                appointment(12L, patient, TODAY.minusDays(10), AppointmentStatus.CANCELLED, null),
                appointment(13L, patient, TODAY.plusDays(3), AppointmentStatus.BOOKED, "Pimpri"));
        when(appointments.findForInsights(TODAY.minusDays(365), TODAY.plusDays(14))).thenReturn(window);
        when(noShow.score(anyList(), anyList())).thenReturn(new FastApiNoShowClient.ScoreResponse(
                "heuristic", 2, List.of(new FastApiNoShowClient.Score(13L, 0.55, "MEDIUM"))));

        Map<String, Object> result = service.noShowRisk();

        ArgumentCaptor<List<FastApiNoShowClient.Row>> history = ArgumentCaptor.captor();
        ArgumentCaptor<List<FastApiNoShowClient.UpcomingRow>> upcoming = ArgumentCaptor.captor();
        verify(noShow).score(history.capture(), upcoming.capture());
        assertThat(history.getValue()).extracting(FastApiNoShowClient.Row::noShow).containsExactly(false, true);
        assertThat(history.getValue().get(0).firstVisit()).isTrue();
        FastApiNoShowClient.UpcomingRow next = upcoming.getValue().get(0);
        assertThat(next.id()).isEqualTo(13L);
        assertThat(next.priorNoShowRate()).isEqualTo(0.5);
        assertThat(next.priorCancelRate()).isEqualTo(1.0 / 3);
        assertThat(next.firstVisit()).isFalse();
        assertThat(next.specializationId()).isEqualTo(3L);
        assertThat(result.get("method")).isEqualTo("heuristic");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertThat(items).singleElement().satisfies(item -> {
            assertThat(item).containsEntry("appointmentId", 13L).containsEntry("village", "Pimpri").containsEntry("level", "MEDIUM");
            assertThat(item).doesNotContainKey("patient");
        });
    }

    @Test
    void noShowSkipsTheAiServiceWithNothingUpcoming() {
        flags.setNoShowEnabled(true);
        when(appointments.findForInsights(any(), any())).thenReturn(List.of());
        assertThat(service.noShowRisk()).containsEntry("method", "none");
        verify(noShow, never()).score(anyList(), anyList());
    }

    @Test
    void holtFollowsATrendAndNeverGoesNegative() {
        assertThat(AdminInsightsService.holt(new int[]{2, 4, 6, 8, 10, 12}, 2)[0]).isGreaterThan(12);
        assertThat(java.util.Arrays.stream(AdminInsightsService.holt(new int[]{9, 6, 3, 0, 0, 0}, 3)).min().orElseThrow()).isGreaterThanOrEqualTo(0.0);
        assertThat(AdminInsightsService.holt(new int[]{5, 5, 5, 5}, 1)[0]).isEqualTo(5.0);
    }

    @Test
    void forecastUsesConfiguredHistoryAndForecastsZeroWithoutHistory() {
        flags.setDemandForecastEnabled(true);
        InsightsProperties settings = new InsightsProperties();
        settings.getForecast().setHistoryWeeks(6);
        settings.getForecast().setMaxHorizonWeeks(3);
        AdminInsightsService configured = new AdminInsightsService(flags, CLINIC, appointments, availability, events, noShow, settings);
        when(appointments.findForInsights(THIS_WEEK.minusWeeks(6), THIS_WEEK.minusDays(1))).thenReturn(List.of());
        when(availability.findByAvailableDateBetween(THIS_WEEK, THIS_WEEK.plusWeeks(3).minusDays(1)))
                .thenReturn(List.of(slot("Wadi", TODAY)));

        Map<String, Object> result = configured.villageForecast(10); // capped at max-horizon-weeks

        assertThat(result).containsEntry("historyWeeks", 6);
        assertThat((String) result.get("note")).contains("last 6 weeks");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> villages = (List<Map<String, Object>>) result.get("villages");
        assertThat(villages).singleElement().satisfies(village -> {
            assertThat((int[]) village.get("history")).hasSize(6).containsOnly(0);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> forecast = (List<Map<String, Object>>) village.get("forecast");
            assertThat(forecast).hasSize(3).allSatisfy(point -> assertThat(point).containsEntry("expected", 0.0));
        });
    }

    @Test
    void holtUsesTheGivenSmoothing() {
        int[] series = {0, 0, 0, 10};
        assertThat(AdminInsightsService.holt(series, 1, 0.9, 0.3)[0])
                .isGreaterThan(AdminInsightsService.holt(series, 1, 0.1, 0.3)[0]);
    }

    @Test
    void triageAlertThresholdsAreConfigurable() {
        flags.setTriageTrendsEnabled(true);
        List<TriageEvent> recorded = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            recorded.add(new TriageEvent(THIS_WEEK.minusWeeks(1).plusDays(i), "Wadi", "General Medicine", "MEDIUM", "hi"));
        }
        InsightsProperties settings = new InsightsProperties();
        settings.getTrends().setAlertMinCount(10);
        AdminInsightsService configured = new AdminInsightsService(flags, CLINIC, appointments, availability, events, noShow, settings);
        when(events.findByEventDateBetween(any(), any())).thenReturn(recorded);

        Map<String, Object> result = configured.triageTrends(12);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> groups = (List<Map<String, Object>>) result.get("groups");
        assertThat(groups.get(0)).containsEntry("latest", 6).containsEntry("alert", false);
        assertThat((String) result.get("note")).contains("10 or more checks").contains("previous 8 weeks");
    }

    @Test
    void triageTrendWeeksAreBoundedByConfiguration() {
        flags.setTriageTrendsEnabled(true);
        when(events.findByEventDateBetween(any(), any())).thenReturn(List.of());
        // Too few weeks is raised to baseline + 1; too many is capped at max-weeks (default 26).
        assertThat((List<?>) service.triageTrends(1).get("weeks")).hasSize(9);
        assertThat((List<?>) service.triageTrends(-5).get("weeks")).hasSize(9);
        assertThat((List<?>) service.triageTrends(10_000).get("weeks")).hasSize(26);

        InsightsProperties settings = new InsightsProperties();
        settings.getTrends().setMaxWeeks(16);
        settings.getTrends().setBaselineWeeks(4);
        AdminInsightsService configured = new AdminInsightsService(flags, CLINIC, appointments, availability, events, noShow, settings);
        assertThat((List<?>) configured.triageTrends(10_000).get("weeks")).hasSize(16);
        assertThat((List<?>) configured.triageTrends(1).get("weeks")).hasSize(5);
    }

    @Test
    void forecastHorizonIsBounded() {
        flags.setDemandForecastEnabled(true);
        when(appointments.findForInsights(any(), any())).thenReturn(List.of());
        when(availability.findByAvailableDateBetween(any(), any())).thenReturn(List.of(slot("Wadi", TODAY)));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> low = (List<Map<String, Object>>) service.villageForecast(0).get("villages");
        assertThat((List<?>) low.get(0).get("forecast")).hasSize(1);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> high = (List<Map<String, Object>>) service.villageForecast(500).get("villages");
        assertThat((List<?>) high.get(0).get("forecast")).hasSize(8);
    }

    @Test
    void invalidInsightSettingsAreRejected() {
        try (jakarta.validation.ValidatorFactory factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            jakarta.validation.Validator validator = factory.getValidator();
            assertThat(validator.validate(new InsightsProperties())).isEmpty();

            InsightsProperties bad = new InsightsProperties();
            bad.getForecast().setHoltAlpha(0);
            bad.getTrends().setBaselineWeeks(26);
            bad.getNoShow().setLookaheadDays(0);
            assertThat(validator.validate(bad)).extracting(v -> v.getPropertyPath().toString())
                    .contains("forecast.holtAlpha", "trends.windowLargerThanBaseline", "noShow.lookaheadDays");
        }
    }

    @Test
    void forecastComparesExpectedDemandWithPublishedSlots() {
        flags.setDemandForecastEnabled(true);
        Patient patient = patient(1L, null);
        List<Appointment> history = new ArrayList<>();
        long id = 1;
        for (int week = 1; week <= 12; week++) {
            for (int i = 0; i < 4; i++) {
                history.add(appointment(id++, patient, THIS_WEEK.minusWeeks(week).plusDays(1), AppointmentStatus.COMPLETED, "Wadi"));
            }
        }
        history.add(appointment(id, patient, THIS_WEEK.minusWeeks(1), AppointmentStatus.CANCELLED, "Wadi"));
        when(appointments.findForInsights(THIS_WEEK.minusWeeks(12), THIS_WEEK.minusDays(1))).thenReturn(history);
        when(availability.findByAvailableDateBetween(THIS_WEEK, THIS_WEEK.plusWeeks(2).minusDays(1)))
                .thenReturn(List.of(slot("Wadi", TODAY), slot("Wadi", TODAY), slot("wadi ", TODAY.plusDays(7))));

        Map<String, Object> result = service.villageForecast(2);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> villages = (List<Map<String, Object>>) result.get("villages");
        assertThat(villages).singleElement().satisfies(village -> {
            assertThat(village.get("village")).isEqualTo("Wadi");
            assertThat((int[]) village.get("history")).containsOnly(4);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> forecast = (List<Map<String, Object>>) village.get("forecast");
            assertThat(forecast).hasSize(2);
            assertThat(forecast.get(0)).containsEntry("weekStart", "2026-11-30").containsEntry("expected", 4.0)
                    .containsEntry("slots", 2).containsEntry("overCapacity", true);
            assertThat(forecast.get(1)).containsEntry("slots", 1);
        });
    }

    @Test
    void triageTrendsFlagsAnUnusualWeek() {
        flags.setTriageTrendsEnabled(true);
        List<TriageEvent> recorded = new ArrayList<>();
        for (int week = 2; week <= 9; week++) {
            recorded.add(new TriageEvent(THIS_WEEK.minusWeeks(week), "Wadi", "General Medicine", "LOW", "hi"));
        }
        for (int i = 0; i < 6; i++) {
            recorded.add(new TriageEvent(THIS_WEEK.minusWeeks(1).plusDays(i), "Wadi", "General Medicine", "MEDIUM", "hi"));
        }
        recorded.add(new TriageEvent(THIS_WEEK.minusWeeks(1), "Pimpri", "Cardiology", "EMERGENCY", "mr"));
        when(events.findByEventDateBetween(THIS_WEEK.minusWeeks(12), THIS_WEEK.minusDays(1))).thenReturn(recorded);

        Map<String, Object> result = service.triageTrends(12);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> groups = (List<Map<String, Object>>) result.get("groups");
        assertThat(groups.get(0)).containsEntry("village", "Wadi").containsEntry("latest", 6).containsEntry("alert", true);
        assertThat(groups.get(1)).containsEntry("village", "Pimpri").containsEntry("alert", false);
        assertThat((List<?>) result.get("weeks")).hasSize(12);
        assertThat(result.get("urgencyTotals")).isEqualTo(Map.of("EMERGENCY", 1, "LOW", 8, "MEDIUM", 6));
    }

    @Test
    void recorderStoresOnlyAnonymousFieldsAndOnlyWhenEnabled() {
        TriageEventRepository repository = mock(TriageEventRepository.class);
        PatientRepository patients = mock(PatientRepository.class);
        TriageEventRecorder recorder = new TriageEventRecorder(flags, repository, patients, CLINIC);
        AiTriageAssessmentResponse assessment = new AiTriageAssessmentResponse();
        assessment.setUrgency("HIGH");
        assessment.setRecommendedSpecialization("Pediatrics");
        User user = new User("Synthetic", "p@example.invalid", "password", Role.PATIENT);
        user.setId(44L);
        UserPrincipal principal = new UserPrincipal(user);

        recorder.record(principal, assessment, "hi");
        verifyNoInteractions(repository, patients);

        flags.setTriageTrendsEnabled(true);
        when(patients.findByUserId(44L)).thenReturn(Optional.of(patient(1L, " Wadi ")));
        recorder.record(principal, assessment, "hi");
        ArgumentCaptor<TriageEvent> saved = ArgumentCaptor.captor();
        verify(repository).save(saved.capture());
        assertThat(saved.getValue()).extracting(TriageEvent::getEventDate, TriageEvent::getVillage,
                TriageEvent::getSpecialization, TriageEvent::getUrgency, TriageEvent::getLanguage)
                .containsExactly(TODAY, "Wadi", "Pediatrics", "HIGH", "hi");
    }

    @Test
    void recorderNeverBreaksTriage() {
        flags.setTriageTrendsEnabled(true);
        PatientRepository patients = mock(PatientRepository.class);
        when(patients.findByUserId(any())).thenThrow(new IllegalStateException("db down"));
        TriageEventRecorder recorder = new TriageEventRecorder(flags, mock(TriageEventRepository.class), patients, CLINIC);
        AiTriageAssessmentResponse assessment = new AiTriageAssessmentResponse();
        assessment.setUrgency("LOW");
        User user = new User("Synthetic", "p@example.invalid", "password", Role.PATIENT);
        user.setId(44L);
        recorder.record(new UserPrincipal(user), assessment, "en");
    }

    private Patient patient(Long id, String village) {
        Patient patient = new Patient();
        patient.setId(id);
        patient.setVillage(village);
        return patient;
    }

    private Appointment appointment(Long id, Patient patient, LocalDate date, AppointmentStatus status, String village) {
        User user = new User("Dr. Synthetic", "d@example.invalid", "password", Role.DOCTOR);
        Specialization specialization = new Specialization("General Medicine");
        specialization.setId(3L);
        Doctor doctor = new Doctor(user, specialization);
        doctor.setId(7L);
        Appointment appointment = new Appointment();
        appointment.setId(id);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(date);
        appointment.setAppointmentTime(LocalTime.of(10, 0));
        appointment.setStatus(status);
        appointment.setVillage(village);
        return appointment;
    }

    private DoctorAvailability slot(String village, LocalDate date) {
        DoctorAvailability slot = new DoctorAvailability();
        slot.setVillage(village);
        slot.setAvailableDate(date);
        return slot;
    }
}
