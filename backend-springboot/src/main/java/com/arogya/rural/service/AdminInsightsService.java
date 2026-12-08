package com.arogya.rural.service;

import com.arogya.rural.config.ClinicTime;
import com.arogya.rural.config.FeatureFlags;
import com.arogya.rural.config.InsightsProperties;
import com.arogya.rural.entity.Appointment;
import com.arogya.rural.entity.DoctorAvailability;
import com.arogya.rural.entity.TriageEvent;
import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.repository.AppointmentRepository;
import com.arogya.rural.repository.DoctorAvailabilityRepository;
import com.arogya.rural.repository.TriageEventRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Opt-in admin insights: no-show risk, village demand forecast and anonymous triage trends.
 * All three are read-only; none of them sends messages, places calls or changes appointments.
 */
@Service
public class AdminInsightsService {

    private final FeatureFlags flags;
    private final ClinicTime clinicTime;
    private final AppointmentRepository appointments;
    private final DoctorAvailabilityRepository availability;
    private final TriageEventRepository triageEvents;
    private final FastApiNoShowClient noShowClient;
    private final InsightsProperties settings;

    /** Default insight settings (as before they were configurable); used by unit tests. */
    public AdminInsightsService(FeatureFlags flags, ClinicTime clinicTime, AppointmentRepository appointments,
                                DoctorAvailabilityRepository availability, TriageEventRepository triageEvents,
                                FastApiNoShowClient noShowClient) {
        this(flags, clinicTime, appointments, availability, triageEvents, noShowClient, new InsightsProperties());
    }

    @Autowired
    public AdminInsightsService(FeatureFlags flags, ClinicTime clinicTime, AppointmentRepository appointments,
                                DoctorAvailabilityRepository availability, TriageEventRepository triageEvents,
                                FastApiNoShowClient noShowClient, InsightsProperties settings) {
        this.flags = flags;
        this.clinicTime = clinicTime;
        this.appointments = appointments;
        this.availability = availability;
        this.triageEvents = triageEvents;
        this.noShowClient = noShowClient;
        this.settings = settings;
    }

    // ---------------------------------------------------------------- no-show risk

    @Transactional(readOnly = true)
    public Map<String, Object> noShowRisk() {
        FeatureFlags.require(flags.isNoShowEnabled());
        LocalDate today = clinicTime.today();
        InsightsProperties.NoShow noShow = settings.getNoShow();
        List<Appointment> window = appointments.findForInsights(
                today.minusDays(noShow.getHistoryDays()), today.plusDays(noShow.getLookaheadDays()));

        Map<Long, int[]> priorByPatient = new HashMap<>(); // total, labelled, noShows, cancels
        List<FastApiNoShowClient.Row> history = new ArrayList<>();
        List<FastApiNoShowClient.UpcomingRow> upcoming = new ArrayList<>();
        Map<Long, Appointment> upcomingById = new HashMap<>();
        for (Appointment appointment : window) {
            int[] prior = priorByPatient.computeIfAbsent(appointment.getPatient().getId(), id -> new int[4]);
            double noShowRate = prior[1] == 0 ? 0 : (double) prior[2] / prior[1];
            double cancelRate = prior[0] == 0 ? 0 : (double) prior[3] / prior[0];
            boolean firstVisit = prior[0] == 0;
            double leadDays = leadDays(appointment);
            int weekday = appointment.getAppointmentDate().getDayOfWeek().getValue() - 1;
            Long specializationId = appointment.getDoctor().getSpecialization() == null ? null
                    : appointment.getDoctor().getSpecialization().getId();
            boolean past = appointment.getAppointmentDate().isBefore(today);

            if (past) {
                AppointmentStatus status = appointment.getStatus();
                if (status == AppointmentStatus.CANCELLED) {
                    prior[3]++;
                } else {
                    // Proxy label: there is no no-show status, so a past appointment still BOOKED counts as missed.
                    boolean missed = status == AppointmentStatus.BOOKED;
                    history.add(new FastApiNoShowClient.Row(leadDays, weekday, noShowRate, cancelRate, firstVisit,
                            specializationId, missed));
                    prior[1]++;
                    if (missed) {
                        prior[2]++;
                    }
                }
                prior[0]++;
            } else if (appointment.getStatus() == AppointmentStatus.BOOKED) {
                upcoming.add(new FastApiNoShowClient.UpcomingRow(appointment.getId(), leadDays, weekday, noShowRate,
                        cancelRate, firstVisit, specializationId));
                upcomingById.put(appointment.getId(), appointment);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("note", "Advisory only. Past appointments still marked booked are counted as missed, because the "
                + "system has no separate no-show status. No calls or messages are sent from this view.");
        if (upcoming.isEmpty()) {
            result.put("method", "none");
            result.put("trainedOn", history.size());
            result.put("items", List.of());
            return result;
        }
        FastApiNoShowClient.ScoreResponse scored = noShowClient.score(history, upcoming);
        List<Map<String, Object>> items = new ArrayList<>();
        for (FastApiNoShowClient.Score score : scored.scores()) {
            Appointment appointment = upcomingById.get(score.id());
            if (appointment == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("appointmentId", appointment.getId());
            item.put("date", appointment.getAppointmentDate().toString());
            item.put("time", appointment.getAppointmentTime() == null ? null : appointment.getAppointmentTime().toString());
            item.put("doctor", appointment.getDoctor().getUser().getName());
            item.put("village", villageOf(appointment));
            item.put("risk", score.risk());
            item.put("level", score.level());
            items.add(item);
        }
        items.sort(Comparator.comparingDouble((Map<String, Object> item) -> (Double) item.get("risk")).reversed());
        result.put("method", scored.method());
        result.put("trainedOn", scored.trainedOn());
        result.put("items", items);
        return result;
    }

    private static double leadDays(Appointment appointment) {
        if (appointment.getCreatedAt() == null) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(appointment.getCreatedAt().toLocalDate(), appointment.getAppointmentDate());
        return Math.max(0, Math.min(days, 3650));
    }

    // ---------------------------------------------------------------- village demand forecast

    @Transactional(readOnly = true)
    public Map<String, Object> villageForecast(int requestedWeeks) {
        FeatureFlags.require(flags.isDemandForecastEnabled());
        InsightsProperties.Forecast config = settings.getForecast();
        int historyWeeks = config.getHistoryWeeks();
        int weeks = Math.max(1, Math.min(requestedWeeks, config.getMaxHorizonWeeks()));
        LocalDate thisWeek = weekStart(clinicTime.today());
        LocalDate historyStart = thisWeek.minusWeeks(historyWeeks);

        Map<String, String> displayNames = new LinkedHashMap<>();
        Map<String, int[]> history = new LinkedHashMap<>();
        for (Appointment appointment : appointments.findForInsights(historyStart, thisWeek.minusDays(1))) {
            if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
                continue;
            }
            String village = villageOf(appointment);
            String key = village.toLowerCase(Locale.ROOT);
            displayNames.putIfAbsent(key, village);
            int index = (int) ChronoUnit.WEEKS.between(historyStart, weekStart(appointment.getAppointmentDate()));
            history.computeIfAbsent(key, k -> new int[historyWeeks])[index]++;
        }

        Map<String, int[]> slots = new HashMap<>();
        for (DoctorAvailability slot : availability.findByAvailableDateBetween(thisWeek, thisWeek.plusWeeks(weeks).minusDays(1))) {
            String village = clean(slot.getVillage());
            String key = village.toLowerCase(Locale.ROOT);
            displayNames.putIfAbsent(key, village);
            int index = (int) ChronoUnit.WEEKS.between(thisWeek, weekStart(slot.getAvailableDate()));
            slots.computeIfAbsent(key, k -> new int[weeks])[index]++;
        }

        List<Map<String, Object>> villages = new ArrayList<>();
        for (Map.Entry<String, String> village : displayNames.entrySet()) {
            int[] counts = history.getOrDefault(village.getKey(), new int[historyWeeks]);
            int[] scheduled = slots.getOrDefault(village.getKey(), new int[weeks]);
            double[] expected = holt(counts, weeks, config.getHoltAlpha(), config.getHoltBeta());
            List<Map<String, Object>> forecast = new ArrayList<>();
            double total = 0;
            for (int week = 0; week < weeks; week++) {
                Map<String, Object> point = new LinkedHashMap<>();
                point.put("weekStart", thisWeek.plusWeeks(week).toString());
                point.put("expected", expected[week]);
                point.put("slots", scheduled[week]);
                point.put("overCapacity", expected[week] > scheduled[week]);
                forecast.add(point);
                total += expected[week];
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("village", village.getValue());
            row.put("history", counts);
            row.put("forecast", forecast);
            row.put("expectedTotal", Math.round(total * 10) / 10.0);
            villages.add(row);
        }
        villages.sort(Comparator.comparingDouble((Map<String, Object> row) -> (Double) row.get("expectedTotal")).reversed());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("historyStart", historyStart.toString());
        result.put("historyWeeks", historyWeeks);
        result.put("method", "holt");
        result.put("note", "Expected appointments per week from the last " + historyWeeks + " weeks (Holt's linear "
                + "trend), compared with published slots. A planning aid, not a guarantee.");
        result.put("villages", villages.size() > config.getMaxVillages()
                ? villages.subList(0, config.getMaxVillages()) : villages);
        return result;
    }

    /** Holt's linear trend with the default smoothing values. */
    static double[] holt(int[] series, int horizon) {
        InsightsProperties.Forecast defaults = new InsightsProperties.Forecast();
        return holt(series, horizon, defaults.getHoltAlpha(), defaults.getHoltBeta());
    }

    /** Holt's linear trend method; forecasts are never negative and are rounded to one decimal. */
    static double[] holt(int[] series, int horizon, double alpha, double beta) {
        double[] forecast = new double[horizon];
        if (series.length == 0) {
            return forecast;
        }
        double level = series[0];
        double trend = series.length > 1 ? series[1] - series[0] : 0;
        for (int i = 1; i < series.length; i++) {
            double previousLevel = level;
            level = alpha * series[i] + (1 - alpha) * (level + trend);
            trend = beta * (level - previousLevel) + (1 - beta) * trend;
        }
        for (int h = 1; h <= horizon; h++) {
            forecast[h - 1] = Math.round(Math.max(0, level + h * trend) * 10) / 10.0;
        }
        return forecast;
    }

    // ---------------------------------------------------------------- anonymous triage trends

    @Transactional(readOnly = true)
    public Map<String, Object> triageTrends(int requestedWeeks) {
        FeatureFlags.require(flags.isTriageTrendsEnabled());
        InsightsProperties.Trends config = settings.getTrends();
        int baselineWeeks = config.getBaselineWeeks();
        int weeks = Math.max(baselineWeeks + 1, Math.min(requestedWeeks, config.getMaxWeeks()));
        LocalDate thisWeek = weekStart(clinicTime.today());
        LocalDate start = thisWeek.minusWeeks(weeks);

        Map<String, String[]> labels = new LinkedHashMap<>();
        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, Integer> urgencyTotals = new TreeMap<>();
        for (TriageEvent event : triageEvents.findByEventDateBetween(start, thisWeek.minusDays(1))) {
            String village = clean(event.getVillage());
            String specialization = event.getSpecialization() == null || event.getSpecialization().isBlank()
                    ? "Unspecified" : event.getSpecialization().trim();
            String key = village.toLowerCase(Locale.ROOT) + "|" + specialization.toLowerCase(Locale.ROOT);
            labels.putIfAbsent(key, new String[]{village, specialization});
            int index = (int) ChronoUnit.WEEKS.between(start, weekStart(event.getEventDate()));
            counts.computeIfAbsent(key, k -> new int[weeks])[index]++;
            urgencyTotals.merge(event.getUrgency(), 1, Integer::sum);
        }

        List<Map<String, Object>> groups = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : counts.entrySet()) {
            int[] series = entry.getValue();
            int latest = series[weeks - 1];
            double[] baseline = new double[baselineWeeks];
            for (int i = 0; i < baselineWeeks; i++) {
                baseline[i] = series[weeks - 1 - baselineWeeks + i];
            }
            double mean = java.util.Arrays.stream(baseline).average().orElse(0);
            double sd = Math.sqrt(java.util.Arrays.stream(baseline).map(v -> (v - mean) * (v - mean)).sum() / baselineWeeks);
            double z = (latest - mean) / Math.max(sd, 1.0);
            Map<String, Object> group = new LinkedHashMap<>();
            group.put("village", labels.get(entry.getKey())[0]);
            group.put("specialization", labels.get(entry.getKey())[1]);
            group.put("counts", series);
            group.put("latest", latest);
            group.put("baselineMean", Math.round(mean * 10) / 10.0);
            group.put("zScore", Math.round(z * 100) / 100.0);
            group.put("alert", z >= config.getAlertZScore() && latest >= config.getAlertMinCount());
            groups.add(group);
        }
        groups.sort(Comparator.comparing((Map<String, Object> g) -> !(Boolean) g.get("alert"))
                .thenComparing(g -> -(Integer) g.get("latest")));

        List<String> weekStarts = new ArrayList<>();
        for (int i = 0; i < weeks; i++) {
            weekStarts.add(start.plusWeeks(i).toString());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("weeks", weekStarts);
        int maxGroups = config.getMaxGroups();
        result.put("groups", groups.size() > maxGroups ? groups.subList(0, maxGroups) : groups);
        result.put("urgencyTotals", urgencyTotals);
        result.put("note", "Anonymous counts of completed weeks. An alert means last week was at least "
                + formatNumber(config.getAlertZScore()) + " standard deviations above the previous " + baselineWeeks
                + " weeks and had " + config.getAlertMinCount() + " or more checks. Not a diagnosis of an outbreak.");
        return result;
    }

    // ---------------------------------------------------------------- helpers

    private static String formatNumber(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static String villageOf(Appointment appointment) {
        String village = clean(appointment.getVillage());
        if (!"Unspecified".equals(village)) {
            return village;
        }
        return clean(appointment.getPatient().getVillage());
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? "Unspecified" : value.trim();
    }
}
